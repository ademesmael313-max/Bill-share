package com.hearth.domain.model

import java.time.Instant
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.ZoneOffset

/** An inclusive calendar-date range during which a household member is away. */
@Serializable
data class MemberAway(
    val id: String,
    val householdId: String,
    val memberId: String,
    val startDateEpochMillis: Long,
    val endDateEpochMillis: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
) {
    val isDeleted: Boolean get() = deletedAt != null

    /** Date pickers store midnight; include the whole end date, not just midnight. */
    fun contains(epochMillis: Long): Boolean {
        if (isDeleted) return false
        val date = LocalDate.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneOffset.UTC)
        val start = LocalDate.ofInstant(Instant.ofEpochMilli(startDateEpochMillis), ZoneOffset.UTC)
        val end = LocalDate.ofInstant(Instant.ofEpochMilli(endDateEpochMillis), ZoneOffset.UTC)
        return !date.isBefore(start) && !date.isAfter(end)
    }
}
