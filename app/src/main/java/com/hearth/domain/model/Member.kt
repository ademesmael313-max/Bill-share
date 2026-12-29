package com.hearth.domain.model

/**
 * A member of a household.
 */
data class Member(
    val id: String,
    val householdId: String,
    val name: String,
    /** Optional avatar tint as ARGB hex, e.g. "#B85C38". Null = auto. */
    val colorHex: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
) {
    val isDeleted: Boolean get() = deletedAt != null
}
