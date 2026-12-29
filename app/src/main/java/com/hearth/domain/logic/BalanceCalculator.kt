package com.hearth.domain.logic

import com.hearth.domain.model.Balance
import com.hearth.domain.model.BalanceBreakdown
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Expense
import com.hearth.domain.model.MoneyMath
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
        val paid = mutableMapOf<String, BigInteger>()
        val owedShares = mutableMapOf<String, BigInteger>()
        val paymentsMade = mutableMapOf<String, BigInteger>()
        val paymentsReceived = mutableMapOf<String, BigInteger>()
        memberIds.forEach { id ->
            paid[id] = BigInteger.ZERO
            owedShares[id] = BigInteger.ZERO
            paymentsMade[id] = BigInteger.ZERO
            paymentsReceived[id] = BigInteger.ZERO
        }

        expenses.forEach { expense ->
            if (expense.isDeleted) return@forEach
            require(expense.amountMinor >= 0L) { "Expense amount cannot be negative" }
            require(expense.currencyCode == currencyCode) {
                "Expense currency must match the household currency"
            }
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
            require(settlement.currencyCode == currencyCode) {
                "Settlement currency must match the household currency"
            }
            requireKnownMember(settlement.fromMemberId, knownMembers, "Payment sender")
            requireKnownMember(settlement.toMemberId, knownMembers, "Payment recipient")
            require(settlement.fromMemberId != settlement.toMemberId) {
                "Payment sender and recipient must differ"
            }
            paymentsMade.add(settlement.fromMemberId, settlement.amountMinor)
            paymentsReceived.add(settlement.toMemberId, settlement.amountMinor)
        }

        val breakdowns = memberIds.map { id ->
            val paidValue = paid[id] ?: BigInteger.ZERO
            val owedValue = owedShares[id] ?: BigInteger.ZERO
            val madeValue = paymentsMade[id] ?: BigInteger.ZERO
            val receivedValue = paymentsReceived[id] ?: BigInteger.ZERO
            // Check the intermediate result before exposing a Long balance.
            MoneyMath.exact(
                paidValue.subtract(owedValue).add(madeValue).subtract(receivedValue),
            )
            BalanceBreakdown(
                memberId = id,
                paidMinor = MoneyMath.exact(paidValue),
                owedShareMinor = MoneyMath.exact(owedValue),
                paymentsMadeMinor = MoneyMath.exact(madeValue),
                paymentsReceivedMinor = MoneyMath.exact(receivedValue),
                currencyCode = currencyCode,
            )
        }
        requireZeroSum(breakdowns)
        return breakdowns
    }

    /** Total spent across all non-deleted expenses, in minor units. */
    fun totalSpentMinor(expenses: List<Expense>): Long = MoneyMath.sum(
        expenses.filter { !it.isDeleted }.map { it.amountMinor },
    )

    private fun MutableMap<String, BigInteger>.add(memberId: String, amountMinor: Long) {
        val current = this[memberId] ?: BigInteger.ZERO
        this[memberId] = current.add(BigInteger.valueOf(amountMinor))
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
