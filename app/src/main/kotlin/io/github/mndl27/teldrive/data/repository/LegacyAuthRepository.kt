package io.github.mndl27.teldrive.data.repository

import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import io.github.mndl27.teldrive.core.network.HostClassifier
import io.github.mndl27.teldrive.core.network.NetworkConfig
import io.github.mndl27.teldrive.core.network.NetworkConfig.originKey
import io.github.mndl27.teldrive.core.network.interceptors.CleartextConsentRequiredException
import io.github.mndl27.teldrive.core.network.interceptors.ProfileRequestTag
import io.github.mndl27.teldrive.core.session.ActiveRequestSnapshot
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.core.storage.ServerApiFamily
import io.github.mndl27.teldrive.data.model.AuthFailure
import io.github.mndl27.teldrive.data.model.AuthQrEvent
import io.github.mndl27.teldrive.data.model.AuthResult
import io.github.mndl27.teldrive.data.model.VerifiedSessionUser
import io.github.mndl27.teldrive.data.remote.LegacyAuthApi
import io.github.mndl27.teldrive.data.remote.LegacyWsClientMessage
import io.github.mndl27.teldrive.data.remote.LegacyWsServerMessage
import io.github.mndl27.teldrive.data.remote.forProfile
import java.io.IOException
import java.security.cert.CertPathValidatorException
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SSLException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import retrofit2.Retrofit

interface LegacyQrSessionHandle {
    fun submitTwoFactorPassword(password: String): AuthFailure?

    fun close()
}

interface LegacyPhoneSessionHandle {
    fun submitLoginCode(phoneNo: String, code: String, phoneCodeHash: String): AuthFailure?

    fun submitTwoFactorPassword(password: String): AuthFailure?

    fun close()
}

private class LegacySocketSession(
    private val job: kotlinx.coroutines.Job,
    private val passwordRequested: AtomicBoolean,
    private val sendMessage: (LegacyWsClientMessage) -> Boolean,
) {
    fun send(message: LegacyWsClientMessage): AuthFailure? =
        if (job.isActive && sendMessage(message)) null else AuthFailure.ConnectionLost

    fun submitTwoFactorPassword(password: String): AuthFailure? {
        if (password.isBlank()) return AuthFailure.BlankInput
        if (!job.isActive || !passwordRequested.get()) return AuthFailure.ConnectionLost
        return send(LegacyWsClientMessage("2fa", "", password))
    }

    fun close() {
        job.cancel()
    }
}

