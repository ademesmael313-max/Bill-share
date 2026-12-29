package com.hearth.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "chores",
    indices = [Index("householdId")],
)
data class ChoreEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val title: String,
    val frequencyDays: Int,
    val assignedMemberId: String,
    /** Comma-separated member ids in rotation order. */
    val rotationOrderCsv: String,
    val lastCompletedAt: Long? = null,
    val nextDueAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    @ColumnInfo(defaultValue = "'chore'")
    val icon: String = "chore",
    @ColumnInfo(defaultValue = "''")
    val participantsCsv: String = "",
    @ColumnInfo(defaultValue = "0")
    val startDateEpochMillis: Long = 0L,
    @ColumnInfo(defaultValue = "1")
    val effortPoints: Int = 1,
)
