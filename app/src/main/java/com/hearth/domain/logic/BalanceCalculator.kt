package com.hearth.domain.logic

import com.hearth.domain.model.Balance
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Expense
import com.hearth.domain.model.Settlement

/**
 * Fair-split balances. Pure Kotlin, no Android imports.
 *
 * Sign convention (see [Balance]): positive = owed, negative = owes.
 *
 * For each expense, the payer is credited the full amount and each splitter
 * is debited their stored exact share (legacy equal-split rows are supported).
 * For each settlement, the payer ([Settlement.fromMemberId])
 * is credited and the receiver ([Settlement.toMemberId]) is debited.
 *
 * Soft-deleted records must be filtered out by the caller.
 */
object BalanceCalculator {

    fun computeBalances(
        expenses: List<Expense>,
        settlements: List<Settlement>,
        memberIds: List<String>,
        currencyCode: CurrencyCode,
    ): List<Balance> {
        val totals = mutableMapOf<String, Long>().apply {
            memberIds.forEach { put(it, 0L) }
        }

        expenses.forEach { expense ->
            if (expense.isDeleted) return@forEach
            // Payer credited.
            totals[expense.paidByMemberId] = (totals[expense.paidByMemberId] ?: 0L) + expense.amountMinor
            // Splitters are debited their exact stored shares.
            expense.exactShares().forEach { share ->
                totals[share.memberId] = (totals[share.memberId] ?: 0L) - share.amountMinor
            }
        }

        settlements.forEach { settlement ->
            if (settlement.isDeleted) return@forEach
            totals[settlement.fromMemberId] =
                (totals[settlement.fromMemberId] ?: 0L) + settlement.amountMinor
            totals[settlement.toMemberId] =
                (totals[settlement.toMemberId] ?: 0L) - settlement.amountMinor
        }

        return memberIds.map { id ->
            Balance(
                memberId = id,
                balanceMinor = totals[id] ?: 0L,
                currencyCode = currencyCode,
            )
        }
    }

    /** Total spent across all (non-deleted) expenses, in minor units. */
    fun totalSpentMinor(expenses: List<Expense>): Long =
        expenses.filter { !it.isDeleted }.sumOf { it.amountMinor }
}
