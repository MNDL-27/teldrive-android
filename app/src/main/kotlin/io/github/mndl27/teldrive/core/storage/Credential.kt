package io.github.mndl27.teldrive.core.storage

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface Credential {
    @Serializable
    @SerialName("token_pair")
    data class TokenPair(
        val accessToken: String,
        val refreshToken: String? = null,
        val expiresAtEpochMs: Long? = null,
    ) : Credential {
        override fun toString() = "TokenPair([redacted])"
    }

    @Serializable
    @SerialName("api_key")
    data class ApiKey(val apiKey: String) : Credential {
        override fun toString() = "ApiKey([redacted])"
    }
}

@Serializable
internal data class StoredCredentials(
    val credentials: Map<String, Credential> = emptyMap(),
    val generations: Map<String, Long> = emptyMap(),
)
