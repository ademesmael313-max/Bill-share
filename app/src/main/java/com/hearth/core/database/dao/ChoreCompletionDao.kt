package com.hearth.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.hearth.core.database.entity.ChoreCompletionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChoreCompletionDao {

    @Query("SELECT * FROM chore_completions WHERE householdId = :householdId ORDER BY performedAtEpochMillis DESC, id ASC")
    fun observeByHousehold(householdId: String): Flow<List<ChoreCompletionEntity>>

    @Query("SELECT * FROM chore_completions WHERE choreId = :choreId ORDER BY performedAtEpochMillis DESC")
    fun observeByChore(choreId: String): Flow<List<ChoreCompletionEntity>>

    @Query("SELECT * FROM chore_completions WHERE householdId = :householdId")
    suspend fun getByHousehold(householdId: String): List<ChoreCompletionEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(completion: ChoreCompletionEntity)

    @Query("DELETE FROM chore_completions WHERE householdId = :householdId")
    suspend fun deleteByHousehold(householdId: String)
}
