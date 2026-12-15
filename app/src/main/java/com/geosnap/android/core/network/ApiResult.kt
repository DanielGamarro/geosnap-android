package com.geosnap.android.core.network

/**
 * [RED - RESULTADO TIPADO] Representa los 3 desenlaces posibles de cualquier llamada HTTP al backend.
 *
 * Evita que las excepciones de red o códigos HTTP sin controlar lleguen a los ViewModels o a Compose.
 */
sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>

    data class HttpError(
        val statusCode: Int,
        val apiError: ApiErrorResponse? = null,
    ) : ApiResult<Nothing>

    data class NetworkError(val cause: Throwable) : ApiResult<Nothing>
}
