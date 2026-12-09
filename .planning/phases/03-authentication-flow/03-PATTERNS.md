# Phase 3: Authentication Flow - Pattern Map

**Mapped:** 2026-12-08
**Files analyzed:** 32 (16 modified / replaced, 16 new)
**Analogs found:** 28 / 32 (4 subsystems have new-to-codebase primitives noted under `## No Analog Found`)

---

## File Classification

| New/Modified File | Status | Role | Data Flow | Closest Analog (git-tracked) | Match Quality |
|-------------------|--------|------|-----------|------------------------------|---------------|
| `app/build.gradle.kts` | modified | config | build-config | `app/build.gradle.kts` + `gradle/libs.versions.toml` | exact |
| `app/src/main/res/values/strings.xml` | modified | config | resource-catalog | `app/src/main/res/values/strings.xml` | exact |
| `app/src/main/kotlin/io/github/mndl27/teldrive/core/storage/Credential.kt` | modified | model | file-I/O (encrypted) | `app/src/main/kotlin/io/github/mndl27/teldrive/core/storage/Credential.kt` | exact |
| `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/NetworkConfig.kt` | modified | config | request-response | `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/NetworkConfig.kt` | exact |
| `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/TokenRefreshGateway.kt` | new | service-port | request-response | `app/src/main/kotlin/io/github/mndl27/teldrive/core/dispatchers/DispatcherProvider.kt` | role-match |
| `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/interceptors/AuthInterceptor.kt` | modified | middleware | request-response | `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/interceptors/AuthInterceptor.kt` | exact |
| `app/src/main/kotlin/io/github/mndl27/teldrive/core/session/SessionManager.kt` | modified | store | event-driven | `app/src/main/kotlin/io/github/mndl27/teldrive/core/session/SessionManager.kt` | exact |
| `app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/QrCodeEncoder.kt` | new | utility | transform | `app/src/main/kotlin/io/github/mndl27/teldrive/core/dispatchers/DispatcherProvider.kt` | partial (dispatcher) / none (ZXing) |
| `app/src/main/kotlin/io/github/mndl27/teldrive/data/model/AuthModels.kt` | new | model | transform | `app/src/main/kotlin/io/github/mndl27/teldrive/data/repository/ServerHealthRepository.kt` (lines 27-63) | role-match |
| `app/src/main/kotlin/io/github/mndl27/teldrive/data/remote/ModernAuthManualApi.kt` | new | service-client | request-response | `app/src/main/kotlin/io/github/mndl27/teldrive/data/remote/LegacyVersionApi.kt` | exact |
| `app/src/main/kotlin/io/github/mndl27/teldrive/data/remote/LegacyAuthApi.kt` | new | service-client | request-response | `app/src/main/kotlin/io/github/mndl27/teldrive/data/remote/LegacyVersionApi.kt` | exact |
| `app/src/main/kotlin/io/github/mndl27/teldrive/data/remote/LegacyWsProtocol.kt` | new | model/codec | streaming | `app/src/main/kotlin/io/github/mndl27/teldrive/data/remote/LegacyVersionApi.kt` (line 11) | partial (DTO) / none (WS frames) |
| `app/src/main/kotlin/io/github/mndl27/teldrive/data/repository/ModernAuthRepository.kt` | new | service | request-response | `app/src/main/kotlin/io/github/mndl27/teldrive/data/repository/ServerHealthRepository.kt` | exact |
| `app/src/main/kotlin/io/github/mndl27/teldrive/data/repository/LegacyAuthRepository.kt` | new | service | streaming + request-response | `app/src/main/kotlin/io/github/mndl27/teldrive/data/repository/ServerHealthRepository.kt` | role-match (HTTP) / none (WebSocket) |
| `app/src/main/kotlin/io/github/mndl27/teldrive/di/AppContainer.kt` | modified | provider | dependency-graph | `app/src/main/kotlin/io/github/mndl27/teldrive/di/AppContainer.kt` | exact |
| `app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt` | modified | provider | dependency-graph | `app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt` | exact |
| `app/src/main/kotlin/io/github/mndl27/teldrive/feature/auth/LoginPlaceholderScreen.kt` | removed/replaced | component | event-driven | `app/src/main/kotlin/io/github/mndl27/teldrive/feature/auth/LoginPlaceholderScreen.kt` | exact (retire) |
| `app/src/main/kotlin/io/github/mndl27/teldrive/feature/auth/LoginViewModel.kt` | new | controller | event-driven | `app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupViewModel.kt` | exact |
| `app/src/main/kotlin/io/github/mndl27/teldrive/feature/auth/LoginScreen.kt` | new | component | event-driven | `app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt` | exact |
| `app/src/main/kotlin/io/github/mndl27/teldrive/feature/files/FilesPlaceholderViewModel.kt` | new | controller | event-driven | `app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupViewModel.kt` | exact |
| `app/src/main/kotlin/io/github/mndl27/teldrive/feature/files/FilesPlaceholderScreen.kt` | modified | component | event-driven | `app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt` | exact |
| `app/src/main/kotlin/io/github/mndl27/teldrive/navigation/TeldriveNavHost.kt` | modified | route | event-driven | `app/src/main/kotlin/io/github/mndl27/teldrive/navigation/TeldriveNavHost.kt` | exact |
| `app/src/test/kotlin/io/github/mndl27/teldrive/data/repository/ModernAuthRepositoryTest.kt` | new | test | request-response | `app/src/test/kotlin/io/github/mndl27/teldrive/data/repository/ServerHealthRepositoryTest.kt` | exact |
| `app/src/test/kotlin/io/github/mndl27/teldrive/data/repository/LegacyAuthRepositoryTest.kt` | new | test | streaming + request-response | `app/src/test/kotlin/io/github/mndl27/teldrive/data/repository/ServerHealthRepositoryTest.kt` | role-match (HTTP) / none (MockWebServer WS) |
| `app/src/test/kotlin/io/github/mndl27/teldrive/core/ui/QrCodeEncoderTest.kt` | new | test | transform | `app/src/test/kotlin/io/github/mndl27/teldrive/core/storage/CredentialStoreTest.kt` (dispatcher harness) | partial |
| `app/src/test/kotlin/io/github/mndl27/teldrive/feature/auth/LoginViewModelTest.kt` | new | test | event-driven | `app/src/test/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupViewModelTest.kt` | exact |
| `app/src/test/kotlin/io/github/mndl27/teldrive/feature/files/FilesPlaceholderViewModelTest.kt` | new | test | event-driven | `app/src/test/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupViewModelTest.kt` | exact |
| `app/src/test/kotlin/io/github/mndl27/teldrive/core/network/interceptors/AuthInterceptorTest.kt` | modified | test | request-response | `app/src/test/kotlin/io/github/mndl27/teldrive/core/network/interceptors/AuthInterceptorTest.kt` | exact |
| `app/src/test/kotlin/io/github/mndl27/teldrive/core/storage/CredentialStoreTest.kt` | modified | test | file-I/O | `app/src/test/kotlin/io/github/mndl27/teldrive/core/storage/CredentialStoreTest.kt` | exact |
| `app/src/test/kotlin/io/github/mndl27/teldrive/core/session/SessionManagerTest.kt` | modified | test | event-driven | `app/src/test/kotlin/io/github/mndl27/teldrive/core/session/SessionManagerTest.kt` | exact |
| `app/src/test/kotlin/io/github/mndl27/teldrive/navigation/TeldriveNavHostPolicyTest.kt` | modified | test | event-driven | `app/src/test/kotlin/io/github/mndl27/teldrive/navigation/TeldriveNavHostPolicyTest.kt` | exact |
| `app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt` | modified | test | request-response | `app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt` | exact |

