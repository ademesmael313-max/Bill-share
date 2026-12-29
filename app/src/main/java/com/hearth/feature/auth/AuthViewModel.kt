package com.hearth.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.core.common.Result
import com.hearth.data.firebase.FirebaseServices
import com.hearth.domain.model.AuthUser
import com.hearth.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val services: FirebaseServices,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState(isConfigured = services.isConfigured))
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.observeAuth().collect { user ->
                _uiState.update { it.copy(user = user, isBusy = false) }
            }
        }
    }

    fun onEmailChange(value: String) = _uiState.update { it.copy(email = value, error = null) }
    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value, error = null) }
    fun onGoogleError(message: String?) = _uiState.update {
        it.copy(error = message ?: "Google sign-in failed", isBusy = false)
    }

    fun signInWithEmail() = authenticate { authRepository.signInWithEmail(_uiState.value.email, _uiState.value.password) }
    fun createWithEmail() = authenticate { authRepository.createWithEmail(_uiState.value.email, _uiState.value.password) }
    fun signInWithGoogle(idToken: String?) = authenticate { authRepository.signInWithGoogle(idToken) }

    fun signOut() {
        _uiState.update { it.copy(signedInJustNow = false) }
        viewModelScope.launch { authRepository.signOut() }
    }

    fun consumeSignedIn() = _uiState.update { it.copy(signedInJustNow = false) }

    private fun authenticate(block: suspend () -> Result<AuthUser>) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(isBusy = true, error = null) }
        viewModelScope.launch {
            when (val result = block()) {
                is Result.Success -> _uiState.update {
                    it.copy(isBusy = false, user = result.value, password = "", signedInJustNow = true)
                }
                is Result.Failure -> _uiState.update {
                    it.copy(isBusy = false, error = result.message)
                }
            }
        }
    }
}

data class AuthUiState(
    val email: String = "",
    val password: String = "",
    val user: AuthUser? = null,
    val isBusy: Boolean = false,
    val isConfigured: Boolean = false,
    val error: String? = null,
    val signedInJustNow: Boolean = false,
)
