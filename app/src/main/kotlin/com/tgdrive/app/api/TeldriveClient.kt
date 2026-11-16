package com.tgdrive.app.api

import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import java.util.concurrent.TimeUnit

/**
 * Thin teldrive API client.
 *
 * Auth: single Bearer JWT, stored by [com.tgdrive.app.auth.TokenStore].
 * v1.8.3 has no /auth/refresh endpoint — on 401 the caller re-authenticates.
 */
class TeldriveClient(
    private val baseUrl: String,        // e.g. "http://172.19.0.10:8080/api"
    private val getToken: () -> String?,
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * GET a teldrive endpoint. Returns [Result]:
     *  - [Result.Ok] with body string on 2xx
     *  - [Result.Unauthorized] on 401 (JWT expired — prompt re-login)
     *  - [Result.Error] on other failures
     */
    fun get(path: String, query: Map<String, String> = emptyMap()): Result {
        val token = getToken() ?: return Result.Error("no token — not logged in")
        val url = (baseUrl + path)
            .let { base ->
                if (query.isEmpty()) base
                else base + "?" + query.entries.joinToString("&") { "${it.key}=${it.value}" }
            }
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .build()
        return try {
            http.newCall(req).execute().use { resp ->
                when (resp.code) {
                    in 200..299 -> Result.Ok(resp.body?.string().orEmpty())
                    401 -> Result.Unauthorized
                    else -> Result.Error("HTTP ${resp.code}: ${resp.body?.string()?.take(200)}")
                }
            }
        } catch (e: Exception) {
            Result.Error(e.message ?: e.toString())
        }
    }

    sealed class Result {
        data class Ok(val body: String) : Result()
        object Unauthorized : Result()
        data class Error(val message: String) : Result()
    }

    // ── Convenience typed helpers ──────────────────────────────────────────

    /** List files in a folder. [parentId] = root folder id from first call. */
    fun listFiles(parentId: String, path: String = "/", limit: Int = 100): Result {
        return get("/files", mapOf(
            "path" to path,
            "parentId" to parentId,
            "limit" to limit.toString(),
            "operation" to "list",
            "sort" to "name",
            "order" to "asc",
        ))
    }

    /** Get a single file (including download URL). */
    fun getFile(id: String, name: String): Result = get("/files/$id/$name")

    /** Upload init (PUT /uploads/{id} chunk init). */
    fun startUpload(uploadId: String, fileName: String): Result {
        val token = getToken() ?: return Result.Error("no token")
        val url = baseUrl + "/uploads/$uploadId?fileName=$fileName&partNo=1&partName=$uploadId"
        val body = RequestBody.create("application/octet-stream".toMediaType(), byteArrayOf())
        val req = Request.Builder()
            .url(url)
            .put(body)
            .header("Authorization", "Bearer $token")
            .build()
        return try {
            http.newCall(req).execute().use { r ->
                if (r.isSuccessful) Result.Ok(r.body?.string().orEmpty()) else Result.Error("HTTP ${r.code}")
            }
        } catch (e: Exception) { Result.Error(e.message ?: "") }
    }
}
