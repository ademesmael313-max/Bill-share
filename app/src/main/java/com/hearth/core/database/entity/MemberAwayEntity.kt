package com.hearth.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "away_periods",
    indices = [Index("householdId"), Index("memberId")],
)
data class MemberAwayEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val memberId: String,
    val startDateEpochMillis: Long,
    val endDateEpochMillis: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
)