---

## Pattern Assignments

### 1. Build & Copy Configuration

#### `app/build.gradle.kts` (config, build-config)

**Analog:** `app/build.gradle.kts` + `gradle/libs.versions.toml`

**Staged dependency pin** (`gradle/libs.versions.toml` lines 44, 95-96):
```toml
zxing = "3.5.4"
...
# Phase 3 — QR code matrix rendering.
zxing-core = { group = "com.google.zxing", name = "core", version.ref = "zxing" }
```

**Dependencies block to extend** (`app/build.gradle.kts` lines 296-328):
```kotlin
dependencies {
    implementation(libs.androidx.core.ktx)
    ...
    implementation(libs.androidx.datastore.tink)
    implementation(libs.tink.android)
    // Add implementation(libs.zxing.core) here
```

**Formatting & FOSS checks enforced by build** (`app/build.gradle.kts` lines 86, 249-278):
- Format style: `ktfmt { kotlinLangStyle() }` (4-space indents, Kotlin lang style).
- Runtime dependency gate: `verifyFossDependencies` rejects `com.google.android.gms`, `com.google.firebase`, `com.google.android.play` (note `zxing-core` has zero non-test transitive deps).

---

#### `app/src/main/res/values/strings.xml` (config, resource-catalog)

**Analog:** `app/src/main/res/values/strings.xml`

**Naming, punctuation, and format-arg conventions** (`app/src/main/res/values/strings.xml` lines 4-47):
```xml
    <string name="setup_edit_title">Change server</string>
    ...
    <string name="setup_error_dns">Couldn’t find the server. Check the hostname and your network connection.</string>
    ...
    <string name="setup_error_not_found">The Teldrive setup endpoints returned HTTP 404. Check the server address and reverse proxy, including any subpath. Setup supports Teldrive %1$s and Teldrive %2$s or later.</string>
    ...
    <string name="session_loading">Restoring session…</string>
    <string name="login_title">Sign in to Teldrive</string>
    <string name="login_version">Teldrive version</string>
    <string name="login_session_expired">Session expired — sign in again</string>
    <string name="files_title">Files</string>
    <string name="files_placeholder">Your server is connected. File browsing will be available in a later release.</string>
```
- Reuse existing `setup_edit_title` ("Change server"), `setup_server_url` ("Server URL"), `login_title`, `login_version`, `login_session_expired`, `files_title`, `files_placeholder`.
- Use `login_*` prefix for login UI copy and `files_*` prefix for `FilesPlaceholderScreen` UAT copy; use typographic apostrophe `’`, ellipsis `…`, em-dash `—`, and positional `%1$s` to match `03-UI-SPEC.md` Copywriting Contract (lines 182-236).

---

### 2. Core Storage, Network, Session, and QR Utilities

#### `core/storage/Credential.kt` (model, file-I/O encrypted)

**Analog:** `app/src/main/kotlin/io/github/mndl27/teldrive/core/storage/Credential.kt` (lines 6-23) + `ServerProfile.kt` (lines 18-22)

**Polymorphic sealed schema with redacted `toString()`** (`Credential.kt` lines 6-23):
```kotlin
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
```
- Add `@Serializable @SerialName("legacy_cookie") data class LegacySessionCookie(val accessToken: String, val boundOrigin: String, val apiFamily: ServerApiFamily = ServerApiFamily.Legacy183) : Credential` with `override fun toString() = "LegacySessionCookie([redacted])"` (`D-12`).
- Note `ServerApiFamily` is already `@Serializable` in the same package (`core/storage/ServerProfile.kt` lines 18-22).

---

#### `core/network/NetworkConfig.kt` (config, request-response)

**Analog:** `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/NetworkConfig.kt` (lines 42-69)

**Route allowlist & header redaction** (`NetworkConfig.kt` lines 42-53, 69):
```kotlin
    const val PLACEHOLDER_BASE_URL = "https://placeholder.invalid/"
    const val AUTHENTICATED_BASE_URL = "${PLACEHOLDER_BASE_URL}api/"
    const val PROBE_TIMEOUT_SECONDS = 10L

    fun isUnauthenticatedApiRoute(path: String): Boolean =
        path == "/health/live" ||
            path == "/health/ready" ||
            path == "/v1/auth/refresh" ||
            path.startsWith("/v1/auth/telegram/") ||
            path.startsWith("/v1/auth/cookie/") ||
            path.startsWith("/v1/public/")
...
    val REDACTED_HEADERS = setOf("Authorization", "X-Api-Key", "Cookie", "Set-Cookie")
```
- Extend `isUnauthenticatedApiRoute` with `path == "/version" || path == "/auth/ws" || path == "/auth/login" || path.startsWith("/shares/")` for `1.8.3` unauthenticated routes (`D-12`).
- Keep canonical origin helper `internal fun HttpUrl.originKey(): String` alongside `HttpUrl.isSameOrigin` or in `core/network/` so `LegacyAuthRepository` and `AuthInterceptor` share exact scheme/host/port normalization.

---

#### `core/network/TokenRefreshGateway.kt` (service-port, request-response)

**Analog:** `app/src/main/kotlin/io/github/mndl27/teldrive/core/dispatchers/DispatcherProvider.kt` (lines 16-26)

