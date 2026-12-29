package com.hearth.domain.model

/**
 * One suggested settlement and the balances used to explain its amount.
 * The before/after values let the UI show a concrete "why this amount?" breakdown.
 */
data class DebtPayment(
    val fromMemberId: String,
    val toMemberId: String,
    val amountMinor: Long,
    val debtorBalanceBefore: Long,
    val creditorBalanceBefore: Long,
    val debtorBalanceAfter: Long,
    val creditorBalanceAfter: Long,
) {
    val settlesDebtor: Boolean get() = debtorBalanceAfter == 0L
    val settlesCreditor: Boolean get() = creditorBalanceAfter == 0L
}
