package io.github.mndl27.teldrive.data.repository

import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import io.github.mndl27.teldrive.core.network.HostClassifier
import io.github.mndl27.teldrive.core.network.interceptors.CleartextConsentRequiredException
import io.github.mndl27.teldrive.data.model.AuthFailure
import io.github.mndl27.teldrive.data.model.AuthResult
import io.github.mndl27.teldrive.data.model.DriveCategory
import io.github.mndl27.teldrive.data.model.DriveEntry
import io.github.mndl27.teldrive.data.model.DriveEntryKind
import io.github.mndl27.teldrive.data.model.FilePage
import io.github.mndl27.teldrive.data.model.FolderQuery
import io.github.mndl27.teldrive.data.model.SearchScope
import io.github.mndl27.teldrive.data.model.SortField
import io.github.mndl27.teldrive.data.remote.ModernAuthManualApi
import io.github.mndl27.teldrive.data.remote.forProfile
import io.github.mndl27.teldrive.data.remote.generated.api.FilesApi
import io.github.mndl27.teldrive.data.remote.generated.infrastructure.CollectionFormats.CSVParams
import io.github.mndl27.teldrive.data.remote.generated.model.FileCategory
import io.github.mndl27.teldrive.data.remote.generated.model.FileEntry
import io.github.mndl27.teldrive.data.remote.generated.model.FileKind
import io.github.mndl27.teldrive.data.remote.generated.model.FileListScope
import io.github.mndl27.teldrive.data.remote.generated.model.FileSort
import io.github.mndl27.teldrive.data.remote.generated.model.SortOrder
import java.io.IOException
import java.security.cert.CertPathValidatorException
import java.time.Instant
import java.time.format.DateTimeParseException
import javax.net.ssl.SSLException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import okhttp3.ResponseBody
import retrofit2.Retrofit

/**
 * File listing and download streams for Teldrive 2.0.14+ (`Modern`).
 *
 * Listing uses the generated `FilesApi` (`GET /v1/files`, cursor pagination); downloads use a
 * manual `@Streaming` endpoint because the entry name must ride in the path and the body must
 * stream unconsumed (see `04-RESEARCH.md` Pattern 1A). The domain `FolderQuery` is translated into
 * the generated search/sort/category params, and a default query keeps the plain browse request
 * shape unchanged. Error mapping deliberately copy `ModernAuthRepository`'s private tables: a `401`
 * reaching this layer is post-interceptor (refresh already failed or absent), so the generic table
 * maps it to `NetworkError`.
 */
