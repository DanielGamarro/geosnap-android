package com.geosnap.android.feature.attendance.domain

/**
 * [FICHAJE - TIPO] Espejo tipado de AttendanceType en geosnap-backend.
 */
enum class AttendanceType(val apiValue: String, val displayName: String) {
    CHECK_IN("CHECK_IN", "Entrada"),
    CHECK_OUT("CHECK_OUT", "Salida"),
    BREAK_START("BREAK_START", "Inicio pausa"),
    BREAK_END("BREAK_END", "Fin pausa");

    companion object {
        fun fromApi(raw: String?): AttendanceType {
            return entries.firstOrNull { it.apiValue.equals(raw?.trim(), ignoreCase = true) }
                ?: CHECK_IN
        }
    }
}

/**
 * [FICHAJE - ESTADO] Espejo tipado de AttendanceStatus en geosnap-backend.
 *
 * Incluye UNKNOWN como respaldo defensivo por compatibilidad hacia adelante.
 */
enum class AttendanceStatus(val displayName: String) {
    VALID("Válido"),
    OUTSIDE_RADIUS("Fuera de radio"),
    MOCK_LOCATION("Ubicación simulada"),
    INVALID_CAPTURE("Captura inválida"),
    UNKNOWN("Desconocido");

    val isAccepted: Boolean
        get() = this == VALID

    companion object {
        fun fromApi(raw: String?): AttendanceStatus {
            return when (raw?.trim()?.uppercase()) {
                "VALID" -> VALID
                "OUTSIDE_RADIUS" -> OUTSIDE_RADIUS
                "MOCK_LOCATION" -> MOCK_LOCATION
                "INVALID_CAPTURE" -> INVALID_CAPTURE
                else -> UNKNOWN
            }
        }
    }
}

/**
 * [FICHAJE - SOLICITUD DE DOMINIO] Datos que enviará la app a POST /api/v1/attendance.
 */
data class AttendanceSubmission(
    val companyId: String,
    val workLocationId: String,
    val clientRequestId: String,
    val type: AttendanceType,
    val occurredAtIso: String,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double?,
    val mockLocationDetected: Boolean,
    val cameraCaptureValid: Boolean? = null,
)

/**
 * [FICHAJE - RESULTADO DEL SERVIDOR] Respuesta tanto de 201 VALID como de 422 rechazado.
 */
data class AttendanceOutcome(
    val attendanceId: String,
    val status: AttendanceStatus,
    val distanceMeters: Long,
    val recordedAtIso: String,
)

/**
 * [HISTORIAL - REGISTRO] Elemento individual del historial paginado de fichajes.
 */
data class AttendanceHistoryRecord(
    val attendanceId: String,
    val workLocationId: String,
    val type: AttendanceType,
    val status: AttendanceStatus,
    val distanceMeters: Int?,
    val occurredAtIso: String,
    val recordedAtIso: String,
)

/**
 * [HISTORIAL - PÁGINA] Respuesta paginada de GET /api/v1/attendance.
 */
data class AttendanceHistoryPage(
    val items: List<AttendanceHistoryRecord>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
) {
    val hasNextPage: Boolean
        get() = page + 1 < totalPages
}
