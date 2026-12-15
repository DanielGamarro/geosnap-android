package com.geosnap.android.feature.attendance.data

import com.geosnap.android.feature.attendance.domain.AttendanceHistoryResult
import com.geosnap.android.feature.attendance.domain.AttendanceStatus
import com.geosnap.android.feature.attendance.domain.AttendanceSubmission
import com.geosnap.android.feature.attendance.domain.AttendanceType
import com.geosnap.android.feature.attendance.domain.RecordAttendanceResult
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class AttendanceRepositoryImplTest {

    private lateinit var server: MockWebServer
    private lateinit var repository: AttendanceRepositoryImpl

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private val sampleSubmission = AttendanceSubmission(
        companyId = "22222222-2222-2222-2222-222222222222",
        workLocationId = "11111111-1111-1111-1111-111111111111",
        clientRequestId = "req-uuid-1",
        type = AttendanceType.CHECK_IN,
        occurredAtIso = "2026-12-15T14:30:00Z",
        latitude = 40.4168,
        longitude = -3.7038,
        accuracyMeters = 10.0,
        mockLocationDetected = false,
        cameraCaptureValid = null,
    )

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()

        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(AttendanceApi::class.java)

        repository = AttendanceRepositoryImpl(api, json)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `recordAttendance 201 returns Recorded with VALID outcome`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setBody(
                    """
                    {
                      "attendanceId": "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa",
                      "status": "VALID",
                      "distanceMeters": 12,
                      "recordedAt": "2026-12-15T14:30:01Z"
                    }
                    """.trimIndent(),
                ),
        )

        val result = repository.recordAttendance(sampleSubmission)

        assertTrue(result is RecordAttendanceResult.Recorded)
        val outcome = (result as RecordAttendanceResult.Recorded).outcome
        assertEquals(AttendanceStatus.VALID, outcome.status)
        assertEquals(12L, outcome.distanceMeters)
    }

    @Test
    fun `recordAttendance 422 parses AttendanceResponse body with OUTSIDE_RADIUS and distance`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(422)
                .setBody(
                    """
                    {
                      "attendanceId": "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb",
                      "status": "OUTSIDE_RADIUS",
                      "distanceMeters": 9250,
                      "recordedAt": "2026-12-15T14:31:00Z"
                    }
                    """.trimIndent(),
                ),
        )

        val result = repository.recordAttendance(sampleSubmission)

        assertTrue(result is RecordAttendanceResult.Rejected)
        val outcome = (result as RecordAttendanceResult.Rejected).outcome
        assertEquals(AttendanceStatus.OUTSIDE_RADIUS, outcome.status)
        assertEquals(9250L, outcome.distanceMeters)
    }

    @Test
    fun `recordAttendance 409 returns Conflict`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(409)
                .setBody(
                    """
                    {
                      "status": 409,
                      "error": "Conflict",
                      "message": "clientRequestId was already used with different attendance data."
                    }
                    """.trimIndent(),
                ),
        )

        val result = repository.recordAttendance(sampleSubmission)

        assertTrue(result is RecordAttendanceResult.Conflict)
    }

    @Test
    fun `getAttendanceHistory parses paginated response and query params`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "items": [
                        {
                          "attendanceId": "cccccccc-cccc-cccc-cccc-cccccccccccc",
                          "workLocationId": "11111111-1111-1111-1111-111111111111",
                          "type": "CHECK_IN",
                          "status": "VALID",
                          "distanceMeters": 15,
                          "occurredAt": "2026-12-15T08:00:00Z",
                          "recordedAt": "2026-12-15T08:00:01Z"
                        }
                      ],
                      "page": 0,
                      "size": 20,
                      "totalElements": 25,
                      "totalPages": 2
                    }
                    """.trimIndent(),
                ),
        )

        val result = repository.getAttendanceHistory("comp-1", page = 0, size = 20)
        val request = server.takeRequest()

        assertEquals("/api/v1/attendance?companyId=comp-1&page=0&size=20", request.path)
        assertTrue(result is AttendanceHistoryResult.Success)
        val page = (result as AttendanceHistoryResult.Success).historyPage
        assertEquals(1, page.items.size)
        assertTrue(page.hasNextPage)
        assertEquals(25L, page.totalElements)
    }
}
