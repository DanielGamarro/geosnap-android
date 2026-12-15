package com.geosnap.android.feature.attendance.data

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * [FICHAJE - CONTRATO RETROFIT] Endpoints protegidos de registro y consulta de fichajes.
 *
 * Se ejecuta sobre authenticatedRetrofit (con Bearer JWT + refresh automático en 401).
 */
interface AttendanceApi {

    @POST("api/v1/attendance")
    suspend fun recordAttendance(
        @Body request: AttendanceRequestDto,
    ): Response<AttendanceResponseDto>

    @GET("api/v1/attendance")
    suspend fun getAttendanceHistory(
        @Query("companyId") companyId: String,
        @Query("page") page: Int,
        @Query("size") size: Int,
    ): Response<AttendanceHistoryResponseDto>
}
