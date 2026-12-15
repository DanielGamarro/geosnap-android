package com.geosnap.android.feature.attendance.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.geosnap.android.core.location.HaversineCalculator
import com.geosnap.android.core.location.LocationProvider
import com.geosnap.android.core.location.LocationReadResult
import com.geosnap.android.core.location.LocationSnapshot
import com.geosnap.android.feature.attendance.domain.AttendanceRepository
import com.geosnap.android.feature.attendance.domain.AttendanceSubmission
import com.geosnap.android.feature.attendance.domain.AttendanceType
import com.geosnap.android.feature.attendance.domain.RecordAttendanceResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * [FICHAJE - VIEWMODEL] Coordina lectura GPS, cálculo Haversine, detección Mock e idempotencia.
 *
 * Clave de idempotencia (clientRequestId):
 * - Si el envío falla por red (NetworkError), guardamos pendingAttempt con su clientRequestId y
 *   occurredAt originales para que el reintento envíe exactamente los mismos datos al backend
 *   sin duplicar registros en PostgreSQL.
 * - Si el usuario cambia de tipo de fichaje o actualiza el GPS, o cuando el servidor devuelve una
 *   respuesta definitiva (201, 422, 409, 400), descartamos pendingAttempt para generar un UUID nuevo.
 */
class CheckInViewModel(
    office: CheckInTargetOffice,
    private val locationProvider: LocationProvider,
    private val attendanceRepository: AttendanceRepository,
    private val uuidGenerator: () -> String = { UUID.randomUUID().toString() },
) : ViewModel() {

    private data class PendingAttempt(
        val clientRequestId: String,
        val type: AttendanceType,
        val snapshot: LocationSnapshot,
    )

    private var pendingAttempt: PendingAttempt? = null

    private val _uiState = MutableStateFlow(CheckInUiState(office = office))
    val uiState: StateFlow<CheckInUiState> = _uiState.asStateFlow()

    fun onLocationPermissionResult(granted: Boolean) {
        _uiState.update { state ->
            state.copy(
                hasLocationPermission = granted,
                locationError = if (granted) null else "Necesitas conceder el permiso de ubicación para fichar.",
            )
        }
        if (granted) {
            fetchCurrentLocation()
        }
    }

    fun onRefreshLocationClick() {
        if (!_uiState.value.hasLocationPermission || _uiState.value.isFetchingLocation) return
        fetchCurrentLocation()
    }

    fun onSelectType(type: AttendanceType) {
        if (_uiState.value.selectedType == type) return
        // Cambiar el tipo implica una nueva intención de fichaje -> nuevo clientRequestId.
        pendingAttempt = null
        _uiState.update { state ->
            state.copy(
                selectedType = type,
                pendingRetryClientRequestId = null,
                submitErrorMessage = null,
            )
        }
    }

    fun onSubmitAttendance() {
        val current = _uiState.value
        val snapshot = current.locationSnapshot ?: return
        if (!current.canSubmit) return

        // Reutilizamos el mismo clientRequestId si estamos reintentando exactamente el mismo fichaje.
        val existingPending = pendingAttempt
        val attempt = if (
            existingPending != null &&
            existingPending.type == current.selectedType &&
            existingPending.snapshot == snapshot
        ) {
            existingPending
        } else {
            PendingAttempt(
                clientRequestId = uuidGenerator(),
                type = current.selectedType,
                snapshot = snapshot,
            ).also { pendingAttempt = it }
        }

        val submission = AttendanceSubmission(
            companyId = current.office.companyId,
            workLocationId = current.office.workLocationId,
            clientRequestId = attempt.clientRequestId,
            type = attempt.type,
            occurredAtIso = attempt.snapshot.capturedAtIso,
            latitude = attempt.snapshot.latitude,
            longitude = attempt.snapshot.longitude,
            accuracyMeters = attempt.snapshot.accuracyMeters,
            mockLocationDetected = attempt.snapshot.isMockLocation,
            // En Fase 4 (CameraX) se enviará el resultado real de la captura en tiempo real.
            cameraCaptureValid = null,
        )

        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isSubmitting = true,
                    submitErrorMessage = null,
                    lastOutcome = null,
                )
            }

            when (val result = attendanceRepository.recordAttendance(submission)) {
                is RecordAttendanceResult.Recorded -> {
                    pendingAttempt = null
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            pendingRetryClientRequestId = null,
                            lastOutcome = result.outcome,
                            submitErrorMessage = null,
                        )
                    }
                }

                is RecordAttendanceResult.Rejected -> {
                    pendingAttempt = null
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            pendingRetryClientRequestId = null,
                            lastOutcome = result.outcome,
                            submitErrorMessage = null,
                        )
                    }
                }

                is RecordAttendanceResult.NetworkError -> {
                    // Conservamos pendingAttempt para garantizar idempotencia al pulsar Reintentar.
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            pendingRetryClientRequestId = attempt.clientRequestId,
                            submitErrorMessage = result.message,
                        )
                    }
                }

                is RecordAttendanceResult.Conflict -> {
                    pendingAttempt = null
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            pendingRetryClientRequestId = null,
                            submitErrorMessage = result.message,
                        )
                    }
                }

                is RecordAttendanceResult.ValidationError -> {
                    pendingAttempt = null
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            pendingRetryClientRequestId = null,
                            submitErrorMessage = result.message,
                        )
                    }
                }

                is RecordAttendanceResult.UnauthorizedOrForbidden -> {
                    pendingAttempt = null
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            pendingRetryClientRequestId = null,
                            submitErrorMessage = result.message,
                        )
                    }
                }

                is RecordAttendanceResult.UnexpectedError -> {
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            pendingRetryClientRequestId = attempt.clientRequestId,
                            submitErrorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    private fun fetchCurrentLocation() {
        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isFetchingLocation = true,
                    locationError = null,
                )
            }

            when (val result = locationProvider.getCurrentLocation()) {
                is LocationReadResult.Success -> {
                    // Nueva coordenada GPS -> descartamos un intento previo fallido.
                    pendingAttempt = null
                    val office = _uiState.value.office
                    val estimatedMeters = HaversineCalculator.roundedDistanceInMeters(
                        lat1 = result.snapshot.latitude,
                        lon1 = result.snapshot.longitude,
                        lat2 = office.latitude,
                        lon2 = office.longitude,
                    )
                    _uiState.update { state ->
                        state.copy(
                            isFetchingLocation = false,
                            locationSnapshot = result.snapshot,
                            estimatedDistanceMeters = estimatedMeters,
                            locationError = null,
                            pendingRetryClientRequestId = null,
                            submitErrorMessage = null,
                        )
                    }
                }

                LocationReadResult.PermissionDenied -> {
                    _uiState.update { state ->
                        state.copy(
                            hasLocationPermission = false,
                            isFetchingLocation = false,
                            locationError = "Permiso de ubicación denegado.",
                        )
                    }
                }

                is LocationReadResult.Unavailable -> {
                    _uiState.update { state ->
                        state.copy(
                            isFetchingLocation = false,
                            locationError = result.message,
                        )
                    }
                }
            }
        }
    }

    companion object {
        fun factory(
            office: CheckInTargetOffice,
            locationProvider: LocationProvider,
            attendanceRepository: AttendanceRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(CheckInViewModel::class.java)) {
                    "Unknown ViewModel class: ${modelClass.name}"
                }
                return CheckInViewModel(
                    office = office,
                    locationProvider = locationProvider,
                    attendanceRepository = attendanceRepository,
                ) as T
            }
        }
    }
}
