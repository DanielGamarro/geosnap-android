package com.geosnap.android.feature.worklocations.data

import retrofit2.Response
import retrofit2.http.GET

/**
 * [UBICACIONES - CONTRATO RETROFIT] Endpoint protegido de ubicaciones laborales del usuario.
 *
 * Se crea sobre authenticatedRetrofit (con AuthInterceptor + TokenAuthenticator), por lo que
 * añade automáticamente "Authorization: Bearer <accessToken>" y renueva el JWT si caduca.
 */
interface WorkLocationApi {

    @GET("api/v1/work-locations")
    suspend fun getMyWorkLocations(): Response<List<WorkLocationDto>>
}
