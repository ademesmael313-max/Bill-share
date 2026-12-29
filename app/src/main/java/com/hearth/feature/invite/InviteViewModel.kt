package com.hearth.feature.invite

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.core.common.Result
import com.hearth.domain.model.AuthUser
import com.hearth.domain.repository.AuthRepository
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
    private val authRepository: AuthRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(InviteUiState())
    val uiState: StateFlow<InviteUiState> = _uiState.asStateFlow()
    private var automaticCode: String? = null

    init {
        viewModelScope.launch {
            authRepository.observeAuth().collect { user ->
                _uiState.update { it.copy(authUser = user) }
            }
        }
    }

    fun onCodeChange(value: String) = _uiState.update {
        it.copy(code = value, error = null, message = null, redeemedHouseholdId = null)
    }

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
        automaticCode = null
        redeemInvite(_uiState.value.code)
    }

    /** Redeems a deep-linked code once after the current user is known. */
    fun redeemInviteAutomatically() {
        val code = _uiState.value.code.trim()
        if (code.isBlank() || automaticCode == code || _uiState.value.isBusy) return
        automaticCode = code
        redeemInvite(code)
    }

    fun consumeRedemption() = _uiState.update { it.copy(redeemedHouseholdId = null) }

    private fun redeemInvite(code: String) {
        val normalizedCode = code.trim()
        if (normalizedCode.isBlank() || _uiState.value.isBusy) {
            if (normalizedCode.isBlank()) _uiState.update { it.copy(error = "Enter an invite code") }
            return
        }
        _uiState.update { it.copy(isBusy = true, error = null, message = null, redeemedHouseholdId = null) }
        viewModelScope.launch {
            when (val result = inviteRepository.redeemInvite(normalizedCode)) {
                is Result.Success -> _uiState.update {
                    it.copy(
                        isBusy = false,
                        redeemedHouseholdId = result.value.householdId,
                        message = "Joined ${result.value.householdName ?: "the household"}. Your history is ready to sync.",
                    )
                }
                is Result.Failure -> _uiState.update {
                    it.copy(isBusy = false, error = result.message)
                }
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
    val authUser: AuthUser? = null,
    val redeemedHouseholdId: String? = null,
)
