package com.geosnap.android.core.network

import com.geosnap.android.core.session.SessionManager
import okhttp3.Interceptor
import okhttp3.Response

/**
 * [RED - INTERCEPTOR BEARER] Inyecta automáticamente "Authorization: Bearer <accessToken>"
 * en las peticiones hacia endpoints protegidos de geosnap-backend.
 *
 * Flujo: OkHttp (antes de enviar) -> AuthInterceptor -> añade cabecera Bearer -> servidor.
 * Omite /api/v1/auth/login y /api/v1/auth/refresh, y respeta cualquier cabecera Authorization ya fijada.
 */
class AuthInterceptor(
    private val sessionManager: SessionManager,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val path = originalRequest.url.encodedPath

        // No añadimos Bearer en endpoints públicos de autenticación ni sobrescribimos un reintento.
        if (originalRequest.header(AUTHORIZATION_HEADER) != null || isPublicAuthPath(path)) {
            return chain.proceed(originalRequest)
        }

        val accessToken = sessionManager.currentTokens()?.accessToken
        if (accessToken.isNullOrBlank()) {
            return chain.proceed(originalRequest)
        }

        val authenticatedRequest = originalRequest.newBuilder()
            .header(AUTHORIZATION_HEADER, "Bearer $accessToken")
            .build()
        return chain.proceed(authenticatedRequest)
    }

    private fun isPublicAuthPath(path: String): Boolean =
        path.endsWith("/api/v1/auth/login") || path.endsWith("/api/v1/auth/refresh")

    private companion object {
        const val AUTHORIZATION_HEADER = "Authorization"
    }
}
