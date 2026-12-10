package io.github.mndl27.teldrive.data.repository

import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import io.github.mndl27.teldrive.core.network.HostClassifier
import io.github.mndl27.teldrive.core.network.TokenRefreshGateway
import io.github.mndl27.teldrive.core.network.TokenRefreshResult
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.data.model.AuthFailure
import io.github.mndl27.teldrive.data.model.AuthResult
import io.github.mndl27.teldrive.data.model.PersonalCredentialType
import io.github.mndl27.teldrive.data.model.VerifiedSessionUser
import io.github.mndl27.teldrive.data.remote.ModernAuthManualApi
import io.github.mndl27.teldrive.data.remote.generated.api.AccountApi
import io.github.mndl27.teldrive.data.remote.generated.api.AuthenticationApi
import io.github.mndl27.teldrive.data.remote.generated.model.RefreshTokenRequest
import io.github.mndl27.teldrive.data.remote.generated.model.TokenPair
import io.github.mndl27.teldrive.data.remote.generated.model.UserProfile
import java.io.IOException
import java.security.cert.CertPathValidatorException
import java.util.UUID
import javax.net.ssl.SSLException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import retrofit2.Response
import retrofit2.Retrofit

/**
 * Authentication against Teldrive 2.0.14+. Both Retrofit factories must disable redirects.
 *
 * The refresh factory uses the supplied base URL directly on a separate client without session
 * interceptors, since refresh can run inside an authenticated request's 401 handler.
 */
class ModernAuthRepository(
    createAuthenticatedRetrofit: () -> Retrofit,
    private val createRefreshRetrofit: (String) -> Retrofit,
    private val json: Json,
    private val dispatchers: DispatcherProvider,
    private val pollIntervalMs: Long = 2_000L,
    private val clockMillis: () -> Long = System::currentTimeMillis,
    private val idempotencyKeyProvider: () -> String = { UUID.randomUUID().toString() },
) : TokenRefreshGateway {
    private val authenticatedRetrofit = lazy(createAuthenticatedRetrofit)
    private val authenticationApi by lazy {
        authenticatedRetrofit.value.create(AuthenticationApi::class.java)
    }
    private val accountApi by lazy { authenticatedRetrofit.value.create(AccountApi::class.java) }
    private val manualApi by lazy {
        authenticatedRetrofit.value.create(ModernAuthManualApi::class.java)
    }

    suspend fun verifyPersonalCredential(
        type: PersonalCredentialType,
        rawSecret: String,
    ): AuthResult<Credential> {
        val secret = rawSecret.trim()
        if (secret.isEmpty()) return AuthResult.Failure(AuthFailure.BlankInput)
        if (!secret.isCredentialHeaderValue())
            return AuthResult.Failure(AuthFailure.InvalidCredential)

        return authenticatedCall({ AuthResult.Failure(it) }) {
            when (type) {
                PersonalCredentialType.ApiKey ->
                    manualApi.verifyApiKey(secret).verifiedUser { Credential.ApiKey(secret) }
                PersonalCredentialType.BearerJwt ->
                    manualApi.verifyBearer("Bearer $secret").verifiedUser {
                        Credential.TokenPair(secret)
                    }
            }
        }
    }

    override suspend fun refresh(
        baseUrl: String,
        allowCleartext: Boolean,
        refreshToken: String,
    ): TokenRefreshResult =
        withContext(dispatchers.io) {
            val base = baseUrl.toHttpUrlOrNull() ?: return@withContext TokenRefreshResult.Failed
            if (
                base.query != null ||
                    base.fragment != null ||
                    base.encodedUsername.isNotEmpty() ||
                    base.encodedPassword.isNotEmpty() ||
                    (!base.isHttps && !HostClassifier.isLocalHost(base.host) && !allowCleartext)
            ) {
                return@withContext TokenRefreshResult.Failed
            }
            val apiBase =
                base.newBuilder().encodedPath(base.encodedPath.trimEnd('/') + "/api/").build()
            try {
                val api =
                    createRefreshRetrofit(apiBase.toString()).create(AuthenticationApi::class.java)
                val response = api.refreshSession(RefreshTokenRequest(refreshToken))
                response.errorBody()?.close()
                when (response.code()) {
                    200 ->
                        response.body()?.let { TokenRefreshResult.Success(it.toCredential()) }
                            ?: TokenRefreshResult.Failed
                    401,
                    403 -> TokenRefreshResult.Rejected
                    else -> TokenRefreshResult.Failed
                }
            } catch (_: SerializationException) {
                TokenRefreshResult.Failed
            } catch (_: CertPathValidatorException) {
                TokenRefreshResult.Failed
            } catch (_: IOException) {
                currentCoroutineContext().ensureActive()
                TokenRefreshResult.Failed
            }
        }

    suspend fun verifyActiveSession(): AuthResult<VerifiedSessionUser> =
        authenticatedCall({ AuthResult.Failure(it) }) {
            accountApi.getCurrentUser().verifiedUser {
                VerifiedSessionUser(it.displayName, it.username)
            }
        }

    suspend fun bestEffortLogout(credential: Credential) {
        if (
            credential !is Credential.TokenPair || !credential.accessToken.isCredentialHeaderValue()
        ) {
            return
        }
        authenticatedCall<Unit>({}) {
            manualApi.logoutWithBearer("Bearer ${credential.accessToken}").errorBody()?.close()
        }
    }

    private suspend fun <T> authenticatedCall(
        onFailure: (AuthFailure) -> T,
        call: suspend () -> T,
    ): T =
        withContext(dispatchers.io) {
            val failure =
                try {
                    return@withContext call()
                } catch (_: SerializationException) {
                    AuthFailure.NetworkError
                } catch (_: SSLException) {
                    tlsFailure()
                } catch (_: CertPathValidatorException) {
                    tlsFailure()
                } catch (_: IOException) {
                    AuthFailure.NetworkError
                }
            currentCoroutineContext().ensureActive()
            onFailure(failure)
        }

    private fun tlsFailure(): AuthFailure.TlsCertificateError {
        // A dynamically rewritten host is resolved by OkHttp after Retrofit creates the request.
        val host =
            if (authenticatedRetrofit.isInitialized()) authenticatedRetrofit.value.baseUrl().host
            else null
        return AuthFailure.TlsCertificateError(
            isLocalHost = host != null && HostClassifier.isLocalHost(host),
        )
    }

    private fun <T> Response<UserProfile>.verifiedUser(map: (UserProfile) -> T): AuthResult<T> {
        errorBody()?.close()
        return when (code()) {
            200 ->
                body()?.let { AuthResult.Success(map(it)) }
                    ?: AuthResult.Failure(AuthFailure.NetworkError)
            401,
            403 -> AuthResult.Failure(AuthFailure.InvalidCredential)
            in 300..399 -> AuthResult.Failure(AuthFailure.BlockedRedirect)
            else -> AuthResult.Failure(AuthFailure.NetworkError)
        }
    }

    private fun TokenPair.toCredential(): Credential.TokenPair {
        if (!accessToken.isCredentialHeaderValue()) {
            throw SerializationException("Invalid access token in Teldrive token pair")
        }
        return Credential.TokenPair(
            accessToken,
            refreshToken,
            clockMillis() + expiresIn.toLong() * 1_000L,
        )
    }

    private fun String.isCredentialHeaderValue(): Boolean = isNotBlank() && all { it in ' '..'~' }
}
