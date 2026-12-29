package com.hearth.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.core.common.Result
import com.hearth.data.sync.FirestoreSyncManager
import com.hearth.domain.repository.AuthRepository
import com.hearth.domain.repository.HouseholdAccountRepository
import com.hearth.domain.repository.HouseholdRepository
import com.hearth.domain.repository.SettingsRepository
import com.hearth.domain.repository.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val householdRepository: HouseholdRepository,
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val accountRepository: HouseholdAccountRepository,
    private val syncManager: FirestoreSyncManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                settingsRepository.observeThemeMode(),
                settingsRepository.observeDynamicColor(),
                householdRepository.observeHouseholds(),
                settingsRepository.observeActiveHouseholdId(),
                settingsRepository.observeRemindersEnabled(),
            ) { themeMode, dynamicColor, households, activeId, remindersEnabled ->
                SettingsUiState(
                    isLoading = false,
                    themeMode = themeMode,
                    dynamicColor = dynamicColor,
                    households = households,
                    activeHouseholdId = activeId,
                    remindersEnabled = remindersEnabled,
                )
            }.combine(authRepository.observeAuth()) { state, user ->
                state.copy(authUser = user)
            }.combine(syncManager.status) { state, status ->
                state.copy(syncStatus = status)
            }.collect { state ->
                _uiState.value = state.copy(
                    isAccountActionInProgress = _uiState.value.isAccountActionInProgress,
                    actionError = _uiState.value.actionError,
                    actionMessage = _uiState.value.actionMessage,
                    showDeleteConfirmation = _uiState.value.showDeleteConfirmation,
                )
            }
        }
    }

    fun onThemeModeSelected(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun onDynamicColorChanged(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDynamicColor(enabled) }
    }

    fun onRemindersEnabledChanged(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setRemindersEnabled(enabled) }
    }

    fun leaveActiveHousehold() {
        val householdId = _uiState.value.activeHousehold?.id ?: return
        accountAction { accountRepository.leaveHousehold(householdId) }
    }

    fun requestDeleteAccount() = _uiState.update { it.copy(showDeleteConfirmation = true) }
    fun dismissDeleteConfirmation() = _uiState.update { it.copy(showDeleteConfirmation = false) }

    fun confirmDeleteAccount() {
        _uiState.update { it.copy(showDeleteConfirmation = false) }
        accountAction { accountRepository.deleteAccount() }
    }

    private fun accountAction(block: suspend () -> Result<Unit>) {
        if (_uiState.value.isAccountActionInProgress) return
        _uiState.update { it.copy(isAccountActionInProgress = true, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            when (val result = block()) {
                is Result.Success -> _uiState.update {
                    it.copy(isAccountActionInProgress = false, actionMessage = "Account action completed.")
                }
                is Result.Failure -> _uiState.update {
                    it.copy(isAccountActionInProgress = false, actionError = result.message)
                }
            }
        }
    }
}
