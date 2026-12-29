package com.hearth.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "households")
data class HouseholdEntity(
    @PrimaryKey val id: String,
    val name: String,
    /** ISO 4217 code, e.g. "USD". */
    val currencyCode: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    /** ROOMMATES or FAMILY; the migration default preserves existing households. */
    val householdType: String = "ROOMMATES",
)
