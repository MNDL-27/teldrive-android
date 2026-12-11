package io.github.mndl27.teldrive.core.storage

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import io.github.mndl27.teldrive.data.model.DriveEntry
import java.io.IOException
import java.io.OutputStream

/**
 * API 29+ writer into the public Downloads collection via MediaStore.
 *
 * The row is inserted with `IS_PENDING=1` so partial content stays invisible to other apps;
 * [commit] clears the flag only after the stream completed, [abort] deletes the row. No storage
 * permission is required on API 29+.
 */
@RequiresApi(Build.VERSION_CODES.Q)
class MediaStoreDownloadsWriter(
    context: Context,
    private val entry: DriveEntry,
) : DownloadsWriter {
    private val appContext = context.applicationContext
    private var uri: android.net.Uri? = null

    override suspend fun open(): OutputStream {
        val displayName = sanitizeDownloadDisplayName(entry.name)
        val values =
            ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                put(
                    MediaStore.Downloads.MIME_TYPE,
                    entry.mimeType?.takeIf { it.isNotBlank() } ?: FALLBACK_MIME_TYPE,
                )
                put(MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
        val inserted =
            appContext.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("Downloads insert failed")
        uri = inserted
        return appContext.contentResolver.openOutputStream(inserted, "w")
            ?: throw IOException("Downloads output unavailable")
    }

    override suspend fun commit(): DownloadedFile {
        val inserted = requireNotNull(uri) { "commit() called before open()" }
        val values = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
        appContext.contentResolver.update(inserted, values, null, null)
        return DownloadedFile(
            uri = inserted.toString(),
            displayName = sanitizeDownloadDisplayName(entry.name),
        )
    }

    override suspend fun abort() {
        val inserted = uri ?: return
        runCatching { appContext.contentResolver.delete(inserted, null, null) }
    }

    private companion object {
        const val FALLBACK_MIME_TYPE = "application/octet-stream"
    }
}
