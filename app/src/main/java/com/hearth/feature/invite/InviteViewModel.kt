package com.hearth.feature.invite

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.core.common.Result
import com.hearth.domain.repository.InviteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class InviteViewModel @Inject constructor(
    private val inviteRepository: InviteRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(InviteUiState())
    val uiState: StateFlow<InviteUiState> = _uiState.asStateFlow()

    fun onCodeChange(value: String) = _uiState.update { it.copy(code = value, error = null, message = null) }

    fun createInvite(householdId: String) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(isBusy = true, error = null, message = null) }
        viewModelScope.launch {
            when (val result = inviteRepository.createInvite(householdId)) {
                is Result.Success -> _uiState.update {
                    it.copy(
                        isBusy = false,
                        code = result.value.code,
                        inviteLink = result.value.link,
                        message = "Invite created. It expires at ${result.value.expiresAt}.",
                    )
                }
                is Result.Failure -> _uiState.update { it.copy(isBusy = false, error = result.message) }
            }
        }
    }

    fun redeemInvite() {
        val code = _uiState.value.code.trim()
        if (code.isBlank() || _uiState.value.isBusy) {
            _uiState.update { it.copy(error = "Enter an invite code") }
            return
        }
        _uiState.update { it.copy(isBusy = true, error = null, message = null) }
        viewModelScope.launch {
            when (val result = inviteRepository.redeemInvite(code)) {
                is Result.Success -> _uiState.update {
                    it.copy(
                        isBusy = false,
                        message = "Joined ${result.value.householdName ?: "the household"}. Your history is ready to sync.",
                    )
                }
                is Result.Failure -> _uiState.update { it.copy(isBusy = false, error = result.message) }
            }
        }
    }
}

data class InviteUiState(
    val code: String = "",
    val inviteLink: String? = null,
    val isBusy: Boolean = false,
    val error: String? = null,
    val message: String? = null,
)
