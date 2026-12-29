package com.hearth.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.hearth.core.database.entity.MemberAwayEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AwayPeriodDao {

    @Query("SELECT * FROM away_periods WHERE householdId = :householdId AND deletedAt IS NULL ORDER BY startDateEpochMillis ASC")
    fun observeByHousehold(householdId: String): Flow<List<MemberAwayEntity>>

    @Query("SELECT * FROM away_periods WHERE householdId = :householdId AND deletedAt IS NULL")
    suspend fun getByHousehold(householdId: String): List<MemberAwayEntity>

    @Query("SELECT * FROM away_periods WHERE householdId = :householdId")
    suspend fun getAllByHousehold(householdId: String): List<MemberAwayEntity>

    @Query("SELECT * FROM away_periods WHERE id = :awayPeriodId")
    suspend fun getById(awayPeriodId: String): MemberAwayEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(awayPeriod: MemberAwayEntity)

    @Update
    suspend fun update(awayPeriod: MemberAwayEntity)

    @Query("UPDATE away_periods SET deletedAt = :deletedAt, updatedAt = :updatedAt WHERE id = :awayPeriodId")
    suspend fun softDelete(awayPeriodId: String, deletedAt: Long, updatedAt: Long)

    @Query("DELETE FROM away_periods WHERE householdId = :householdId")
    suspend fun deleteByHousehold(householdId: String)
}
