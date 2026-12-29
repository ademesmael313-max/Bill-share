package com.hearth.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.hearth.core.database.entity.SyncMutationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncMutationDao {

    @Query("SELECT * FROM sync_mutations WHERE status = 'PENDING' ORDER BY localUpdatedAt ASC")
    fun observePending(): Flow<List<SyncMutationEntity>>

    @Query("SELECT * FROM sync_mutations WHERE householdId = :householdId AND status = 'PENDING'")
    suspend fun getPendingByHousehold(householdId: String): List<SyncMutationEntity>

    @Query("SELECT * FROM sync_mutations WHERE status = 'PENDING'")
    suspend fun getAllPending(): List<SyncMutationEntity>

    @Query("SELECT * FROM sync_mutations WHERE householdId = :householdId")
    suspend fun getByHousehold(householdId: String): List<SyncMutationEntity>

    @Query("SELECT * FROM sync_mutations WHERE id = :id")
    suspend fun getById(id: String): SyncMutationEntity?

    @Query("SELECT COUNT(*) FROM sync_mutations WHERE status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(mutation: SyncMutationEntity)

    @Update
    suspend fun update(mutation: SyncMutationEntity)

    @Query("UPDATE sync_mutations SET status = 'UPLOADED', lastError = NULL WHERE id = :id AND payloadJson = :payloadJson AND status = 'PENDING'")
    suspend fun markUploaded(id: String, payloadJson: String): Int

    /** Rejoin removes tombstones; empty purged payloads are never requeued. */
    @Query("DELETE FROM sync_mutations WHERE householdId = :householdId AND status = 'PURGED'")
    suspend fun clearPurged(householdId: String)

    @Query("SELECT COUNT(*) FROM sync_mutations WHERE householdId = :householdId AND status = 'PURGED'")
    suspend fun purgedCount(householdId: String): Int

    @Query("UPDATE sync_mutations SET status = 'PENDING', attempts = :attempts, lastError = :error WHERE id = :id AND status = 'PENDING'")
    suspend fun markFailed(id: String, attempts: Int, error: String)

    @Query("UPDATE sync_mutations SET status = 'DISCARDED', payloadJson = '', lastError = NULL WHERE householdId = :householdId AND status = 'PENDING'")
    suspend fun discardPendingForHousehold(householdId: String)
}
