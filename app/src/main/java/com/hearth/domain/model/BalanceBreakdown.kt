package com.hearth.domain.model

/**
 * The components behind one member's net balance.
 *
 * Positive balance means the member is owed money. Payments made reduce a
 * debtor's negative balance; payments received reduce a creditor's positive
 * balance.
 */
data class BalanceBreakdown(
    val memberId: String,
    val paidMinor: Long,
    val owedShareMinor: Long,
    val paymentsMadeMinor: Long,
    val paymentsReceivedMinor: Long,
    val currencyCode: CurrencyCode,
) {
    val balanceMinor: Long
        get() = MoneyMath.balance(
            paid = paidMinor,
            owedShare = owedShareMinor,
            paymentsMade = paymentsMadeMinor,
            paymentsReceived = paymentsReceivedMinor,
        )
}
