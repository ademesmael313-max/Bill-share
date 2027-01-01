package com.hearth.domain.logic

import com.hearth.domain.model.Chore
import com.hearth.domain.model.MemberAway
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase5ChoreRotationTest {

    private val order = listOf("alex", "sam", "jordan")
    private val day = 86_400_000L

    private fun chore(assigned: String = "alex") = Chore(
        id = "chore-1",
        householdId = "home",
        title = "Dishes",
        frequencyDays = 2,
        assignedMemberId = assigned,
        rotationOrder = order,
        participants = order,
        startDateEpochMillis = day,
        nextDueAt = day,
        createdAt = 0L,
        updatedAt = 0L,
        effortPoints = 2,
    )

    private fun away(memberId: String, startDay: Long = 1L, endDay: Long = 3L) = MemberAway(
        id = "away-$memberId-$startDay",
        householdId = "home",
        memberId = memberId,
        startDateEpochMillis = startDay * day,
        endDateEpochMillis = endDay * day,
        createdAt = 0L,
        updatedAt = 0L,
    )

    @Test
    fun `round robin skips an away member and wraps`() {
        assertEquals(
            "jordan",
            ChoreRotation.nextAvailableAssignee(
                "alex", order, listOf(away("sam")), 2 * day,
            ),
        )
        assertEquals(
            "sam",
            ChoreRotation.nextAvailableAssignee(
                "alex", order, listOf(away("sam")), 4 * day,
            ),
        )
    }

    @Test
    fun `skip advances to the next turn`() {
        val update = ChoreRotation.advanceTurn(chore(), performedAtEpochMillis = day)
        assertEquals("sam", update.assignedMemberId)
        assertEquals(3 * day, update.nextDueAt)
        assertFalse(update.everyoneAway)
    }

    @Test
    fun `swap turns exchanges only the requested positions`() {
        assertEquals(
            listOf("jordan", "sam", "alex"),
            ChoreRotation.swapTurns(order, "alex", "jordan"),
        )
        assertEquals(order, ChoreRotation.swapTurns(order, "alex", "nobody"))
    }

    @Test
    fun `away ranges are inclusive`() {
        val period = away("sam", startDay = 2L, endDay = 4L)
        assertTrue(period.contains(2 * day))
        assertTrue(period.contains(4 * day))
        assertTrue(period.contains(4 * day + 1000L))
        assertFalse(period.contains(day))
        assertFalse(period.contains(5 * day))
    }

    @Test
    fun `away periods from another household do not affect rotation`() {
        val otherHouseholdAway = away("sam").copy(householdId = "other-home")
        val update = ChoreRotation.advanceTurn(
            chore(),
            performedAtEpochMillis = day,
            awayPeriods = listOf(otherHouseholdAway),
        )
        assertEquals("sam", update.assignedMemberId)
    }

    @Test
    fun `everyone away returns no available assignee and pauses rotation`() {
        val periods = order.map { away(it) }
        assertNull(
            ChoreRotation.nextAvailableAssignee("alex", order, periods, 2 * day),
        )
        assertTrue(ChoreRotation.everyoneAway(order, periods, 2 * day))
        val update = ChoreRotation.advanceTurn(chore(), day, periods)
        assertEquals("alex", update.assignedMemberId)
        assertTrue(update.everyoneAway)
    }

    @Test
    fun `overdue is strict and today is not overdue`() {
        assertTrue(ChoreRotation.isOverdue(100L, 101L))
        assertFalse(ChoreRotation.isOverdue(100L, 100L))
        assertTrue(ChoreCalendar.isOverdueForDate(day, 2 * day))
        assertFalse(ChoreCalendar.isOverdueForDate(day, day + 1000L))
    }

    @Test
    fun `overdue turn stays assigned until an action advances it`() {
        val overdue = chore().copy(nextDueAt = day)
        assertTrue(ChoreCalendar.isOverdueForDate(overdue.nextDueAt, 2 * day))
        assertEquals("alex", overdue.assignedMemberId)
        val update = ChoreRotation.advanceTurn(overdue, performedAtEpochMillis = 2 * day)
        assertEquals("sam", update.assignedMemberId)
    }

    @Test
    fun `completing a chore assigns the next turn correctly`() {
        val update = ChoreRotation.advanceTurn(
            chore(assigned = "sam"),
            performedAtEpochMillis = 2 * day,
        )
        assertEquals("jordan", update.assignedMemberId)
        assertEquals(4L * day, update.nextDueAt)
    }

    @Test
    fun `removed current assignee keeps the original turn order`() {
        assertEquals(
            "jordan",
            ChoreRotation.nextAvailableAssignee(
                currentAssigneeId = "sam",
                rotationOrder = order,
                awayPeriods = emptyList(),
                atEpochMillis = 2 * day,
                unavailableMemberIds = setOf("sam"),
            ),
        )
        assertEquals(
            "jordan",
            ChoreRotation.nextAvailableAssignee(
                currentAssigneeId = "alex",
                rotationOrder = order,
                awayPeriods = emptyList(),
                atEpochMillis = 2 * day,
                unavailableMemberIds = setOf("sam"),
            ),
        )
    }

    @Test
    fun `archived members are skipped during rotation`() {
        assertEquals(
            "sam",
            ChoreRotation.nextAvailableAssignee(
                currentAssigneeId = "alex",
                rotationOrder = order,
                awayPeriods = emptyList(),
                atEpochMillis = 2 * day,
                unavailableMemberIds = setOf("alex"),
            ),
        )
        val update = ChoreRotation.advanceTurn(
            chore(assigned = "sam"),
            performedAtEpochMillis = day,
            unavailableMemberIds = setOf("sam"),
        )
        assertEquals("jordan", update.assignedMemberId)
    }

    @Test
    fun `away and unavailable members are both skipped`() {
        assertEquals(
            "alex",
            ChoreRotation.nextAvailableAssignee(
                currentAssigneeId = "alex",
                rotationOrder = order,
                awayPeriods = listOf(away("sam")),
                atEpochMillis = 2 * day,
                unavailableMemberIds = setOf("jordan"),
            ),
        )
    }

    @Test
    fun `everyone unavailable returns no assignee`() {
        val unavailable = order.toSet()
        val periods = listOf(away("sam"), away("jordan"))
        assertNull(
            ChoreRotation.nextAvailableAssignee(
                currentAssigneeId = "alex",
                rotationOrder = order,
                awayPeriods = periods,
                atEpochMillis = 2 * day,
                unavailableMemberIds = unavailable,
            ),
        )
        assertTrue(
            ChoreRotation.everyoneUnavailable(
                rotationOrder = order,
                awayPeriods = periods,
                atEpochMillis = 2 * day,
                unavailableMemberIds = unavailable,
            ),
        )
        val update = ChoreRotation.advanceTurn(
            chore(assigned = "alex"),
            performedAtEpochMillis = day,
            awayPeriods = periods,
            unavailableMemberIds = unavailable,
        )
        assertTrue(update.everyoneUnavailable)
        assertEquals("", update.assignedMemberId)
    }
}
