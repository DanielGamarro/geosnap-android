package com.geosnap.android.feature.attendance.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.geosnap.android.feature.attendance.domain.AttendanceHistoryResult
import com.geosnap.android.feature.attendance.domain.AttendanceRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * [HISTORIAL - VIEWMODEL] Carga el historial paginado desde GET /api/v1/attendance.
 *
 * Soporta carga inicial (page = 0), recarga manual con feedback puntual (Channel) y
 * paginación incremental (loadNextPage -> page + 1 concatenando resultados).
 */
class AttendanceHistoryViewModel(
    private val companyId: String,
    companyName: String,
    private val attendanceRepository: AttendanceRepository,
    private val pageSize: Int = AttendanceRepository.DEFAULT_PAGE_SIZE,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AttendanceHistoryUiState(companyName = companyName))
    val uiState: StateFlow<AttendanceHistoryUiState> = _uiState.asStateFlow()

    private val _feedbackMessages = Channel<String>(Channel.BUFFERED)
    val feedbackMessages: Flow<String> = _feedbackMessages.receiveAsFlow()

    init {
        loadFirstPage(isUserTriggered = false)
    }

    fun onRefresh() {
        val current = _uiState.value
        if (current.isLoading || current.isRefreshing) return
        loadFirstPage(isUserTriggered = true)
    }

    fun onLoadNextPage() {
        val current = _uiState.value
        if (!current.hasNextPage || current.isLoading || current.isRefreshing || current.isLoadingMore) {
            return
        }
        val nextPage = current.currentPage + 1
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }

            when (val result = attendanceRepository.getAttendanceHistory(companyId, nextPage, pageSize)) {
                is AttendanceHistoryResult.Success -> {
                    val page = result.historyPage
                    _uiState.update { state ->
                        state.copy(
                            isLoadingMore = false,
                            items = state.items + page.items,
                            currentPage = page.page,
                            totalElements = page.totalElements,
                            hasNextPage = page.hasNextPage,
                            errorMessage = null,
                        )
                    }
                }

                is AttendanceHistoryResult.UnauthorizedOrForbidden -> {
                    _uiState.update { it.copy(isLoadingMore = false) }
                    _feedbackMessages.trySend(result.message)
                }

                is AttendanceHistoryResult.NetworkError -> {
                    _uiState.update { it.copy(isLoadingMore = false) }
                    _feedbackMessages.trySend(result.message)
                }

                is AttendanceHistoryResult.UnexpectedError -> {
                    _uiState.update { it.copy(isLoadingMore = false) }
                    _feedbackMessages.trySend(result.message)
                }
            }
        }
    }

    private fun loadFirstPage(isUserTriggered: Boolean) {
        val keepExistingContent = isUserTriggered && _uiState.value.items.isNotEmpty()
        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isLoading = !keepExistingContent,
                    isRefreshing = keepExistingContent,
                    errorMessage = if (keepExistingContent) state.errorMessage else null,
                )
            }

            when (val result = attendanceRepository.getAttendanceHistory(companyId, page = 0, size = pageSize)) {
                is AttendanceHistoryResult.Success -> {
                    val page = result.historyPage
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            items = page.items,
                            currentPage = page.page,
                            totalElements = page.totalElements,
                            hasNextPage = page.hasNextPage,
                            errorMessage = null,
                        )
                    }
                    if (isUserTriggered) {
                        _feedbackMessages.trySend("Historial actualizado.")
                    }
                }

                is AttendanceHistoryResult.UnauthorizedOrForbidden -> handleLoadError(result.message, isUserTriggered)
                is AttendanceHistoryResult.NetworkError -> handleLoadError(result.message, isUserTriggered)
                is AttendanceHistoryResult.UnexpectedError -> handleLoadError(result.message, isUserTriggered)
            }
        }
    }

    private fun handleLoadError(message: String, isUserTriggered: Boolean) {
        _uiState.update { state ->
            state.copy(
                isLoading = false,
                isRefreshing = false,
                errorMessage = message,
            )
        }
        if (isUserTriggered) {
            _feedbackMessages.trySend(message)
        }
    }

    companion object {
        fun factory(
            companyId: String,
            companyName: String,
            attendanceRepository: AttendanceRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(AttendanceHistoryViewModel::class.java)) {
                    "Unknown ViewModel class: ${modelClass.name}"
                }
                return AttendanceHistoryViewModel(
                    companyId = companyId,
                    companyName = companyName,
                    attendanceRepository = attendanceRepository,
                ) as T
            }
        }
    }
}
