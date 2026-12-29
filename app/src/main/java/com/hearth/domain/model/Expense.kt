package com.hearth.domain.model

import kotlinx.serialization.Serializable

/**
 * A shared expense. [amountMinor] is in minor units, never Float/Double.
 * [splitMemberIds] and [splitAmountsMinor] use the same stable member order.
 * Empty [splitAmountsMinor] denotes a legacy equal-split row.
 */
@Serializable
data class Expense(
    val id: String,
    val householdId: String,
    val title: String,
    val amountMinor: Long,
    val currencyCode: CurrencyCode,
    val paidByMemberId: String,
    val splitMemberIds: List<String>,
    val splitAmountsMinor: List<Long> = emptyList(),
    val splitMode: SplitMode = SplitMode.EQUAL,
    val category: String? = null,
    val note: String? = null,
    /** When the expense occurred, epoch millis. */
    val dateEpochMillis: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    /** Stable template/date key used by recurring-bill generation. */
    val recurrenceKey: String? = null,
) {
    val isDeleted: Boolean get() = deletedAt != null
    val money: Money get() = Money(amountMinor, currencyCode)

    /** Exact stored shares, with a safe fallback for pre-Phase-3 rows. */
    fun exactShares(): List<SplitShare> {
        if (splitMemberIds.isEmpty()) return emptyList()
        if (splitAmountsMinor.size == splitMemberIds.size &&
            splitAmountsMinor.isNotEmpty() &&
            splitAmountsMinor.sum() == amountMinor
        ) {
            return splitMemberIds.mapIndexed { index, memberId ->
                SplitShare(memberId, splitAmountsMinor[index])
            }
        }
        return com.hearth.domain.logic.SplitCalculator.splitEqual(amountMinor, splitMemberIds)
    }
}
