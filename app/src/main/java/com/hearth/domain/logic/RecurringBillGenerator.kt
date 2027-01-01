package com.hearth.domain.logic

import com.hearth.domain.model.Expense
import com.hearth.domain.model.RecurringBill
import java.time.LocalDate

/** The result of planning due occurrences without writing to Room. */
data class RecurringBillGeneration(
    val expenses: List<Expense>,
    val nextDueAt: Long,
    /** True when an inactive member makes the template unsafe to charge. */
    val skippedForInactiveMember: Boolean = false,
)

/**
 * Pure recurring-bill planning. The repository persists the returned rows in
 * one transaction; keeping this logic pure makes cross-device and midnight
 * behavior testable on a JVM.
 */
object RecurringBillGenerator {

    fun generate(
        bill: RecurringBill,
        today: LocalDate,
        nowEpochMillis: Long,
        activeMemberIds: Set<String>,
    ): RecurringBillGeneration {
        if (!bill.isActive) {
            return RecurringBillGeneration(emptyList(), bill.nextDueAt)
        }
        if (RecurrenceCalculator.fromEpochMillis(bill.nextDueAt).isAfter(today)) {
            return RecurringBillGeneration(emptyList(), bill.nextDueAt)
        }

        // Never drop an inactive person's share or silently re-split the
        // expense. Leave the due date in place so the template can be edited.
        val requiredMembers = bill.splitMemberIds + bill.paidByMemberId
        if (requiredMembers.any { it !in activeMemberIds }) {
            return RecurringBillGeneration(
                expenses = emptyList(),
                nextDueAt = bill.nextDueAt,
                skippedForInactiveMember = true,
            )
        }

        val expenses = mutableListOf<Expense>()
        var nextDueAt = bill.nextDueAt
        var guard = 0
        while (!RecurrenceCalculator.fromEpochMillis(nextDueAt).isAfter(today)) {
            val occurrenceDate = RecurrenceCalculator.fromEpochMillis(nextDueAt)
            val recurrenceKey = RecurrenceCalculator.recurrenceKey(bill.id, nextDueAt)
            val expense = Expense(
                // The recurrence key is stable across devices and restarts.
                // Using it as the primary key also makes insert-ignore idempotent.
                id = recurrenceKey,
                householdId = bill.householdId,
                title = bill.title,
                amountMinor = bill.amountMinor,
                currencyCode = bill.currencyCode,
                paidByMemberId = bill.paidByMemberId,
                splitMemberIds = bill.splitMemberIds,
                splitAmountsMinor = bill.splitAmountsMinor,
                splitMode = bill.splitMode,
                category = bill.category,
                note = bill.note,
                dateEpochMillis = RecurrenceCalculator.toEpochMillis(occurrenceDate),
                createdAt = nowEpochMillis,
                updatedAt = nowEpochMillis,
                recurrenceKey = recurrenceKey,
            )
            // Validate the financial invariant before any rows are returned.
            expense.exactShares()
            expenses += expense

            val following = RecurrenceCalculator.nextOccurrence(
                startDateEpochMillis = bill.startDateEpochMillis,
                previousOccurrenceEpochMillis = nextDueAt,
                frequency = bill.frequency,
                customIntervalDays = bill.customIntervalDays,
            )
            require(following > nextDueAt) { "Recurrence must advance" }
            nextDueAt = following
            guard += 1
            require(guard <= 10_000) { "Recurring bill generated too many occurrences" }
        }
        return RecurringBillGeneration(expenses, nextDueAt)
    }
}
