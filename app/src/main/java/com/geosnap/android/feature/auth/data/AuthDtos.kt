package com.geosnap.android.feature.auth.data

import kotlinx.serialization.Serializable

/**
 * [AUTH - DTO ENTRADA] Molde JSON para POST /api/v1/auth/login.
 * Coincide campo a campo con LoginRequest en geosnap-backend.
 */
@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
)

/**
 * [AUTH - DTO ENTRADA] Molde JSON para POST /api/v1/auth/refresh y POST /api/v1/auth/logout.
 * Coincide con RefreshTokenRequest en geosnap-backend.
 */
@Serializable
data class RefreshTokenRequest(
    val refreshToken: String,
)

/**
 * [AUTH - DTO SALIDA] Respuesta de POST /api/v1/auth/login y POST /api/v1/auth/refresh.
 * Coincide con TokenResponse en geosnap-backend (no incluye user, role ni companyId).
 */
@Serializable
data class TokenResponse(
    val accessToken: String,
    val tokenType: String,
    val expiresInSeconds: Long,
    val refreshToken: String,
    val refreshExpiresInSeconds: Long,
)
