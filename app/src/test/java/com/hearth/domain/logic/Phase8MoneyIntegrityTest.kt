package com.hearth.domain.logic

import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Expense
import com.hearth.domain.model.Money
import com.hearth.domain.model.MoneyMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase8MoneyIntegrityTest {

    @Test(expected = ArithmeticException::class)
    fun `money addition cannot wrap`() {
        Money(Long.MAX_VALUE) + Money(1L)
    }

    @Test(expected = ArithmeticException::class)
    fun `minimum value cannot be negated`() {
        -Money(Long.MIN_VALUE)
    }

    @Test(expected = ArithmeticException::class)
    fun `absolute value cannot overflow`() {
        Money(Long.MIN_VALUE).abs()
    }

    @Test
    fun `absolute value has an explicit unrepresentable result`() {
        assertEquals(null, Money(Long.MIN_VALUE).absoluteOrNull())
    }

    @Test
    fun `checked sum handles values beyond Long without wrapping`() {
        val values = listOf(Long.MAX_VALUE, Long.MAX_VALUE)
        val error = runCatching { MoneyMath.sum(values) }.exceptionOrNull()
        assertTrue(error is ArithmeticException)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `malformed stored shares are not replaced with equal shares`() {
        expense(amount = 100L, shares = listOf(60L, 30L)).exactShares()
    }

    @Test(expected = IllegalArgumentException::class)
    fun `negative stored shares are rejected`() {
        expense(amount = 100L, shares = listOf(150L, -50L)).exactShares()
    }

    @Test(expected = IllegalArgumentException::class)
    fun `shares without participants are rejected`() {
        expense(amount = 100L, shares = listOf(100L, 0L))
            .copy(splitMemberIds = emptyList())
            .exactShares()
    }

    @Test
    fun `legacy empty shares still use equal splitting`() {
        val expense = expense(amount = 100L, shares = emptyList())
        assertEquals(listOf(50L, 50L), expense.exactShares().map { it.amountMinor })
    }

    @Test
    fun `ordinary balances remain exact`() {
        val expense = expense(amount = 100L, shares = listOf(60L, 40L))
        val balances = BalanceCalculator.computeBalances(
            expenses = listOf(expense),
            settlements = emptyList(),
            memberIds = listOf("a", "b"),
            currencyCode = CurrencyCode.USD,
        )
        assertEquals(listOf(40L, -40L), balances.map { it.balanceMinor })
    }

    private fun expense(amount: Long, shares: List<Long>) = Expense(
        id = "expense-1",
        householdId = "household-1",
        title = "Groceries",
        amountMinor = amount,
        currencyCode = CurrencyCode.USD,
        paidByMemberId = "a",
        splitMemberIds = listOf("a", "b"),
        splitAmountsMinor = shares,
        dateEpochMillis = 0L,
        createdAt = 0L,
        updatedAt = 0L,
    )
}
