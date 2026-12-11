package io.github.mndl27.teldrive.core.storage

import java.io.OutputStream

/**
 * A committed download: the final [uri] (kept as a string so JVM layers stay Android-free) and its
 * display name.
 */
data class DownloadedFile(
    val uri: String,
    val displayName: String,
)

/**
 * Destination for one streamed download.
 *
 * Contract: [open] is called once; then exactly one of [commit] (full success) or [abort] (any
 * failure/cancellation) is called. Implementations must make [abort] after a failed [open] safe and
 * must delete partial content so users never see truncated files as complete.
 */
interface DownloadsWriter {
    suspend fun open(): OutputStream

    suspend fun commit(): DownloadedFile

    suspend fun abort()
}
