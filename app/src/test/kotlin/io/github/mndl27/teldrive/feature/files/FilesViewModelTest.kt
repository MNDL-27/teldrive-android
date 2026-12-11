package io.github.mndl27.teldrive.feature.files

import io.github.mndl27.teldrive.core.network.NetworkConfig.originKey
import io.github.mndl27.teldrive.core.network.interceptors.networkTestContainer
import io.github.mndl27.teldrive.core.session.SessionState
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.core.storage.DownloadedFile
import io.github.mndl27.teldrive.core.storage.DownloadsWriter
import io.github.mndl27.teldrive.core.storage.ServerApiFamily
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.core.storage.testDispatchers
import io.github.mndl27.teldrive.data.model.AuthFailure
import io.github.mndl27.teldrive.data.model.DriveEntry
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FilesViewModelTest {
    @get:Rule val temporary = TemporaryFolder()
    private val container by lazy { networkTestContainer(temporary) }
    private val session
        get() = container.sessionManager

    // ── Migrated placeholder session-control tests ─────────────────────────────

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

    // ── Browsing ───────────────────────────────────────────────────────────────

    @Test
    fun modernBrowsingStacksFoldersPaginatesWithoutDuplicatesAndRefreshes() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            val vm = signedIn(profile, Credential.ApiKey("key"))

            server.enqueue(MockResponse(body = PAGE1_BODY))
            vm.start()
            val root = vm.awaitState {
                it.entries.map { e -> e.id } == listOf("folder-1", "file-1", "file-2")
            }
            assertEquals(1, root.breadcrumbs.size)
            assertEquals(false, root.endReached)

            server.enqueue(MockResponse(body = PAGE2_BODY))
            vm.loadMore()
            vm.loadMore()
            val paged = vm.awaitState {
                it.entries.map { e -> e.id } == listOf("folder-1", "file-1", "file-2", "file-3") &&
                    it.endReached
            }
            assertEquals(4, paged.entries.size)
            assertEquals(2, server.requestCount)

            val folder = paged.entries.first { it.id == "folder-1" }
            server.enqueue(MockResponse(body = FOLDER_BODY))
            vm.openFolder(folder)
            val nested = vm.awaitState {
                it.breadcrumbs.size == 2 && it.entries.map { e -> e.id } == listOf("child-1")
            }
            assertEquals("Docs", nested.breadcrumbs[1].name)

            server.enqueue(MockResponse(body = PAGE1_BODY))
            vm.goBack()
            vm.awaitState { it.breadcrumbs.size == 1 && it.entries.size == 3 }

            server.enqueue(MockResponse(body = REFRESH_BODY))
            vm.refresh()
            val refreshed = vm.awaitState { it.entries.map { e -> e.id } == listOf("file-9") }
            assertEquals("fresh.txt", refreshed.entries[0].name)
        }
    }

    @Test
    fun firstPageFailureIsRecoverableViaRetry() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            val vm = signedIn(profile, Credential.ApiKey("key"))

            server.enqueue(MockResponse(code = 500))
            vm.start()
            val failed = vm.awaitState { it.loadFailure == AuthFailure.NetworkError }
            assertTrue(failed.entries.isEmpty())

            server.enqueue(MockResponse(body = PAGE1_BODY))
            vm.retry()
            val retried = vm.awaitState { it.entries.size == 3 && it.loadFailure == null }
            assertEquals(3, retried.entries.size)
        }
    }

    @Test
    fun legacyBrowsingListsRootViaPathParameter() = runBlocking {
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
            server.enqueue(MockResponse(body = LEGACY_PAGE_BODY))
            vm.start()
            val state = vm.awaitState { it.entries.size == 2 }
            assertEquals(listOf("folder-1", "file-2"), state.entries.map { it.id })
            val request = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("/", request.url.queryParameter("path"))
            assertEquals("access_token=session", request.headers["Cookie"])
        }
    }

    // ── Downloads ──────────────────────────────────────────────────────────────

    @Test
    fun downloadRunsProgressesCompletesOnceAndIgnoresConcurrentSecondDownload() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            val stream = BlockingOutputStream()
            val writer = CapturingWriter(stream)
            var factoryCalls = 0
            val vm =
                signedIn(
                    profile,
                    Credential.ApiKey("key"),
                    writerFactory = {
                        factoryCalls++
                        writer
                    },
                )
            server.enqueue(MockResponse(body = SMALL_PAGE_BODY))
            vm.start()
            val started = vm.awaitState { it.entries.size == 1 }
            val fileEntry = started.entries[0]

            server.enqueue(MockResponse(body = "downloaded-bytes"))
            vm.download(fileEntry)
            assertTrue(
                withContext(Dispatchers.Default) { stream.entered.await(5, TimeUnit.SECONDS) },
            )
            val running = vm.awaitState { it.download is DownloadUiState.Running }
            assertEquals("file-1", running.download?.entryId)

            vm.download(fileEntry)
            assertEquals(1, factoryCalls)

            stream.release.countDown()
            val completed = vm.awaitState { it.download is DownloadUiState.Completed }
            assertEquals(
                DownloadedFile("content://fake/1", "hello.txt"),
                (completed.download as DownloadUiState.Completed).file,
            )
            assertEquals("downloaded-bytes", stream.captured.toString())
            assertEquals(1, writer.commitCount)
            assertEquals(0, writer.abortCount)
        }
    }

    @Test
    fun cancelDownloadAbortsAndClearsState() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            val stream = BlockingOutputStream()
            val writer = CapturingWriter(stream)
            val vm = signedIn(profile, Credential.ApiKey("key"), writerFactory = { writer })
            server.enqueue(MockResponse(body = SMALL_PAGE_BODY))
            vm.start()
            val fileEntry = vm.awaitState { it.entries.size == 1 }.entries[0]

            server.enqueue(MockResponse(body = "downloaded-bytes"))
            vm.download(fileEntry)
            assertTrue(
                withContext(Dispatchers.Default) { stream.entered.await(5, TimeUnit.SECONDS) },
            )
            vm.cancelDownload()
            assertNull(vm.uiState.value.download)
            stream.release.countDown()
            withTimeout(5_000) { while (writer.abortCount == 0) delay(10) }
            assertEquals(0, writer.commitCount)
        }
    }

    @Test
    fun legacyStoragePermissionGatesDownloadUntilGranted() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            val writer = CapturingWriter()
            val vm =
                signedIn(
                    profile,
                    Credential.ApiKey("key"),
                    writerFactory = { writer },
                    hasLegacyStoragePermission = { false },
                    isLegacyStorageDevice = { true },
                )
            server.enqueue(MockResponse(body = SMALL_PAGE_BODY))
            vm.start()
            val fileEntry = vm.awaitState { it.entries.size == 1 }.entries[0]

            vm.download(fileEntry)
            vm.awaitState { it.download is DownloadUiState.NeedsPermission }
            assertEquals(1, server.requestCount)

            vm.onStoragePermissionResult(granted = false)
            val denied = vm.awaitState { it.download is DownloadUiState.Failed }
            assertEquals(
                AuthFailure.StorageError,
                (denied.download as DownloadUiState.Failed).failure,
            )

            server.enqueue(MockResponse(body = "downloaded-bytes"))
            vm.download(fileEntry)
            vm.awaitState { it.download is DownloadUiState.NeedsPermission }
            vm.onStoragePermissionResult(granted = true)
            vm.awaitState { it.download is DownloadUiState.Completed }
            assertEquals("downloaded-bytes", writer.bytes.toString())
        }
    }

    @Test
    fun signOutCancelsARunningDownloadFirst() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            val stream = BlockingOutputStream()
            val writer = CapturingWriter(stream)
            val vm =
                signedIn(
                    profile,
                    Credential.TokenPair("bearer"),
                    writerFactory = { writer },
                )
            server.enqueue(MockResponse(body = SMALL_PAGE_BODY))
            vm.start()
            val fileEntry = vm.awaitState { it.entries.size == 1 }.entries[0]

            server.enqueue(MockResponse(body = "downloaded-bytes"))
            vm.download(fileEntry)
            assertTrue(
                withContext(Dispatchers.Default) { stream.entered.await(5, TimeUnit.SECONDS) },
            )

            server.enqueue(MockResponse(code = 503))
            vm.requestDialog(FilesConfirmationDialog.SignOut)
            vm.confirmDialog()
            stream.release.countDown()
            withTimeout(5_000) {
                session.sessionState.first { it is SessionState.NeedsAuth }
                while (writer.abortCount == 0) delay(10)
            }
            assertNull(vm.uiState.value.download)
            assertEquals(0, writer.commitCount)
        }
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private suspend fun signedIn(
        profile: ServerProfile,
        credential: Credential,
        writerFactory: (DriveEntry) -> DownloadsWriter = { CapturingWriter() },
        hasLegacyStoragePermission: () -> Boolean = { true },
        isLegacyStorageDevice: () -> Boolean = { false },
    ): FilesViewModel {
        session.saveProfile(profile)
        assertTrue(
            session.saveCredential(
                profile.profileId,
                checkNotNull(session.requestSnapshot()).profileGeneration,
                credential,
            ),
        )
        withTimeout(5_000) { session.sessionState.first { it is SessionState.Authenticated } }
        return FilesViewModel(
            profile,
            container.modernFileRepository,
            container.legacyFileRepository,
            writerFactory,
            container.modernAuthRepository,
            container.legacyAuthRepository,
            session,
            testDispatchers(Dispatchers.Default),
            hasLegacyStoragePermission = hasLegacyStoragePermission,
            isLegacyStorageDevice = isLegacyStorageDevice,
        )
    }

    private suspend fun FilesViewModel.awaitState(
        predicate: (FilesUiState) -> Boolean,
    ): FilesUiState = withTimeout(5_000) { uiState.first(predicate) }

    private class CapturingWriter(
        private val blockingStream: BlockingOutputStream? = null,
    ) : DownloadsWriter {
        val bytes = ByteArrayOutputStream()
        var commitCount = 0
        var abortCount = 0

        override suspend fun open(): OutputStream = blockingStream ?: bytes

        override suspend fun commit(): DownloadedFile {
            commitCount++
            return DownloadedFile("content://fake/1", "hello.txt")
        }

        override suspend fun abort() {
            abortCount++
        }
    }

    private class BlockingOutputStream : OutputStream() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val captured = ByteArrayOutputStream()

        override fun write(b: Int) {
            captured.write(b)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            entered.countDown()
            release.await(5, TimeUnit.SECONDS)
            captured.write(b, off, len)
        }
    }

    private companion object {
        const val PAGE1_BODY =
            """{"items":[{"id":"folder-1","name":"Docs","kind":"folder","encryption":false,""" +
                """"status":"active","modTime":"2026-12-04T00:00:00Z","generation":1,""" +
                """"createdAt":"2026-12-04T00:00:00Z","updatedAt":"2026-12-04T00:00:00Z"},""" +
                """{"id":"file-1","name":"a.txt","kind":"file","mimeType":"text/plain","size":10,""" +
                """"encryption":false,"status":"active","modTime":"2026-12-04T00:00:00Z","generation":1,""" +
                """"createdAt":"2026-12-04T00:00:00Z","updatedAt":"2026-12-04T00:00:00Z"},""" +
                """{"id":"file-2","name":"b.txt","kind":"file","mimeType":"text/plain","size":20,""" +
                """"encryption":false,"status":"active","modTime":"2026-12-04T00:00:00Z","generation":1,""" +
                """"createdAt":"2026-12-04T00:00:00Z","updatedAt":"2026-12-04T00:00:00Z"}],""" +
                """"nextCursor":"cursor-2"}"""
        const val PAGE2_BODY =
            """{"items":[{"id":"file-2","name":"b.txt","kind":"file","mimeType":"text/plain","size":20,""" +
                """"encryption":false,"status":"active","modTime":"2026-12-04T00:00:00Z","generation":1,""" +
                """"createdAt":"2026-12-04T00:00:00Z","updatedAt":"2026-12-04T00:00:00Z"},""" +
                """{"id":"file-3","name":"c.txt","kind":"file","mimeType":"text/plain","size":30,""" +
                """"encryption":false,"status":"active","modTime":"2026-12-04T00:00:00Z","generation":1,""" +
                """"createdAt":"2026-12-04T00:00:00Z","updatedAt":"2026-12-04T00:00:00Z"}]}"""
        const val FOLDER_BODY =
            """{"items":[{"id":"child-1","parentId":"folder-1","name":"child.txt","kind":"file",""" +
                """"mimeType":"text/plain","size":5,"encryption":false,"status":"active",""" +
                """"modTime":"2026-12-04T00:00:00Z","generation":1,""" +
                """"createdAt":"2026-12-04T00:00:00Z","updatedAt":"2026-12-04T00:00:00Z"}]}"""
        const val REFRESH_BODY =
            """{"items":[{"id":"file-9","name":"fresh.txt","kind":"file","mimeType":"text/plain",""" +
                """"size":9,"encryption":false,"status":"active","modTime":"2026-12-04T00:00:00Z",""" +
                """"generation":2,"createdAt":"2026-12-04T00:00:00Z",""" +
                """"updatedAt":"2026-12-04T00:00:00Z"}]}"""
        const val SMALL_PAGE_BODY =
            """{"items":[{"id":"file-1","name":"hello.txt","kind":"file","mimeType":"text/plain",""" +
                """"size":16,"encryption":false,"status":"active",""" +
                """"modTime":"2026-12-04T00:00:00Z","generation":1,""" +
                """"createdAt":"2026-12-04T00:00:00Z","updatedAt":"2026-12-04T00:00:00Z"}]}"""
        const val LEGACY_PAGE_BODY =
            """{"items":[{"id":"folder-1","name":"Docs","type":"folder","mimeType":"",""" +
                """"encrypted":false,"updatedAt":"2026-12-04T00:00:00Z"},""" +
                """{"id":"file-2","name":"a.txt","type":"file","mimeType":"text/plain",""" +
                """"size":42,"encrypted":false,"updatedAt":"2026-12-04T05:06:07Z"}],""" +
                """"meta":{"count":2,"totalPages":1,"currentPage":1}}"""
    }
}
