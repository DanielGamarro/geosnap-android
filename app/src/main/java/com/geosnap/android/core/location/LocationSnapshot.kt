package com.geosnap.android.core.location

/**
 * [UBICACIÓN - LECTURA GPS] Instantánea inmutable de una posición capturada por el dispositivo.
 *
 * - isMockLocation: true si Android reporta que la coordenada proviene de un proveedor simulado (Fake GPS).
 * - capturedAtIso: timestamp UTC ISO-8601 (compatible con java.time.Instant en geosnap-backend).
 */
data class LocationSnapshot(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double?,
    val isMockLocation: Boolean,
    val capturedAtIso: String,
)
