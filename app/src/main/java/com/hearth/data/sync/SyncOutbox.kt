package com.hearth.data.sync

import androidx.room.withTransaction
import com.google.firebase.auth.FirebaseAuth
import com.hearth.core.common.newId
import com.hearth.core.common.nowMillis
import com.hearth.core.database.HearthDatabase
import com.hearth.core.database.entity.ActivityEventEntity
import com.hearth.core.database.entity.SyncMutationEntity
import com.hearth.core.database.entity.SyncStateEntity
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
            val pending = database.syncMutationDao().getById(household.id)
            if (database.syncStateDao().getByHousehold(household.id) == null && pending?.status != "PENDING") {
                val snapshot = mapper.capture(household.id) ?: return@forEach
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

    suspend fun recordLocalChange(householdId: String? = null) {
        val households = if (householdId == null) {
            database.householdDao().getAll()
        } else {
            listOfNotNull(database.householdDao().getByIdIncludingDeleted(householdId))
        }
        households.forEach { household ->
            val snapshot = mapper.capture(household.id) ?: return@forEach
            val previousState = database.syncStateDao().getByHousehold(household.id)
            val existing = database.syncMutationDao().getById(household.id)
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

    suspend fun markUploaded(mutation: SyncMutationEntity) {
        val snapshot = codec.decodeSnapshot(mutation.payloadJson)
        check(snapshot.household.id == mutation.householdId)
        database.withTransaction {
            val updated = database.syncMutationDao().markUploaded(mutation.id, mutation.payloadJson)
            if (updated > 0) {
                database.syncStateDao().insert(
                    SyncStateEntity(
                        householdId = mutation.householdId,
                        snapshotJson = mutation.payloadJson,
                        serverUpdatedAt = database.syncStateDao().getByHousehold(mutation.householdId)?.serverUpdatedAt,
                        updatedAt = nowMillis(),
                    ),
                )
            }
        }
    }

    suspend fun markFailed(mutation: SyncMutationEntity, error: String) {
        database.syncMutationDao().markFailed(
            id = mutation.id,
            attempts = mutation.attempts + 1,
            error = error.take(500),
        )
    }

    suspend fun applyRemote(snapshot: HouseholdSnapshot, serverUpdatedAt: Long?) {
        mapper.apply(snapshot)
        database.syncStateDao().insert(
            SyncStateEntity(
                householdId = snapshot.household.id,
                snapshotJson = codec.encodeSnapshot(snapshot),
                serverUpdatedAt = serverUpdatedAt,
                updatedAt = nowMillis(),
            ),
        )
    }

    suspend fun pendingFor(householdId: String): List<SyncMutationEntity> =
        database.syncMutationDao().getPendingByHousehold(householdId)

    /**
     * Removes account-scoped local identity data without deleting shared
     * household records. Pending writes must not be uploaded by a deleted user.
     */
    suspend fun deleteAccountLocalData(uid: String) {
        database.withTransaction {
            database.syncMutationDao().discardPending()
            database.householdMembershipDao().deleteByUid(uid)
            database.memberDao().anonymizeAccount(uid)
            database.activityEventDao().anonymizeActor(uid)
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
            database.syncMutationDao().getByHousehold(householdId).forEach {
                database.syncMutationDao().update(it.copy(status = "DISCARDED"))
            }
        }
    }

    private fun actorFor(snapshot: HouseholdSnapshot): Pair<String, String> {
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull() ?: "local"
        val member = snapshot.members.firstOrNull { it.accountId == uid }
            ?: snapshot.members.firstOrNull()
        return uid to (member?.id ?: "unassigned")
    }

    private fun activityDelta(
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
