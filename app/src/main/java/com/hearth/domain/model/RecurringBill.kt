package com.hearth.domain.model

import kotlinx.serialization.Serializable

/**
 * A recurring expense template. Generated occurrences are separate Expense
 * rows with deterministic recurrence keys, so reopening the app is idempotent.
 */
@Serializable
data class RecurringBill(
    val id: String,
    val householdId: String,
    val title: String,
    val amountMinor: Long,
    val currencyCode: CurrencyCode,
    val paidByMemberId: String,
    val splitMemberIds: List<String>,
    val splitAmountsMinor: List<Long>,
    val splitMode: SplitMode,
    val category: String?,
    val note: String?,
    val startDateEpochMillis: Long,
    val frequency: RecurrenceFrequency,
    val customIntervalDays: Int?,
    val nextDueAt: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    /** Null means the template can generate occurrences. */
    val stoppedAt: Long? = null,
) {
    val isDeleted: Boolean get() = deletedAt != null
    val isStopped: Boolean get() = stoppedAt != null
    val isActive: Boolean get() = !isDeleted && !isStopped
}
