package com.geosnap.android.core.session

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * [SESIÓN - COORDINADOR CENTRAL] Única fuente de verdad del estado de autenticación en toda la app.
 *
 * Flujo:
 * - Al arrancar, restoreSession() carga los tokens cifrados desde TokenStorage.
 * - AuthRepositoryImpl llama a saveTokens() tras un login exitoso y clearSession() en logout.
 * - AuthInterceptor / TokenAuthenticator consultan currentTokens() desde hilos de OkHttp.
 * - GeoSnapNavHost observa sessionState para redirigir entre Login y Home automáticamente.
 */
class SessionManager(
    private val tokenStorage: TokenStorage,
) {
    private val mutex = Mutex()

    @Volatile
    private var cachedTokens: AuthTokens? = null

    private val _sessionState = MutableStateFlow<SessionState>(SessionState.Loading)
    val sessionState: StateFlow<SessionState> = _sessionState.asStateFlow()

    /** Lectura rápida en memoria (thread-safe) para interceptores HTTP sin bloquear E/S en cada petición. */
    fun currentTokens(): AuthTokens? = cachedTokens

    /** Restaura la sesión persistida en disco al abrir la app. */
    suspend fun restoreSession() {
        mutex.withLock {
            val stored = tokenStorage.readTokens()
            cachedTokens = stored
            _sessionState.value = if (stored != null) {
                SessionState.Authenticated(stored.userEmail)
            } else {
                SessionState.Unauthenticated
            }
        }
    }

    /** Guarda un nuevo par de tokens (login o refresh rotado) en disco cifrado y memoria. */
    suspend fun saveTokens(tokens: AuthTokens) {
        mutex.withLock {
            // Conservamos el email recordado si un refresh automático solo trae tokens nuevos.
            val mergedTokens = if (tokens.userEmail == null && cachedTokens?.userEmail != null) {
                tokens.copy(userEmail = cachedTokens?.userEmail)
            } else {
                tokens
            }
            tokenStorage.saveTokens(mergedTokens)
            cachedTokens = mergedTokens
            _sessionState.value = SessionState.Authenticated(mergedTokens.userEmail)
        }
    }

    /** Borra tokens de memoria y disco, provocando redirección automática al Login. */
    suspend fun clearSession() {
        mutex.withLock {
            cachedTokens = null
            tokenStorage.clearTokens()
            _sessionState.value = SessionState.Unauthenticated
        }
    }
}