**Pure `core/` abstraction decoupling `AuthInterceptor` from `data.remote.generated` (`ARCH-01`)** (`DispatcherProvider.kt` lines 16-26):
```kotlin
interface DispatcherProvider {

    /** Dispatcher for blocking I/O such as disk and network calls. */
    val io: CoroutineDispatcher

    /** Dispatcher for CPU-bound work such as parsing and mapping payloads. */
    val default: CoroutineDispatcher

    /** Dispatcher bound to the Android main thread. */
    val main: CoroutineDispatcher
}
```
- Follow this zero-`data/`-import interface pattern in `core/network/TokenRefreshGateway.kt`: declare a sealed result (`Success(val credential: Credential.TokenPair)`, `Rejected`, `Failed`) and `suspend fun refresh(baseUrl: String, allowCleartext: Boolean, refreshToken: String): TokenRefreshResult`. Implementation lives in `data/repository/ModernAuthRepository.kt` so `AuthInterceptor` satisfies `ArchitectureImportGuardTest` (`ARCH-01`).

---

#### `core/network/interceptors/AuthInterceptor.kt` (middleware, request-response)

**Analog:** `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/interceptors/AuthInterceptor.kt` (lines 13-71) + `DynamicBaseUrlInterceptor.kt` (lines 29-31, 51-52)

**Imports & constructor pattern** (`AuthInterceptor.kt` lines 1-14):
```kotlin
package io.github.mndl27.teldrive.core.network.interceptors

import io.github.mndl27.teldrive.core.network.NetworkConfig
import io.github.mndl27.teldrive.core.session.ActiveRequestSnapshot
import io.github.mndl27.teldrive.core.session.SessionManager
import io.github.mndl27.teldrive.core.storage.Credential
import java.io.IOException
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(private val sessionManager: SessionManager) : Interceptor {
```
- Accept an optional `tokenRefreshGateway: TokenRefreshGateway? = null` (and own a `private val refreshMutex = Mutex()`) so existing 1-arg tests in `AuthInterceptorTest` stay source-compatible while `DefaultAppContainer` wires `ModernAuthRepository` as `TokenRefreshGateway`.

**Origin/route guard & caller-header bypass** (`AuthInterceptor.kt` lines 15-31):
```kotlin
        val request = chain.request()
        val snapshot = request.tag(ActiveRequestSnapshot::class.java)
        val profile = snapshot?.profile ?: return chain.proceed(request)
        val credential = snapshot.credential ?: return chain.proceed(request)
        val base = profile.baseUrl.toHttpUrlOrNull() ?: return chain.proceed(request)
        val apiPrefix = base.encodedPath.trimEnd('/') + "/api"
        if (!base.isSameOrigin(request.url) || !request.url.encodedPath.startsWith("$apiPrefix/")) {
            return chain.proceed(request)
        }
        val route = request.url.encodedPath.removePrefix(apiPrefix)
        if (
            NetworkConfig.isUnauthenticatedApiRoute(route) ||
                request.header("Authorization") != null ||
                request.header("X-Api-Key") != null
        ) {
            return chain.proceed(request)
        }
```
- Add `request.header("Cookie") != null` to the caller-header bypass (`D-12`).

**Header injection & header-safety catch** (`AuthInterceptor.kt` lines 33-49):
```kotlin
        val outgoing =
            request
                .newBuilder()
                .apply {
                    try {
                        when (credential) {
                            is Credential.TokenPair ->
                                header("Authorization", "Bearer ${credential.accessToken}")
                            is Credential.ApiKey -> header("X-Api-Key", credential.apiKey)
                        }
                    } catch (_: IllegalArgumentException) {
                        throw IOException(
                            "Stored Teldrive credential is not a valid HTTP header value",
                        )
                    }
                }
                .build()
```
- Extend `when (credential)` for `Credential.LegacySessionCookie`: enforce `profile.apiFamily == ServerApiFamily.Legacy183`, `credential.apiFamily == ServerApiFamily.Legacy183`, `credential.boundOrigin == base.originKey()`, and `;` / `,` absence before `.header("Cookie", "access_token=${credential.accessToken}")` (`D-12`); enforce `profile.apiFamily == ServerApiFamily.Modern` on `TokenPair` / `ApiKey` so modern credentials are never sent to a `Legacy183` server either.

**`401` handling & `Closable` / exception safety** (`AuthInterceptor.kt` lines 50-70):
```kotlin
        val response = chain.proceed(outgoing)
        if (response.code == 401) {
            try {
                runBlocking {
                    sessionManager.onUnauthorized(
                        profile.profileId,
                        credential,
                        snapshot.credentialGeneration,
                        snapshot.profileGeneration,
                    )
                }
            } catch (e: Exception) {
                response.close()
                if (e is IOException) throw e
                if (e is InterruptedException)
                    throw IOException("Session invalidation interrupted", e)
                throw e
            }
        }
        return response
```
- Preserve this exact `response.close()` and `InterruptedException` -> `IOException` translation pattern around `runBlocking` when adding serialized `refreshMutex.withLock` + single retry (`D-10`), and always `response.close()` before executing the single retry call (`StrictMode.VmPolicy`).

---

#### `core/session/SessionManager.kt` (store, event-driven)

**Analog:** `app/src/main/kotlin/io/github/mndl27/teldrive/core/session/SessionManager.kt` (lines 61-133)

**Mutex + NonCancellable refresh discipline** (`SessionManager.kt` lines 83-133):
```kotlin
    suspend fun saveCredential(
        profileId: String,
        expectedProfileGeneration: Long,
        credential: Credential,
    ): Boolean =
        withContext(dispatchers.io) {
            sessionMutex.withLock {
                val current = profileStore.readSnapshot()
                if (
                    current.profile?.profileId != profileId ||
                        current.generation != expectedProfileGeneration
                ) {
                    return@withLock false
                }
                try {
                    credentialStore.save(profileId, credential)
                    consumeSessionExpiredNotice()
                    true
                } finally {
                    withContext(NonCancellable) { refresh() }
                }
            }
        }

    suspend fun onUnauthorized(
        profileId: String,
        sentCredential: Credential,
        expectedCredentialGeneration: Long,
        expectedProfileGeneration: Long,
    ) =
        withContext(dispatchers.io) {
            sessionMutex.withLock {
                val current = profileStore.readSnapshot()
                if (
                    current.profile?.profileId == profileId &&
                        current.generation == expectedProfileGeneration
                ) {
                    val cleared =
                        credentialStore.clearIfMatches(
                            profileId,
                            sentCredential,
                            expectedCredentialGeneration,
                        )
                    if (cleared) refresh(expired = true)
                }
            }
        }

    fun consumeSessionExpiredNotice() {
        projection.update { it.copy(notice = false) }
    }
```
- Copy this exact `withContext(dispatchers.io)` + `sessionMutex.withLock` + `try { ... } finally { withContext(NonCancellable) { refresh() } }` structure for `signOut(profileId: String = DEFAULT_PROFILE_ID)` (clears credential only + `consumeSessionExpiredNotice()`) and `resetServer(profileId: String = DEFAULT_PROFILE_ID)` (clears credential + clears profile + `consumeSessionExpiredNotice()`) (`D-13`).

