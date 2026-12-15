package com.geosnap.android.feature.auth.domain

/**
 * [AUTH - RESULTADO DE DOMINIO] Desenlaces de negocio de la operación de login.
 *
 * Traduce los códigos HTTP del backend (200, 400, 401, 429, fallos de red) a estados semánticos
 * que LoginViewModel puede pintar directamente sin acoplarse a Retrofit ni a códigos HTTP.
 */
sealed interface LoginResult {
    data object Success : LoginResult
    data class InvalidCredentials(val message: String) : LoginResult
    data class RateLimited(val message: String) : LoginResult
    data class ValidationError(
        val message: String,
        val fieldErrors: Map<String, String> = emptyMap(),
    ) : LoginResult

    data class NetworkError(val message: String) : LoginResult
    data class UnexpectedError(val message: String) : LoginResult
}

/**
 * [AUTH - CONTRATO DE REPOSITORIO] Define qué operaciones de autenticación ofrece la capa de datos.
 *
 * Flujo: LoginViewModel -> AuthRepository (interfaz) -> AuthRepositoryImpl (red + SessionManager).
 * Permite sustituir la implementación real por un FakeAuthRepository en los tests unitarios.
 */
interface AuthRepository {
    suspend fun login(email: String, password: String): LoginResult
    suspend fun logout()
}
