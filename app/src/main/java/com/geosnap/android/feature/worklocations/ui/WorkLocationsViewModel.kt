package com.geosnap.android.feature.worklocations.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.geosnap.android.feature.auth.domain.AuthRepository
import com.geosnap.android.feature.worklocations.domain.WorkLocation
import com.geosnap.android.feature.worklocations.domain.WorkLocationRepository
import com.geosnap.android.feature.worklocations.domain.WorkLocationResult
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * [UBICACIONES - VIEWMODEL] Carga las oficinas activas del usuario y gestiona selección y logout.
 *
 * Flujo:
 * WorkLocationsScreen (eventos) -> WorkLocationsViewModel -> WorkLocationRepository
 *   -> WorkLocationApi (GET /api/v1/work-locations con Bearer JWT y refresh automático).
 */
class WorkLocationsViewModel(
    userEmail: String?,
    private val workLocationRepository: WorkLocationRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WorkLocationsUiState(userEmail = userEmail))
    val uiState: StateFlow<WorkLocationsUiState> = _uiState.asStateFlow()

    /** Eventos puntuales (one-shot) para mostrar Snackbars al recargar, incluso si falla en 2 ms. */
    private val _feedbackMessages = Channel<String>(Channel.BUFFERED)
    val feedbackMessages: Flow<String> = _feedbackMessages.receiveAsFlow()

    init {
        loadWorkLocations(isUserTriggered = false)
    }

    fun onRefresh() {
        val current = _uiState.value
        if (current.isLoading || current.isRefreshing) return
        loadWorkLocations(isUserTriggered = true)
    }

    fun onSelectLocation(locationId: String) {
        _uiState.update { state ->
            if (state.locations.any { it.id == locationId }) {
                state.copy(selectedLocationId = locationId)
            } else {
                state
            }
        }
    }

    fun onLogoutClick() {
        if (_uiState.value.isLoggingOut) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingOut = true) }
            try {
                authRepository.logout()
            } finally {
                _uiState.update { it.copy(isLoggingOut = false) }
            }
        }
    }

    private fun loadWorkLocations(isUserTriggered: Boolean) {
        val keepExistingContent = isUserTriggered && _uiState.value.locations.isNotEmpty()
        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isLoading = !keepExistingContent,
                    isRefreshing = keepExistingContent,
                    errorMessage = if (keepExistingContent) state.errorMessage else null,
                )
            }

            when (val result = workLocationRepository.getWorkLocations()) {
                is WorkLocationResult.Success -> {
                    _uiState.update { state ->
                        val nextSelectedId = resolveSelectedLocationId(
                            previousSelectedId = state.selectedLocationId,
                            locations = result.locations,
                        )
                        state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            locations = result.locations,
                            selectedLocationId = nextSelectedId,
                            errorMessage = null,
                        )
                    }
                    if (isUserTriggered) {
                        _feedbackMessages.trySend("Oficinas actualizadas.")
                    }
                }

                is WorkLocationResult.Unauthorized -> {
                    handleLoadError(result.message, isUserTriggered)
                }

                is WorkLocationResult.NetworkError -> {
                    handleLoadError(result.message, isUserTriggered)
                }

                is WorkLocationResult.UnexpectedError -> {
                    handleLoadError(result.message, isUserTriggered)
                }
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

    /**
     * Conserva la oficina previamente seleccionada si sigue existiendo tras recargar;
     * en caso contrario autoselecciona la primera disponible (0 clics extra si solo hay 1).
     */
    private fun resolveSelectedLocationId(
        previousSelectedId: String?,
        locations: List<WorkLocation>,
    ): String? {
        if (locations.isEmpty()) return null
        if (previousSelectedId != null && locations.any { it.id == previousSelectedId }) {
            return previousSelectedId
        }
        return locations.first().id
    }

    companion object {
        fun factory(
            userEmail: String?,
            workLocationRepository: WorkLocationRepository,
            authRepository: AuthRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(WorkLocationsViewModel::class.java)) {
                    "Unknown ViewModel class: ${modelClass.name}"
                }
                return WorkLocationsViewModel(
                    userEmail = userEmail,
                    workLocationRepository = workLocationRepository,
                    authRepository = authRepository,
                ) as T
            }
        }
    }
}
