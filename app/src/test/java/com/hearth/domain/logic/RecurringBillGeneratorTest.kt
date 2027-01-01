package com.hearth.domain.logic

import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.RecurrenceFrequency
import com.hearth.domain.model.RecurringBill
import com.hearth.domain.model.SplitMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class RecurringBillGeneratorTest {

    private val activeMembers = setOf("member-1", "member-2")

    @Test
    fun `two devices derive the same expense id for one occurrence`() {
        val firstPhone = generate(bill(), nowEpochMillis = 1_000L)
        val secondPhone = generate(bill(), nowEpochMillis = 2_000L)

        assertEquals(1, firstPhone.expenses.size)
        assertEquals(1, secondPhone.expenses.size)
        assertEquals(firstPhone.expenses.single().id, secondPhone.expenses.single().id)
        assertEquals(
            RecurrenceCalculator.recurrenceKey(
                bill().id,
                RecurrenceCalculator.toEpochMillis(LocalDate.of(2026, 1, 1)),
            ),
            firstPhone.expenses.single().id,
        )
        assertEquals(
            1,
            (firstPhone.expenses + secondPhone.expenses).distinctBy { it.id }.size,
        )
    }

    @Test
    fun `stopped and deleted templates do not generate or advance`() {
        val original = bill()
        val stopped = generate(original.copy(stoppedAt = 10L))
        val deleted = generate(original.copy(deletedAt = 10L))

        assertTrue(stopped.expenses.isEmpty())
        assertTrue(deleted.expenses.isEmpty())
        assertEquals(original.nextDueAt, stopped.nextDueAt)
        assertEquals(original.nextDueAt, deleted.nextDueAt)
    }

    @Test
    fun `an inactive payer or participant prevents the whole charge`() {
        val result = RecurringBillGenerator.generate(
            bill = bill(),
            today = LocalDate.of(2026, 1, 1),
            nowEpochMillis = 1_000L,
            activeMemberIds = setOf("member-2"),
        )

        assertTrue(result.expenses.isEmpty())
        assertTrue(result.skippedForInactiveMember)
        assertEquals(bill().nextDueAt, result.nextDueAt)
    }

    @Test
    fun `device calendar date decides due bills around UTC midnight`() {
        val zone = ZoneId.of("Africa/Addis_Ababa")
        val beforeMidnight = Instant.parse("2026-01-01T20:59:59Z")
        val afterMidnight = Instant.parse("2026-01-01T21:00:00Z")
        val dueBill = bill(startDate = LocalDate.of(2026, 1, 2))

        val beforeToday = RecurrenceCalculator.dateInZone(
            beforeMidnight.toEpochMilli(),
            zone,
        )
        val afterToday = RecurrenceCalculator.dateInZone(
            afterMidnight.toEpochMilli(),
            zone,
        )
        val before = RecurringBillGenerator.generate(
            bill = dueBill,
            today = beforeToday,
            nowEpochMillis = beforeMidnight.toEpochMilli(),
            activeMemberIds = activeMembers,
        )
        val after = RecurringBillGenerator.generate(
            bill = dueBill,
            today = afterToday,
            nowEpochMillis = afterMidnight.toEpochMilli(),
            activeMemberIds = activeMembers,
        )

        assertEquals(LocalDate.of(2026, 1, 1), beforeToday)
        assertEquals(LocalDate.of(2026, 1, 2), afterToday)
        assertTrue(before.expenses.isEmpty())
        assertEquals(1, after.expenses.size)
    }

    @Test
    fun `generated shares still sum exactly to the total`() {
        val result = generate(bill(amountMinor = 101L, shares = listOf(51L, 50L)))

        assertEquals(
            101L,
            result.expenses.single().exactShares().sumOf { it.amountMinor },
        )
    }

    private fun generate(
        bill: RecurringBill,
        nowEpochMillis: Long = 1_000L,
    ) = RecurringBillGenerator.generate(
        bill = bill,
        today = LocalDate.of(2026, 1, 1),
        nowEpochMillis = nowEpochMillis,
        activeMemberIds = activeMembers,
    )

    private fun bill(
        startDate: LocalDate = LocalDate.of(2026, 1, 1),
        amountMinor: Long = 100L,
        shares: List<Long> = listOf(50L, 50L),
    ): RecurringBill {
        val start = RecurrenceCalculator.toEpochMillis(startDate)
        return RecurringBill(
            id = "bill-1",
            householdId = "household-1",
            title = "Internet",
            amountMinor = amountMinor,
            currencyCode = CurrencyCode.ETB,
            paidByMemberId = "member-1",
            splitMemberIds = listOf("member-1", "member-2"),
            splitAmountsMinor = shares,
            splitMode = SplitMode.EXACT_AMOUNTS,
            category = null,
            note = null,
            startDateEpochMillis = start,
            frequency = RecurrenceFrequency.MONTHLY,
            customIntervalDays = null,
            nextDueAt = start,
            createdAt = 1L,
            updatedAt = 1L,
        )
    }
}
