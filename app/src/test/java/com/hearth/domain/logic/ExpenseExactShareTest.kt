package com.hearth.domain.logic

import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Expense
import com.hearth.domain.model.SplitMode
import org.junit.Assert.assertEquals
import org.junit.Test

class ExpenseExactShareTest {

    @Test
    fun `balances use stored non equal shares`() {
        val expense = Expense(
            id = "e1",
            householdId = "h1",
            title = "Rent",
            amountMinor = 10_000L,
            currencyCode = CurrencyCode.USD,
            paidByMemberId = "a",
            splitMemberIds = listOf("a", "b", "c"),
            splitAmountsMinor = listOf(5_000L, 3_000L, 2_000L),
            splitMode = SplitMode.EXACT_AMOUNTS,
            dateEpochMillis = 0L,
            createdAt = 0L,
            updatedAt = 0L,
        )
        val balances = BalanceCalculator.computeBalances(
            expenses = listOf(expense),
            settlements = emptyList(),
            memberIds = listOf("a", "b", "c"),
            currencyCode = CurrencyCode.USD,
        )
        assertEquals(5_000L, balances[0].balanceMinor)
        assertEquals(-3_000L, balances[1].balanceMinor)
        assertEquals(-2_000L, balances[2].balanceMinor)
    }
}
