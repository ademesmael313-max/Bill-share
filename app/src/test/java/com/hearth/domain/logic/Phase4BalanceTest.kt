package com.hearth.domain.logic

import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Expense
import com.hearth.domain.model.Settlement
import org.junit.Assert.assertEquals
import org.junit.Test

class Phase4BalanceTest {

    private val members = listOf("A", "B", "C")

    private fun expense(
        id: String,
        paidBy: String,
        amountMinor: Long,
        split: List<String>,
    ) = Expense(
        id = id,
        householdId = "household",
        title = "Shared expense",
        amountMinor = amountMinor,
        currencyCode = CurrencyCode.USD,
        paidByMemberId = paidBy,
        splitMemberIds = split,
        splitAmountsMinor = SplitCalculator.splitEqual(amountMinor, split).map { it.amountMinor },
        dateEpochMillis = 0L,
        createdAt = 0L,
        updatedAt = 0L,
    )

    private fun settlement(
        id: String,
        from: String,
        to: String,
        amountMinor: Long,
        reversedAt: Long? = null,
    ) = Settlement(
        id = id,
        householdId = "household",
        fromMemberId = from,
        toMemberId = to,
        amountMinor = amountMinor,
        currencyCode = CurrencyCode.USD,
        createdAt = 100L,
        updatedAt = 100L,
        reversedAt = reversedAt,
    )

    private fun requestedExpenses() = listOf(
        // 90.00 and 30.00 major units, stored exactly in minor units.
        expense("expense-a", "A", 9000L, members),
        expense("expense-b", "B", 3000L, listOf("B", "C")),
    )

    @Test
    fun `requested A B C scenario produces expected balances and suggestions`() {
        val balances = BalanceCalculator.computeBalances(
            expenses = requestedExpenses(),
            settlements = emptyList(),
            memberIds = members,
            currencyCode = CurrencyCode.USD,
        )

        assertEquals(listOf(6000L, -1500L, -4500L), balances.map { it.balanceMinor })
        assertEquals(0L, balances.sumOf { it.balanceMinor })

        val suggestions = DebtSimplifier.simplify(balances)
        assertEquals(2, suggestions.size)
        assertEquals("C", suggestions[0].fromMemberId)
        assertEquals("A", suggestions[0].toMemberId)
        assertEquals(4500L, suggestions[0].amountMinor)
        assertEquals(-4500L, suggestions[0].debtorBalanceBefore)
        assertEquals(6000L, suggestions[0].creditorBalanceBefore)
        assertEquals(0L, suggestions[0].debtorBalanceAfter)
        assertEquals(1500L, suggestions[0].creditorBalanceAfter)

        assertEquals("B", suggestions[1].fromMemberId)
        assertEquals("A", suggestions[1].toMemberId)
        assertEquals(1500L, suggestions[1].amountMinor)
        assertEquals(0L, suggestions[1].debtorBalanceAfter)
        assertEquals(0L, suggestions[1].creditorBalanceAfter)
    }

    @Test
    fun `breakdown exposes paid shares and settlement components`() {
        val breakdowns = BalanceCalculator.computeBreakdowns(
            expenses = requestedExpenses(),
            settlements = listOf(
                settlement("payment-c-a", "C", "A", 4500L),
                settlement("payment-b-a", "B", "A", 1500L),
            ),
            memberIds = members,
            currencyCode = CurrencyCode.USD,
        )

        assertEquals(9000L, breakdowns[0].paidMinor)
        assertEquals(3000L, breakdowns[0].owedShareMinor)
        assertEquals(6000L, breakdowns[0].paymentsReceivedMinor)
        assertEquals(0L, breakdowns[0].balanceMinor)
        assertEquals(3000L, breakdowns[1].paidMinor)
        assertEquals(4500L, breakdowns[1].owedShareMinor)
        assertEquals(1500L, breakdowns[1].paymentsMadeMinor)
        assertEquals(0L, breakdowns[1].balanceMinor)
        assertEquals(4500L, breakdowns[2].owedShareMinor)
        assertEquals(4500L, breakdowns[2].paymentsMadeMinor)
        assertEquals(0L, breakdowns[2].balanceMinor)
        assertEquals(0L, breakdowns.sumOf { it.balanceMinor })
    }

    @Test
    fun `editing an old expense immediately changes calculated balances`() {
        val original = requestedExpenses().first()
        val edited = original.copy(
            amountMinor = 12000L,
            splitAmountsMinor = listOf(4000L, 4000L, 4000L),
            updatedAt = 999L,
        )
        val expenses = listOf(edited, requestedExpenses()[1])

        val balances = BalanceCalculator.computeBalances(
            expenses = expenses,
            settlements = emptyList(),
            memberIds = members,
            currencyCode = CurrencyCode.USD,
        )

        assertEquals(listOf(8000L, -2500L, -5500L), balances.map { it.balanceMinor })
        assertEquals(0L, balances.sumOf { it.balanceMinor })
    }

    @Test
    fun `reversed settlement remains in history but no longer affects balances`() {
        val active = settlement("payment", "C", "A", 4500L)
        val reversed = active.copy(reversedAt = 200L, reversalReason = "Entered in error")
        val expenses = requestedExpenses()

        val before = BalanceCalculator.computeBalances(
            expenses,
            listOf(active),
            members,
            CurrencyCode.USD,
        )
        val after = BalanceCalculator.computeBalances(
            expenses,
            listOf(reversed),
            members,
            CurrencyCode.USD,
        )

        assertEquals(listOf(1500L, -1500L, 0L), before.map { it.balanceMinor })
        assertEquals(listOf(6000L, -1500L, -4500L), after.map { it.balanceMinor })
        assertEquals(0L, after.sumOf { it.balanceMinor })
    }

    @Test(expected = IllegalArgumentException::class)
    fun `active records cannot silently drop an unknown member share`() {
        BalanceCalculator.computeBalances(
            expenses = listOf(expense("bad", "A", 100L, listOf("A", "missing"))),
            settlements = emptyList(),
            memberIds = members,
            currencyCode = CurrencyCode.USD,
        )
    }
}
