package io.github.mndl27.teldrive.core.storage

import android.content.Context
import android.os.Environment
import androidx.core.content.FileProvider
import io.github.mndl27.teldrive.data.model.DriveEntry
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/**
 * API 26–28 writer into the public Downloads directory.
 *
 * Requires `WRITE_EXTERNAL_STORAGE` to already be granted (the UI requests it at download time on
 * these API levels; failure to obtain it surfaces as an [java.io.IOException] from [open]). Files
 * are exposed to other apps exclusively through the app's `FileProvider` (`external-path Download/`
 * only — see `res/xml/file_paths.xml`).
 */
@Suppress("DEPRECATION")
class LegacyExternalDownloadsWriter(
    context: Context,
    private val entry: DriveEntry,
) : DownloadsWriter {
    private val appContext = context.applicationContext
    private var file: File? = null

    override suspend fun open(): OutputStream {
        val directory =
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        directory.mkdirs()
        val target =
            File(
                directory,
                dedupeDownloadDisplayName(sanitizeDownloadDisplayName(entry.name)) {
                    File(directory, it).exists()
                },
            )
        file = target
        return FileOutputStream(target)
    }

    override suspend fun commit(): DownloadedFile {
        val committed = requireNotNull(file) { "commit() called before open()" }
        val uri =
            FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                committed,
            )
        return DownloadedFile(uri = uri.toString(), displayName = committed.name)
    }

    override suspend fun abort() {
        val target = file ?: return
        runCatching { target.delete() }
    }
}
