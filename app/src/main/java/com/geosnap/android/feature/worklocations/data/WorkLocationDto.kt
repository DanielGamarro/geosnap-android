package com.geosnap.android.feature.worklocations.data

import com.geosnap.android.feature.worklocations.domain.CompanyRole
import com.geosnap.android.feature.worklocations.domain.WorkLocation
import kotlinx.serialization.Serializable

/**
 * [UBICACIONES - DTO DE RED] Espejo exacto de WorkLocationSummary en geosnap-backend.
 */
@Serializable
data class WorkLocationDto(
    val workLocationId: String,
    val companyId: String,
    val companyName: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Int,
    val role: String,
)

/**
 * [UBICACIONES - MAPPER] Convierte el DTO recibido por JSON en un modelo limpio de dominio.
 */
fun WorkLocationDto.toDomain(): WorkLocation = WorkLocation(
    id = workLocationId,
    companyId = companyId,
    companyName = companyName,
    name = name,
    latitude = latitude,
    longitude = longitude,
    radiusMeters = radiusMeters,
    role = CompanyRole.fromApi(role),
)