---

#### `core/ui/QrCodeEncoder.kt` (utility, transform)

**Analog:** `app/src/main/kotlin/io/github/mndl27/teldrive/core/dispatchers/DispatcherProvider.kt` (lines 16-26) for off-main-thread dispatch; **No Analog Found** for ZXing `BitMatrix` / `ImageBitmap` generation (use `03-RESEARCH.md` Pattern 4 & Code Example 3).

**Off-main-thread dispatcher signature** (`DispatcherProvider.kt` lines 21-23):
```kotlin
    /** Dispatcher for CPU-bound work such as parsing and mapping payloads. */
    val default: CoroutineDispatcher
```
- Keep pure-Kotlin `BitMatrix` encoding (`QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)`) callable on JVM unit tests (`QrCodeEncoderTest`), and convert `BitMatrix` to `ImageBitmap` via `Bitmap.createBitmap(..., Bitmap.Config.ARGB_8888)` / `asImageBitmap()` inside `withContext(dispatchers.default)`.

---

### 3. Data Tier (Models, Remote APIs, Repositories)

#### `data/model/AuthModels.kt` (model, transform)

**Analog:** `app/src/main/kotlin/io/github/mndl27/teldrive/data/repository/ServerHealthRepository.kt` (lines 27-63)

**Sealed result & error classification models** (`ServerHealthRepository.kt` lines 27-63):
```kotlin
sealed interface ProbeResult {
    data class Ok(val version: String, val apiFamily: ServerApiFamily) : ProbeResult

    data class Warning(
        val version: String?,
        val isDegraded: Boolean,
        val isUnknownVersion: Boolean,
    ) : ProbeResult

    data class RedirectSuggested(val canonicalBaseUrl: String) : ProbeResult

    data class Error(val error: ProbeError) : ProbeResult
}

sealed interface ProbeError {
    data class IncompatibleVersion(val actualVersion: String, val minVersion: String) : ProbeError
    ...
    data object DnsFailure : ProbeError
    data object ConnectionRefused : ProbeError
    data object Timeout : ProbeError
    data class TlsCertificateError(val isLocalHost: Boolean) : ProbeError
    data object BlockedRedirect : ProbeError
    data object CleartextConsentRequired : ProbeError
    data class OtherHttpOrNetwork(val statusCode: Int? = null) : ProbeError
}
```
- Model Phase 3 domain enums/sealed hierarchies here (free of any `data.remote.generated` imports per `ARCH-01`): `PersonalCredentialType` (`ApiKey`, `BearerJwt`), `AuthQrEvent` / `AuthQrSessionState`, `AuthVerifyResult`, `AuthFailure` (`InvalidCredential`, `InvalidTwoFactorPassword`, `QrExpired`, `ConnectionLost`, `BlockedRedirect`, `TlsError`, `NetworkError`, `StorageError`, etc.), `VerifiedSessionUser` (`displayName`, `username`).

---

#### `data/remote/ModernAuthManualApi.kt` (service-client, request-response)

**Analog:** `app/src/main/kotlin/io/github/mndl27/teldrive/data/remote/LegacyVersionApi.kt` (lines 1-11)

**Manual Retrofit interface & DTO placement inside `data/remote/`** (`LegacyVersionApi.kt` lines 1-11):
```kotlin
package io.github.mndl27.teldrive.data.remote

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.GET

internal interface LegacyVersionApi {
    @GET("version") suspend fun version(): Response<LegacyVersionResponse>
}

@Serializable internal data class LegacyVersionResponse(val version: String)
```
- Define `internal interface ModernAuthManualApi` with:
  - `@POST("v1/auth/telegram/qr/poll") suspend fun telegramQrPollRaw(@Header("Idempotency-Key") idempotencyKey: String, @Body request: TelegramQRLoginPollRequest): Response<ResponseBody>`
  - `@GET("v1/me") suspend fun verifyBearer(@Header("Authorization") authorization: String): Response<UserProfile>`
  - `@GET("v1/me") suspend fun verifyApiKey(@Header("X-Api-Key") apiKey: String): Response<UserProfile>`
- Note: Importing `TelegramQRLoginPollRequest` and `UserProfile` (`data.remote.generated.model.*`) is permitted here because this file is under `/io/github/mndl27/teldrive/data/` (`ArchitectureImportGuardTest.kt` lines 79-80).

---

#### `data/remote/LegacyAuthApi.kt` (service-client, request-response)

**Analog:** `app/src/main/kotlin/io/github/mndl27/teldrive/data/remote/LegacyVersionApi.kt` (lines 1-11)

- Define `internal interface LegacyAuthApi` inside `data/remote/` targeting Teldrive `1.8.3` routes relative to `AUTHENTICATED_BASE_URL` (`${PLACEHOLDER_BASE_URL}api/`):
  - `@POST("auth/login") suspend fun login(@Body session: JsonObject): Response<ResponseBody>` (returns `204` + `Set-Cookie: access_token=...`)
  - `@GET("files") suspend fun checkFilesSession(@Query("page") page: Int = 1, @Query("limit") limit: Int = 1): Response<ResponseBody>` (returns `200` or `401`)
  - `@GET("auth/session") suspend fun session(): Response<LegacySessionResponse>` (optional best-effort profile metadata; returns `200` or `204`)
  - `@POST("auth/logout") suspend fun logout(): Response<ResponseBody>`
- Define `@Serializable internal data class LegacySessionResponse(val name: String? = null, val userName: String? = null)` alongside or in `LegacyWsProtocol.kt`.

---

#### `data/remote/LegacyWsProtocol.kt` (model/codec, streaming)

**Analog:** `app/src/main/kotlin/io/github/mndl27/teldrive/data/remote/LegacyVersionApi.kt` (line 11) for `@Serializable` data classes; **No Analog Found** for WebSocket framing (use `03-RESEARCH.md` Pattern 1B).

**`@Serializable` DTO style** (`LegacyVersionApi.kt` line 11):
```kotlin
@Serializable internal data class LegacyVersionResponse(val version: String)
```
- Define outgoing `LegacyWsClientMessage` (`authType`, `message`, `password`), incoming `LegacyWsServerMessage` (`type`, `payload: JsonElement?`, `message: String?`), and `LegacyWsQrPayload` (`token`) using `kotlinx.serialization.json`. Keep `SessionCreate` completion `payload` as `JsonObject` (checking non-blank `"session"`) so all 7 `ogen`-required fields pass through to `POST /api/auth/login` intact.

---

#### `data/repository/ModernAuthRepository.kt` (service, request-response)

**Analog:** `app/src/main/kotlin/io/github/mndl27/teldrive/data/repository/ServerHealthRepository.kt` (lines 65-165)

