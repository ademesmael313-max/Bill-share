package com.hearth.core.database.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Room v1 → v2: household type and member account/archive metadata. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "ALTER TABLE households ADD COLUMN householdType TEXT NOT NULL DEFAULT 'ROOMMATES'",
        )
        database.execSQL("ALTER TABLE members ADD COLUMN accountId TEXT")
        database.execSQL("ALTER TABLE members ADD COLUMN archivedAt INTEGER")
    }
}
