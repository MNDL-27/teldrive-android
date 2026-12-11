package io.github.mndl27.teldrive.core.network.interceptors

import io.github.mndl27.teldrive.core.network.NetworkConfig
import io.github.mndl27.teldrive.core.network.NetworkConfig.originKey
import io.github.mndl27.teldrive.core.network.TokenRefreshGateway
import io.github.mndl27.teldrive.core.network.TokenRefreshResult
import io.github.mndl27.teldrive.core.session.ActiveRequestSnapshot
import io.github.mndl27.teldrive.core.session.SessionManager
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.core.storage.ServerApiFamily
import io.github.mndl27.teldrive.core.storage.ServerProfile
import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

/**
 * Injects the stored credential (`D-12`) and owns the serialized `401` refresh contract (`D-10`).
 */
class AuthInterceptor(
    private val sessionManager: SessionManager,
    private val tokenRefreshGateway: TokenRefreshGateway? = null,
) : Interceptor {
    private val refreshMutex = Mutex()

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
                request.header("X-Api-Key") != null ||
                request.header("Cookie") != null
        ) {
            return chain.proceed(request)
        }

        val outgoing = authedRequest(request, profile, base.originKey(), credential)
        val response = chain.proceed(outgoing)
        if (response.code != 401) return response

        val refreshable =
            credential is Credential.TokenPair &&
                !credential.refreshToken.isNullOrBlank() &&
                profile.apiFamily == ServerApiFamily.Modern &&
                tokenRefreshGateway != null
        return if (refreshable)
            refreshAndRetry(chain, request, response, snapshot, profile, credential)
        else clearAndReturn(response, snapshot, profile.profileId, credential)
    }

    /**
     * Returns [request] with the credential header, or unchanged when the credential does not
     * apply.
     */
    private fun authedRequest(
        request: Request,
        profile: ServerProfile,
        origin: String,
        credential: Credential,
    ): Request {
        val builder = request.newBuilder()
        try {
            when (credential) {
                is Credential.TokenPair -> {
                    if (profile.apiFamily != ServerApiFamily.Modern) return request
                    builder.header("Authorization", "Bearer ${credential.accessToken}")
                }
                is Credential.ApiKey -> {
                    if (profile.apiFamily != ServerApiFamily.Modern) return request
                    builder.header("X-Api-Key", credential.apiKey)
                }
                is Credential.LegacySessionCookie -> {
                    if (profile.apiFamily != ServerApiFamily.Legacy183) return request
                    if (credential.apiFamily != ServerApiFamily.Legacy183) return request
                    if (credential.boundOrigin != origin) return request
                    builder.header("Cookie", "access_token=${cookieValue(credential.accessToken)}")
                }
            }
        } catch (_: IllegalArgumentException) {
            throw IOException("Stored Teldrive credential is not a valid HTTP header value")
        }
        return builder.build()
    }

    private fun refreshAndRetry(
        chain: Interceptor.Chain,
        request: Request,
        response: Response,
        snapshot: ActiveRequestSnapshot,
        profile: ServerProfile,
        credential: Credential.TokenPair,
    ): Response {
        val plan =
            try {
                runBlocking { refreshMutex.withLock { planRetry(snapshot, profile, credential) } }
            } catch (e: Exception) {
                response.close()
                throw translate(e)
            } ?: return response

        response.close()
        val retry =
            try {
                chain.proceed(
                    request
                        .newBuilder()
                        .header("Authorization", "Bearer ${plan.credential.accessToken}")
                        .build(),
                )
            } catch (e: Exception) {
                throw translate(e)
            }
        if (retry.code != 401) return retry
        return clearIfCurrent(retry, plan, profile.profileId)
    }

    /**
     * Runs under [refreshMutex]. Returns the credential to retry with, or `null` to hand back the
     * original `401` untouched because the profile or credential moved on.
     */
    private suspend fun planRetry(
        snapshot: ActiveRequestSnapshot,
        profile: ServerProfile,
        credential: Credential.TokenPair,
    ): Retry? {
        val gateway = requireNotNull(tokenRefreshGateway)
        val latest = sessionManager.requestSnapshot()
        if (
            latest == null ||
                latest.profile?.profileId != profile.profileId ||
                latest.profileGeneration != snapshot.profileGeneration ||
                latest.credential == null
        ) {
            return null
        }
        if (latest.credentialGeneration != snapshot.credentialGeneration) {
            // Another caller already rotated: retry with theirs, never refresh a second time.
            return (latest.credential as? Credential.TokenPair)?.let {
                Retry(it, latest.credentialGeneration, latest.profileGeneration)
            }
        }
        val refreshToken = credential.refreshToken ?: return null
        if (latest.credential != credential || refreshToken.isBlank()) return null

        return when (
            val result = gateway.refresh(profile.baseUrl, profile.allowCleartext, refreshToken)
        ) {
            is TokenRefreshResult.Success -> {
                val saved =
                    sessionManager.saveCredential(
                        profile.profileId,
                        snapshot.profileGeneration,
                        result.credential,
                        expectedCredentialGeneration = snapshot.credentialGeneration,
                    )
                if (!saved) {
                    null
                } else {
                    val after = sessionManager.requestSnapshot()
                    if (
                        after?.credential == result.credential &&
                            after.profileGeneration == snapshot.profileGeneration
                    ) {
                        Retry(
                            result.credential,
                            after.credentialGeneration,
                            after.profileGeneration,
                        )
                    } else null
                }
            }
            TokenRefreshResult.Rejected,
            TokenRefreshResult.Failed -> {
                // Resolved Open Question 1: an IOException refresh clears the rejected token too.
                sessionManager.onUnauthorized(
                    profile.profileId,
                    credential,
                    snapshot.credentialGeneration,
                    snapshot.profileGeneration,
                )
                null
            }
        }
    }

    private fun clearIfCurrent(response: Response, plan: Retry, profileId: String): Response =
        try {
            runBlocking {
                sessionManager.onUnauthorized(
                    profileId,
                    plan.credential,
                    plan.credentialGeneration,
                    plan.profileGeneration,
                )
            }
            response
        } catch (e: Exception) {
            response.close()
            throw translate(e)
        }

    private fun clearAndReturn(
        response: Response,
        snapshot: ActiveRequestSnapshot,
        profileId: String,
        credential: Credential,
    ): Response =
        try {
            runBlocking {
                sessionManager.onUnauthorized(
                    profileId,
                    credential,
                    snapshot.credentialGeneration,
                    snapshot.profileGeneration,
                )
            }
            response
        } catch (e: Exception) {
            response.close()
            throw translate(e)
        }

    private fun translate(e: Exception): Exception =
        when (e) {
            is IOException -> e
            is InterruptedException -> IOException("Session invalidation interrupted", e)
            else -> e
        }

    private fun cookieValue(accessToken: String): String {
        val unsafe =
            accessToken.isBlank() || accessToken.any { it == ';' || it == ',' || it.isISOControl() }
        if (unsafe) {
            throw IOException("Stored Teldrive session cookie is not a safe HTTP header value")
        }
        return accessToken
    }

    private data class Retry(
        val credential: Credential.TokenPair,
        val credentialGeneration: Long,
        val profileGeneration: Long,
    )
}
