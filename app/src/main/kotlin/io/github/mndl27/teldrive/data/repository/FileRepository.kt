package io.github.mndl27.teldrive.data.repository

import io.github.mndl27.teldrive.data.model.AuthResult
import io.github.mndl27.teldrive.data.model.DriveEntry
import io.github.mndl27.teldrive.data.model.FilePage
import io.github.mndl27.teldrive.data.model.FolderQuery
import okhttp3.ResponseBody

/**
 * Family-neutral file listing and download-stream access (`ARCH-03`).
 *
 * Implementations: [ModernFileRepository] (generated API, cursor pagination) and
 * [LegacyFileRepository] (manual API, page pagination). Callers select by
 * `ServerProfile.apiFamily`. Credentials attach exclusively through the authenticated client's
 * interceptors; implementations never handle credentials directly.
 */
interface FileRepository {

    /**
     * Lists one page of [folderId] (`null` = root) continuing after [pageToken] (`null` = first
     * page) under [query] (search, sort and category filters). The returned page token is opaque
     * and family-specific.
     */
    suspend fun listFolder(
        folderId: String?,
        pageToken: String?,
        query: FolderQuery = FolderQuery(),
        profileGeneration: Long?,
    ): AuthResult<FilePage>

    /**
     * Opens the download stream for [entry]. On success the caller owns the returned [ResponseBody]
     * and must close it on every path; the body is never buffered whole.
     */
    suspend fun openDownload(
        entry: DriveEntry,
        profileGeneration: Long?,
    ): AuthResult<ResponseBody>
}
