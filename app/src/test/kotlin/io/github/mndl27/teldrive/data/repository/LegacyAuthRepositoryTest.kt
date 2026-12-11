package io.github.mndl27.teldrive.data.repository

import io.github.mndl27.teldrive.core.network.NetworkConfig.originKey
import io.github.mndl27.teldrive.core.network.interceptors.networkTestContainer
import io.github.mndl27.teldrive.core.session.SessionState
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.core.storage.ServerApiFamily
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.data.model.AuthFailure
import io.github.mndl27.teldrive.data.model.AuthQrEvent
import io.github.mndl27.teldrive.data.model.AuthResult
import io.github.mndl27.teldrive.data.model.VerifiedSessionUser
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LegacyAuthRepositoryTest {
    @get:Rule val temporary = TemporaryFolder()
    private val container by lazy { networkTestContainer(temporary) }
    private val manager
        get() = container.sessionManager

    @Test
    fun rotatesQrRetriesTwoFactorAndExchangesTheCompleteSessionOnTheSameServer() = runBlocking {
        MockWebServer().use { server ->
            val snapshot = saveServer(server)
            val commands = Channel<String>(Channel.UNLIMITED)
            server.upgrade { socket, command ->
                commands.trySend(command)
                when (Json.parseToJsonElement(command)) {
                    Json.parseToJsonElement("""{"authType":"qr","message":""}""") -> {
                        socket.send(qr("first"))
                        socket.send(qr("second"))
                        socket.send("""{"type":"auth","message":"2FA required"}""")
                    }
                    Json.parseToJsonElement(
                        """{"authType":"2fa","message":"","password":"wrong"}""",
                    ) -> socket.send("""{"type":"error","message":"PASSWORD_HASH_INVALID"}""")
                    else -> socket.send(SUCCESS_FRAME)
                }
            }
            server.enqueue(cookieResponse("legacy-session"))
            val events = Channel<AuthQrEvent>(Channel.UNLIMITED)
            val handle = repository().startQrSession(this, snapshot, events::send)
            try {
                assertEquals(AuthQrEvent.QrReady("tg://login?token=first"), events.next())
                assertEquals(AuthQrEvent.QrReady("tg://login?token=second"), events.next())
                assertEquals(AuthQrEvent.TwoFactorRequired(), events.next())
                assertEquals(AuthFailure.BlankInput, handle.submitTwoFactorPassword(" "))
                assertNull(handle.submitTwoFactorPassword("wrong"))
                assertEquals(
                    AuthQrEvent.TwoFactorRejected(AuthFailure.InvalidTwoFactorPassword),
                    events.next(),
                )
                assertNull(handle.submitTwoFactorPassword(" right "))
                assertEquals(
                    AuthQrEvent.Completed(
                        Credential.LegacySessionCookie(
                            "legacy-session",
                            server.url("/").originKey(),
                        ),
                    ),
                    events.next(),
                )
                assertEquals("""{"authType":"qr","message":""}""", commands.next())
                assertEquals(
                    """{"authType":"2fa","message":"","password":"wrong"}""",
                    commands.next(),
                )
                assertEquals(
                    """{"authType":"2fa","message":"","password":" right "}""",
                    commands.next(),
                )
                val upgrade = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
                assertEquals("/proxy%20path/api/auth/ws", upgrade.target)
                assertNull(upgrade.headers["Cookie"])
                val exchange = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
                assertEquals("POST", exchange.method)
                assertEquals("/proxy%20path/api/auth/login", exchange.target)
                assertNull(exchange.headers["Cookie"])
                assertEquals(
                    Json.parseToJsonElement(SESSION),
                    Json.parseToJsonElement(checkNotNull(exchange.body).utf8()),
                )
                assertNull(container.credentialStore.readSnapshot().credential)
            } finally {
                handle.close()
            }
        }
    }

    @Test
    fun phoneCodeSignInHashesTheCodeIntoTheSameSocketAndExchangesTheSession() = runBlocking {
        MockWebServer().use { server ->
            val snapshot = saveServer(server)
            val commands = Channel<String>(Channel.UNLIMITED)
            server.upgrade { socket, command ->
                commands.trySend(command)
                when {
                    command.contains(""""message":"sendcode"""") ->
                        socket.send("""{"type":"auth","payload":{"phoneCodeHash":"hash-1"}}""")
                    command.contains(""""phoneCode":"00000"""") ->
                        socket.send("""{"type":"auth","message":"PHONE_CODE_INVALID"}""")
                    command.contains(""""phoneCode":"12345"""") ->
                        socket.send("""{"type":"auth","message":"2FA required"}""")
                    command.contains(""""authType":"2fa"""") -> socket.send(SUCCESS_FRAME)
                    else -> socket.send("""{"type":"error","message":"unexpected command"}""")
                }
            }
            server.enqueue(cookieResponse("phone-session"))
            val events = Channel<AuthQrEvent>(Channel.UNLIMITED)
            val handle =
                repository().startPhoneSession(this, snapshot, "+919876543210", events::send)
            try {
                assertEquals(AuthQrEvent.PhoneCodeSent("hash-1"), events.next())
                assertNull(handle.submitLoginCode("+919876543210", "00000", "hash-1"))
                assertEquals(AuthQrEvent.PhoneCodeRejected, events.next())
                assertNull(handle.submitLoginCode("+919876543210", "12345", "hash-1"))
                assertEquals(AuthQrEvent.TwoFactorRequired(), events.next())
                assertNull(handle.submitTwoFactorPassword("right"))
                assertEquals(
                    AuthQrEvent.Completed(
                        Credential.LegacySessionCookie(
                            "phone-session",
                            server.url("/").originKey(),
                        ),
                    ),
                    events.next(),
                )
                val sendCode = commands.next()
                assertTrue(sendCode.contains(""""authType":"phone""""))
                assertTrue(sendCode.contains(""""phoneNo":"+919876543210""""))
                val rejected = commands.next()
                assertTrue(rejected.contains(""""phoneCodeHash":"hash-1""""))
                assertTrue(rejected.contains(""""phoneCode":"00000""""))
                assertTrue(commands.next().contains(""""phoneCode":"12345""""))
                assertTrue(commands.next().contains(""""password":"right""""))
            } finally {
                handle.close()
            }
        }
    }

    @Test
    fun rejectsMissingOrUnsafeCookiesAndDoesNotFollowExchangeRedirects() = runBlocking {
        MockWebServer().use { server ->
            MockWebServer().use { other ->
                val snapshot = saveServer(server)
                other.start()
                for ((response, failure) in
                    listOf(
                        MockResponse(code = 204) to AuthFailure.NetworkError,
                        cookieResponse("a,b") to AuthFailure.NetworkError,
                        cookieResponse("\"a;b\"") to AuthFailure.NetworkError,
                        MockResponse(code = 403) to AuthFailure.InvalidCredential,
                        MockResponse.Builder()
                            .code(302)
                            .addHeader("Location", other.url("/").toString())
                            .build() to AuthFailure.BlockedRedirect,
                    )) {
                    server.upgrade { socket, _ -> socket.send(SUCCESS_FRAME) }
                    server.enqueue(response)
                    val events = Channel<AuthQrEvent>(Channel.UNLIMITED)
                    val handle = repository().startQrSession(this, snapshot, events::send)
                    try {
                        assertEquals(AuthQrEvent.Failed(failure), events.next())
                    } finally {
                        handle.close()
                    }
                }
                assertEquals(10, server.requestCount)
                assertEquals(0, other.requestCount)
            }
        }
    }

    @Test
    fun neverSendsOldWebSocketSessionDataToANewProfile() = runBlocking {
        MockWebServer().use { oldServer ->
            MockWebServer().use { newServer ->
                val snapshot = saveServer(oldServer)
                val ready = CompletableDeferred<WebSocket>()
                oldServer.upgrade { socket, _ ->
                    socket.send(qr("old"))
                    ready.complete(socket)
                }
                val events = Channel<AuthQrEvent>(Channel.UNLIMITED)
                val handle = repository().startQrSession(this, snapshot, events::send)
                try {
                    assertEquals(AuthQrEvent.QrReady("tg://login?token=old"), events.next())
                    saveServer(newServer)
                    withTimeout(5_000) { ready.await() }.send(SUCCESS_FRAME)
                    assertEquals(AuthQrEvent.Failed(AuthFailure.NetworkError), events.next())
                    assertEquals(1, oldServer.requestCount)
                    assertEquals(0, newServer.requestCount)
                } finally {
                    handle.close()
                }
            }
        }
    }

    @Test
    fun unexpectedDisconnectRequiresRetryAndCancelSuppressesTrailingErrors() = runBlocking {
        MockWebServer().use { server ->
            val snapshot = saveServer(server)
            val disconnected = Channel<AuthQrEvent>(Channel.UNLIMITED)
            server.upgrade { socket, _ -> socket.close(1000, "") }
            repository().startQrSession(this, snapshot, disconnected::send)
            assertEquals(AuthQrEvent.Failed(AuthFailure.ConnectionLost), disconnected.next())
            assertEquals(1, server.requestCount)

            val cancelled = Channel<AuthQrEvent>(Channel.UNLIMITED)
            val closed = CompletableDeferred<Unit>()
            server.enqueue(
                MockResponse.Builder()
                    .webSocketUpgrade(
                        object : WebSocketListener() {
                            override fun onMessage(webSocket: WebSocket, text: String) {
                                webSocket.send(qr("cancel"))
                            }

                            override fun onClosing(
                                webSocket: WebSocket,
                                code: Int,
                                reason: String,
                            ) {
                                webSocket.close(1000, null)
                                closed.complete(Unit)
                            }
                        },
                    )
                    .build(),
            )
            val handle = repository().startQrSession(this, snapshot, cancelled::send)
            try {
                assertEquals(AuthQrEvent.QrReady("tg://login?token=cancel"), cancelled.next())
            } finally {
                handle.close()
            }
            withTimeout(5_000) { closed.await() }
            assertTrue(cancelled.tryReceive().isFailure)
            assertEquals(2, server.requestCount)
        }
    }

    @Test
    fun timesOutBeforeFirstAuthFrame() = runBlocking {
        MockWebServer().use { server ->
            val snapshot = saveServer(server)
            server.upgrade { _, _ -> }
            val events = Channel<AuthQrEvent>(Channel.UNLIMITED)
            repository(initialConnectTimeoutMs = 250).startQrSession(this, snapshot, events::send)
            assertEquals(AuthQrEvent.Failed(AuthFailure.ConnectionLost), events.next())
        }
    }

    @Test
    fun verifiesAndLogsOutWithTheCookieThenClearsARevokedSessionOn401() = runBlocking {
        MockWebServer().use { server ->
            val snapshot = saveServer(server)
            val credential = Credential.LegacySessionCookie("session", server.url("/").originKey())
            assertTrue(
                manager.saveCredential(
                    checkNotNull(snapshot.profile).profileId,
                    snapshot.profileGeneration,
                    credential,
                ),
            )
            val signedIn = checkNotNull(manager.requestSnapshot())
            val repository = repository()

            server.enqueue(MockResponse(body = "{}"))
            server.enqueue(MockResponse(code = 204))
            assertEquals(
                AuthResult.Success(VerifiedSessionUser()),
                repository.verifyActiveSession(signedIn),
            )
            assertCookieRequest(server, "/proxy%20path/api/files?page=1&limit=1")
            assertCookieRequest(server, "/proxy%20path/api/auth/session")

            server.enqueue(MockResponse(body = "{}"))
            server.enqueue(MockResponse(body = """{"name":"Display","userName":"handle"}"""))
            assertEquals(
                AuthResult.Success(VerifiedSessionUser("Display", "handle")),
                repository.verifyActiveSession(signedIn),
            )
            assertCookieRequest(server, "/proxy%20path/api/files?page=1&limit=1")
            assertCookieRequest(server, "/proxy%20path/api/auth/session")

            server.enqueue(MockResponse(code = 401))
            repository.bestEffortLogout(signedIn)
            assertCookieRequest(server, "/proxy%20path/api/auth/logout", "POST")
            assertEquals(credential, manager.requestSnapshot()?.credential)

            server.enqueue(MockResponse(code = 401))
            assertEquals(
                AuthResult.Failure(AuthFailure.InvalidCredential),
                repository.verifyActiveSession(signedIn),
            )
            assertCookieRequest(server, "/proxy%20path/api/files?page=1&limit=1")
            withTimeout(5_000) {
                assertEquals(
                    SessionState.NeedsAuth(checkNotNull(snapshot.profile), true),
                    manager.sessionState.first {
                        it is SessionState.NeedsAuth && it.sessionExpiredNotice
                    },
                )
            }
            assertNull(manager.requestSnapshot()?.credential)
            assertEquals(6, server.requestCount)
        }
    }

    private fun repository(initialConnectTimeoutMs: Long = 5_000) =
        LegacyAuthRepository(
            container.authenticatedOkHttpClient
                .newBuilder()
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .build(),
            container::createAuthenticatedRetrofit,
            container.json,
            container.dispatchers,
            initialConnectTimeoutMs,
        )

    private suspend fun saveServer(
        server: MockWebServer,
    ): io.github.mndl27.teldrive.core.session.ActiveRequestSnapshot {
        server.start()
        val profile =
            ServerProfile(
                baseUrl = server.url("/proxy%20path").toString(),
                updatedAtEpochMs = 1,
                apiFamily = ServerApiFamily.Legacy183,
            )
        manager.saveProfile(profile)
        return checkNotNull(manager.requestSnapshot())
    }

    private fun MockWebServer.upgrade(receiveCommand: (WebSocket, String) -> Unit) {
        enqueue(
            MockResponse.Builder()
                .webSocketUpgrade(
                    object : WebSocketListener() {
                        override fun onMessage(webSocket: WebSocket, text: String) =
                            receiveCommand(webSocket, text)

                        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                            webSocket.close(1000, null)
                        }
                    },
                )
                .build(),
        )
    }

    private fun assertCookieRequest(server: MockWebServer, path: String, method: String = "GET") {
        val request = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
        assertEquals(method, request.method)
        assertEquals(path, request.target)
        assertEquals("access_token=session", request.headers["Cookie"])
    }

    private fun cookieResponse(value: String) =
        MockResponse.Builder()
            .code(204)
            .addHeader("Set-Cookie", "access_token=$value; Path=/; HttpOnly")
            .build()

    private fun qr(token: String) =
        """{"type":"auth","payload":{"token":"tg://login?token=$token"}}"""

    private suspend fun <T> Channel<T>.next(): T = withTimeout(5_000) { receive() }

    private companion object {
        const val SESSION =
            """{"name":"A","userName":"a","userId":1,"isPremium":false,"hash":"","expires":"0001-01-01T00:00:00Z","session":"fixture"}"""
        const val SUCCESS_FRAME = """{"type":"auth","payload":$SESSION,"message":"success"}"""
    }
}
