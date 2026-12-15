package com.geosnap.android.core.session

/**
 * [TEST - FAKE] Implementación en memoria de TokenStorage para tests unitarios sin Android Keystore.
 */
class FakeTokenStorage(
    initialTokens: AuthTokens? = null,
) : TokenStorage {

    var storedTokens: AuthTokens? = initialTokens
        private set

    override suspend fun readTokens(): AuthTokens? = storedTokens

    override suspend fun saveTokens(tokens: AuthTokens) {
        storedTokens = tokens
    }

    override suspend fun clearTokens() {
        storedTokens = null
    }
}
