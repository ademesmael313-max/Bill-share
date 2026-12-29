package com.hearth.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.hearth.core.database.entity.ExpenseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {

    @Query("SELECT * FROM expenses WHERE householdId = :householdId AND deletedAt IS NULL ORDER BY dateEpochMillis DESC")
    fun observeByHousehold(householdId: String): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE householdId = :householdId AND deletedAt IS NULL")
    suspend fun getByHousehold(householdId: String): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(expense: ExpenseEntity)

    @Update
    suspend fun update(expense: ExpenseEntity)
}
