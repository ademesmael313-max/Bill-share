package com.hearth.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.hearth.core.database.entity.RecurringBillEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringBillDao {

    @Query("SELECT * FROM recurring_bills WHERE householdId = :householdId AND deletedAt IS NULL ORDER BY nextDueAt ASC")
    fun observeActiveByHousehold(householdId: String): Flow<List<RecurringBillEntity>>

    @Query("SELECT * FROM recurring_bills WHERE householdId = :householdId AND deletedAt IS NULL")
    suspend fun getActiveByHousehold(householdId: String): List<RecurringBillEntity>

    @Query("SELECT * FROM recurring_bills WHERE householdId = :householdId")
    suspend fun getAllByHousehold(householdId: String): List<RecurringBillEntity>

    @Query("SELECT * FROM recurring_bills WHERE id = :id")
    suspend fun getById(id: String): RecurringBillEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bill: RecurringBillEntity)

    @Update
    suspend fun update(bill: RecurringBillEntity)

    @Query("DELETE FROM recurring_bills WHERE householdId = :householdId")
    suspend fun deleteByHousehold(householdId: String)
}
