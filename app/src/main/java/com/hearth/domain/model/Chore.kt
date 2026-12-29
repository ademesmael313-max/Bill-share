package com.hearth.domain.model

import kotlinx.serialization.Serializable

/**
 * A recurring chore with automatic round-robin rotation.
 *
 * [rotationOrder] is the stable turn order. [participants] is retained as an
 * explicit creation field for new records; legacy rows may leave it empty and
 * use [rotationOrder] instead. Dates are epoch millis.
 */
@Serializable
data class Chore(
    val id: String,
    val householdId: String,
    val title: String,
    /** Days between occurrences. Must be >= 1. */
    val frequencyDays: Int,
    val assignedMemberId: String,
    val rotationOrder: List<String>,
    val lastCompletedAt: Long? = null,
    val nextDueAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    /** Icon code used by the chore UI. */
    val icon: String = "chore",
    val participants: List<String> = emptyList(),
    val startDateEpochMillis: Long = 0L,
    /** Effort is intentionally small and constrained to 1, 2, or 3. */
    val effortPoints: Int = 1,
) {
    val isDeleted: Boolean get() = deletedAt != null
    val effectiveParticipants: List<String>
        get() = participants.ifEmpty { rotationOrder }
    val effectiveRotationOrder: List<String>
        get() = rotationOrder.ifEmpty { participants }
    val effectiveStartDateEpochMillis: Long
        get() = if (startDateEpochMillis > 0L) {
            startDateEpochMillis
        } else {
            nextDueAt ?: createdAt
        }
    val name: String get() = title
}
