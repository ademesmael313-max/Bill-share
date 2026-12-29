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

    /**
     * Exact stored shares. Only an empty list is a legacy equal-split row;
     * malformed or overflowing shares are rejected rather than silently
     * changing the financial meaning of an existing expense.
     */
    fun exactShares(): List<SplitShare> {
        require(amountMinor >= 0L) { "Expense amount cannot be negative" }
        require(splitMemberIds.isNotEmpty()) { "Expense requires at least one participant" }
        require(splitMemberIds.distinct().size == splitMemberIds.size) {
            "Expense participants must be unique"
        }
        if (splitAmountsMinor.isEmpty()) {
            return com.hearth.domain.logic.SplitCalculator.splitEqual(amountMinor, splitMemberIds)
        }
        require(splitAmountsMinor.size == splitMemberIds.size) {
            "Expense shares must match the participant count"
        }
        require(splitAmountsMinor.all { it >= 0L }) { "Expense shares cannot be negative" }
        require(MoneyMath.sum(splitAmountsMinor) == amountMinor) {
            "Expense shares must exactly equal the total"
        }
        return splitMemberIds.mapIndexed { index, memberId ->
            SplitShare(memberId, splitAmountsMinor[index])
        }
    }
}
