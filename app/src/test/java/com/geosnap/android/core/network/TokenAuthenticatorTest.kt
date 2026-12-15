package com.geosnap.android.core.network

import com.geosnap.android.core.session.AuthTokens
import com.geosnap.android.core.session.FakeTokenStorage
import com.geosnap.android.core.session.SessionManager
import com.geosnap.android.core.session.SessionState
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class TokenAuthenticatorTest {

    private lateinit var server: MockWebServer
    private lateinit var sessionManager: SessionManager

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        sessionManager = SessionManager(FakeTokenStorage())
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `concurrent 401 responses trigger refresh exactly once and retry both requests with new token`() =
        runBlocking {
            sessionManager.saveTokens(
                AuthTokens(
                    accessToken = "expired-jwt",
                    refreshToken = "refresh-v1",
                    userEmail = "dev@geosnap.local",
                ),
            )

            // El servidor rechaza con 401 el token caducado y acepta con 200 el token renovado.
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    return if (request.getHeader("Authorization") == "Bearer fresh-jwt") {
                        MockResponse().setResponseCode(200).setBody("ok")
                    } else {
                        MockResponse().setResponseCode(401)
                    }
                }
            }

            val refreshCount = AtomicInteger(0)
            val authenticator = TokenAuthenticator(
                sessionManager = sessionManager,
                tokenRefresher = TokenRefresher { usedRefreshToken ->
                    assertEquals("refresh-v1", usedRefreshToken)
                    refreshCount.incrementAndGet()
                    delay(100) // Simula latencia de red para forzar concurrencia real entre ambos hilos.
                    AuthTokens(accessToken = "fresh-jwt", refreshToken = "refresh-v2")
                },
            )

            val client = OkHttpClient.Builder()
                .addInterceptor(AuthInterceptor(sessionManager))
                .authenticator(authenticator)
                .build()

            val executor = Executors.newFixedThreadPool(2)
            try {
                val url = server.url("/api/v1/work-locations")
                val callTask = Callable {
                    client.newCall(Request.Builder().url(url).build()).execute().use { it.code }
                }
                val futures = executor.invokeAll(listOf(callTask, callTask))
                assertEquals(200, futures[0].get())
                assertEquals(200, futures[1].get())
            } finally {
                executor.shutdownNow()
            }

            // Crítico para geosnap-backend: solo 1 llamada a /refresh (evita detección de reuso).
            assertEquals(1, refreshCount.get())
            assertEquals("fresh-jwt", sessionManager.currentTokens()?.accessToken)
            assertEquals("refresh-v2", sessionManager.currentTokens()?.refreshToken)
            assertEquals("dev@geosnap.local", sessionManager.currentTokens()?.userEmail)
        }

    @Test
    fun `failed refresh clears local session and stops retrying`() = runBlocking {
        sessionManager.saveTokens(
            AuthTokens(
                accessToken = "expired-jwt",
                refreshToken = "revoked-refresh",
                userEmail = "dev@geosnap.local",
            ),
        )
        server.enqueue(MockResponse().setResponseCode(401))

        val refreshCount = AtomicInteger(0)
        val authenticator = TokenAuthenticator(
            sessionManager = sessionManager,
            tokenRefresher = TokenRefresher {
                refreshCount.incrementAndGet()
                null // Simula que /api/v1/auth/refresh devolvió 401.
            },
        )

        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(sessionManager))
            .authenticator(authenticator)
            .build()

        val responseCode = client.newCall(
            Request.Builder().url(server.url("/api/v1/work-locations")).build(),
        ).execute().use { it.code }

        assertEquals(401, responseCode)
        assertEquals(1, refreshCount.get())
        assertNull(sessionManager.currentTokens())
        assertEquals(SessionState.Unauthenticated, sessionManager.sessionState.value)
    }
}
