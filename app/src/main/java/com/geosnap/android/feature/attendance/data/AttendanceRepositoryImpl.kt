package com.geosnap.android.feature.attendance.data

import com.geosnap.android.core.network.ApiErrorResponse
import com.geosnap.android.core.network.ApiResult
import com.geosnap.android.core.network.safeApiCall
import com.geosnap.android.feature.attendance.domain.AttendanceHistoryResult
import com.geosnap.android.feature.attendance.domain.AttendanceRepository
import com.geosnap.android.feature.attendance.domain.AttendanceSubmission
import com.geosnap.android.feature.attendance.domain.RecordAttendanceResult
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException

/**
 * [FICHAJE - REPOSITORIO] Implementación real de AttendanceRepository.
 *
 * Matiz clave de geosnap-backend en POST /api/v1/attendance:
 * - HTTP 201 Created -> AttendanceResponseDto con status VALID.
 * - HTTP 422 Unprocessable Entity -> NO devuelve ApiErrorResponse sino el mismo AttendanceResponseDto
 *   con status OUTSIDE_RADIUS, MOCK_LOCATION o INVALID_CAPTURE y la distancia exacta en metros.
 */
class AttendanceRepositoryImpl(
    private val attendanceApi: AttendanceApi,
    private val json: Json,
) : AttendanceRepository {

    override suspend fun recordAttendance(submission: AttendanceSubmission): RecordAttendanceResult {
        return try {
            val response = attendanceApi.recordAttendance(submission.toRequestDto())
            when {
                response.isSuccessful -> {
                    val body = response.body()
                    if (body != null) {
                        RecordAttendanceResult.Recorded(body.toDomain())
                    } else {
                        RecordAttendanceResult.UnexpectedError("Respuesta vacía inesperada del servidor.")
                    }
                }

                response.code() == HTTP_UNPROCESSABLE_ENTITY -> {
                    val rawError = response.errorBody()?.string()
                    val parsedOutcome = parseRejectedOutcome(rawError)
                    if (parsedOutcome != null) {
                        RecordAttendanceResult.Rejected(parsedOutcome)
                    } else {
                        RecordAttendanceResult.UnexpectedError(
                            "El fichaje fue rechazado por el servidor (HTTP 422).",
                        )
                    }
                }

                else -> {
                    val apiError = parseApiError(response.errorBody()?.string())
                    when (response.code()) {
                        409 -> RecordAttendanceResult.Conflict(
                            message = apiError?.message
                                ?: "Este identificador de fichaje ya se usó con datos distintos.",
                        )

                        400 -> RecordAttendanceResult.ValidationError(
                            message = apiError?.message ?: "Los datos del fichaje no son válidos.",
                        )

                        401, 403, 404 -> RecordAttendanceResult.UnauthorizedOrForbidden(
                            message = apiError?.message
                                ?: "No tienes permiso o la oficina seleccionada ya no está activa.",
                        )

                        else -> RecordAttendanceResult.UnexpectedError(
                            message = apiError?.message
                                ?: "Error inesperado del servidor (HTTP ${response.code()}).",
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            RecordAttendanceResult.NetworkError(
                message = "Sin conexión con el servidor. Puedes reintentar sin duplicar el fichaje.",
            )
        } catch (_: SerializationException) {
            RecordAttendanceResult.UnexpectedError(
                message = "No se pudo interpretar la respuesta del servidor.",
            )
        }
    }

    override suspend fun getAttendanceHistory(
        companyId: String,
        page: Int,
        size: Int,
    ): AttendanceHistoryResult {
        val result = safeApiCall(json) {
            attendanceApi.getAttendanceHistory(companyId = companyId, page = page, size = size)
        }
        return when (result) {
            is ApiResult.Success -> AttendanceHistoryResult.Success(result.data.toDomain())

            is ApiResult.HttpError -> when (result.statusCode) {
                401, 403 -> AttendanceHistoryResult.UnauthorizedOrForbidden(
                    message = result.apiError?.message
                        ?: "Tu sesión ha caducado o no tienes acceso a esta empresa.",
                )

                else -> AttendanceHistoryResult.UnexpectedError(
                    message = result.apiError?.message
                        ?: "No se pudo cargar el historial (HTTP ${result.statusCode}).",
                )
            }

            is ApiResult.NetworkError -> AttendanceHistoryResult.NetworkError(
                message = "Sin conexión con el servidor. Comprueba tu red e inténtalo de nuevo.",
            )
        }
    }

    private fun parseRejectedOutcome(rawBody: String?) =
        if (rawBody.isNullOrBlank()) {
            null
        } else {
            try {
                json.decodeFromString<AttendanceResponseDto>(rawBody).toDomain()
            } catch (_: SerializationException) {
                null
            }
        }

    private fun parseApiError(rawBody: String?): ApiErrorResponse? =
        if (rawBody.isNullOrBlank()) {
            null
        } else {
            try {
                json.decodeFromString<ApiErrorResponse>(rawBody)
            } catch (_: SerializationException) {
                null
            }
        }

    private companion object {
        const val HTTP_UNPROCESSABLE_ENTITY = 422
    }
}
