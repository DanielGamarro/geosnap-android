package com.geosnap.android.core.network

import com.geosnap.android.core.session.AuthTokens
import com.geosnap.android.core.session.SessionManager
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

/**
 * [RED - CONTRATO DE REFRESH] Callback desacoplado que ejecuta POST /api/v1/auth/refresh
 * usando un cliente HTTP independiente (sin TokenAuthenticator) para evitar bucles infinitos.
 */
fun interface TokenRefresher {
    suspend fun refresh(refreshToken: String): AuthTokens?
}

/**
 * [RED - RENOVACIÓN AUTOMÁTICA DE JWT] Intercepta respuestas HTTP 401 y renueva el par de tokens.
 *
 * Clave arquitectónica para geosnap-backend (refresh tokens rotatorios con detección de reuso):
 * Usa bloqueo sincronizado + double-checked locking:
 * 1. Si dos peticiones concurrentes reciben 401 a la vez, solo el primer hilo llama a /auth/refresh.
 * 2. El segundo hilo comprueba que el accessToken guardado ya cambió respecto al de su petición fallida
 *    y reintenta directamente con el nuevo JWT sin reenviar el refreshToken antiguo (evitando que
 *    el backend detecte reutilización y revoque todas las sesiones).
 * 3. Si el refresh falla, limpia la sesión local para redirigir automáticamente al Login.
 */
class TokenAuthenticator(
    private val sessionManager: SessionManager,
    private val tokenRefresher: TokenRefresher,
) : Authenticator {

    private val refreshLock = Any()

    override fun authenticate(route: Route?, response: Response): Request? {
        // Red de seguridad: nunca reintentar más de una vez tras refrescar, ni sobre rutas /auth/.
        if (responseCount(response) >= MAX_AUTH_RETRIES) {
            return null
        }
        val path = response.request.url.encodedPath
        if (path.contains("/api/v1/auth/")) {
            return null
        }

        val failedAccessToken = response.request
            .header(AUTHORIZATION_HEADER)
            ?.removePrefix("Bearer ")
            ?.trim()

        synchronized(refreshLock) {
            val currentTokens = sessionManager.currentTokens() ?: return null

            // Caso A: otro hilo ya completó el refresh mientras esperábamos el lock.
            if (failedAccessToken != null && currentTokens.accessToken != failedAccessToken) {
                return response.request.newBuilder()
                    .header(AUTHORIZATION_HEADER, "Bearer ${currentTokens.accessToken}")
                    .build()
            }

            // Caso B: somos el primer hilo en detectar el 401 -> ejecutamos una única llamada a /refresh.
            val refreshedTokens = runBlocking {
                tokenRefresher.refresh(currentTokens.refreshToken)
            }

            return if (refreshedTokens != null) {
                runBlocking {
                    sessionManager.saveTokens(refreshedTokens)
                }
                response.request.newBuilder()
                    .header(AUTHORIZATION_HEADER, "Bearer ${refreshedTokens.accessToken}")
                    .build()
            } else {
                // El refreshToken caducó o fue revocado: cerramos sesión local y devolvemos null.
                runBlocking {
                    sessionManager.clearSession()
                }
                null
            }
        }
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }

    private companion object {
        const val AUTHORIZATION_HEADER = "Authorization"
        const val MAX_AUTH_RETRIES = 2
    }
}
