package com.hearth.domain.repository

import kotlinx.coroutines.flow.Flow

/** Theme preference. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * User settings backed by DataStore. Interface so the source can change
 * without rewriting UI.
 */
interface SettingsRepository {

    fun observeThemeMode(): Flow<ThemeMode>

    suspend fun setThemeMode(mode: ThemeMode)

    fun observeDynamicColor(): Flow<Boolean>

    suspend fun setDynamicColor(enabled: Boolean)

    fun observeOnboardingCompleted(): Flow<Boolean>

    suspend fun setOnboardingCompleted(completed: Boolean)

    fun observeActiveHouseholdId(): Flow<String?>

    suspend fun setActiveHouseholdId(householdId: String?)

    /** Chore reminders are opt-in; no permission or worker is scheduled by default. */
    fun observeRemindersEnabled(): Flow<Boolean>

    suspend fun setRemindersEnabled(enabled: Boolean)
}
