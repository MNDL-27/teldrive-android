package io.github.mndl27.teldrive.feature.settings

import io.github.mndl27.teldrive.core.network.NetworkConfig.originKey
import io.github.mndl27.teldrive.core.network.interceptors.networkTestContainer
import io.github.mndl27.teldrive.core.session.SessionState
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.core.storage.ServerApiFamily
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.core.storage.ThemeMode
import io.github.mndl27.teldrive.core.storage.UserSettings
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

class SettingsViewModelTest {
    @get:Rule val temporary = TemporaryFolder()
    private val container by lazy { networkTestContainer(temporary) }
    private val session
        get() = container.sessionManager

    @Test
    fun themeMutationsDelegateToSettingsStore() = runBlocking {
        val profile = ServerProfile(baseUrl = "https://drive.example.com", updatedAtEpochMs = 1)
        val vm = signedIn(profile, Credential.ApiKey("key"))
        val initial = vm.awaitSettings { it == UserSettings() }
        assertEquals(UserSettings(), initial)

        vm.setThemeMode(ThemeMode.Dark)
        val dark = vm.awaitSettings { it.themeMode == ThemeMode.Dark }
        assertEquals(ThemeMode.Dark, dark.themeMode)

        vm.setDynamicColor(false)
        val updated = vm.awaitSettings { it == UserSettings(ThemeMode.Dark, dynamicColor = false) }
        assertEquals(UserSettings(ThemeMode.Dark, dynamicColor = false), updated)
        assertEquals(
            UserSettings(ThemeMode.Dark, dynamicColor = false),
            withTimeout(5_000) { container.settingsStore.settings.first() },
        )
    }

    @Test
    fun clearDownloadRecordsDelegatesToInjectedCallback() = runBlocking {
        var cleared = 0
        val profile = ServerProfile(baseUrl = "https://drive.example.com", updatedAtEpochMs = 1)
        val vm = signedIn(profile, Credential.ApiKey("key"), clearDownloadRecords = { cleared++ })
        vm.requestDialog(SettingsConfirmationDialog.ClearDownloadRecords)
        assertEquals(SettingsConfirmationDialog.ClearDownloadRecords, vm.uiState.value.activeDialog)
        vm.dismissDialog()
        assertNull(vm.uiState.value.activeDialog)
        assertEquals(0, cleared)

        vm.requestDialog(SettingsConfirmationDialog.ClearDownloadRecords)
        vm.confirmDialog()
        assertEquals(1, cleared)

        vm.clearDownloadRecords()
        assertEquals(2, cleared)
        assertNull(vm.uiState.value.activeDialog)
    }

    @Test
    fun signOutKeepsTheServerAndResetClearsItAfterConfirmation() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            var cancelled = 0
            val vm =
                signedIn(
                    profile,
                    Credential.TokenPair("bearer"),
                    cancelDownloads = { cancelled++ },
                )
            vm.requestDialog(SettingsConfirmationDialog.SignOut)
            assertEquals(SettingsConfirmationDialog.SignOut, vm.uiState.value.activeDialog)
            vm.dismissDialog()
            assertNull(vm.uiState.value.activeDialog)
            assertEquals(0, server.requestCount)

            server.enqueue(MockResponse(code = 503))
            vm.requestDialog(SettingsConfirmationDialog.SignOut)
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
            assertEquals(1, cancelled)

            val reset = signedIn(profile, Credential.ApiKey("key"))
            reset.requestDialog(SettingsConfirmationDialog.ResetServer)
            reset.confirmDialog()
            withTimeout(5_000) {
                session.sessionState.first { it == SessionState.NeedsServerSetup }
            }
            assertNull(session.requestSnapshot()?.credential)
            assertEquals(1, server.requestCount)
        }
    }

    @Test
    fun legacySignOutKeepsTheServerAfterBestEffortLogout() = runBlocking {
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
            server.enqueue(MockResponse(code = 503))
            vm.requestDialog(SettingsConfirmationDialog.SignOut)
            vm.confirmDialog()
            withTimeout(5_000) {
                session.sessionState.first { it is SessionState.NeedsAuth }
                vm.uiState.first { !it.isBusy }
            }
            assertEquals(SessionState.NeedsAuth(profile), session.sessionState.value)
        }
    }

    @Test
    fun verifySessionReportsActiveAccountAndInlineTransportFailure() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            val vm = signedIn(profile, Credential.ApiKey("key"))

            server.enqueue(
                MockResponse(
                    body =
                        """{"userId":1,"premium":false,"role":"owner","capabilities":[],""" +
                            """"createdAt":"2026-12-10T00:00:00Z",""" +
                            """"displayName":"Ada Lovelace","username":"ada"}""",
                ),
            )
            vm.verifySession()
            val active = withTimeout(5_000) { vm.uiState.first { it.feedback != null } }
            assertEquals(SettingsSessionFeedback.SessionActive("Ada Lovelace"), active.feedback)
            val okRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("/api/v1/me", okRequest.target)
            assertEquals("key", okRequest.headers["X-Api-Key"])

            server.enqueue(MockResponse(code = 503))
            vm.verifySession()
            val failed =
                withTimeout(5_000) {
                    vm.uiState.first { it.feedback == SettingsSessionFeedback.VerifyFailed }
                }
            assertEquals(SettingsSessionFeedback.VerifyFailed, failed.feedback)
            assertEquals(profile, session.requestSnapshot()?.profile)
        }
    }

    @Test
    fun legacyVerifySessionReportsAccountAndMovesToLoginOn401() = runBlocking {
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
            val active = withTimeout(5_000) { vm.uiState.first { it.feedback != null } }
            assertEquals(SettingsSessionFeedback.SessionActive("alex"), active.feedback)

            server.enqueue(MockResponse(code = 401))
            vm.verifySession()
            withTimeout(5_000) {
                assertEquals(
                    SessionState.NeedsAuth(profile, true),
                    session.sessionState.first { it is SessionState.NeedsAuth },
                )
            }
        }
    }

    private suspend fun signedIn(
        profile: ServerProfile,
        credential: Credential,
        clearDownloadRecords: () -> Unit = {},
        cancelDownloads: () -> Unit = {},
    ): SettingsViewModel {
        session.saveProfile(profile)
        assertTrue(
            session.saveCredential(
                profile.profileId,
                checkNotNull(session.requestSnapshot()).profileGeneration,
                credential,
            ),
        )
        withTimeout(5_000) { session.sessionState.first { it is SessionState.Authenticated } }
        return SettingsViewModel(
            profile,
            container.settingsStore,
            container.modernAuthRepository,
            container.legacyAuthRepository,
            session,
            testDispatchers(Dispatchers.Default),
            clearDownloadRecords,
            cancelDownloads,
        )
    }

    private suspend fun SettingsViewModel.awaitSettings(
        predicate: (UserSettings) -> Boolean,
    ): UserSettings = withTimeout(5_000) { settings.first(predicate) }
}
