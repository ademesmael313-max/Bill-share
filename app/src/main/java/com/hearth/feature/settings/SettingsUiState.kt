package com.hearth.feature.settings

import com.hearth.domain.model.AuthUser
import com.hearth.domain.model.Household
import com.hearth.domain.model.SyncStatus
import com.hearth.domain.repository.ThemeMode

/** Immutable UI state for Settings (unidirectional data flow). */
data class SettingsUiState(
    val isLoading: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val households: List<Household> = emptyList(),
    val activeHouseholdId: String? = null,
    val remindersEnabled: Boolean = false,
    val authUser: AuthUser? = null,
    val syncStatus: SyncStatus = SyncStatus(),
    val isAccountActionInProgress: Boolean = false,
    val actionError: String? = null,
    val actionMessage: String? = null,
    val showDeleteConfirmation: Boolean = false,
) {
    val activeHousehold: Household?
        get() = households.firstOrNull { it.id == activeHouseholdId }
            ?: households.firstOrNull()
}
