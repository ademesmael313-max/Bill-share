package com.hearth.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.hearth.core.database.entity.SettlementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SettlementDao {

    @Query("SELECT * FROM settlements WHERE householdId = :householdId AND deletedAt IS NULL ORDER BY createdAt DESC")
    fun observeByHousehold(householdId: String): Flow<List<SettlementEntity>>

    @Query("SELECT * FROM settlements WHERE householdId = :householdId AND deletedAt IS NULL")
    suspend fun getByHousehold(householdId: String): List<SettlementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(settlement: SettlementEntity)

    @Update
    suspend fun update(settlement: SettlementEntity)
}
