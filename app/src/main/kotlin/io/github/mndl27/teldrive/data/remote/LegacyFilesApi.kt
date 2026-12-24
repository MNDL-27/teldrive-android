package io.github.mndl27.teldrive.data.remote

import kotlinx.serialization.Serializable
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

/**
 * Manual Retrofit contract for Teldrive 1.8.3 file listing/search and streaming downloads, relative
 * to the authenticated `/api/` base (same convention as [LegacyAuthApi]).
 *
 * Wire shapes verified against upstream `tgdrive/teldrive@1.8.3` (`pkg/services/file.go`,
 * `file_query_builder.go`, `pkg/mapper/mapper.go`) and the `tgdrive/teldrive-docs` OpenAPI — see
 * `04-RESEARCH.md` §2.
 */
internal interface LegacyFilesApi {

    /**
     * Lists one page (`operation=list`, folder addressed by `path`/`parentId`) or searches
     * (`operation=find`, `query` + `parentId`, where the drive root is `parentId=nil`). `category`
     * serializes as repeated query keys; `searchType` is deliberately absent so the server keeps
     * its text-matching default (no regex exposure).
     */
    @GET("files")
    suspend fun listFiles(
        @Query("operation") operation: String = "list",
        @Query("status") status: String = "active",
        @Query("path") path: String?,
        @Query("parentId") parentId: String?,
        @Query("deepSearch") deepSearch: Boolean?,
        @Query("query") query: String?,
        @Query("category") category: List<String>?,
        @Query("page") page: Int,
        @Query("limit") limit: Int = 100,
        @Query("sort") sort: String = "name",
        @Query("order") order: String = "asc",
    ): Response<LegacyFileListResponse>

    @Streaming
    @GET("files/{id}/{name}")
    suspend fun download(
        @Path("id") id: String,
        @Path("name") name: String,
        @Query("download") download: Int = 1,
    ): Response<ResponseBody>
}

/**
 * One entry of a 1.8.3 listing. Only `name` and `type` are required by the upstream schema; the
 * mapper always emits `id`, `mimeType`, `encrypted`, and `updatedAt`, and emits `parentId`, `size`,
 * `category`, and `hash` only when set server-side.
 */
@Serializable
internal data class LegacyFileEntry(
    val id: String? = null,
    val name: String,
    val type: String,
    val mimeType: String? = null,
    val size: Long? = null,
    val encrypted: Boolean? = null,
    val hash: String? = null,
    val updatedAt: String? = null,
    val parentId: String? = null,
    val path: String? = null,
)

@Serializable
internal data class LegacyPageMeta(
    val count: Long = 0,
    val totalPages: Int = 0,
    val currentPage: Int = 1,
)

@Serializable
internal data class LegacyFileListResponse(
    val items: List<LegacyFileEntry> = emptyList(),
    val meta: LegacyPageMeta,
)
