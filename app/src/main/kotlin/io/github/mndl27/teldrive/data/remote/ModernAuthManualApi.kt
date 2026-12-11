package io.github.mndl27.teldrive.data.remote

import io.github.mndl27.teldrive.data.remote.generated.model.TelegramCodeVerifyRequest
import io.github.mndl27.teldrive.data.remote.generated.model.TelegramQRLoginPollRequest
import io.github.mndl27.teldrive.data.remote.generated.model.UserProfile
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Streaming

internal interface ModernAuthManualApi {
    @POST("v1/auth/telegram/qr/poll")
    suspend fun telegramQrPollRaw(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: TelegramQRLoginPollRequest,
    ): Response<ResponseBody>

    @Streaming
    @GET("v1/files/{fileId}/content/{fileName}")
    suspend fun downloadFile(
        @Path("fileId") fileId: String,
        @Path("fileName") fileName: String,
    ): Response<ResponseBody>

    @POST("v1/auth/telegram/verify-code")
    suspend fun telegramVerifyCodeRaw(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: TelegramCodeVerifyRequest,
    ): Response<ResponseBody>

    @GET("v1/me")
    suspend fun verifyBearer(@Header("Authorization") authorization: String): Response<UserProfile>

    @GET("v1/me")
    suspend fun verifyApiKey(@Header("X-Api-Key") apiKey: String): Response<UserProfile>

    @POST("v1/auth/logout")
    suspend fun logoutWithBearer(@Header("Authorization") authorization: String): Response<Unit>
}
