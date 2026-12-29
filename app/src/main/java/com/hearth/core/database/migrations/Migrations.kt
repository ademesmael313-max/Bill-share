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

/** Room v2 → v3: exact shares, expense metadata, and recurring-bill templates. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "ALTER TABLE expenses ADD COLUMN splitAmountsMinorCsv TEXT NOT NULL DEFAULT ''",
        )
        database.execSQL(
            "ALTER TABLE expenses ADD COLUMN splitMode TEXT NOT NULL DEFAULT 'EQUAL'",
        )
        database.execSQL("ALTER TABLE expenses ADD COLUMN note TEXT")
        database.execSQL("ALTER TABLE expenses ADD COLUMN recurrenceKey TEXT")
        database.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS index_expenses_recurrenceKey ON expenses (recurrenceKey)",
        )
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS recurring_bills (" +
                "id TEXT NOT NULL, " +
                "householdId TEXT NOT NULL, " +
                "title TEXT NOT NULL, " +
                "amountMinor INTEGER NOT NULL, " +
                "currencyCode TEXT NOT NULL, " +
                "paidByMemberId TEXT NOT NULL, " +
                "splitMemberIdsCsv TEXT NOT NULL, " +
                "splitAmountsMinorCsv TEXT NOT NULL, " +
                "splitMode TEXT NOT NULL, " +
                "category TEXT, " +
                "note TEXT, " +
                "startDateEpochMillis INTEGER NOT NULL, " +
                "frequency TEXT NOT NULL, " +
                "customIntervalDays INTEGER, " +
                "nextDueAt INTEGER NOT NULL, " +
                "createdAt INTEGER NOT NULL, " +
                "updatedAt INTEGER NOT NULL, " +
                "deletedAt INTEGER, " +
                "PRIMARY KEY(id))",
        )
    }
}

/** Room v3 → v4: settle-up payment metadata and explicit reversal history. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "ALTER TABLE settlements ADD COLUMN method TEXT NOT NULL DEFAULT 'OTHER'",
        )
        database.execSQL(
            "ALTER TABLE settlements ADD COLUMN dateEpochMillis INTEGER NOT NULL DEFAULT 0",
        )
        database.execSQL("ALTER TABLE settlements ADD COLUMN note TEXT")
        database.execSQL("ALTER TABLE settlements ADD COLUMN reversedAt INTEGER")
        database.execSQL("ALTER TABLE settlements ADD COLUMN reversalReason TEXT")
    }
}
