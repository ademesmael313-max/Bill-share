package com.hearth.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "expenses",
    indices = [
        Index("householdId"),
        Index("paidByMemberId"),
        Index(value = ["recurrenceKey"], unique = true),
    ],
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
    /** Parallel to splitMemberIdsCsv; empty for legacy equal-split rows. */
    @ColumnInfo(defaultValue = "''")
    val splitAmountsMinorCsv: String = "",
    @ColumnInfo(defaultValue = "'EQUAL'")
    val splitMode: String = "EQUAL",
    val category: String? = null,
    val note: String? = null,
    val dateEpochMillis: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val recurrenceKey: String? = null,
)
