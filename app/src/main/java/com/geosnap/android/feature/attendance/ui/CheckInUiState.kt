package com.geosnap.android.feature.attendance.ui

import com.geosnap.android.core.location.LocationSnapshot
import com.geosnap.android.feature.attendance.domain.AttendanceOutcome
import com.geosnap.android.feature.attendance.domain.AttendanceType

/**
 * [FICHAJE - DESTINO DE OFICINA] Parámetros de la oficina seleccionada para la pantalla de fichaje.
 */
data class CheckInTargetOffice(
    val companyId: String,
    val companyName: String,
    val workLocationId: String,
    val locationName: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Int,
)

/**
 * [FICHAJE - ESTADO DE PANTALLA] Fotografía inmutable de CheckInScreen (patrón UDF).
 */
data class CheckInUiState(
    val office: CheckInTargetOffice,
    val selectedType: AttendanceType = AttendanceType.CHECK_IN,
    val hasLocationPermission: Boolean = false,
    val isFetchingLocation: Boolean = false,
    val locationSnapshot: LocationSnapshot? = null,
    val estimatedDistanceMeters: Long? = null,
    val locationError: String? = null,
    val isSubmitting: Boolean = false,
    val pendingRetryClientRequestId: String? = null,
    val lastOutcome: AttendanceOutcome? = null,
    val submitErrorMessage: String? = null,
) {
    val isInsideEstimatedRadius: Boolean?
        get() = estimatedDistanceMeters?.let { it <= office.radiusMeters }

    val canSubmit: Boolean
        get() = hasLocationPermission && locationSnapshot != null && !isFetchingLocation && !isSubmitting
}
