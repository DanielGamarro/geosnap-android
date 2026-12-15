package com.geosnap.android.core.location

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * [UBICACIÓN - CÁLCULO HAVERSINE] Espejo exacto de GeofencingService en geosnap-backend.
 *
 * Sirve únicamente para mostrar al empleado una previsualización en tiempo real de su distancia
 * respecto a la oficina antes de pulsar Fichar. La validación definitiva siempre ocurre en el servidor.
 */
object HaversineCalculator {

    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun distanceInMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)

        val sinLat = sin(dLat / 2.0)
        val sinLon = sin(dLon / 2.0)
        val a = sinLat * sinLat +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sinLon * sinLon

        val normalizedA = min(1.0, max(0.0, a))
        val c = 2.0 * atan2(sqrt(normalizedA), sqrt(1.0 - normalizedA))
        return EARTH_RADIUS_METERS * c
    }

    fun roundedDistanceInMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Long = distanceInMeters(lat1, lon1, lat2, lon2).roundToLong()
}
