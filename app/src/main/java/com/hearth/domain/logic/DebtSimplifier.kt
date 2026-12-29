package com.hearth.domain.logic

import com.hearth.domain.model.Balance
import com.hearth.domain.model.DebtPayment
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

        val remaining = balances.map { it.balanceMinor }.toMutableList()
        val payments = mutableListOf<DebtPayment>()

        while (true) {
            var debtorIndex = -1
            var creditorIndex = -1
            remaining.indices.forEach { index ->
                val value = remaining[index]
                if (value < 0L &&
                    (debtorIndex < 0 || value < remaining[debtorIndex])
                ) {
                    debtorIndex = index
                }
                if (value > 0L &&
                    (creditorIndex < 0 || value > remaining[creditorIndex])
                ) {
                    creditorIndex = index
                }
            }
            if (debtorIndex < 0 || creditorIndex < 0) break

            val debtorBefore = remaining[debtorIndex]
            val creditorBefore = remaining[creditorIndex]
            val amount = minOf(-debtorBefore, creditorBefore)
            if (amount <= 0L) break
            val debtorAfter = debtorBefore + amount
            val creditorAfter = creditorBefore - amount
            remaining[debtorIndex] = debtorAfter
            remaining[creditorIndex] = creditorAfter
            payments += DebtPayment(
                fromMemberId = memberIds[debtorIndex],
                toMemberId = memberIds[creditorIndex],
                amountMinor = amount,
                debtorBalanceBefore = debtorBefore,
                creditorBalanceBefore = creditorBefore,
                debtorBalanceAfter = debtorAfter,
                creditorBalanceAfter = creditorAfter,
            )
            // Each iteration settles at least one side completely.
            require(payments.size < balances.size) { "Debt simplification did not converge" }
        }
        require(remaining.all { it == 0L }) { "Debt simplification left a non-zero balance" }
        return payments
    }
}
