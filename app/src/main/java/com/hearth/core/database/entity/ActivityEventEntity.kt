package com.hearth.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "activity_events",
    indices = [Index("householdId"), Index("actorUid")],
)
data class ActivityEventEntity(
    @PrimaryKey val id: String,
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