**Imports, dispatcher wrapping, and error classification** (`ServerHealthRepository.kt` lines 65-103):
```kotlin
class ServerHealthRepository(
    private val createProbeRetrofit: (String) -> Retrofit,
    private val dispatchers: DispatcherProvider,
) {
    suspend fun probe(
        normalized: NormalizedServerUrl,
        allowCleartext: Boolean = false,
    ): ProbeResult =
        withContext(dispatchers.io) {
            if (normalized.requiresCleartextConsent && !allowCleartext) {
                return@withContext ProbeResult.Error(ProbeError.CleartextConsentRequired)
            }
            try {
                ...
            } catch (_: SerializationException) {
                ProbeResult.Error(ProbeError.InvalidResponse)
            } catch (_: UnknownHostException) {
                ProbeResult.Error(ProbeError.DnsFailure)
            } catch (_: ConnectException) {
                ProbeResult.Error(ProbeError.ConnectionRefused)
            } catch (_: InterruptedIOException) {
                ProbeResult.Error(ProbeError.Timeout)
            } catch (_: SSLException) {
                ProbeResult.Error(ProbeError.TlsCertificateError(normalized.isLocalHost))
            } catch (_: CertPathValidatorException) {
                ProbeResult.Error(ProbeError.TlsCertificateError(normalized.isLocalHost))
            } catch (_: IOException) {
                ProbeResult.Error(ProbeError.OtherHttpOrNetwork())
            }
        }
```

**Response errorBody close & redirect check** (`ServerHealthRepository.kt` lines 146-165):
```kotlin
    private fun evaluateHttpFailure(
        response: Response<*>,
        normalized: NormalizedServerUrl,
    ): ProbeResult? {
        if (response.isSuccessful) return null
        response.errorBody()?.close()
        val status = response.code()
        if (status in 300..399) {
            ...
        }
        ...
    }
```
- Apply this exact `withContext(dispatchers.io)` + `response.body()?.use { ... }` / `response.errorBody()?.close()` + `3xx` redirect classification + transport-exception catch ladder (never swallowing `CancellationException`) to `ModernAuthRepository`.
- Implement `TokenRefreshGateway` inside `ModernAuthRepository` (or a dedicated class in `data/repository/`) using a clean `createRefreshRetrofit(baseUrl)` backed by `refreshOkHttpClient` (no `AuthInterceptor`, no `DynamicBaseUrlInterceptor`, `followRedirects(false)`), checking `profile.allowCleartext` / `HostClassifier.isLocalHost` before hitting the wire.
- Inject `pollIntervalMs: Long = 2_000L` and `clockMillis: () -> Long = System::currentTimeMillis` + `idempotencyKeyProvider: () -> String` so JVM unit tests run fast and deterministically.

---

#### `data/repository/LegacyAuthRepository.kt` (service, streaming + request-response)

**Analog:** `app/src/main/kotlin/io/github/mndl27/teldrive/data/repository/ServerHealthRepository.kt` (HTTP calls/error mapping); **No Analog Found** for `OkHttpClient.newWebSocket` + `WebSocketListener` (use `03-RESEARCH.md` Pattern 1B & Code Example 2).

- Reuse `ServerHealthRepository`'s `withContext(dispatchers.io)`, `response.errorBody()?.close()`, `3xx` blocked redirect check, and `IOException`/`SSLException`/`SerializationException` mapping for `POST /api/auth/login`, `GET /api/files?page=1&limit=1`, `GET /api/auth/session`, and `POST /api/auth/logout`.
- Use `okhttp3.Cookie.parseAll(response.raw().request.url, response.headers())` to extract `access_token` from `204 No Content`, reject `;`/`,`/control characters, and bind `boundOrigin = response.raw().request.url.originKey()` + `ServerApiFamily.Legacy183`.

---

### 4. Dependency Injection

#### `di/AppContainer.kt` (provider, dependency-graph)

**Analog:** `app/src/main/kotlin/io/github/mndl27/teldrive/di/AppContainer.kt` (lines 40-71)

**Interface contract pattern** (`AppContainer.kt` lines 40-52):
```kotlin
    val profileStore: ProfileStore
    val credentialStore: CredentialStore
    val sessionManager: SessionManager
    val serverHealthRepository: ServerHealthRepository
    val authenticatedOkHttpClient: OkHttpClient
    val probeOkHttpClient: OkHttpClient

    fun createProbeRetrofit(baseUrl: String): Retrofit

    fun createAuthenticatedRetrofit(): Retrofit

    fun <T> createAuthenticatedApi(serviceClass: Class<T>): T
```
- Expose `val modernAuthRepository: ModernAuthRepository`, `val legacyAuthRepository: LegacyAuthRepository`, and `val webSocketOkHttpClient: OkHttpClient` (plus `val qrCodeEncoder: QrCodeEncoder` or instantiate `QrCodeEncoder(dispatchers)`).

---

#### `di/DefaultAppContainer.kt` (provider, dependency-graph)

**Analog:** `app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt` (lines 88-173)

**Client builder & Retrofit creation pattern** (`DefaultAppContainer.kt` lines 88-113, 133-157):
```kotlin
    override val authenticatedOkHttpClient: OkHttpClient by lazy {
        baseClientBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor(DynamicBaseUrlInterceptor(sessionManager))
            .addInterceptor(AuthInterceptor(sessionManager))
            .withLogging()
            .build()
    }

    override val probeOkHttpClient: OkHttpClient by lazy {
        val timeout = NetworkConfig.PROBE_TIMEOUT_SECONDS
        baseClientBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            ...
            .withLogging()
            .build()
    }
```
- Construct:
  - `refreshOkHttpClient` (private): `baseClientBuilder().followRedirects(false).followSslRedirects(false).withLogging().build()` — NO `DynamicBaseUrlInterceptor` and NO `AuthInterceptor` (`D-10`, avoids `401` recursion & circular `lazy` initialization).
  - `webSocketOkHttpClient`: `authenticatedOkHttpClient.newBuilder().readTimeout(0, TimeUnit.MILLISECONDS).pingInterval(25, TimeUnit.SECONDS).build()` (shares `authenticatedOkHttpClient` pool, `CookieJar.NO_COOKIES`, `followRedirects(false)`, `DynamicBaseUrlInterceptor`, and logging).
  - `modernAuthRepository`: receives `::createAuthenticatedApi` (or `createAuthenticatedRetrofit()`), `::createRefreshRetrofit`, `json`, `dispatchers`. Pass `modernAuthRepository` into `AuthInterceptor(sessionManager, modernAuthRepository)`. (Order is acyclic: `refreshOkHttpClient` does not touch `authenticatedOkHttpClient` or `AuthInterceptor`!)
  - `legacyAuthRepository`: receives `webSocketOkHttpClient`, `createAuthenticatedApi<LegacyAuthApi>()`, `json`, `dispatchers`.

