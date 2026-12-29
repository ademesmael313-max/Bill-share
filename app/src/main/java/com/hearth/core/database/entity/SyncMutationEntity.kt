package com.hearth.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Coalesced household snapshot waiting to be uploaded. */
@Entity(
    tableName = "sync_mutations",
    indices = [Index("householdId"), Index("status")],
)
data class SyncMutationEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val entityType: String = "HOUSEHOLD",
    val entityId: String,
    val operation: String = "SNAPSHOT",
    val payloadJson: String = "",
    val localUpdatedAt: Long,
    val status: String = "PENDING",
    val attempts: Int = 0,
    val lastError: String? = null,
    val createdAt: Long,
)
