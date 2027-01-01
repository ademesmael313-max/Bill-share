package com.hearth.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.hearth.core.database.entity.MemberEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MemberDao {

    /** Active members only; archived members remain in household history. */
    @Query("SELECT * FROM members WHERE householdId = :householdId AND deletedAt IS NULL AND archivedAt IS NULL ORDER BY createdAt ASC")
    fun observeActiveByHousehold(householdId: String): Flow<List<MemberEntity>>

    /** Active and archived members, but never soft-deleted records. */
    @Query("SELECT * FROM members WHERE householdId = :householdId AND deletedAt IS NULL ORDER BY createdAt ASC")
    fun observeAllByHousehold(householdId: String): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members WHERE id = :id AND deletedAt IS NULL")
    suspend fun getById(id: String): MemberEntity?

    @Query("SELECT * FROM members WHERE householdId = :householdId AND deletedAt IS NULL")
    suspend fun getAllByHousehold(householdId: String): List<MemberEntity>

    /** Includes soft-deleted members so historical expenses and payments remain calculable. */
    @Query("SELECT * FROM members WHERE householdId = :householdId ORDER BY createdAt ASC")
    fun observeFinancialByHousehold(householdId: String): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members WHERE householdId = :householdId")
    suspend fun getFinancialByHousehold(householdId: String): List<MemberEntity>

    /** Members who may be charged by a new recurring occurrence. */
    @Query("SELECT * FROM members WHERE householdId = :householdId AND deletedAt IS NULL AND archivedAt IS NULL")
    suspend fun getActiveByHousehold(householdId: String): List<MemberEntity>

    @Query("SELECT DISTINCT householdId FROM members WHERE accountId = :uid")
    suspend fun getHouseholdIdsByAccount(uid: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(member: MemberEntity)

    @Update
    suspend fun update(member: MemberEntity)

    @Query("DELETE FROM members WHERE householdId = :householdId")
    suspend fun deleteByHousehold(householdId: String)

    @Query("UPDATE members SET accountId = 'deleted-user', name = 'Former member', colorHex = NULL, archivedAt = COALESCE(archivedAt, updatedAt) WHERE accountId = :uid OR id IN (SELECT memberId FROM household_memberships WHERE uid = :uid)")
    suspend fun anonymizeAccount(uid: String)
}