---

### 5. Feature ViewModels, Screens & Navigation

#### `feature/auth/LoginViewModel.kt` (controller, event-driven)

**Analog:** `app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupViewModel.kt` (lines 63-236)

**StateFlow, generation-guarded async Job, and cancellation pattern** (`ServerSetupViewModel.kt` lines 70-86, 153-194, 225-229):
```kotlin
    private val state = MutableStateFlow(ServerSetupUiState(...))
    val uiState = state.asStateFlow()

    private val events = Channel<SetupNavigationEvent>(Channel.BUFFERED)
    val navigationEvents = events.receiveAsFlow()
    private var activeProbeJob: Job? = null
    private var probeGeneration = 0L
    ...
    private fun probe(normalized: NormalizedServerUrl) {
        val generation = ++probeGeneration
        state.value = state.value.copy(isProbing = true, inlineError = null)
        activeProbeJob =
            viewModelScope.launch(dispatchers.main) {
                val result = serverHealthRepository.probe(...)
                if (generation != probeGeneration) return@launch
                ...
            }
    }
    ...
    private fun cancelActiveProbe() {
        probeGeneration++
        activeProbeJob?.cancel()
        activeProbeJob = null
    }
```
- Copy this exact generation-counter + `Job` cancellation + `viewModelScope.launch(dispatchers.main)` + `IOException` save failure handling (lines 201-223) structure for QR session start/poll/WebSocket/2FA/Key-or-Token verification.
- Override `onCleared()` to cancel the active QR job and close any active `1.8.3` WebSocket cleanly (`D-11`).
- Consume `sessionManager.consumeSessionExpiredNotice()` once captured into `LoginUiState.showSessionExpiredNotice` so the notice survives configuration rotation (`03-RESEARCH.md` Pitfall 7).

---

#### `feature/auth/LoginScreen.kt` (component, event-driven)

**Analog:** `app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt` (lines 51-283, 285-306) + `LoginPlaceholderScreen.kt` (lines 34-75)

**Layout, LTR URLs, inline error/loading & accessibility pattern** (`ServerSetupScreen.kt` lines 59-108, 126-162):
```kotlin
    ServerFlowLayout(modifier) {
        Text(
            stringResource(...),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        ...
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            OutlinedTextField(
                value = ...,
                onValueChange = ...,
                modifier = Modifier.fillMaxWidth().semantics { if (errorText != null) error(errorText) },
                enabled = ...,
                label = { Text(label) },
                isError = ...,
                textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                singleLine = true,
                keyboardOptions = ...,
                keyboardActions = KeyboardActions(onDone = { ... }),
            )
        }
        ...
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = ...,
                enabled = ...,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp).clearAndSetSemantics {},
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    ...,
                    Modifier.weight(1f, fill = false)
                        .then(if (isBusy) Modifier.announceChanges() else Modifier),
                )
            }
            TextButton(onClick = ..., modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text(...)
            }
        }
    }
```

**Notice card & `@PreviewLightDark` pattern** (`LoginPlaceholderScreen.kt` lines 41-57 & `ServerSetupScreen.kt` lines 285-306):
```kotlin
        if (showSessionExpiredNotice) {
            Card(
                modifier = Modifier.fillMaxWidth().announceChanges(),
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
            ) {
                Text(
                    stringResource(R.string.login_session_expired),
                    Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
```
- Retire `LoginPlaceholderScreen.kt` once `LoginScreen.kt` is wired in `TeldriveNavHost.kt`.
- Notice: Android `tg://` `Intent.ACTION_VIEW` + `ActivityNotFoundException` + `ClipDescription.EXTRA_IS_SENSITIVE` clipboard fallback have no existing analog in the codebase (see `## No Analog Found`).

---

#### `feature/files/FilesPlaceholderViewModel.kt` (controller, event-driven)

**Analog:** `app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupViewModel.kt` (lines 63-85, 153-194)

- Manage `FilesPlaceholderUiState(isCheckingSession, feedback, activeDialog)` with `MutableStateFlow` / `asStateFlow()`, dispatching `Verify session` (Modern `GET /v1/me` vs Legacy183 `GET /api/files?page=1&limit=1` + optional `GET /api/auth/session`), `Sign out` (best-effort logout for `TokenPair`/`LegacySessionCookie`, then `sessionManager.signOut()`), and `Reset server` (best-effort logout, then `sessionManager.resetServer()`).

---

#### `feature/files/FilesPlaceholderScreen.kt` (component, event-driven)

**Analog:** `app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt` (lines 59-163, 166-218) + existing `FilesPlaceholderScreen.kt` (lines 18-38)

- Keep `ServerFlowLayout` + `headlineSmall` `heading()` + `files_placeholder` body, then add:
  - Connected server summary `surfaceVariant` `Card` (`Server URL` LTR via `isolatedUrl`, optional `Teldrive version`, auth method summary: Telegram / API key / Bearer token — reusing pattern from `LoginPlaceholderScreen.kt` lines 58-70)
  - Inline verification feedback card (`surfaceVariant` on active / `errorContainer` on failure, `announceChanges()`)
  - Action `FlowRow(16.dp, 8.dp)` with `Verify session` `Button` (`16.dp` `CircularProgressIndicator(clearAndSetSemantics {})` + `Checking session…`), destructive `Sign out` `OutlinedButton` (`error` colors), and `Change server` `TextButton` (`48.dp` min height)
  - Material 3 `AlertDialog` confirmations for `Sign out` and `Change server` per `03-UI-SPEC.md` lines 235-236.

---

#### `navigation/TeldriveNavHost.kt` (route, event-driven)

**Analog:** `app/src/main/kotlin/io/github/mndl27/teldrive/navigation/TeldriveNavHost.kt` (lines 70-170)

**Server-keyed ViewModel & Nav3 entry pattern** (`TeldriveNavHost.kt` lines 80-95, 122-146):
```kotlin
                entry<AppRoute.Setup> { route ->
                    ...
                    val setup =
                        viewModel<ServerSetupViewModel>(key = "setup_${route.isEdit}") {
                            ServerSetupViewModel(...)
                        }
                    ...
                }
                entry<AppRoute.Login> {
                    val login = gate as? SessionState.NeedsAuth
                    if (login != null) {
                        // Replace remember { mutableStateOf(false) } + LoginPlaceholderScreen with:
                        // viewModel<LoginViewModel>(key = "login_${login.profile.profileId}_${login.profile.baseUrl}_${login.profile.apiFamily}")
                        // + LoginScreen(...)
                    }
                }
                entry<AppRoute.Files> {
                    // val authenticated = gate as? SessionState.Authenticated
                    // viewModel<FilesPlaceholderViewModel>(key = "files_${authenticated.profile.profileId}_${authenticated.profile.baseUrl}")
                    // + FilesPlaceholderScreen(...)
                }
```
- Note: Keep `reconcileNavigationStack` untouched unless testing reveals gaps — it already routes `NeedsServerSetup -> AppRoute.Setup()`, `NeedsAuth -> AppRoute.Login`, `Authenticated -> AppRoute.Files`, and preserves `AppRoute.Setup(isEdit = true)` above `AppRoute.Login` (`TeldriveNavHost.kt` lines 158-170).

