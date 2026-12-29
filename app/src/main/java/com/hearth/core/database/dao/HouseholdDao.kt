package com.hearth.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.hearth.core.database.entity.HouseholdEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HouseholdDao {

    @Query("SELECT * FROM households WHERE deletedAt IS NULL ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<HouseholdEntity>>

    @Query("SELECT * FROM households WHERE deletedAt IS NULL ORDER BY createdAt ASC")
    suspend fun getAll(): List<HouseholdEntity>

    @Query("SELECT * FROM households WHERE id = :id AND deletedAt IS NULL")
    suspend fun getById(id: String): HouseholdEntity?

    @Query("SELECT * FROM households WHERE id = :id")
    suspend fun getByIdIncludingDeleted(id: String): HouseholdEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(household: HouseholdEntity)

    @Update
    suspend fun update(household: HouseholdEntity)

    @Query("DELETE FROM households WHERE id = :id")
    suspend fun deleteById(id: String)
}
