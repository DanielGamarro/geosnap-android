package com.geosnap.android.core.session

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "geosnap_secure_session",
)

/**
 * [SESIÓN - PERSISTENCIA] Implementación real de TokenStorage con DataStore + AndroidKeystoreCrypto.
 *
 * Flujo: SessionManager -> EncryptedTokenStorage -> AndroidKeystoreCrypto (cifra) -> DataStore (disco).
 * Nunca se escriben JWTs ni refresh tokens en texto plano.
 */
class EncryptedTokenStorage(
    private val context: Context,
    private val crypto: AndroidKeystoreCrypto = AndroidKeystoreCrypto(),
) : TokenStorage {

    override suspend fun readTokens(): AuthTokens? {
        val preferences = context.sessionDataStore.data.first()
        val encryptedAccess = preferences[KEY_ACCESS_TOKEN] ?: return null
        val encryptedRefresh = preferences[KEY_REFRESH_TOKEN] ?: return null

        val accessToken = crypto.decrypt(encryptedAccess)
        val refreshToken = crypto.decrypt(encryptedRefresh)
        if (accessToken.isNullOrBlank() || refreshToken.isNullOrBlank()) {
            // Si los datos cifrados quedaron ilegibles, limpiamos el almacenamiento para evitar errores repetidos.
            clearTokens()
            return null
        }

        val email = preferences[KEY_USER_EMAIL]?.let { crypto.decrypt(it) }
        return AuthTokens(
            accessToken = accessToken,
            refreshToken = refreshToken,
            userEmail = email,
        )
    }

    override suspend fun saveTokens(tokens: AuthTokens) {
        val encryptedAccess = crypto.encrypt(tokens.accessToken)
        val encryptedRefresh = crypto.encrypt(tokens.refreshToken)
        val encryptedEmail = tokens.userEmail?.let { crypto.encrypt(it) }

        context.sessionDataStore.edit { prefs ->
            prefs[KEY_ACCESS_TOKEN] = encryptedAccess
            prefs[KEY_REFRESH_TOKEN] = encryptedRefresh
            if (encryptedEmail != null) {
                prefs[KEY_USER_EMAIL] = encryptedEmail
            } else {
                prefs.remove(KEY_USER_EMAIL)
            }
        }
    }

    override suspend fun clearTokens() {
        context.sessionDataStore.edit { prefs ->
            prefs.remove(KEY_ACCESS_TOKEN)
            prefs.remove(KEY_REFRESH_TOKEN)
            prefs.remove(KEY_USER_EMAIL)
        }
    }

    private companion object {
        val KEY_ACCESS_TOKEN = stringPreferencesKey("enc_access_token")
        val KEY_REFRESH_TOKEN = stringPreferencesKey("enc_refresh_token")
        val KEY_USER_EMAIL = stringPreferencesKey("enc_user_email")
    }
}
