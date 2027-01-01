package com.hearth.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import com.hearth.core.database.HearthDatabase
import com.hearth.core.database.migrations.MIGRATION_1_2
import com.hearth.core.database.migrations.MIGRATION_2_3
import com.hearth.core.database.migrations.MIGRATION_3_4
import com.hearth.core.database.migrations.MIGRATION_4_5
import com.hearth.core.database.migrations.MIGRATION_5_6
import com.hearth.core.database.migrations.MIGRATION_6_7
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): HearthDatabase =
        Room.databaseBuilder(
            context,
            HearthDatabase::class.java,
            HearthDatabase.DATABASE_NAME,
        )
            .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
            )
            .build()

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            produceFile = { context.dataStoreFile("hearth.preferences_pb") },
        )

    private fun Context.dataStoreFile(name: String): File {
        val dir = File(applicationContext.filesDir, "datastore")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, name)
    }
}