---

### 6. Unit Tests (New & Extended)

#### `data/repository/ModernAuthRepositoryTest.kt` (test, request-response)

**Analog:** `app/src/test/kotlin/io/github/mndl27/teldrive/data/repository/ServerHealthRepositoryTest.kt` (lines 33-72, 155-194, 244-270, 292-299)

**`MockWebServer` setup & request assertions** (`ServerHealthRepositoryTest.kt` lines 34-40, 292-299):
```kotlin
    @Test
    fun probesConfiguredApiSubpathAndComparesVersionsWithoutOverflow() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val base = normalized(server.url("/Proxy%20Path").toString())
            ...
        }
    }

    private fun MockWebServer.assertProbeRequest(path: String) {
        val request = requireNotNull(takeRequest(2, TimeUnit.SECONDS))
        assertEquals("GET", request.method)
        assertEquals(path, request.target)
        assertNull(request.headers["Cookie"])
        assertNull(request.headers["Authorization"])
        assertNull(request.headers["X-Api-Key"])
    }
```
- Use `networkTestContainer(temporary)` (from `DynamicBaseUrlInterceptorTest.kt` lines 76-82) and `MockResponse.Builder()` to test `qr/start` (`201`), `qr/poll` (`202` pending -> updated `qrUrl` -> `password_required` -> `200` `TokenPair`, `410` expiry), `verify-password` (`200` / `401` / `410`), `Idempotency-Key` UUID header, `GET /v1/me` pre-save header selection (`X-Api-Key` vs `Authorization: Bearer`), and `TokenRefreshGateway.refresh`.

---

#### `data/repository/LegacyAuthRepositoryTest.kt` (test, streaming + request-response)

**Analog:** `app/src/test/kotlin/io/github/mndl27/teldrive/data/repository/ServerHealthRepositoryTest.kt` for HTTP `/api/auth/login`, `/api/files`, `/api/auth/session`, `/api/auth/logout`; **No Analog Found** for `MockResponse.Builder().webSocketUpgrade(WebSocketListener)` (use `03-RESEARCH.md` Validation Architecture & `okhttp3.mockwebserver3` `webSocketUpgrade`).

---

#### `core/ui/QrCodeEncoderTest.kt` (test, transform)

**Analog:** `app/src/test/kotlin/io/github/mndl27/teldrive/core/storage/CredentialStoreTest.kt` (lines 26-27) for `StandardTestDispatcher` + `testDispatchers(...)` harness (`StorageTestFixture.kt` lines 11-16); **No Analog Found** for ZXing `BitMatrix` assertions (test pure-Kotlin `encodeQrMatrix("tg://login?token=...")` width/height & dark/light module matrix on JVM without Android `Bitmap`).

---

#### `feature/auth/LoginViewModelTest.kt` & `feature/files/FilesPlaceholderViewModelTest.kt` (test, event-driven)

**Analog:** `app/src/test/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupViewModelTest.kt` (lines 150-237, 322-352)

**Container & dispatcher fixture + async state await** (`ServerSetupViewModelTest.kt` lines 187-237, 336-347):
```kotlin
    private fun container() =
        DefaultAppContainer(
            dispatchers =
                object : DispatcherProvider {
                    override val io = Dispatchers.IO
                    override val default = Dispatchers.Default
                    override val main = Dispatchers.Unconfined
                },
            debug = false,
            storageDirProvider = { temporary.root },
            aeadProvider = TestAeadProvider(),
        )
```
- Copy `CompletableDeferred` + `OkHttp EventListener.canceled` pattern (`ServerSetupViewModelTest.kt` lines 192-228) and `withTimeout(3000) { model.uiState.first { ... } }` to verify explicit tap-to-start QR, cancellation, expiry recovery, `API Key` vs `Bearer JWT` verification without saving on `401`/`403`, and `FilesPlaceholderViewModel` `Verify session` / `Sign out` / `Reset server`.

---

#### `core/network/interceptors/AuthInterceptorTest.kt` (modified test, request-response)

**Analog:** `app/src/test/kotlin/io/github/mndl27/teldrive/core/network/interceptors/AuthInterceptorTest.kt` (lines 28-88, 155-214)

- Reuse `networkTestContainer(temporary)`, `runtimeRequest(...)`, `install(session, ...)`, and `enqueueAndExecute(...)` to test:
  - `TokenPair` `401` -> single serialized `POST /v1/auth/refresh` -> `saveCredential` -> 1 retry succeeding `200` (`D-10`).
  - Concurrent `401`s sharing a single `POST /v1/auth/refresh` call (Case B in `03-RESEARCH.md` lines 394-395).
  - Refresh failure (`401`, `302`, `IOException`) or `ApiKey`/`LegacySessionCookie` `401` -> `onUnauthorized` clears matching credential & sets `sessionExpiredNotice` (`D-10`).
  - `LegacySessionCookie` injects `Cookie: access_token=...` ONLY on same-origin `Legacy183` `/api/` non-unauthenticated routes, never on `Modern` profiles or different origins (`D-12`).

---

#### `core/storage/CredentialStoreTest.kt`, `core/session/SessionManagerTest.kt`, `navigation/TeldriveNavHostPolicyTest.kt`, `di/DefaultAppContainerTest.kt` (modified tests)

**Analogs:** Each existing file is its own exact analog:
- `CredentialStoreTest.kt` (lines 25-56): add `Credential.LegacySessionCookie` to ciphertext-redaction + roundtrip + `clearIfMatches` assertions.
- `SessionManagerTest.kt` (lines 43-72, 148-201): add `signOut()` (preserves `ServerProfile`, clears credential, clears `sessionExpiredNotice`) and `resetServer()` (clears both, enters `NeedsServerSetup`).
- `TeldriveNavHostPolicyTest.kt` (lines 17-62): assert `NeedsAuth(profile, sessionExpiredNotice = true)` still maps to `AppRoute.Login` and `resetServer()` from `AppRoute.Files` collapses stack to `listOf(AppRoute.Setup())`.
- `DefaultAppContainerTest.kt` (lines 51-107): assert `webSocketOkHttpClient` disables redirects and has `readTimeoutMillis == 0` / `pingIntervalMillis == 25_000`, and `refreshOkHttpClient` (via `ModernAuthRepository` refresh test) disables redirects and never follows `302`.

