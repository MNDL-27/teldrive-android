package io.github.mndl27.teldrive.data.repository

import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import io.github.mndl27.teldrive.core.network.HostClassifier
import io.github.mndl27.teldrive.core.network.TokenRefreshGateway
import io.github.mndl27.teldrive.core.network.TokenRefreshResult
import io.github.mndl27.teldrive.core.network.interceptors.CleartextConsentRequiredException
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.data.model.AuthFailure
import io.github.mndl27.teldrive.data.model.AuthQrEvent
import io.github.mndl27.teldrive.data.model.AuthResult
import io.github.mndl27.teldrive.data.model.PersonalCredentialType
import io.github.mndl27.teldrive.data.model.VerifiedSessionUser
import io.github.mndl27.teldrive.data.remote.ModernAuthManualApi
import io.github.mndl27.teldrive.data.remote.forProfile
import io.github.mndl27.teldrive.data.remote.generated.api.AccountApi
import io.github.mndl27.teldrive.data.remote.generated.api.AuthenticationApi
import io.github.mndl27.teldrive.data.remote.generated.model.ErrorEnvelope
import io.github.mndl27.teldrive.data.remote.generated.model.RefreshTokenRequest
import io.github.mndl27.teldrive.data.remote.generated.model.TelegramCodeVerifyRequest
import io.github.mndl27.teldrive.data.remote.generated.model.TelegramLoginStartRequest
import io.github.mndl27.teldrive.data.remote.generated.model.TelegramLoginStartResponse
import io.github.mndl27.teldrive.data.remote.generated.model.TelegramPasswordVerifyRequest
import io.github.mndl27.teldrive.data.remote.generated.model.TelegramQRLoginPollRequest
import io.github.mndl27.teldrive.data.remote.generated.model.TelegramQRLoginResponse
import io.github.mndl27.teldrive.data.remote.generated.model.TelegramQRLoginState
import io.github.mndl27.teldrive.data.remote.generated.model.TokenPair
import io.github.mndl27.teldrive.data.remote.generated.model.UserProfile
import java.io.IOException
import java.security.cert.CertPathValidatorException
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.UUID
import javax.net.ssl.SSLException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import retrofit2.Response
import retrofit2.Retrofit

data class ModernQrSessionStart(
    val flowId: String,
    val qrUrl: String?,
    val stateRequiresPassword: Boolean,
    val expiresAtEpochMs: Long?,
)

sealed interface ModernQrPollStep {
    data class Pending(val qrUrl: String?, val expiresAtEpochMs: Long?) : ModernQrPollStep

    data class PasswordRequired(val flowId: String) : ModernQrPollStep

    data class Completed(val credential: Credential.TokenPair) : ModernQrPollStep

    data object Expired : ModernQrPollStep

    data class Failed(val failure: AuthFailure) : ModernQrPollStep
}

data class ModernPhoneSessionStart(
    val flowId: String,
    val expiresAtEpochMs: Long?,
)

sealed interface ModernPhoneVerifyStep {
    data class Completed(val credential: Credential.TokenPair) : ModernPhoneVerifyStep

    data class PasswordRequired(val flowId: String) : ModernPhoneVerifyStep

    data object CodeRejected : ModernPhoneVerifyStep

    data object Expired : ModernPhoneVerifyStep

