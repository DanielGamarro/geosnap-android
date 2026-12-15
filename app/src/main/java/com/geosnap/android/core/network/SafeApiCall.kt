package com.geosnap.android.core.network

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.Response
import java.io.IOException

/**
 * [RED - EJECUCIÓN SEGURA] Envuelve llamadas Retrofit con cuerpo JSON en un ApiResult<T>.
 *
 * Flujo: Repository -> safeApiCall -> Retrofit API -> ApiResult (Success / HttpError / NetworkError).
 * Nunca captura CancellationException para respetar la cancelación estructurada de corrutinas.
 */
suspend fun <T> safeApiCall(
    json: Json,
    block: suspend () -> Response<T>,
): ApiResult<T> {
    return try {
        val response = block()
        if (response.isSuccessful) {
            val body = response.body()
            if (body != null) {
                ApiResult.Success(body)
            } else {
                ApiResult.HttpError(
                    statusCode = response.code(),
                    apiError = ApiErrorResponse(
                        status = response.code(),
                        message = "Respuesta vacía inesperada del servidor.",
                    ),
                )
            }
        } else {
            ApiResult.HttpError(
                statusCode = response.code(),
                apiError = parseApiError(json, response.errorBody()?.string()),
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        ApiResult.NetworkError(e)
    } catch (e: SerializationException) {
        ApiResult.NetworkError(e)
    }
}

/**
 * Variante para endpoints que responden HTTP 204 No Content (cuerpo vacío), como POST /api/v1/auth/logout.
 */
suspend fun safeEmptyApiCall(
    json: Json,
    block: suspend () -> Response<Unit>,
): ApiResult<Unit> {
    return try {
        val response = block()
        if (response.isSuccessful) {
            ApiResult.Success(Unit)
        } else {
            ApiResult.HttpError(
                statusCode = response.code(),
                apiError = parseApiError(json, response.errorBody()?.string()),
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        ApiResult.NetworkError(e)
    }
}

private fun parseApiError(json: Json, rawBody: String?): ApiErrorResponse? {
    if (rawBody.isNullOrBlank()) return null
    return try {
        json.decodeFromString<ApiErrorResponse>(rawBody)
    } catch (_: SerializationException) {
        // Por ejemplo, un 401 de Spring Security antes del controlador o un error HTML de un proxy.
        null
    }
}
