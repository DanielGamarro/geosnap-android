package com.geosnap.android.feature.auth.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.geosnap.android.feature.auth.domain.AuthRepository
import com.geosnap.android.feature.auth.domain.LoginResult
import com.geosnap.android.feature.auth.domain.LoginValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * [AUTH - VIEWMODEL] Coordina el estado y las acciones de LoginScreen (patrón MVVM + UDF).
 *
 * Flujo: LoginScreen (eventos) -> LoginViewModel (validación + corrutina) -> AuthRepository -> geosnap-backend.
 * No importa clases de UI ni Context; sobrevive a rotaciones de pantalla y cancela peticiones en viewModelScope.
 */
class LoginViewModel(
    private val authRepository: AuthRepository,
    private val validator: LoginValidator = LoginValidator(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(newEmail: String) {
        _uiState.update { state ->
            state.copy(
                email = newEmail,
                emailError = null,
                errorMessage = null,
            )
        }
    }

    fun onPasswordChange(newPassword: String) {
        _uiState.update { state ->
            state.copy(
                password = newPassword,
                passwordError = null,
                errorMessage = null,
            )
        }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { state ->
            state.copy(isPasswordVisible = !state.isPasswordVisible)
        }
    }

    fun onLoginClick() {
        val currentState = _uiState.value
        if (currentState.isLoading) return

        val emailError = validator.validateEmail(currentState.email)
        val passwordError = validator.validatePassword(currentState.password)
        if (emailError != null || passwordError != null) {
            _uiState.update { state ->
                state.copy(
                    emailError = emailError,
                    passwordError = passwordError,
                    errorMessage = null,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isLoading = true,
                    emailError = null,
                    passwordError = null,
                    errorMessage = null,
                )
            }

            when (val result = authRepository.login(currentState.email, currentState.password)) {
                is LoginResult.Success -> {
                    // SessionManager ya emitió Authenticated -> GeoSnapNavHost navegará a Home.
                    _uiState.update { state ->
                        state.copy(
                            password = "",
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                }

                is LoginResult.InvalidCredentials -> {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            errorMessage = result.message,
                        )
                    }
                }

                is LoginResult.RateLimited -> {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            errorMessage = result.message,
                        )
                    }
                }

                is LoginResult.ValidationError -> {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            emailError = result.fieldErrors["email"],
                            passwordError = result.fieldErrors["password"],
                            errorMessage = result.message,
                        )
                    }
                }

                is LoginResult.NetworkError -> {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            errorMessage = result.message,
                        )
                    }
                }

                is LoginResult.UnexpectedError -> {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    companion object {
        /** Fábrica explícita para DI manual con AppContainer (sin Hilt ni reflexión). */
        fun factory(authRepository: AuthRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(LoginViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return LoginViewModel(authRepository = authRepository) as T
                }
            }
    }
}
