package com.geosnap.android.core.network

import kotlinx.serialization.Serializable

/**
 * [RED - DTO DE ERROR] Espejo exacto de ApiErrorResponse del GlobalExceptionHandler de geosnap-backend.
 *
 * Los campos son opcionales/con valor por defecto para que el parser no falle si el servidor
 * (o un proxy intermedio) omite alguna propiedad o devuelve un 401 de Spring Security con cuerpo vacío.
 */
@Serializable
data class ApiErrorResponse(
    val timestamp: String? = null,
    val status: Int? = null,
    val error: String? = null,
    val message: String? = null,
    val path: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
)
