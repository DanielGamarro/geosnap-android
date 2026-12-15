package com.geosnap.android.feature.worklocations.ui

import com.geosnap.android.feature.auth.domain.AuthRepository
import com.geosnap.android.feature.auth.domain.LoginResult
import com.geosnap.android.feature.worklocations.domain.CompanyRole
import com.geosnap.android.feature.worklocations.domain.WorkLocation
import com.geosnap.android.feature.worklocations.domain.WorkLocationRepository
import com.geosnap.android.feature.worklocations.domain.WorkLocationResult
import com.geosnap.android.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WorkLocationsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val officeA = WorkLocation(
        id = "loc-a",
        companyId = "comp-1",
        companyName = "GeoSnap Demo S.L.",
        name = "Oficina Central Demo",
        latitude = 40.4168,
        longitude = -3.7038,
        radiusMeters = 100,
        role = CompanyRole.EMPLOYEE,
    )

    private val officeBAdmin = WorkLocation(
        id = "loc-b",
        companyId = "comp-1",
        companyName = "GeoSnap Demo S.L.",
        name = "Delegación Norte",
        latitude = 40.4500,
        longitude = -3.6900,
        radiusMeters = 150,
        role = CompanyRole.COMPANY_ADMIN,
    )

    @Test
    fun `loads locations on init and auto-selects first office`() = runTest {
        val fakeWorkRepo = FakeWorkLocationRepository(WorkLocationResult.Success(listOf(officeA)))
        val fakeAuthRepo = FakeAuthRepository()

        val viewModel = WorkLocationsViewModel("dev@geosnap.local", fakeWorkRepo, fakeAuthRepo)
        val state = viewModel.uiState.value

        assertFalse(state.isLoading)
        assertEquals(1, state.locations.size)
        assertEquals("loc-a", state.selectedLocationId)
        assertEquals(officeA, state.selectedLocation)
        assertFalse(state.canAccessAdminForSelected)
        assertNull(state.errorMessage)
    }

    @Test
    fun `selecting admin office exposes admin access and preserves selection across refresh`() = runTest {
        val fakeWorkRepo = FakeWorkLocationRepository(
            WorkLocationResult.Success(listOf(officeA, officeBAdmin)),
        )
        val fakeAuthRepo = FakeAuthRepository()

        val viewModel = WorkLocationsViewModel("admin@geosnap.local", fakeWorkRepo, fakeAuthRepo)
        assertEquals("loc-a", viewModel.uiState.value.selectedLocationId)
        assertFalse(viewModel.uiState.value.canAccessAdminForSelected)

        viewModel.onSelectLocation("loc-b")
        assertEquals("loc-b", viewModel.uiState.value.selectedLocationId)
        assertTrue(viewModel.uiState.value.canAccessAdminForSelected)

        // Al recargar, se mantiene la oficina elegida por el usuario.
        viewModel.onRefresh()
        assertEquals(2, fakeWorkRepo.calls)
        assertEquals("loc-b", viewModel.uiState.value.selectedLocationId)
    }

    @Test
    fun `error on initial load can recover on retry`() = runTest {
        val fakeWorkRepo = FakeWorkLocationRepository(
            WorkLocationResult.NetworkError("Sin conexión."),
        )
        val fakeAuthRepo = FakeAuthRepository()

        val viewModel = WorkLocationsViewModel("dev@geosnap.local", fakeWorkRepo, fakeAuthRepo)
        assertEquals("Sin conexión.", viewModel.uiState.value.errorMessage)
        assertTrue(viewModel.uiState.value.locations.isEmpty())

        fakeWorkRepo.nextResult = WorkLocationResult.Success(listOf(officeA))
        viewModel.onRefresh()

        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(1, viewModel.uiState.value.locations.size)
        assertEquals("loc-a", viewModel.uiState.value.selectedLocationId)
        assertEquals("Oficinas actualizadas.", viewModel.feedbackMessages.first())
    }

    @Test
    fun `manual refresh failure emits one-shot feedback message while keeping loaded offices`() = runTest {
        val fakeWorkRepo = FakeWorkLocationRepository(WorkLocationResult.Success(listOf(officeA)))
        val fakeAuthRepo = FakeAuthRepository()

        val viewModel = WorkLocationsViewModel("dev@geosnap.local", fakeWorkRepo, fakeAuthRepo)
        fakeWorkRepo.nextResult = WorkLocationResult.NetworkError("Sin conexión con el servidor.")

        viewModel.onRefresh()

        assertEquals(1, viewModel.uiState.value.locations.size)
        assertEquals("Sin conexión con el servidor.", viewModel.uiState.value.errorMessage)
        assertEquals("Sin conexión con el servidor.", viewModel.feedbackMessages.first())
    }

    @Test
    fun `logout delegates to AuthRepository`() = runTest {
        val fakeWorkRepo = FakeWorkLocationRepository(WorkLocationResult.Success(listOf(officeA)))
        val fakeAuthRepo = FakeAuthRepository()

        val viewModel = WorkLocationsViewModel("dev@geosnap.local", fakeWorkRepo, fakeAuthRepo)
        viewModel.onLogoutClick()

        assertEquals(1, fakeAuthRepo.logoutCalls)
        assertFalse(viewModel.uiState.value.isLoggingOut)
    }

    private class FakeWorkLocationRepository(
        var nextResult: WorkLocationResult,
    ) : WorkLocationRepository {
        var calls = 0

        override suspend fun getWorkLocations(): WorkLocationResult {
            calls++
            return nextResult
        }
    }

    private class FakeAuthRepository : AuthRepository {
        var logoutCalls = 0
        override suspend fun login(email: String, password: String): LoginResult = LoginResult.Success
        override suspend fun logout() {
            logoutCalls++
        }
    }
}
