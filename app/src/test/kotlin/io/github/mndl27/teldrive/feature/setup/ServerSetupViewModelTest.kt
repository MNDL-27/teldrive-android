package io.github.mndl27.teldrive.feature.setup

import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import io.github.mndl27.teldrive.core.network.UrlValidationError
import io.github.mndl27.teldrive.core.session.SessionState
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.core.storage.TestAeadProvider
import io.github.mndl27.teldrive.data.repository.ProbeError
import io.github.mndl27.teldrive.data.repository.ServerHealthRepository
import io.github.mndl27.teldrive.di.DefaultAppContainer
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ServerSetupViewModelTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun enablesConnectOnlyForNonblankInputAndShowsValidationAndLivePreview() {
        val container = container()
        val model = model(container)
        assertFalse(model.uiState.value.isConnectEnabled)
        model.submit()
        assertEquals(
            SetupInlineError.Validation(UrlValidationError.Blank),
            model.uiState.value.inlineError,
        )
        model.onRawUrlChanged(" NAS/proxy/api/ ")
        assertTrue(model.uiState.value.isConnectEnabled)
        assertEquals("http://nas/proxy", model.uiState.value.normalizedPreview)
        model.onRawUrlChanged("https://drive.example.com/api/health/live")
        assertNull(model.uiState.value.normalizedPreview)
        model.submit()
        assertEquals(
            SetupInlineError.Validation(UrlValidationError.DeepApiPath),
            model.uiState.value.inlineError,
        )
        val edit = model(container, "https://drive.example.com", isEdit = true)
        assertTrue(edit.uiState.value.isEdit)
        assertEquals("https://drive.example.com", edit.uiState.value.rawInput)
    }

    @Test
    fun publicHttpConsentPrecedesNetworkAndSuccessfulSavePrecedesNavigation() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val container = container()
            val repository =
                ServerHealthRepository(
                    { container.createProbeRetrofit(server.url("/api/").toString()) },
                    container.dispatchers,
                )
            val model = model(container, "http://drive.example.com", repository = repository)
            model.submit()
            model.submit()
            assertTrue(
                model.uiState.value.pendingDecision is PendingDecision.PublicCleartextConsent,
            )
            assertEquals(0, server.requestCount)
            server.enqueue(healthOk)
            model.confirmDecision()
            assertEquals(
                SetupNavigationEvent.FirstSetupSaved,
                withTimeout(3000) { model.navigationEvents.first() },
            )
            val profile = requireNotNull(container.sessionManager.requestSnapshot()?.profile)
            assertEquals("http://drive.example.com", profile.baseUrl)
            assertEquals("2.0.14", profile.lastVerifiedVersion)
            assertTrue(profile.allowCleartext)
            assertEquals(1, server.requestCount)
        }
    }

    @Test
    fun combinesWarningsAndSavesOnlyAfterConfirmation() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val container = container()
            val model = model(container, server.url("/").toString(), isEdit = true)
            server.enqueue(MockResponse(body = """{"status":"degraded","version":"dev"}"""))
            model.submit()
            val warning =
                withTimeout(3000) { model.uiState.first { it.pendingDecision != null } }
                    .pendingDecision as PendingDecision.CompatibilityWarning
            assertTrue(warning.isDegraded)
            assertTrue(warning.isUnknownVersion)
            assertNull(container.sessionManager.requestSnapshot()?.profile)
            model.confirmDecision()
            assertEquals(
                SetupNavigationEvent.EditSaved,
                withTimeout(3000) { model.navigationEvents.first() },
            )
            assertEquals(
                "dev",
                container.sessionManager.requestSnapshot()?.profile?.lastVerifiedVersion,
            )
            assertFalse(
                requireNotNull(container.sessionManager.requestSnapshot()?.profile).allowCleartext,
            )
        }
    }

    @Test
    fun cancellationAndInputEditsKeepOldProbesFromSaving() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val container = container()
            val raw = server.url("/").toString()
            val model = model(container, raw)
            val delayed =
                MockResponse.Builder()
                    .body("""{"status":"ok","version":"2.0.14"}""")
                    .bodyDelay(10, TimeUnit.SECONDS)
                    .build()
            server.enqueue(delayed)
            model.submit()
            model.submit()
            assertNotNull(server.takeRequest(2, TimeUnit.SECONDS))
            model.cancelProbe()
            assertEquals(raw, model.uiState.value.rawInput)
            assertFalse(model.uiState.value.isProbing)
            assertNull(model.uiState.value.inlineError)

            server.enqueue(delayed)
            model.submit()
            assertNotNull(server.takeRequest(2, TimeUnit.SECONDS))
            model.onRawUrlChanged("new.example.com")
            assertEquals("https://new.example.com", model.uiState.value.normalizedPreview)
            assertFalse(model.uiState.value.isProbing)
            assertNull(model.uiState.value.pendingDecision)
            assertEquals(2, server.requestCount)
            val state =
                withTimeout(3000) {
                    container.sessionManager.sessionState.first { it != SessionState.Loading }
                }
            assertEquals(SessionState.NeedsServerSetup, state)
        }
    }

    @Test
    fun redirectRequiresExplicitActionAndIncompatibleVersionBlocksSaving() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val container = container()
            val target = server.url("/new/api/health/live").newBuilder().scheme("https").build()
            val repository =
                ServerHealthRepository(
                    { endpoint ->
                        val path = if ("/new/" in endpoint) "/new/api/" else "/api/"
                        container.createProbeRetrofit(server.url(path).toString())
                    },
                    container.dispatchers,
                )
            val model = model(container, server.url("/").toString(), repository = repository)
            server.enqueue(
                MockResponse.Builder().code(302).addHeader("Location", target.toString()).build(),
            )
            model.submit()
            val redirect =
                withTimeout(3000) { model.uiState.first { it.pendingDecision != null } }
                    .pendingDecision as PendingDecision.RedirectPrompt
            assertEquals(target.toString().removeSuffix("/api/health/live"), redirect.suggestedUrl)
            assertEquals(1, server.requestCount)
            server.enqueue(MockResponse(body = """{"status":"ok","version":"2.0.13"}"""))
            model.confirmDecision()
            val rejected = withTimeout(3000) { model.uiState.first { it.inlineError != null } }
            assertEquals(redirect.suggestedUrl, rejected.rawInput)
            assertEquals(
                SetupInlineError.Probe(ProbeError.IncompatibleVersion("2.0.13", "2.0.14")),
                rejected.inlineError,
            )
            assertNull(rejected.pendingDecision)
            assertNull(container.sessionManager.requestSnapshot()?.profile)
        }
    }

    @Test
    fun saveFailureReturnsToEditableSetupWithoutNavigation() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val container = container()
            val old = ServerProfile(baseUrl = "https://old.example.com", updatedAtEpochMs = 1)
            container.sessionManager.saveProfile(old)
            assertTrue(File(temporary.root, "profiles.pb.tmp").mkdir())
            val model = model(container, server.url("/").toString(), isEdit = true)
            server.enqueue(healthOk)
            model.submit()
            val state = withTimeout(3000) { model.uiState.first { it.inlineError != null } }
            assertEquals(SetupInlineError.ProfileSaveFailure, state.inlineError)
            assertTrue(state.isConnectEnabled)
            assertEquals(old, container.sessionManager.requestSnapshot()?.profile)
        }
    }

    private fun model(
        container: DefaultAppContainer,
        initial: String = "",
        isEdit: Boolean = false,
        repository: ServerHealthRepository = container.serverHealthRepository,
    ) =
        ServerSetupViewModel(
            initial,
            isEdit,
            repository,
            container.sessionManager,
            container.dispatchers,
        )

    private fun container() =
        DefaultAppContainer(
            dispatchers =
                object : DispatcherProvider {
                    override val io = Dispatchers.IO
                    override val default = Dispatchers.Default
                    override val main = Dispatchers.Unconfined
                },
            debug = false,
            storageDirProvider = { temporary.root },
            aeadProvider = TestAeadProvider(),
        )

    private companion object {
        val healthOk = MockResponse(body = """{"status":"ok","version":"2.0.14"}""")
    }
}
