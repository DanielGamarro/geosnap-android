package com.geosnap.android.feature.worklocations.ui

import com.geosnap.android.feature.worklocations.domain.WorkLocation

/**
 * [UBICACIONES - ESTADO DE PANTALLA] Fotografía inmutable de la pantalla principal de oficinas.
 *
 * Distingue entre carga inicial (isLoading, pantalla completa) y recarga manual (isRefreshing,
 * manteniendo las tarjetas ya cargadas en pantalla para no parpadear la UI).
 */
data class WorkLocationsUiState(
    val userEmail: String? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val locations: List<WorkLocation> = emptyList(),
    val selectedLocationId: String? = null,
    val errorMessage: String? = null,
    val isLoggingOut: Boolean = false,
) {
    /** Oficina actualmente seleccionada por el usuario (o null si la lista está vacía). */
    val selectedLocation: WorkLocation?
        get() = locations.firstOrNull { it.id == selectedLocationId } ?: locations.firstOrNull()

    /** True si el usuario tiene rol supervisor o administrador en la sede seleccionada. */
    val canAccessAdminForSelected: Boolean
        get() = selectedLocation?.role?.canViewCompanyAttendance == true
}
