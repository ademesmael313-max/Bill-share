package com.hearth.domain.model

/**
 * A shared expense. [amountMinor] is in minor units, never Float/Double.
 * [splitMemberIds] are the members sharing this expense equally.
 */
data class Expense(
    val id: String,
    val householdId: String,
    val title: String,
    val amountMinor: Long,
    val currencyCode: CurrencyCode,
    val paidByMemberId: String,
    val splitMemberIds: List<String>,
    val category: String? = null,
    /** When the expense occurred, epoch millis. */
    val dateEpochMillis: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
) {
    val isDeleted: Boolean get() = deletedAt != null
    val money: Money get() = Money(amountMinor, currencyCode)
}