/** Telegram authentication and cookie sessions on Teldrive 1.8.3. */
class LegacyAuthRepository(
    private val webSocketOkHttpClient: OkHttpClient,
    private val createAuthenticatedRetrofit: () -> Retrofit,
    private val json: Json,
    private val dispatchers: DispatcherProvider,
    private val initialConnectTimeoutMs: Long = 15_000L,
) {
    fun startQrSession(
        scope: CoroutineScope,
        snapshot: ActiveRequestSnapshot,
        onEvent: suspend (AuthQrEvent) -> Unit,
    ): LegacyQrSessionHandle {
        val session =
            openSession(
                scope,
                snapshot,
                onEvent,
                initialMessage = LegacyWsClientMessage("qr", ""),
                awaitFirstEvent = true,
            )
        return object : LegacyQrSessionHandle {
            override fun submitTwoFactorPassword(password: String): AuthFailure? =
                session.submitTwoFactorPassword(password)

            override fun close() = session.close()
        }
    }

    fun startPhoneSession(
        scope: CoroutineScope,
        snapshot: ActiveRequestSnapshot,
        phoneNo: String,
        onEvent: suspend (AuthQrEvent) -> Unit,
    ): LegacyPhoneSessionHandle {
        val session =
            openSession(
                scope,
                snapshot,
                onEvent,
                initialMessage = LegacyWsClientMessage("phone", "sendcode", phoneNo = phoneNo),
                awaitFirstEvent = false,
            )
        return object : LegacyPhoneSessionHandle {
            override fun submitLoginCode(
                phoneNo: String,
                code: String,
                phoneCodeHash: String,
            ): AuthFailure? =
                session.send(
                    LegacyWsClientMessage(
                        "phone",
                        "signin",
                        phoneNo = phoneNo,
                        phoneCodeHash = phoneCodeHash,
                        phoneCode = code,
                    ),
                )

            override fun submitTwoFactorPassword(password: String): AuthFailure? =
                session.submitTwoFactorPassword(password)

            override fun close() = session.close()
        }
    }

    private fun openSession(
        scope: CoroutineScope,
        snapshot: ActiveRequestSnapshot,
        onEvent: suspend (AuthQrEvent) -> Unit,
        initialMessage: LegacyWsClientMessage?,
        awaitFirstEvent: Boolean,
    ): LegacySocketSession {
        val frames = Channel<SocketFrame>(Channel.BUFFERED)
        val passwordRequested = AtomicBoolean(false)
        val socketOpened = AtomicBoolean(false)
        val request =
            Request.Builder()
                .url("${NetworkConfig.AUTHENTICATED_BASE_URL}auth/ws")
                .tag(ProfileRequestTag::class.java, ProfileRequestTag(snapshot.profileGeneration))
                .build()
        val socket =
            webSocketOkHttpClient.newWebSocket(
                request,
                socketListener(frames, socketOpened, snapshot, initialMessage),
            )
        val job =
            scope.launch(dispatchers.io) {
                var event =
                    if (awaitFirstEvent) {
                        withTimeoutOrNull(initialConnectTimeoutMs) { frames.nextEvent(false) }
                            ?: run {
                                socket.cancel()
                                onEvent(AuthQrEvent.Failed(AuthFailure.ConnectionLost))
                                return@launch
                            }
                    } else {
                        frames.nextEvent(false)
                    }
                while (true) {
                    when (val current = event) {
                        is SocketEvent.Exchange -> {
                            passwordRequested.set(false)
                            socket.close(NORMAL_CLOSURE, "Authenticated")
                            onEvent(exchangeCookie(current.payload, snapshot))
                            return@launch
                        }
                        is SocketEvent.Update -> {
                            when (current.event) {
                                is AuthQrEvent.TwoFactorRequired -> passwordRequested.set(true)
                                is AuthQrEvent.Failed -> passwordRequested.set(false)
                                else -> Unit
                            }
                            onEvent(current.event)
                            if (current.event is AuthQrEvent.Failed) return@launch
                        }
                    }
                    event = frames.nextEvent(passwordRequested.get())
                }
            }
        job.invokeOnCompletion { cause ->
            frames.cancel()
            if (cause != null && !socketOpened.get()) socket.cancel()
            else socket.close(NORMAL_CLOSURE, null)
        }
        return LegacySocketSession(
            job,
            passwordRequested,
            sendMessage = { message -> socket.send(json.encodeToString(message)) },
        )
    }

    suspend fun verifyActiveSession(
        snapshot: ActiveRequestSnapshot,
    ): AuthResult<VerifiedSessionUser> =
        withContext(dispatchers.io) {
            val api = api(snapshot)
            val status =
                try {
                    val response = api.checkFilesSession()
                    response.body()?.close()
                    response.errorBody()?.close()
                    response.code()
                } catch (error: IOException) {
                    currentCoroutineContext().ensureActive()
                    return@withContext AuthResult.Failure(error.toFailure(snapshot))
                }
            if (status != 200) return@withContext AuthResult.Failure(httpFailure(status))

            // A 204 from the metadata endpoint is normal after the protected files probe succeeds.
            val who =
                try {
                    val response = api.session()
                    response.errorBody()?.close()
                    response.body()
                } catch (_: IOException) {
                    currentCoroutineContext().ensureActive()
                    null
                } catch (_: SerializationException) {
                    null
                }
            AuthResult.Success(VerifiedSessionUser(who?.name, who?.userName))
        }

    suspend fun bestEffortLogout(snapshot: ActiveRequestSnapshot) {
        val profile = snapshot.profile ?: return
        val credential = snapshot.credential as? Credential.LegacySessionCookie ?: return
        if (
            profile.apiFamily != ServerApiFamily.Legacy183 ||
                credential.apiFamily != ServerApiFamily.Legacy183 ||
                credential.boundOrigin != profile.baseUrl.toHttpUrlOrNull()?.originKey() ||
                !credential.accessToken.isCookieValue()
        ) {
            return
        }
        withContext(dispatchers.io) {
            try {
                val response =
                    api(snapshot).logoutWithCookie("access_token=${credential.accessToken}")
                response.body()?.close()
                response.errorBody()?.close()
            } catch (_: IOException) {
                currentCoroutineContext().ensureActive()
            }
        }
    }

    private fun api(snapshot: ActiveRequestSnapshot): LegacyAuthApi =
        createAuthenticatedRetrofit()
            .forProfile(snapshot.profileGeneration)
            .create(LegacyAuthApi::class.java)

    private fun socketListener(
        frames: Channel<SocketFrame>,
        socketOpened: AtomicBoolean,
        snapshot: ActiveRequestSnapshot,
        initialMessage: LegacyWsClientMessage?,
    ) =
        object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                socketOpened.set(true)
                if (
                    initialMessage != null && !webSocket.send(json.encodeToString(initialMessage))
                ) {
                    frames.close()
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (frames.trySend(SocketFrame.Text(text)).isFailure) webSocket.cancel()
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(NORMAL_CLOSURE, null)
                frames.close()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                frames.close()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val failure =
                    if (response != null && response.code != 101) httpFailure(response.code)
                    else t.toFailure(snapshot, AuthFailure.ConnectionLost)
                frames.trySend(SocketFrame.Failure(failure))
                frames.close()
            }
        }

    private suspend fun Channel<SocketFrame>.nextEvent(passwordRequested: Boolean): SocketEvent {
        for (frame in this) {
            when (frame) {
                is SocketFrame.Failure ->
                    return SocketEvent.Update(AuthQrEvent.Failed(frame.failure))
                is SocketFrame.Text ->
                    parseEvent(frame.text, passwordRequested)?.let {
                        return it
                    }
            }
        }
        return SocketEvent.Update(AuthQrEvent.Failed(AuthFailure.ConnectionLost))
    }

    private fun parseEvent(text: String, passwordRequested: Boolean): SocketEvent? {
        val frame =
            try {
                json.decodeFromString<LegacyWsServerMessage>(text)
            } catch (_: SerializationException) {
                return null
            }
        return when (frame.type) {
            "auth" ->
                when (frame.message) {
                    "success" ->
                        frame.payload
                            ?.takeIf { it.string("session") != null }
                            ?.let { SocketEvent.Exchange(it) }
                            ?: SocketEvent.Update(AuthQrEvent.Failed(AuthFailure.NetworkError))
                    "2FA required" -> SocketEvent.Update(AuthQrEvent.TwoFactorRequired())
                    "PHONE_CODE_INVALID" -> SocketEvent.Update(AuthQrEvent.PhoneCodeRejected)
                    else ->
                        frame.payload?.string("phoneCodeHash")?.let {
                            SocketEvent.Update(AuthQrEvent.PhoneCodeSent(it))
                        }
                            ?: frame.payload?.string("token")?.let {
                                SocketEvent.Update(AuthQrEvent.QrReady(it))
                            }
                }
            "error" -> SocketEvent.Update(parseError(frame.message.orEmpty(), passwordRequested))
            else -> null
        }
    }

    private fun parseError(message: String, passwordRequested: Boolean): AuthQrEvent =
        when {
            passwordRequested && message.contains("PASSWORD_HASH_INVALID", ignoreCase = true) ->
                AuthQrEvent.TwoFactorRejected(AuthFailure.InvalidTwoFactorPassword)
            message.contains("expired", ignoreCase = true) ->
                AuthQrEvent.Failed(AuthFailure.QrExpired, isExpired = true)
            message.contains("user not allowed", ignoreCase = true) ->
                AuthQrEvent.Failed(AuthFailure.InvalidCredential)
            message.contains("PHONE_NUMBER_INVALID", ignoreCase = true) ->
                AuthQrEvent.Failed(AuthFailure.InvalidCredential)
            message.contains("FLOOD_WAIT", ignoreCase = true) ->
                AuthQrEvent.Failed(AuthFailure.NetworkError)
            else -> AuthQrEvent.Failed(AuthFailure.ConnectionLost)
        }

    private suspend fun exchangeCookie(
        payload: JsonObject,
        snapshot: ActiveRequestSnapshot,
    ): AuthQrEvent {
        val response =
            try {
                api(snapshot).login(payload)
            } catch (error: IOException) {
                currentCoroutineContext().ensureActive()
                return AuthQrEvent.Failed(error.toFailure(snapshot))
            }
        response.body()?.close()
        response.errorBody()?.close()
        if (!response.isSuccessful) return AuthQrEvent.Failed(httpFailure(response.code()))

        val url = response.raw().request.url
        val cookie =
            Cookie.parseAll(url, response.headers()).firstOrNull { it.name == "access_token" }
        if (cookie == null || !cookie.value.isCookieValue()) {
            return AuthQrEvent.Failed(AuthFailure.NetworkError)
        }
        return AuthQrEvent.Completed(Credential.LegacySessionCookie(cookie.value, url.originKey()))
    }

    private fun httpFailure(status: Int): AuthFailure =
        when (status) {
            401,
            403 -> AuthFailure.InvalidCredential
            in 300..399 -> AuthFailure.BlockedRedirect
            else -> AuthFailure.NetworkError
        }

    private fun Throwable.toFailure(
        snapshot: ActiveRequestSnapshot,
        fallback: AuthFailure = AuthFailure.NetworkError,
    ): AuthFailure =
        when (this) {
            is CleartextConsentRequiredException -> AuthFailure.CleartextConsentRequired
            is SSLException,
            is CertPathValidatorException ->
                AuthFailure.TlsCertificateError(
                    snapshot.profile
                        ?.baseUrl
                        ?.toHttpUrlOrNull()
                        ?.host
                        ?.let(HostClassifier::isLocalHost) == true,
                )
            else -> fallback
        }

    private fun JsonObject.string(key: String): String? =
        (get(key) as? JsonPrimitive)?.takeIf { it.isString && it.content.isNotBlank() }?.content

    private fun String.isCookieValue(): Boolean =
        isNotEmpty() && all { it in '!'..'~' && it !in "\",;\\" }

    private sealed interface SocketFrame {
        data class Text(val text: String) : SocketFrame

        data class Failure(val failure: AuthFailure) : SocketFrame
    }

    private sealed interface SocketEvent {
        data class Update(val event: AuthQrEvent) : SocketEvent

        data class Exchange(val payload: JsonObject) : SocketEvent
    }

    private companion object {
        const val NORMAL_CLOSURE = 1000
    }
}
