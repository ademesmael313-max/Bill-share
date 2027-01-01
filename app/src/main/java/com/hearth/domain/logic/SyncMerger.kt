package com.hearth.domain.logic

import com.hearth.domain.model.ActivityEvent
import com.hearth.domain.model.Chore
import com.hearth.domain.model.ChoreCompletion
import com.hearth.domain.model.Expense
import com.hearth.domain.model.HouseholdSnapshot
import com.hearth.domain.model.Member
import com.hearth.domain.model.MemberAway
import com.hearth.domain.model.RecurringBill
import com.hearth.domain.model.Settlement

/**
 * Three-way snapshot merge used by the Firestore transport.
 *
 * The baseline is the last acknowledged snapshot. A local edit is uploaded
 * when the corresponding remote record has not changed. If both sides changed
 * the same record, the Firestore server timestamp decides; device clocks are
 * never used for conflict resolution.
 */
object SyncMerger {

    /** Validates the envelope before it can be merged, applied, or uploaded. */
    fun validateSnapshot(snapshot: HouseholdSnapshot, expectedHouseholdId: String) {
        require(expectedHouseholdId.isNotBlank()) { "Household id cannot be blank" }
        require(snapshot.household.id == expectedHouseholdId) {
            "Snapshot belongs to a different household"
        }
        fun <T> validateCollection(
            collection: String,
            records: List<T>,
            id: (T) -> String,
            household: (T) -> String,
        ) {
            require(records.all { household(it) == expectedHouseholdId }) {
                "$collection contains a record from another household"
            }
            require(records.map(id).distinct().size == records.size) {
                "$collection contains duplicate record ids"
            }
        }
        validateCollection("members", snapshot.members, Member::id, Member::householdId)
        validateCollection("expenses", snapshot.expenses, Expense::id, Expense::householdId)
        validateCollection(
            "recurringBills", snapshot.recurringBills, RecurringBill::id, RecurringBill::householdId,
        )
        validateCollection(
            "settlements", snapshot.settlements, Settlement::id, Settlement::householdId,
        )
        validateCollection("chores", snapshot.chores, Chore::id, Chore::householdId)
        validateCollection(
            "awayPeriods", snapshot.awayPeriods, MemberAway::id, MemberAway::householdId,
        )
        validateCollection(
            "choreCompletions", snapshot.choreCompletions,
            ChoreCompletion::id, ChoreCompletion::householdId,
        )
        validateCollection(
            "activity", snapshot.activityEvents, ActivityEvent::id, ActivityEvent::householdId,
        )
    }

