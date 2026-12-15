package com.geosnap.android.feature.auth.data

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * [AUTH - CONTRATO RETROFIT] Endpoints públicos de autenticación de geosnap-backend.
 *
 * Equivalente en Spring Boot a un cliente OpenFeign / @HttpExchange.
 * Se ejecuta sobre el OkHttpClient de autenticación (sin TokenAuthenticator) para evitar bucles
 * si /refresh devuelve HTTP 401.
 */
interface AuthApi {

    @POST("api/v1/auth/login")
    suspend fun login(@Body request: LoginRequest): Response<TokenResponse>

    @POST("api/v1/auth/refresh")
    suspend fun refresh(@Body request: RefreshTokenRequest): Response<TokenResponse>

    @POST("api/v1/auth/logout")
    suspend fun logout(@Body request: RefreshTokenRequest): Response<Unit>
}
