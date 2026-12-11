package io.github.mndl27.teldrive.data.remote

import kotlinx.serialization.json.JsonObject
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Streaming

internal interface LegacyAuthApi {
    @POST("auth/login") suspend fun login(@Body session: JsonObject): Response<ResponseBody>

    @Streaming
    @GET("files")
    suspend fun checkFilesSession(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 1,
    ): Response<ResponseBody>

    @GET("auth/session") suspend fun session(): Response<LegacySessionResponse>

    @POST("auth/logout")
    suspend fun logoutWithCookie(@Header("Cookie") cookieHeader: String): Response<ResponseBody>
}
