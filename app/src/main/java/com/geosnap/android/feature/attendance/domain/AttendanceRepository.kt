package com.geosnap.android.feature.attendance.domain

/**
 * [FICHAJE - RESULTADOS DE REPOSITORIO] Posibles respuestas de POST /api/v1/attendance.
 *
 * Distingue explícitamente Recorded (HTTP 201 VALID) de Rejected (HTTP 422 con AttendanceResponse)
 * para mostrar al empleado la causa exacta de rechazo y la distancia calculada por el servidor.
 */
sealed interface RecordAttendanceResult {
    data class Recorded(val outcome: AttendanceOutcome) : RecordAttendanceResult
    data class Rejected(val outcome: AttendanceOutcome) : RecordAttendanceResult
    data class Conflict(val message: String) : RecordAttendanceResult
    data class ValidationError(val message: String) : RecordAttendanceResult
    data class UnauthorizedOrForbidden(val message: String) : RecordAttendanceResult
    data class NetworkError(val message: String) : RecordAttendanceResult
    data class UnexpectedError(val message: String) : RecordAttendanceResult
}

/**
 * [HISTORIAL - RESULTADOS DE REPOSITORIO] Posibles respuestas de GET /api/v1/attendance.
 */
sealed interface AttendanceHistoryResult {
    data class Success(val historyPage: AttendanceHistoryPage) : AttendanceHistoryResult
    data class UnauthorizedOrForbidden(val message: String) : AttendanceHistoryResult
    data class NetworkError(val message: String) : AttendanceHistoryResult
    data class UnexpectedError(val message: String) : AttendanceHistoryResult
}

/**
 * [FICHAJE - CONTRATO DE REPOSITORIO] Operaciones de fichaje e historial paginado.
 */
interface AttendanceRepository {
    suspend fun recordAttendance(submission: AttendanceSubmission): RecordAttendanceResult
    suspend fun getAttendanceHistory(
        companyId: String,
        page: Int,
        size: Int = DEFAULT_PAGE_SIZE,
    ): AttendanceHistoryResult

    companion object {
        const val DEFAULT_PAGE_SIZE = 20
    }
}
