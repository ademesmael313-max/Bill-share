package com.hearth.domain.model

import kotlinx.serialization.Serializable

/**
 * A settle-up payment: [fromMemberId] paid [toMemberId] [amountMinor].
 * Reversed payments remain in the log with an audit timestamp and reason.
 */
@Serializable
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
    val method: SettlementMethod = SettlementMethod.OTHER,
    /** Payment date; legacy rows use [createdAt] when this is zero. */
    val dateEpochMillis: Long = 0L,
    val note: String? = null,
    val reversedAt: Long? = null,
    val reversalReason: String? = null,
) {
    /** Includes both legacy soft deletes and explicit Phase 4 reversals. */
    val isDeleted: Boolean get() = deletedAt != null || reversedAt != null
    val isReversed: Boolean get() = reversedAt != null
    val isActive: Boolean get() = !isDeleted
    val effectiveDateEpochMillis: Long
        get() = if (dateEpochMillis == 0L) createdAt else dateEpochMillis
    val money: Money get() = Money(amountMinor, currencyCode)
}
