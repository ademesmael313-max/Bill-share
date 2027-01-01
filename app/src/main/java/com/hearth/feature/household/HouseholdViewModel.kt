package com.hearth.feature.household

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.core.common.Result
import com.hearth.domain.model.MemberBalanceNotZeroException
import com.hearth.domain.model.MemberRecurringBillException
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
                householdRepository.observeAllMembers(householdId),
                householdRepository.observeBalances(householdId),
            ) { households, members, balances ->
                Triple(households, members, balances)
            }.catch { error ->
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = error.message)
                }
            }.collect { (households, members, balances) ->
                val household = households.firstOrNull { it.id == householdId }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        household = household,
                        members = members,
                        balances = balances,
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
        _uiState.update { it.copy(isAdding = true, error = null, genericErrorMessage = null) }
        viewModelScope.launch {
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

    fun startEditing(memberId: String) {
        val member = _uiState.value.members.firstOrNull { it.id == memberId } ?: return
        _uiState.update {
            it.copy(
                editingMemberId = memberId,
                editingName = member.name,
                error = null,
                genericErrorMessage = null,
            )
        }
    }

    fun onEditingNameChange(value: String) {
        _uiState.update { it.copy(editingName = value, error = null, genericErrorMessage = null) }
    }

    fun cancelEditing() {
        _uiState.update {
            it.copy(editingMemberId = null, editingName = "", error = null, genericErrorMessage = null)
        }
    }

    fun saveMember() {
        val state = _uiState.value
        val memberId = state.editingMemberId ?: return
        if (state.isSaving) return
        if (state.editingName.isBlank()) {
            _uiState.update { it.copy(error = HouseholdError.EMPTY_NAME) }
            return
        }
        _uiState.update { it.copy(isSaving = true, error = null, genericErrorMessage = null) }
        viewModelScope.launch {
            when (val result = householdRepository.updateMember(memberId, state.editingName)) {
                is Result.Success -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        editingMemberId = null,
                        editingName = "",
                    )
                }
                is Result.Failure -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        error = HouseholdError.GENERIC,
                        genericErrorMessage = result.message,
                    )
                }
            }
        }
    }

    fun archiveMember(memberId: String) {
        mutateMember(memberId) { householdRepository.archiveMember(memberId) }
    }

    fun restoreMember(memberId: String) {
        mutateMember(memberId) { householdRepository.restoreMember(memberId) }
    }

    fun removeMember(memberId: String) {
        mutateMember(memberId) { householdRepository.removeMember(memberId) }
    }

    private fun mutateMember(
        memberId: String,
        operation: suspend () -> Result<Unit>,
    ) {
        if (_uiState.value.busyMemberId != null) return
        _uiState.update {
            it.copy(busyMemberId = memberId, error = null, genericErrorMessage = null)
        }
        viewModelScope.launch {
            when (val result = operation()) {
                is Result.Success -> _uiState.update { it.copy(busyMemberId = null) }
                is Result.Failure -> _uiState.update {
                    val balanceError = result.cause is MemberBalanceNotZeroException
                    val recurringBillError = result.cause is MemberRecurringBillException
                    it.copy(
                        busyMemberId = null,
                        error = when {
                            balanceError -> HouseholdError.BALANCE_NOT_ZERO
                            recurringBillError -> HouseholdError.RECURRING_BILLS
                            else -> HouseholdError.GENERIC
                        },
                        genericErrorMessage = if (balanceError || recurringBillError) {
                            null
                        } else {
                            result.message
                        },
                    )
                }
            }
        }
    }

    fun retry() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
    }
}
