package com.hearth.core.database.entity

import androidx.room.ColumnInfo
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
    /** Payment method stored as SettlementMethod.code/name. */
    @ColumnInfo(defaultValue = "'OTHER'")
    val method: String = "OTHER",
    /** Payment date; zero denotes a legacy row and falls back to createdAt. */
    @ColumnInfo(defaultValue = "0")
    val dateEpochMillis: Long = 0L,
    val note: String? = null,
    /** Explicit reversal metadata; the row is never removed. */
    val reversedAt: Long? = null,
    val reversalReason: String? = null,
)
