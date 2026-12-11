package io.github.mndl27.teldrive.data.repository

import io.github.mndl27.teldrive.core.network.TokenRefreshResult
import io.github.mndl27.teldrive.core.network.interceptors.networkTestContainer
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.data.model.AuthFailure
import io.github.mndl27.teldrive.data.model.AuthQrEvent
import io.github.mndl27.teldrive.data.model.AuthResult
import io.github.mndl27.teldrive.data.model.PersonalCredentialType
import io.github.mndl27.teldrive.data.model.VerifiedSessionUser
import java.time.Instant
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.Retrofit

@OptIn(ExperimentalCoroutinesApi::class)
class ModernAuthRepositoryTest {
    @get:Rule val temporary = TemporaryFolder()
    private val container by lazy { networkTestContainer(temporary) }

    @Test
    fun verifiesTheSelectedCredentialHeaderWithoutReplacingStoredCredentials() = runBlocking {
        MockWebServer().use { server ->
            saveServer(server, Credential.TokenPair("stored"))
            val before = container.credentialStore.readSnapshot()
            val repository = repository()

            server.enqueue(MockResponse(body = USER_PROFILE))
            assertEquals(
                AuthResult.Success(Credential.ApiKey("jwt.like.value")),
                repository.verifyPersonalCredential(
                    PersonalCredentialType.ApiKey,
                    " jwt.like.value ",
                ),
            )
            val keyRequest = server.expectRequest("GET", "/Proxy%20Path/api/v1/me")
            assertEquals("jwt.like.value", keyRequest.headers["X-Api-Key"])
            assertNull(keyRequest.headers["Authorization"])
            assertNull(keyRequest.headers["Cookie"])

            server.enqueue(MockResponse(body = USER_PROFILE))
            assertEquals(
                AuthResult.Success(Credential.TokenPair("key-like-value")),
                repository.verifyPersonalCredential(
                    PersonalCredentialType.BearerJwt,
                    " key-like-value ",
                ),
            )
            val bearerRequest = server.expectRequest("GET", "/Proxy%20Path/api/v1/me")
            assertEquals("Bearer key-like-value", bearerRequest.headers["Authorization"])
            assertNull(bearerRequest.headers["X-Api-Key"])
            assertNull(bearerRequest.headers["Cookie"])
            assertEquals(before, container.credentialStore.readSnapshot())
        }
    }

    @Test
    fun rejectsBlankAndInvalidHeaderInputBeforeCreatingAClient() = runBlocking {
        val repository = repository(createAuthenticatedRetrofit = { error("Unexpected client") })
        for (type in PersonalCredentialType.entries) {
            assertEquals(
                AuthResult.Failure(AuthFailure.BlankInput),
                repository.verifyPersonalCredential(type, " \t\n "),
            )
            assertEquals(
                AuthResult.Failure(AuthFailure.InvalidCredential),
                repository.verifyPersonalCredential(type, "bad\r\nsecret"),
            )
        }
    }

    @Test
    fun classifiesPersonalCredentialFailuresWithoutFollowingRedirectsOrClearingSession() =
        runBlocking {
            MockWebServer().use { server ->
                saveServer(server, Credential.ApiKey("stored"))
                val before = container.sessionManager.requestSnapshot()
                val repository = repository()
                val cases =
                    listOf(
                        MockResponse(code = 401) to AuthFailure.InvalidCredential,
                        MockResponse(code = 403) to AuthFailure.InvalidCredential,
                        redirect() to AuthFailure.BlockedRedirect,
                        MockResponse(body = USER_PROFILE.replace("owner", "unknown")) to
                            AuthFailure.NetworkError,
                    )

                for ((response, failure) in cases) {
                    server.enqueue(response)
                    assertEquals(
                        AuthResult.Failure(failure),
                        repository.verifyPersonalCredential(
                            PersonalCredentialType.BearerJwt,
                            "candidate",
                        ),
                    )
                    val request = server.expectRequest("GET", "/Proxy%20Path/api/v1/me")
                    assertEquals("Bearer candidate", request.headers["Authorization"])
                    assertNull(request.headers["X-Api-Key"])
                }
                assertEquals(cases.size, server.requestCount)
                assertEquals(before, container.sessionManager.requestSnapshot())
            }
        }

