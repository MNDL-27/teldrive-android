package io.github.mndl27.teldrive.core.storage

import android.content.Context
import android.os.Build
import io.github.mndl27.teldrive.data.model.DriveEntry

/** Selects the platform downloads writer for the current API level. */
object DownloadsWriterFactory {

    fun create(context: Context, entry: DriveEntry): DownloadsWriter {
        val appContext = context.applicationContext
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStoreDownloadsWriter(appContext, entry)
        } else {
            LegacyExternalDownloadsWriter(appContext, entry)
        }
    }
}
