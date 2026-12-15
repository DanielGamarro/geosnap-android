package com.geosnap.android.feature.attendance.ui

import com.geosnap.android.feature.attendance.domain.AttendanceHistoryRecord

/**
 * [HISTORIAL - ESTADO DE PANTALLA] Estado inmutable del historial paginado de fichajes.
 */
data class AttendanceHistoryUiState(
    val companyName: String,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val items: List<AttendanceHistoryRecord> = emptyList(),
    val currentPage: Int = 0,
    val totalElements: Long = 0,
    val hasNextPage: Boolean = false,
    val errorMessage: String? = null,
)
