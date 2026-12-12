package io.github.mndl27.teldrive.data.repository

import io.github.mndl27.teldrive.core.network.NetworkConfig.originKey
import io.github.mndl27.teldrive.core.network.interceptors.networkTestContainer
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.core.storage.ServerApiFamily
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.data.model.AuthFailure
import io.github.mndl27.teldrive.data.model.AuthResult
import io.github.mndl27.teldrive.data.model.DriveCategory
import io.github.mndl27.teldrive.data.model.DriveEntryKind
import io.github.mndl27.teldrive.data.model.FolderQuery
import io.github.mndl27.teldrive.data.model.SearchScope
import io.github.mndl27.teldrive.data.model.SortField
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LegacyFileRepositoryTest {
    @get:Rule val temporary = TemporaryFolder()
    private val container by lazy { networkTestContainer(temporary) }
    private val manager
        get() = container.sessionManager

    @Test
    fun listsRootViaPathAndNestedViaParentIdWithMetaHasMore() = runBlocking {
        MockWebServer().use { server ->
            val generation = saveServer(server)
            val repository = repository()

            server.enqueue(MockResponse(body = ROOT_BODY))
            val rootResult = repository.listFolder(null, null, FolderQuery(), generation)
            val root = (rootResult as AuthResult.Success).value
            assertEquals("2", root.nextPageToken)
            assertEquals(2, root.entries.size)
            val folder = root.entries[0]
            assertEquals("Docs", folder.name)
            assertEquals(DriveEntryKind.Folder, folder.kind)
            assertNull(folder.mimeType)
            assertNull(folder.sizeBytes)
            val file = root.entries[1]
            assertEquals(DriveEntryKind.File, file.kind)
            assertEquals(42L, file.sizeBytes)
            assertEquals("text/plain", file.mimeType)
            assertTrue(file.encrypted)
            assertEquals(
                Instant.parse("2026-12-04T05:06:07Z").toEpochMilli(),
                file.modifiedAtEpochMs,
            )

            val rootRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("/proxy%20path/api/files", rootRequest.url.encodedPath)
            assertEquals("list", rootRequest.url.queryParameter("operation"))
            assertEquals("active", rootRequest.url.queryParameter("status"))
            assertEquals("/", rootRequest.url.queryParameter("path"))
            assertEquals("1", rootRequest.url.queryParameter("page"))
            assertEquals("100", rootRequest.url.queryParameter("limit"))
            assertNull(rootRequest.url.queryParameter("parentId"))

            server.enqueue(
                MockResponse(
                    body = """{"items":[],"meta":{"count":51,"totalPages":3,"currentPage":3}}""",
                ),
            )
            val lastResult = repository.listFolder("folder-1", "3", FolderQuery(), generation)
            val last = (lastResult as AuthResult.Success).value
            assertNull(last.nextPageToken)
            val nestedRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("folder-1", nestedRequest.url.queryParameter("parentId"))
            assertEquals("3", nestedRequest.url.queryParameter("page"))
            assertNull(nestedRequest.url.queryParameter("path"))
        }
    }

    @Test
    fun toleratesMissingOptionalsAndMapsLegacyHttpFailures() = runBlocking {
        MockWebServer().use { server ->
            val generation = saveServer(server)
            val repository = repository()

            server.enqueue(
                MockResponse(
                    body =
                        """{"items":[{"id":"bare-1","name":"bare.txt","type":"file"}],""" +
                            """"meta":{"count":1,"totalPages":1,"currentPage":1}}""",
                ),
            )
            val pageResult = repository.listFolder(null, null, FolderQuery(), generation)
            val page = (pageResult as AuthResult.Success).value
            val bare = page.entries.single()
            assertEquals("bare-1", bare.id)
            assertNull(bare.sizeBytes)
            assertNull(bare.mimeType)
            assertNull(bare.modifiedAtEpochMs)
            assertNull(page.nextPageToken)
            checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))

            for ((response, failure) in
                listOf(
                    MockResponse(code = 401) to AuthFailure.InvalidCredential,
                    MockResponse(code = 403) to AuthFailure.InvalidCredential,
                    MockResponse(code = 500) to AuthFailure.NetworkError,
                    MockResponse.Builder().code(302).addHeader("Location", "/redirected").build() to
                        AuthFailure.BlockedRedirect,
                )) {
                server.enqueue(response)
                assertEquals(
                    AuthResult.Failure(failure),
                    repository.listFolder(null, null, FolderQuery(), generation),
                )
                checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            }

            server.enqueue(MockResponse(body = "not json"))
            assertEquals(
                AuthResult.Failure(AuthFailure.UnexpectedResponse),
                repository.listFolder(null, null, FolderQuery(), generation),
            )
            assertNotNull(server.takeRequest(5, TimeUnit.SECONDS))
        }
    }

    @Test
    fun downloadsWithScopedCookieAndNoAuthorizationHeader() = runBlocking {
        MockWebServer().use { server ->
            val generation = saveServer(server)
            val repository = repository()
            val snapshot = checkNotNull(manager.requestSnapshot())
            assertTrue(
                manager.saveCredential(
                    snapshot.profile!!.profileId,
                    snapshot.profileGeneration,
                    Credential.LegacySessionCookie("legacy-tok", server.url("/").originKey()),
                ),
            )

            server.enqueue(MockResponse(body = ROOT_BODY))
            val pageResult = repository.listFolder(null, null, FolderQuery(), generation)
            val page = (pageResult as AuthResult.Success).value
            val listRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("access_token=legacy-tok", listRequest.headers["Cookie"])
            assertNull(listRequest.headers["Authorization"])

            val file = page.entries[1]
            server.enqueue(MockResponse(body = "legacy-bytes"))
            val result = repository.openDownload(file, generation)
            val body = (result as AuthResult.Success).value
            assertEquals("legacy-bytes", body.string())
            val downloadRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals(
                "/proxy%20path/api/files/file-2/a.txt",
                downloadRequest.url.encodedPath,
            )
            assertEquals("1", downloadRequest.url.queryParameter("download"))
            assertEquals("access_token=legacy-tok", downloadRequest.headers["Cookie"])
            assertNull(downloadRequest.headers["Authorization"])
        }
    }

    @Test
    fun rootSearchSendsFindWithNilParentIdAndNeverPath() = runBlocking {
        MockWebServer().use { server ->
            val generation = saveServer(server)
            val repository = repository()
            val query = FolderQuery(search = "abc", scope = SearchScope.ThisFolder)

            server.enqueue(
                MockResponse(
                    body =
                        """{"items":[{"id":"found-1","name":"abc note.txt","type":"file",""" +
                            """"size":7,"encrypted":false}],""" +
                            """"meta":{"count":1,"totalPages":2,"currentPage":1}}""",
                ),
            )
            val result = repository.listFolder(null, null, query, generation)
            val page = (result as AuthResult.Success).value
            assertEquals("2", page.nextPageToken)
            assertEquals(1, page.entries.size)
            assertEquals("abc note.txt", page.entries[0].name)

            val request = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("find", request.url.queryParameter("operation"))
            assertEquals("abc", request.url.queryParameter("query"))
            assertEquals("nil", request.url.queryParameter("parentId"))
            assertNull(request.url.queryParameter("path"))
            assertNull(request.url.queryParameter("searchType"))
            assertTrue(request.url.queryParameterValues("category").isEmpty())
            assertEquals("name", request.url.queryParameter("sort"))
            assertEquals("asc", request.url.queryParameter("order"))
            assertEquals("1", request.url.queryParameter("page"))
            assertEquals("100", request.url.queryParameter("limit"))
        }
    }

    @Test
    fun wholeDriveSearchUsesDeepSearchWithoutFolderNarrowing() = runBlocking {
        MockWebServer().use { server ->
            val generation = saveServer(server)
            val repository = repository()
            val query = FolderQuery(search = "abc", scope = SearchScope.WholeDrive)

            server.enqueue(
                MockResponse(
                    body =
                        """{"items":[{"id":"folder-9","name":"abc folder","type":"folder"}],""" +
                            """"meta":{"count":1,"totalPages":1,"currentPage":1}}""",
                ),
            )
            val result = repository.listFolder("folder-1", null, query, generation)
            val page = (result as AuthResult.Success).value
            assertEquals(1, page.entries.size)
            assertEquals("abc folder", page.entries[0].name)

            val request = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("find", request.url.queryParameter("operation"))
            assertEquals("true", request.url.queryParameter("deepSearch"))
            assertEquals("/", request.url.queryParameter("path"))
            assertEquals("abc", request.url.queryParameter("query"))
            assertNull(request.url.queryParameter("parentId"))
            assertNull(request.url.queryParameter("searchType"))
        }
    }

    @Test
    fun nestedSearchSendsParentIdRepeatedCategoriesAndSortOrder() = runBlocking {
        MockWebServer().use { server ->
            val generation = saveServer(server)
            val repository = repository()
            val query =
                FolderQuery(
                    categories = setOf(DriveCategory.Image, DriveCategory.Video),
                    sortField = SortField.Size,
                    ascending = false,
                    scope = SearchScope.ThisFolder,
                )

            server.enqueue(
                MockResponse(
                    body = """{"items":[],"meta":{"count":0,"totalPages":1,"currentPage":1}}""",
                ),
            )
            val result = repository.listFolder("folder-1", null, query, generation)
            val page = (result as AuthResult.Success).value
            assertNull(page.nextPageToken)
            assertTrue(page.entries.isEmpty())

            val request = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("find", request.url.queryParameter("operation"))
            assertEquals("folder-1", request.url.queryParameter("parentId"))
            assertNull(request.url.queryParameter("query"))
            assertNull(request.url.queryParameter("path"))
            assertEquals(listOf("image", "video"), request.url.queryParameterValues("category"))
            assertEquals("size", request.url.queryParameter("sort"))
            assertEquals("desc", request.url.queryParameter("order"))
        }
    }

    @Test
    fun rootSortUsesPathInsteadOfNilToPreserveTheRootListing() = runBlocking {
        MockWebServer().use { server ->
            val generation = saveServer(server)
            val repository = repository()
            val query =
                FolderQuery(
                    sortField = SortField.UpdatedAt,
                    ascending = false,
                    scope = SearchScope.ThisFolder,
                )

            server.enqueue(MockResponse(body = ROOT_BODY))
            val result = repository.listFolder(null, null, query, generation)
            val page = (result as AuthResult.Success).value
            assertEquals(2, page.entries.size)

            val request = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("find", request.url.queryParameter("operation"))
            assertEquals("/", request.url.queryParameter("path"))
            assertNull(request.url.queryParameter("parentId"))
            assertEquals("updatedAt", request.url.queryParameter("sort"))
            assertEquals("desc", request.url.queryParameter("order"))
        }
    }

    @Test
    fun defaultQueryKeepsPhase4ListShapeWithoutQueryOrCategory() = runBlocking {
        MockWebServer().use { server ->
            val generation = saveServer(server)
            val repository = repository()

            server.enqueue(MockResponse(body = ROOT_BODY))
            val result = repository.listFolder(null, null, FolderQuery(), generation)
            val page = (result as AuthResult.Success).value
            assertEquals("2", page.nextPageToken)
            assertEquals(2, page.entries.size)

            val request = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("list", request.url.queryParameter("operation"))
            assertEquals("active", request.url.queryParameter("status"))
            assertEquals("/", request.url.queryParameter("path"))
            assertNull(request.url.queryParameter("parentId"))
            assertNull(request.url.queryParameter("query"))
            assertTrue(request.url.queryParameterValues("category").isEmpty())
            assertEquals("name", request.url.queryParameter("sort"))
            assertEquals("asc", request.url.queryParameter("order"))
            assertEquals("1", request.url.queryParameter("page"))
            assertEquals("100", request.url.queryParameter("limit"))
        }
    }

    private fun repository() =
        LegacyFileRepository(container::createAuthenticatedRetrofit, container.dispatchers)

    private suspend fun saveServer(server: MockWebServer): Long {
        server.start()
        val profile =
            ServerProfile(
                baseUrl = server.url("/proxy%20path").toString(),
                updatedAtEpochMs = 1,
                apiFamily = ServerApiFamily.Legacy183,
            )
        manager.saveProfile(profile)
        return checkNotNull(manager.requestSnapshot()).profileGeneration
    }

    private companion object {
        const val ROOT_BODY =
            """{"items":[{"id":"folder-1","name":"Docs","type":"folder","mimeType":"",""" +
                """"encrypted":false,"updatedAt":"2026-12-04T00:00:00Z"},""" +
                """{"id":"file-2","name":"a.txt","type":"file","mimeType":"text/plain",""" +
                """"size":42,"encrypted":true,"updatedAt":"2026-12-04T05:06:07Z"}],""" +
                """"meta":{"count":51,"totalPages":3,"currentPage":1}}"""
    }
}
