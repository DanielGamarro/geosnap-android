package com.geosnap.android.feature.worklocations.data

import com.geosnap.android.core.network.AuthInterceptor
import com.geosnap.android.core.session.AuthTokens
import com.geosnap.android.core.session.FakeTokenStorage
import com.geosnap.android.core.session.SessionManager
import com.geosnap.android.feature.worklocations.domain.CompanyRole
import com.geosnap.android.feature.worklocations.domain.WorkLocationResult
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class WorkLocationRepositoryImplTest {

    private lateinit var server: MockWebServer
    private lateinit var sessionManager: SessionManager
    private lateinit var repository: WorkLocationRepositoryImpl

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        sessionManager = SessionManager(FakeTokenStorage())

        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(sessionManager))
            .build()

        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(WorkLocationApi::class.java)

        repository = WorkLocationRepositoryImpl(api, json)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `getWorkLocations sends Bearer header and maps DTOs including unknown future role`() = runTest {
        sessionManager.saveTokens(AuthTokens("jwt-valid-123", "refresh-1", "admin@geosnap.local"))
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    [
                      {
                        "workLocationId": "11111111-1111-1111-1111-111111111111",
                        "companyId": "22222222-2222-2222-2222-222222222222",
                        "companyName": "GeoSnap Demo S.L.",
                        "name": "Oficina Central Demo",
                        "latitude": 40.4168,
                        "longitude": -3.7038,
                        "radiusMeters": 100,
                        "role": "COMPANY_ADMIN"
                      },
                      {
                        "workLocationId": "33333333-3333-3333-3333-333333333333",
                        "companyId": "22222222-2222-2222-2222-222222222222",
                        "companyName": "GeoSnap Demo S.L.",
                        "name": "Sede Futura",
                        "latitude": 41.3851,
                        "longitude": 2.1734,
                        "radiusMeters": 150,
                        "role": "AUDITOR_V2"
                      }
                    ]
                    """.trimIndent(),
                ),
        )

        val result = repository.getWorkLocations()
        val request = server.takeRequest()

        assertEquals("/api/v1/work-locations", request.path)
        assertEquals("Bearer jwt-valid-123", request.getHeader("Authorization"))
        assertTrue(result is WorkLocationResult.Success)
        val locations = (result as WorkLocationResult.Success).locations
        assertEquals(2, locations.size)
        assertEquals("Oficina Central Demo", locations[0].name)
        assertEquals(CompanyRole.COMPANY_ADMIN, locations[0].role)
        assertEquals(100, locations[0].radiusMeters)
        // Tolerancia hacia adelante: un rol futuro no rompe la deserialización.
        assertEquals(CompanyRole.UNKNOWN, locations[1].role)
    }

    @Test
    fun `getWorkLocations returns Unauthorized on 401 with empty body`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401).setBody(""))

        val result = repository.getWorkLocations()

        assertTrue(result is WorkLocationResult.Unauthorized)
    }

    @Test
    fun `getWorkLocations returns NetworkError when server is unreachable`() = runTest {
        server.shutdown()

        val result = repository.getWorkLocations()

        assertTrue(result is WorkLocationResult.NetworkError)
    }
}
