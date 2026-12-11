package io.github.mndl27.teldrive.data.repository

import io.github.mndl27.teldrive.core.network.interceptors.networkTestContainer
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.data.model.AuthFailure
import io.github.mndl27.teldrive.data.model.AuthResult
import io.github.mndl27.teldrive.data.model.DriveEntry
import io.github.mndl27.teldrive.data.model.DriveEntryKind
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

class ModernFileRepositoryTest {
    @get:Rule val temporary = TemporaryFolder()
    private val container by lazy { networkTestContainer(temporary) }
    private val manager
        get() = container.sessionManager

    @Test
    fun listsRootWithScopeAndLimitThenThreadsCursorIntoFolder() = runBlocking {
        MockWebServer().use { server ->
            val generation = saveServer(server)
            val repository = repository()

            server.enqueue(MockResponse(body = PAGE1_BODY))
            val first = repository.listFolder(null, null, generation)
            val page1 = (first as AuthResult.Success).value
            assertEquals("cursor-2", page1.nextPageToken)
            assertEquals(2, page1.entries.size)
            val folder = page1.entries[0]
            assertEquals("folder-id", folder.id)
            assertEquals("Documents", folder.name)
            assertEquals(DriveEntryKind.Folder, folder.kind)
            assertNull(folder.sizeBytes)
            assertNull(folder.mimeType)
            val file = page1.entries[1]
            assertEquals("file-id", file.id)
            assertEquals(DriveEntryKind.File, file.kind)
            assertEquals(12_345L, file.sizeBytes)
            assertEquals("application/pdf", file.mimeType)
            assertEquals(
                Instant.parse("2026-12-04T05:06:07Z").toEpochMilli(),
                file.modifiedAtEpochMs,
            )
            assertEquals("folder-id", file.parentId)
            assertTrue(file.encrypted)

            val firstRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("/Proxy%20Path/api/v1/files", firstRequest.url.encodedPath)
            assertEquals("folder", firstRequest.url.queryParameter("scope"))
            assertEquals("100", firstRequest.url.queryParameter("limit"))
            assertNull(firstRequest.url.queryParameter("cursor"))
            assertNull(firstRequest.url.queryParameter("parentId"))

            server.enqueue(MockResponse(body = PAGE2_BODY))
            val second = repository.listFolder("folder-id", page1.nextPageToken, generation)
            val page2 = (second as AuthResult.Success).value
            assertNull(page2.nextPageToken)
            assertEquals(listOf("child-id"), page2.entries.map { it.id })

            val secondRequest = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals("folder-id", secondRequest.url.queryParameter("parentId"))
            assertEquals("cursor-2", secondRequest.url.queryParameter("cursor"))
        }
    }

    @Test
    fun blankCursorEndsPagination() = runBlocking {
        MockWebServer().use { server ->
            val generation = saveServer(server)
            val repository = repository()
            server.enqueue(MockResponse(body = PAGE1_BODY.replace("\"cursor-2\"", "\"\"")))
            val page = (repository.listFolder(null, null, generation) as AuthResult.Success).value
            assertNull(page.nextPageToken)
        }
    }

    @Test
    fun mapsHttpFailuresThroughTheModernTable() = runBlocking {
        MockWebServer().use { server ->
            val generation = saveServer(server)
            val repository = repository()
            // A 401 reaching the repository is post-interceptor, so the generic Modern
            // httpFailure table maps it (and 404/500) to NetworkError; 3xx is blocked.
            for ((response, failure) in
                listOf(
                    MockResponse(code = 401) to AuthFailure.NetworkError,
                    MockResponse(code = 404) to AuthFailure.NetworkError,
                    MockResponse(code = 500) to AuthFailure.NetworkError,
                    MockResponse.Builder().code(302).addHeader("Location", "/redirected").build() to
                        AuthFailure.BlockedRedirect,
                )) {
                server.enqueue(response)
                assertEquals(
                    AuthResult.Failure(failure),
                    repository.listFolder(null, null, generation),
                )
                checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            }
            assertEquals(4, server.requestCount)

            server.enqueue(MockResponse(body = "not json"))
            assertEquals(
                AuthResult.Failure(AuthFailure.UnexpectedResponse),
                repository.listFolder(null, null, generation),
            )
            assertNotNull(server.takeRequest(5, TimeUnit.SECONDS))
        }
    }

    @Test
    fun opensDownloadStreamWithFileNameSegment() = runBlocking {
        MockWebServer().use { server ->
            val generation = saveServer(server)
            val repository = repository()
            server.enqueue(MockResponse(body = "hello-file"))
            val entry =
                DriveEntry(
                    id = "file-id",
                    name = "report.pdf",
                    kind = DriveEntryKind.File,
                    sizeBytes = 10,
                )
            val result = repository.openDownload(entry, generation)
            val body = (result as AuthResult.Success).value
            assertEquals("hello-file", body.string())
            val request = checkNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            assertEquals(
                "/Proxy%20Path/api/v1/files/file-id/content/report.pdf",
                request.url.encodedPath,
            )
        }
    }

    private fun repository() =
        ModernFileRepository(container::createAuthenticatedRetrofit, container.dispatchers)

    private suspend fun saveServer(server: MockWebServer): Long {
        server.start()
        val profile =
            ServerProfile(baseUrl = server.url("/Proxy%20Path").toString(), updatedAtEpochMs = 1)
        manager.saveProfile(profile)
        return checkNotNull(manager.requestSnapshot()).profileGeneration
    }

    private companion object {
        const val PAGE1_BODY =
            """{"items":[{"id":"folder-id","name":"Documents","kind":"folder","encryption":false,""" +
                """"status":"active","modTime":"2026-12-04T00:00:00Z","generation":1,""" +
                """"createdAt":"2026-12-04T00:00:00Z","updatedAt":"2026-12-04T00:00:00Z"},""" +
                """{"id":"file-id","parentId":"folder-id","name":"report.pdf","kind":"file",""" +
                """"mimeType":"application/pdf","size":12345,"encryption":true,"status":"active",""" +
                """"modTime":"2026-12-04T05:06:07Z","generation":2,""" +
                """"createdAt":"2026-12-04T00:00:00Z","updatedAt":"2026-12-04T05:06:07Z"}],""" +
                """"nextCursor":"cursor-2"}"""
        const val PAGE2_BODY =
            """{"items":[{"id":"child-id","parentId":"folder-id","name":"child.txt","kind":"file",""" +
                """"mimeType":"text/plain","size":3,"encryption":false,"status":"active",""" +
                """"modTime":"2026-12-04T00:00:00Z","generation":1,""" +
                """"createdAt":"2026-12-04T00:00:00Z","updatedAt":"2026-12-04T00:00:00Z"}]}"""
    }
}
