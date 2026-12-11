package io.github.mndl27.teldrive.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
internal data class LegacyWsClientMessage(
    val authType: String,
    val message: String,
    val password: String? = null,
)

@Serializable
internal data class LegacyWsServerMessage(
    val type: String,
    val payload: JsonObject? = null,
    val message: String? = null,
)

@Serializable
internal data class LegacySessionResponse(val name: String? = null, val userName: String? = null)