    fun merge(
        local: HouseholdSnapshot,
        baseline: HouseholdSnapshot?,
        remote: HouseholdSnapshot?,
        // Preserve the original fail-closed behavior for callers that do not
        // explicitly identify a local-only baseline. Acknowledgement provenance
        // is supplied by SyncOutbox, including the zero sentinel.
        baselineAcknowledged: Boolean = baseline != null,
    ): HouseholdSnapshot {
        validateSnapshot(local, local.household.id)
        if (remote == null) return local
        validateSnapshot(remote, local.household.id)
        // A local-only baseline is still useful for diffing local and remote
        // values. Only missing-record validation depends on acknowledgement;
        // discarding the baseline would make a partial first upload look like
        // a concurrent edit and can discard a newer local change.
        val baselineForMerge = baseline
        validateSnapshotBoundaries(local, baseline, remote, baselineAcknowledged)
        val context = MergeContext(local, baselineForMerge, remote)
        val household = mergeValue(
            local = local.household,
            baseline = baselineForMerge?.household,
            remote = remote.household,
            key = key("households", local.household.id),
            context = context,
        ) ?: error("Merged household is missing")

        val members = mergeValues(
            local.members, baselineForMerge?.members, remote.members, "members", context,
        ) { it.id }
        val expenses = mergeValues(
            local.expenses, baselineForMerge?.expenses, remote.expenses, "expenses", context,
        ) { it.id }
        val recurringBills = mergeValues(
            local.recurringBills, baselineForMerge?.recurringBills, remote.recurringBills,
            "recurringBills", context,
        ) { it.id }
        val settlements = mergeValues(
            local.settlements, baselineForMerge?.settlements, remote.settlements, "settlements", context,
        ) { it.id }
        val chores = mergeValues(
            local.chores, baselineForMerge?.chores, remote.chores, "chores", context,
        ) { it.id }
        val awayPeriods = mergeValues(
            local.awayPeriods, baselineForMerge?.awayPeriods, remote.awayPeriods, "awayPeriods", context,
        ) { it.id }
        val choreCompletions = mergeValues(
            local.choreCompletions, baselineForMerge?.choreCompletions, remote.choreCompletions,
            "choreCompletions", context,
        ) { it.id }

        // A new local activity delta for a record that lost the conflict must
        // not be uploaded as though that edit won. Older history is retained.
        val baselineActivityIds = baselineForMerge?.activityEvents?.mapTo(mutableSetOf()) { it.id }.orEmpty()
        val retainedLocalActivity = local.activityEvents.filter { event ->
            val isNew = event.id !in baselineActivityIds
            val collection = activityCollection(event.entityType)
            !isNew || collection == null ||
                !context.isLocalConflict(key(collection, event.entityId))
        }
        val activityEvents = mergeValues(
            retainedLocalActivity, baselineForMerge?.activityEvents, remote.activityEvents,
            "activity", context,
        ) { it.id }

        return HouseholdSnapshot(
            household = household,
            members = members,
            expenses = expenses,
            recurringBills = recurringBills,
            settlements = settlements,
            chores = chores,
            awayPeriods = awayPeriods,
            choreCompletions = choreCompletions,
            activityEvents = activityEvents,
            serverTimestamps = context.timestamps(),
        )
    }

    /**
     * A missing acknowledged row is not a deletion token. The app uses soft
     * deletes for business records, and Firestore rules deny hard deletes, so
     * silently treating a partial snapshot as a deletion can resurrect or lose
     * financial history. Fail the sync and let the operator retry a complete
     * snapshot instead.
     */
    private fun validateSnapshotBoundaries(
        local: HouseholdSnapshot,
        baseline: HouseholdSnapshot?,
        remote: HouseholdSnapshot,
        baselineAcknowledged: Boolean,
    ) {
        require(local.household.id == remote.household.id) {
            "Remote snapshot belongs to a different household"
        }
        val householdId = local.household.id
        baseline?.let { validateSnapshot(it, householdId) }
        fun <T> validate(
            collection: String,
            localRecords: List<T>,
            baselineRecords: List<T>?,
            remoteRecords: List<T>,
            id: (T) -> String,
            household: (T) -> String,
        ) {
            require((localRecords + remoteRecords).all { household(it) == householdId }) {
                "$collection contains a record from another household"
            }
            baselineRecords?.let { acknowledged ->
                require(acknowledged.all { household(it) == householdId }) {
                    "$collection baseline contains a record from another household"
                }
                if (baselineAcknowledged) {
                    val localIds = localRecords.mapTo(mutableSetOf(), id)
                    val remoteIds = remoteRecords.mapTo(mutableSetOf(), id)
                    val missingRemote = acknowledged.map(id).filter { it !in remoteIds }
                    val missingLocal = acknowledged.map(id).filter { it !in localIds }
                    require(missingRemote.isEmpty()) {
                        "$collection snapshot is missing acknowledged records: ${missingRemote.joinToString()}"
                    }
                    require(missingLocal.isEmpty()) {
                        "$collection snapshot is missing local acknowledged records: ${missingLocal.joinToString()}"
                    }
                }
            }
        }
        validate("members", local.members, baseline?.members, remote.members, Member::id, Member::householdId)
        validate("expenses", local.expenses, baseline?.expenses, remote.expenses, Expense::id, Expense::householdId)
        validate(
            "recurringBills", local.recurringBills, baseline?.recurringBills, remote.recurringBills,
            RecurringBill::id, RecurringBill::householdId,
        )
        validate(
            "settlements", local.settlements, baseline?.settlements, remote.settlements,
            Settlement::id, Settlement::householdId,
        )
        validate("chores", local.chores, baseline?.chores, remote.chores, Chore::id, Chore::householdId)
        validate(
            "awayPeriods", local.awayPeriods, baseline?.awayPeriods, remote.awayPeriods,
            MemberAway::id, MemberAway::householdId,
        )
        validate(
            "choreCompletions", local.choreCompletions, baseline?.choreCompletions,
            remote.choreCompletions, ChoreCompletion::id, ChoreCompletion::householdId,
        )
        validate(
            "activity", local.activityEvents, baseline?.activityEvents, remote.activityEvents,
            ActivityEvent::id, ActivityEvent::householdId,
        )
    }

