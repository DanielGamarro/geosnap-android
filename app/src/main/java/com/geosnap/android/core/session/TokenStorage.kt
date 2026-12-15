package com.geosnap.android.core.session

/**
 * [SESIÓN - CONTRATO] Abstracción para persistir tokens de forma segura.
 *
 * Separar interfaz e implementación (principio de inversión de dependencias) permite:
 * - En producción: usar EncryptedTokenStorage (Android Keystore + DataStore).
 * - En tests unitarios: usar un FakeTokenStorage en memoria sin depender de Android.
 */
interface TokenStorage {
    suspend fun readTokens(): AuthTokens?
    suspend fun saveTokens(tokens: AuthTokens)
    suspend fun clearTokens()
}
