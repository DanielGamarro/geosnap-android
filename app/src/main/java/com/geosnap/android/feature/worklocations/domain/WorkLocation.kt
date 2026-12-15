package com.geosnap.android.feature.worklocations.domain

/**
 * [UBICACIONES - MODELO DE DOMINIO] Representa una oficina activa asignada al usuario autenticado.
 *
 * Provee tanto los identificadores necesarios para fichar (id, companyId) como los parámetros
 * del geofence Haversine (latitude, longitude, radiusMeters) y el rol del usuario en esa empresa.
 */
data class WorkLocation(
    val id: String,
    val companyId: String,
    val companyName: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Int,
    val role: CompanyRole,
)
