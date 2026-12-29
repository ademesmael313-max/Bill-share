package com.hearth.data.sync

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration
import com.hearth.core.common.nowMillis
import com.hearth.core.database.HearthDatabase
import com.hearth.core.database.entity.HouseholdMembershipEntity
import com.hearth.data.firebase.FirebaseServices
import com.hearth.data.firebase.await
import com.hearth.domain.logic.SyncMerger
import com.hearth.domain.logic.SyncPayloadCodec
import com.hearth.domain.model.ActivityEvent
import com.hearth.domain.model.Chore
import com.hearth.domain.model.ChoreCompletion
import com.hearth.domain.model.Expense
import com.hearth.domain.model.Household
import com.hearth.domain.model.HouseholdSnapshot
import com.hearth.domain.model.Member
import com.hearth.domain.model.MemberAway
import com.hearth.domain.model.RecurringBill
import com.hearth.domain.model.Settlement
import com.hearth.domain.model.SyncStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy
import javax.inject.Inject
import javax.inject.Singleton

/** Firebase transport. Room remains the only source read by the UI. */
@Singleton
class FirestoreSyncManager @Inject constructor(
    private val services: FirebaseServices,
    private val database: HearthDatabase,
    private val codec: SyncPayloadCodec,
    private val mapper: HouseholdSnapshotMapper,
    private val outbox: SyncOutbox,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val refreshMutex = Mutex()
    private val started = java.util.concurrent.atomic.AtomicBoolean(false)
    private val failedHouseholds = mutableSetOf<String>()
    private val householdListeners = mutableMapOf<String, MutableList<ListenerRegistration>>()
    private var membershipListener: ListenerRegistration? = null

    private val _status = MutableStateFlow(SyncStatus(isConfigured = services.isConfigured))
    val status: StateFlow<SyncStatus> = _status

    fun start() {
        if (!started.compareAndSet(false, true)) return
        _status.update { it.copy(isConfigured = services.isConfigured) }
        scope.launch { outbox.initialize() }
        scope.launch {
            outbox.observePendingCount().collect { count ->
                _status.update { it.copy(pendingCount = count) }
            }
        }
        scope.launch {
            outbox.observePending().collect { pending ->
                if (pending.isNotEmpty()) syncPending()
            }
        }
        scope.launch {
            while (isActive) {
                delay(30_000L)
                failedHouseholds.clear()
                syncPending()
            }
        }
        services.auth?.let { auth ->
            auth.addAuthStateListener { firebaseAuth ->
                val uid = firebaseAuth.currentUser?.uid
                if (uid == null) {
                    stopListeners()
                } else {
                    scope.launch { onSignedIn(uid) }
                }
            }
            auth.currentUser?.uid?.let { uid -> scope.launch { onSignedIn(uid) } }
        }
    }

    fun syncNow() {
        failedHouseholds.clear()
        scope.launch { syncPending() }
    }

    /** Loads a household immediately after a privileged invite redemption. */
    fun refreshHousehold(householdId: String) {
        scope.launch { refreshRemote(householdId) }
    }

    private suspend fun onSignedIn(uid: String) {
        membershipListener?.remove()
        val firestore = services.firestore ?: return
        membershipListener = firestore.collection("householdMembers")
            .whereEqualTo("uid", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                scope.launch {
                    val activeHouseholds = mutableSetOf<String>()
                    snapshot.documents.forEach { document ->
                        val householdId = document.getString("householdId") ?: return@forEach
                        val active = document.getBoolean("active") == true
                        database.householdMembershipDao().insert(
                            HouseholdMembershipEntity(
                                id = document.id,
                                householdId = householdId,
                                uid = uid,
                                memberId = document.getString("memberId").orEmpty(),
                                role = document.getString("role") ?: "MEMBER",
                                active = active,
                                joinedAt = timestampMillis(document.get("joinedAt")) ?: 0L,
                                leftAt = timestampMillis(document.get("leftAt")),
                                serverUpdatedAt = timestampMillis(document.get("serverUpdatedAt")),
                            ),
                        )
                        if (active) {
                            activeHouseholds += householdId
                            listenToHousehold(householdId)
                        }
                    }
                    householdListeners.keys.filter { it !in activeHouseholds }.forEach { stopHousehold(it) }
                }
            }
        syncPending()
    }

    private suspend fun syncPending() {
        syncMutex.lock()
        try {
            val auth = services.auth?.currentUser ?: return
            if (services.firestore == null) return
            _status.update { it.copy(isSyncing = true, lastError = null) }
            val pending = outbox.observePending().first()
            pending.forEach { mutation ->
                if (mutation.householdId in failedHouseholds) return@forEach
                try {
                    val firestore = services.firestore ?: return
                    val localSnapshot = codec.decodeSnapshot(mutation.payloadJson)
                    val baseline = outbox.baselineFor(mutation.householdId)
                    val remoteSnapshot = fetchRemoteSnapshot(firestore, mutation.householdId)
                    val mergedSnapshot = SyncMerger.merge(localSnapshot, baseline, remoteSnapshot)
                    uploadSnapshot(mergedSnapshot, auth.uid)
                    val acknowledgedSnapshot = fetchRemoteSnapshot(firestore, mutation.householdId)
                        ?: error("Uploaded household could not be read back")
                    val completed = outbox.markUploaded(mutation, acknowledgedSnapshot)
                    if (completed) {
                        failedHouseholds.remove(mutation.householdId)
                        _status.update { it.copy(lastSyncedAt = nowMillis(), lastError = null) }
                    }
                    refreshRemote(mutation.householdId)
                } catch (error: Throwable) {
                    failedHouseholds += mutation.householdId
                    outbox.markFailed(mutation, error.message ?: "Sync failed")
                    _status.update { it.copy(lastError = error.message ?: "Sync failed") }
                    return
                }
            }
        } finally {
            _status.update { it.copy(isSyncing = false) }
            syncMutex.unlock()
        }
    }

    private suspend fun uploadSnapshot(snapshot: HouseholdSnapshot, uid: String) {
        val firestore = services.firestore ?: error("Firestore is not configured")
        val householdId = snapshot.household.id
        val normalized = snapshot.copy(
            activityEvents = snapshot.activityEvents.map { event ->
                if (event.actorUid.isBlank() || event.actorUid == "local") {
                    // Never attribute a signed-out edit to the first member.
                    event.copy(actorUid = "offline", actorMemberId = "")
                } else event
            },
        )

        // Bootstrap in separate commits: Firestore rules can then verify the
        // creator and membership before any household records are written.
        val householdRef = firestore.collection("households").document(householdId)
        val existingHousehold = householdRef.get().await()
        val createdByUid = if (existingHousehold.exists()) {
            existingHousehold.getString("createdByUid")
        } else {
            uid
        }
        firestore.batch().set(
            householdRef,
            mutableMapOf<String, Any?>(
                "householdId" to householdId,
                "dataJson" to codec.encode(normalized.household, Household.serializer()),
                "createdByUid" to createdByUid,
                "serverUpdatedAt" to FieldValue.serverTimestamp(),
            ),
        ).commit().await()
        val membershipId = "${householdId}_$uid"
        val membershipRef = firestore.collection("householdMembers").document(membershipId)
        if (!membershipRef.get().await().exists()) {
            if (createdByUid != uid) {
                throw SecurityException("Active household membership required")
            }
            val memberId = snapshot.members.firstOrNull { it.accountId == uid }?.id
                ?: snapshot.members.firstOrNull()?.id.orEmpty()
            firestore.batch().set(
                membershipRef,
                mapOf(
                    "householdId" to householdId,
                    "uid" to uid,
                    "memberId" to memberId,
                    "role" to "MEMBER",
                    "active" to true,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "leftAt" to null,
                    "serverUpdatedAt" to FieldValue.serverTimestamp(),
                ),
            ).commit().await()
        }
        val membership = membershipRef.get().await()
        if (!membership.exists() || membership.getBoolean("active") != true) {
            throw SecurityException("Active household membership required")
        }
        val membershipMemberId = membership.getString("memberId").orEmpty()
        database.householdMembershipDao().insert(
            HouseholdMembershipEntity(
                id = membership.id,
                householdId = householdId,
                uid = uid,
                memberId = membershipMemberId,
                role = membership.getString("role") ?: "MEMBER",
                active = true,
                joinedAt = timestampMillis(membership.get("joinedAt")) ?: 0L,
                leftAt = timestampMillis(membership.get("leftAt")),
                serverUpdatedAt = timestampMillis(membership.get("serverUpdatedAt")),
            ),
        )
        val writes = mutableListOf<PendingWrite>()
        fun add(
            collection: String,
            id: String,
            json: String,
            extra: Map<String, Any?> = emptyMap(),
        ) {
            writes += PendingWrite(
                reference = firestore.collection(collection).document(id),
                data = mutableMapOf<String, Any?>(
                    "householdId" to householdId,
                    "dataJson" to json,
                    "serverUpdatedAt" to FieldValue.serverTimestamp(),
                ).apply { putAll(extra) },
            )
        }

        normalized.members.forEach { member ->
            add(
                "members", member.id, codec.encode(member, Member.serializer()),
                mapOf(
                    "accountId" to member.accountId,
                    "deletedAt" to member.deletedAt,
                    "archivedAt" to member.archivedAt,
                ),
            )
        }
        normalized.expenses.forEach { expense ->
            add(
                "expenses", expense.id, codec.encode(expense, Expense.serializer()),
                mapOf("deletedAt" to expense.deletedAt),
            )
        }
        normalized.recurringBills.forEach { bill ->
            add(
                "recurringBills", bill.id, codec.encode(bill, RecurringBill.serializer()),
                mapOf("deletedAt" to bill.deletedAt),
            )
        }
        normalized.settlements.forEach { settlement ->
            add(
                "settlements", settlement.id, codec.encode(settlement, Settlement.serializer()),
                mapOf("deletedAt" to settlement.deletedAt, "reversedAt" to settlement.reversedAt),
            )
        }
        normalized.chores.forEach { chore ->
            add(
                "chores", chore.id, codec.encode(chore, Chore.serializer()),
                mapOf("deletedAt" to chore.deletedAt),
            )
        }
        normalized.awayPeriods.forEach { away ->
            add(
                "awayPeriods", away.id, codec.encode(away, MemberAway.serializer()),
                mapOf("deletedAt" to away.deletedAt),
            )
        }
        normalized.choreCompletions.forEach { completion ->
            add(
                "choreCompletions", completion.id, codec.encode(completion, ChoreCompletion.serializer()),
            )
        }
        normalized.activityEvents.forEach { event ->
            add(
                "activity", event.id, codec.encode(event, ActivityEvent.serializer()),
                mapOf(
                    "actorUid" to event.actorUid,
                    "actorMemberId" to event.actorMemberId,
                    "action" to event.action,
                    "entityType" to event.entityType,
                    "entityId" to event.entityId,
                    "summary" to event.summary,
                    "createdAt" to event.createdAt,
                ),
            )
        }

        writes.chunked(450).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { batch.set(it.reference, it.data) }
            batch.commit().await()
        }
    }

    private suspend fun refreshRemote(householdId: String) {
        refreshMutex.lock()
        try {
            if (outbox.pendingFor(householdId).isNotEmpty()) return
            val firestore = services.firestore ?: return
            val remote = fetchRemoteSnapshot(firestore, householdId) ?: return
            val local = mapper.capture(householdId)
            val remoteTimestamp = remote.serverTimestamps.values.maxOrNull()
            if (local == null) {
                // An invite can arrive before this device has ever downloaded
                // the household, even when timestamps are unavailable.
                outbox.applyRemote(remote, remoteTimestamp)
                _status.update { it.copy(lastSyncedAt = nowMillis(), lastError = null) }
                return
            }
            val baseline = outbox.baselineFor(householdId)
            val merged = SyncMerger.merge(local, baseline, remote)
            if (merged != local) {
                outbox.applyRemote(merged, remoteTimestamp)
                _status.update { it.copy(lastSyncedAt = nowMillis(), lastError = null) }
            }
        } catch (error: Throwable) {
            _status.update { it.copy(lastError = error.message ?: "Could not read remote household") }
        } finally {
            refreshMutex.unlock()
        }
    }

    private suspend fun fetchRemoteSnapshot(
        firestore: com.google.firebase.firestore.FirebaseFirestore,
        householdId: String,
    ): HouseholdSnapshot? {
        val householdDocument = firestore.collection("households").document(householdId).get().await()
        if (!householdDocument.exists()) return null
        val householdJson = householdDocument.getString("dataJson")
            ?: error("Household snapshot is missing its data")
        val household = codec.decode(householdJson, Household.serializer())
        val timestamps = mutableMapOf<String, Long>()
        householdDocument.serverTimestamp("serverUpdatedAt")?.let {
            timestamps[HouseholdSnapshotMapper.key("households", householdId)] = it
        }

        suspend fun <T> readCollection(
            collection: String,
            deserializer: DeserializationStrategy<T>,
        ): List<T> {
            val documents = firestore.collection(collection)
                .whereEqualTo("householdId", householdId).get().await().documents
            documents.forEach { document ->
                timestampMillis(document.get("serverUpdatedAt"))?.let { timestamp ->
                    timestamps[HouseholdSnapshotMapper.key(collection, document.id)] = timestamp
                }
            }
            return documents.map { document ->
                val json = document.getString("dataJson") ?: error("Missing $collection data")
                codec.decode(json, deserializer)
            }
        }

        return HouseholdSnapshot(
            household = household,
            members = readCollection("members", Member.serializer()),
            expenses = readCollection("expenses", Expense.serializer()),
            recurringBills = readCollection("recurringBills", RecurringBill.serializer()),
            settlements = readCollection("settlements", Settlement.serializer()),
            chores = readCollection("chores", Chore.serializer()),
            awayPeriods = readCollection("awayPeriods", MemberAway.serializer()),
            choreCompletions = readCollection("choreCompletions", ChoreCompletion.serializer()),
            activityEvents = readCollection("activity", ActivityEvent.serializer()),
            serverTimestamps = timestamps,
        )
    }

    private fun listenToHousehold(householdId: String) {
        if (householdListeners.containsKey(householdId)) return
        val firestore = services.firestore ?: return
        val registrations = mutableListOf<ListenerRegistration>()
        fun changed() {
            scope.launch { refreshRemote(householdId) }
        }
        registrations += firestore.collection("households").document(householdId)
            .addSnapshotListener { _, _ -> changed() }
        listOf(
            "members", "expenses", "recurringBills", "settlements", "chores",
            "awayPeriods", "choreCompletions", "activity",
        ).forEach { collection ->
            registrations += firestore.collection(collection)
                .whereEqualTo("householdId", householdId)
                .addSnapshotListener { _, _ -> changed() }
        }
        householdListeners[householdId] = registrations
    }

    private fun stopHousehold(householdId: String) {
        householdListeners.remove(householdId)?.forEach { it.remove() }
    }

    private fun stopListeners() {
        membershipListener?.remove()
        membershipListener = null
        householdListeners.keys.toList().forEach(::stopHousehold)
    }

    private fun timestampMillis(value: Any?): Long? = when (value) {
        is com.google.firebase.firestore.Timestamp -> value.toDate().time
        is java.util.Date -> value.time
        is Number -> value.toLong()
        else -> null
    }

    private data class PendingWrite(
        val reference: DocumentReference,
        val data: Map<String, Any?>,
    )

    private fun DocumentSnapshot.serverTimestamp(field: String): Long? = timestampMillis(get(field))
}
