package com.hearth.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "settlements",
    indices = [Index("householdId")],
)
data class SettlementEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val fromMemberId: String,
    val toMemberId: String,
    /** Minor units. */
    val amountMinor: Long,
    val currencyCode: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
)
