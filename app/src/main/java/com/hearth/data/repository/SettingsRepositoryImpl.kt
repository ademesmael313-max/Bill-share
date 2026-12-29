package com.hearth.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.hearth.domain.repository.SettingsRepository
import com.hearth.domain.repository.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * DataStore-backed settings.
 */
@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override fun observeThemeMode(): Flow<ThemeMode> =
        dataStore.data.map { prefs ->
            val raw = prefs[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name
            runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
        }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs -> prefs[KEY_THEME_MODE] = mode.name }
    }

    override fun observeDynamicColor(): Flow<Boolean> =
        dataStore.data.map { prefs -> prefs[KEY_DYNAMIC_COLOR] ?: false }

    override suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_DYNAMIC_COLOR] = enabled }
    }

    override fun observeOnboardingCompleted(): Flow<Boolean> =
        dataStore.data.map { prefs -> prefs[KEY_ONBOARDING_COMPLETED] ?: false }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_ONBOARDING_COMPLETED] = completed }
    }

    override fun observeActiveHouseholdId(): Flow<String?> =
        dataStore.data.map { prefs -> prefs[KEY_ACTIVE_HOUSEHOLD_ID] }

    override suspend fun setActiveHouseholdId(householdId: String?) {
        dataStore.edit { prefs ->
            if (householdId == null) prefs.remove(KEY_ACTIVE_HOUSEHOLD_ID)
            else prefs[KEY_ACTIVE_HOUSEHOLD_ID] = householdId
        }
    }

    override fun observeRemindersEnabled(): Flow<Boolean> =
        dataStore.data.map { prefs -> prefs[KEY_REMINDERS_ENABLED] ?: false }

    override suspend fun setRemindersEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_REMINDERS_ENABLED] = enabled }
    }

    private companion object {
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val KEY_ACTIVE_HOUSEHOLD_ID = stringPreferencesKey("active_household_id")
        val KEY_REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
    }
}
