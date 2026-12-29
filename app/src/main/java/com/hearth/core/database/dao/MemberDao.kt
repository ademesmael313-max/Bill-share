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

    @Query("SELECT * FROM members WHERE householdId = :householdId AND deletedAt IS NULL ORDER BY createdAt ASC")
    fun observeByHousehold(householdId: String): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members WHERE id = :id AND deletedAt IS NULL")
    suspend fun getById(id: String): MemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(member: MemberEntity)

    @Update
    suspend fun update(member: MemberEntity)
}
