package com.hearth.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.hearth.core.database.entity.HouseholdMembershipEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HouseholdMembershipDao {

    @Query("SELECT * FROM household_memberships WHERE uid = :uid AND active = 1 ORDER BY joinedAt ASC")
    fun observeActiveByUid(uid: String): Flow<List<HouseholdMembershipEntity>>

    @Query("SELECT * FROM household_memberships WHERE householdId = :householdId AND uid = :uid")
    suspend fun getByHouseholdAndUid(householdId: String, uid: String): HouseholdMembershipEntity?

    @Query("SELECT * FROM household_memberships WHERE householdId = :householdId")
    suspend fun getByHousehold(householdId: String): List<HouseholdMembershipEntity>

    @Query("SELECT * FROM household_memberships WHERE uid = :uid")
    suspend fun getByUid(uid: String): List<HouseholdMembershipEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(membership: HouseholdMembershipEntity)

    @Query("DELETE FROM household_memberships WHERE householdId = :householdId")
    suspend fun deleteByHousehold(householdId: String)

    @Query("DELETE FROM household_memberships WHERE uid = :uid")
    suspend fun deleteByUid(uid: String)
}
