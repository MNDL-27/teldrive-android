package io.github.mndl27.teldrive.core.network

import io.github.mndl27.teldrive.core.storage.Credential

/** Result of a single attempt to exchange a refresh token for a rotated [Credential.TokenPair]. */
sealed interface TokenRefreshResult {
    data class Success(val credential: Credential.TokenPair) : TokenRefreshResult

    /** The server rejected the refresh token; the credential must be cleared. */
    data object Rejected : TokenRefreshResult

    /** Transport failure (including `IOException`); `D-10` still clears the rejected credential. */
    data object Failed : TokenRefreshResult
}

/**
 * Exchanges a Teldrive `2.0.14` refresh token for a rotated token pair.
 *
 * Lives in `core/network/` so [io.github.mndl27.teldrive.core.network.interceptors.AuthInterceptor]
 * can serialize `401` refreshes without importing generated OpenAPI types (`ARCH-01`). The
 * implementation runs off the authenticated client so a refreshed call can never re-enter the
 * interceptor.
 */
interface TokenRefreshGateway {
    suspend fun refresh(
        baseUrl: String,
        allowCleartext: Boolean,
        refreshToken: String,
    ): TokenRefreshResult
}
