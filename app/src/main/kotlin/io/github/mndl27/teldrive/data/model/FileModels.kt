package io.github.mndl27.teldrive.data.model

/** Whether a drive entry is a folder that can be opened or a file that can be downloaded. */
enum class DriveEntryKind {
    File,
    Folder,
}

/** Sort key applied to a folder listing. */
enum class SortField {
    Name,
    UpdatedAt,
    Size,
}

/** Whether a text search covers direct children of the open folder or the whole drive. */
enum class SearchScope {
    ThisFolder,
    WholeDrive,
}

/**
 * Category filter for a folder listing.
 *
 * [wire] is the server-side token and the only representation allowed to cross the wire
 * (`ARCH-03`).
 */
enum class DriveCategory(val wire: String) {
    Archive("archive"),
    Audio("audio"),
    Document("document"),
    Image("image"),
    Video("video"),
    Other("other"),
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

/**
 * Search, sort and filter state for one folder listing.
 *
 * Immutable and free of generated references (`ARCH-03`); every repository translates it into its
 * own family's wire params. [isDefault] marks the plain browse request, whose wire shape must stay
 * identical to the pre-search request (`D-04`).
 */
data class FolderQuery(
    val search: String = "",
    val sortField: SortField = SortField.Name,
    val ascending: Boolean = true,
    val categories: Set<DriveCategory> = emptySet(),
    /** Only meaningful when [search] is non-blank; blank searches keep the open folder. */
    val scope: SearchScope = SearchScope.WholeDrive,
) {
    /** True when this query requests the plain, unmodified folder listing. */
    val isDefault: Boolean
        get() = search.isBlank() && categories.isEmpty() && sortField == SortField.Name && ascending
}
