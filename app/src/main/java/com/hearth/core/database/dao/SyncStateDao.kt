package com.hearth.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.hearth.core.database.entity.SyncStateEntity

@Dao
interface SyncStateDao {

    @Query("SELECT * FROM sync_state WHERE householdId = :householdId")
    suspend fun getByHousehold(householdId: String): SyncStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(state: SyncStateEntity)

    @Query("DELETE FROM sync_state WHERE householdId = :householdId")
    suspend fun deleteByHousehold(householdId: String)
}
