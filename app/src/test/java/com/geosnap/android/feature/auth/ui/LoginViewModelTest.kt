package com.geosnap.android.feature.auth.ui

import com.geosnap.android.feature.auth.domain.AuthRepository
import com.geosnap.android.feature.auth.domain.LoginResult
import com.geosnap.android.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `invalid inputs fail locally without calling repository`() = runTest {
        val fakeRepository = FakeAuthRepository(nextResult = LoginResult.Success)
        val viewModel = LoginViewModel(fakeRepository)

        viewModel.onEmailChange("correo-invalido")
        viewModel.onPasswordChange("")
        viewModel.onLoginClick()

        val state = viewModel.uiState.value
        assertNotNull(state.emailError)
        assertNotNull(state.passwordError)
        assertEquals(0, fakeRepository.loginCalls)
    }

    @Test
    fun `successful login clears password and finishes loading`() = runTest {
        val fakeRepository = FakeAuthRepository(nextResult = LoginResult.Success)
        val viewModel = LoginViewModel(fakeRepository)

        viewModel.onEmailChange("dev@geosnap.local")
        viewModel.onPasswordChange("Dev1234!")
        viewModel.onLoginClick()

        val state = viewModel.uiState.value
        assertEquals(1, fakeRepository.loginCalls)
        assertEquals("dev@geosnap.local", fakeRepository.lastEmail)
        assertFalse(state.isLoading)
        assertEquals("", state.password)
        assertNull(state.errorMessage)
    }

    @Test
    fun `invalid credentials 401 exposes readable error message`() = runTest {
        val fakeRepository = FakeAuthRepository(
            nextResult = LoginResult.InvalidCredentials("Correo o contraseña incorrectos."),
        )
        val viewModel = LoginViewModel(fakeRepository)

        viewModel.onEmailChange("dev@geosnap.local")
        viewModel.onPasswordChange("WrongPass!")
        viewModel.onLoginClick()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("Correo o contraseña incorrectos.", state.errorMessage)
    }

    @Test
    fun `rate limited 429 and network errors expose readable messages`() = runTest {
        val fakeRepository = FakeAuthRepository(
            nextResult = LoginResult.RateLimited("Demasiados intentos."),
        )
        val viewModel = LoginViewModel(fakeRepository)

        viewModel.onEmailChange("dev@geosnap.local")
        viewModel.onPasswordChange("Dev1234!")
        viewModel.onLoginClick()
        assertEquals("Demasiados intentos.", viewModel.uiState.value.errorMessage)

        fakeRepository.nextResult = LoginResult.NetworkError("Sin conexión.")
        viewModel.onLoginClick()
        assertEquals("Sin conexión.", viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `typing clears error state and visibility toggle flips flag`() {
        val fakeRepository = FakeAuthRepository(
            nextResult = LoginResult.InvalidCredentials("Error"),
        )
        val viewModel = LoginViewModel(fakeRepository)

        viewModel.onEmailChange("dev@geosnap.local")
        viewModel.onPasswordChange("Wrong!")
        viewModel.onLoginClick()
        assertNotNull(viewModel.uiState.value.errorMessage)

        viewModel.onPasswordChange("Dev1234!")
        assertNull(viewModel.uiState.value.errorMessage)

        assertFalse(viewModel.uiState.value.isPasswordVisible)
        viewModel.onTogglePasswordVisibility()
        assertTrue(viewModel.uiState.value.isPasswordVisible)
    }

    private class FakeAuthRepository(
        var nextResult: LoginResult,
    ) : AuthRepository {
        var loginCalls = 0
        var lastEmail: String? = null

        override suspend fun login(email: String, password: String): LoginResult {
            loginCalls++
            lastEmail = email
            return nextResult
        }

        override suspend fun logout() = Unit
    }
}
