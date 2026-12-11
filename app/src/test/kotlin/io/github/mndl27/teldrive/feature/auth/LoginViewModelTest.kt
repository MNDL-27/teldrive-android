package io.github.mndl27.teldrive.feature.auth

import androidx.lifecycle.viewModelScope
import io.github.mndl27.teldrive.core.network.interceptors.networkTestContainer
import io.github.mndl27.teldrive.core.session.SessionState
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.core.storage.ServerApiFamily
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.core.storage.testDispatchers
import io.github.mndl27.teldrive.data.model.AuthFailure
import io.github.mndl27.teldrive.data.model.PersonalCredentialType
import io.github.mndl27.teldrive.data.repository.ModernAuthRepository
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LoginViewModelTest {
    @get:Rule val temporary = TemporaryFolder()
    private val container by lazy { networkTestContainer(temporary) }
    private val manager
        get() = container.sessionManager

    @Test
    fun modernQrStartsOnlyOnTapAndPersistsTheTokenPairAfterPendingApproval() = runBlocking {
        MockWebServer().use { server ->
            val profile = saveProfile(server)
            val vm = viewModel(profile, expired = true)
            assertEquals(QrLoginUiState.Idle, vm.uiState.value.qrState)
            assertTrue(vm.uiState.value.showSessionExpiredNotice)
            assertEquals(0, server.requestCount)
            assertNull(manager.requestSnapshot()?.credential)

            vm.startQrSignIn()
            assertEquals(QrLoginUiState.Connecting, vm.uiState.value.qrState)
            server.enqueue(qrResponse(201))
            server.enqueue(qrResponse(202))
            server.enqueue(MockResponse(body = TOKEN_PAIR))
            val qr = vm.awaitQr<QrLoginUiState.QrReady>()
            assertEquals("tg://login?token=first", qr.qrUrl)
            assertTrue(qr.matrix.size >= 21)
            assertTrue(vm.uiState.value.showSessionExpiredNotice)
            val signedIn = authenticated()
            val credential = signedIn.credential as Credential.TokenPair
            assertEquals("new-access", credential.accessToken)
            assertEquals("new-refresh", credential.refreshToken)
            assertEquals(credential, container.credentialStore.readSnapshot().credential)
            server.expect("/api/v1/auth/telegram/qr/start")
            server.expect("/api/v1/auth/telegram/qr/poll")
            server.expect("/api/v1/auth/telegram/qr/poll")
            assertEquals(3, server.requestCount)
        }
    }

    @Test
    fun rejectedModernKeyStaysEditableAndJwtUsesTheSelectedHeader() = runBlocking {
        MockWebServer().use { server ->
            val vm = viewModel(saveProfile(server), pollIntervalMs = 60_000)
            server.enqueue(qrResponse(201))
            vm.startQrSignIn()
            vm.awaitQr<QrLoginUiState.QrReady>()
            server.expect("/api/v1/auth/telegram/qr/start")
            vm.selectTab(LoginTab.KeyOrToken)
            assertEquals(QrLoginUiState.Idle, vm.uiState.value.qrState)

            vm.submitPersonalCredential()
            assertEquals(AuthFailure.BlankInput, vm.uiState.value.personalState.inlineError)
            assertEquals(1, server.requestCount)
            vm.onPersonalSecretChanged("fixture.key")
            server.enqueue(MockResponse(code = 401))
            vm.submitPersonalCredential()
            vm.submitPersonalCredential()
            val rejected =
                withTimeout(5_000) {
                    vm.uiState.first {
                        it.personalState.inlineError == AuthFailure.InvalidCredential
                    }
                }
            assertEquals("fixture.key", rejected.personalState.secret)
            assertEquals("fixture.key", server.expect("/api/v1/me").headers["X-Api-Key"])
            assertNull(container.credentialStore.readSnapshot().credential)

            vm.selectPersonalType(PersonalCredentialType.BearerJwt)
            assertNull(vm.uiState.value.personalState.inlineError)
            vm.onPersonalSecretChanged(" bearer.token ")
            server.enqueue(MockResponse(body = USER_PROFILE))
            vm.submitPersonalCredential()
            assertEquals(Credential.TokenPair("bearer.token"), authenticated().credential)
            val jwt = server.expect("/api/v1/me")
            assertEquals("Bearer bearer.token", jwt.headers["Authorization"])
            assertNull(jwt.headers["X-Api-Key"])
            assertEquals(3, server.requestCount)
        }
    }

    @Test
    fun legacyKeepsOneSocketThroughQrRotationAndCorrectedTwoFactorPassword() = runBlocking {
        MockWebServer().use { server ->
            val vm = viewModel(saveProfile(server, ServerApiFamily.Legacy183))
            vm.selectTab(LoginTab.KeyOrToken)
            assertEquals(LoginTab.Telegram, vm.uiState.value.selectedTab)
            assertEquals(0, server.requestCount)

            val opened = CompletableDeferred<WebSocket>()
            server.upgrade { socket, text ->
                when {
                    text.contains("\"authType\":\"qr\"") -> {
                        socket.send(legacyQr("first"))
                        opened.complete(socket)
                    }
                    text.contains("\"password\":\"wrong\"") ->
                        socket.send("""{"type":"error","message":"PASSWORD_HASH_INVALID"}""")
                    else -> socket.send(LEGACY_SUCCESS)
                }
            }
            server.enqueue(
                MockResponse.Builder()
                    .code(204)
                    .addHeader("Set-Cookie", "access_token=session; Path=/")
                    .build(),
            )
            vm.startQrSignIn()
            val first = vm.awaitQr<QrLoginUiState.QrReady>()
            vm.onOpenInTelegramFailed()
            vm.onLoginLinkCopied(first.qrUrl)
            assertTrue((vm.uiState.value.qrState as QrLoginUiState.QrReady).linkCopied)
            val socket = withTimeout(5_000) { opened.await() }
            socket.send(legacyQr("second"))
            val rotated = vm.awaitQr<QrLoginUiState.QrReady> { it.qrUrl.endsWith("second") }
            assertTrue(rotated.missingTelegramClient)
            assertFalse(rotated.linkCopied)

            socket.send("""{"type":"auth","message":"2FA required"}""")
            vm.awaitQr<QrLoginUiState.TwoFactor>()
            vm.submitTwoFactorPassword()
            assertEquals(
                AuthFailure.BlankInput,
                (vm.uiState.value.qrState as QrLoginUiState.TwoFactor).inlineError,
            )
            vm.onTwoFactorPasswordChanged("wrong")
            vm.toggleTwoFactorPasswordVisibility()
            vm.submitTwoFactorPassword()
            val rejected =
                vm.awaitQr<QrLoginUiState.TwoFactor> {
                    it.inlineError == AuthFailure.InvalidTwoFactorPassword
                }
            assertTrue(rejected.isPasswordVisible)
            assertEquals("wrong", rejected.password)
            vm.onTwoFactorPasswordChanged(" right ")
            vm.submitTwoFactorPassword()
            assertTrue(authenticated().credential is Credential.LegacySessionCookie)
            assertEquals(
                "session",
                (container.credentialStore.readSnapshot().credential
                        as Credential.LegacySessionCookie)
                    .accessToken,
            )
            server.expect("/api/auth/ws")
            server.expect("/api/auth/login")
            assertEquals(2, server.requestCount)
        }
    }

    @Test
    fun modernExpiryShowsTheCorrectStageAndNeverStartsAnotherQrAutomatically() = runBlocking {
        MockWebServer().use { server ->
            val vm = viewModel(saveProfile(server), pollIntervalMs = 100)
            server.enqueue(MockResponse(code = 410))
            vm.startQrSignIn()
            val starting = vm.awaitQr<QrLoginUiState.Failed>()
            assertTrue(starting.isExpired)
            assertEquals(QrFailureStage.Starting, starting.stage)
            assertEquals(1, server.requestCount)
            server.enqueue(qrResponse(201))
            server.enqueue(qrResponse(202, "password_required"))
            server.enqueue(MockResponse(code = 410))
            vm.startQrSignIn()
            vm.awaitQr<QrLoginUiState.TwoFactor>()
            vm.onTwoFactorPasswordChanged("password")
            vm.submitTwoFactorPassword()
            val expired = vm.awaitQr<QrLoginUiState.Failed>()
            assertTrue(expired.isExpired)
            assertEquals(QrFailureStage.TwoFactor, expired.stage)
            vm.cancelQrSignIn()
            assertEquals(QrLoginUiState.Idle, vm.uiState.value.qrState)
            assertEquals(4, server.requestCount)
        }
    }

    @Test
    fun changingServersAndClearingTheViewModelCloseTheLegacySocket() = runBlocking {
        MockWebServer().use { server ->
            val vm = viewModel(saveProfile(server, ServerApiFamily.Legacy183), expired = true)
            repeat(2) { attempt ->
                val closed = CompletableDeferred<Unit>()
                server.upgrade(onClosing = { closed.complete(Unit) }) { socket, _ ->
                    socket.send(legacyQr("token"))
                }
                vm.startQrSignIn()
                vm.awaitQr<QrLoginUiState.QrReady>()
                if (attempt == 0) {
                    vm.leaveForServerSetup()
                    assertFalse(vm.uiState.value.showSessionExpiredNotice)
                    assertEquals(QrLoginUiState.Idle, vm.uiState.value.qrState)
                } else vm.viewModelScope.cancel()
                withTimeout(5_000) { closed.await() }
            }
            assertEquals(2, server.requestCount)
            assertNull(manager.requestSnapshot()?.credential)
        }
    }

    @Test
    fun signInAttemptsKeepTheProcessAwakeUntilTheyEnd() = runBlocking {
        MockWebServer().use { server ->
            val awake = mutableListOf<Boolean>()
            val vm =
                viewModel(
                    saveProfile(server, ServerApiFamily.Legacy183),
                    keepAwake = { awake.add(it) },
                )
            server.upgrade { socket, _ -> socket.send(legacyQr("token")) }
            vm.startQrSignIn()
            vm.awaitQr<QrLoginUiState.QrReady>()
            assertTrue(awake.last())
            vm.cancelQrSignIn()
            assertFalse(awake.last())

            vm.selectTab(LoginTab.PhoneCode)
            server.upgrade { socket, text ->
                if (text.contains("\"message\":\"sendcode\"")) {
                    socket.send("""{"type":"auth","payload":{"phoneCodeHash":"hash-1"}}""")
                }
            }
            vm.onPhoneNumberChanged("+919876543210")
            vm.submitPhoneNumber()
            vm.awaitPhone<PhoneLoginUiState.EnterCode>()
            assertTrue(awake.last())
            vm.useDifferentPhoneNumber()
            assertFalse(awake.last())
        }
    }

    @Test
    fun legacyPhoneCodeSignInWorksOnTheSameDeviceAsTelegram() = runBlocking {
        MockWebServer().use { server ->
            val vm = viewModel(saveProfile(server, ServerApiFamily.Legacy183))
            vm.selectTab(LoginTab.PhoneCode)
            assertEquals(LoginTab.PhoneCode, vm.uiState.value.selectedTab)

            vm.onPhoneNumberChanged("98765")
            vm.submitPhoneNumber()
            assertEquals(
                AuthFailure.InvalidCredential,
                (vm.uiState.value.phoneState as PhoneLoginUiState.EnterPhone).inlineError,
            )
            assertEquals(0, server.requestCount)

            server.upgrade { socket, text ->
                when {
                    text.contains("\"message\":\"sendcode\"") ->
                        socket.send("""{"type":"auth","payload":{"phoneCodeHash":"hash-1"}}""")
                    text.contains("\"phoneCode\":\"00000\"") ->
                        socket.send("""{"type":"auth","message":"PHONE_CODE_INVALID"}""")
                    text.contains("\"phoneCode\":\"12345\"") ->
                        socket.send("""{"type":"auth","message":"2FA required"}""")
                    text.contains("\"authType\":\"2fa\"") -> socket.send(LEGACY_SUCCESS)
                    else -> socket.send("""{"type":"error","message":"unexpected command"}""")
                }
            }
            server.enqueue(
                MockResponse.Builder()
                    .code(204)
                    .addHeader("Set-Cookie", "access_token=session; Path=/")
                    .build(),
            )
            vm.onPhoneNumberChanged("+91 98765-43210")
            vm.submitPhoneNumber()
            val codeStep = vm.awaitPhone<PhoneLoginUiState.EnterCode>()
            assertEquals("+919876543210", codeStep.phoneNumber)
            assertEquals("hash-1", codeStep.phoneCodeHash)

            vm.onPhoneCodeChanged("00000")
            vm.submitPhoneCode()
            val rejected =
                vm.awaitPhone<PhoneLoginUiState.EnterCode> {
                    it.inlineError == AuthFailure.InvalidCredential
                }
            assertEquals("", rejected.code)

            vm.onPhoneCodeChanged("12345")
            vm.submitPhoneCode()
            vm.awaitPhone<PhoneLoginUiState.PasswordRequired>()
            vm.onPhonePasswordChanged("right")
            vm.submitPhonePassword()
            assertTrue(authenticated().credential is Credential.LegacySessionCookie)
            assertEquals(
                "session",
                (container.credentialStore.readSnapshot().credential
                        as Credential.LegacySessionCookie)
                    .accessToken,
            )
            server.expect("/api/auth/ws")
            server.expect("/api/auth/login")
            assertEquals(2, server.requestCount)
        }
    }

    @Test
    fun onlyTelegramLoginLinksCanBecomeQrCodesOrExternalActions() {
        assertTrue(isTelegramLoginUrl("tg://login?token=abc-_123"))
        assertFalse(isTelegramLoginUrl("https://login?token=abc"))
        assertFalse(isTelegramLoginUrl("tg://resolve?domain=example"))
        assertFalse(isTelegramLoginUrl("tg://login?token="))
        assertFalse(isTelegramLoginUrl("tg://login?other=abc"))
        assertTrue(isValidPhoneNumber(normalizePhoneNumber("+91 98765-43210")))
        assertFalse(isValidPhoneNumber(normalizePhoneNumber("9876543210")))
        assertFalse(isValidPhoneNumber(normalizePhoneNumber("+012345678")))
    }

    private suspend fun saveProfile(
        server: MockWebServer,
        family: ServerApiFamily = ServerApiFamily.Modern,
    ): ServerProfile {
        server.start()
        val profile =
            ServerProfile(
                baseUrl = server.url("/").toString(),
                updatedAtEpochMs = 1,
                apiFamily = family,
            )
        manager.saveProfile(profile)
        return profile
    }

    private fun viewModel(
        profile: ServerProfile,
        expired: Boolean = false,
        pollIntervalMs: Long = 1_000,
        keepAwake: (Boolean) -> Unit = {},
    ) =
        LoginViewModel(
            profile,
            expired,
            ModernAuthRepository(
                container::createAuthenticatedRetrofit,
                container::createProbeRetrofit,
                container.json,
                container.dispatchers,
                pollIntervalMs = pollIntervalMs,
            ),
            container.legacyAuthRepository,
            manager,
            testDispatchers(Dispatchers.Default),
            keepAwake = keepAwake,
        )

    private suspend fun authenticated() =
        withTimeout(5_000) {
            manager.sessionState.first { it is SessionState.Authenticated }
                as SessionState.Authenticated
        }

    private suspend inline fun <reified T : QrLoginUiState> LoginViewModel.awaitQr(
        crossinline predicate: (T) -> Boolean = { true },
    ): T =
        withTimeout(5_000) {
            uiState.first { it.qrState is T && predicate(it.qrState) }.qrState as T
        }

    private suspend inline fun <reified T : PhoneLoginUiState> LoginViewModel.awaitPhone(
        crossinline predicate: (T) -> Boolean = { true },
    ): T =
        withTimeout(5_000) {
            uiState.first { it.phoneState is T && predicate(it.phoneState) }.phoneState as T
        }

    private fun MockWebServer.expect(path: String): RecordedRequest =
        checkNotNull(takeRequest(5, TimeUnit.SECONDS)).also { assertEquals(path, it.target) }

    private fun MockWebServer.upgrade(
        onClosing: () -> Unit = {},
        receiveCommand: (WebSocket, String) -> Unit,
    ) {
        enqueue(
            MockResponse.Builder()
                .webSocketUpgrade(
                    object : WebSocketListener() {
                        override fun onMessage(webSocket: WebSocket, text: String) =
                            receiveCommand(webSocket, text)

                        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                            webSocket.close(1000, null)
                            onClosing()
                        }
                    },
                )
                .build(),
        )
    }

    private fun qrResponse(code: Int, state: String = "pending"): MockResponse {
        val expiry = Instant.now().plusSeconds(120)
        return MockResponse(
            code = code,
            body =
                """{"flowId":"$FLOW_ID","expiresAt":"$expiry","state":"$state","qrUrl":"tg://login?token=first"}""",
        )
    }

    private fun legacyQr(token: String) =
        """{"type":"auth","payload":{"token":"tg://login?token=$token"}}"""

    private companion object {
        const val FLOW_ID = "00000000-0000-4000-8000-000000000001"
        const val TOKEN_PAIR =
            """{"accessToken":"new-access","refreshToken":"new-refresh","tokenType":"Bearer","expiresIn":3600}"""
        const val USER_PROFILE =
            """{"userId":1,"premium":false,"role":"owner","capabilities":[],"createdAt":"2026-12-10T00:00:00Z"}"""
        const val LEGACY_SUCCESS =
            """{"type":"auth","message":"success","payload":{"name":"A","userName":"a","userId":1,"isPremium":false,"hash":"","expires":"0001-01-01T00:00:00Z","session":"fixture"}}"""
    }
}
