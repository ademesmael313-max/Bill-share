package com.hearth.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "household_memberships",
    indices = [Index("householdId"), Index("uid")],
)
data class HouseholdMembershipEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val uid: String,
    val memberId: String,
    val role: String = "MEMBER",
    val active: Boolean = true,
    val joinedAt: Long = 0L,
    val leftAt: Long? = null,
    val serverUpdatedAt: Long? = null,
)
