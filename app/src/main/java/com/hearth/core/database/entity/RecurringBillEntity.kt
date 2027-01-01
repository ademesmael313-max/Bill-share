package com.hearth.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Persistent template for a recurring bill. Generated expenses live in expenses. */
@Entity(tableName = "recurring_bills")
data class RecurringBillEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val title: String,
    val amountMinor: Long,
    val currencyCode: String,
    val paidByMemberId: String,
    val splitMemberIdsCsv: String,
    val splitAmountsMinorCsv: String,
    val splitMode: String,
    val category: String?,
    val note: String?,
    val startDateEpochMillis: Long,
    val frequency: String,
    val customIntervalDays: Int?,
    val nextDueAt: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val stoppedAt: Long? = null,
)