class ModernFileRepository(
    createAuthenticatedRetrofit: () -> Retrofit,
    private val dispatchers: DispatcherProvider,
) : FileRepository {
    private val authenticatedRetrofit = lazy(createAuthenticatedRetrofit)

    private inline fun <reified T> api(profileGeneration: Long?): T =
        authenticatedRetrofit.value.forProfile(profileGeneration).create(T::class.java)

    override suspend fun listFolder(
        folderId: String?,
        pageToken: String?,
        query: FolderQuery,
        profileGeneration: Long?,
    ): AuthResult<FilePage> =
        authenticatedCall({ AuthResult.Failure(it) }) {
            // A default query must keep the plain browse request shape byte for byte, so the
            // search/sort/filter params stay absent instead of repeating the server defaults.
            val search = query.search.takeIf { it.isNotBlank() }
            val sort = if (query.isDefault) null else query.sortField.toFileSort()
            val order = if (query.isDefault) null else query.sortOrder()
            val category =
                if (query.isDefault || query.categories.isEmpty()) null
                else query.categories.toCsvParams()
            // A non-blank whole-drive search must not be narrowed to the open folder;
            // sort/category-only queries retain the open-folder scope.
            val wholeDriveSearch =
                query.search.isNotBlank() && query.scope == SearchScope.WholeDrive
            val response =
                api<FilesApi>(profileGeneration)
                    .listFiles(
                        cursor = pageToken?.takeIf { it.isNotBlank() },
                        limit = PAGE_LIMIT,
                        scope = if (wholeDriveSearch) FileListScope.DRIVE else FileListScope.FOLDER,
                        parentId = if (wholeDriveSearch) null else folderId,
                        search = search,
                        sort = sort,
                        order = order,
                        category = category,
                    )
            response.errorBody()?.close()
            val body = response.body()
            if (!response.isSuccessful || body == null) {
                return@authenticatedCall AuthResult.Failure(httpFailure(response.code()))
            }
            AuthResult.Success(
                FilePage(
                    entries = body.items.map { it.toDomainEntry() },
                    nextPageToken = body.nextCursor?.takeIf { it.isNotBlank() },
                ),
            )
        }

    override suspend fun openDownload(
        entry: DriveEntry,
        profileGeneration: Long?,
    ): AuthResult<ResponseBody> =
        authenticatedCall({ AuthResult.Failure(it) }) {
            val response =
                api<ModernAuthManualApi>(profileGeneration).downloadFile(entry.id, entry.name)
            if (!response.isSuccessful) {
                response.errorBody()?.close()
                return@authenticatedCall AuthResult.Failure(httpFailure(response.code()))
            }
            response.body()?.let { AuthResult.Success(it) }
                ?: AuthResult.Failure(AuthFailure.NetworkError)
        }

    private fun FileEntry.toDomainEntry(): DriveEntry =
        DriveEntry(
            id = id,
            name = name,
            kind = if (kind == FileKind.FOLDER) DriveEntryKind.Folder else DriveEntryKind.File,
            sizeBytes = propertySize,
            mimeType = mimeType?.takeIf { it.isNotBlank() },
            modifiedAtEpochMs = parseIsoInstantEpochMs(modTime),
            parentId = parentId?.takeIf { it.isNotBlank() },
            encrypted = encryption,
        )

    private fun SortField.toFileSort(): FileSort =
        when (this) {
            SortField.Name -> FileSort.NAME
            SortField.UpdatedAt -> FileSort.UPDATED_AT
            SortField.Size -> FileSort.SIZE
        }

    private fun FolderQuery.sortOrder(): SortOrder =
        if (ascending) SortOrder.ASC else SortOrder.DESC

    /**
     * Encodes the selected categories as the generated API's comma-separated form.
     *
     * The OpenAPI contract declares `category` as a non-exploded (`explode: false`) form array, so
     * the wire value is `category=image,video`, not repeated `category` keys.
     */
    private fun Set<DriveCategory>.toCsvParams(): CSVParams =
        CSVParams(sortedBy { it.ordinal }.map { it.toFileCategory().value })

    private fun DriveCategory.toFileCategory(): FileCategory =
        when (this) {
            DriveCategory.Archive -> FileCategory.ARCHIVE
            DriveCategory.Audio -> FileCategory.AUDIO
            DriveCategory.Document -> FileCategory.DOCUMENT
            DriveCategory.Image -> FileCategory.IMAGE
            DriveCategory.Video -> FileCategory.VIDEO
            DriveCategory.Other -> FileCategory.OTHER
        }

    private suspend fun <T> authenticatedCall(
        onFailure: (AuthFailure) -> T,
        call: suspend () -> T,
    ): T =
        withContext(dispatchers.io) {
            val failure =
                try {
                    return@withContext call()
                } catch (_: SerializationException) {
                    AuthFailure.UnexpectedResponse
                } catch (_: SSLException) {
                    tlsFailure()
                } catch (_: CertPathValidatorException) {
                    tlsFailure()
                } catch (_: CleartextConsentRequiredException) {
                    AuthFailure.CleartextConsentRequired
                } catch (_: IOException) {
                    AuthFailure.NetworkError
                }
            currentCoroutineContext().ensureActive()
            onFailure(failure)
        }

    private fun tlsFailure(): AuthFailure.TlsCertificateError {
        val host =
            if (authenticatedRetrofit.isInitialized()) authenticatedRetrofit.value.baseUrl().host
            else null
        return AuthFailure.TlsCertificateError(
            isLocalHost = host != null && HostClassifier.isLocalHost(host),
        )
    }

    private fun httpFailure(status: Int): AuthFailure =
        if (status in 300..399) AuthFailure.BlockedRedirect else AuthFailure.NetworkError

    private fun parseIsoInstantEpochMs(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        return try {
            Instant.parse(value).toEpochMilli()
        } catch (_: DateTimeParseException) {
            null
        } catch (_: ArithmeticException) {
            null
        }
    }

    private companion object {
        const val PAGE_LIMIT = 100
    }
}
