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

    /** Complete audit history, including explicitly reversed and legacy rows. */
    @Query("SELECT * FROM settlements WHERE householdId = :householdId ORDER BY createdAt DESC, id ASC")
    fun observeByHousehold(householdId: String): Flow<List<SettlementEntity>>

    @Query("SELECT * FROM settlements WHERE householdId = :householdId")
    suspend fun getByHousehold(householdId: String): List<SettlementEntity>

    @Query("SELECT * FROM settlements WHERE id = :settlementId")
    suspend fun getById(settlementId: String): SettlementEntity?

    /** Never replace an existing audit row with the same id. */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(settlement: SettlementEntity)

    @Update
    suspend fun update(settlement: SettlementEntity)

    @Query("DELETE FROM settlements WHERE householdId = :householdId")
    suspend fun deleteByHousehold(householdId: String)
}
