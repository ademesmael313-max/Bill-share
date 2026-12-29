package com.hearth.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.domain.repository.HouseholdRepository
import com.hearth.domain.repository.SettingsRepository
import com.hearth.domain.repository.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val householdRepository: HouseholdRepository,
    private val settingsRepository: SettingsRepository,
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
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun onThemeModeSelected(mode: ThemeMode) {
        viewModelScope.launch {
            settingsRepository.setThemeMode(mode)
        }
    }

    fun onDynamicColorChanged(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setDynamicColor(enabled)
        }
    }

    fun onRemindersEnabledChanged(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setRemindersEnabled(enabled)
        }
    }
}
