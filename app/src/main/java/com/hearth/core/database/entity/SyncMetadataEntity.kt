package com.hearth.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Last Firestore server timestamp for one synchronized domain record. */
@Entity(
    tableName = "sync_metadata",
    indices = [Index("householdId")],
)
data class SyncMetadataEntity(
    @PrimaryKey val entityKey: String,
    val householdId: String,
    val serverUpdatedAt: Long,
)
