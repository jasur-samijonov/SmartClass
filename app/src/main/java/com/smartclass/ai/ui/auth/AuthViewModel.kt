package com.smartclass.ai.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartclass.ai.data.model.User
import com.smartclass.ai.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val isSuccess: Boolean = false,
    val user: User? = null
)

class AuthViewModel : ViewModel() {
    private val repository = AuthRepository()

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    /**
     * Map common Firebase auth exception messages to short, user-friendly strings.
     * TODO: move these to strings.xml so RU/UZ users see localized messages.
     */
    private fun mapAuthError(t: Throwable, fallback: String): String {
        val msg = t.message.orEmpty()
        return when {
            msg.contains("password is invalid", ignoreCase = true)     -> "Wrong password"
            msg.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) -> "Wrong email or password"
            msg.contains("no user record",   ignoreCase = true)        -> "No account with that email"
            msg.contains("badly formatted",  ignoreCase = true)        -> "Email looks invalid"
            msg.contains("email-already-in-use", ignoreCase = true)    -> "Email is already registered"
            msg.contains("EMAIL_EXISTS",     ignoreCase = true)        -> "Email is already registered"
            msg.contains("WEAK_PASSWORD",    ignoreCase = true)        -> "Password is too weak (min 6 characters)"
            msg.contains("network",          ignoreCase = true)        -> "No internet connection"
            msg.contains("too many requests", ignoreCase = true)       -> "Too many attempts — try again later"
            else -> t.message ?: fallback
        }
    }

    fun signIn(email: String, password: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val result = repository.signIn(email, password)
            result.fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(isLoading = false, isSuccess = true)
                },
                onFailure = {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = mapAuthError(it, "Login failed")
                    )
                }
            )
        }
    }

    fun signUp(name: String, email: String, password: String, role: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val result = repository.signUp(name, email, password, role)
            result.fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(isLoading = false, isSuccess = true)
                },
                onFailure = {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = mapAuthError(it, "Registration failed")
                    )
                }
            )
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
