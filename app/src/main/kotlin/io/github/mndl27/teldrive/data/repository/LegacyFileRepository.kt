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
import io.github.mndl27.teldrive.data.remote.LegacyFileEntry
import io.github.mndl27.teldrive.data.remote.LegacyFilesApi
import io.github.mndl27.teldrive.data.remote.forProfile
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
 * File listing, search, and download streams for Teldrive 1.8.3 (`Legacy183`).
 *
 * The default [FolderQuery] browses page-based (`GET /api/files`): root is requested with `path=/`
 * and nested folders with `parentId=<id>`. Sort/category-only changes keep that same `path=/` root
 * listing (`operation=find` with no `parentId`); using `parentId=nil` there would return the
 * drive's literal root row instead. Direct-child root text search uses the root folder id learned
 * from the listing's `parentId` values when available (or `nil` as a fallback), while whole-drive
 * text search uses `operation=find&deepSearch=true&path=/` with no parent narrowing. `searchType`
 * is never sent, so the server defaults to text matching. Downloads stream from `GET
 * /api/files/{id}/{name}?download=1`; the scoped `access_token` cookie is attached exclusively by
 * the existing `AuthInterceptor`.
 */
class LegacyFileRepository(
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
            // A non-default query switches to `operation=find`; sort/category-only changes
            // retain the root `path=/` listing. `parentId=nil` is reserved for root text
            // search when no root folder id was learned from the listing.
            val searching = !query.isDefault
            val searchText = query.search.takeIf { it.isNotBlank() }
            val categories = query.categories.takeIf { it.isNotEmpty() }?.map(DriveCategory::wire)
            val page = pageToken?.toIntOrNull()?.takeIf { it >= 1 } ?: 1
            // Whole-drive text search uses the server's recursive CTE: deepSearch=true
            // with path=/ includes the entire drive, folders included. Sort/category-only
            // changes deliberately stay in the current folder and never trigger this scope.
            val wholeDriveSearch =
                query.search.isNotBlank() && query.scope == SearchScope.WholeDrive
            // path=/ preserves the existing root listing for sort/category-only changes.
            // parentId=nil is needed only for direct-child *text search* at root; using it
            // for sort/category would return the drive's literal "root" entry instead.
            val rootSearchUsesPath = folderId == null && searchText == null
            val response =
                api<LegacyFilesApi>(profileGeneration)
                    .listFiles(
                        operation = if (searching) FIND_OPERATION else LIST_OPERATION,
                        path = if (wholeDriveSearch || rootSearchUsesPath) ROOT_PATH else null,
                        deepSearch = if (wholeDriveSearch) true else null,
                        parentId =
                            when {
                                wholeDriveSearch -> null
                                searching && folderId == null && searchText != null ->
                                    ROOT_PARENT_ID
                                else -> folderId
                            },
                        query = searchText,
                        category = categories,
                        page = page,
                        limit = PAGE_LIMIT,
                        sort = query.sortField.toWireSort(),
                        order = if (query.ascending) ORDER_ASC else ORDER_DESC,
                    )
            response.errorBody()?.close()
            val body = response.body()
            if (!response.isSuccessful || body == null) {
                return@authenticatedCall AuthResult.Failure(httpFailure(response.code()))
            }
            val meta = body.meta
            val nextPageToken =
                if (page < meta.totalPages) (meta.currentPage + 1).toString() else null
            AuthResult.Success(
                FilePage(
                    entries = body.items.mapNotNull { it.toDomainEntryOrNull() },
                    nextPageToken = nextPageToken,
                ),
            )
        }

    override suspend fun openDownload(
        entry: DriveEntry,
        profileGeneration: Long?,
    ): AuthResult<ResponseBody> =
        authenticatedCall({ AuthResult.Failure(it) }) {
            val response = api<LegacyFilesApi>(profileGeneration).download(entry.id, entry.name)
            if (!response.isSuccessful) {
                response.errorBody()?.close()
                return@authenticatedCall AuthResult.Failure(httpFailure(response.code()))
            }
            response.body()?.let { AuthResult.Success(it) }
                ?: AuthResult.Failure(AuthFailure.NetworkError)
        }

    private fun LegacyFileEntry.toDomainEntryOrNull(): DriveEntry? {
        val entryId = id?.takeIf { it.isNotBlank() } ?: return null
        return DriveEntry(
            id = entryId,
            name = name,
            kind = if (type == FOLDER_TYPE) DriveEntryKind.Folder else DriveEntryKind.File,
            sizeBytes = size,
            mimeType = mimeType?.takeIf { it.isNotBlank() },
            modifiedAtEpochMs = parseIsoInstantEpochMs(updatedAt),
            parentId = parentId?.takeIf { it.isNotBlank() },
            encrypted = encrypted == true,
        )
    }

    private fun SortField.toWireSort(): String =
        when (this) {
            SortField.Name -> "name"
            SortField.UpdatedAt -> "updatedAt"
            SortField.Size -> "size"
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
        when (status) {
            401,
            403 -> AuthFailure.InvalidCredential
            in 300..399 -> AuthFailure.BlockedRedirect
            else -> AuthFailure.NetworkError
        }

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
        const val ROOT_PATH = "/"
        const val ROOT_PARENT_ID = "nil"
        const val LIST_OPERATION = "list"
        const val FIND_OPERATION = "find"
        const val ORDER_ASC = "asc"
        const val ORDER_DESC = "desc"
        const val FOLDER_TYPE = "folder"
    }
}
