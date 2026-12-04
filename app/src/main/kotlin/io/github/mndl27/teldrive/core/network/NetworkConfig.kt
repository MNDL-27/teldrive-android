package io.github.mndl27.teldrive.core.network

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
 * Phase 1's base client carries unauthenticated traffic only and follows redirects per `D-22`.
 * Before Phase 2 attaches an API key or a bearer token, the authenticated client must be derived
 * separately with `followRedirects(false)` and `followSslRedirects(false)`. When an endpoint
 * genuinely requires a redirect, the response location is resolved and reissued only if its scheme,
 * host and port match the origin the credential was configured for. Phase 2 exercises cross-origin
 * and HTTPS-to-HTTP responses in JVM tests before credentials are enabled on that path. OkHttp
 * strips `Authorization` automatically when the origin changes but retains `X-Api-Key`, so the API
 * key needs its own guard.
 */
object NetworkConfig {

    /**
     * Reserved, non-resolvable base URL used when no server has been configured yet.
     *
     * The `.invalid` TLD is reserved by RFC 2606 and can never resolve, so a request built from
     * this placeholder fails fast instead of reaching a real host.
     */
    const val PLACEHOLDER_BASE_URL = "https://placeholder.invalid/"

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