    data class Failed(val failure: AuthFailure) : ModernPhoneVerifyStep
}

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

    private inline fun <reified T> api(profileGeneration: Long?): T =
        authenticatedRetrofit.value.forProfile(profileGeneration).create(T::class.java)

    suspend fun verifyPersonalCredential(
        type: PersonalCredentialType,
        rawSecret: String,
        profileGeneration: Long? = null,
    ): AuthResult<Credential> {
        val secret = rawSecret.trim()
        if (secret.isEmpty()) return AuthResult.Failure(AuthFailure.BlankInput)
        if (!secret.isCredentialHeaderValue())
            return AuthResult.Failure(AuthFailure.InvalidCredential)

        return authenticatedCall({ AuthResult.Failure(it) }) {
            val manualApi = api<ModernAuthManualApi>(profileGeneration)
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

    suspend fun verifyActiveSession(
        profileGeneration: Long? = null,
    ): AuthResult<VerifiedSessionUser> =
        authenticatedCall({ AuthResult.Failure(it) }) {
            api<AccountApi>(profileGeneration).getCurrentUser().verifiedUser {
                VerifiedSessionUser(it.displayName, it.username)
            }
        }

    suspend fun bestEffortLogout(credential: Credential, profileGeneration: Long? = null) {
        if (
            credential !is Credential.TokenPair || !credential.accessToken.isCredentialHeaderValue()
        ) {
            return
        }
        authenticatedCall<Unit>({}) {
            api<ModernAuthManualApi>(profileGeneration)
                .logoutWithBearer("Bearer ${credential.accessToken}")
                .errorBody()
                ?.close()
        }
    }

    suspend fun startQrSession(profileGeneration: Long? = null): AuthResult<ModernQrSessionStart> =
        authenticatedCall({ AuthResult.Failure(it) }) {
            val response =
                api<AuthenticationApi>(profileGeneration)
                    .telegramQRLoginStart(idempotencyKeyProvider())
            response.errorBody()?.close()
            val status = response.code()
            val session = response.body()
            if (status != 201 || session == null) {
                val failure = if (status == 410) AuthFailure.QrExpired else httpFailure(status)
                return@authenticatedCall AuthResult.Failure(failure)
            }
            val expiry = parseIsoInstantEpochMs(session.expiresAt)
            if (expiry.hasExpired())
                return@authenticatedCall AuthResult.Failure(AuthFailure.QrExpired)

            val qrUrl = session.qrUrl?.takeIf(String::isNotBlank)
            val requiresPassword = session.state == TelegramQRLoginState.PASSWORD_REQUIRED
            if (session.flowId.isBlank() || (!requiresPassword && qrUrl == null)) {
                return@authenticatedCall AuthResult.Failure(AuthFailure.NetworkError)
            }
            AuthResult.Success(
                ModernQrSessionStart(session.flowId, qrUrl, requiresPassword, expiry),
            )
        }

    suspend fun pollQrStep(flowId: String): ModernQrPollStep = requestQrPoll(flowId).step

    suspend fun startPhoneSession(
        phoneNumber: String,
        profileGeneration: Long? = null,
    ): AuthResult<ModernPhoneSessionStart> =
        authenticatedCall({ AuthResult.Failure(it) }) {
            val response =
                api<AuthenticationApi>(profileGeneration)
                    .telegramLoginStart(
                        idempotencyKeyProvider(),
                        TelegramLoginStartRequest(phoneNumber),
                    )
            response.errorBody()?.close()
            val status = response.code()
            val session = response.body()
            if (status != 201 || session == null) {
                val failure = if (status == 410) AuthFailure.QrExpired else httpFailure(status)
                return@authenticatedCall AuthResult.Failure(failure)
            }
            val expiry = parseIsoInstantEpochMs(session.expiresAt)
            if (expiry.hasExpired())
                return@authenticatedCall AuthResult.Failure(AuthFailure.QrExpired)
            if (session.flowId.isBlank())
                return@authenticatedCall AuthResult.Failure(AuthFailure.NetworkError)
            AuthResult.Success(ModernPhoneSessionStart(session.flowId, expiry))
        }

    suspend fun verifyPhoneCodeStep(
        flowId: String,
        code: String,
        profileGeneration: Long? = null,
    ): ModernPhoneVerifyStep =
        authenticatedCall({ ModernPhoneVerifyStep.Failed(it) }) {
            val manualApi = api<ModernAuthManualApi>(profileGeneration)
            val response =
                manualApi.telegramVerifyCodeRaw(
                    idempotencyKeyProvider(),
                    TelegramCodeVerifyRequest(flowId, code),
                )
            response.errorBody()?.close()
            val status = response.code()
            response.body().use { body ->
                when (status) {
                    200 ->
                        ModernPhoneVerifyStep.Completed(
                            json
                                .decodeFromString<TokenPair>(body?.string().orEmpty())
                                .toCredential(),
                        )
                    202 -> {
                        val started =
                            json.decodeFromString<TelegramLoginStartResponse>(
                                body?.string().orEmpty(),
                            )
                        if (started.passwordRequired && started.flowId.isNotBlank()) {
                            ModernPhoneVerifyStep.PasswordRequired(started.flowId)
                        } else {
                            ModernPhoneVerifyStep.Failed(AuthFailure.NetworkError)
                        }
                    }
                    400,
                    401,
                    422 -> ModernPhoneVerifyStep.CodeRejected
                    410 -> ModernPhoneVerifyStep.Expired
                    else -> ModernPhoneVerifyStep.Failed(httpFailure(status))
                }
            }
        }

    fun observeQrAuth(
        start: ModernQrSessionStart,
        profileGeneration: Long? = null,
    ): Flow<AuthQrEvent> = flow {
        var expiry = start.expiresAtEpochMs
        if (expiry.hasExpired()) return@flow emit(QR_EXPIRED_EVENT)
        if (start.stateRequiresPassword)
            return@flow emit(AuthQrEvent.TwoFactorRequired(start.flowId))
        var currentQrUrl = start.qrUrl
        if (currentQrUrl.isNullOrBlank()) {
            return@flow emit(AuthQrEvent.Failed(AuthFailure.NetworkError))
        }
        emit(AuthQrEvent.QrReady(currentQrUrl))

        var nextDelayMs = pollIntervalMs
        var rateLimitRetries = 0
        var transientFailures = 0
        while (true) {
            val delayMs = expiry?.let { minOf(nextDelayMs, it - clockMillis()) } ?: nextDelayMs
            delay(delayMs)
            val (step, retryAfterMs) = requestQrPoll(start.flowId, expiry, profileGeneration)
            if (retryAfterMs != null && rateLimitRetries < MAX_RATE_LIMIT_RETRIES) {
                rateLimitRetries++
                nextDelayMs = retryAfterMs
                continue
            }
            when (step) {
                is ModernQrPollStep.Pending -> {
                    rateLimitRetries = 0
                    transientFailures = 0
                    nextDelayMs = pollIntervalMs
                    expiry = step.expiresAtEpochMs ?: expiry
                    val qrUrl = step.qrUrl
                    if (qrUrl != null && qrUrl != currentQrUrl) {
                        currentQrUrl = qrUrl
                        emit(AuthQrEvent.QrReady(qrUrl))
                    }
                }
                is ModernQrPollStep.PasswordRequired ->
                    return@flow emit(AuthQrEvent.TwoFactorRequired(step.flowId))
                is ModernQrPollStep.Completed ->
                    return@flow emit(AuthQrEvent.Completed(step.credential))
                ModernQrPollStep.Expired -> return@flow emit(QR_EXPIRED_EVENT)
                is ModernQrPollStep.Failed -> {
                    // Transport drops (e.g. the OS suspends this app's network while the
                    // user is in Telegram) must not kill a still-valid server-side flow.
                    if (
                        step.failure == AuthFailure.ConnectionLost &&
                            transientFailures < MAX_TRANSIENT_POLL_FAILURES &&
                            !expiry.hasExpired()
                    ) {
                        transientFailures++
                        nextDelayMs = minOf(nextDelayMs * 2, MAX_TRANSIENT_POLL_DELAY_MS)
                        continue
                    }
                    return@flow emit(AuthQrEvent.Failed(step.failure))
                }
            }
        }
    }

    suspend fun verifyTwoFactorPassword(
        flowId: String,
        password: String,
        profileGeneration: Long? = null,
    ): AuthResult<Credential.TokenPair> {
        // Whitespace can be part of a Telegram password.
        if (password.isBlank()) return AuthResult.Failure(AuthFailure.BlankInput)
        return authenticatedCall({ AuthResult.Failure(it) }) {
            val response =
                api<AuthenticationApi>(profileGeneration)
                    .telegramLoginVerifyPassword(
                        idempotencyKeyProvider(),
                        TelegramPasswordVerifyRequest(flowId, password),
                    )
            val status = response.code()
            val errorCode =
                response.errorBody()?.use { body ->
                    if (status in 400..499 && status != 410) {
                        try {
                            json.decodeFromString<ErrorEnvelope>(body.string()).error.code
                        } catch (_: SerializationException) {
                            null
                        }
                    } else null
                }
            when {
                status == 200 ->
                    response.body()?.let { AuthResult.Success(it.toCredential()) }
                        ?: AuthResult.Failure(AuthFailure.NetworkError)
                status == 410 -> AuthResult.Failure(AuthFailure.QrExpired)
                errorCode == "telegram_password_invalid" ||
                    status == 400 ||
                    status == 401 ||
                    status == 422 -> AuthResult.Failure(AuthFailure.InvalidTwoFactorPassword)
                else -> AuthResult.Failure(httpFailure(status))
            }
        }
    }

    private data class QrPollResponse(
        val step: ModernQrPollStep,
        val retryAfterMs: Long? = null,
    )

    private suspend fun requestQrPoll(
        flowId: String,
        expiresAtEpochMs: Long? = null,
        profileGeneration: Long? = null,
    ): QrPollResponse =
        authenticatedCall({ QrPollResponse(ModernQrPollStep.Failed(it)) }) {
            val manualApi = api<ModernAuthManualApi>(profileGeneration)
            if (expiresAtEpochMs == null) {
                readQrPoll(manualApi, flowId)
            } else {
                withTimeoutOrNull(expiresAtEpochMs - clockMillis()) {
                    readQrPoll(manualApi, flowId)
                } ?: QrPollResponse(ModernQrPollStep.Expired)
            }
        }

    private suspend fun readQrPoll(manualApi: ModernAuthManualApi, flowId: String): QrPollResponse {
        val response =
            manualApi.telegramQrPollRaw(
                idempotencyKeyProvider(),
                TelegramQRLoginPollRequest(flowId),
            )
        response.errorBody()?.close()
        val status = response.code()
        val step =
            response.body().use { body ->
                when (status) {
                    200 ->
                        ModernQrPollStep.Completed(
                            json
                                .decodeFromString<TokenPair>(body?.string().orEmpty())
                                .toCredential(),
                        )
                    202 -> pendingQrStep(json.decodeFromString(body?.string().orEmpty()))
                    410 -> ModernQrPollStep.Expired
                    else -> ModernQrPollStep.Failed(httpFailure(status))
                }
            }
        val retryAfterMs =
            if (status == 429) {
                response.headers()["Retry-After"]?.toLongOrNull()?.coerceIn(1L, 10L)?.times(1_000L)
                    ?: DEFAULT_RETRY_AFTER_MS
            } else null
        return QrPollResponse(step, retryAfterMs)
    }

    private fun pendingQrStep(session: TelegramQRLoginResponse): ModernQrPollStep {
        val expiry = parseIsoInstantEpochMs(session.expiresAt)
        return when {
            expiry.hasExpired() -> ModernQrPollStep.Expired
            session.flowId.isBlank() -> ModernQrPollStep.Failed(AuthFailure.NetworkError)
            session.state == TelegramQRLoginState.PASSWORD_REQUIRED ->
                ModernQrPollStep.PasswordRequired(session.flowId)
            else -> ModernQrPollStep.Pending(session.qrUrl?.takeIf(String::isNotBlank), expiry)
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
                } catch (_: CleartextConsentRequiredException) {
                    AuthFailure.CleartextConsentRequired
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
            else -> AuthResult.Failure(httpFailure(code()))
        }
    }

    private fun httpFailure(status: Int): AuthFailure =
        if (status in 300..399) AuthFailure.BlockedRedirect else AuthFailure.NetworkError

    private fun parseIsoInstantEpochMs(expiresAt: String): Long? =
        try {
            Instant.parse(expiresAt).toEpochMilli()
        } catch (_: DateTimeParseException) {
            null
        } catch (_: ArithmeticException) {
            null
        }

    private fun Long?.hasExpired(): Boolean = this != null && this <= clockMillis()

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

    private companion object {
        const val MAX_RATE_LIMIT_RETRIES = 2
        const val MAX_TRANSIENT_POLL_FAILURES = 30
        const val MAX_TRANSIENT_POLL_DELAY_MS = 10_000L
        const val DEFAULT_RETRY_AFTER_MS = 5_000L
        val QR_EXPIRED_EVENT = AuthQrEvent.Failed(AuthFailure.QrExpired, isExpired = true)
    }
}
