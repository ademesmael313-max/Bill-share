package com.hearth.domain.logic

import com.hearth.domain.model.Balance
import com.hearth.domain.model.BalanceBreakdown
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Expense
import com.hearth.domain.model.Settlement
import java.math.BigInteger

/**
 * Fair-split balances. Pure Kotlin, no Android imports.
 *
 * Sign convention (see [Balance]): positive = owed, negative = owes.
 * For an expense, the payer is credited the full amount and each participant
 * is debited their exact share. A payment made by a debtor is added back to
 * that debtor; a payment received by a creditor is subtracted from that
 * creditor. Thus every active expense and settlement contributes zero in total.
 */
object BalanceCalculator {

    fun computeBalances(
        expenses: List<Expense>,
        settlements: List<Settlement>,
        memberIds: List<String>,
        currencyCode: CurrencyCode,
    ): List<Balance> = computeBreakdowns(
        expenses = expenses,
        settlements = settlements,
        memberIds = memberIds,
        currencyCode = currencyCode,
    ).map { breakdown ->
        Balance(
            memberId = breakdown.memberId,
            balanceMinor = breakdown.balanceMinor,
            currencyCode = currencyCode,
        )
    }

    /** Returns paid, share, and settlement components for each member. */
    fun computeBreakdowns(
        expenses: List<Expense>,
        settlements: List<Settlement>,
        memberIds: List<String>,
        currencyCode: CurrencyCode,
    ): List<BalanceBreakdown> {
        require(memberIds.distinct().size == memberIds.size) {
            "Member ids must be unique"
        }
        val knownMembers = memberIds.toSet()
        val paid = mutableMapOf<String, Long>()
        val owedShares = mutableMapOf<String, Long>()
        val paymentsMade = mutableMapOf<String, Long>()
        val paymentsReceived = mutableMapOf<String, Long>()
        memberIds.forEach { id ->
            paid[id] = 0L
            owedShares[id] = 0L
            paymentsMade[id] = 0L
            paymentsReceived[id] = 0L
        }

        expenses.forEach { expense ->
            if (expense.isDeleted) return@forEach
            require(expense.amountMinor >= 0L) { "Expense amount cannot be negative" }
            requireKnownMember(expense.paidByMemberId, knownMembers, "Expense payer")
            paid.add(expense.paidByMemberId, expense.amountMinor)
            expense.exactShares().forEach { share ->
                requireKnownMember(share.memberId, knownMembers, "Expense participant")
                owedShares.add(share.memberId, share.amountMinor)
            }
        }

        settlements.forEach { settlement ->
            if (settlement.isDeleted) return@forEach
            require(settlement.amountMinor >= 0L) { "Settlement amount cannot be negative" }
            requireKnownMember(settlement.fromMemberId, knownMembers, "Payment sender")
            requireKnownMember(settlement.toMemberId, knownMembers, "Payment recipient")
            paymentsMade.add(settlement.fromMemberId, settlement.amountMinor)
            paymentsReceived.add(settlement.toMemberId, settlement.amountMinor)
        }

        val breakdowns = memberIds.map { id ->
            BalanceBreakdown(
                memberId = id,
                paidMinor = paid[id] ?: 0L,
                owedShareMinor = owedShares[id] ?: 0L,
                paymentsMadeMinor = paymentsMade[id] ?: 0L,
                paymentsReceivedMinor = paymentsReceived[id] ?: 0L,
                currencyCode = currencyCode,
            )
        }
        requireZeroSum(breakdowns)
        return breakdowns
    }

    /** Total spent across all non-deleted expenses, in minor units. */
    fun totalSpentMinor(expenses: List<Expense>): Long =
        expenses.filter { !it.isDeleted }.sumOf { it.amountMinor }

    private fun MutableMap<String, Long>.add(memberId: String, amountMinor: Long) {
        this[memberId] = (this[memberId] ?: 0L) + amountMinor
    }

    private fun requireKnownMember(memberId: String, knownMembers: Set<String>, label: String) {
        require(memberId in knownMembers) { "$label references unknown member: $memberId" }
    }

    /** Use integer arithmetic so even extreme Long values cannot hide an imbalance. */
    private fun requireZeroSum(breakdowns: List<BalanceBreakdown>) {
        val total = breakdowns.fold(BigInteger.ZERO) { sum, breakdown ->
            sum.add(BigInteger.valueOf(breakdown.balanceMinor))
        }
        require(total == BigInteger.ZERO) { "Household balances must sum to zero" }
    }
}
