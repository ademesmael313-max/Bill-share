package com.hearth.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.hearth.core.database.entity.ActivityEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityEventDao {

    @Query("SELECT * FROM activity_events WHERE householdId = :householdId ORDER BY createdAt DESC, id ASC")
    fun observeByHousehold(householdId: String): Flow<List<ActivityEventEntity>>

    @Query("SELECT * FROM activity_events WHERE householdId = :householdId")
    suspend fun getByHousehold(householdId: String): List<ActivityEventEntity>

    @Query("SELECT DISTINCT householdId FROM activity_events WHERE actorUid = :uid")
    suspend fun getHouseholdIdsByActor(uid: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: ActivityEventEntity)

    @Query("DELETE FROM activity_events WHERE householdId = :householdId")
    suspend fun deleteByHousehold(householdId: String)

    /** Retain shared history while removing the deleted user's identity. */
    @Query("UPDATE activity_events SET actorUid = 'deleted-user', actorMemberId = '', summary = 'Former member activity' WHERE actorUid = :uid")
    suspend fun anonymizeActor(uid: String)
}
