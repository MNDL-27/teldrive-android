package io.github.mndl27.teldrive.feature.files

import io.github.mndl27.teldrive.core.network.NetworkConfig.originKey
import io.github.mndl27.teldrive.core.network.interceptors.networkTestContainer
import io.github.mndl27.teldrive.core.session.SessionState
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.core.storage.ServerApiFamily
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.core.storage.testDispatchers
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FilesPlaceholderViewModelTest {
    @get:Rule val temporary = TemporaryFolder()
    private val container by lazy { networkTestContainer(temporary) }
    private val session
        get() = container.sessionManager

    @Test
    fun legacyVerificationReportsTheAccountAndARevokedSessionReturnsToLogin() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile =
                ServerProfile(
                    baseUrl = server.url("/").toString(),
                    updatedAtEpochMs = 1,
                    apiFamily = ServerApiFamily.Legacy183,
                )
            val vm =
                signedIn(
                    profile,
                    Credential.LegacySessionCookie("session", server.url("/").originKey()),
                )
            server.enqueue(MockResponse(body = "{}"))
            server.enqueue(MockResponse(body = """{"name":"","userName":"alex"}"""))
            vm.verifySession()
            vm.verifySession()
            withTimeout(5_000) {
                assertEquals(
                    FilesSessionFeedback.Active("alex"),
                    vm.uiState.first { it.feedback != null }.feedback,
                )
            }
            assertEquals(
                "/api/files?page=1&limit=1",
                server.takeRequest(5, TimeUnit.SECONDS)?.target,
            )
            assertEquals("/api/auth/session", server.takeRequest(5, TimeUnit.SECONDS)?.target)
            assertEquals(2, server.requestCount)

            server.enqueue(MockResponse(code = 401))
            vm.verifySession()
            withTimeout(5_000) {
                assertEquals(
                    SessionState.NeedsAuth(profile, true),
                    session.sessionState.first { it is SessionState.NeedsAuth },
                )
            }
            assertEquals(3, server.requestCount)
        }
    }

    @Test
    fun modernVerificationUsesTheStoredKeyAndReportsTransportErrorsInline() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            val vm = signedIn(profile, Credential.ApiKey("key"))
            server.enqueue(MockResponse(code = 503))
            vm.verifySession()
            val state = withTimeout(5_000) { vm.uiState.first { it.feedback != null } }
            assertEquals(FilesSessionFeedback.VerifyFailed, state.feedback)
            val request = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("/api/v1/me", request.target)
            assertEquals("key", request.headers["X-Api-Key"])
            assertEquals(profile, session.requestSnapshot()?.profile)
        }
    }

    @Test
    fun signOutKeepsTheServerAndResetClearsItAfterConfirmation() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            val vm = signedIn(profile, Credential.TokenPair("bearer"))
            vm.requestDialog(FilesConfirmationDialog.SignOut)
            assertEquals(FilesConfirmationDialog.SignOut, vm.uiState.value.activeDialog)
            vm.dismissDialog()
            assertNull(vm.uiState.value.activeDialog)
            assertEquals(0, server.requestCount)

            server.enqueue(MockResponse(code = 503))
            vm.requestDialog(FilesConfirmationDialog.SignOut)
            vm.confirmDialog()
            withTimeout(5_000) {
                assertEquals(
                    SessionState.NeedsAuth(profile),
                    session.sessionState.first { it is SessionState.NeedsAuth },
                )
                vm.uiState.first { !it.isBusy }
            }
            val logout = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("/api/v1/auth/logout", logout.target)
            assertEquals("Bearer bearer", logout.headers["Authorization"])

            val reset = signedIn(profile, Credential.ApiKey("key"))
            reset.requestDialog(FilesConfirmationDialog.ResetServer)
            reset.confirmDialog()
            withTimeout(5_000) {
                session.sessionState.first { it == SessionState.NeedsServerSetup }
            }
            assertNull(session.requestSnapshot()?.credential)
            assertEquals(1, server.requestCount)
        }
    }

    private suspend fun signedIn(
        profile: ServerProfile,
        credential: Credential,
    ): FilesPlaceholderViewModel {
        session.saveProfile(profile)
        assertTrue(
            session.saveCredential(
                profile.profileId,
                checkNotNull(session.requestSnapshot()).profileGeneration,
                credential,
            ),
        )
        withTimeout(5_000) { session.sessionState.first { it is SessionState.Authenticated } }
        return FilesPlaceholderViewModel(
            profile,
            container.modernAuthRepository,
            container.legacyAuthRepository,
            session,
            testDispatchers(Dispatchers.Default),
        )
    }
}