    private fun <T> mergeValues(
        local: List<T>,
        baseline: List<T>?,
        remote: List<T>,
        collection: String,
        context: MergeContext,
        id: (T) -> String,
    ): List<T> {
        val localById = local.associateBy(id)
        val baselineById = baseline.orEmpty().associateBy(id)
        val remoteById = remote.associateBy(id)
        val ids = LinkedHashSet<String>()
        ids += localById.keys
        ids += remoteById.keys
        return ids.mapNotNull { recordId ->
            mergeValue(
                local = localById[recordId],
                baseline = baselineById[recordId],
                remote = remoteById[recordId],
                key = key(collection, recordId),
                context = context,
            )
        }
    }

    private fun <T> mergeValue(
        local: T?,
        baseline: T?,
        remote: T?,
        key: String,
        context: MergeContext,
    ): T? {
        if (remote == null) {
            context.record(key, fromRemote = false)
            return local
        }
        if (local == null) {
            context.record(key, fromRemote = true)
            return remote
        }

        val localChanged = baseline == null || local != baseline
        val remoteChanged = baseline == null || remote != baseline
        val fromRemote = when {
            local == remote -> true
            !localChanged -> true
            !remoteChanged -> false
            else -> {
                val localTimestamp = context.local.serverTimestamps[key]
                    ?: context.baseline?.serverTimestamps?.get(key)
                val remoteTimestamp = context.remote.serverTimestamps[key]
                remoteTimestamp != null &&
                    (localTimestamp == null || remoteTimestamp >= localTimestamp)
            }
        }
        if (localChanged && remoteChanged && local != remote && fromRemote) {
            context.localConflict(key)
        }
        context.record(key, fromRemote)
        return if (fromRemote) remote else local
    }

    private fun activityCollection(entityType: String): String? = when (entityType) {
        "HOUSEHOLD" -> "households"
        "MEMBER" -> "members"
        "EXPENSE" -> "expenses"
        "RECURRING_BILL" -> "recurringBills"
        "SETTLEMENT" -> "settlements"
        "CHORE" -> "chores"
        "AWAY_PERIOD" -> "awayPeriods"
        "CHORE_COMPLETION" -> "choreCompletions"
        else -> null
    }

    private fun key(collection: String, id: String): String = "$collection:$id"

    private class MergeContext(
        val local: HouseholdSnapshot,
        val baseline: HouseholdSnapshot?,
        val remote: HouseholdSnapshot,
    ) {
        private val presentKeys = mutableSetOf<String>()
        private val remoteSelected = mutableMapOf<String, Boolean>()
        private val localConflicts = mutableSetOf<String>()

        fun localConflict(key: String) {
            localConflicts += key
        }

        fun isLocalConflict(key: String): Boolean = key in localConflicts

        fun record(key: String, fromRemote: Boolean) {
            presentKeys += key
            remoteSelected[key] = fromRemote
        }

        fun timestamps(): Map<String, Long> {
            val result = mutableMapOf<String, Long>()
            presentKeys.forEach { key ->
                val timestamp = if (remoteSelected[key] == true) {
                    remote.serverTimestamps[key]
                        ?: local.serverTimestamps[key]
                        ?: baseline?.serverTimestamps?.get(key)
                } else {
                    local.serverTimestamps[key] ?: baseline?.serverTimestamps?.get(key)
                }
                if (timestamp != null) result[key] = timestamp
            }
            return result
        }
    }
}
