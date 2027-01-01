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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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

/**
 * Links the setup placeholder for a creator's first upload or retry. Only the
 * earliest member is considered, and an existing account binding is never
 * overwritten.
 */
internal fun linkCreatorSetupMember(
    snapshot: HouseholdSnapshot,
    uid: String,
    createdByUid: String,
): HouseholdSnapshot {
    if (createdByUid != uid || snapshot.members.any { it.accountId == uid }) return snapshot
    val setupMember = snapshot.members.minByOrNull { it.createdAt } ?: return snapshot
    if (setupMember.accountId != null) return snapshot
    return snapshot.copy(
        members = snapshot.members.map { member ->
            if (member.id == setupMember.id) member.copy(accountId = uid) else member
        },
    )
}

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
    private val accountOperationInProgress = java.util.concurrent.atomic.AtomicBoolean(false)
    private val transportGeneration = java.util.concurrent.atomic.AtomicLong(0)
    private val transportJobs = mutableSetOf<Job>()
    private val transportJobsLock = Any()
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
                if (pending.isNotEmpty() && !accountOperationInProgress.get()) {
                    launchTransport { generation -> syncPending(generation) }
                }
            }
        }
        scope.launch {
            while (isActive) {
                delay(30_000L)
                if (!accountOperationInProgress.get()) {
                    failedHouseholds.clear()
                    launchTransport { generation -> syncPending(generation) }
                }
            }
        }
        services.auth?.let { auth ->
            auth.addAuthStateListener { firebaseAuth ->
                val uid = firebaseAuth.currentUser?.uid
                if (uid == null) {
                    invalidateTransport()
                } else {
                    launchSignedIn(uid)
                }
            }
            auth.currentUser?.uid?.let { uid -> launchSignedIn(uid) }
        }
    }

    /**
     * Stops transport work before an account or membership remote operation.
     * Returns true when a previous cleanup failure had already paused transport.
     */
    fun pauseForAccountOperation(): Boolean {
        val wasInProgress = accountOperationInProgress.getAndSet(true)
        invalidateTransport()
        return wasInProgress
    }

    /** Resumes only after a failed remote operation; pending rows are untouched. */
    fun resumeAfterAccountOperation() {
        accountOperationInProgress.set(false)
        invalidateTransport()
        syncNow()
    }

    /** Leaves transport stopped after a successful deletion/sign-out. */
    fun finishAccountOperation() {
        accountOperationInProgress.set(false)
        invalidateTransport()
    }

    fun syncNow() {
        if (accountOperationInProgress.get()) return
        failedHouseholds.clear()
        launchTransport { generation -> syncPending(generation) }
    }

    /** Loads a household immediately after a privileged invite redemption. */
    fun refreshHousehold(householdId: String) {
        if (accountOperationInProgress.get()) return
        launchTransport { generation ->
            val uid = services.auth?.currentUser?.uid ?: return@launchTransport
            ensureTransportCurrent(uid, generation)
            // An explicit invite redemption is a deliberate rejoin, but never
            // while an account operation has paused this transport session.
            outbox.clearPurged(householdId)
            ensureTransportCurrent(uid, generation)
            refreshRemote(householdId, generation)
        }
    }

    private fun launchSignedIn(uid: String) {
        if (accountOperationInProgress.get()) return
        invalidateTransport()
        launchTransport { generation -> onSignedIn(uid, generation) }
    }

    private fun launchTransport(block: suspend (Long) -> Unit) {
        val generation = transportGeneration.get()
        val job = scope.launch(start = CoroutineStart.LAZY) { block(generation) }
        synchronized(transportJobsLock) { transportJobs += job }
        job.invokeOnCompletion {
            synchronized(transportJobsLock) { transportJobs -= job }
        }
        job.start()
    }

    private fun invalidateTransport() {
        transportGeneration.incrementAndGet()
        stopListeners()
        val jobs = synchronized(transportJobsLock) { transportJobs.toList() }
        jobs.forEach { it.cancel() }
        failedHouseholds.clear()
        _status.update { it.copy(isSyncing = false) }
    }

    private fun isTransportCurrent(uid: String, generation: Long): Boolean =
        !accountOperationInProgress.get() &&
            transportGeneration.get() == generation &&
            services.auth?.currentUser?.uid == uid

    private fun ensureTransportCurrent(uid: String, generation: Long) {
        if (!isTransportCurrent(uid, generation)) {
            throw CancellationException("Sync session changed")
        }
    }

    private suspend fun onSignedIn(uid: String, generation: Long) {
        ensureTransportCurrent(uid, generation)
        membershipListener?.remove()
        val firestore = services.firestore ?: return
        membershipListener = firestore.collection("householdMembers")
            .whereEqualTo("uid", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                if (!isTransportCurrent(uid, generation)) return@addSnapshotListener
                launchTransport { callbackGeneration ->
                    if (!isTransportCurrent(uid, callbackGeneration)) return@launchTransport
                    val activeHouseholds = mutableSetOf<String>()
                    snapshot.documents.forEach { document ->
                        ensureTransportCurrent(uid, callbackGeneration)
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
                        ensureTransportCurrent(uid, callbackGeneration)
                        if (active) {
                            activeHouseholds += householdId
                            listenToHousehold(householdId)
                        }
                    }
                    householdListeners.keys.filter { it !in activeHouseholds }.forEach { stopHousehold(it) }
                }
            }
        syncNow()
    }

    private suspend fun syncPending(generation: Long) {
        val uid = services.auth?.currentUser?.uid ?: return
        ensureTransportCurrent(uid, generation)
        syncMutex.lock()
        try {
            ensureTransportCurrent(uid, generation)
            if (services.firestore == null) return
            _status.update { it.copy(isSyncing = true, lastError = null) }
            val pending = outbox.observePending().first()
            pending.forEach { mutation ->
                if (mutation.householdId in failedHouseholds) return@forEach
                try {
                    ensureTransportCurrent(uid, generation)
                    val firestore = services.firestore ?: return
                    val localSnapshot = codec.decodeSnapshot(mutation.payloadJson)
                    SyncMerger.validateSnapshot(localSnapshot, mutation.householdId)
                    val baseline = outbox.baselineFor(mutation.householdId)
                    val baselineAcknowledged = outbox.isBaselineAcknowledged(mutation.householdId)
                    val remoteSnapshot = fetchRemoteSnapshot(
                        firestore,
                        mutation.householdId,
                        uid,
                        generation,
                    )
                    ensureTransportCurrent(uid, generation)
                    val mergedSnapshot = SyncMerger.merge(
                        localSnapshot,
                        baseline,
                        remoteSnapshot,
                        baselineAcknowledged = baselineAcknowledged,
                    )
                    uploadSnapshot(mergedSnapshot, uid, remoteSnapshot, generation)
                    ensureTransportCurrent(uid, generation)
                    val acknowledgedSnapshot = fetchRemoteSnapshot(
                        firestore,
                        mutation.householdId,
                        uid,
                        generation,
                    ) ?: error("Uploaded household could not be read back")
                    ensureTransportCurrent(uid, generation)
                    val completed = outbox.markUploaded(
                        mutation,
                        acknowledgedSnapshot,
                        expectedAccountUid = uid,
                    )
                    if (completed) {
                        failedHouseholds.remove(mutation.householdId)
                        _status.update { it.copy(lastSyncedAt = nowMillis(), lastError = null) }
                    }
                    refreshRemote(mutation.householdId, generation)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    failedHouseholds += mutation.householdId
                    outbox.markFailed(
                        mutation,
                        error.message ?: "Sync failed",
                        expectedAccountUid = uid,
                    )
                    _status.update { it.copy(lastError = error.message ?: "Sync failed") }
                    return@forEach
                }
            }
        } finally {
            _status.update { it.copy(isSyncing = false) }
            syncMutex.unlock()
        }
    }

    private suspend fun uploadSnapshot(
        snapshot: HouseholdSnapshot,
        uid: String,
        remoteSnapshot: HouseholdSnapshot?,
        generation: Long,
    ) {
        ensureTransportCurrent(uid, generation)
        val firestore = services.firestore ?: error("Firestore is not configured")
        val householdId = snapshot.household.id
        var normalized = snapshot.copy(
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
        ensureTransportCurrent(uid, generation)
        val createdByUid = if (existingHousehold.exists()) {
            existingHousehold.getString("createdByUid")
                ?: throw SecurityException("Household creator is missing")
        } else {
            uid
        }
        normalized = linkCreatorSetupMember(normalized, uid, createdByUid)
        if (!existingHousehold.exists()) {
            ensureTransportCurrent(uid, generation)
            firestore.batch().set(
                householdRef,
                mutableMapOf<String, Any?>(
                    "householdId" to householdId,
                    "dataJson" to codec.encode(normalized.household, Household.serializer()),
                    "createdByUid" to createdByUid,
                    "serverUpdatedAt" to FieldValue.serverTimestamp(),
                ),
            ).commit().await()
            ensureTransportCurrent(uid, generation)
        }
        val membershipId = "${householdId}_$uid"
        val membershipRef = firestore.collection("householdMembers").document(membershipId)
        val existingMembership = membershipRef.get().await()
        ensureTransportCurrent(uid, generation)
        if (!existingMembership.exists()) {
            if (createdByUid != uid) {
                throw SecurityException("Active household membership required")
            }
            val memberId = normalized.members.firstOrNull { it.accountId == uid }?.id
                ?: throw SecurityException(
                    "Creator account must be explicitly linked to a member before bootstrap",
                )
            ensureTransportCurrent(uid, generation)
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
            ensureTransportCurrent(uid, generation)
        }
        val membership = membershipRef.get().await()
        ensureTransportCurrent(uid, generation)
        if (!membership.exists() || membership.getBoolean("active") != true) {
            throw SecurityException("Active household membership required")
        }
        val membershipMemberId = membership.getString("memberId").orEmpty()
        val membershipMember = normalized.members.firstOrNull { it.id == membershipMemberId }
        if (membershipMember?.accountId != uid) {
            throw SecurityException("Active membership must reference the signed-in member")
        }
        normalized = normalized.copy(
            activityEvents = normalized.activityEvents.map { event ->
                if (event.actorUid == uid && event.actorMemberId.isBlank()) {
                    event.copy(actorMemberId = membershipMemberId)
                } else {
                    event
                }
            },
        )
        ensureTransportCurrent(uid, generation)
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
        val remoteJsonByCollection = mapOf(
            "members" to remoteSnapshot?.members?.associate {
                it.id to codec.encode(it, Member.serializer())
            }.orEmpty(),
            "expenses" to remoteSnapshot?.expenses?.associate {
                it.id to codec.encode(it, Expense.serializer())
            }.orEmpty(),
            "recurringBills" to remoteSnapshot?.recurringBills?.associate {
                it.id to codec.encode(it, RecurringBill.serializer())
            }.orEmpty(),
            "settlements" to remoteSnapshot?.settlements?.associate {
                it.id to codec.encode(it, Settlement.serializer())
            }.orEmpty(),
            "chores" to remoteSnapshot?.chores?.associate {
                it.id to codec.encode(it, Chore.serializer())
            }.orEmpty(),
            "awayPeriods" to remoteSnapshot?.awayPeriods?.associate {
                it.id to codec.encode(it, MemberAway.serializer())
            }.orEmpty(),
            "choreCompletions" to remoteSnapshot?.choreCompletions?.associate {
                it.id to codec.encode(it, ChoreCompletion.serializer())
            }.orEmpty(),
            "activity" to remoteSnapshot?.activityEvents?.associate {
                it.id to codec.encode(it, ActivityEvent.serializer())
            }.orEmpty(),
        )
        val writes = mutableListOf<PendingWrite>()
        fun add(
            collection: String,
            id: String,
            json: String,
            extra: Map<String, Any?> = emptyMap(),
        ) {
            val remoteDocuments = remoteJsonByCollection[collection].orEmpty()
            val remoteJson = remoteDocuments[id]
            if (remoteJson == json) return
            val key = HouseholdSnapshotMapper.key(collection, id)
            writes += PendingWrite(
                reference = firestore.collection(collection).document(id),
                data = mutableMapOf<String, Any?>(
                    "householdId" to householdId,
                    "dataJson" to json,
                    "serverUpdatedAt" to FieldValue.serverTimestamp(),
                ).apply { putAll(extra) },
                expectedExists = remoteDocuments.containsKey(id),
                expectedJson = remoteJson,
                expectedTimestamp = remoteSnapshot?.serverTimestamps?.get(key),
            )
        }

        if (existingHousehold.exists()) {
            val householdJson = codec.encode(normalized.household, Household.serializer())
            val expectedJson = existingHousehold.getString("dataJson")
            if (expectedJson != householdJson) {
                writes += PendingWrite(
                    reference = householdRef,
                    data = mutableMapOf<String, Any?>(
                        "householdId" to householdId,
                        "dataJson" to householdJson,
                        "createdByUid" to createdByUid,
                        "serverUpdatedAt" to FieldValue.serverTimestamp(),
                    ),
                    expectedExists = true,
                    expectedJson = expectedJson,
                    expectedTimestamp = timestampMillis(existingHousehold.get("serverUpdatedAt")),
                )
            }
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
                mapOf(
                    "deletedAt" to bill.deletedAt,
                    "stoppedAt" to bill.stoppedAt,
                ),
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
            ensureTransportCurrent(uid, generation)
            firestore.runTransaction { transaction ->
                ensureTransportCurrent(uid, generation)
                // Firestore requires every read to precede every write. Re-read
                // each expected document so a concurrent remote edit aborts the
                // transaction instead of being overwritten by this snapshot.
                chunk.forEach { write ->
                    val current = transaction.get(write.reference)
                    if (current.exists() != write.expectedExists) {
                        throw java.util.ConcurrentModificationException(
                            "Household changed while syncing ${write.reference.path}",
                        )
                    }
                    if (write.expectedExists) {
                        if (current.getString("dataJson") != write.expectedJson ||
                            timestampMillis(current.get("serverUpdatedAt")) != write.expectedTimestamp
                        ) {
                            throw java.util.ConcurrentModificationException(
                                "Household record changed while syncing ${write.reference.path}",
                            )
                        }
                    }
                }
                ensureTransportCurrent(uid, generation)
                chunk.forEach { write -> transaction.set(write.reference, write.data) }
                Unit
            }.await()
            ensureTransportCurrent(uid, generation)
        }
    }

    private suspend fun refreshRemote(householdId: String, generation: Long) {
        val uid = services.auth?.currentUser?.uid ?: return
        ensureTransportCurrent(uid, generation)
        refreshMutex.lock()
        try {
            ensureTransportCurrent(uid, generation)
            if (outbox.pendingFor(householdId).isNotEmpty()) return
            val firestore = services.firestore ?: return
            val remote = fetchRemoteSnapshot(firestore, householdId, uid, generation) ?: return
            ensureTransportCurrent(uid, generation)
            val local = mapper.capture(householdId)
            val remoteTimestamp = remote.serverTimestamps.values.maxOrNull()
            if (local == null) {
                // An invite can arrive before this device has ever downloaded
                // the household, even when timestamps are unavailable.
                ensureTransportCurrent(uid, generation)
                val applied = outbox.applyRemote(
                    remote,
                    remoteTimestamp,
                    expectedAccountUid = uid,
                )
                if (applied) _status.update { it.copy(lastSyncedAt = nowMillis(), lastError = null) }
                return
            }
            val baseline = outbox.baselineFor(householdId)
            val baselineAcknowledged = outbox.isBaselineAcknowledged(householdId)
            val merged = SyncMerger.merge(
                local,
                baseline,
                remote,
                baselineAcknowledged = baselineAcknowledged,
            )
            if (merged != local) {
                ensureTransportCurrent(uid, generation)
                val applied = outbox.applyRemote(
                    merged,
                    remoteTimestamp,
                    expectedAccountUid = uid,
                )
                if (applied) _status.update { it.copy(lastSyncedAt = nowMillis(), lastError = null) }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            _status.update { it.copy(lastError = error.message ?: "Could not read remote household") }
        } finally {
            refreshMutex.unlock()
        }
    }

    private suspend fun fetchRemoteSnapshot(
        firestore: com.google.firebase.firestore.FirebaseFirestore,
        householdId: String,
        uid: String,
        generation: Long,
    ): HouseholdSnapshot? {
        ensureTransportCurrent(uid, generation)
        val householdDocument = firestore.collection("households").document(householdId).get().await()
        ensureTransportCurrent(uid, generation)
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
            ensureTransportCurrent(uid, generation)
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

        val snapshot = HouseholdSnapshot(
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
        SyncMerger.validateSnapshot(snapshot, householdId)
        return snapshot
    }

    private fun listenToHousehold(householdId: String) {
        if (householdListeners.containsKey(householdId)) return
        val firestore = services.firestore ?: return
        val registrations = mutableListOf<ListenerRegistration>()
        fun changed() {
            launchTransport { generation -> refreshRemote(householdId, generation) }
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
        is com.google.firebase.Timestamp -> value.toDate().time
        is java.util.Date -> value.time
        is Number -> value.toLong()
        else -> null
    }

    private data class PendingWrite(
        val reference: DocumentReference,
        val data: Map<String, Any?>,
        val expectedExists: Boolean,
        val expectedJson: String?,
        val expectedTimestamp: Long?,
    )

    private fun DocumentSnapshot.serverTimestamp(field: String): Long? = timestampMillis(get(field))
}