    @Test
    fun classifiesUntrustedServerCertificate() = runBlocking {
        MockWebServer().use { server ->
            val certificate =
                HeldCertificate.Builder().addSubjectAlternativeName("localhost").build()
            val certificates = HandshakeCertificates.Builder().heldCertificate(certificate).build()
            server.useHttps(certificates.sslSocketFactory())
            saveServer(server)

            val unrelatedCertificate = HeldCertificate.Builder().build().certificate
            val clientCertificates =
                HandshakeCertificates.Builder().addTrustedCertificate(unrelatedCertificate).build()
            val client =
                container.authenticatedOkHttpClient
                    .newBuilder()
                    .dns { listOf(server.socketAddress.address) }
                    .sslSocketFactory(
                        clientCertificates.sslSocketFactory(),
                        clientCertificates.trustManager,
                    )
                    .build()
            val retrofit =
                container.createAuthenticatedRetrofit().newBuilder().client(client).build()
            val result =
                repository(createAuthenticatedRetrofit = { retrofit })
                    .verifyPersonalCredential(PersonalCredentialType.ApiKey, "candidate")
            assertTrue(
                "Expected a TLS certificate failure, received $result",
                result is AuthResult.Failure && result.failure is AuthFailure.TlsCertificateError,
            )
        }
    }

    @Test
    fun refreshPostsOnlyTheRefreshTokenToTheExplicitApiSubpath() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val baseUrl = server.url("/Proxy%20Path/").toString()
            server.enqueue(MockResponse(body = TOKEN_PAIR))

