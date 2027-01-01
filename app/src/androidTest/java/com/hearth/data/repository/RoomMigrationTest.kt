package com.hearth.data.repository

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hearth.core.database.migrations.MIGRATION_1_2
import com.hearth.core.database.migrations.MIGRATION_2_3
import com.hearth.core.database.migrations.MIGRATION_3_4
import com.hearth.core.database.migrations.MIGRATION_4_5
import com.hearth.core.database.migrations.MIGRATION_5_6
import com.hearth.core.database.migrations.MIGRATION_6_7
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomMigrationTest {

    @Test
    fun migrationChainUpgradesLegacyTablesAndPreservesRows() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "hearth-migration-${System.nanoTime()}.db"
        context.deleteDatabase(name)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(
                        db: SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int,
                    ) = Unit
                })
                .build(),
        )
        try {
            val database = helper.writableDatabase
            // Minimal v1-shaped tables are sufficient for these additive migrations.
            database.execSQL("CREATE TABLE households (id TEXT PRIMARY KEY)")
            database.execSQL("CREATE TABLE members (id TEXT PRIMARY KEY)")
            database.execSQL("CREATE TABLE expenses (id TEXT PRIMARY KEY)")
            database.execSQL("CREATE TABLE settlements (id TEXT PRIMARY KEY)")
            database.execSQL("CREATE TABLE chores (id TEXT PRIMARY KEY)")
            database.execSQL("INSERT INTO households(id) VALUES ('legacy-household')")

            MIGRATION_1_2.migrate(database)
            MIGRATION_2_3.migrate(database)
            MIGRATION_3_4.migrate(database)
            MIGRATION_4_5.migrate(database)
            MIGRATION_5_6.migrate(database)
            MIGRATION_6_7.migrate(database)

            assertTrue(database.columns("households").containsAll(
                setOf("householdType"),
            ))
            assertTrue(database.columns("members").containsAll(
                setOf("accountId", "archivedAt"),
            ))
            assertTrue(database.columns("expenses").containsAll(
                setOf("splitAmountsMinorCsv", "splitMode", "note", "recurrenceKey"),
            ))
            assertTrue(database.columns("recurring_bills").contains("stoppedAt"))
            assertTrue(database.columns("settlements").containsAll(
                setOf("method", "dateEpochMillis", "note", "reversedAt", "reversalReason"),
            ))
            assertTrue(database.columns("chores").containsAll(
                setOf("icon", "participantsCsv", "startDateEpochMillis", "effortPoints"),
            ))
            assertTrue(database.tables().containsAll(
                setOf(
                    "recurring_bills",
                    "away_periods",
                    "chore_completions",
                    "sync_mutations",
                    "activity_events",
                    "household_memberships",
                    "sync_metadata",
                    "sync_state",
                ),
            ))
            database.query("SELECT id, householdType FROM households").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("legacy-household", cursor.getString(0))
                assertEquals("ROOMMATES", cursor.getString(1))
            }
        } finally {
            helper.close()
            context.deleteDatabase(name)
        }
    }

    private fun SupportSQLiteDatabase.columns(table: String): Set<String> =
        query("PRAGMA table_info($table)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            buildSet {
                while (cursor.moveToNext()) add(cursor.getString(nameIndex))
            }
        }

    private fun SupportSQLiteDatabase.tables(): Set<String> =
        query("SELECT name FROM sqlite_master WHERE type = 'table'").use { cursor ->
            buildSet {
                while (cursor.moveToNext()) add(cursor.getString(0))
            }
        }
}
