package io.github.mndl27.teldrive.core.network.interceptors

import io.github.mndl27.teldrive.core.network.NetworkConfig
import io.github.mndl27.teldrive.core.session.ActiveRequestSnapshot
import io.github.mndl27.teldrive.core.session.SessionManager
import io.github.mndl27.teldrive.core.storage.Credential
import java.io.IOException
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(private val sessionManager: SessionManager) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val snapshot = request.tag(ActiveRequestSnapshot::class.java)
        val profile = snapshot?.profile ?: return chain.proceed(request)
        val credential = snapshot.credential ?: return chain.proceed(request)
        val base = profile.baseUrl.toHttpUrlOrNull() ?: return chain.proceed(request)
        val apiPrefix = base.encodedPath.trimEnd('/') + "/api"
        if (!base.isSameOrigin(request.url) || !request.url.encodedPath.startsWith("$apiPrefix/")) {
            return chain.proceed(request)
        }
        val route = request.url.encodedPath.removePrefix(apiPrefix)
        if (
            NetworkConfig.isUnauthenticatedApiRoute(route) ||
                request.header("Authorization") != null ||
                request.header("X-Api-Key") != null
        ) {
            return chain.proceed(request)
        }

        val outgoing =
            request
                .newBuilder()
                .apply {
                    try {
                        when (credential) {
                            is Credential.TokenPair ->
                                header("Authorization", "Bearer ${credential.accessToken}")
                            is Credential.ApiKey -> header("X-Api-Key", credential.apiKey)
                        }
                    } catch (_: IllegalArgumentException) {
                        throw IOException(
                            "Stored Teldrive credential is not a valid HTTP header value",
                        )
                    }
                }
                .build()
        val response = chain.proceed(outgoing)
        if (response.code == 401) {
            try {
                runBlocking {
                    sessionManager.onUnauthorized(
                        profile.profileId,
                        credential,
                        snapshot.credentialGeneration,
                        snapshot.profileGeneration,
                    )
                }
            } catch (e: Exception) {
                response.close()
                if (e is IOException) throw e
                if (e is InterruptedException)
                    throw IOException("Session invalidation interrupted", e)
                throw e
            }
        }
        return response
    }
}
