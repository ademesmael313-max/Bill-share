package com.hearth.data.sync

import androidx.room.withTransaction
import com.google.firebase.auth.FirebaseAuth
import com.hearth.core.common.newId
import com.hearth.core.common.nowMillis
import com.hearth.core.database.HearthDatabase
import com.hearth.core.database.entity.ActivityEventEntity
import com.hearth.core.database.entity.SyncMutationEntity
import com.hearth.core.database.entity.SyncStateEntity
import com.hearth.domain.logic.SyncMerger
import com.hearth.domain.logic.SyncPayloadCodec
import com.hearth.domain.model.ActivityEvent
import com.hearth.domain.model.HouseholdSnapshot
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/** Coalesces successful Room writes into one pending snapshot per household. */
@Singleton
class SyncOutbox @Inject constructor(
    private val database: HearthDatabase,
    private val codec: SyncPayloadCodec,
    private val mapper: HouseholdSnapshotMapper,
) {

    fun observePending(): Flow<List<SyncMutationEntity>> = database.syncMutationDao().observePending()
    fun observePendingCount(): Flow<Int> = database.syncMutationDao().observePendingCount()

    /** Establishes a diff baseline for pre-sync data without creating activity. */
    suspend fun initialize() {
        database.householdDao().getAll().forEach { household ->
            database.withTransaction {
                val pending = database.syncMutationDao().getById(household.id)
                if (database.syncStateDao().getByHousehold(household.id) == null && pending?.status != "PENDING") {
                    val snapshot = mapper.capture(household.id) ?: return@withTransaction
                    database.syncStateDao().insert(
                        SyncStateEntity(
                            householdId = household.id,
                            snapshotJson = codec.encodeSnapshot(snapshot),
                            updatedAt = nowMillis(),
                        ),
                    )
                }
            }
        }
    }

    suspend fun recordLocalChange(householdId: String? = null) {
        val households = if (householdId == null) {
            database.householdDao().getAll()
        } else {
            listOfNotNull(database.householdDao().getByIdIncludingDeleted(householdId))
        }
        households.forEach { household ->
            database.withTransaction {
                val snapshot = mapper.capture(household.id) ?: return@withTransaction
                val previousState = database.syncStateDao().getByHousehold(household.id)
                val existing = database.syncMutationDao().getById(household.id)
                if (database.syncMutationDao().purgedCount(household.id) > 0) return@withTransaction
                val previous = if (existing?.status == "PENDING") {
                    runCatching { codec.decodeSnapshot(existing.payloadJson) }.getOrNull()
                } else {
                    previousState?.snapshotJson?.let {
                        runCatching { codec.decodeSnapshot(it) }.getOrNull()
                    }
                }
                val actor = actorFor(snapshot)
                val events = activityDelta(previous, snapshot, actor)
                events.forEach { database.activityEventDao().insert(it.toEntity()) }
                val pendingSnapshot = snapshot.copy(activityEvents = snapshot.activityEvents + events)
                val now = nowMillis()
                database.syncMutationDao().insert(
                    SyncMutationEntity(
                        id = household.id,
                        householdId = household.id,
                        entityType = "HOUSEHOLD",
                        entityId = household.id,
                        operation = "SNAPSHOT",
                        payloadJson = codec.encodeSnapshot(pendingSnapshot),
                        localUpdatedAt = now,
                        status = "PENDING",
                        attempts = existing?.attempts ?: 0,
                        lastError = null,
                        createdAt = existing?.createdAt ?: now,
                    ),
                )
            }
        }
    }

    suspend fun baselineFor(householdId: String): HouseholdSnapshot? =
        database.syncStateDao().getByHousehold(householdId)?.snapshotJson?.let {
            runCatching { codec.decodeSnapshot(it) }.getOrNull()
        }

    /**
     * Whether [baselineFor] is a Firestore acknowledgement rather than the
     * local-only diff baseline created by [initialize].
     */
    suspend fun isBaselineAcknowledged(householdId: String): Boolean =
        database.syncStateDao().getByHousehold(householdId)?.serverUpdatedAt != null

    /**
     * Acknowledges only the payload that was actually uploaded. If the user
     * edited Room while the request was in flight, the new payload stays pending.
     */
    suspend fun markUploaded(
        mutation: SyncMutationEntity,
        acknowledgedSnapshot: HouseholdSnapshot = codec.decodeSnapshot(mutation.payloadJson),
        expectedAccountUid: String? = null,
    ): Boolean {
        if (expectedAccountUid != null && currentAccountUid() != expectedAccountUid) return false
        val snapshot = codec.decodeSnapshot(mutation.payloadJson)
        check(snapshot.household.id == mutation.householdId)
        SyncMerger.validateSnapshot(snapshot, mutation.householdId)
        SyncMerger.validateSnapshot(acknowledgedSnapshot, mutation.householdId)
        return database.withTransaction {
            if (expectedAccountUid != null && currentAccountUid() != expectedAccountUid) {
                return@withTransaction false
            }
            val updated = database.syncMutationDao().markUploaded(mutation.id, mutation.payloadJson)
            if (updated > 0) {
                val previousServerTimestamp = database.syncStateDao()
                    .getByHousehold(mutation.householdId)?.serverUpdatedAt
                mapper.applyWithinTransaction(acknowledgedSnapshot)
                database.syncStateDao().insert(
                    SyncStateEntity(
                        householdId = mutation.householdId,
                        snapshotJson = codec.encodeSnapshot(acknowledgedSnapshot),
                        // Zero marks an acknowledgement when a legacy remote
                        // snapshot has no server timestamps.
                        serverUpdatedAt = acknowledgedSnapshot.serverTimestamps.values.maxOrNull()
                            ?: previousServerTimestamp ?: 0L,
                        updatedAt = nowMillis(),
                    ),
                )
            }
            updated > 0
        }
    }

    suspend fun markFailed(
        mutation: SyncMutationEntity,
        error: String,
        expectedAccountUid: String? = null,
    ) {
        if (expectedAccountUid != null && currentAccountUid() != expectedAccountUid) return
        database.syncMutationDao().markFailed(
            id = mutation.id,
            attempts = mutation.attempts + 1,
            error = error.take(500),
        )
    }

    suspend fun applyRemote(
        snapshot: HouseholdSnapshot,
        serverUpdatedAt: Long?,
        expectedAccountUid: String? = null,
    ): Boolean {
        SyncMerger.validateSnapshot(snapshot, snapshot.household.id)
        return database.withTransaction {
            if (expectedAccountUid != null && currentAccountUid() != expectedAccountUid) {
                return@withTransaction false
            }
            if (database.syncMutationDao().purgedCount(snapshot.household.id) > 0) {
                return@withTransaction false
            }
            // Re-check inside the Room transaction: a local edit may have been
            // enqueued after the transport's earlier pending check.
            if (database.syncMutationDao()
                    .getPendingByHousehold(snapshot.household.id).isNotEmpty()
            ) {
                return@withTransaction false
            }
            val previousServerTimestamp = database.syncStateDao()
                .getByHousehold(snapshot.household.id)?.serverUpdatedAt
            mapper.applyWithinTransaction(snapshot)
            database.syncStateDao().insert(
                SyncStateEntity(
                    householdId = snapshot.household.id,
                    snapshotJson = codec.encodeSnapshot(snapshot),
                    // A remote snapshot is acknowledged even when it has no
                    // timestamps; zero preserves that distinction.
                    serverUpdatedAt = serverUpdatedAt ?: previousServerTimestamp ?: 0L,
                    updatedAt = nowMillis(),
                ),
            )
            true
        }
    }

    suspend fun pendingFor(householdId: String): List<SyncMutationEntity> =
        database.syncMutationDao().getPendingByHousehold(householdId)

    suspend fun isPurged(householdId: String): Boolean =
        database.syncMutationDao().purgedCount(householdId) > 0

    /** Allows an explicit invite redemption to rejoin after a local purge. */
    suspend fun clearPurged(householdId: String) {
        database.syncMutationDao().clearPurged(householdId)
    }

    /** Resolve every local household that can contain this account's identity. */
    private suspend fun householdIdsForAccount(uid: String): Set<String> {
        // Include legacy rows that have no membership document during account
        // deletion. Decode queued envelopes as well as indexed entity fields
        // because older records may carry identity only in JSON. This cleanup
        // does not provide a persistent owner boundary for ordinary sign-out.
        val pendingHouseholdIds = database.syncMutationDao().getAllPending().mapNotNull { mutation ->
            val snapshot = runCatching { codec.decodeSnapshot(mutation.payloadJson) }.getOrNull()
            if (snapshot == null) {
                // An undecodable row cannot be proven to belong to another
                // account, so discard it instead of risking a cross-account upload.
                mutation.householdId
            } else if (snapshot.members.any { it.accountId == uid } ||
                snapshot.activityEvents.any { it.actorUid == uid }
            ) {
                snapshot.household.id
            } else {
                null
            }
        }
        return (
            database.householdMembershipDao().getByUid(uid).map { it.householdId } +
                database.memberDao().getHouseholdIdsByAccount(uid) +
                database.activityEventDao().getHouseholdIdsByActor(uid) +
                pendingHouseholdIds
            ).toSet()
    }

    /** Discard queued writes after remote account deletion is confirmed. */
    suspend fun discardAccountPending(uid: String) {
        database.withTransaction {
            householdIdsForAccount(uid).forEach { householdId ->
                database.syncMutationDao().discardPendingForHousehold(householdId)
            }
        }
    }

    /**
     * Removes account-scoped local identity data without deleting shared
     * household records. Pending writes must not be uploaded by a deleted user.
     */
    suspend fun deleteAccountLocalData(uid: String) {
        database.withTransaction {
            val householdIds = householdIdsForAccount(uid)
            householdIds.forEach { householdId ->
                database.syncMutationDao().discardPendingForHousehold(householdId)
            }
            // Resolve membership-linked placeholders before removing the
            // membership rows; accountId alone is not sufficient for creators.
            database.memberDao().anonymizeAccount(uid)
            database.activityEventDao().anonymizeActor(uid)
            database.householdMembershipDao().deleteByUid(uid)
            householdIds.forEach { householdId ->
                val snapshot = mapper.capture(householdId) ?: return@forEach
                val previous = database.syncStateDao().getByHousehold(householdId)
                database.syncStateDao().insert(
                    SyncStateEntity(
                        householdId = householdId,
                        snapshotJson = codec.encodeSnapshot(snapshot),
                        serverUpdatedAt = previous?.serverUpdatedAt,
                        updatedAt = nowMillis(),
                    ),
                )
            }
        }
    }

    /** Removes only this device's copy after a successful leave; remote history remains. */
    suspend fun purgeHousehold(householdId: String) {
        database.withTransaction {
            database.householdDao().deleteById(householdId)
            database.memberDao().deleteByHousehold(householdId)
            database.expenseDao().deleteByHousehold(householdId)
            database.recurringBillDao().deleteByHousehold(householdId)
            database.settlementDao().deleteByHousehold(householdId)
            database.choreDao().deleteByHousehold(householdId)
            database.awayPeriodDao().deleteByHousehold(householdId)
            database.choreCompletionDao().deleteByHousehold(householdId)
            database.activityEventDao().deleteByHousehold(householdId)
            database.householdMembershipDao().deleteByHousehold(householdId)
            database.syncMetadataDao().deleteByHousehold(householdId)
            database.syncStateDao().deleteByHousehold(householdId)
            val mutations = database.syncMutationDao().getByHousehold(householdId)
            if (mutations.isEmpty()) {
                val now = nowMillis()
                database.syncMutationDao().insert(
                    SyncMutationEntity(
                        id = householdId,
                        householdId = householdId,
                        entityId = householdId,
                        payloadJson = "",
                        localUpdatedAt = now,
                        status = "PURGED",
                        createdAt = now,
                    ),
                )
            } else {
                mutations.forEach {
                    database.syncMutationDao().update(
                        it.copy(status = "PURGED", payloadJson = "", lastError = null),
                    )
                }
            }
        }
    }

    private fun currentAccountUid(): String? =
        runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()

    private suspend fun actorFor(snapshot: HouseholdSnapshot): Pair<String, String> {
        val uid = currentAccountUid()
            ?: return "" to ""
        val membership = database.householdMembershipDao()
            .getByHouseholdAndUid(snapshot.household.id, uid)
        val member = snapshot.members.firstOrNull { it.id == membership?.memberId }
            ?: snapshot.members.firstOrNull { it.accountId == uid }
        return uid to (member?.id.orEmpty())
    }

    private suspend fun activityDelta(
        before: HouseholdSnapshot?,
        after: HouseholdSnapshot,
        actor: Pair<String, String>,
    ): List<ActivityEvent> {
        val events = mutableListOf<ActivityEvent>()
        val timestamp = nowMillis()
        val actorName = after.members.firstOrNull { it.id == actor.second }?.name ?: actor.second
        fun add(action: String, type: String, id: String, label: String) {
            events += ActivityEvent(
                id = newId(),
                householdId = after.household.id,
                actorUid = actor.first,
                actorMemberId = actor.second,
                action = action,
                entityType = type,
                entityId = id,
                summary = "$actorName ${action.lowercase()} ${label.lowercase()}",
                createdAt = timestamp + events.size,
            )
        }

        val oldHousehold = before?.household
        if (oldHousehold == null) {
            add("CREATED", "HOUSEHOLD", after.household.id, after.household.name)
        } else if (oldHousehold != after.household) {
            add(
                if (after.household.isDeleted) "DELETED" else "UPDATED",
                "HOUSEHOLD", after.household.id, after.household.name,
            )
        }
        diffRecords(
            before?.members.orEmpty(), after.members, "MEMBER",
            { it.id }, { it.deletedAt }, { it.name }, ::add,
        )
        diffRecords(
            before?.expenses.orEmpty(), after.expenses, "EXPENSE",
            { it.id }, { it.deletedAt }, { it.title }, ::add,
        )
        diffRecords(
            before?.recurringBills.orEmpty(), after.recurringBills, "RECURRING_BILL",
            { it.id }, { it.deletedAt }, { it.title }, ::add,
        )
        diffRecords(
            before?.settlements.orEmpty(), after.settlements, "SETTLEMENT",
            { it.id }, { it.deletedAt }, { "Settlement ${it.id}" }, ::add,
        )
        diffRecords(
            before?.chores.orEmpty(), after.chores, "CHORE",
            { it.id }, { it.deletedAt }, { it.title }, ::add,
        )
        diffRecords(
            before?.awayPeriods.orEmpty(), after.awayPeriods, "AWAY_PERIOD",
            { it.id }, { it.deletedAt }, { "Away period ${it.id}" }, ::add,
        )
        diffRecords(
            before?.choreCompletions.orEmpty(), after.choreCompletions, "CHORE_COMPLETION",
            { it.id }, { null }, { "Chore completion ${it.id}" }, ::add,
        )
        return events
    }

    private fun <T> diffRecords(
        before: List<T>,
        after: List<T>,
        type: String,
        id: (T) -> String,
        deletedAt: (T) -> Long?,
        label: (T) -> String,
        add: (String, String, String, String) -> Unit,
    ) {
        val oldById = before.associateBy(id)
        val newIds = after.mapTo(mutableSetOf(), id)
        after.forEach { record ->
            val old = oldById[id(record)]
            if (old == null) add("CREATED", type, id(record), label(record))
            else if (old != record) {
                val action = if (deletedAt(old) == null && deletedAt(record) != null) "DELETED" else "UPDATED"
                add(action, type, id(record), label(record))
            }
        }
        before.filter { id(it) !in newIds }.forEach { add("DELETED", type, id(it), label(it)) }
    }

    private fun ActivityEvent.toEntity() = ActivityEventEntity(
        id = id,
        householdId = householdId,
        actorUid = actorUid,
        actorMemberId = actorMemberId,
        action = action,
        entityType = entityType,
        entityId = entityId,
        summary = summary,
        createdAt = createdAt,
        serverTimestamp = serverTimestamp,
    )
}
