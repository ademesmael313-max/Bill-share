package com.hearth.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Immutable history row; completion and skip actions are never deleted. */
@Entity(
    tableName = "chore_completions",
    indices = [Index("choreId"), Index("householdId")],
)
data class ChoreCompletionEntity(
    @PrimaryKey val id: String,
    val choreId: String,
    val householdId: String,
    val memberId: String,
    val performedAtEpochMillis: Long,
    val dueDateEpochMillis: Long,
    val type: String,
    val createdAt: Long,
)
