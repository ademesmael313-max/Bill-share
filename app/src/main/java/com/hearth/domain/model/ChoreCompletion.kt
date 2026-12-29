package com.hearth.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class ChoreCompletionType {
    DONE,
    SKIPPED,
}

/**
 * Immutable chore history. For [DONE], [memberId] is the person who actually
 * performed the chore, which can differ from the person assigned the turn.
 * For [SKIPPED], it identifies the person whose turn was skipped.
 */
@Serializable
data class ChoreCompletion(
    val id: String,
    val choreId: String,
    val householdId: String,
    val memberId: String,
    val performedAtEpochMillis: Long,
    val dueDateEpochMillis: Long,
    val type: ChoreCompletionType = ChoreCompletionType.DONE,
    val createdAt: Long,
)
