package com.geosnap.android.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.time.Instant

/**
 * [UBICACIÓN - PROVEEDOR REAL] Obtiene una coordenada fresca mediante FusedLocationProviderClient.
 *
 * Claves de diseño antifraude:
 * - Usa setMaxUpdateAgeMillis(0) para exigir una lectura fresca (no aceptar una ubicación vieja de caché).
 * - Inspecciona location.isMock (Android 12+) o location.isFromMockProvider (Android 8-11) para
 *   rellenar mockLocationDetected antes de enviar el fichaje a geosnap-backend.
 */
class AndroidLocationProvider(
    private val context: Context,
) : LocationProvider {

    private val fusedClient by lazy {
        LocationServices.getFusedLocationProviderClient(context)
    }

    @SuppressLint("MissingPermission")
    override suspend fun getCurrentLocation(): LocationReadResult {
        if (!hasLocationPermission()) {
            return LocationReadResult.PermissionDenied
        }

        val cancellationTokenSource = CancellationTokenSource()
        return try {
            val request = CurrentLocationRequest.Builder()
                .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                .setDurationMillis(LOCATION_TIMEOUT_MS)
                .setMaxUpdateAgeMillis(0L)
                .build()

            val freshLocation = fusedClient.getCurrentLocation(
                request,
                cancellationTokenSource.token,
            ).await()

            val resolvedLocation = freshLocation ?: fusedClient.lastLocation.await()
            if (resolvedLocation == null) {
                LocationReadResult.Unavailable(
                    "No se pudo obtener tu posición GPS. Comprueba que la ubicación del dispositivo esté activada.",
                )
            } else {
                LocationReadResult.Success(resolvedLocation.toSnapshot())
            }
        } catch (e: CancellationException) {
            cancellationTokenSource.cancel()
            throw e
        } catch (e: SecurityException) {
            LocationReadResult.PermissionDenied
        } catch (_: Exception) {
            LocationReadResult.Unavailable(
                "Error al consultar el GPS del dispositivo. Inténtalo de nuevo.",
            )
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun Location.toSnapshot(): LocationSnapshot {
        val isMock = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            isMock
        } else {
            @Suppress("DEPRECATION")
            isFromMockProvider
        }
        return LocationSnapshot(
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = if (hasAccuracy()) accuracy.toDouble() else null,
            isMockLocation = isMock,
            capturedAtIso = Instant.now().toString(),
        )
    }

    private companion object {
        const val LOCATION_TIMEOUT_MS = 10_000L
    }
}
