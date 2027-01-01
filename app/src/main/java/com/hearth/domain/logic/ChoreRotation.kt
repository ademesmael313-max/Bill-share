package com.hearth.domain.logic

import com.hearth.domain.model.Chore
import com.hearth.domain.model.MemberAway

/** The result of advancing one chore turn. */
data class ChoreRotationUpdate(
    val assignedMemberId: String,
    val nextDueAt: Long,
    val everyoneAway: Boolean,
    /** True when every participant is away or otherwise unavailable. */
    val everyoneUnavailable: Boolean = everyoneAway,
)

/** Pure round-robin chore rotation and date-independent turn rules. */
object ChoreRotation {

    private const val MILLIS_PER_DAY = 86_400_000L

    /**
     * Next assignee after [currentAssigneeId] in [rotationOrder], wrapping around.
     * Returns null if the order is empty. If the current assignee is not in the
     * order, returns the first member.
     */
    fun nextAssignee(currentAssigneeId: String, rotationOrder: List<String>): String? {
        if (rotationOrder.isEmpty()) return null
        val index = rotationOrder.indexOf(currentAssigneeId)
        if (index == -1) return rotationOrder.first()
        return rotationOrder[(index + 1) % rotationOrder.size]
    }

    /** Next due time after an action at [completedAtEpochMillis]. */
    fun nextDueAt(completedAtEpochMillis: Long, frequencyDays: Int): Long {
        require(frequencyDays >= 1) { "frequencyDays must be >= 1, was $frequencyDays" }
        return completedAtEpochMillis + frequencyDays * MILLIS_PER_DAY
    }

    /** True if [nextDueAtEpochMillis] is due at [nowEpochMillis] (due or overdue). */
    fun isDue(nextDueAtEpochMillis: Long?, nowEpochMillis: Long): Boolean =
        nextDueAtEpochMillis != null && nowEpochMillis >= nextDueAtEpochMillis

    /** True when the due instant is strictly before [nowEpochMillis]. */
    fun isOverdue(nextDueAtEpochMillis: Long?, nowEpochMillis: Long): Boolean =
        nextDueAtEpochMillis != null && nextDueAtEpochMillis < nowEpochMillis

    fun isAway(
        memberId: String,
        awayPeriods: List<MemberAway>,
        atEpochMillis: Long,
    ): Boolean = awayPeriods.any { it.memberId == memberId && it.contains(atEpochMillis) }

    /**
     * Selects the next available turn, skipping members who are away at the
     * occurrence date or in [unavailableMemberIds] (for example, removed or
     * archived members). Returns null when every participant is unavailable.
     *
     * The original order is retained while scanning so removing the current
     * assignee does not accidentally restart the cycle at its first member.
     */
    fun nextAvailableAssignee(
        currentAssigneeId: String,
        rotationOrder: List<String>,
        awayPeriods: List<MemberAway>,
        atEpochMillis: Long,
        unavailableMemberIds: Set<String> = emptySet(),
    ): String? {
        val order = rotationOrder.distinct()
        if (order.isEmpty()) return null
        val currentIndex = order.indexOf(currentAssigneeId)
        val startIndex = if (currentIndex == -1) 0 else (currentIndex + 1) % order.size
        repeat(order.size) { offset ->
            val candidate = order[(startIndex + offset) % order.size]
            if (candidate !in unavailableMemberIds &&
                !isAway(candidate, awayPeriods, atEpochMillis)
            ) return candidate
        }
        return null
    }

    /** Set-based convenience overload for callers that already resolved away members. */
    fun nextAvailableAssignee(
        currentAssigneeId: String,
        rotationOrder: List<String>,
        awayMemberIds: Set<String>,
        unavailableMemberIds: Set<String> = emptySet(),
    ): String? {
        val order = rotationOrder.distinct()
        if (order.isEmpty()) return null
        val currentIndex = order.indexOf(currentAssigneeId)
        val startIndex = if (currentIndex == -1) 0 else (currentIndex + 1) % order.size
        repeat(order.size) { offset ->
            val candidate = order[(startIndex + offset) % order.size]
            if (candidate !in awayMemberIds && candidate !in unavailableMemberIds) return candidate
        }
        return null
    }

    fun everyoneAway(
        rotationOrder: List<String>,
        awayPeriods: List<MemberAway>,
        atEpochMillis: Long,
    ): Boolean {
        val order = rotationOrder.distinct()
        return order.isNotEmpty() && order.all { isAway(it, awayPeriods, atEpochMillis) }
    }

    /** True when every participant is away or in [unavailableMemberIds]. */
    fun everyoneUnavailable(
        rotationOrder: List<String>,
        awayPeriods: List<MemberAway>,
        atEpochMillis: Long,
        unavailableMemberIds: Set<String> = emptySet(),
    ): Boolean {
        val order = rotationOrder.distinct()
        return order.isNotEmpty() && order.all {
            it in unavailableMemberIds || isAway(it, awayPeriods, atEpochMillis)
        }
    }

    /** Swaps two members' positions while preserving every other turn. */
    fun swapTurns(
        rotationOrder: List<String>,
        firstMemberId: String,
        secondMemberId: String,
    ): List<String> {
        val first = rotationOrder.indexOf(firstMemberId)
        val second = rotationOrder.indexOf(secondMemberId)
        if (first < 0 || second < 0 || first == second) return rotationOrder
        val result = rotationOrder.toMutableList()
        val value = result[first]
        result[first] = result[second]
        result[second] = value
        return result
    }

    /**
     * Advances a chore after DONE or SKIP. Rotation is based on the assigned
     * turn, not on a substitute's id, while history can record the substitute.
     * If everybody is unavailable, the current active assignee is retained when
     * possible to pause the rotation. An unavailable current assignee is never
     * retained; an empty id represents a paused chore with no replacement.
     */
    fun advanceTurn(
        chore: Chore,
        performedAtEpochMillis: Long,
        awayPeriods: List<MemberAway> = emptyList(),
        unavailableMemberIds: Set<String> = emptySet(),
    ): ChoreRotationUpdate {
        val nextDue = nextDueAt(performedAtEpochMillis, chore.frequencyDays)
        val order = chore.effectiveRotationOrder
        val householdAway = awayPeriods.filter { it.householdId == chore.householdId }
        val everyoneAway = everyoneAway(order, householdAway, nextDue)
        val everyoneUnavailable = everyoneUnavailable(
            order,
            householdAway,
            nextDue,
            unavailableMemberIds,
        )
        val available = nextAvailableAssignee(
            currentAssigneeId = chore.assignedMemberId,
            rotationOrder = order,
            awayPeriods = householdAway,
            atEpochMillis = nextDue,
            unavailableMemberIds = unavailableMemberIds,
        )
        val pausedAssignee = chore.assignedMemberId.takeIf {
            it !in unavailableMemberIds && (it in order || !everyoneUnavailable)
        }.orEmpty()
        return ChoreRotationUpdate(
            assignedMemberId = available ?: pausedAssignee,
            nextDueAt = nextDue,
            everyoneAway = everyoneAway,
            everyoneUnavailable = everyoneUnavailable,
        )
    }
}
