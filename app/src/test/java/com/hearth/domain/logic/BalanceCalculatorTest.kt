package com.hearth.domain.logic

import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Expense
import com.hearth.domain.model.Settlement
import org.junit.Assert.assertEquals
import org.junit.Test

class BalanceCalculatorTest {

    private val members = listOf("alex", "sam")

    private fun expense(
        paidBy: String,
        amountMinor: Long,
        split: List<String> = members,
        deletedAt: Long? = null,
    ) = Expense(
        id = "e1",
        householdId = "h1",
        title = "Groceries",
        amountMinor = amountMinor,
        currencyCode = CurrencyCode.USD,
        paidByMemberId = paidBy,
        splitMemberIds = split,
        dateEpochMillis = 0L,
        createdAt = 0L,
        updatedAt = 0L,
        deletedAt = deletedAt,
    )

    private fun settlement(
        from: String,
        to: String,
        amountMinor: Long,
        deletedAt: Long? = null,
    ) = Settlement(
        id = "s1",
        householdId = "h1",
        fromMemberId = from,
        toMemberId = to,
        amountMinor = amountMinor,
        currencyCode = CurrencyCode.USD,
        createdAt = 0L,
        updatedAt = 0L,
        deletedAt = deletedAt,
    )

    @Test
    fun `payer is credited and splitters debited`() {
        val balances = BalanceCalculator.computeBalances(
            expenses = listOf(expense(paidBy = "alex", amountMinor = 100L)),
            settlements = emptyList(),
            memberIds = members,
            currencyCode = CurrencyCode.USD,
        )
        val alex = balances.first { it.memberId == "alex" }
        val sam = balances.first { it.memberId == "sam" }
        assertEquals(50L, alex.balanceMinor)
        assertEquals(-50L, sam.balanceMinor)
        assertEquals(0L, balances.sumOf { it.balanceMinor })
    }

    @Test
    fun `settlement moves balance from debtor to creditor`() {
        val balances = BalanceCalculator.computeBalances(
            expenses = listOf(expense(paidBy = "alex", amountMinor = 100L)),
            settlements = listOf(settlement(from = "sam", to = "alex", amountMinor = 50L)),
            memberIds = members,
            currencyCode = CurrencyCode.USD,
        )
        assertEquals(0L, balances.first { it.memberId == "alex" }.balanceMinor)
        assertEquals(0L, balances.first { it.memberId == "sam" }.balanceMinor)
    }

    @Test
    fun `partial settlement leaves remainder`() {
        val balances = BalanceCalculator.computeBalances(
            expenses = listOf(expense(paidBy = "alex", amountMinor = 100L)),
            settlements = listOf(settlement(from = "sam", to = "alex", amountMinor = 20L)),
            memberIds = members,
            currencyCode = CurrencyCode.USD,
        )
        assertEquals(30L, balances.first { it.memberId == "alex" }.balanceMinor)
        assertEquals(-30L, balances.first { it.memberId == "sam" }.balanceMinor)
    }

    @Test
    fun `soft-deleted expenses and settlements are ignored`() {
        val balances = BalanceCalculator.computeBalances(
            expenses = listOf(
                expense(paidBy = "alex", amountMinor = 100L, deletedAt = 123L),
            ),
            settlements = listOf(
                settlement(from = "sam", to = "alex", amountMinor = 50L, deletedAt = 123L),
            ),
            memberIds = members,
            currencyCode = CurrencyCode.USD,
        )
        assertEquals(0L, balances.first { it.memberId == "alex" }.balanceMinor)
        assertEquals(0L, balances.first { it.memberId == "sam" }.balanceMinor)
    }

    @Test
    fun `balances sum to zero across multiple expenses`() {
        val balances = BalanceCalculator.computeBalances(
            expenses = listOf(
                expense(paidBy = "alex", amountMinor = 100L),
                expense(paidBy = "sam", amountMinor = 40L),
            ),
            settlements = emptyList(),
            memberIds = members,
            currencyCode = CurrencyCode.USD,
        )
        assertEquals(0L, balances.sumOf { it.balanceMinor })
        // Alex: +100 -50 (first expense) -20 (second share) = +30.
        // Sam: -50 +40 -20 = -30.
        assertEquals(30L, balances.first { it.memberId == "alex" }.balanceMinor)
        assertEquals(-30L, balances.first { it.memberId == "sam" }.balanceMinor)
    }

    @Test
    fun `totalSpentMinor sums non-deleted expenses`() {
        val total = BalanceCalculator.totalSpentMinor(
            listOf(
                expense(paidBy = "alex", amountMinor = 100L),
                expense(paidBy = "sam", amountMinor = 40L),
                expense(paidBy = "sam", amountMinor = 999L, deletedAt = 1L),
            ),
        )
        assertEquals(140L, total)
    }
}
