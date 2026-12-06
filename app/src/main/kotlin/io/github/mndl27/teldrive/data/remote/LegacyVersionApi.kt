package io.github.mndl27.teldrive.data.remote

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.GET

internal interface LegacyVersionApi {
    @GET("version") suspend fun version(): Response<LegacyVersionResponse>
}

@Serializable internal data class LegacyVersionResponse(val version: String)
