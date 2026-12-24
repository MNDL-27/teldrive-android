package io.github.mndl27.teldrive.data.download

import io.github.mndl27.teldrive.core.network.interceptors.networkTestContainer
import io.github.mndl27.teldrive.core.storage.DownloadedFile
import io.github.mndl27.teldrive.core.storage.DownloadsWriter
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.data.model.AuthFailure
import io.github.mndl27.teldrive.data.model.AuthResult
import io.github.mndl27.teldrive.data.model.DriveEntry
import io.github.mndl27.teldrive.data.model.DriveEntryKind
import io.github.mndl27.teldrive.data.model.FilePage
import io.github.mndl27.teldrive.data.model.FolderQuery
import io.github.mndl27.teldrive.data.repository.FileRepository
import io.github.mndl27.teldrive.data.repository.ModernFileRepository
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StreamDownloaderTest {
    @get:Rule val temporary = TemporaryFolder()
    private val container by lazy { networkTestContainer(temporary) }
    private val manager
        get() = container.sessionManager

    private val entry =
        DriveEntry(
            id = "file-1",
            name = "hello.txt",
            kind = DriveEntryKind.File,
            sizeBytes = 14,
            mimeType = "text/plain",
        )

    @Test
    fun streamsDownloadsToCompletionWithProgressAndSingleCommit() = runBlocking {
        MockWebServer().use { server ->
            val generation = saveServer(server)
            val repository =
                ModernFileRepository(container::createAuthenticatedRetrofit, container.dispatchers)
            val writer = FakeWriter()
            val downloader = StreamDownloader(repository, { writer }, container.dispatchers)
            server.enqueue(MockResponse(body = "hello-download"))

            val progress = CopyOnWriteArrayList<DownloadProgress>()
            val result = downloader.download(entry, generation) { progress.add(it) }

            assertEquals(
                AuthResult.Success(DownloadedFile("content://fake/1", "hello.txt")),
                result,
            )
            assertEquals("hello-download", writer.bytes.toString())
            assertEquals(1, writer.commitCount)
            assertEquals(0, writer.abortCount)
            val lastProgress = progress.last()
            assertEquals(14L, lastProgress.bytesCopied)
            assertEquals(14L, lastProgress.totalBytes)
            assertTrue(lastProgress.bytesPerSecond != null && lastProgress.bytesPerSecond >= 0)
        }
    }

    @Test
    fun openFailureNeverCreatesAWriter() = runBlocking {
        val writer = FakeWriter()
        var factoryCalls = 0
        val downloader =
            StreamDownloader(
                FakeRepository(failure = AuthFailure.ConnectionLost),
                {
                    factoryCalls++
                    writer
                },
                container.dispatchers,
            )
        val result = downloader.download(entry, null) {}
        assertEquals(AuthResult.Failure(AuthFailure.ConnectionLost), result)
        assertEquals(0, factoryCalls)
        assertEquals(0, writer.commitCount)
        assertEquals(0, writer.abortCount)
    }

    @Test
    fun midCopyFailureAbortsExactlyOnceAndNeverCommits() = runBlocking {
        val writer = FakeWriter(failOnWriteNumber = 2)
        val downloader =
            StreamDownloader(
                FakeRepository(body = ByteArray(200_000) { 'a'.code.toByte() }),
                { writer },
                container.dispatchers,
            )
        val result = downloader.download(entry, null) {}
        assertEquals(AuthResult.Failure(AuthFailure.NetworkError), result)
        assertEquals(0, writer.commitCount)
        assertEquals(1, writer.abortCount)
    }

    @Test
    fun cancellationAbortsTheWriterAndPropagates() = runBlocking {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val writer = FakeWriter(blockingEntered = entered, blockingRelease = release)
        val downloader =
            StreamDownloader(
                FakeRepository(body = "hello-download".encodeToByteArray()),
                { writer },
                container.dispatchers,
            )
        // Default dispatcher is required: runBlocking's event-loop thread must stay
        // free to observe completion, and the blocking latch waits run off-thread.
        val job = async(Dispatchers.Default) { downloader.download(entry, null) {} }
        val enteredWrite = withContext(Dispatchers.Default) { entered.await(5, TimeUnit.SECONDS) }
        assertTrue(enteredWrite)
        job.cancel()
        release.countDown()
        try {
            job.await()
            fail("expected CancellationException")
        } catch (_: CancellationException) {
            // expected: cancellation propagates after abort
        }
        assertEquals(1, writer.abortCount)
        assertEquals(0, writer.commitCount)
    }

    private suspend fun saveServer(server: MockWebServer): Long {
        server.start()
        val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
        manager.saveProfile(profile)
        return checkNotNull(manager.requestSnapshot()).profileGeneration
    }

    private class FakeRepository(
        private val body: ByteArray? = null,
        private val failure: AuthFailure? = null,
    ) : FileRepository {
        override suspend fun listFolder(
            folderId: String?,
            pageToken: String?,
            query: FolderQuery,
            profileGeneration: Long?,
        ): AuthResult<FilePage> = AuthResult.Failure(AuthFailure.NetworkError)

        override suspend fun openDownload(
            entry: DriveEntry,
            profileGeneration: Long?,
        ): AuthResult<ResponseBody> {
            failure?.let {
                return AuthResult.Failure(it)
            }
            checkNotNull(body)
            return AuthResult.Success(
                body.toResponseBody("application/octet-stream".toMediaTypeOrNull()),
            )
        }
    }

    private class FakeWriter(
        private val failOnWriteNumber: Int = 0,
        private val blockingEntered: CountDownLatch? = null,
        private val blockingRelease: CountDownLatch? = null,
    ) : DownloadsWriter {
        val bytes = ByteArrayOutputStream()
        var commitCount = 0
        var abortCount = 0

        override suspend fun open(): OutputStream =
            object : OutputStream() {
                private var writes = 0

                override fun write(b: Int) {
                    bytes.write(b)
                }

                override fun write(b: ByteArray, off: Int, len: Int) {
                    writes++
                    if (writes == failOnWriteNumber) throw IOException("disk exploded")
                    blockingEntered?.let { entered ->
                        entered.countDown()
                        blockingRelease?.await(5, TimeUnit.SECONDS)
                    }
                    bytes.write(b, off, len)
                }
            }

        override suspend fun commit(): DownloadedFile {
            commitCount++
            return DownloadedFile("content://fake/1", "hello.txt")
        }

        override suspend fun abort() {
            abortCount++
        }
    }
}
