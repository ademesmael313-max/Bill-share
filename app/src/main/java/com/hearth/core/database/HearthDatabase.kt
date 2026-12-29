package com.hearth.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.hearth.core.database.dao.ActivityEventDao
import com.hearth.core.database.dao.AwayPeriodDao
import com.hearth.core.database.dao.HouseholdMembershipDao
import com.hearth.core.database.dao.ChoreCompletionDao
import com.hearth.core.database.dao.ChoreDao
import com.hearth.core.database.dao.ExpenseDao
import com.hearth.core.database.dao.HouseholdDao
import com.hearth.core.database.dao.MemberDao
import com.hearth.core.database.dao.RecurringBillDao
import com.hearth.core.database.dao.SettlementDao
import com.hearth.core.database.dao.SyncMetadataDao
import com.hearth.core.database.dao.SyncStateDao
import com.hearth.core.database.dao.SyncMutationDao
import com.hearth.core.database.entity.ActivityEventEntity
import com.hearth.core.database.entity.ChoreCompletionEntity
import com.hearth.core.database.entity.ChoreEntity
import com.hearth.core.database.entity.MemberAwayEntity
import com.hearth.core.database.entity.ExpenseEntity
import com.hearth.core.database.entity.HouseholdEntity
import com.hearth.core.database.entity.HouseholdMembershipEntity
import com.hearth.core.database.entity.MemberEntity
import com.hearth.core.database.entity.RecurringBillEntity
import com.hearth.core.database.entity.SettlementEntity
import com.hearth.core.database.entity.SyncMetadataEntity
import com.hearth.core.database.entity.SyncMutationEntity
import com.hearth.core.database.entity.SyncStateEntity

/**
 * Local source of truth. Room is the single source; sync (Phase 6) will
 * replicate from here without changing UI.
 */
@Database(
    entities = [
        HouseholdEntity::class,
        MemberEntity::class,
        ExpenseEntity::class,
        SettlementEntity::class,
        ChoreEntity::class,
        RecurringBillEntity::class,
        MemberAwayEntity::class,
        ChoreCompletionEntity::class,
        SyncMutationEntity::class,
        ActivityEventEntity::class,
        HouseholdMembershipEntity::class,
        SyncMetadataEntity::class,
        SyncStateEntity::class,
    ],
    version = 6,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class HearthDatabase : RoomDatabase() {

    abstract fun householdDao(): HouseholdDao
    abstract fun memberDao(): MemberDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun recurringBillDao(): RecurringBillDao
    abstract fun settlementDao(): SettlementDao
    abstract fun choreDao(): ChoreDao
    abstract fun awayPeriodDao(): AwayPeriodDao
    abstract fun choreCompletionDao(): ChoreCompletionDao
    abstract fun syncMutationDao(): SyncMutationDao
    abstract fun activityEventDao(): ActivityEventDao
    abstract fun householdMembershipDao(): HouseholdMembershipDao
    abstract fun syncMetadataDao(): SyncMetadataDao
    abstract fun syncStateDao(): SyncStateDao

    companion object {
        const val DATABASE_NAME = "hearth.db"
    }
}
