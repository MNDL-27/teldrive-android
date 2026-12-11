package io.github.mndl27.teldrive.data.model

/** Whether a drive entry is a folder that can be opened or a file that can be downloaded. */
enum class DriveEntryKind {
    File,
    Folder,
}

/**
 * Immutable domain model for one file or folder on the user's drive.
 *
 * Mapped from generated DTOs (Modern) or manual DTOs (Legacy) inside `data/repository/` only; this
 * type must never reference `data.remote.generated` (`ARCH-03`).
 */
data class DriveEntry(
    val id: String,
    val name: String,
    val kind: DriveEntryKind,
    val sizeBytes: Long? = null,
    val mimeType: String? = null,
    val modifiedAtEpochMs: Long? = null,
    val parentId: String? = null,
    val encrypted: Boolean = false,
)

/**
 * One page of a folder listing.
 *
 * [nextPageToken] is opaque to callers: a Modern cursor string or a Legacy page number in string
 * form. `null` means the folder is exhausted.
 */
data class FilePage(
    val entries: List<DriveEntry>,
    val nextPageToken: String? = null,
)
