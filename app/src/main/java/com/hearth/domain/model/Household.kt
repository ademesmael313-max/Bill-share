package com.hearth.domain.model

import kotlinx.serialization.Serializable

/**
 * A household with members sharing expenses and chores.
 * Every record has a UUID, createdAt, updatedAt and deletedAt (soft delete).
 */
@Serializable
data class Household(
    val id: String,
    val name: String,
    val currencyCode: CurrencyCode,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    /** Defaults keep records created by Phase 1 source-compatible. */
    val type: HouseholdType = HouseholdType.ROOMMATES,
) {
    val isDeleted: Boolean get() = deletedAt != null
    val householdType: HouseholdType get() = type
}
