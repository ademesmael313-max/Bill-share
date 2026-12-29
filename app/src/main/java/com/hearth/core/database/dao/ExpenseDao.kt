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

    @Query("SELECT * FROM expenses WHERE householdId = :householdId")
    suspend fun getAllByHousehold(householdId: String): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getById(id: String): ExpenseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(expense: ExpenseEntity)

    /** Recurring generation is idempotent even if two syncs race. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(expense: ExpenseEntity): Long

    @Update
    suspend fun update(expense: ExpenseEntity)

    @Query("UPDATE expenses SET deletedAt = :deletedAt, updatedAt = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: String, deletedAt: Long, updatedAt: Long)

    @Query("UPDATE expenses SET deletedAt = NULL, updatedAt = :updatedAt WHERE id = :id")
    suspend fun restore(id: String, updatedAt: Long)

    @Query("DELETE FROM expenses WHERE householdId = :householdId")
    suspend fun deleteByHousehold(householdId: String)
}
