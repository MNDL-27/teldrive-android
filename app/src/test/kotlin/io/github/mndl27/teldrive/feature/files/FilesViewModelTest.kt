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
import io.github.mndl27.teldrive.data.model.DriveCategory
import io.github.mndl27.teldrive.data.model.DriveEntry
import io.github.mndl27.teldrive.data.model.DriveEntryKind
import io.github.mndl27.teldrive.data.model.SearchScope
import io.github.mndl27.teldrive.data.model.SortField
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
    fun changingSortKeepsTheCurrentFolderAndItsBreadcrumbs() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            val vm = signedIn(profile, Credential.ApiKey("key"))

            server.enqueue(MockResponse(body = PAGE1_BODY))
            vm.start()
            val root = vm.awaitState {
                it.entries.map { e -> e.id } == listOf("folder-1", "file-1", "file-2")
            }

            server.enqueue(MockResponse(body = FOLDER_BODY))
            vm.openFolder(root.entries.first { it.id == "folder-1" })
            vm.awaitState {
                it.breadcrumbs.size == 2 && it.entries.map { e -> e.id } == listOf("child-1")
            }

            server.enqueue(MockResponse(body = FOLDER_BODY))
            vm.onSortChanged(SortField.Size, false)
            val sorted = vm.awaitState {
                it.query.sortField == SortField.Size &&
                    !it.query.ascending &&
                    it.entries.map { e -> e.id } == listOf("child-1")
            }
            assertEquals(2, sorted.breadcrumbs.size)
            assertEquals("Docs", sorted.breadcrumbs[1].name)

            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            val sortRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("folder-1", sortRequest.url.queryParameter("parentId"))
            assertEquals("size", sortRequest.url.queryParameter("sort"))
            assertEquals("desc", sortRequest.url.queryParameter("order"))
        }
    }

    @Test
    fun legacyChangingSortKeepsTheCurrentFolderAndItsBreadcrumbs() = runBlocking {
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
            val root = vm.awaitState {
                it.entries.map { e -> e.id } == listOf("folder-1", "file-2")
            }

            server.enqueue(MockResponse(body = LEGACY_FOLDER_BODY))
            vm.openFolder(root.entries.first { it.id == "folder-1" })
            vm.awaitState {
                it.breadcrumbs.size == 2 && it.entries.map { e -> e.id } == listOf("child-1")
            }

            server.enqueue(MockResponse(body = LEGACY_FOLDER_BODY))
            vm.onSortChanged(SortField.Size, false)
            val sorted = vm.awaitState {
                it.query.sortField == SortField.Size &&
                    !it.query.ascending &&
                    it.entries.map { e -> e.id } == listOf("child-1")
            }
            assertEquals(2, sorted.breadcrumbs.size)
            assertEquals("Docs", sorted.breadcrumbs[1].name)

            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            val sortRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("folder-1", sortRequest.url.queryParameter("parentId"))
            assertEquals("size", sortRequest.url.queryParameter("sort"))
            assertEquals("desc", sortRequest.url.queryParameter("order"))
        }
    }

    @Test
    fun searchScopeToggleSelectsWholeDriveWithoutResettingTheFolder() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            val vm = signedIn(profile, Credential.ApiKey("key"))

            vm.onSearchScopeChanged(SearchScope.ThisFolder)
            assertEquals(SearchScope.ThisFolder, vm.uiState.value.query.scope)
            assertEquals(0, server.requestCount)

            server.enqueue(MockResponse(body = PAGE1_BODY))
            vm.onSearchChanged("abc")
            val searched = vm.awaitState {
                it.query.search == "abc" && !it.isLoading && it.entries.size == 3
            }
            assertEquals(SearchScope.ThisFolder, searched.query.scope)
            val folderRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("folder", folderRequest.url.queryParameter("scope"))

            server.enqueue(MockResponse(body = PAGE1_BODY))
            vm.onSearchScopeChanged(SearchScope.WholeDrive)
            val drive = vm.awaitState {
                it.query.scope == SearchScope.WholeDrive && !it.isLoading && it.entries.size == 3
            }
            assertEquals(1, drive.breadcrumbs.size)
            val driveRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("drive", driveRequest.url.queryParameter("scope"))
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

    // ── Discovery: query state machine ──────────────────────────────────────────

    @Test
    fun searchDebouncesIntoASingleReplacingRequest() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            val vm = signedIn(profile, Credential.ApiKey("key"))

            server.enqueue(MockResponse(body = PAGE1_BODY))
            vm.start()
            val root = vm.awaitState { it.entries.size == 3 }
            assertEquals(false, root.hasActiveQuery)
            val browse = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("folder", browse.url.queryParameter("scope"))
            assertNull(browse.url.queryParameter("search"))

            server.enqueue(MockResponse(body = SEARCH_BODY))
            vm.onSearchChanged("re")
            vm.onSearchChanged("rep")
            vm.onSearchChanged("repo")
            // No request may leave the ViewModel while the debounce window is still open.
            assertNull(server.takeRequest(200, TimeUnit.MILLISECONDS))

            val searched = vm.awaitState { it.entries.map { e -> e.id } == listOf("search-1") }
            assertEquals("repo", searched.query.search)
            assertTrue(searched.hasActiveQuery)
            // The filtered listing replaces the previous one instead of extending it.
            assertEquals(1, searched.entries.size)
            val request = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("repo", request.url.queryParameter("search"))
            assertEquals("drive", request.url.queryParameter("scope"))
            assertEquals(2, server.requestCount)
        }
    }

    @Test
    fun paginationAndFolderNavigationCarryTheActiveQuery() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            val vm = signedIn(profile, Credential.ApiKey("key"))

            server.enqueue(MockResponse(body = PAGE1_BODY))
            vm.start()
            vm.awaitState { it.entries.size == 3 }
            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))

            // A sort change restarts page 1 with the new query.
            server.enqueue(MockResponse(body = SORTED_BODY))
            vm.onSortChanged(SortField.Size, ascending = false)
            val sorted = vm.awaitState { it.entries.map { e -> e.id } == listOf("sorted-1") }
            assertEquals(SortField.Size, sorted.query.sortField)
            assertEquals(false, sorted.query.ascending)
            val sortRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("size", sortRequest.url.queryParameter("sort"))
            assertEquals("desc", sortRequest.url.queryParameter("order"))
            assertNull(sortRequest.url.queryParameter("cursor"))

            // Pagination repeats the very same query on the next page.
            server.enqueue(MockResponse(body = PAGE2_BODY))
            vm.loadMore()
            val paged = vm.awaitState { it.entries.size == 3 && it.endReached }
            assertEquals(listOf("sorted-1", "file-2", "file-3"), paged.entries.map { e -> e.id })
            val pageRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("size", pageRequest.url.queryParameter("sort"))
            assertEquals("desc", pageRequest.url.queryParameter("order"))
            assertEquals("cursor-2", pageRequest.url.queryParameter("cursor"))

            // The search text rides along with the sort choice.
            server.enqueue(MockResponse(body = SEARCH_BODY))
            vm.onSearchChanged("repo")
            vm.awaitState { it.entries.map { e -> e.id } == listOf("search-1") }
            val searchRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("repo", searchRequest.url.queryParameter("search"))
            assertEquals("size", searchRequest.url.queryParameter("sort"))
            assertEquals("desc", searchRequest.url.queryParameter("order"))

            // Opening a folder clears the search text but keeps the sort and category choices.
            val folder = DriveEntry("folder-1", "Docs", DriveEntryKind.Folder)
            server.enqueue(MockResponse(body = FOLDER_BODY))
            vm.openFolder(folder)
            val nested = vm.awaitState { it.breadcrumbs.size == 2 && it.entries.size == 1 }
            assertEquals("", nested.query.search)
            assertEquals(SortField.Size, nested.query.sortField)
            assertEquals(false, nested.query.ascending)
            val folderRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("folder-1", folderRequest.url.queryParameter("parentId"))
            assertNull(folderRequest.url.queryParameter("search"))
            assertEquals("size", folderRequest.url.queryParameter("sort"))
            assertEquals("desc", folderRequest.url.queryParameter("order"))
        }
    }

    @Test
    fun categoryChipsRestartPageOneWithTheSelectedCategories() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            val vm = signedIn(profile, Credential.ApiKey("key"))

            server.enqueue(MockResponse(body = PAGE1_BODY))
            vm.start()
            vm.awaitState { it.entries.size == 3 }
            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))

            server.enqueue(MockResponse(body = SORTED_BODY))
            vm.onCategoryToggled(DriveCategory.Image)
            val filtered = vm.awaitState { it.entries.map { e -> e.id } == listOf("sorted-1") }
            assertEquals(setOf(DriveCategory.Image), filtered.query.categories)
            assertTrue(filtered.hasActiveQuery)
            val imageRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            // `category` is a non-exploded form array on the Modern API, so the wire value is one
            // comma-separated parameter.
            assertEquals("image", imageRequest.url.queryParameter("category"))
            assertNull(imageRequest.url.queryParameter("cursor"))

            server.enqueue(MockResponse(body = SORTED_BODY))
            vm.onCategoryToggled(DriveCategory.Video)
            vm.awaitState { it.query.categories.size == 2 }
            val bothRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("image,video", bothRequest.url.queryParameter("category"))

            // Toggling the same chip again removes it from the union.
            server.enqueue(MockResponse(body = SORTED_BODY))
            vm.onCategoryToggled(DriveCategory.Image)
            val single = vm.awaitState { it.query.categories == setOf(DriveCategory.Video) }
            assertEquals(setOf(DriveCategory.Video), single.query.categories)
            val videoRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("video", videoRequest.url.queryParameter("category"))
        }
    }

    @Test
    fun anEmptyResultUnderAnActiveQueryIsFlagged() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            val vm = signedIn(profile, Credential.ApiKey("key"))

            server.enqueue(MockResponse(body = EMPTY_BODY))
            vm.start()
            val empty = vm.awaitState { !it.isLoading && it.endReached && it.entries.isEmpty() }
            assertEquals(false, empty.hasActiveQuery)

            server.enqueue(MockResponse(body = EMPTY_BODY))
            vm.onSearchChanged("zzz")
            val filtered = vm.awaitState {
                it.query.search == "zzz" && !it.isLoading && it.entries.isEmpty()
            }
            assertTrue(filtered.hasActiveQuery)
            assertTrue(filtered.entries.isEmpty())
            assertEquals(2, server.requestCount)
        }
    }

    @Test
    fun clearDownloadRecordsDropsTheMarkerWithoutTouchingTheWriter() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            val writer = CapturingWriter()
            val vm = signedIn(profile, Credential.ApiKey("key"), writerFactory = { writer })
            server.enqueue(MockResponse(body = SMALL_PAGE_BODY))
            vm.start()
            val fileEntry = vm.awaitState { it.entries.size == 1 }.entries[0]

            server.enqueue(MockResponse(body = "downloaded-bytes"))
            vm.download(fileEntry)
            vm.awaitState { it.download is DownloadUiState.Completed }
            assertEquals(1, writer.commitCount)

            vm.clearDownloadRecords()
            assertNull(vm.uiState.value.download)
            // The downloaded file stays untouched: no abort, no second commit, no deletion.
            assertEquals(0, writer.abortCount)
            assertEquals(1, writer.commitCount)
            assertEquals("downloaded-bytes", writer.bytes.toString())
        }
    }

    @Test
    fun clearDownloadRecordsLeavesARunningDownloadAlone() = runBlocking {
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
            vm.clearDownloadRecords()
            assertTrue(vm.uiState.value.download is DownloadUiState.Running)

            stream.release.countDown()
            vm.awaitState { it.download is DownloadUiState.Completed }
            assertEquals(1, writer.commitCount)
            assertEquals(0, writer.abortCount)
        }
    }

    @Test
    fun legacyCategoryFilterUsesRepeatedCategoryKeys() = runBlocking {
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
            vm.awaitState { it.entries.size == 2 }
            val browse = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("list", browse.url.queryParameter("operation"))
            assertEquals("/", browse.url.queryParameter("path"))

            server.enqueue(MockResponse(body = LEGACY_PAGE_BODY))
            vm.onCategoryToggled(DriveCategory.Image)
            vm.awaitState { it.query.categories == setOf(DriveCategory.Image) }
            val request = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("find", request.url.queryParameter("operation"))
            assertEquals("/", request.url.queryParameter("path"))
            assertNull(request.url.queryParameter("parentId"))
            // The Legacy API repeats the `category` key instead of joining the values.
            assertEquals(listOf("image"), request.url.queryParameterValues("category"))
        }
    }

    @Test
    fun legacyRootTextSearchUsesParentIdLearnedFromTheListing() = runBlocking {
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
            server.enqueue(MockResponse(body = LEGACY_ROOT_WITH_PARENT_BODY))
            vm.start()
            vm.awaitState { it.entries.size == 2 }
            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))

            vm.onSearchScopeChanged(SearchScope.ThisFolder)
            server.enqueue(MockResponse(body = LEGACY_ROOT_WITH_PARENT_BODY))
            vm.onSearchChanged("abc")
            vm.awaitState { it.query.search == "abc" && !it.isLoading }
            val request = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("find", request.url.queryParameter("operation"))
            assertEquals("root-folder-id", request.url.queryParameter("parentId"))
            assertEquals("abc", request.url.queryParameter("query"))
            assertNull(request.url.queryParameter("path"))
        }
    }

    @Test
    fun legacyRootThisFolderSearchLearnsRootFolderIdWhenInitialListingFailed() = runBlocking {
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
            server.enqueue(MockResponse(code = 500))
            vm.start()
            vm.awaitState { it.loadFailure == AuthFailure.NetworkError }
            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))

            vm.onSearchScopeChanged(SearchScope.ThisFolder)
            server.enqueue(MockResponse(body = LEGACY_ROOT_WITH_PARENT_BODY))
            server.enqueue(MockResponse(body = LEGACY_ROOT_WITH_PARENT_BODY))
            vm.onSearchChanged("abc")
            vm.awaitState { it.query.search == "abc" && it.entries.size == 2 && !it.isLoading }

            val rootListing = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("list", rootListing.url.queryParameter("operation"))
            assertEquals("/", rootListing.url.queryParameter("path"))
            val search = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("find", search.url.queryParameter("operation"))
            assertEquals("root-folder-id", search.url.queryParameter("parentId"))
            assertEquals("abc", search.url.queryParameter("query"))
            assertNull(search.url.queryParameter("path"))
        }
    }

    @Test
    fun clearCategoriesRestartsPageOneWithAllEntries() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            val vm = signedIn(profile, Credential.ApiKey("key"))

            server.enqueue(MockResponse(body = PAGE1_BODY))
            vm.start()
            vm.awaitState { it.entries.size == 3 }
            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))

            server.enqueue(MockResponse(body = SORTED_BODY))
            vm.onCategoryToggled(DriveCategory.Image)
            vm.awaitState { it.query.categories == setOf(DriveCategory.Image) }
            val filtered = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("image", filtered.url.queryParameter("category"))

            server.enqueue(MockResponse(body = PAGE1_BODY))
            vm.clearCategories()
            val cleared = vm.awaitState { it.query.categories.isEmpty() && it.entries.size == 3 }
            assertEquals(emptySet<DriveCategory>(), cleared.query.categories)
            val allRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertNull(allRequest.url.queryParameter("category"))
        }
    }

    @Test
    fun onSearchChangedClearsPendingPaginationAndPriorLoadFailureImmediately() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            val vm = signedIn(profile, Credential.ApiKey("key"))

            server.enqueue(MockResponse(code = 500))
            vm.start()
            vm.awaitState { it.loadFailure == AuthFailure.NetworkError }
            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))

            server.enqueue(MockResponse(body = SEARCH_BODY))
            vm.onSearchChanged("repo")
            assertNull(vm.uiState.value.loadFailure)
            assertTrue(vm.uiState.value.isLoading)

            val searched = vm.awaitState { it.entries.map { e -> e.id } == listOf("search-1") }
            assertEquals("repo", searched.query.search)
            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))

            // Load a page with a cursor, start a failing search, then retry: cursor must stay null.
            server.enqueue(MockResponse(body = PAGE1_BODY))
            vm.onSearchChanged("")
            vm.awaitState { it.entries.size == 3 }
            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))

            server.enqueue(MockResponse(code = 500))
            vm.onSearchChanged("abc")
            val failed = vm.awaitState {
                it.loadFailure == AuthFailure.NetworkError && !it.isLoading
            }
            assertTrue(failed.entries.isEmpty())
            val firstSearch = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertNull(firstSearch.url.queryParameter("cursor"))

            server.enqueue(MockResponse(body = SEARCH_BODY))
            vm.retry()
            vm.awaitState { it.entries.map { e -> e.id } == listOf("search-1") }
            val retriedSearch = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertNull(retriedSearch.url.queryParameter("cursor"))
        }
    }

    @Test
    fun refreshFailureRetryingCallsRefreshInsteadOfLoadMore() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            val vm = signedIn(profile, Credential.ApiKey("key"))

            server.enqueue(MockResponse(body = PAGE1_BODY))
            vm.start()
            vm.awaitState { it.entries.size == 3 }
            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))

            server.enqueue(MockResponse(code = 500))
            vm.refresh()
            vm.awaitState { !it.isRefreshing && it.loadMoreFailure == AuthFailure.NetworkError }
            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))

            server.enqueue(MockResponse(body = REFRESH_BODY))
            vm.retry()
            val refreshed = vm.awaitState { it.entries.map { e -> e.id } == listOf("file-9") }
            assertEquals(1, refreshed.entries.size)
            val retryRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertNull(retryRequest.url.queryParameter("cursor"))

            server.enqueue(MockResponse(code = 500))
            vm.refresh()
            vm.awaitState { !it.isRefreshing && it.loadMoreFailure == AuthFailure.NetworkError }
            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))

            server.enqueue(MockResponse(body = PAGE1_BODY))
            vm.retryLoadMore()
            assertTrue(vm.uiState.value.isRefreshing)
            assertNull(vm.uiState.value.loadMoreFailure)
            val footerRetried = vm.awaitState { it.entries.size == 3 && !it.isRefreshing }
            assertEquals(3, footerRetried.entries.size)
            val footerRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertNull(footerRequest.url.queryParameter("cursor"))
        }
    }

    @Test
    fun legacyWholeDriveSearchAtRootDoesNotPoisonRootFolderId() = runBlocking {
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
            server.enqueue(MockResponse(body = LEGACY_ROOT_WITH_PARENT_BODY))
            vm.start()
            vm.awaitState { it.entries.size == 2 }
            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))

            server.enqueue(
                MockResponse(
                    body =
                        """{"items":[{"id":"nested-1","parentId":"nested-subfolder-id",""" +
                            """"name":"nested.txt","type":"file","mimeType":"text/plain",""" +
                            """"size":12,"encrypted":false,""" +
                            """"updatedAt":"2026-12-04T00:00:00Z"}],""" +
                            """"meta":{"count":1,"totalPages":1,"currentPage":1}}""",
                ),
            )
            vm.onSearchChanged("nested")
            vm.awaitState { it.entries.map { e -> e.id } == listOf("nested-1") }
            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))

            server.enqueue(MockResponse(body = LEGACY_ROOT_WITH_PARENT_BODY))
            vm.onSearchScopeChanged(SearchScope.ThisFolder)
            vm.awaitState {
                it.query.scope == SearchScope.ThisFolder && it.entries.size == 2 && !it.isLoading
            }
            val scopedRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("find", scopedRequest.url.queryParameter("operation"))
            assertEquals("nested", scopedRequest.url.queryParameter("query"))
            assertEquals("root-folder-id", scopedRequest.url.queryParameter("parentId"))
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
        const val SORTED_BODY =
            """{"items":[{"id":"sorted-1","name":"s.txt","kind":"file","mimeType":"text/plain",""" +
                """"size":1,"encryption":false,"status":"active","modTime":"2026-12-04T00:00:00Z",""" +
                """"generation":1,"createdAt":"2026-12-04T00:00:00Z","updatedAt":"2026-12-04T00:00:00Z"}],""" +
                """"nextCursor":"cursor-2"}"""
        const val SEARCH_BODY =
            """{"items":[{"id":"search-1","name":"r.txt","kind":"file","mimeType":"text/plain",""" +
                """"size":2,"encryption":false,"status":"active","modTime":"2026-12-04T00:00:00Z",""" +
                """"generation":1,"createdAt":"2026-12-04T00:00:00Z","updatedAt":"2026-12-04T00:00:00Z"}]}"""
        const val EMPTY_BODY = """{"items":[]}"""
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
        const val LEGACY_ROOT_WITH_PARENT_BODY =
            """{"items":[{"id":"folder-1","parentId":"root-folder-id","name":"Docs","type":"folder",""" +
                """"mimeType":"","encrypted":false,"updatedAt":"2026-12-04T00:00:00Z"},""" +
                """{"id":"file-2","parentId":"root-folder-id","name":"a.txt","type":"file",""" +
                """"mimeType":"text/plain","size":42,"encrypted":false,""" +
                """"updatedAt":"2026-12-04T05:06:07Z"}],""" +
                """"meta":{"count":2,"totalPages":1,"currentPage":1}}"""
        const val LEGACY_FOLDER_BODY =
            """{"items":[{"id":"child-1","parentId":"folder-1","name":"child.txt","type":"file",""" +
                """"mimeType":"text/plain","size":5,"encrypted":false,""" +
                """"updatedAt":"2026-12-04T00:00:00Z"}],""" +
                """"meta":{"count":1,"totalPages":1,"currentPage":1}}"""
    }
}
