package com.geosnap.android.feature.attendance.data

import com.geosnap.android.feature.attendance.domain.AttendanceHistoryPage
import com.geosnap.android.feature.attendance.domain.AttendanceHistoryRecord
import com.geosnap.android.feature.attendance.domain.AttendanceOutcome
import com.geosnap.android.feature.attendance.domain.AttendanceStatus
import com.geosnap.android.feature.attendance.domain.AttendanceSubmission
import com.geosnap.android.feature.attendance.domain.AttendanceType
import kotlinx.serialization.Serializable

/**
 * [FICHAJE - DTO ENTRADA] Espejo de AttendanceRequest en geosnap-backend.
 */
@Serializable
data class AttendanceRequestDto(
    val companyId: String,
    val workLocationId: String,
    val clientRequestId: String,
    val type: String,
    val occurredAt: String,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double? = null,
    val mockLocationDetected: Boolean? = null,
    val cameraCaptureValid: Boolean? = null,
)

/**
 * [FICHAJE - DTO SALIDA] Espejo de AttendanceResponse en geosnap-backend (tanto HTTP 201 como HTTP 422).
 */
@Serializable
data class AttendanceResponseDto(
    val attendanceId: String,
    val status: String,
    val distanceMeters: Long,
    val recordedAt: String,
)

/**
 * [HISTORIAL - DTO ITEM] Espejo de AttendanceHistoryItem en geosnap-backend.
 */
@Serializable
data class AttendanceHistoryItemDto(
    val attendanceId: String,
    val workLocationId: String,
    val type: String,
    val status: String,
    val distanceMeters: Int? = null,
    val occurredAt: String,
    val recordedAt: String,
)

/**
 * [HISTORIAL - DTO PÁGINA] Espejo de AttendanceHistoryResponse en geosnap-backend.
 */
@Serializable
data class AttendanceHistoryResponseDto(
    val items: List<AttendanceHistoryItemDto>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
)

fun AttendanceSubmission.toRequestDto(): AttendanceRequestDto = AttendanceRequestDto(
    companyId = companyId,
    workLocationId = workLocationId,
    clientRequestId = clientRequestId,
    type = type.apiValue,
    occurredAt = occurredAtIso,
    latitude = latitude,
    longitude = longitude,
    accuracyMeters = accuracyMeters,
    mockLocationDetected = mockLocationDetected,
    cameraCaptureValid = cameraCaptureValid,
)

fun AttendanceResponseDto.toDomain(): AttendanceOutcome = AttendanceOutcome(
    attendanceId = attendanceId,
    status = AttendanceStatus.fromApi(status),
    distanceMeters = distanceMeters,
    recordedAtIso = recordedAt,
)

fun AttendanceHistoryItemDto.toDomain(): AttendanceHistoryRecord = AttendanceHistoryRecord(
    attendanceId = attendanceId,
    workLocationId = workLocationId,
    type = AttendanceType.fromApi(type),
    status = AttendanceStatus.fromApi(status),
    distanceMeters = distanceMeters,
    occurredAtIso = occurredAt,
    recordedAtIso = recordedAt,
)

fun AttendanceHistoryResponseDto.toDomain(): AttendanceHistoryPage = AttendanceHistoryPage(
    items = items.map { it.toDomain() },
    page = page,
    size = size,
    totalElements = totalElements,
    totalPages = totalPages,
)
