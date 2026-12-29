package com.hearth.domain.model

/**
 * A household with members sharing expenses and chores.
 * Every record has a UUID, createdAt, updatedAt and deletedAt (soft delete).
 */
data class Household(
    val id: String,
    val name: String,
    val currencyCode: CurrencyCode,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
) {
    val isDeleted: Boolean get() = deletedAt != null
}
