package com.geosnap.android.feature.auth.domain

/**
 * [AUTH - VALIDACIÓN DE DOMINIO] Reglas locales de validación alineadas con LoginRequest de geosnap-backend.
 *
 * Es Kotlin puro (sin android.util.Patterns) para poder ejecutarse en tests unitarios JVM sin emulador:
 * - email: obligatorio, formato correo válido y máximo 255 caracteres.
 * - password: obligatorio y máximo 72 bytes UTF-8 (límite real de BCrypt en AuthService).
 */
class LoginValidator {

    fun validateEmail(rawEmail: String): String? {
        val email = rawEmail.trim()
        return when {
            email.isEmpty() -> "Introduce tu correo electrónico."
            email.length > MAX_EMAIL_LENGTH -> "El correo no puede superar $MAX_EMAIL_LENGTH caracteres."
            !EMAIL_REGEX.matches(email) -> "Introduce un correo electrónico válido."
            else -> null
        }
    }

    fun validatePassword(password: String): String? {
        return when {
            password.isBlank() -> "Introduce tu contraseña."
            password.toByteArray(Charsets.UTF_8).size > MAX_PASSWORD_UTF8_BYTES ->
                "La contraseña no puede superar $MAX_PASSWORD_UTF8_BYTES bytes."

            else -> null
        }
    }

    private companion object {
        const val MAX_EMAIL_LENGTH = 255
        const val MAX_PASSWORD_UTF8_BYTES = 72
        val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}
