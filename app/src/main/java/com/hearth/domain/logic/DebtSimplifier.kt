package com.hearth.domain.logic

import com.hearth.domain.model.Balance
import com.hearth.domain.model.DebtPayment
import com.hearth.domain.model.MoneyMath
import java.math.BigInteger

/** Deterministic debt simplification using largest debtor/creditor matching. */
object DebtSimplifier {

    fun simplify(balances: List<Balance>): List<DebtPayment> {
        val memberIds = balances.map { it.memberId }
        require(memberIds.distinct().size == memberIds.size) {
            "Member ids must be unique"
        }
        val total = balances.fold(BigInteger.ZERO) { sum, balance ->
            sum.add(BigInteger.valueOf(balance.balanceMinor))
        }
        require(total == BigInteger.ZERO) { "Balances must sum to zero before simplifying" }
        if (balances.size < 2) return emptyList()

        // BigInteger intermediates make negation and subtraction safe even at
        // Long.MIN_VALUE. A payment that cannot fit the public Long model is
        // rejected explicitly instead of wrapping to a negative payment.
        val remaining = balances.map { BigInteger.valueOf(it.balanceMinor) }.toMutableList()
        val payments = mutableListOf<DebtPayment>()

        while (true) {
            var debtorIndex = -1
            var creditorIndex = -1
            remaining.indices.forEach { index ->
                val value = remaining[index]
                if (value.signum() < 0 &&
                    (debtorIndex < 0 || value < remaining[debtorIndex])
                ) {
                    debtorIndex = index
                }
                if (value.signum() > 0 &&
                    (creditorIndex < 0 || value > remaining[creditorIndex])
                ) {
                    creditorIndex = index
                }
            }
            if (debtorIndex < 0 || creditorIndex < 0) break

            val debtorBefore = remaining[debtorIndex]
            val creditorBefore = remaining[creditorIndex]
            val amount = minOf(debtorBefore.negate(), creditorBefore)
            if (amount.signum() <= 0) break
            val debtorAfter = debtorBefore.add(amount)
            val creditorAfter = creditorBefore.subtract(amount)
            remaining[debtorIndex] = debtorAfter
            remaining[creditorIndex] = creditorAfter
            payments += DebtPayment(
                fromMemberId = memberIds[debtorIndex],
                toMemberId = memberIds[creditorIndex],
                amountMinor = MoneyMath.exact(amount),
                debtorBalanceBefore = MoneyMath.exact(debtorBefore),
                creditorBalanceBefore = MoneyMath.exact(creditorBefore),
                debtorBalanceAfter = MoneyMath.exact(debtorAfter),
                creditorBalanceAfter = MoneyMath.exact(creditorAfter),
            )
            // Each iteration settles at least one side completely.
            require(payments.size < balances.size) { "Debt simplification did not converge" }
        }
        require(remaining.all { it.signum() == 0 }) { "Debt simplification left a non-zero balance" }
        return payments
    }
}
