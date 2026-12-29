package com.hearth.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.core.common.Result
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.model.HouseholdType
import com.hearth.domain.repository.AuthRepository
import com.hearth.domain.repository.HouseholdRepository
import com.hearth.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val householdRepository: HouseholdRepository,
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun onHouseholdNameChange(value: String) {
        _uiState.update { it.copy(householdName = value, error = null, genericErrorMessage = null) }
    }

    fun onMemberNameChange(value: String) {
        _uiState.update { it.copy(memberName = value, error = null, genericErrorMessage = null) }
    }

    fun onCurrencySelected(currency: CurrencyCode) {
        _uiState.update { it.copy(selectedCurrency = currency) }
    }

    fun onHouseholdTypeSelected(type: HouseholdType) {
        _uiState.update { it.copy(selectedType = type) }
    }

    /** Creates the household and the first placeholder member atomically. */
    fun createHousehold() {
        val state = _uiState.value
        if (state.isCreating || state.isCreated) return
        if (state.householdName.isBlank()) {
            _uiState.update { it.copy(error = OnboardingError.EMPTY_HOUSEHOLD_NAME) }
            return
        }
        if (state.memberName.isBlank()) {
            _uiState.update { it.copy(error = OnboardingError.EMPTY_MEMBER_NAME) }
            return
        }
        _uiState.update { it.copy(isCreating = true, error = null, genericErrorMessage = null) }
        viewModelScope.launch {
            val creatorAccountId = authRepository.observeAuth().first()?.uid
            val result = householdRepository.createHouseholdWithMember(
                name = state.householdName,
                type = state.selectedType,
                currencyCode = state.selectedCurrency,
                memberName = state.memberName,
                creatorAccountId = creatorAccountId,
            )
            when (result) {
                is Result.Failure -> _uiState.update {
                    it.copy(
                        isCreating = false,
                        error = OnboardingError.GENERIC,
                        genericErrorMessage = result.message,
                    )
                }
                is Result.Success -> {
                    val household = result.value
                    try {
                        settingsRepository.setActiveHouseholdId(household.id)
                        settingsRepository.setOnboardingCompleted(true)
                    } catch (error: Throwable) {
                        if (error is CancellationException) throw error
                        // Room has already committed the household. Do not leave
                        // the user stuck on a failed save if preferences fail.
                    }
                    _uiState.update { it.copy(isCreating = false, isCreated = true) }
                }
            }
        }
    }

    fun consumeCreated() {
        _uiState.update { it.copy(isCreated = false) }
    }
}
