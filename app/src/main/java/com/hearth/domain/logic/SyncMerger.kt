package com.hearth.domain.logic

import com.hearth.domain.model.HouseholdSnapshot

/**
 * Three-way snapshot merge used by the Firestore transport.
 *
 * The baseline is the last acknowledged snapshot. A local edit is uploaded
 * when the corresponding remote record has not changed. If both sides changed
 * the same record, the Firestore server timestamp decides; device clocks are
 * never used for conflict resolution.
 */
object SyncMerger {

    fun merge(
        local: HouseholdSnapshot,
        baseline: HouseholdSnapshot?,
        remote: HouseholdSnapshot?,
    ): HouseholdSnapshot {
        if (remote == null) return local
        val context = MergeContext(local, baseline, remote)
        val household = mergeValue(
            local = local.household,
            baseline = baseline?.household,
            remote = remote.household,
            key = key("households", local.household.id),
            context = context,
        ) ?: error("Merged household is missing")

        val members = mergeValues(
            local.members, baseline?.members, remote.members, "members", context,
        ) { it.id }
        val expenses = mergeValues(
            local.expenses, baseline?.expenses, remote.expenses, "expenses", context,
        ) { it.id }
        val recurringBills = mergeValues(
            local.recurringBills, baseline?.recurringBills, remote.recurringBills,
            "recurringBills", context,
        ) { it.id }
        val settlements = mergeValues(
            local.settlements, baseline?.settlements, remote.settlements, "settlements", context,
        ) { it.id }
        val chores = mergeValues(
            local.chores, baseline?.chores, remote.chores, "chores", context,
        ) { it.id }
        val awayPeriods = mergeValues(
            local.awayPeriods, baseline?.awayPeriods, remote.awayPeriods, "awayPeriods", context,
        ) { it.id }
        val choreCompletions = mergeValues(
            local.choreCompletions, baseline?.choreCompletions, remote.choreCompletions,
            "choreCompletions", context,
        ) { it.id }

        // A new local activity delta for a record that lost the conflict must
        // not be uploaded as though that edit won. Older history is retained.
        val baselineActivityIds = baseline?.activityEvents?.mapTo(mutableSetOf()) { it.id }.orEmpty()
        val retainedLocalActivity = local.activityEvents.filter { event ->
            val isNew = event.id !in baselineActivityIds
            val collection = activityCollection(event.entityType)
            !isNew || collection == null ||
                !context.isLocalConflict(key(collection, event.entityId))
        }
        val activityEvents = mergeValues(
            retainedLocalActivity, baseline?.activityEvents, remote.activityEvents,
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