---

## Shared Patterns

### 1. Strict `ARCH-01` & `ARCH-02` Boundary Guard
**Source:** `app/src/test/kotlin/io/github/mndl27/teldrive/architecture/ArchitectureImportGuardTest.kt` (lines 46-77, 113-119)
**Apply to:** Every file in `core/`, `di/`, `navigation/`, `feature/auth/`, and `feature/files/`
```kotlin
        const val GENERATED_PACKAGE_MARKER = "data.remote.generated"
        const val DATA_PACKAGE_PATH = "/io/github/mndl27/teldrive/data/"
        const val DEPRECATED_CRYPTO_PACKAGE = "androidx.security.crypto"
        const val DEPRECATED_CRYPTO_CLASS = "EncryptedSharedPreferences"
```
- Never import `io.github.mndl27.teldrive.data.remote.generated.*` outside `io/github/mndl27/teldrive/data/`. `AuthInterceptor` talks to `ModernAuthRepository` exclusively through `core/network/TokenRefreshGateway`.

### 2. No-Redirect, `CookieJar.NO_COOKIES`, Header Redaction & `StrictMode` Resource Closing
**Source:** `app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt` (lines 92-142) & `ServerHealthRepository.kt` (line 151)
**Apply to:** `AuthInterceptor`, `DefaultAppContainer`, `ModernAuthRepository`, `LegacyAuthRepository`
```kotlin
    override val authenticatedOkHttpClient: OkHttpClient by lazy {
        baseClientBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor(DynamicBaseUrlInterceptor(sessionManager))
            .addInterceptor(AuthInterceptor(sessionManager))
            .withLogging()
            .build()
    }
```
- Keep `CookieJar.NO_COOKIES` and `followRedirects(false)` / `followSslRedirects(false)` on all authenticated, refresh, and WebSocket clients.
- Close every manual `Response` / `ResponseBody` / `errorBody()` and `WebSocket` (`use {}` / `.close()`), since `TeldriveApp` enables `StrictMode.VmPolicy.detectLeakedClosableObjects()`.
- Override `toString()` to `"[redacted]"` on all `Credential` variants and keep `Authorization`, `X-Api-Key`, `Cookie`, `Set-Cookie` in `NetworkConfig.REDACTED_HEADERS`.

### 3. Generation-Checked Session Mutations
**Source:** `app/src/main/kotlin/io/github/mndl27/teldrive/core/session/SessionManager.kt` (lines 83-129)
**Apply to:** `SessionManager`, `AuthInterceptor`, `LoginViewModel`, `FilesPlaceholderViewModel`
- Capture `profileId` + `profileGeneration` before starting `LoginViewModel` credential verification or `AuthInterceptor` `401` refresh, and verify/save via `sessionManager.saveCredential(profileId, expectedProfileGeneration, credential)` so editing or resetting the server mid-flight cannot commit stale credentials.

### 4. Compose UI Layout, RTL URL Safety & TalkBack Semantics
**Source:** `app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/ServerFlowLayout.kt` (lines 27-53) & `feature/setup/ServerSetupScreen.kt` (lines 75-162)
**Apply to:** `LoginScreen.kt`, `FilesPlaceholderScreen.kt`
- Wrap screen content in `ServerFlowLayout` (`560.dp` max column width, `24.dp` padding, `imePadding()`, `WindowInsets.safeDrawing`, scrollable).
- Wrap URL/credential `OutlinedTextField`s in `CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr)` with `textDirection = TextDirection.Ltr`, and format URLs in body text with `isolatedUrl(isRtl)`.
- Enforce `Modifier.defaultMinSize(minHeight = 48.dp)` on every interactive control, `FlowRow(Arrangement.spacedBy(16.dp), Arrangement.spacedBy(8.dp))` on button pairs, `Modifier.clearAndSetSemantics {}` on `16.dp` inline `CircularProgressIndicator`s, and `Modifier.announceChanges()` on status/error cards and messages.

---

## No Analog Found

Files or subsystems with no close existing match in the codebase (planner should follow `03-RESEARCH.md` specifications directly):

| File / Subsystem | Role | Data Flow | Reason & Research Reference |
|------------------|------|-----------|-----------------------------|
| `data/remote/LegacyWsProtocol.kt` & WebSocket loop in `data/repository/LegacyAuthRepository.kt` | service / codec | streaming | No existing `OkHttpClient.newWebSocket` or `WebSocketListener` exists in the codebase; follow `03-RESEARCH.md` Pattern 1B (`{"authType":"qr"}` -> token/`"2FA required"`/`"success"` -> `POST /api/auth/login` `204` + `Cookie.parseAll`). |
| `core/ui/QrCodeEncoder.kt` | utility | transform | No existing ZXing `QRCodeWriter` or `BitMatrix`-to-`ImageBitmap` helper exists in the codebase; follow `03-RESEARCH.md` Pattern 4 & Code Example 3 (`DispatcherProvider.default`, `MARGIN = 0`, `FilterQuality.None` inside `#FFFFFF` `Surface`). |
| `feature/auth/LoginScreen.kt` (`tg://` `Intent.ACTION_VIEW` & `ClipDescription.EXTRA_IS_SENSITIVE` clipboard fallback) | component | event-driven | No existing external `Intent` launcher or `ClipboardManager` helper exists in the codebase; follow `03-RESEARCH.md` Code Example 4 & Security Domain (`tg` scheme validation before `startActivity`, `ActivityNotFoundException` inline fallback, `EXTRA_IS_SENSITIVE = true`). |
| `app/src/test/kotlin/io/github/mndl27/teldrive/data/repository/LegacyAuthRepositoryTest.kt` (WebSocket upgrade tests) | test | streaming | No existing `MockResponse.Builder().webSocketUpgrade(...)` test exists in the codebase; follow `03-RESEARCH.md` Standard Stack (`okhttp-mockwebserver3:5.5.1`) & Validation Architecture. |

---

## Metadata

**Analog search scope:** `app/build.gradle.kts`, `gradle/libs.versions.toml`, `app/src/main/res/values/strings.xml`, `app/src/main/kotlin/io/github/mndl27/teldrive/{core,data,di,feature,navigation}/**`, `app/src/test/kotlin/io/github/mndl27/teldrive/**`
**Files scanned:** 26 git-tracked files read (`git ls-files app/ gradle/`)
**Pattern extraction date:** 2026-12-08
