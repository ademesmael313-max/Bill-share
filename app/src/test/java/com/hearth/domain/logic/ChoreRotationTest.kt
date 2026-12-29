package com.hearth.domain.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChoreRotationTest {

    private val order = listOf("alex", "sam", "jordan")

    @Test
    fun `next assignee advances in order`() {
        assertEquals("sam", ChoreRotation.nextAssignee("alex", order))
        assertEquals("jordan", ChoreRotation.nextAssignee("sam", order))
    }

    @Test
    fun `next assignee wraps around`() {
        assertEquals("alex", ChoreRotation.nextAssignee("jordan", order))
    }

    @Test
    fun `unknown current assignee returns first member`() {
        assertEquals("alex", ChoreRotation.nextAssignee("nobody", order))
    }

    @Test
    fun `empty order returns null`() {
        assertNull(ChoreRotation.nextAssignee("alex", emptyList()))
    }

    @Test
    fun `single member rotates to self`() {
        assertEquals("alex", ChoreRotation.nextAssignee("alex", listOf("alex")))
    }

    @Test
    fun `nextDueAt adds frequency days`() {
        val completedAt = 1_000_000L
        assertEquals(
            completedAt + 7L * 86_400_000L,
            ChoreRotation.nextDueAt(completedAt, 7),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `nextDueAt rejects frequency below one`() {
        ChoreRotation.nextDueAt(0L, 0)
    }

    @Test
    fun `isDue is true at and after due time`() {
        assertTrue(ChoreRotation.isDue(100L, 100L))
        assertTrue(ChoreRotation.isDue(100L, 200L))
        assertFalse(ChoreRotation.isDue(100L, 99L))
        assertFalse(ChoreRotation.isDue(null, 200L))
    }
}
