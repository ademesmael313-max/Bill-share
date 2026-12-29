package com.hearth.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "members",
    indices = [Index("householdId")],
)
data class MemberEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val name: String,
    val colorHex: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    /** Null for a placeholder; populated when linked to a real account later. */
    val accountId: String? = null,
    /** Archiving is separate from deletion so management can show history. */
    val archivedAt: Long? = null,
)
