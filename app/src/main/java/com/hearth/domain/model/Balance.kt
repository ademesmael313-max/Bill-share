package com.hearth.domain.model

/**
 * Net balance for one member.
 *
 * Positive [balanceMinor] means the member is owed money (creditor).
 * Negative means the member owes money (debtor). Zero means settled.
 */
data class Balance(
    val memberId: String,
    val balanceMinor: Long,
    val currencyCode: CurrencyCode,
) {
    val money: Money get() = Money(balanceMinor, currencyCode)
    val isSettled: Boolean get() = balanceMinor == 0L
    val isOwed: Boolean get() = balanceMinor > 0L
    val isOwing: Boolean get() = balanceMinor < 0L
}
