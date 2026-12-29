package com.hearth.domain.model

import kotlinx.serialization.Serializable

/** A local or remotely synchronized household audit event. */
@Serializable
data class ActivityEvent(
    val id: String,
    val householdId: String,
    val actorUid: String,
    val actorMemberId: String,
    val action: String,
    val entityType: String,
    val entityId: String,
    val summary: String,
    val createdAt: Long,
    val serverTimestamp: Long? = null,
)

/** Complete household state used by the coalesced sync protocol. */
@Serializable
data class HouseholdSnapshot(
    val household: Household,
    val members: List<Member> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val recurringBills: List<RecurringBill> = emptyList(),
    val settlements: List<Settlement> = emptyList(),
    val chores: List<Chore> = emptyList(),
    val awayPeriods: List<MemberAway> = emptyList(),
    val choreCompletions: List<ChoreCompletion> = emptyList(),
    val activityEvents: List<ActivityEvent> = emptyList(),
    /** Firestore timestamps keyed by collection and document id. */
    val serverTimestamps: Map<String, Long> = emptyMap(),
)

@Serializable
data class Invite(
    val householdId: String,
    val code: String,
    val link: String,
    val expiresAt: Long,
)

data class AuthUser(
    val uid: String,
    val email: String? = null,
    val displayName: String? = null,
)

data class HouseholdMembership(
    val id: String,
    val householdId: String,
    val uid: String,
    val memberId: String,
    val role: String = "MEMBER",
    val active: Boolean = true,
    val joinedAt: Long = 0L,
    val leftAt: Long? = null,
    val serverUpdatedAt: Long? = null,
)

data class InviteRedemptionResult(
    val householdId: String,
    val memberId: String,
    val householdName: String? = null,
)

data class SyncStatus(
    val isConfigured: Boolean = false,
    val isSyncing: Boolean = false,
    val pendingCount: Int = 0,
    val lastError: String? = null,
    val lastSyncedAt: Long? = null,
)

enum class RemoteConflictResolution {
    APPLY_REMOTE,
    KEEP_LOCAL,
    DEFER_FOR_LOCAL_UPLOAD,
}

/** Pure last-write-wins policy using server timestamps, never device clocks. */
object SyncPolicy {

    fun resolveRemote(
        localServerTimestamp: Long?,
        remoteServerTimestamp: Long?,
        hasPendingLocalChanges: Boolean,
    ): RemoteConflictResolution {
        if (remoteServerTimestamp == null) return RemoteConflictResolution.KEEP_LOCAL
        if (hasPendingLocalChanges) return RemoteConflictResolution.DEFER_FOR_LOCAL_UPLOAD
        if (localServerTimestamp == null || remoteServerTimestamp > localServerTimestamp) {
            return RemoteConflictResolution.APPLY_REMOTE
        }
        return RemoteConflictResolution.KEEP_LOCAL
    }
}
