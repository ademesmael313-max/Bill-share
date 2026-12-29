package com.hearth.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Last snapshot acknowledged by Firestore, used to create activity deltas. */
@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey val householdId: String,
    val snapshotJson: String,
    val serverUpdatedAt: Long? = null,
    val updatedAt: Long,
)
