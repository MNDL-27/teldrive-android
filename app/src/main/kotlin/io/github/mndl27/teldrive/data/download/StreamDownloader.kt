package io.github.mndl27.teldrive.data.download

import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import io.github.mndl27.teldrive.core.storage.DownloadedFile
import io.github.mndl27.teldrive.core.storage.DownloadsWriter
import io.github.mndl27.teldrive.data.model.AuthFailure
import io.github.mndl27.teldrive.data.model.AuthResult
import io.github.mndl27.teldrive.data.model.DriveEntry
import io.github.mndl27.teldrive.data.repository.FileRepository
import java.io.IOException
import java.net.SocketTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Progress of an in-flight download; [totalBytes] is null when the length is unknown. */
data class DownloadProgress(
    val bytesCopied: Long,
    val totalBytes: Long?,
    /** Average transfer rate so far, in bytes per second (null before the first chunk). */
    val bytesPerSecond: Long? = null,
)

/**
 * Streams a repository download body into a [DownloadsWriter] in chunks with progress.
 *
 * The body is never buffered whole: bytes flow response → writer on `dispatchers.io`. Exactly one
 * of `writer.commit()` (success) or `writer.abort()` (any failure or cancellation) is invoked, and
 * the response body is closed on every path.
 */
class StreamDownloader(
    private val repository: FileRepository,
    private val writerFactory: (DriveEntry) -> DownloadsWriter,
    private val dispatchers: DispatcherProvider,
) {
    suspend fun download(
        entry: DriveEntry,
        profileGeneration: Long?,
        onProgress: (DownloadProgress) -> Unit,
    ): AuthResult<DownloadedFile> =
        withContext(dispatchers.io) {
            val body =
                when (val result = repository.openDownload(entry, profileGeneration)) {
                    is AuthResult.Success -> result.value
                    is AuthResult.Failure -> return@withContext result
                }
            val writer = writerFactory(entry)
            val totalBytes =
                body.contentLength().takeIf { it > 0 } ?: entry.sizeBytes?.takeIf { it > 0 }
            try {
                body.use { responseBody ->
                    val input = responseBody.byteStream()
                    writer.open().use { output ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        var copied = 0L
                        val startedAt = System.nanoTime()
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            copied += read
                            val elapsedNs = System.nanoTime() - startedAt
                            val bytesPerSecond =
                                if (elapsedNs > 0) {
                                    (copied.toDouble() / elapsedNs * 1_000_000_000.0).toLong()
                                } else {
                                    null
                                }
                            onProgress(DownloadProgress(copied, totalBytes, bytesPerSecond))
                        }
                    }
                }
                AuthResult.Success(writer.commit())
            } catch (error: CancellationException) {
                runCatching { writer.abort() }
                throw error
            } catch (error: IOException) {
                runCatching { writer.abort() }
                AuthResult.Failure(
                    if (error is SocketTimeoutException) AuthFailure.ConnectionLost
                    else AuthFailure.NetworkError,
                )
            }
        }

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
    }
}
