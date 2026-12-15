package com.geosnap.android.core.location

/**
 * [UBICACIÓN - RESULTADO] Posibles resultados al pedir una lectura GPS al dispositivo.
 */
sealed interface LocationReadResult {
    data class Success(val snapshot: LocationSnapshot) : LocationReadResult
    data object PermissionDenied : LocationReadResult
    data class Unavailable(val message: String) : LocationReadResult
}

/**
 * [UBICACIÓN - CONTRATO] Abstracción del proveedor GPS del dispositivo.
 *
 * Permite inyectar AndroidLocationProvider en la app real y un FakeLocationProvider
 * en los tests unitarios de CheckInViewModel sin necesitar Google Play Services ni emulador.
 */
interface LocationProvider {
    suspend fun getCurrentLocation(): LocationReadResult
}