            assertEquals(
                TokenRefreshResult.Success(ROTATED_CREDENTIAL),
                repository(
                        createAuthenticatedRetrofit = { error("Refresh must use its own client") },
                    )
                    .refresh(baseUrl, allowCleartext = false, refreshToken = "old-refresh"),
            )
            val request = server.expectRequest("POST", "/Proxy%20Path/api/v1/auth/refresh")
            assertEquals("""{"refreshToken":"old-refresh"}""", request.body?.utf8())
            assertNull(request.headers["Authorization"])
            assertNull(request.headers["X-Api-Key"])
            assertNull(request.headers["Cookie"])
        }
    }

    @Test
    fun classifiesRefreshRejectionsAndFailuresWithoutFollowingRedirects() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val baseUrl = server.url("/").toString()
            val repository = repository()
            val cases =
                listOf(
                    MockResponse(code = 401) to TokenRefreshResult.Rejected,
                    MockResponse(code = 403) to TokenRefreshResult.Rejected,
                    redirect() to TokenRefreshResult.Failed,
                    MockResponse(code = 500) to TokenRefreshResult.Failed,
                    MockResponse(code = 204) to TokenRefreshResult.Failed,
                    MockResponse(body = "not JSON") to TokenRefreshResult.Failed,
                    MockResponse(body = """{"accessToken":"missing-the-rest"}""") to
                        TokenRefreshResult.Failed,
                )

            for ((response, expected) in cases) {
                server.enqueue(response)
                assertEquals(expected, repository.refresh(baseUrl, false, "old-refresh"))
                server.expectRequest("POST", "/api/v1/auth/refresh")
            }
            assertEquals(cases.size, server.requestCount)
        }
    }

    @Test
    fun refusesInvalidAndUnconsentedRemoteRefreshUrlsBeforeCreatingAClient() = runBlocking {
        val repository = repository(createRefreshRetrofit = { error("Unexpected refresh client") })
        for (baseUrl in listOf("http://drive.example.com/prefix", "ftp://localhost", "not a URL")) {
            assertEquals(
                TokenRefreshResult.Failed,
                repository.refresh(baseUrl, false, "old-refresh"),
            )
        }
    }

    @Test
    fun activeSessionUsesStoredCredentialAndLogoutUsesExplicitBearerWithoutClearingIt() =
        runBlocking {
            MockWebServer().use { server ->
                saveServer(server, Credential.TokenPair("stored", "stored-refresh"))
                val before = container.sessionManager.requestSnapshot()
                val repository = repository()
                server.enqueue(MockResponse(body = USER_PROFILE))

                assertEquals(
                    AuthResult.Success(VerifiedSessionUser("Example User", "example")),
                    repository.verifyActiveSession(),
                )
                val verify = server.expectRequest("GET", "/Proxy%20Path/api/v1/me")
                assertEquals("Bearer stored", verify.headers["Authorization"])

                server.enqueue(MockResponse(code = 401, body = "revoked"))
                repository.bestEffortLogout(Credential.TokenPair("logout"))
                val logout = server.expectRequest("POST", "/Proxy%20Path/api/v1/auth/logout")
                assertEquals("Bearer logout", logout.headers["Authorization"])
                assertNull(logout.headers["X-Api-Key"])
                assertNull(logout.headers["Cookie"])

                repository.bestEffortLogout(Credential.ApiKey("skip-logout"))
                assertEquals(2, server.requestCount)
                assertEquals(before, container.sessionManager.requestSnapshot())
            }
        }

    @Test
    fun classifiesDisconnectedRequestsAndKeepsLogoutBestEffort() = runBlocking {
        MockWebServer().use { server ->
            saveServer(server)
            val disconnect =
                MockResponse.Builder().onResponseStart(SocketEffect.CloseSocket()).build()
            val repository = repository()

            server.enqueue(disconnect)
            assertEquals(
                AuthResult.Failure(AuthFailure.NetworkError),
                repository.verifyPersonalCredential(PersonalCredentialType.ApiKey, "candidate"),
            )
            server.expectRequest("GET", "/Proxy%20Path/api/v1/me")

            server.enqueue(disconnect)
            assertEquals(
                TokenRefreshResult.Failed,
                repository.refresh(server.url("/").toString(), false, "old-refresh"),
            )
            server.expectRequest("POST", "/api/v1/auth/refresh")

            server.enqueue(disconnect)
            repository.bestEffortLogout(Credential.TokenPair("logout"))
            server.expectRequest("POST", "/Proxy%20Path/api/v1/auth/logout")
            assertEquals(3, server.requestCount)
        }
    }

    @Test
    fun phoneCodeStartsVerifiesAndMapsPasswordAndRejectionSteps() = runBlocking {
        MockWebServer().use { server ->
            saveServer(server)
            val repository = repository()
            val expiry = Instant.ofEpochMilli(QR_EXPIRY)

            server.enqueue(
                MockResponse(
                    code = 201,
                    body =
                        """{"flowId":"$FLOW_ID","expiresAt":"$expiry","passwordRequired":false}""",
                ),
            )
            assertEquals(
                AuthResult.Success(ModernPhoneSessionStart(FLOW_ID, QR_EXPIRY)),
                repository.startPhoneSession("+919876543210"),
            )
            server.expectTelegramRequest("start", """{"phoneNumber":"+919876543210"}""")

            server.enqueue(MockResponse(code = 401))
            assertEquals(
                ModernPhoneVerifyStep.CodeRejected,
                repository.verifyPhoneCodeStep(FLOW_ID, "00000"),
            )
            server.expectTelegramRequest("verify-code", """{"flowId":"$FLOW_ID","code":"00000"}""")

            server.enqueue(
                MockResponse(
                    code = 202,
                    body =
                        """{"flowId":"$FLOW_ID","expiresAt":"$expiry","passwordRequired":true}""",
                ),
            )
            assertEquals(
                ModernPhoneVerifyStep.PasswordRequired(FLOW_ID),
                repository.verifyPhoneCodeStep(FLOW_ID, "12345"),
            )
            server.expectTelegramRequest("verify-code", """{"flowId":"$FLOW_ID","code":"12345"}""")

            server.enqueue(MockResponse(body = TOKEN_PAIR))
            assertEquals(
                ModernPhoneVerifyStep.Completed(ROTATED_CREDENTIAL),
                repository.verifyPhoneCodeStep(FLOW_ID, "12345"),
            )
            server.expectTelegramRequest("verify-code", """{"flowId":"$FLOW_ID","code":"12345"}""")

            server.enqueue(MockResponse(code = 410))
            assertEquals(
                ModernPhoneVerifyStep.Expired,
                repository.verifyPhoneCodeStep(FLOW_ID, "12345"),
            )
            server.expectTelegramRequest("verify-code", """{"flowId":"$FLOW_ID","code":"12345"}""")
            assertEquals(5, server.requestCount)
        }
    }

    @Test
    fun startsAndPollsQrUntilCompletionWithFreshKeysAndRotatedUrl() = runTest {
        MockWebServer().use { server ->
            saveServer(server, Credential.ApiKey("stored"))
            val before = container.credentialStore.readSnapshot()
            val repository = repository()
            server.enqueue(qrResponse(code = 201))
            server.enqueue(qrResponse())
            server.enqueue(qrResponse(qrUrl = " "))
            server.enqueue(qrResponse(qrUrl = ROTATED_QR_URL))
            server.enqueue(MockResponse(body = TOKEN_PAIR))

            val result = repository.startQrSession()
            assertEquals(AuthResult.Success(QR_START), result)
            val start = (result as AuthResult.Success<ModernQrSessionStart>).value
            assertEquals(
                listOf(
                    QR_READY,
                    AuthQrEvent.QrReady(ROTATED_QR_URL),
                    AuthQrEvent.Completed(ROTATED_CREDENTIAL),
                ),
                repository.observeQrAuth(start).toList(),
            )
            val keys =
                listOf(server.expectTelegramRequest("qr/start")) +
                    List(4) { server.expectTelegramRequest("qr/poll", POLL_BODY) }
            assertEquals(5, keys.toSet().size)
            assertEquals(5, server.requestCount)
            assertEquals(before, container.credentialStore.readSnapshot())
        }
    }

    @Test
    fun startCanRequirePasswordWithoutIssuingAnyPolls() = runTest {
        MockWebServer().use { server ->
            saveServer(server)
            val repository = repository()
            server.enqueue(qrResponse(code = 201, state = "password_required", qrUrl = null))

            val result = repository.startQrSession()
            assertEquals(
                AuthResult.Success(QR_START.copy(qrUrl = null, stateRequiresPassword = true)),
                result,
            )
            val start = (result as AuthResult.Success<ModernQrSessionStart>).value
            assertEquals(
                listOf(AuthQrEvent.TwoFactorRequired(FLOW_ID)),
                repository.observeQrAuth(start).toList(),
            )
            server.expectTelegramRequest("qr/start")
            assertEquals(1, server.requestCount)
        }
    }

    @Test
    fun rejectsInvalidExpiredAndRedirectedQrStarts() = runTest {
        MockWebServer().use { server ->
            saveServer(server)
            val repository = repository()
            val cases =
                listOf(
                    qrResponse(code = 201, qrUrl = null) to AuthFailure.NetworkError,
                    qrResponse(code = 201, expiresAt = Instant.ofEpochMilli(NOW).toString()) to
                        AuthFailure.QrExpired,
                    qrResponse(code = 201, state = "future_state") to AuthFailure.NetworkError,
                    MockResponse(code = 410) to AuthFailure.QrExpired,
                    redirect() to AuthFailure.BlockedRedirect,
                )
            for ((response, failure) in cases) {
                server.enqueue(response)
                assertEquals(AuthResult.Failure(failure), repository.startQrSession())
                server.expectTelegramRequest("qr/start")
            }
            assertEquals(cases.size, server.requestCount)
        }
    }

    @Test
    fun stopsPollingForPasswordAndMapsVerificationAttemptsWithoutPersisting() = runTest {
        MockWebServer().use { server ->
            saveServer(server)
            val before = container.credentialStore.readSnapshot()
            val repository = repository()
            server.enqueue(qrResponse(state = "password_required", qrUrl = null))
            assertEquals(
                listOf(QR_READY, AuthQrEvent.TwoFactorRequired(FLOW_ID)),
                repository.observeQrAuth(QR_START).toList(),
            )
            val keys = mutableSetOf(server.expectTelegramRequest("qr/poll", POLL_BODY))
            assertEquals(
                AuthResult.Failure(AuthFailure.BlankInput),
                repository.verifyTwoFactorPassword(FLOW_ID, "  "),
            )
            val cases =
                listOf(
                    MockResponse(code = 401, body = PASSWORD_ERROR) to
                        AuthFailure.InvalidTwoFactorPassword,
                    MockResponse(code = 400, body = "not JSON") to
                        AuthFailure.InvalidTwoFactorPassword,
                    MockResponse(code = 422) to AuthFailure.InvalidTwoFactorPassword,
                    MockResponse(code = 403, body = PASSWORD_ERROR) to
                        AuthFailure.InvalidTwoFactorPassword,
                    MockResponse(code = 410) to AuthFailure.QrExpired,
                    redirect() to AuthFailure.BlockedRedirect,
                )
            for ((response, failure) in cases) {
                server.enqueue(response)
                assertEquals(
                    AuthResult.Failure(failure),
                    repository.verifyTwoFactorPassword(FLOW_ID, PASSWORD),
                )
                assertTrue(keys.add(server.expectTelegramRequest("verify-password", PASSWORD_BODY)))
                assertEquals(before, container.credentialStore.readSnapshot())
            }

            server.enqueue(MockResponse(body = TOKEN_PAIR))
            assertEquals(
                AuthResult.Success(ROTATED_CREDENTIAL),
                repository.verifyTwoFactorPassword(FLOW_ID, PASSWORD),
            )
            assertTrue(keys.add(server.expectTelegramRequest("verify-password", PASSWORD_BODY)))
            assertEquals(cases.size + 2, server.requestCount)
            assertEquals(before, container.credentialStore.readSnapshot())
        }
    }

    @Test
    fun qrPollingStopsOnServerExpiryAndTerminalResponseErrors() = runTest {
        MockWebServer().use { server ->
            saveServer(server)
            val repository = repository()
            val networkError = AuthQrEvent.Failed(AuthFailure.NetworkError)
            val cases =
                listOf(
                    MockResponse(code = 410) to QR_EXPIRED,
                    qrResponse(expiresAt = Instant.ofEpochMilli(NOW).toString()) to QR_EXPIRED,
                    redirect() to AuthQrEvent.Failed(AuthFailure.BlockedRedirect),
                    qrResponse(state = "future_state") to networkError,
                    MockResponse(body = "not a token pair") to networkError,
                    MockResponse(code = 204) to networkError,
                    MockResponse(code = 500) to networkError,
                )
            for ((response, failure) in cases) {
                server.enqueue(response)
                assertEquals(listOf(QR_READY, failure), repository.observeQrAuth(QR_START).toList())
                server.expectTelegramRequest("qr/poll", POLL_BODY)
            }
            assertEquals(cases.size, server.requestCount)
        }
    }

    @Test
    fun qrExpiryStopsBeforeARequestAndInterruptsBackoff() = runTest {
        MockWebServer().use { server ->
            saveServer(server)
            val repository = repository(clockMillis = { NOW + currentTime })
            assertEquals(
                listOf(QR_READY, QR_EXPIRED),
                repository.observeQrAuth(QR_START.copy(expiresAtEpochMs = NOW + 1)).toList(),
            )
            assertEquals(0, server.requestCount)
            assertEquals(1L, currentTime)

            server.enqueue(rateLimited("10"))
            assertEquals(
                listOf(QR_READY, QR_EXPIRED),
                repository.observeQrAuth(QR_START.copy(expiresAtEpochMs = NOW + 2_000)).toList(),
            )
            assertEquals(2_000L, currentTime)
            server.expectTelegramRequest("qr/poll", POLL_BODY)
            assertEquals(1, server.requestCount)
        }
    }

    @Test
    fun qrPollingClampsRetryAfterAndFailsAfterTwoConsecutiveRetries() = runTest {
        MockWebServer().use { server ->
            saveServer(server)
            val attempts = mutableListOf<Long>()
            val repository =
                ModernAuthRepository(
                    container::createAuthenticatedRetrofit,
                    container::createProbeRetrofit,
                    container.json,
                    container.dispatchers,
                    pollIntervalMs = 1L,
                    clockMillis = { NOW + currentTime },
                    idempotencyKeyProvider = {
                        attempts += currentTime
                        UUID.randomUUID().toString()
                    },
                )
            server.enqueue(rateLimited("120"))
            server.enqueue(rateLimited("0"))
            server.enqueue(rateLimited("2"))
            assertEquals(
                listOf(QR_READY, AuthQrEvent.Failed(AuthFailure.NetworkError)),
                repository.observeQrAuth(QR_START).toList(),
            )
            assertEquals(listOf(1L, 10_001L, 11_001L), attempts)
            val keys = List(3) { server.expectTelegramRequest("qr/poll", POLL_BODY) }
            assertEquals(3, keys.toSet().size)
            assertEquals(3, server.requestCount)
        }
    }

    @Test
    fun qrPollingDefaultsRetryAfterAndResetsRetryBudgetAfterPending() = runTest {
        MockWebServer().use { server ->
            saveServer(server)
            val repository = repository(clockMillis = { NOW + currentTime })
            server.enqueue(rateLimited())
            server.enqueue(rateLimited("invalid"))
            server.enqueue(qrResponse())
            server.enqueue(rateLimited("2"))
            server.enqueue(MockResponse(body = TOKEN_PAIR))

            assertEquals(
                listOf(
                    QR_READY,
                    AuthQrEvent.Completed(
                        ROTATED_CREDENTIAL.copy(expiresAtEpochMs = NOW + 72_002L),
                    ),
                ),
                repository.observeQrAuth(QR_START).toList(),
            )
            assertEquals(12_002L, currentTime)
            repeat(5) { server.expectTelegramRequest("qr/poll", POLL_BODY) }
            assertEquals(5, server.requestCount)
        }
    }

    @Test
    fun cancellingQrCollectorCancelsInFlightHttpCallWithoutEmittingFailure() = runBlocking {
        MockWebServer().use { server ->
            saveServer(server)
            val cancelled = CompletableDeferred<Unit>()
            val client =
                container.authenticatedOkHttpClient
                    .newBuilder()
                    .eventListener(
                        object : EventListener() {
                            override fun canceled(call: Call) {
                                cancelled.complete(Unit)
                            }
                        },
                    )
                    .build()
            val repository =
                repository(
                    createAuthenticatedRetrofit = {
                        container.createAuthenticatedRetrofit().newBuilder().client(client).build()
                    },
                )
            server.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.Stall).build())

            val events = mutableListOf<AuthQrEvent>()
            val collector = launch { repository.observeQrAuth(QR_START).toList(events) }
            try {
                withContext(Dispatchers.IO) { server.expectTelegramRequest("qr/poll", POLL_BODY) }
            } finally {
                collector.cancelAndJoin()
            }
            withTimeout(2_000) { cancelled.await() }
            assertEquals(listOf(QR_READY), events)
            assertEquals(1, server.requestCount)
        }
    }

    private suspend fun saveServer(server: MockWebServer, credential: Credential? = null) {
        server.start()
        val profile =
            ServerProfile(baseUrl = server.url("/Proxy%20Path").toString(), updatedAtEpochMs = 1)
        val session = container.sessionManager
        session.saveProfile(profile)
        if (credential != null) {
            assertTrue(
                session.saveCredential(
                    profile.profileId,
                    requireNotNull(session.requestSnapshot()).profileGeneration,
                    credential,
                ),
            )
        }
    }

    private fun repository(
        createAuthenticatedRetrofit: () -> Retrofit = container::createAuthenticatedRetrofit,
        createRefreshRetrofit: (String) -> Retrofit = container::createProbeRetrofit,
        clockMillis: () -> Long = { NOW },
    ) =
        ModernAuthRepository(
            createAuthenticatedRetrofit,
            createRefreshRetrofit,
            container.json,
            container.dispatchers,
            pollIntervalMs = 1L,
            clockMillis = clockMillis,
        )

    private fun MockWebServer.expectRequest(method: String, path: String): RecordedRequest {
        val request = requireNotNull(takeRequest(2, TimeUnit.SECONDS))
        assertEquals(method, request.method)
        assertEquals(path, request.target)
        return request
    }

    private fun redirect() =
        MockResponse.Builder().code(302).addHeader("Location", "/redirected").build()

    private fun qrResponse(
        code: Int = 202,
        state: String = "pending",
        qrUrl: String? = QR_URL,
        expiresAt: String = Instant.ofEpochMilli(QR_EXPIRY).toString(),
    ): MockResponse =
        MockResponse(
            code = code,
            body = buildJsonObject {
                    put("flowId", FLOW_ID)
                    put("expiresAt", expiresAt)
                    put("state", state)
                    if (qrUrl != null) put("qrUrl", qrUrl)
                }
                    .toString(),
        )

    private fun rateLimited(retryAfter: String? = null) =
        MockResponse.Builder()
            .code(429)
            .apply { if (retryAfter != null) addHeader("Retry-After", retryAfter) }
            .build()

    private fun MockWebServer.expectTelegramRequest(endpoint: String, body: String? = null): UUID {
        val request = expectRequest("POST", "/Proxy%20Path/api/v1/auth/telegram/$endpoint")
        assertNull(request.headers["Authorization"])
        assertNull(request.headers["X-Api-Key"])
        assertNull(request.headers["Cookie"])
        assertEquals(body.orEmpty(), request.body?.utf8().orEmpty())
        val key = UUID.fromString(requireNotNull(request.headers["Idempotency-Key"]))
        assertEquals(4, key.version())
        return key
    }

    private companion object {
        const val NOW = 1_000L
        const val USER_PROFILE =
            """{"userId":1,"premium":false,"role":"owner","capabilities":[],"createdAt":"2026-12-10T00:00:00Z","displayName":"Example User","username":"example"}"""
        const val TOKEN_PAIR =
            """{"accessToken":"rotated-access","refreshToken":"rotated-refresh","tokenType":"Bearer","expiresIn":60}"""
        val ROTATED_CREDENTIAL =
            Credential.TokenPair("rotated-access", "rotated-refresh", NOW + 60_000L)
        const val FLOW_ID = "00000000-0000-4000-8000-000000000001"
        const val QR_URL = "tg://login?token=first"
        const val ROTATED_QR_URL = "tg://login?token=second"
        const val PASSWORD = "  fixture password  "
        const val POLL_BODY = """{"flowId":"$FLOW_ID"}"""
        const val PASSWORD_BODY = """{"flowId":"$FLOW_ID","password":"$PASSWORD"}"""
        const val PASSWORD_ERROR =
            """{"error":{"code":"telegram_password_invalid","message":"Invalid password"}}"""
        const val QR_EXPIRY = NOW + 60_000L
        val QR_START = ModernQrSessionStart(FLOW_ID, QR_URL, false, QR_EXPIRY)
        val QR_READY = AuthQrEvent.QrReady(QR_URL)
        val QR_EXPIRED = AuthQrEvent.Failed(AuthFailure.QrExpired, isExpired = true)
    }
}
