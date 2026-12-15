package com.geosnap.android.feature.attendance.ui

import com.geosnap.android.feature.attendance.domain.AttendanceHistoryPage
import com.geosnap.android.feature.attendance.domain.AttendanceHistoryRecord
import com.geosnap.android.feature.attendance.domain.AttendanceHistoryResult
import com.geosnap.android.feature.attendance.domain.AttendanceRepository
import com.geosnap.android.feature.attendance.domain.AttendanceStatus
import com.geosnap.android.feature.attendance.domain.AttendanceSubmission
import com.geosnap.android.feature.attendance.domain.AttendanceType
import com.geosnap.android.feature.attendance.domain.RecordAttendanceResult
import com.geosnap.android.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceHistoryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun sampleRecord(id: String) = AttendanceHistoryRecord(
        attendanceId = id,
        workLocationId = "loc-1",
        type = AttendanceType.CHECK_IN,
        status = AttendanceStatus.VALID,
        distanceMeters = 10,
        occurredAtIso = "2026-12-15T08:00:00Z",
        recordedAtIso = "2026-12-15T08:00:01Z",
    )

    @Test
    fun `loads page 0 on init and appends page 1 on loadNextPage`() = runTest {
        val fakeRepo = FakeHistoryRepository(
            pages = mapOf(
                0 to AttendanceHistoryResult.Success(
                    AttendanceHistoryPage(
                        items = listOf(sampleRecord("r1"), sampleRecord("r2")),
                        page = 0,
                        size = 2,
                        totalElements = 3,
                        totalPages = 2,
                    ),
                ),
                1 to AttendanceHistoryResult.Success(
                    AttendanceHistoryPage(
                        items = listOf(sampleRecord("r3")),
                        page = 1,
                        size = 2,
                        totalElements = 3,
                        totalPages = 2,
                    ),
                ),
            ),
        )

        val viewModel = AttendanceHistoryViewModel("comp-1", "GeoSnap Demo S.L.", fakeRepo, pageSize = 2)
        assertEquals(listOf("r1", "r2"), viewModel.uiState.value.items.map { it.attendanceId })
        assertTrue(viewModel.uiState.value.hasNextPage)

        viewModel.onLoadNextPage()
        assertEquals(listOf("r1", "r2", "r3"), viewModel.uiState.value.items.map { it.attendanceId })
        assertFalse(viewModel.uiState.value.hasNextPage)
    }

    @Test
    fun `manual refresh resets to page 0 and emits feedback message`() = runTest {
        val fakeRepo = FakeHistoryRepository(
            pages = mapOf(
                0 to AttendanceHistoryResult.Success(
                    AttendanceHistoryPage(
                        items = listOf(sampleRecord("r1")),
                        page = 0,
                        size = 20,
                        totalElements = 1,
                        totalPages = 1,
                    ),
                ),
            ),
        )
        val viewModel = AttendanceHistoryViewModel("comp-1", "GeoSnap Demo S.L.", fakeRepo)

        viewModel.onRefresh()

        assertEquals("Historial actualizado.", viewModel.feedbackMessages.first())
    }

    private class FakeHistoryRepository(
        private val pages: Map<Int, AttendanceHistoryResult>,
    ) : AttendanceRepository {
        override suspend fun recordAttendance(submission: AttendanceSubmission): RecordAttendanceResult =
            RecordAttendanceResult.NetworkError("unused")

        override suspend fun getAttendanceHistory(
            companyId: String,
            page: Int,
            size: Int,
        ): AttendanceHistoryResult = pages[page] ?: AttendanceHistoryResult.NetworkError("missing page")
    }
}
