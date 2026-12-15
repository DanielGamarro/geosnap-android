package com.geosnap.android.feature.attendance.ui

import com.geosnap.android.core.location.LocationProvider
import com.geosnap.android.core.location.LocationReadResult
import com.geosnap.android.core.location.LocationSnapshot
import com.geosnap.android.feature.attendance.domain.AttendanceHistoryResult
import com.geosnap.android.feature.attendance.domain.AttendanceOutcome
import com.geosnap.android.feature.attendance.domain.AttendanceRepository
import com.geosnap.android.feature.attendance.domain.AttendanceStatus
import com.geosnap.android.feature.attendance.domain.AttendanceSubmission
import com.geosnap.android.feature.attendance.domain.AttendanceType
import com.geosnap.android.feature.attendance.domain.RecordAttendanceResult
import com.geosnap.android.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CheckInViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val office = CheckInTargetOffice(
        companyId = "comp-1",
        companyName = "GeoSnap Demo S.L.",
        workLocationId = "loc-1",
        locationName = "Oficina Central Demo",
        latitude = 40.4168,
        longitude = -3.7038,
        radiusMeters = 100,
    )

    private val insideSnapshot = LocationSnapshot(
        latitude = 40.4168,
        longitude = -3.7038,
        accuracyMeters = 5.0,
        isMockLocation = false,
        capturedAtIso = "2026-12-15T14:30:00Z",
    )

    @Test
    fun `permission granted fetches GPS and computes estimated Haversine distance`() = runTest {
        val fakeLocation = FakeLocationProvider(LocationReadResult.Success(insideSnapshot))
        val fakeRepo = FakeAttendanceRepository(
            nextRecordResult = RecordAttendanceResult.Recorded(
                AttendanceOutcome("att-1", AttendanceStatus.VALID, 0L, "2026-12-15T14:30:01Z"),
            ),
        )
        val viewModel = CheckInViewModel(office, fakeLocation, fakeRepo)

        viewModel.onLocationPermissionResult(true)

        val state = viewModel.uiState.value
        assertEquals(0L, state.estimatedDistanceMeters)
        assertEquals(true, state.isInsideEstimatedRadius)
        assertTrue(state.canSubmit)
    }

    @Test
    fun `network error keeps clientRequestId so retry is idempotent, then next attempt gets fresh id`() =
        runTest {
            var counter = 0
            val fakeLocation = FakeLocationProvider(LocationReadResult.Success(insideSnapshot))
            val fakeRepo = FakeAttendanceRepository(
                nextRecordResult = RecordAttendanceResult.NetworkError("Sin conexión."),
            )
            val viewModel = CheckInViewModel(
                office = office,
                locationProvider = fakeLocation,
                attendanceRepository = fakeRepo,
                uuidGenerator = { "uuid-${++counter}" },
            )
            viewModel.onLocationPermissionResult(true)

            // Intento 1: falla por red -> conserva uuid-1.
            viewModel.onSubmitAttendance()
            assertEquals("uuid-1", viewModel.uiState.value.pendingRetryClientRequestId)
            assertEquals("Sin conexión.", viewModel.uiState.value.submitErrorMessage)

            // Reintento 2: vuelve internet -> DEBE reutilizar exactamente uuid-1.
            fakeRepo.nextRecordResult = RecordAttendanceResult.Recorded(
                AttendanceOutcome("att-1", AttendanceStatus.VALID, 0L, "2026-12-15T14:30:05Z"),
            )
            viewModel.onSubmitAttendance()
            assertEquals(2, fakeRepo.submissions.size)
            assertEquals("uuid-1", fakeRepo.submissions[0].clientRequestId)
            assertEquals("uuid-1", fakeRepo.submissions[1].clientRequestId)
            assertNull(viewModel.uiState.value.pendingRetryClientRequestId)
            assertEquals(AttendanceStatus.VALID, viewModel.uiState.value.lastOutcome?.status)

            // Intento 3 (fichaje nuevo): DEBE generar un uuid-2 distinto.
            viewModel.onSelectType(AttendanceType.CHECK_OUT)
            viewModel.onSubmitAttendance()
            assertEquals("uuid-2", fakeRepo.submissions[2].clientRequestId)
            assertNotEquals(fakeRepo.submissions[0].clientRequestId, fakeRepo.submissions[2].clientRequestId)
        }

    @Test
    fun `mock location is still sent to backend for audit and displays 422 MOCK_LOCATION outcome`() =
        runTest {
            val mockSnapshot = insideSnapshot.copy(isMockLocation = true)
            val fakeLocation = FakeLocationProvider(LocationReadResult.Success(mockSnapshot))
            val fakeRepo = FakeAttendanceRepository(
                nextRecordResult = RecordAttendanceResult.Rejected(
                    AttendanceOutcome("att-2", AttendanceStatus.MOCK_LOCATION, 0L, "2026-12-15T14:32:00Z"),
                ),
            )
            val viewModel = CheckInViewModel(office, fakeLocation, fakeRepo)
            viewModel.onLocationPermissionResult(true)

            viewModel.onSubmitAttendance()

            assertEquals(true, fakeRepo.submissions.single().mockLocationDetected)
            assertEquals(AttendanceStatus.MOCK_LOCATION, viewModel.uiState.value.lastOutcome?.status)
        }

    private class FakeLocationProvider(
        var nextResult: LocationReadResult,
    ) : LocationProvider {
        override suspend fun getCurrentLocation(): LocationReadResult = nextResult
    }

    private class FakeAttendanceRepository(
        var nextRecordResult: RecordAttendanceResult,
    ) : AttendanceRepository {
        val submissions = mutableListOf<AttendanceSubmission>()

        override suspend fun recordAttendance(submission: AttendanceSubmission): RecordAttendanceResult {
            submissions.add(submission)
            return nextRecordResult
        }

        override suspend fun getAttendanceHistory(
            companyId: String,
            page: Int,
            size: Int,
        ): AttendanceHistoryResult = AttendanceHistoryResult.NetworkError("unused")
    }
}
