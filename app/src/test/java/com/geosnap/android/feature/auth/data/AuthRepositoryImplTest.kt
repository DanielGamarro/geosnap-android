package com.geosnap.android.feature.auth.data

import com.geosnap.android.core.session.AuthTokens
import com.geosnap.android.core.session.FakeTokenStorage
import com.geosnap.android.core.session.SessionManager
import com.geosnap.android.core.session.SessionState
import com.geosnap.android.feature.auth.domain.LoginResult
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class AuthRepositoryImplTest {

    private lateinit var server: MockWebServer
    private lateinit var tokenStorage: FakeTokenStorage
    private lateinit var sessionManager: SessionManager
    private lateinit var repository: AuthRepositoryImpl

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        tokenStorage = FakeTokenStorage()
        sessionManager = SessionManager(tokenStorage)

        val authApi = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(AuthApi::class.java)

        repository = AuthRepositoryImpl(authApi, sessionManager, json)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `login 200 stores tokens in SessionManager and emits Authenticated`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "accessToken": "jwt-access-1",
                      "tokenType": "Bearer",
                      "expiresInSeconds": 900,
                      "refreshToken": "opaque-refresh-1",
                      "refreshExpiresInSeconds": 604800
                    }
                    """.trimIndent(),
                ),
        )

        val result = repository.login("  dev@geosnap.local  ", "Dev1234!")

        assertEquals(LoginResult.Success, result)
        assertEquals("jwt-access-1", sessionManager.currentTokens()?.accessToken)
        assertEquals("opaque-refresh-1", sessionManager.currentTokens()?.refreshToken)
        assertEquals("dev@geosnap.local", sessionManager.currentTokens()?.userEmail)
        assertEquals(SessionState.Authenticated("dev@geosnap.local"), sessionManager.sessionState.value)
    }

    @Test
    fun `login 401 with empty body does not crash and returns InvalidCredentials`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401).setBody(""))

        val result = repository.login("dev@geosnap.local", "Wrong!")

        assertTrue(result is LoginResult.InvalidCredentials)
        assertNull(sessionManager.currentTokens())
    }

    @Test
    fun `login 429 from LoginRateLimiter returns RateLimited`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(429)
                .setBody(
                    """
                    {
                      "timestamp": "2026-12-15T12:00:00Z",
                      "status": 429,
                      "error": "Too Many Requests",
                      "message": "Too many failed login attempts.",
                      "path": "/api/v1/auth/login",
                      "fieldErrors": {}
                    }
                    """.trimIndent(),
                ),
        )

        val result = repository.login("dev@geosnap.local", "Wrong!")

        assertTrue(result is LoginResult.RateLimited)
    }

    @Test
    fun `logout revokes remotely on 204 and clears local session`() = runTest {
        sessionManager.saveTokens(AuthTokens("jwt-1", "refresh-1", "dev@geosnap.local"))
        server.enqueue(MockResponse().setResponseCode(204))

        repository.logout()

        val recordedRequest = server.takeRequest()
        assertEquals("/api/v1/auth/logout", recordedRequest.path)
        assertTrue(recordedRequest.body.readUtf8().contains("refresh-1"))
        assertNull(sessionManager.currentTokens())
        assertEquals(SessionState.Unauthenticated, sessionManager.sessionState.value)
    }

    @Test
    fun `logout clears local session even when backend is unreachable`() = runTest {
        sessionManager.saveTokens(AuthTokens("jwt-1", "refresh-1", "dev@geosnap.local"))
        // Apagamos el servidor para simular modo avión / backend caído.
        server.shutdown()

        repository.logout()

        assertNull(sessionManager.currentTokens())
        assertEquals(SessionState.Unauthenticated, sessionManager.sessionState.value)
    }
}
