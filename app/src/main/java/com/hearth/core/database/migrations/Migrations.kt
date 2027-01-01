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

/** Room v4 → v5: chore metadata, member away ranges, and immutable history. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "ALTER TABLE chores ADD COLUMN icon TEXT NOT NULL DEFAULT 'chore'",
        )
        database.execSQL(
            "ALTER TABLE chores ADD COLUMN participantsCsv TEXT NOT NULL DEFAULT ''",
        )
        database.execSQL(
            "ALTER TABLE chores ADD COLUMN startDateEpochMillis INTEGER NOT NULL DEFAULT 0",
        )
        database.execSQL(
            "ALTER TABLE chores ADD COLUMN effortPoints INTEGER NOT NULL DEFAULT 1",
        )
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS away_periods (" +
                "id TEXT NOT NULL, " +
                "householdId TEXT NOT NULL, " +
                "memberId TEXT NOT NULL, " +
                "startDateEpochMillis INTEGER NOT NULL, " +
                "endDateEpochMillis INTEGER NOT NULL, " +
                "createdAt INTEGER NOT NULL, " +
                "updatedAt INTEGER NOT NULL, " +
                "deletedAt INTEGER, " +
                "PRIMARY KEY(id))",
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_away_periods_householdId ON away_periods (householdId)",
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_away_periods_memberId ON away_periods (memberId)",
        )
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS chore_completions (" +
                "id TEXT NOT NULL, " +
                "choreId TEXT NOT NULL, " +
                "householdId TEXT NOT NULL, " +
                "memberId TEXT NOT NULL, " +
                "performedAtEpochMillis INTEGER NOT NULL, " +
                "dueDateEpochMillis INTEGER NOT NULL, " +
                "type TEXT NOT NULL, " +
                "createdAt INTEGER NOT NULL, " +
                "PRIMARY KEY(id))",
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_chore_completions_choreId ON chore_completions (choreId)",
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_chore_completions_householdId ON chore_completions (householdId)",
        )
    }
}

/** Room v5 → v6: sync outbox, remote activity history, and account membership. */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS sync_mutations (" +
                "id TEXT NOT NULL, householdId TEXT NOT NULL, entityType TEXT NOT NULL DEFAULT 'HOUSEHOLD', " +
                "entityId TEXT NOT NULL, operation TEXT NOT NULL DEFAULT 'SNAPSHOT', " +
                "payloadJson TEXT NOT NULL DEFAULT '', localUpdatedAt INTEGER NOT NULL, " +
                "status TEXT NOT NULL DEFAULT 'PENDING', attempts INTEGER NOT NULL DEFAULT 0, " +
                "lastError TEXT, createdAt INTEGER NOT NULL, PRIMARY KEY(id))",
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_sync_mutations_householdId ON sync_mutations (householdId)",
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_sync_mutations_status ON sync_mutations (status)",
        )
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS activity_events (" +
                "id TEXT NOT NULL, householdId TEXT NOT NULL, actorUid TEXT NOT NULL, " +
                "actorMemberId TEXT NOT NULL, action TEXT NOT NULL, entityType TEXT NOT NULL, " +
                "entityId TEXT NOT NULL, summary TEXT NOT NULL, createdAt INTEGER NOT NULL, " +
                "serverTimestamp INTEGER, PRIMARY KEY(id))",
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_activity_events_householdId ON activity_events (householdId)",
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_activity_events_actorUid ON activity_events (actorUid)",
        )
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS household_memberships (" +
                "id TEXT NOT NULL, householdId TEXT NOT NULL, uid TEXT NOT NULL, memberId TEXT NOT NULL, " +
                "role TEXT NOT NULL DEFAULT 'MEMBER', active INTEGER NOT NULL DEFAULT 1, " +
                "joinedAt INTEGER NOT NULL DEFAULT 0, leftAt INTEGER, serverUpdatedAt INTEGER, " +
                "PRIMARY KEY(id))",
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_household_memberships_householdId ON household_memberships (householdId)",
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_household_memberships_uid ON household_memberships (uid)",
        )
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS sync_metadata (" +
                "entityKey TEXT NOT NULL, householdId TEXT NOT NULL, serverUpdatedAt INTEGER NOT NULL, " +
                "PRIMARY KEY(entityKey))",
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_sync_metadata_householdId ON sync_metadata (householdId)",
        )
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS sync_state (" +
                "householdId TEXT NOT NULL, snapshotJson TEXT NOT NULL, " +
                "serverUpdatedAt INTEGER, updatedAt INTEGER NOT NULL, PRIMARY KEY(householdId))",
        )
    }
}

/** Room v6 → v7: persistent stopped state for recurring-bill templates. */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE recurring_bills ADD COLUMN stoppedAt INTEGER")
    }
}
