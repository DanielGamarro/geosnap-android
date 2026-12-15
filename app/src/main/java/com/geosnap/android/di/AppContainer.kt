package com.geosnap.android.di

import android.content.Context
import com.geosnap.android.BuildConfig
import com.geosnap.android.core.location.AndroidLocationProvider
import com.geosnap.android.core.location.LocationProvider
import com.geosnap.android.core.network.ApiResult
import com.geosnap.android.core.network.AuthInterceptor
import com.geosnap.android.core.network.TokenAuthenticator
import com.geosnap.android.core.network.TokenRefresher
import com.geosnap.android.core.network.safeApiCall
import com.geosnap.android.core.session.AuthTokens
import com.geosnap.android.core.session.EncryptedTokenStorage
import com.geosnap.android.core.session.SessionManager
import com.geosnap.android.core.session.TokenStorage
import com.geosnap.android.feature.attendance.data.AttendanceApi
import com.geosnap.android.feature.attendance.data.AttendanceRepositoryImpl
import com.geosnap.android.feature.attendance.domain.AttendanceRepository
import com.geosnap.android.feature.auth.data.AuthApi
import com.geosnap.android.feature.auth.data.AuthRepositoryImpl
import com.geosnap.android.feature.auth.data.RefreshTokenRequest
import com.geosnap.android.feature.auth.domain.AuthRepository
import com.geosnap.android.feature.worklocations.data.WorkLocationApi
import com.geosnap.android.feature.worklocations.data.WorkLocationRepositoryImpl
import com.geosnap.android.feature.worklocations.domain.WorkLocationRepository
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * [DI MANUAL - CONTENEDOR DE DEPENDENCIAS] Equivalente a un @Configuration de Spring Boot hecho a mano.
 *
 * Centraliza la creación y conexión de todos los singletons compartidos de la app:
 * - Dos clientes OkHttp separados:
 *   1) authOkHttpClient (sin TokenAuthenticator) para /auth/login, /auth/refresh y /auth/logout.
 *   2) authenticatedOkHttpClient (con AuthInterceptor + TokenAuthenticator) para el resto de la API.
 * - SessionManager + EncryptedTokenStorage para persistencia segura con Android Keystore.
 * - Repositorios (AuthRepository ahora; WorkLocationRepository y AttendanceRepository en próximas fases).
 */
class AppContainer(appContext: Context) {

    val json: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private val tokenStorage: TokenStorage = EncryptedTokenStorage(appContext)

    val sessionManager: SessionManager = SessionManager(tokenStorage)

    private val loggingInterceptor: HttpLoggingInterceptor = HttpLoggingInterceptor().apply {
        // HEADERS registra método, ruta y código HTTP en debug sin volcar contraseñas ni tokens del body.
        level = if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor.Level.HEADERS
        } else {
            HttpLoggingInterceptor.Level.NONE
        }
        // Nunca imprimimos tokens Bearer en Logcat aunque estemos en modo debug.
        redactHeader("Authorization")
    }

    /** Cliente HTTP sin TokenAuthenticator: evita bucles infinitos si /auth/refresh devuelve 401. */
    private val baseOkHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    private val authOkHttpClient: OkHttpClient = baseOkHttpClient.newBuilder()
        .addInterceptor(loggingInterceptor)
        .build()

    private val authRetrofit: Retrofit = buildRetrofit(authOkHttpClient)

    private val authApi: AuthApi = authRetrofit.create(AuthApi::class.java)

    private val tokenRefresher: TokenRefresher = TokenRefresher { refreshToken ->
        val result = safeApiCall(json) {
            authApi.refresh(RefreshTokenRequest(refreshToken = refreshToken))
        }
        when (result) {
            is ApiResult.Success -> AuthTokens(
                accessToken = result.data.accessToken,
                refreshToken = result.data.refreshToken,
            )

            else -> null
        }
    }

    /** Cliente HTTP autenticado para endpoints protegidos (/work-locations, /attendance, /admin/...). */
    val authenticatedOkHttpClient: OkHttpClient = baseOkHttpClient.newBuilder()
        .addInterceptor(AuthInterceptor(sessionManager))
        .addInterceptor(loggingInterceptor)
        .authenticator(TokenAuthenticator(sessionManager, tokenRefresher))
        .build()

    val authenticatedRetrofit: Retrofit = buildRetrofit(authenticatedOkHttpClient)

    val authRepository: AuthRepository = AuthRepositoryImpl(
        authApi = authApi,
        sessionManager = sessionManager,
        json = json,
    )

    private val workLocationApi: WorkLocationApi =
        authenticatedRetrofit.create(WorkLocationApi::class.java)

    val workLocationRepository: WorkLocationRepository = WorkLocationRepositoryImpl(
        workLocationApi = workLocationApi,
        json = json,
    )

    val locationProvider: LocationProvider = AndroidLocationProvider(appContext)

    private val attendanceApi: AttendanceApi =
        authenticatedRetrofit.create(AttendanceApi::class.java)

    val attendanceRepository: AttendanceRepository = AttendanceRepositoryImpl(
        attendanceApi = attendanceApi,
        json = json,
    )

    private fun buildRetrofit(client: OkHttpClient): Retrofit {
        val contentType = "application/json".toMediaType()
        return Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
    }

    private companion object {
        const val NETWORK_TIMEOUT_SECONDS = 15L
    }
}
