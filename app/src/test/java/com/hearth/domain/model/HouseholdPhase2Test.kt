package com.hearth.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HouseholdPhase2Test {

    @Test
    fun `unknown household type safely defaults to roommates`() {
        assertEquals(HouseholdType.ROOMMATES, HouseholdType.fromCode("unknown"))
        assertEquals(HouseholdType.FAMILY, HouseholdType.fromCode("family"))
    }

    @Test
    fun `member colors are stable and wrap`() {
        assertEquals(MemberColors.forIndex(0), MemberColors.forIndex(MemberColors.values.size))
        assertEquals(
            MemberColors.forIndex(MemberColors.values.size - 1),
            MemberColors.forIndex(-1),
        )
    }

    @Test
    fun `placeholder member can be linked and archived independently`() {
        val member = Member(
            id = "m1",
            householdId = "h1",
            name = "Alex",
            createdAt = 0L,
            updatedAt = 0L,
        )
        assertTrue(member.isPlaceholder)
        assertFalse(member.isArchived)

        val linked = member.copy(accountId = "account-1")
        assertFalse(linked.isPlaceholder)
        assertEquals("account-1", linked.linkedAccountId)

        val archived = linked.copy(archivedAt = 123L)
        assertTrue(archived.isArchived)
        assertEquals("account-1", archived.accountId)
    }

    @Test
    fun `balance guard retains member and amount`() {
        val error = MemberBalanceNotZeroException("m1", -125L)
        assertEquals("m1", error.memberId)
        assertEquals(-125L, error.balanceMinor)
    }
}
