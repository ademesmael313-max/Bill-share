package com.hearth.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.hearth.core.database.dao.ChoreDao
import com.hearth.core.database.dao.ExpenseDao
import com.hearth.core.database.dao.HouseholdDao
import com.hearth.core.database.dao.MemberDao
import com.hearth.core.database.dao.RecurringBillDao
import com.hearth.core.database.dao.SettlementDao
import com.hearth.core.database.entity.ChoreEntity
import com.hearth.core.database.entity.ExpenseEntity
import com.hearth.core.database.entity.HouseholdEntity
import com.hearth.core.database.entity.MemberEntity
import com.hearth.core.database.entity.RecurringBillEntity
import com.hearth.core.database.entity.SettlementEntity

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
    ],
    version = 3,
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

    companion object {
        const val DATABASE_NAME = "hearth.db"
    }
}
