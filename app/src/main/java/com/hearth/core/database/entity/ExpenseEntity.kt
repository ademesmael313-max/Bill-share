package com.hearth.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "expenses",
    indices = [Index("householdId"), Index("paidByMemberId")],
)
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val title: String,
    /** Minor units. Never Float/Double. */
    val amountMinor: Long,
    val currencyCode: String,
    val paidByMemberId: String,
    /** Comma-separated member ids (see Converters). */
    val splitMemberIdsCsv: String,
    val category: String? = null,
    val dateEpochMillis: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
)
