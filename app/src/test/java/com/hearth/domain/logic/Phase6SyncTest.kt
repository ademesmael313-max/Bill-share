package com.hearth.domain.logic

import com.hearth.domain.model.ActivityEvent
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.Expense
import com.hearth.domain.model.Household
import com.hearth.domain.model.HouseholdSnapshot
import com.hearth.domain.model.Member
import com.hearth.domain.model.RemoteConflictResolution
import com.hearth.domain.model.SplitMode
import com.hearth.domain.model.SyncPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class Phase6SyncTest {

    @Test
    fun `newer server timestamp wins when no local mutation is pending`() {
        assertEquals(
            RemoteConflictResolution.APPLY_REMOTE,
            SyncPolicy.resolveRemote(localServerTimestamp = 10L, remoteServerTimestamp = 11L, hasPendingLocalChanges = false),
        )
        assertEquals(
            RemoteConflictResolution.APPLY_REMOTE,
            SyncPolicy.resolveRemote(localServerTimestamp = null, remoteServerTimestamp = 1L, hasPendingLocalChanges = false),
        )
    }

    @Test
    fun `equal or older server timestamp keeps local state`() {
        assertEquals(
            RemoteConflictResolution.KEEP_LOCAL,
            SyncPolicy.resolveRemote(10L, 10L, false),
        )
        assertEquals(
            RemoteConflictResolution.KEEP_LOCAL,
            SyncPolicy.resolveRemote(10L, 9L, false),
        )
        assertEquals(
            RemoteConflictResolution.KEEP_LOCAL,
            SyncPolicy.resolveRemote(10L, null, false),
        )
    }

    @Test
    fun `pending offline mutation is uploaded before remote snapshot is applied`() {
        assertEquals(
            RemoteConflictResolution.DEFER_FOR_LOCAL_UPLOAD,
            SyncPolicy.resolveRemote(10L, 99L, true),
        )
    }

    @Test
    fun `snapshot codec preserves household data and activity`() {
        val snapshot = HouseholdSnapshot(
            household = Household(
                id = "household-1",
                name = "Maple Street",
                currencyCode = CurrencyCode.ETB,
                createdAt = 1L,
                updatedAt = 2L,
            ),
            members = listOf(
                Member(
                    id = "member-1",
                    householdId = "household-1",
                    name = "Alex",
                    createdAt = 1L,
                    updatedAt = 1L,
                    accountId = "firebase-user",
                ),
            ),
            expenses = listOf(
                Expense(
                    id = "expense-1",
                    householdId = "household-1",
                    title = "Groceries",
                    amountMinor = 1250L,
                    currencyCode = CurrencyCode.ETB,
                    paidByMemberId = "member-1",
                    splitMemberIds = listOf("member-1"),
                    splitMode = SplitMode.EQUAL,
                    dateEpochMillis = 2L,
                    createdAt = 1L,
                    updatedAt = 2L,
                ),
            ),
            activityEvents = listOf(
                ActivityEvent(
                    id = "activity-1",
                    householdId = "household-1",
                    actorUid = "firebase-user",
                    actorMemberId = "member-1",
                    action = "CREATED",
                    entityType = "EXPENSE",
                    entityId = "expense-1",
                    summary = "Alex added Groceries",
                    createdAt = 2L,
                ),
            ),
        )

        assertEquals(snapshot, SyncPayloadCodec().decodeSnapshot(SyncPayloadCodec().encodeSnapshot(snapshot)))
    }
}
