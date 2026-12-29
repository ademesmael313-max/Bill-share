package com.hearth.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.domain.logic.BalanceCalculator
import com.hearth.domain.repository.HouseholdRepository
import com.hearth.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val householdRepository: HouseholdRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                householdRepository.observeHouseholds(),
                settingsRepository.observeActiveHouseholdId(),
            ) { households, activeId ->
                households.firstOrNull { it.id == activeId } ?: households.firstOrNull()
            }.flatMapLatest { household ->
                if (household == null) {
                    flowOf(HomeUiState(isLoading = false))
                } else {
                    combine(
                        householdRepository.observeMembers(household.id),
                        householdRepository.observeBalances(household.id),
                        householdRepository.observeChores(household.id),
                        householdRepository.observeExpenses(household.id),
                    ) { members, balances, chores, expenses ->
                        HomeUiState(
                            isLoading = false,
                            household = household,
                            members = members,
                            balances = balances,
                            chores = chores,
                            totalSpentMinor = BalanceCalculator.totalSpentMinor(expenses),
                        )
                    }
                }
            }.catch { error ->
                _uiState.value = HomeUiState(
                    isLoading = false,
                    errorMessage = error.message,
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun retry() {
        // Flows re-emit automatically; clearing the error returns to loading
        // until the next emission arrives.
        _uiState.value = HomeUiState(isLoading = true)
    }
}
