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

    /**
     * Teldrive 1.8.3 session cookie, bound to the origin that issued it.
     *
     * [boundOrigin] is the canonical `scheme://host:port` of the server that minted the cookie, so
     * a credential can never be replayed against a different origin even if the profile is
     * re-pointed at the same path on another host.
     */
    @Serializable
    @SerialName("legacy_cookie")
    data class LegacySessionCookie(
        val accessToken: String,
        val boundOrigin: String,
        val apiFamily: ServerApiFamily = ServerApiFamily.Legacy183,
    ) : Credential {
        override fun toString() = "LegacySessionCookie([redacted])"
    }
}

@Serializable
internal data class StoredCredentials(
    val credentials: Map<String, Credential> = emptyMap(),
    val generations: Map<String, Long> = emptyMap(),
)
