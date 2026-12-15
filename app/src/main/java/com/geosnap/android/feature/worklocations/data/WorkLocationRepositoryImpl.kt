package com.geosnap.android.feature.worklocations.data

import com.geosnap.android.core.network.ApiResult
import com.geosnap.android.core.network.safeApiCall
import com.geosnap.android.feature.worklocations.domain.WorkLocationRepository
import com.geosnap.android.feature.worklocations.domain.WorkLocationResult
import kotlinx.serialization.json.Json

/**
 * [UBICACIONES - REPOSITORIO] Implementación real que consulta GET /api/v1/work-locations
 * y traduce DTOs y errores HTTP a modelos de dominio limpios.
 *
 * Flujo: WorkLocationsViewModel -> WorkLocationRepositoryImpl -> WorkLocationApi (Bearer JWT)
 *        -> toDomain() -> WorkLocationResult.
 */
class WorkLocationRepositoryImpl(
    private val workLocationApi: WorkLocationApi,
    private val json: Json,
) : WorkLocationRepository {

    override suspend fun getWorkLocations(): WorkLocationResult {
        val result = safeApiCall(json) {
            workLocationApi.getMyWorkLocations()
        }

        return when (result) {
            is ApiResult.Success -> {
                val domainLocations = result.data.map { dto -> dto.toDomain() }
                WorkLocationResult.Success(domainLocations)
            }

            is ApiResult.HttpError -> when (result.statusCode) {
                401 -> WorkLocationResult.Unauthorized(
                    message = "Tu sesión ha caducado o tu cuenta ya no está activa.",
                )

                else -> WorkLocationResult.UnexpectedError(
                    message = result.apiError?.message
                        ?: "No se pudieron cargar las ubicaciones (HTTP ${result.statusCode}).",
                )
            }

            is ApiResult.NetworkError -> WorkLocationResult.NetworkError(
                message = "Sin conexión con el servidor. Comprueba tu red e inténtalo de nuevo.",
            )
        }
    }
}
