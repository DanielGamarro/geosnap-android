package com.geosnap.android.feature.attendance.ui

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * [HISTORIAL - FORMATEO DE FECHA] Convierte timestamps UTC ISO-8601 del backend a hora local legible.
 */
object AttendanceDateFormatter {
    private val formatter: DateTimeFormatter = DateTimeFormatter
        .ofPattern("dd/MM/yyyy HH:mm:ss", Locale.getDefault())

    fun formatLocalDateTime(isoInstant: String): String {
        return try {
            val instant = Instant.parse(isoInstant)
            formatter.format(instant.atZone(ZoneId.systemDefault()))
        } catch (_: Exception) {
            isoInstant
        }
    }
}
