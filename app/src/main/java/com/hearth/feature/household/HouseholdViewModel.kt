package com.hearth.feature.household

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.core.common.Result
import com.hearth.domain.repository.HouseholdRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HouseholdViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val householdRepository: HouseholdRepository,
) : ViewModel() {

    private val householdId: String = savedStateHandle.get<String>("householdId") ?: ""

    private val _uiState = MutableStateFlow(HouseholdUiState())
    val uiState: StateFlow<HouseholdUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                householdRepository.observeHouseholds(),
                householdRepository.observeMembers(householdId),
            ) { households, members ->
                households to members
            }.catch { error ->
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = error.message)
                }
            }.collect { (households, members) ->
                val household = households.firstOrNull { it.id == householdId }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        household = household,
                        members = members,
                    )
                }
            }
        }
    }

    fun onNewMemberNameChange(value: String) {
        _uiState.update { it.copy(newMemberName = value, error = null, genericErrorMessage = null) }
    }

    fun addMember() {
        val state = _uiState.value
        if (state.isAdding) return
        if (state.newMemberName.isBlank()) {
            _uiState.update { it.copy(error = HouseholdError.EMPTY_NAME) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAdding = true, error = null, genericErrorMessage = null) }
            when (val result = householdRepository.addMember(householdId, state.newMemberName)) {
                is Result.Success -> _uiState.update {
                    it.copy(isAdding = false, newMemberName = "")
                }
                is Result.Failure -> _uiState.update {
                    it.copy(
                        isAdding = false,
                        error = HouseholdError.GENERIC,
                        genericErrorMessage = result.message,
                    )
                }
            }
        }
    }

    fun removeMember(memberId: String) {
        viewModelScope.launch {
            when (val result = householdRepository.removeMember(memberId)) {
                is Result.Success -> Unit
                is Result.Failure -> _uiState.update {
                    it.copy(error = HouseholdError.GENERIC, genericErrorMessage = result.message)
                }
            }
        }
    }

    fun retry() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
    }
}
