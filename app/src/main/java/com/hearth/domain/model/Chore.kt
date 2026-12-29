package com.hearth.domain.model

/**
 * A recurring chore with automatic rotation.
 * [rotationOrder] lists member ids in rotation order; the current assignee
 * is [assignedMemberId]. [nextDueAt] is epoch millis, null if never scheduled.
 */
data class Chore(
    val id: String,
    val householdId: String,
    val title: String,
    /** Days between completions. Must be >= 1. */
    val frequencyDays: Int,
    val assignedMemberId: String,
    val rotationOrder: List<String>,
    val lastCompletedAt: Long? = null,
    val nextDueAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
) {
    val isDeleted: Boolean get() = deletedAt != null
}
