package com.example.kotlin_login.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.kotlin_login.core.jwt.JwtDecoder
import com.example.kotlin_login.data.remote.RetrofitClient
import com.example.kotlin_login.data.repository.AuthClientException
import com.example.kotlin_login.data.repository.AuthRepository
import com.example.kotlin_login.data.repository.AuthServerUnavailableException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LoginViewModel(
    private val repository: AuthRepository = AuthRepository(RetrofitClient.authApi)
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onSetRegisterMode(isRegister: Boolean) {
        _uiState.update {
            it.copy(
                isRegisterMode = isRegister,
                loginError = null,
                infoMessage = null,
                usernameError = null,
                passwordError = null,
                fullNameError = null
            )
        }
    }

    fun onFullNameChange(value: String) {
        _uiState.update { it.copy(fullName = value, fullNameError = null, loginError = null) }
    }

    fun onRoleSelectedChange(roleSlug: String) {
        _uiState.update { it.copy(selectedRoleSlug = roleSlug, loginError = null) }
    }

    fun onUsernameChange(value: String) {
        _uiState.update { it.copy(username = value, usernameError = null, loginError = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, passwordError = null, loginError = null) }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    private fun resolveRoleFromInput(email: String, selectedRole: String): String {
        val lower = email.lowercase()
        return when {
            lower.contains("voluntario") || lower.contains("alumno") -> "volunteer"
            lower.contains("beneficiario") || lower.contains("vecin") || lower.contains("comunidad") -> "attendee"
            lower.contains("admin") -> "admin"
            lower.contains("docente") || lower.contains("profesor") -> "coordinator"
            else -> selectedRole
        }
    }

    fun onLoginClick() {
        val current = _uiState.value
        val emailPattern = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
        val cleanEmail = current.username.trim()
        val fullNameError = if (current.isRegisterMode && current.fullName.trim().length < 2) {
            "Ingresa tu nombre completo"
        } else null
        val usernameError = when {
            cleanEmail.isBlank() -> "Ingresa tu usuario o correo"
            current.isRegisterMode && !emailPattern.matches(cleanEmail) ->
                "Ingresa un correo electrónico válido (ej: nombre@duocuc.cl)"
            else -> null
        }
        val passwordError = if (current.password.length < 6) "Mínimo 6 caracteres" else null
        if (fullNameError != null || usernameError != null || passwordError != null) {
            _uiState.update {
                it.copy(
                    fullNameError = fullNameError,
                    usernameError = usernameError,
                    passwordError = passwordError
                )
            }
            return
        }

        _uiState.update { it.copy(isLoading = true, loginError = null, infoMessage = null) }

        viewModelScope.launch {
            if (current.isRegisterMode) {
                val registerResult = repository.register(
                    nombre = current.fullName,
                    email = cleanEmail,
                    password = current.password,
                    requestedRole = current.selectedRoleSlug
                )
                registerResult
                    .onSuccess { outcome ->
                        if (!outcome.requiresEmailConfirmation && outcome.accessToken.isNotBlank()) {
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    isSuccess = true,
                                    authToken = outcome.accessToken,
                                    infoMessage = outcome.message
                                )
                            }
                        } else {
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    isSuccess = false,
                                    isRegisterMode = false,
                                    password = "",
                                    infoMessage = outcome.message
                                )
                            }
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isSuccess = false,
                                loginError = err.message ?: "No se pudo completar el registro de la cuenta."
                            )
                        }
                    }
                return@launch
            }

            val result = repository.login(cleanEmail, current.password)
            result
                .onSuccess { response ->
                    val token = response.resolvedAccessToken().ifBlank { response.access_token }
                    val resolvedToken = if (token.startsWith("DEMO_", ignoreCase = true)) {
                        JwtDecoder.createDemoToken(resolveRoleFromInput(cleanEmail, current.selectedRoleSlug))
                    } else {
                        token
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isSuccess = true,
                            authToken = resolvedToken
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isSuccess = false,
                            loginError = err.message ?: "No se pudo iniciar sesión."
                        )
                    }
                }
        }
    }

    fun onErrorShown() {
        _uiState.update { it.copy(loginError = null, infoMessage = null) }
    }
}
