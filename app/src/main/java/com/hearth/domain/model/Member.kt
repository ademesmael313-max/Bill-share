package com.hearth.domain.model

import kotlinx.serialization.Serializable

/**
 * A member of a household.
 *
 * New members are placeholders until [accountId] is linked to a real account.
 * Archiving hides a member from active lists without erasing their history.
 */
@Serializable
data class Member(
    val id: String,
    val householdId: String,
    val name: String,
    /** Optional avatar tint as ARGB hex, e.g. "#B85C38". Null = auto. */
    val colorHex: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    /** Null means this is a placeholder that can later be linked to an account. */
    val accountId: String? = null,
    /** Null means active; archived members remain available in management/history. */
    val archivedAt: Long? = null,
) {
    val isDeleted: Boolean get() = deletedAt != null
    val isArchived: Boolean get() = archivedAt != null
    val isPlaceholder: Boolean get() = accountId == null
    val linkedAccountId: String? get() = accountId
}

/** Thrown when a financial operation would strand a member with a nonzero balance. */
class MemberBalanceNotZeroException(
    val memberId: String,
    val balanceMinor: Long,
) : IllegalStateException(
    "Member has a non-zero balance ($balanceMinor minor units) and cannot be removed or archived.",
)

/** Thrown when an active recurring template would continue charging a member. */
class MemberRecurringBillException(
    val memberId: String,
    val recurringBillIds: List<String>,
) : IllegalStateException(
    "Update or stop recurring bills that include this member before archiving or removing them.",
)
