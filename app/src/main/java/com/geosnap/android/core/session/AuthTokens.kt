package com.geosnap.android.core.session

/**
 * [SESIÓN - MODELO] Par de tokens activos del usuario autenticado.
 *
 * - accessToken: JWT HS256 de corta duración (15 min) enviado en Authorization: Bearer <token>.
 * - refreshToken: token opaco de larga duración (7 días) rotatorio usado para renovar sesión.
 * - userEmail: correo recordado localmente para mostrar feedback en UI (opcional).
 */
data class AuthTokens(
    val accessToken: String,
    val refreshToken: String,
    val userEmail: String? = null,
)
