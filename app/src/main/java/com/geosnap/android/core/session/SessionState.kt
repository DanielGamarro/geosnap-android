package com.geosnap.android.core.session

/**
 * [SESIÓN - ESTADO REACTIVO] Representa en qué estado de autenticación se encuentra la app.
 *
 * Flujo: SessionManager expone StateFlow<SessionState> -> GeoSnapNavHost decide la pantalla raíz.
 * Al ser una sealed interface, el compilador garantiza que cualquier 'when' cubra los 3 casos.
 */
sealed interface SessionState {
    /** Arranque inicial mientras se leen y descifran los tokens desde DataStore. */
    data object Loading : SessionState

    /** No hay sesión válida; la navegación raíz debe mostrar LoginScreen. */
    data object Unauthenticated : SessionState

    /** Hay tokens guardados; la navegación raíz puede mostrar el flujo principal. */
    data class Authenticated(val userEmail: String?) : SessionState
}
