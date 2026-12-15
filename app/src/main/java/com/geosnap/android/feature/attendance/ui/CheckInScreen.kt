package com.geosnap.android.feature.attendance.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geosnap.android.core.location.LocationSnapshot
import com.geosnap.android.feature.attendance.domain.AttendanceOutcome
import com.geosnap.android.feature.attendance.domain.AttendanceStatus
import com.geosnap.android.feature.attendance.domain.AttendanceType
import com.geosnap.android.ui.theme.GeosnapandroidTheme
import java.util.Locale

/**
 * [FICHAJE - RUTA STATEFUL] Solicita permisos GPS en tiempo de ejecución y conecta CheckInViewModel.
 */
@Composable
fun CheckInRoute(
    viewModel: CheckInViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onLocationPermissionResult(granted)
    }

    LaunchedEffect(Unit) {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

        if (hasFine || hasCoarse) {
            viewModel.onLocationPermissionResult(true)
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    CheckInScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onRequestPermission = {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        },
        onRefreshLocation = viewModel::onRefreshLocationClick,
        onSelectType = viewModel::onSelectType,
        onSubmitAttendance = viewModel::onSubmitAttendance,
        onOpenHistory = onNavigateToHistory,
        modifier = modifier,
    )
}

/**
 * [FICHAJE - PANTALLA STATELESS] Muestra GPS en vivo, geofence Haversine, tipo de fichaje y resultado.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CheckInScreen(
    uiState: CheckInUiState,
    onNavigateBack: () -> Unit,
    onRequestPermission: () -> Unit,
    onRefreshLocation: () -> Unit,
    onSelectType: (AttendanceType) -> Unit,
    onSubmitAttendance: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Registrar fichaje",
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = uiState.office.locationName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                        )
                    }
                },
                actions = {
                    if (uiState.hasLocationPermission) {
                        IconButton(
                            onClick = onRefreshLocation,
                            enabled = !uiState.isFetchingLocation && !uiState.isSubmitting,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Actualizar GPS",
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Button(
                        onClick = onSubmitAttendance,
                        enabled = uiState.canSubmit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    ) {
                        if (uiState.isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            val buttonLabel = if (uiState.pendingRetryClientRequestId != null) {
                                "Reintentar envío (${uiState.selectedType.displayName})"
                            } else {
                                "Fichar ${uiState.selectedType.displayName}"
                            }
                            Text(text = buttonLabel)
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OfficeSummaryCard(office = uiState.office)

            GpsStatusCard(
                uiState = uiState,
                onRequestPermission = onRequestPermission,
                onRefreshLocation = onRefreshLocation,
            )

            // Selector de tipo de fichaje (CHECK_IN, CHECK_OUT, BREAK_START, BREAK_END).
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Tipo de registro",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AttendanceType.entries.forEach { type ->
                        FilterChip(
                            selected = uiState.selectedType == type,
                            onClick = { onSelectType(type) },
                            enabled = !uiState.isSubmitting,
                            label = { Text(text = type.displayName) },
                        )
                    }
                }
            }

            if (uiState.submitErrorMessage != null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = uiState.submitErrorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (uiState.pendingRetryClientRequestId != null) {
                            Text(
                                text = "ID idempotente conservado: ${uiState.pendingRetryClientRequestId.take(8)}…",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }

            if (uiState.lastOutcome != null) {
                AttendanceOutcomeCard(
                    outcome = uiState.lastOutcome,
                    onOpenHistory = onOpenHistory,
                )
            }
        }
    }
}

@Composable
private fun OfficeSummaryCard(office: CheckInTargetOffice) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = office.locationName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${office.companyName} · Radio geofence: ${office.radiusMeters} m",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun GpsStatusCard(
    uiState: CheckInUiState,
    onRequestPermission: () -> Unit,
    onRefreshLocation: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (uiState.hasLocationPermission) {
                        Icons.Filled.GpsFixed
                    } else {
                        Icons.Filled.LocationOff
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Posición GPS actual",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            when {
                !uiState.hasLocationPermission -> {
                    Text(
                        text = uiState.locationError
                            ?: "GeoSnap necesita tu ubicación precisa para verificar el geofence de tu oficina.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = onRequestPermission) {
                        Text(text = "Conceder permiso de ubicación")
                    }
                }

                uiState.isFetchingLocation -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = "Obteniendo coordenadas GPS frescas...",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                uiState.locationError != null -> {
                    Text(
                        text = uiState.locationError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    OutlinedButton(onClick = onRefreshLocation) {
                        Text(text = "Reintentar lectura GPS")
                    }
                }

                uiState.locationSnapshot != null -> {
                    val snapshot = uiState.locationSnapshot
                    val distance = uiState.estimatedDistanceMeters
                    val inside = uiState.isInsideEstimatedRadius == true

                    Text(
                        text = String.format(
                            Locale.US,
                            "Lat: %.5f · Lon: %.5f%s",
                            snapshot.latitude,
                            snapshot.longitude,
                            snapshot.accuracyMeters?.let { " · Precisión ±${it.toInt()} m" }.orEmpty(),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (distance != null) {
                        val badgeContainer = if (inside) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        }
                        val badgeContent = if (inside) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        }
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = badgeContainer,
                            contentColor = badgeContent,
                        ) {
                            Text(
                                text = if (inside) {
                                    "A $distance m (dentro del radio de ${uiState.office.radiusMeters} m)"
                                } else {
                                    "A $distance m (fuera del radio de ${uiState.office.radiusMeters} m)"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }

                    if (snapshot.isMockLocation) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Ubicación simulada (Fake GPS) detectada. Si registras el fichaje, el servidor lo auditará y rechazará como MOCK_LOCATION.",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceOutcomeCard(
    outcome: AttendanceOutcome,
    onOpenHistory: () -> Unit,
) {
    val accepted = outcome.status.isAccepted
    val containerColor = if (accepted) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = if (accepted) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onErrorContainer
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (accepted) Icons.Filled.CheckCircle else Icons.Filled.Error,
                    contentDescription = null,
                )
                Text(
                    text = if (accepted) {
                        "Fichaje registrado (${outcome.status.displayName})"
                    } else {
                        "Fichaje rechazado (${outcome.status.displayName})"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            val detailText = when (outcome.status) {
                AttendanceStatus.VALID ->
                    "El servidor validó tu posición dentro del geofence (${outcome.distanceMeters} m)."

                AttendanceStatus.OUTSIDE_RADIUS ->
                    "Distancia calculada por el servidor: ${outcome.distanceMeters} m (fuera del radio permitido). Quedó registrado en auditoría."

                AttendanceStatus.MOCK_LOCATION ->
                    "El servidor rechazó el fichaje por detección de ubicación simulada (${outcome.distanceMeters} m)."

                AttendanceStatus.INVALID_CAPTURE ->
                    "El servidor rechazó el fichaje por captura de cámara no válida."

                AttendanceStatus.UNKNOWN ->
                    "Respuesta registrada por el servidor (${outcome.distanceMeters} m)."
            }
            Text(
                text = detailText,
                style = MaterialTheme.typography.bodyMedium,
            )

            Text(
                text = "Registrado: ${AttendanceDateFormatter.formatLocalDateTime(outcome.recordedAtIso)}",
                style = MaterialTheme.typography.labelMedium,
            )

            Spacer(modifier = Modifier.height(4.dp))

            OutlinedButton(onClick = onOpenHistory) {
                Icon(
                    imageVector = Icons.Filled.History,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Ver historial de fichajes")
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CheckInScreenPreview() {
    GeosnapandroidTheme {
        CheckInScreen(
            uiState = CheckInUiState(
                office = CheckInTargetOffice(
                    companyId = "comp-1",
                    companyName = "GeoSnap Demo S.L.",
                    workLocationId = "loc-1",
                    locationName = "Oficina Central Demo",
                    latitude = 40.4168,
                    longitude = -3.7038,
                    radiusMeters = 100,
                ),
                hasLocationPermission = true,
                locationSnapshot = LocationSnapshot(
                    latitude = 40.41685,
                    longitude = -3.70381,
                    accuracyMeters = 8.0,
                    isMockLocation = false,
                    capturedAtIso = "2026-12-15T14:30:00Z",
                ),
                estimatedDistanceMeters = 6L,
                lastOutcome = AttendanceOutcome(
                    attendanceId = "att-1",
                    status = AttendanceStatus.VALID,
                    distanceMeters = 6L,
                    recordedAtIso = "2026-12-15T14:30:01Z",
                ),
            ),
            onNavigateBack = {},
            onRequestPermission = {},
            onRefreshLocation = {},
            onSelectType = {},
            onSubmitAttendance = {},
            onOpenHistory = {},
        )
    }
}
