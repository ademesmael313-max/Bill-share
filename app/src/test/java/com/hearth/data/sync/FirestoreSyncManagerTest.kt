package com.hearth.data.sync

import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Household
import com.hearth.domain.model.HouseholdSnapshot
import com.hearth.domain.model.Member
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FirestoreSyncManagerTest {

    @Test
    fun `creator links the earliest unlinked setup member`() {
        val setup = member(id = "setup", createdAt = 10L)
        val later = member(id = "later", createdAt = 20L)
        val snapshot = snapshot(members = listOf(later, setup))

        val linked = linkCreatorSetupMember(
            snapshot = snapshot,
            uid = "creator",
            createdByUid = "creator",
        )

        assertEquals("creator", linked.members.first { it.id == "setup" }.accountId)
        assertNull(linked.members.first { it.id == "later" }.accountId)
    }

    @Test
    fun `creator never relinks another account or skips to a later placeholder`() {
        val earliest = member(id = "earliest", createdAt = 10L, accountId = "another-account")
        val later = member(id = "later", createdAt = 20L)
        val snapshot = snapshot(members = listOf(earliest, later))

        val linked = linkCreatorSetupMember(
            snapshot = snapshot,
            uid = "creator",
            createdByUid = "creator",
        )

        assertEquals(snapshot, linked)
    }

    @Test
    fun `creator keeps an existing linked member instead of linking the placeholder`() {
        val setup = member(id = "setup", createdAt = 10L)
        val linkedMember = member(id = "linked", createdAt = 20L, accountId = "creator")
        val snapshot = snapshot(members = listOf(setup, linkedMember))

        val result = linkCreatorSetupMember(
            snapshot = snapshot,
            uid = "creator",
            createdByUid = "creator",
        )

        assertEquals(snapshot, result)
    }

    @Test
    fun `non creator cannot claim the setup member`() {
        val setup = member(id = "setup", createdAt = 10L)
        val snapshot = snapshot(members = listOf(setup))

        val result = linkCreatorSetupMember(
            snapshot = snapshot,
            uid = "another-account",
            createdByUid = "creator",
        )

        assertEquals(snapshot, result)
    }

    private fun snapshot(members: List<Member>): HouseholdSnapshot = HouseholdSnapshot(
        household = Household(
            id = "household-1",
            name = "Maple Street",
            currencyCode = CurrencyCode.ETB,
            createdAt = 1L,
            updatedAt = 1L,
        ),
        members = members,
    )

    private fun member(
        id: String,
        createdAt: Long,
        accountId: String? = null,
    ): Member = Member(
        id = id,
        householdId = "household-1",
        name = id,
        createdAt = createdAt,
        updatedAt = createdAt,
        accountId = accountId,
    )
}
