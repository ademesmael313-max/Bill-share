package com.hearth.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.hearth.core.database.entity.ChoreEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChoreDao {

    @Query("SELECT * FROM chores WHERE householdId = :householdId AND deletedAt IS NULL ORDER BY createdAt ASC")
    fun observeByHousehold(householdId: String): Flow<List<ChoreEntity>>

    @Query("SELECT * FROM chores WHERE householdId = :householdId AND deletedAt IS NULL")
    suspend fun getByHousehold(householdId: String): List<ChoreEntity>

    @Query("SELECT * FROM chores WHERE householdId = :householdId")
    suspend fun getAllByHousehold(householdId: String): List<ChoreEntity>

    @Query("SELECT * FROM chores WHERE id = :choreId")
    suspend fun getById(choreId: String): ChoreEntity?

    @Query("SELECT * FROM chores WHERE deletedAt IS NULL AND nextDueAt IS NOT NULL AND nextDueAt <= :nowEpochMillis ORDER BY nextDueAt ASC")
    suspend fun getDue(nowEpochMillis: Long): List<ChoreEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(chore: ChoreEntity)

    @Update
    suspend fun update(chore: ChoreEntity)

    @Query("DELETE FROM chores WHERE householdId = :householdId")
    suspend fun deleteByHousehold(householdId: String)
}
