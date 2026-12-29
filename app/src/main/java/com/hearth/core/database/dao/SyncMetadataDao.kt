package com.hearth.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.hearth.core.database.entity.SyncMetadataEntity

@Dao
interface SyncMetadataDao {

    @Query("SELECT * FROM sync_metadata WHERE householdId = :householdId")
    suspend fun getByHousehold(householdId: String): List<SyncMetadataEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<SyncMetadataEntity>)

    @Query("DELETE FROM sync_metadata WHERE householdId = :householdId")
    suspend fun deleteByHousehold(householdId: String)
}
