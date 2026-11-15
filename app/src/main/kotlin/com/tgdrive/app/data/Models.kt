package com.tgdrive.app.data

/**
 * teldrive API response models (subset used by the app).
 *
 * Field names match the JSON shape I verified live from your instance:
 * `GET /api/files` → { items: [ {id, name, type, mimeType, parentId, size, encrypted, updatedAt} ],
 *                     meta:  { count, totalPages, currentPage } }
 */
import kotlinx.serialization.Serializable

@Serializable
data class TeldriveFile(
    val id: String,
    val name: String,
    val type: String,          // "folder" | "file"
    val mimeType: String,      // e.g. "drive/folder", "video/mpeg"
    val parentId: String,
    val size: Long,
    val encrypted: Boolean,
    val updatedAt: String? = null,
)

@Serializable
data class TeldriveFilePage(
    val items: List<TeldriveFile> = emptyList(),
    val meta: TeldriveMeta? = null,
)

@Serializable
data class TeldriveMeta(
    val count: Int = 0,
    val totalPages: Int = 0,
    val currentPage: Int = 0,
)
