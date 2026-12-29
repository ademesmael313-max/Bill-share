package com.hearth.feature.settings

import com.hearth.domain.model.Household
import com.hearth.domain.repository.ThemeMode

/** Immutable UI state for Settings (unidirectional data flow). */
data class SettingsUiState(
    val isLoading: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val households: List<Household> = emptyList(),
    val activeHouseholdId: String? = null,
    val remindersEnabled: Boolean = false,
) {
    val activeHousehold: Household?
        get() = households.firstOrNull { it.id == activeHouseholdId }
            ?: households.firstOrNull()
}
