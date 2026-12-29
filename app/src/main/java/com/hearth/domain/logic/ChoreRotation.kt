package com.hearth.domain.logic

/**
 * Recurring chore rotation. Pure Kotlin, no Android imports.
 */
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

    /**
     * Next due time after a completion at [completedAtEpochMillis].
     * @throws IllegalArgumentException if [frequencyDays] < 1.
     */
    fun nextDueAt(completedAtEpochMillis: Long, frequencyDays: Int): Long {
        require(frequencyDays >= 1) { "frequencyDays must be >= 1, was $frequencyDays" }
        return completedAtEpochMillis + frequencyDays * MILLIS_PER_DAY
    }

    /** True if [nextDueAtEpochMillis] is due at [nowEpochMillis] (due or overdue). */
    fun isDue(nextDueAtEpochMillis: Long?, nowEpochMillis: Long): Boolean =
        nextDueAtEpochMillis != null && nowEpochMillis >= nextDueAtEpochMillis
}
