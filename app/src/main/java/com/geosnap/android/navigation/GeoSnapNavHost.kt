package com.geosnap.android.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.geosnap.android.core.session.SessionState
import com.geosnap.android.di.AppContainer
import com.geosnap.android.feature.auth.ui.LoginRoute
import com.geosnap.android.feature.auth.ui.LoginViewModel
import com.geosnap.android.feature.worklocations.ui.WorkLocationsRoute
import com.geosnap.android.feature.worklocations.ui.WorkLocationsViewModel
import kotlinx.serialization.Serializable

/**
 * [NAVEGACIÓN - RUTAS TIPADAS] Destinos serializables de Navigation Compose (sin Strings mágicos).
 */
@Serializable
data object LoginDestination

@Serializable
data object HomeDestination

/**
 * [NAVEGACIÓN - GRAFO RAÍZ] Decide la pantalla activa reaccionando a SessionManager.sessionState.
 *
 * Flujo:
 * - SessionState.Loading -> pantalla de espera mientras se descifra DataStore al arrancar.
 * - SessionState.Unauthenticated -> navega a LoginDestination limpiando el historial (back stack).
 * - SessionState.Authenticated -> navega a HomeDestination limpiando Login del back stack.
 */
@Composable
fun GeoSnapNavHost(
    appContainer: AppContainer,
    modifier: Modifier = Modifier,
) {
    val sessionState by appContainer.sessionManager.sessionState.collectAsStateWithLifecycle()

    when (val currentSession = sessionState) {
        SessionState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }

        SessionState.Unauthenticated,
        is SessionState.Authenticated,
        -> {
            val navController = rememberNavController()
            val startDestination: Any = remember {
                if (currentSession is SessionState.Authenticated) {
                    HomeDestination
                } else {
                    LoginDestination
                }
            }

            // Sincroniza cambios posteriores de sesión (login exitoso, logout o refresh revocado).
            LaunchedEffect(currentSession) {
                val currentDestination = navController.currentDestination
                when (currentSession) {
                    SessionState.Unauthenticated -> {
                        if (currentDestination?.hasRoute<LoginDestination>() != true) {
                            navController.navigate(LoginDestination) {
                                popUpTo(0) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    }

                    is SessionState.Authenticated -> {
                        if (currentDestination?.hasRoute<HomeDestination>() != true) {
                            navController.navigate(HomeDestination) {
                                popUpTo(0) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    }

                    SessionState.Loading -> Unit
                }
            }

            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = modifier,
            ) {
                composable<LoginDestination> {
                    val loginViewModel: LoginViewModel = viewModel(
                        factory = LoginViewModel.factory(appContainer.authRepository),
                    )
                    LoginRoute(viewModel = loginViewModel)
                }

                composable<HomeDestination> {
                    val email = (sessionState as? SessionState.Authenticated)?.userEmail
                    val workLocationsViewModel: WorkLocationsViewModel = viewModel(
                        factory = WorkLocationsViewModel.factory(
                            userEmail = email,
                            workLocationRepository = appContainer.workLocationRepository,
                            authRepository = appContainer.authRepository,
                        ),
                    )
                    WorkLocationsRoute(viewModel = workLocationsViewModel)
                }
            }
        }
    }
}
