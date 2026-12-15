package com.geosnap.android.feature.auth.data

import com.geosnap.android.core.network.ApiResult
import com.geosnap.android.core.network.safeApiCall
import com.geosnap.android.core.network.safeEmptyApiCall
import com.geosnap.android.core.session.AuthTokens
import com.geosnap.android.core.session.SessionManager
import com.geosnap.android.feature.auth.domain.AuthRepository
import com.geosnap.android.feature.auth.domain.LoginResult
import kotlinx.serialization.json.Json

/**
 * [AUTH - REPOSITORIO] Implementación real de AuthRepository.
 *
 * Flujo de login:
 * LoginViewModel -> AuthRepositoryImpl -> AuthApi (POST /api/v1/auth/login)
 *   -> si 200 OK: guarda tokens cifrados en SessionManager y devuelve LoginResult.Success.
 *   -> si error HTTP/red: mapea a un LoginResult legible para la interfaz.
 *
 * Flujo de logout (best-effort remoto + borrado local obligatorio):
 * Intenta revocar el refreshToken en POST /api/v1/auth/logout y, falle o no la red,
 * limpia siempre la sesión local en finally para no dejar al usuario atrapado.
 */
class AuthRepositoryImpl(
    private val authApi: AuthApi,
    private val sessionManager: SessionManager,
    private val json: Json,
) : AuthRepository {

    override suspend fun login(email: String, password: String): LoginResult {
        val normalizedEmail = email.trim()
        val result = safeApiCall(json) {
            authApi.login(LoginRequest(email = normalizedEmail, password = password))
        }

        return when (result) {
            is ApiResult.Success -> {
                val tokenResponse = result.data
                sessionManager.saveTokens(
                    AuthTokens(
                        accessToken = tokenResponse.accessToken,
                        refreshToken = tokenResponse.refreshToken,
                        userEmail = normalizedEmail,
                    ),
                )
                LoginResult.Success
            }

            is ApiResult.HttpError -> mapHttpError(result)

            is ApiResult.NetworkError -> LoginResult.NetworkError(
                message = "No se pudo conectar con el servidor. Comprueba tu conexión e inténtalo de nuevo.",
            )
        }
    }

    override suspend fun logout() {
        val refreshToken = sessionManager.currentTokens()?.refreshToken
        try {
            if (!refreshToken.isNullOrBlank()) {
                safeEmptyApiCall(json) {
                    authApi.logout(RefreshTokenRequest(refreshToken = refreshToken))
                }
            }
        } finally {
            // Siempre limpiamos los tokens locales aunque el backend esté caído o sin cobertura.
            sessionManager.clearSession()
        }
    }

    private fun mapHttpError(error: ApiResult.HttpError): LoginResult {
        val backendMessage = error.apiError?.message
        return when (error.statusCode) {
            401 -> LoginResult.InvalidCredentials(
                message = "Correo o contraseña incorrectos.",
            )

            429 -> LoginResult.RateLimited(
                message = "Demasiados intentos de inicio de sesión. Espera unos minutos e inténtalo de nuevo.",
            )

            400 -> LoginResult.ValidationError(
                message = backendMessage ?: "Revisa los datos introducidos.",
                fieldErrors = error.apiError?.fieldErrors.orEmpty(),
            )

            else -> LoginResult.UnexpectedError(
                message = backendMessage ?: "Error inesperado del servidor (HTTP ${error.statusCode}).",
            )
        }
    }
}
