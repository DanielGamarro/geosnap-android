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
import androidx.navigation.toRoute
import com.geosnap.android.core.session.SessionState
import com.geosnap.android.di.AppContainer
import com.geosnap.android.feature.attendance.ui.AttendanceHistoryRoute
import com.geosnap.android.feature.attendance.ui.AttendanceHistoryViewModel
import com.geosnap.android.feature.attendance.ui.CheckInRoute
import com.geosnap.android.feature.attendance.ui.CheckInTargetOffice
import com.geosnap.android.feature.attendance.ui.CheckInViewModel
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

@Serializable
data class CheckInDestination(
    val companyId: String,
    val companyName: String,
    val workLocationId: String,
    val locationName: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Int,
)

@Serializable
data class HistoryDestination(
    val companyId: String,
    val companyName: String,
)

/**
 * [NAVEGACIÓN - GRAFO RAÍZ] Decide la pantalla activa reaccionando a SessionManager.sessionState
 * y gestiona la navegación interna del usuario autenticado (Home -> CheckIn / History).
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

            // Sincroniza cambios globales de sesión (login exitoso, logout o refresh revocado).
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
                        val isAlreadyInAuthenticatedFlow =
                            currentDestination?.hasRoute<HomeDestination>() == true ||
                                currentDestination?.hasRoute<CheckInDestination>() == true ||
                                currentDestination?.hasRoute<HistoryDestination>() == true
                        if (!isAlreadyInAuthenticatedFlow) {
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
                    WorkLocationsRoute(
                        viewModel = workLocationsViewModel,
                        onCheckInClick = { location ->
                            navController.navigate(
                                CheckInDestination(
                                    companyId = location.companyId,
                                    companyName = location.companyName,
                                    workLocationId = location.id,
                                    locationName = location.name,
                                    latitude = location.latitude,
                                    longitude = location.longitude,
                                    radiusMeters = location.radiusMeters,
                                ),
                            )
                        },
                        onHistoryClick = { location ->
                            navController.navigate(
                                HistoryDestination(
                                    companyId = location.companyId,
                                    companyName = location.companyName,
                                ),
                            )
                        },
                    )
                }

                composable<CheckInDestination> { backStackEntry ->
                    val route = backStackEntry.toRoute<CheckInDestination>()
                    val office = CheckInTargetOffice(
                        companyId = route.companyId,
                        companyName = route.companyName,
                        workLocationId = route.workLocationId,
                        locationName = route.locationName,
                        latitude = route.latitude,
                        longitude = route.longitude,
                        radiusMeters = route.radiusMeters,
                    )
                    val checkInViewModel: CheckInViewModel = viewModel(
                        factory = CheckInViewModel.factory(
                            office = office,
                            locationProvider = appContainer.locationProvider,
                            attendanceRepository = appContainer.attendanceRepository,
                        ),
                    )
                    CheckInRoute(
                        viewModel = checkInViewModel,
                        onNavigateBack = { navController.popBackStack() },
                        onNavigateToHistory = {
                            navController.navigate(
                                HistoryDestination(
                                    companyId = route.companyId,
                                    companyName = route.companyName,
                                ),
                            )
                        },
                    )
                }

                composable<HistoryDestination> { backStackEntry ->
                    val route = backStackEntry.toRoute<HistoryDestination>()
                    val historyViewModel: AttendanceHistoryViewModel = viewModel(
                        factory = AttendanceHistoryViewModel.factory(
                            companyId = route.companyId,
                            companyName = route.companyName,
                            attendanceRepository = appContainer.attendanceRepository,
                        ),
                    )
                    AttendanceHistoryRoute(
                        viewModel = historyViewModel,
                        onNavigateBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}
