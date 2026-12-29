package com.hearth.domain.logic

import com.hearth.domain.model.ActivityEvent
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Expense
import com.hearth.domain.model.Household
import com.hearth.domain.model.HouseholdSnapshot
import com.hearth.domain.model.SplitMode
import org.junit.Assert.assertEquals
import org.junit.Test

class SyncMergerTest {

    @Test
    fun `offline edit survives an unchanged remote record`() {
        val baseline = snapshot(expense(amount = 100L), serverTimestamp = 10L)
        val local = baseline.copy(
            expenses = listOf(expense(amount = 175L)),
            serverTimestamps = mapOf("expenses:expense-1" to 10L),
        )
        val remote = baseline.copy(serverTimestamps = mapOf("expenses:expense-1" to 10L))

        val merged = SyncMerger.merge(local, baseline, remote)

        assertEquals(175L, merged.expenses.single().amountMinor)
        assertEquals(10L, merged.serverTimestamps.getValue("expenses:expense-1"))
    }

    @Test
    fun `newer remote server timestamp wins a concurrent edit`() {
        val baseline = snapshot(expense(amount = 100L), serverTimestamp = 10L)
        val local = baseline.copy(
            expenses = listOf(expense(amount = 175L)),
            serverTimestamps = mapOf("expenses:expense-1" to 10L),
        )
        val remote = baseline.copy(
            expenses = listOf(expense(amount = 300L)),
            serverTimestamps = mapOf("expenses:expense-1" to 11L),
        )

        val merged = SyncMerger.merge(local, baseline, remote)

        assertEquals(300L, merged.expenses.single().amountMinor)
        assertEquals(11L, merged.serverTimestamps.getValue("expenses:expense-1"))
    }

    @Test
    fun `remote edit and local-only record are merged together`() {
        val baseline = snapshot(expense(amount = 100L), serverTimestamp = 10L)
        val localOnly = expense(id = "expense-local", amount = 50L)
        val local = baseline.copy(
            expenses = baseline.expenses + localOnly,
            serverTimestamps = mapOf("expenses:expense-1" to 10L),
        )
        val remote = baseline.copy(
            expenses = listOf(expense(amount = 300L)),
            serverTimestamps = mapOf("expenses:expense-1" to 11L),
        )

        val merged = SyncMerger.merge(local, baseline, remote)

        assertEquals(setOf("expense-1", "expense-local"), merged.expenses.map { it.id }.toSet())
        assertEquals(300L, merged.expenses.first { it.id == "expense-1" }.amountMinor)
        assertEquals(50L, merged.expenses.first { it.id == "expense-local" }.amountMinor)
    }

    @Test
    fun `lost concurrent edit does not leave a new activity delta`() {
        val baseline = snapshot(expense(amount = 100L), serverTimestamp = 10L)
        val localEvent = ActivityEvent(
            id = "activity-local",
            householdId = "household-1",
            actorUid = "user-1",
            actorMemberId = "member-1",
            action = "UPDATED",
            entityType = "EXPENSE",
            entityId = "expense-1",
            summary = "User updated Groceries",
            createdAt = 3L,
        )
        val local = baseline.copy(
            expenses = listOf(expense(amount = 175L)),
            activityEvents = listOf(localEvent),
            serverTimestamps = mapOf("expenses:expense-1" to 10L),
        )
        val remote = baseline.copy(
            expenses = listOf(expense(amount = 300L)),
            serverTimestamps = mapOf("expenses:expense-1" to 11L),
        )

        val merged = SyncMerger.merge(local, baseline, remote)

        assertEquals(300L, merged.expenses.single().amountMinor)
        assertEquals(0, merged.activityEvents.size)
    }

    private fun snapshot(expense: Expense, serverTimestamp: Long): HouseholdSnapshot =
        HouseholdSnapshot(
            household = Household(
                id = "household-1",
                name = "Maple Street",
                currencyCode = CurrencyCode.ETB,
                createdAt = 1L,
                updatedAt = 1L,
            ),
            expenses = listOf(expense),
            serverTimestamps = mapOf("expenses:${expense.id}" to serverTimestamp),
        )

    private fun expense(id: String = "expense-1", amount: Long): Expense = Expense(
        id = id,
        householdId = "household-1",
        title = "Groceries",
        amountMinor = amount,
        currencyCode = CurrencyCode.ETB,
        paidByMemberId = "member-1",
        splitMemberIds = listOf("member-1"),
        splitMode = SplitMode.EQUAL,
        dateEpochMillis = 2L,
        createdAt = 1L,
        updatedAt = 2L,
    )
}
