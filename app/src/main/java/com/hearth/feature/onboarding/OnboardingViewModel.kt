package com.hearth.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.core.common.Result
import com.hearth.domain.model.CurrencyCode
import com.hearth.domain.repository.HouseholdRepository
import com.hearth.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val householdRepository: HouseholdRepository,
    private val settingsRepository: SettingsRepository,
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

    fun createHousehold() {
        val state = _uiState.value
        if (state.isCreating) return
        if (state.householdName.isBlank()) {
            _uiState.update { it.copy(error = OnboardingError.EMPTY_HOUSEHOLD_NAME) }
            return
        }
        if (state.memberName.isBlank()) {
            _uiState.update { it.copy(error = OnboardingError.EMPTY_MEMBER_NAME) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCreating = true, error = null, genericErrorMessage = null) }
            val householdResult = householdRepository.createHousehold(
                name = state.householdName,
                currencyCode = state.selectedCurrency,
            )
            when (householdResult) {
                is Result.Failure -> _uiState.update {
                    it.copy(
                        isCreating = false,
                        error = OnboardingError.GENERIC,
                        genericErrorMessage = householdResult.message,
                    )
                }
                is Result.Success -> {
                    val household = householdResult.value
                    val memberResult = householdRepository.addMember(
                        householdId = household.id,
                        name = state.memberName,
                    )
                    when (memberResult) {
                        is Result.Failure -> _uiState.update {
                            it.copy(
                                isCreating = false,
                                error = OnboardingError.GENERIC,
                                genericErrorMessage = memberResult.message,
                            )
                        }
                        is Result.Success -> {
                            settingsRepository.setActiveHouseholdId(household.id)
                            settingsRepository.setOnboardingCompleted(true)
                            _uiState.update { it.copy(isCreating = false, isCreated = true) }
                        }
                    }
                }
            }
        }
    }

    fun consumeCreated() {
        _uiState.update { it.copy(isCreated = false) }
    }
}
