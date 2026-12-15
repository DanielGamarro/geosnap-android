package com.geosnap.android.feature.worklocations.domain

/**
 * [UBICACIONES - RESULTADO DE DOMINIO] Posibles desenlaces al consultar GET /api/v1/work-locations.
 */
sealed interface WorkLocationResult {
    data class Success(val locations: List<WorkLocation>) : WorkLocationResult
    data class Unauthorized(val message: String) : WorkLocationResult
    data class NetworkError(val message: String) : WorkLocationResult
    data class UnexpectedError(val message: String) : WorkLocationResult
}

/**
 * [UBICACIONES - CONTRATO DE REPOSITORIO] Define cómo la UI obtiene las sedes laborales del usuario.
 *
 * Flujo: WorkLocationsViewModel -> WorkLocationRepository -> WorkLocationRepositoryImpl -> WorkLocationApi.
 */
interface WorkLocationRepository {
    suspend fun getWorkLocations(): WorkLocationResult
}
