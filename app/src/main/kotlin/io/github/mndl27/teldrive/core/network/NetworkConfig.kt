package io.github.mndl27.teldrive.core.network

import okhttp3.HttpUrl

/**
 * Shared HTTP defaults and the audited Teldrive `2.0.14` contract boundary.
 *
 * The constants here are the single source of truth for the base HTTP client configured by
 * [io.github.mndl27.teldrive.di.DefaultAppContainer] (decision `D-22`).
 *
 * ## Teldrive `2.0.14` contract (`D-15`)
 *
 * The vendored `api/teldrive.openapi.yaml` is the byte-exact upstream document for Teldrive
 * `2.0.14`. The upstream server no longer exposes the `v1.8.3` prototype routes, so the endpoints
 * below are the ones Phases 2-4 must target:
 *
 * - Health and version probing: `GET /health/live` and `GET /health/ready`. The liveness response
 *   carries `HealthStatus.version`, which is the value compared against the supported Teldrive
 *   release. The `v1.8.3` `GET /api/version` endpoint does not exist in `2.0.14`.
 * - Telegram QR sign-in: `POST /v1/auth/telegram/qr/start` starts the flow and `POST
 *   /v1/auth/telegram/qr/poll` polls it. Polling answers HTTP `202` while the sign-in is pending
 *   and HTTP `200` with the token pair once it succeeds. The generated poll method binds only the
 *   `200` body, so the status-code branching stays behind a manual adapter in the phase that owns
 *   it.
 * - Streaming downloads: `GET /v1/files/{fileId}/content/{fileName}`. The generated download method
 *   omits Retrofit's `@Streaming` marker, so streaming stays behind a manual adapter.
 *
 * `ApiResult` response wrappers and the endpoint adapters themselves belong to their planned later
 * phases; this object only records where their boundaries are.
 *
 * ## Redirect policy
 *
 * The unauthenticated base client follows redirects. The runtime and health probe clients disable
 * automatic redirects so requests cannot forward credentials or bypass setup confirmation.
 */
object NetworkConfig {

    /**
     * Reserved, non-resolvable base URL used when no server has been configured yet.
     *
     * The `.invalid` TLD is reserved by RFC 2606 and can never resolve, so a request built from
     * this placeholder fails fast instead of reaching a real host.
     */
    const val PLACEHOLDER_BASE_URL = "https://placeholder.invalid/"
    const val AUTHENTICATED_BASE_URL = "${PLACEHOLDER_BASE_URL}api/"
    const val PROBE_TIMEOUT_SECONDS = 10L

    fun isUnauthenticatedApiRoute(path: String): Boolean =
        path == "/health/live" ||
            path == "/health/ready" ||
            path == "/v1/auth/refresh" ||
            path.startsWith("/v1/auth/telegram/") ||
            path.startsWith("/v1/auth/cookie/") ||
            path.startsWith("/v1/public/") ||
            path == "/version" ||
            path == "/auth/ws" ||
            path == "/auth/login" ||
            path.startsWith("/shares/")

    /**
     * Canonical `scheme://host[:port]` identity of this URL.
     *
     * Both [io.github.mndl27.teldrive.core.network.interceptors.AuthInterceptor] and the `1.8.3`
     * repository bind `LegacySessionCookie` credentials to this key, so scheme, host casing, IPv6
     * brackets, and default ports normalize identically on both sides.
     */
    internal fun HttpUrl.originKey(): String =
        newBuilder()
            .encodedPath("/")
            .query(null)
            .fragment(null)
            .build()
            .toString()
            .removeSuffix("/")

    /** Connect timeout for new connections, in seconds. */
    const val CONNECT_TIMEOUT_SECONDS = 15L

    /** Read timeout for individual I/O operations, in seconds. */
    const val READ_TIMEOUT_SECONDS = 30L

    /** Write timeout for individual I/O operations, in seconds. */
    const val WRITE_TIMEOUT_SECONDS = 30L

    /**
     * Header names whose values must never reach a debug log.
     *
     * Redaction is case-insensitive on the OkHttp side, so the canonical spellings are listed here
     * and applied verbatim to the logging interceptor.
     */
    val REDACTED_HEADERS = setOf("Authorization", "X-Api-Key", "Cookie", "Set-Cookie")

    /**
     * Builds the `User-Agent` sent with every request.
     *
     * @param versionName the application version name, e.g. `0.2.0`.
     */
    fun userAgent(versionName: String): String = "TeldriveAndroid/$versionName"
}
