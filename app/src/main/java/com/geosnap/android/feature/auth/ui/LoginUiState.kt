package com.geosnap.android.feature.auth.ui

/**
 * [AUTH - ESTADO DE PANTALLA] Fotografía inmutable de LoginScreen en cada instante (patrón UDF).
 *
 * LoginViewModel es el único que crea copias modificadas con .copy(...); LoginScreen solo lo lee.
 */
data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val emailError: String? = null,
    val passwordError: String? = null,
    val errorMessage: String? = null,
)
