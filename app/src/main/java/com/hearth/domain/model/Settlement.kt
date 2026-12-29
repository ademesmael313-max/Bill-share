package com.hearth.domain.model

/**
 * A settle-up payment: [fromMemberId] paid [toMemberId] [amountMinor].
 * Settlements are logged so balances can be audited.
 */
data class Settlement(
    val id: String,
    val householdId: String,
    val fromMemberId: String,
    val toMemberId: String,
    val amountMinor: Long,
    val currencyCode: CurrencyCode,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
) {
    val isDeleted: Boolean get() = deletedAt != null
    val money: Money get() = Money(amountMinor, currencyCode)
}
