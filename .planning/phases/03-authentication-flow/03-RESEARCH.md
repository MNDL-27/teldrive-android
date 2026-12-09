# Phase 3: Authentication Flow - Research

**Researched:** 2026-12-08
**Domain:** Android dual-backend authentication (`Teldrive 2.0.14+` REST QR / 2FA / API Key / Bearer JWT / serialized `401` token refresh + `Teldrive 1.8.3` `/api/auth/ws` WebSocket QR / 2FA / `POST /api/auth/login` cookie exchange), Jetpack Compose Material 3, ZXing `3.5.4`, OkHttp `5.5.1` WebSocket, and Tink AEAD `CredentialStore`
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### Login Screen Layout & Entry Flow
- **D-01 (Modern sign-in layout):** On `ServerApiFamily.Modern` (`2.0.14+`), `LoginScreen` presents segmented tabs (**Telegram** | **Key or Token**) alongside the saved server summary, optional `401` session-expired notice, and **Change server** action from `LoginPlaceholderScreen`.
- **D-02 (Legacy 1.8.3 scope):** On `ServerApiFamily.Legacy183` (`1.8.3`), `LoginScreen` exposes Telegram QR sign-in only (hiding the API Key / Bearer JWT tab so unsupported `2.0.14+` credential inputs are not offered on `1.8.3`).
- **D-03 (Explicit tap-to-start QR):** Arriving on `LoginScreen` does NOT automatically open a QR HTTP flow or WebSocket connection. The user taps **Sign in with Telegram** to initiate the QR session, preventing background auth churn when the user intends to paste a key/token or tap **Change server**.
- **D-04 (QR + deep link visibility):** Once a QR session reaches `QrReady`, display both the ZXing-rendered QR code (high-contrast light card safe in dark mode) and the **Open in Telegram** primary button together, supporting both single-device deep linking and second-device scanning.

#### QR Lifecycle, Deep Link & 2FA Prompt
- **D-05 (Inline Telegram 2FA):** If either Modern polling (`TelegramQRLoginState.password_required` → `POST /v1/auth/telegram/verify-password`) or Legacy `1.8.3` WebSocket QR signals Telegram Two-Step Verification, display an inline 2FA cloud password step inside `LoginScreen` rather than rejecting 2FA accounts.
- **D-06 (Expiry & error recovery):** When a QR session expires (`410`, server expiry timestamp, or timeout) or fails, stop polling/listening cleanly and show an inline error with an explicit **Retry** / **New QR** action instead of auto-regenerating QR sessions in the background. Explicit **Cancel** returns cleanly to the idle sign-in state.
- **D-07 (Missing Telegram client fallback):** If tapping **Open in Telegram** fails to resolve a Telegram handler (`ActivityNotFoundException`), keep the QR code displayed and show an inline notice with a **Copy login link** action so the user can copy the `tg://login` URL or scan from another device.

#### API Key, Bearer JWT & 401 Lifecycle
- **D-08 (Explicit Key vs Token mode):** On the **Key or Token** tab (`Modern`), provide an explicit segmented toggle between **API Key** (`X-Api-Key`) and **Bearer JWT** (`Authorization: Bearer`) so credential header placement never relies on heuristic token-format guessing.
- **D-09 (Pre-save credential verification):** Submitting an API Key or Bearer JWT must verify the credential against the active server (`GET /v1/me` using the candidate credential without saving it first, disabling redirects and respecting cleartext rules). Persist via `SessionManager.saveCredential` and navigate to `Files` only on verification success; show invalid-credential (`401`/`403`) or network errors inline on `LoginScreen`.
- **D-10 (Serialized TokenPair refresh before 401 re-auth):** When an authenticated `Modern` `TokenPair` request receives `HTTP 401` and a non-blank `refreshToken` exists, attempt one serialized `POST /v1/auth/refresh` (with no automatic redirects) before invalidating the session. If refresh succeeds, persist the rotated `TokenPair` and retry the failed request once; if refresh fails (including `401`), or for `ApiKey` / `Legacy183` credentials with no refresh path, clear only the matching credential and flip `SessionManager` to `NeedsAuth` with the `"Session expired — sign in again"` notice while keeping `ServerProfile` intact. — **Reversibility:** `costly` — `AuthInterceptor`, `SessionManager`, and Phase 4 repositories/downloaders share this `401` refresh-then-clear contract.

#### Legacy 1.8.3 WebSocket QR & Credential Contract
- **D-11 (Legacy WebSocket disconnect & backgrounding):** Keep the `/api/auth/ws` WebSocket active while the user temporarily switches to the Telegram app after tapping **Open in Telegram** (cancelling only on explicit **Cancel**, expiry/close, or leaving `LoginScreen`). If the WebSocket drops or closes unexpectedly while waiting for approval, stop and present an inline **Retry** action rather than silently opening a new socket and replacing the active QR token.
- **D-12 (Encrypted profile-and-origin-scoped 1.8.3 credential):** Extend `Credential` (`core/storage/Credential.kt`) with an encrypted legacy session variant storing the exchanged `access_token` cookie bound to the `ServerProfile`'s origin and `Legacy183` family, while keeping `OkHttpClient` on `CookieJar.NO_COOKIES` and `followRedirects(false)` / `followSslRedirects(false)`. Attach the `access_token` cookie only on same-origin `Legacy183` authenticated `/api/` routes (`AuthInterceptor`), never across origins or to `Modern` servers. — **Reversibility:** `one-way` — modifying the Tink-encrypted `Credential` sealed schema after users sign in requires a storage migration or forcing re-login (extends `02-CONTEXT.md` D-11).
- **D-13 (Phase 3 Files placeholder test controls):** Add minimal **Sign out**, **Verify session** (`GET /v1/me` on Modern or authenticated `1.8.3` session check), and **Change server** actions to `FilesPlaceholderScreen` so device UAT can verify sign-in, process-death persistence, sign-out, and live `401` re-authentication before Phase 4 replaces the screen with `FilesScreen`.

### Claude's Discretion
- Exact package/file names for the Modern QR adapter, Legacy 1.8.3 WebSocket QR + `/api/auth/login` adapter, `LoginViewModel`, `LoginScreen`, and QR bitmap helper (provided generated DTOs stay strictly inside `data/` per `ARCH-01`).
- Exact OkHttp WebSocket client configuration/timeouts and polling interval/backoff for `POST /v1/auth/telegram/qr/poll` (`Idempotency-Key` UUID generation per request/attempt).
- Exact copy/layout tokens for `LoginScreen` and `FilesPlaceholderScreen`, to be locked in `03-UI-SPEC.md` via `/gsd-ui-phase 3`.

### Deferred Ideas (OUT OF SCOPE)
- Phone-number SMS/OTP login (`/v1/auth/telegram/start` + `verify-code`) — MVP-0 focuses on QR/`tg://login` and API Key/JWT per `AUTH-01`/`AUTH-02`.
- Full file browser, folder breadcrumbs, pagination, and downloads (`Phase 4`).
- Multi-profile switcher and per-profile `ProfileRequestTag` isolation (`v0.5.0`).
</user_constraints>

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| **AUTH-01** | User can sign in by scanning a QR code or opening a `tg://login` deep link in Telegram, using HTTP QR start and poll at `/v1/auth/telegram/qr/start` and `/v1/auth/telegram/qr/poll`. The UI waits on `202 Accepted` and completes login on `200 OK` with a token pair. | Verified `AuthenticationApi.telegramQRLoginStart`, `telegramLoginVerifyPassword`, `TelegramQRLoginResponse`, `TelegramQRLoginState` (`pending`, `password_required`), `TokenPair`, and `Idempotency-Key` UUID header in `app/build/generated/openapi/` and `api/teldrive.openapi.yaml`; verified manual `Response<ResponseBody>` poll adapter requirement (`api/TELDRIVE_VERSION:36-38`); verified `com.google.zxing:core:3.5.4` `QRCodeWriter` matrix rendering on a dedicated `#FFFFFF` `Surface`. |
| **AUTH-02** | User can sign in directly with an `X-Api-Key` or Bearer JWT. | Verified `GET /v1/me` (`AccountApi.getCurrentUser` / `UserProfile`) accepts `BearerAuth` and `ExternalApiKeyAuth` (`api/teldrive.openapi.yaml:626-649`); verified `AuthInterceptor` already bypasses stored credential injection and `onUnauthorized` when caller sets explicit `Authorization` or `X-Api-Key` headers (`AuthInterceptor.kt:25-31`). |
| **AUTH-03** | A `401` clears only the tagged profile's credential and returns the UI to sign-in while preserving the server profile. | Verified `AuthenticationApi.refreshSession` (`POST /v1/auth/refresh`, `RefreshTokenRequest` -> `TokenPair`), `SessionManager.saveCredential` + `onUnauthorized` generation-checked `clearIfMatches`, and `TeldriveNavHost` `reconcileNavigationStack` collapsing to `AppRoute.Login` while keeping `ServerProfile` intact (`SessionManager.kt:83-129`, `TeldriveNavHost.kt:158-170`). |
| **LEGACY-02** | User can sign in to Teldrive 1.8.3 with Telegram QR via its WebSocket flow. The app encrypts the resulting session, limits it to the selected profile and origin, and recovers from expiration or cancellation. | Verified upstream Teldrive `1.8.3` (`tgdrive/teldrive` `d400a2df41db17ba220cd06973fc8df5c6f2854c`) `/api/auth/ws` JSON protocol (`{"authType":"qr"}` -> `{"type":"auth","payload":{"token":...}}` -> optional `{"type":"auth","message":"2FA required"}` + `{"authType":"2fa","password":...}` -> `{"type":"auth","payload":SessionCreate,"message":"success"}`) and `POST /api/auth/login` (`204` + `Set-Cookie: access_token=...`); verified `okhttp3.Cookie.parseAll` and encrypted `Credential` variant (`D-12`). |
</phase_requirements>

---

## Project Constraints

No `./HERMES.md` or `./.hermes/HERMES.md` exists in the repository (confirmed via `ls -la`). The following locked project constraints apply alongside `03-CONTEXT.md` and the approved `03-UI-SPEC.md`:

- **No Device / Emulator Access** `[VERIFIED: AGENTS.md:5-15]`:
  > `adb` is not on PATH, `ANDROID_HOME`/`ANDROID_SDK_ROOT` are unset, and no emulator or physical device is attached. Do not run `adb`, `emulator`, `:app:installDebug`, or any `connectedAndroidTest` task, and do not ask the user to paste `adb logcat` output as a step you then consume.
  > Verify with host-side gates only:
  > `./gradlew :app:ktfmtCheck :app:lintDebug :app:testDebugUnitTest :app:assembleDebug --no-daemon`
- **APK Distribution** `[VERIFIED: AGENTS.md:24-28]`:
  > The **only** installable build the user can obtain is the signed APK published on GitHub Pre-releases — `./gradlew :app:assembleDebug` on this host produces an unsigned local artifact the user cannot install
- **Implementation Plan Guardrails** `[VERIFIED: teldrive_android_implementation_plan.md:149-157]`:
  1. `No EncryptedSharedPreferences: Always use DataStore 1.3.0 + datastore-tink:1.3.0 + tink-android:1.24.0.`
  2. `No AGP 9 Plugin Conflict: Never apply org.jetbrains.kotlin.android alongside AGP 9.5.3.`
  3. `No Generated DTOs Outside data/: Map OpenAPI DTOs to domain models inside data/mapper/.`
  4. `No Heap Buffering of Large Files: Never call .readBytes() on upload URIs or download streams.`
  5. `No Global Trust-All SSL: Scope all custom TLS trust strictly per endpoint via TlsTrustConfig.`
  6. `No Location Permission for LAN Detection: Use ConnectivityManager + timed LAN probing.`
  7. `No Play Services Dependencies: Keep the dependency tree 100% FOSS for F-Droid.`
- **Mechanical `ARCH-01` / `ARCH-02` Import Guard** `[VERIFIED: app/src/test/kotlin/io/github/mndl27/teldrive/architecture/ArchitectureImportGuardTest.kt:47-80,113-119]`:
  > `const val GENERATED_PACKAGE_MARKER = "data.remote.generated"`
  > `const val DATA_PACKAGE_PATH = "/io/github/mndl27/teldrive/data/"`
  > `const val DEPRECATED_CRYPTO_PACKAGE = "androidx.security.crypto"`
  > `const val DEPRECATED_CRYPTO_CLASS = "EncryptedSharedPreferences"`
  - **Phase 3 implication:** All adapters, Retrofit interfaces, and mappers touching `AuthenticationApi`, `AccountApi`, `TelegramQRLoginResponse`, `TelegramQRLoginState`, `TelegramQRLoginPollRequest`, `TelegramPasswordVerifyRequest`, `RefreshTokenRequest`, `TokenPair`, `UserProfile`, or `ErrorEnvelope` MUST reside under `io.github.mndl27.teldrive.data.*`. Never import `data.remote.generated` in `core/`, `di/`, `navigation/`, or `feature/auth/` or `feature/files/`.
- **StrictMode in Debug Builds** `[VERIFIED: app/src/main/kotlin/io/github/mndl27/teldrive/TeldriveApp.kt:28-36]`:
  > `StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())`
  > `StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().penaltyLog().build())`
  - **Phase 3 implication:** Every OkHttp `Response`, `ResponseBody`, and `WebSocket` must be closed deterministically (`use {}` / `close()`), and QR `BitMatrix` / `Bitmap` encoding and network/WebSocket work must run on `DispatcherProvider.default` / `DispatcherProvider.io`, never on the main thread.
- **Approved UI & Copy Contract** `[VERIFIED: .planning/phases/03-authentication-flow/03-UI-SPEC.md:283-293]`:
  - `03-UI-SPEC.md` is approved (`2026-12-08`), locking all English `strings.xml` copy, `ServerFlowLayout` (`560dp` max width, `24dp` gutters, `imePadding()`), `#FFFFFF` `240dp` max square QR `Surface` with `1dp` `outlineVariant` border and `16dp` quiet-zone padding, `PrimaryTabRow` (`Telegram` | `Key or Token`), `SingleChoiceSegmentedButtonRow` (`API Key` | `Bearer JWT`), `48dp` minimum touch targets, `clearAndSetSemantics {}` on spinners, `announceChanges()` live regions, and `FilesPlaceholderScreen` UAT controls/confirmation dialogs.

---

## Summary

Phase 3 implements dual-family authentication (`AUTH-01`, `AUTH-02`, `AUTH-03`, `LEGACY-02`) on top of the Phase 2 / 02.1 storage, session, and dynamic-URL pipeline. Inspecting the generated OpenAPI client (`app/build/generated/openapi/`), existing interceptors, upstream Teldrive `2.0.14` handlers (`a7c3e59f979e20a1d01bb3be77f5a7e96a9b7dc7`), and upstream Teldrive `1.8.3` source (`d400a2df41db17ba220cd06973fc8df5c6f2854c`) reveals five decisive facts that govern planning:

1. **Teldrive `1.8.3` `/api/auth/ws` differs fundamentally from the deleted prototype:** The deleted prototype (`QrLogin.kt` in git history) read raw text frames immediately after upgrade and expected a raw JWT string. Real Teldrive `1.8.3` (`pkg/services/auth.go:221-364`) waits for the client to send `{"authType":"qr"}`, emits structured JSON envelopes (`{"type":"auth","payload":{"token":"tg://login?token=..."}}` — repeating on token rotation, `{"type":"auth","message":"2FA required"}` for 2FA requiring `{"authType":"2fa","password":"..."}` on the **same** socket, `{"type":"auth","payload":<SessionCreate>,"message":"success"}` on completion, or `{"type":"error","message":"..."}`), and requires preserving all 7 `SessionCreate` fields (`name`, `userName`, `userId`, `isPremium`, `hash`, `expires`, `session`) into `POST /api/auth/login`, which returns `HTTP 204` with `Set-Cookie: access_token=<jwt>; Path=/; ...`.
2. **Legacy `1.8.3` session verification endpoint trap:** On `1.8.3`, `GET /api/auth/session` returns **`204 No Content`** (not `401`) when the `access_token` cookie is missing, invalid, or revoked (`pkg/services/auth.go:144-152`). In contrast, `GET /api/files?page=1&limit=1` passes through `ogen`'s `securityHandler` (`internal/auth/auth.go:104-118`) and returns a real **`HTTP 401`** when invalid/revoked without triggering Telegram RPCs. **Verify session** on `1.8.3` should therefore call `GET /api/files?page=1&limit=1` first (so `401` flows through `AuthInterceptor` -> `SessionManager.onUnauthorized`), and on `200` optionally query `GET /api/auth/session` for `name`/`userName` display copy (`03-UI-SPEC.md:161,219`).
3. **Modern `2.0.14` QR polling and `401` / `404` subtleties:** `POST /v1/auth/telegram/qr/poll` returns `202` (`TelegramQRLoginResponse`) while pending or `password_required` and `200` (`TokenPair`) on success, requiring a manual `Response<ResponseBody>` interface in `data/remote/` (`api/TELDRIVE_VERSION:36-38`). Upstream `2.0.14` (`internal/api/support.go:64-82`) maps invalid 2FA password to `HTTP 401` (`code: "telegram_password_invalid"`), expired flow to `HTTP 410`, and `POST /v1/auth/logout` for `ApiKey` credentials to **`HTTP 404`** (`internal/authn/service.go:520-523`). Sign-out should only call `/logout` best-effort for `TokenPair` and `LegacySessionCookie`, and always clear local credentials without raising a false session-expired banner.
4. **Serialized `TokenPair` refresh without `AuthInterceptor` recursion (`D-10`):** Place single-attempt serialized `POST /v1/auth/refresh` coordination behind a dedicated `TokenRefresher` (or inside `AuthInterceptor` + `SessionManager` using a separate `Mutex` and a clean non-redirecting `OkHttpClient` that has **no** `AuthInterceptor`). Double-check `ActiveRequestSnapshot` (`profileGeneration` and `credentialGeneration`) inside the refresh mutex so concurrent `401`s trigger only one `/v1/auth/refresh` call and share the rotated `TokenPair`.
5. **Navigation & lifecycle state durability:** `TeldriveNavHost.kt:125-130` currently stores `showNotice` via `remember` while calling `sessionManager.consumeSessionExpiredNotice()`, which would lose `"Session expired — sign in again"` across rotation. Moving notice consumption/retention into `rememberSaveable` or `LoginViewModel` (keyed in `NavDisplay` by `"login_${profile.profileId}_${profile.baseUrl}_${profile.apiFamily}"`) preserves both the expiry banner and active QR/2FA/Key inputs across rotation while resetting cleanly if the server URL or family changes.

**Primary recommendation:** Activate `libs.zxing.core` (`3.5.4`) in `app/build.gradle.kts`; extend `Credential` with `LegacySessionCookie(accessToken, boundOrigin, apiFamily)`; add `/version`, `/auth/ws`, `/auth/login`, `/shares/` to `NetworkConfig.isUnauthenticatedApiRoute`; keep all generated OpenAPI DTO/API calls inside `data/` (`ModernAuthRepository`, `LegacyAuthRepository`, `SessionAuthRepository`); use a derived `authenticatedOkHttpClient` (`readTimeout(0)`, `pingInterval(25s)`) for `1.8.3` WebSockets; and drive `LoginViewModel` + `FilesPlaceholderScreen` (with `FilesPlaceholderViewModel`) via `SessionManager` and `TeldriveNavHost`.

---

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| `Credential` schema & Tink AEAD vault (`TokenPair`, `ApiKey`, `LegacySessionCookie`) | `core/storage/` (`Credential`, `CredentialStore`) | `core/session/` (`SessionManager`) | Owns `one-way` `@Serializable sealed interface Credential` (`D-12`); `SessionManager` adds `signOut()` and `resetServer()` on top of `CredentialStore`/`ProfileStore`. |
| Runtime `401` interception, serialized `TokenPair` refresh & `Legacy183` cookie header injection | `core/network/interceptors/` (`AuthInterceptor`, `DynamicBaseUrlInterceptor`) | `di/DefaultAppContainer` + `data/remote/` (`TokenRefresher` port/impl) | Keeps `AuthInterceptor` free of generated DTOs (`ARCH-01`) via a narrow `TokenRefreshGateway` interface implemented in `data/`; uses a separate non-intercepting, non-redirecting `OkHttpClient` for `POST /v1/auth/refresh` (`D-10`). |
| Unauthenticated route allowlist & WebSocket client derivation | `core/network/` (`NetworkConfig`) + `di/DefaultAppContainer` | `core/network/interceptors/` | Adds `1.8.3` unauthenticated paths (`/version`, `/auth/ws`, `/auth/login`, `/shares/`) to `NetworkConfig`; derives `webSocketOkHttpClient` (`readTimeout(0)`, `pingInterval(25s)`) sharing `authenticatedOkHttpClient`'s pool & `DynamicBaseUrlInterceptor`. |
| Modern `2.0.14+` HTTP QR start/poll/2FA & Key/Token `/v1/me` verification | `data/remote/` + `data/repository/` (`ModernAuthRepository`) | `core/session/` (`SessionManager.saveCredential`) | Isolates `AuthenticationApi`, `AccountApi`, `TelegramQRLoginResponse`, `TokenPair`, `UserProfile`, `ErrorEnvelope`, and manual `Response<ResponseBody>` `202`/`200` poll logic behind `data/` (`ARCH-01`). |
| Legacy `1.8.3` `/api/auth/ws` WebSocket QR + 2FA + `POST /api/auth/login` + `Verify session` | `data/remote/` + `data/repository/` (`LegacyAuthRepository`) | `core/session/` (`SessionManager.saveCredential`) | Encapsulates OkHttp `WebSocketListener` framing, `Set-Cookie: access_token` extraction via `okhttp3.Cookie.parseAll`, `GET /api/files?page=1&limit=1`, and `POST /api/auth/logout` inside `data/`. |
| QR `BitMatrix` generation & Android `ImageBitmap` conversion | `core/ui/` or `feature/auth/` (`QrCodeEncoder`) | `DispatcherProvider.default` | Encodes `tg://login` off the main thread via `QRCodeWriter`; keeps pure-Kotlin matrix logic JVM-testable without `android.graphics.Bitmap` mocks. |
| Login UI state, rotation survival, Telegram `Intent` & clipboard fallback | `feature/auth/` (`LoginViewModel`, `LoginScreen`) | `navigation/` (`TeldriveNavHost`) | Manages `D-01`–`D-09`, `D-11` state transitions, `tg://` scheme validation before `ACTION_VIEW`, `ClipDescription.EXTRA_IS_SENSITIVE` clipboard copy, and `03-UI-SPEC.md` copy/semantics. |
| Files UAT controls & session check / sign-out / server reset | `feature/files/` (`FilesPlaceholderScreen`, `FilesPlaceholderViewModel`) | `navigation/` (`TeldriveNavHost`) | Executes `D-13` (`Verify session`, `Sign out`, `Change server` confirmation dialogs) and renders `03-UI-SPEC.md` feedback until Phase 4 replaces the screen. |

---

## Standard Stack

### Core (New Activation in `app/build.gradle.kts` for Phase 3)

| Library | Version | Catalog Alias | Purpose | Verification & Notes |
|---------|---------|---------------|---------|----------------------|
| **ZXing Core** | `3.5.4` | `libs.zxing.core` | Pure-FOSS `QRCodeWriter` / `BitMatrix` QR code encoding (`AUTH-01`, `D-04`) | `[VERIFIED: gradle/libs.versions.toml:44,96]` & `[VERIFIED: Maven Central core-3.5.4.pom & javap]` Zero non-test dependencies; `zxing-core` is staged in catalog and needs `implementation(libs.zxing.core)` in `app/build.gradle.kts`. |

### Existing Active Stack Used Directly in Phase 3

| Library | Version | Catalog Alias | Phase 3 Role | Verification |
|---------|---------|---------------|--------------|--------------|
| **OkHttp 5** | `5.5.1` | `libs.okhttp`, `libs.okhttp.logging.interceptor` | `OkHttpClient.newWebSocket`, `WebSocketListener`, `pingInterval`, `Cookie.parseAll`, `followRedirects(false)`, `CookieJar.NO_COOKIES`, `REDACTED_HEADERS` | `[VERIFIED: gradle/libs.versions.toml:37,74-75]` & `[VERIFIED: javap okhttp-android-classes.jar]` |
| **Retrofit 3** | `3.0.0` | `libs.retrofit`, `libs.retrofit.converter.kotlinx.serialization` | Generated `AuthenticationApi`, `AccountApi`, plus manual `Response<ResponseBody>` QR poll, `GET /v1/me` candidate header probe, and `1.8.3` `/api/auth/login` / `/api/files` / `/api/auth/session` / `/api/auth/logout` interfaces | `[VERIFIED: gradle/libs.versions.toml:38,79-80]` & `[VERIFIED: app/build.gradle.kts:310-311]` |
| **kotlinx.serialization JSON** | `1.13.0` | `libs.kotlinx.serialization.json` | Decoding `202` `TelegramQRLoginResponse` / `200` `TokenPair` / `ErrorEnvelope` and `1.8.3` WebSocket JSON envelopes + `Credential` sealed polymorphism | `[VERIFIED: gradle/libs.versions.toml:39,82]` & `[VERIFIED: DefaultAppContainer.kt:61-65]` |
| **DataStore + Tink** | `1.3.0` / `1.24.0` | `libs.androidx.datastore`, `libs.androidx.datastore.tink`, `libs.tink.android` | Encrypted storage of `Credential.TokenPair`, `Credential.ApiKey`, and new `Credential.LegacySessionCookie` | `[VERIFIED: gradle/libs.versions.toml:42-43,91-94]` |
| **Compose Material 3** | `BOM 2026.11.01` (`material3 1.5.0`) | `libs.androidx.compose.material3` | `PrimaryTabRow`, `SingleChoiceSegmentedButtonRow`, `SegmentedButton`, `FlowRow`, `OutlinedTextField`, `AlertDialog`, `CircularProgressIndicator` | `[VERIFIED: gradle/libs.versions.toml:31,64]` & `[VERIFIED: m3src TabRow.kt & SegmentedButton.kt]` |
| **MockWebServer 3** | `5.5.1` | `libs.okhttp.mockwebserver3` | `MockResponse.Builder().webSocketUpgrade(WebSocketListener)` and HTTP `201`/`202`/`200`/`401`/`410`/`302` unit tests | `[VERIFIED: gradle/libs.versions.toml:77]` & `[VERIFIED: javap mockwebserver3-5.5.1.jar]` |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| `com.google.zxing:core:3.5.4` | `zxing-android-embedded` or Google MLKit Barcode | `zxing-android-embedded` pulls camera/activity bloat unnecessary for QR generation; MLKit/Play Services violates the FOSS rule (`teldrive_android_implementation_plan.md:157`). `zxing-core:3.5.4` is already pinned in `gradle/libs.versions.toml:96`. |
| OkHttp `newWebSocket` | Custom `java.net.Socket` RFC 6455 codec (deleted `QrLogin.kt`) | Raw `Socket` lacks TLS/WSS, proxy support, ping/pong keepalive, `DynamicBaseUrlInterceptor`, and `HttpLoggingInterceptor` handshake diagnostics. |
| Interceptor-level refresh in `AuthInterceptor` | OkHttp `Authenticator` | `Authenticator` triggers outside `AuthInterceptor`'s `ActiveRequestSnapshot` / `isUnauthenticatedApiRoute` / caller-header bypasses and cannot easily coordinate with `AuthenticationApi` / `AuthInterceptorTest` without duplicating snapshot guards. |

**Installation in `app/build.gradle.kts` (`dependencies {}`):**
```kotlin
implementation(libs.zxing.core)
```
No other dependencies need to be added to `gradle/libs.versions.toml` or `app/build.gradle.kts`.

---

## Package Legitimacy Audit

| Package | Registry | Version | Dependencies | Source Repo | Verdict | Disposition |
|---------|----------|---------|--------------|-------------|---------|-------------|
| `com.google.zxing:core` | Maven Central (`repo1.maven.org/maven2`) | `3.5.4` | Zero runtime transitive dependencies (`junit` test scope only) `[VERIFIED: core-3.5.4.pom]` | `github.com/zxing/zxing` | `[OK]` | Approved — already verified in `gradle/libs.versions.toml:5,44,96`; activate `implementation(libs.zxing.core)` in `app/build.gradle.kts`. |

**Packages removed due to `[SLOP]` verdict:** none
**Packages flagged as suspicious `[SUS]`:** none

---

## Architecture Patterns

### System Architecture Diagram

```
TeldriveNavHost (SessionState)
 ├── NeedsAuth(profile, notice) ──► LoginScreen + LoginViewModel
 │     │
 │     ├── [Modern: Telegram tab] ──► ModernAuthRepository (data/)
 │     │     ├── POST /v1/auth/telegram/qr/start (201) ──► QrReady(tg://login)
 │     │     ├── POST /v1/auth/telegram/qr/poll  (202 pending / password_required / 200 TokenPair)
 │     │     └── POST /v1/auth/telegram/verify-password (200 TokenPair)
 │     │
 │     ├── [Modern: Key or Token tab] ──► ModernAuthRepository (data/)
 │     │     └── GET /v1/me (explicit X-Api-Key or Bearer JWT) ──► verify before saving
 │     │
 │     └── [Legacy183: Telegram QR only] ──► LegacyAuthRepository (data/)
 │           ├── WS /api/auth/ws ─► send {"authType":"qr"} ─► token / "2FA required" ─► success
 │           └── POST /api/auth/login (204 + Set-Cookie: access_token) ──► LegacySessionCookie
 │                 │
 │                 ▼
 │         SessionManager.saveCredential(profileId, expectedProfileGen, credential)
 │                 │
 ▼                 ▼
Authenticated(profile, credential) ──► FilesPlaceholderScreen + FilesPlaceholderViewModel
       │
       ├── Verify session ──► Modern: GET /v1/me  |  Legacy183: GET /api/files?page=1&limit=1
       │         │
       │         └── 401 in AuthInterceptor:
       │               ├── TokenPair w/ refreshToken ─► Mutex ─► POST /v1/auth/refresh (clean no-redirect client)
       │               │     ├── 200 ─► saveCredential ─► retry once
       │               │     └── fail ─► onUnauthorized(clearIfMatches, expired=true)
       │               └── ApiKey / LegacySessionCookie ─► onUnauthorized(clearIfMatches, expired=true)
       │
       ├── Sign out ──► best-effort POST logout (TokenPair / Legacy183 only) ─► SessionManager.signOut()
       └── Change server ──► SessionManager.resetServer() ─► NeedsServerSetup
```

### Recommended Project Structure

```text
app/src/main/kotlin/io/github/mndl27/teldrive/
├── core/
│   ├── network/
│   │   ├── NetworkConfig.kt                         # + 1.8.3 unauthenticated route prefixes
│   │   ├── TokenRefreshGateway.kt                   # narrow interface (no generated DTOs!)
│   │   └── interceptors/
│   │       └── AuthInterceptor.kt                   # + Legacy183 Cookie injection + D-10 refresh
│   ├── session/
│   │   └── SessionManager.kt                        # + signOut(), resetServer()
│   ├── storage/
│   │   └── Credential.kt                            # + LegacySessionCookie(accessToken, boundOrigin, apiFamily)
│   └── ui/
│       └── QrCodeEncoder.kt                         # ZXing BitMatrix -> ImageBitmap (off main thread)
├── data/
│   ├── model/
│   │   └── AuthModels.kt                            # domain models: AuthQrState, VerifiedUser, AuthError, etc.
│   ├── remote/
│   │   ├── ModernAuthManualApi.kt                   # Response<ResponseBody> qr/poll + headered GET /v1/me
│   │   ├── LegacyAuthApi.kt                         # POST /api/auth/login, GET /api/auth/session, GET /api/files, POST /api/auth/logout
│   │   └── LegacyWsProtocol.kt                      # JSON WS request/response frames + SocketMessage
│   └── repository/
│       ├── ModernAuthRepository.kt                  # QR start/poll/2FA, Key/JWT verify, TokenRefreshGateway impl, logout
│       └── LegacyAuthRepository.kt                  # OkHttp WebSocket QR + 2FA + /auth/login + Verify session + logout
├── di/
│   ├── AppContainer.kt                              # expose auth repositories & Files/Login dependencies
│   └── DefaultAppContainer.kt                       # wire clean refreshOkHttpClient + webSocketOkHttpClient
├── feature/
│   ├── auth/
│   │   ├── LoginViewModel.kt                        # state machine, rotation survival, QR cancellation
│   │   └── LoginScreen.kt                           # D-01..D-09, D-11 + 03-UI-SPEC.md
│   └── files/
│       ├── FilesPlaceholderViewModel.kt             # D-13 verify session, sign out, reset server
│       └── FilesPlaceholderScreen.kt                # D-13 + 03-UI-SPEC.md
└── navigation/
    └── TeldriveNavHost.kt                           # wire LoginScreen + FilesPlaceholderScreen + VM keys
```

### Pattern 1: Dual-API Contracts & Verified Wire Payloads

#### 1A. Modern (`2.0.14+`) Contracts `[VERIFIED: api/teldrive.openapi.yaml & generated/*.kt]`

- **`POST /v1/auth/telegram/qr/start`** `[VERIFIED: AuthenticationApi.kt:215-216]`:
  `suspend fun telegramQRLoginStart(@Header("Idempotency-Key") idempotencyKey: kotlin.String): Response<TelegramQRLoginResponse>`
  - `201`: `TelegramQRLoginResponse(flowId: String, expiresAt: String, state: TelegramQRLoginState, qrUrl: String? = null, qrExpiresAt: String? = null)` `[VERIFIED: TelegramQRLoginResponse.kt:45-61]`.
  - `TelegramQRLoginState` enum entries: `PENDING("pending")`, `PASSWORD_REQUIRED("password_required")` `[VERIFIED: TelegramQRLoginState.kt:37-41]`.
- **`POST /v1/auth/telegram/qr/poll`** `[VERIFIED: AuthenticationApi.kt:198-199]` + `[VERIFIED: api/TELDRIVE_VERSION:36-38]`:
  Generated `telegramQRLoginPoll` returns `Response<TokenPair>`, which cannot deserialize `202` `TelegramQRLoginResponse`. Define a manual Retrofit method inside `data/remote/`:
  ```kotlin
  @POST("v1/auth/telegram/qr/poll")
  suspend fun telegramQrPollRaw(
      @Header("Idempotency-Key") idempotencyKey: String,
      @Body request: TelegramQRLoginPollRequest,
  ): Response<ResponseBody>
  ```
  Branch strictly on `response.code()`:
  - `200`: decode `TokenPair(accessToken, refreshToken, tokenType, expiresIn)` `[VERIFIED: TokenPair.kt:43-56]` and close body. Compute `expiresAtEpochMs = clockMillis() + tokenPair.expiresIn.toLong() * 1000L`.
  - `202`: decode `TelegramQRLoginResponse` and close body. If `state == PASSWORD_REQUIRED`, stop polling and transition to inline 2FA holding `flowId`. If `state == PENDING` and `qrUrl` is non-blank & changed, update `qrUrl` in UI state (upstream re-exports fresh QR URLs when `qrExpiresAt` elapses while `flowId` remains open `[VERIFIED: teldrive_2014_auth.go:204-231]`). Check `expiresAt` (`Instant.parse` if valid, stopping cleanly as expired if past `clockMillis()`).
  - `410`: stop polling, emit `Expired` (`"This QR code expired before sign-in finished. Tap Generate new QR to try again."`).
  - `400`, `401`, `422`, `429`, `5xx`, `3xx`, `IOException`, `SerializationException`: stop polling cleanly and emit recoverable `Failed` (`D-06`).
- **`POST /v1/auth/telegram/verify-password`** `[VERIFIED: AuthenticationApi.kt:178-179]`:
  `suspend fun telegramLoginVerifyPassword(@Header("Idempotency-Key") idempotencyKey: kotlin.String, @Body telegramPasswordVerifyRequest: TelegramPasswordVerifyRequest): Response<TokenPair>`
  - `TelegramPasswordVerifyRequest(flowId: String, password: String)` `[VERIFIED: TelegramPasswordVerifyRequest.kt:37-44]`.
  - `200`: persist `Credential.TokenPair`.
  - `410`: flow expired during 2FA (`03-UI-SPEC.md:226` -> **Retry QR sign-in** + **Cancel sign-in**).
  - `401`, `400`, `422`: in Teldrive `2.0.14`, wrong password returns `HTTP 401` with `ErrorEnvelope(ErrorDetail(code = "telegram_password_invalid", ...))` `[VERIFIED: support.go:64-65]`, `[VERIFIED: ErrorEnvelope.kt:37-42]`. Keep the 2FA form open and display `"Incorrect Telegram cloud password. Check your password and try again."`.
- **`GET /v1/me`** `[VERIFIED: AccountApi.kt:27-28]` & `[VERIFIED: api/teldrive.openapi.yaml:626-649]`:
  Accepts `BearerAuth` (`Authorization: Bearer <jwt>`), `ExternalApiKeyAuth` (`X-Api-Key: <key>`), and `CookieAuth`.
  - `UserProfile` fields: `userId: Long`, `premium: Boolean`, `role: UserRole`, `capabilities: List<String>`, `createdAt: String`, `displayName: String? = null`, `username: String? = null` `[VERIFIED: UserProfile.kt:47-69]`.
  - **Pre-save candidate verification (`D-09`):** Supply explicit `Authorization: Bearer <token>` or `X-Api-Key: <key>` header on a manual `@GET("v1/me")` Retrofit call routed through `authenticatedOkHttpClient`. Because `AuthInterceptor` skips requests carrying caller-supplied `Authorization` or `X-Api-Key` (`AuthInterceptor.kt:25-31`), it enforces `DynamicBaseUrlInterceptor`'s base URL, subpath, cleartext consent, and `followRedirects(false)` without touching `CredentialStore` or firing `onUnauthorized` on `401`/`403`.
- **`POST /v1/auth/refresh`** `[VERIFIED: AuthenticationApi.kt:121-122]`:
  `suspend fun refreshSession(@Body refreshTokenRequest: RefreshTokenRequest): Response<TokenPair>`
  - `RefreshTokenRequest(refreshToken: String)` `[VERIFIED: RefreshTokenRequest.kt:36-41]`.
  - **CRITICAL:** Calls from `AuthInterceptor` (`D-10`) MUST use an OkHttp client that has `followRedirects(false)`, `followSslRedirects(false)`, `CookieJar.NO_COOKIES`, and redacted logging, **WITHOUT** `AuthInterceptor` (to prevent infinite recursion on `401`) and **WITHOUT** `DynamicBaseUrlInterceptor` (pass `<profile.baseUrl>/api/v1/auth/refresh` resolved from the locked `ActiveRequestSnapshot` after verifying cleartext rules).
- **`POST /v1/auth/logout`** `[VERIFIED: AccountApi.kt:68-69]`:
  Returns `204` for `TokenPair` (`BearerAuth`), `404` for `ApiKey` (`authn/service.go:520-523`), and `401` if already revoked. Call best-effort **only** for `TokenPair`, ignoring network/`401`/`404` errors before `SessionManager.signOut()`.

#### 1B. Legacy (`1.8.3`) Contracts `[VERIFIED: tgdrive/teldrive d400a2df41db17ba220cd06973fc8df5c6f2854c]`

Verified verbatim from `pkg/services/auth.go`, `pkg/types/types.go`, `cmd/run.go`, `internal/auth/auth.go`, `pkg/services/file.go`, and `tgdrive/teldrive-docs` `openapi.json`:

- **Router mount:** `mux.Mount("/api/", http.StripPrefix("/api", extendedSrv))` `[VERIFIED: run.go:275]`.
  With reverse-proxy subpath preserved in `ServerProfile.baseUrl`, route paths are `<baseUrl>/api/auth/ws`, `<baseUrl>/api/auth/login`, `<baseUrl>/api/auth/session`, `<baseUrl>/api/auth/logout`, `<baseUrl>/api/files`.
- **Step 1 — WebSocket `/api/auth/ws` (`auth.go:186-364`):**
  1. Connect via `webSocketOkHttpClient.newWebSocket(Request.Builder().url("${NetworkConfig.AUTHENTICATED_BASE_URL}auth/ws").build(), listener)` (`DynamicBaseUrlInterceptor` rewrites `https://placeholder.invalid/api/auth/ws` to `http(s)://<savedOrigin><subpath>/api/auth/ws` and enforces `allowCleartext`).
  2. Immediately inside `onOpen`: **send** `{"authType":"qr","message":""}` (server sits in `conn.ReadJSON(&types.SocketMessage{})` until this arrives! `[VERIFIED: auth.go:222-235]`, `[VERIFIED: types.go:28-35]`).
  3. Incoming text frames (`handleQRAuth` & `handle2FAAuth`):
     - **QR URL frame (`auth.go:253`):** `{"type":"auth","payload":{"token":"tg://login?token=..."}}`
       Note: `tgClient.QR().Auth` invokes this callback repeatedly whenever Telegram rotates the ephemeral login token (~30s) inside the same active WebSocket session. Update UI `qrUrl` without resetting `Connecting` or closing the socket.
     - **2FA frame (`auth.go:260-263`):** `{"type":"auth","message":"2FA required"}` (no `payload`).
       Transition UI to **Two-Step Verification** (`D-05`), keeping the **same** WebSocket open. When the user submits a non-blank password, send `{"authType":"2fa","message":"","password":"<pwd>"}` (`auth.go:237-240` checks `if message.Password != ""`).
     - **Completion frame (`auth.go:284, 363`):** `{"type":"auth","payload":{...SessionCreate...},"message":"success"}`
       Contains `SessionCreate`: `name`, `userName`, `userId`, `isPremium`, `hash`, `expires`, `session` (`openapi_183.json`). **Keep all 7 fields** when forwarding `payload` (e.g., pass the raw `JsonObject` verbatim or decode/re-encode all 7 `SessionCreate` fields with `encodeDefaults = true`!) because `ogen`'s server-side `POST /api/auth/login` validates all 7 `required` properties (`openapi_183.json` `SessionCreate.required`).
     - **Error frame (`auth.go:267, 272, 276, 346, 351, 355`):** `{"type":"error","message":"<reason>"}`.
       - If received during 2FA and `message` contains `PASSWORD_HASH_INVALID` (wrong Telegram password — `handle2FAAuth` returns without closing the socket!), keep the 2FA form editable and show `"Incorrect Telegram cloud password. Check your password and try again."` (`03-UI-SPEC.md:224`).
       - Otherwise (e.g., `"user not allowed"`, `"auth failed"`, expired QR/session error), close WebSocket cleanly (`1000`) and transition to recoverable error state (`Retry QR sign-in` + `Cancel sign-in`).
     - **Unexpected close / socket failure (`D-11`):** In `onClosing` / `onClosed` / `onFailure` while still awaiting QR/2FA (and NOT user-initiated cancel/leaving screen), close/cleanup and transition to recoverable error state (`Retry QR sign-in` + `Cancel sign-in`). Never auto-reconnect silently.
- **Step 2 — HTTP Session Exchange `POST /api/auth/login` (`auth.go:43-129`):**
  - After receiving `"message": "success"` + `SessionCreate` payload, close WebSocket (`1000`, `"Authenticated"`), then `POST <baseUrl>/api/auth/login` with that JSON body (via `authenticatedOkHttpClient`, unauthenticated route `/auth/login`, `followRedirects(false)`, `CookieJar.NO_COOKIES`).
  - Expected response: **`HTTP 204 No Content`** with `Set-Cookie: access_token=<jwt>; Path=/; Max-Age=...; HttpOnly; SameSite=Lax` `[VERIFIED: auth.go:128,429-439]`.
  - Parse using `okhttp3.Cookie.parseAll(response.raw().request.url, response.headers())` and extract the cookie named `"access_token"` with non-blank value (also reject control chars / `;` / `,`). Fail cleanly with inline retry if `204` lacks a valid `access_token` cookie, returns `403` (`"user not allowed"`), or `3xx`/network error.
  - Persist `Credential.LegacySessionCookie(accessToken = cookie.value, boundOrigin = profile.baseUrl.originKey(), apiFamily = ServerApiFamily.Legacy183)` via `SessionManager.saveCredential`.
- **Step 3 — Legacy `1.8.3` Session Check (`D-13`):**
  - Primary check: `GET /api/files?page=1&limit=1` (routes through `AuthInterceptor` attaching `Cookie: access_token=<jwt>`, passes through `ogen`'s `securityHandler` `[VERIFIED: internal_auth.go:104-118]`, `[VERIFIED: file.go:532-538]`, returns **`HTTP 401`** if token invalid/revoked!).
  - Do **not** rely solely on `GET /api/auth/session` for revocation detection: `AuthSession` returns **`204 No Content`** instead of `401` on invalid/missing tokens (`auth.go:144-152`). Once `GET /api/files?page=1&limit=1` succeeds with `200`, optionally call `GET /api/auth/session` best-effort to read `Session(name, userName)` for `"Session is active for %1$s."` (and ignore `204`/errors if stubbed minimally in tests).
- **Step 4 — Legacy `1.8.3` Logout:**
  - `POST /api/auth/logout` (`auth.go:131-142`) requires `ApiKeyAuth` (`Cookie: access_token=...`) or `BearerAuth`. Call best-effort before `SessionManager.signOut()`.

### Pattern 2: `Credential` Extension & Origin/Family-Scoped Cookie Injection (`D-12`)

Extend `Credential.kt` `[VERIFIED: app/src/main/kotlin/io/github/mndl27/teldrive/core/storage/Credential.kt:6-23]`:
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
```
Compute canonical origin cleanly via `HttpUrl`:
```kotlin
internal fun HttpUrl.originKey(): String =
    newBuilder().encodedPath("/").query(null).fragment(null).build().toString().removeSuffix("/")
```
(Using `HttpUrl` preserves IPv6 brackets, lowercase host, scheme, and normalized port consistently with `ServerUrlNormalizer`.)

In `AuthInterceptor.kt` (`D-12`):
- Update header-presence bypass check to also check `request.header("Cookie") != null` alongside `Authorization` and `X-Api-Key`.
- Update `NetworkConfig.isUnauthenticatedApiRoute(path: String)` `[VERIFIED: NetworkConfig.kt:46-52]` to include `1.8.3` unauthenticated routes:
  ```kotlin
  fun isUnauthenticatedApiRoute(path: String): Boolean =
      path == "/health/live" ||
          path == "/health/ready" ||
          path == "/version" ||
          path == "/auth/ws" ||
          path == "/auth/login" ||
          path.startsWith("/shares/") ||
          path == "/v1/auth/refresh" ||
          path.startsWith("/v1/auth/telegram/") ||
          path.startsWith("/v1/auth/cookie/") ||
          path.startsWith("/v1/public/")
  ```
- When injecting `Credential`:
  - `Credential.TokenPair` (only when `profile.apiFamily == ServerApiFamily.Modern`): `.header("Authorization", "Bearer ${credential.accessToken}")`
  - `Credential.ApiKey` (only when `profile.apiFamily == ServerApiFamily.Modern`): `.header("X-Api-Key", credential.apiKey)`
  - `Credential.LegacySessionCookie`: inject `.header("Cookie", "access_token=${credential.accessToken}")` **only if** `profile.apiFamily == ServerApiFamily.Legacy183`, `credential.apiFamily == ServerApiFamily.Legacy183`, `credential.boundOrigin == base.originKey()`, and `base.isSameOrigin(request.url)` + `request.url.encodedPath.startsWith("$apiPrefix/")`! Also validate `';' !in credential.accessToken && ',' !in credential.accessToken` alongside OkHttp's `IllegalArgumentException` catch so a malformed token cannot inject extra cookie attributes.

### Pattern 3: Serialized `401` Refresh Coordination (`D-10`)

To keep `ARCH-01` clean (`core/network/` must not import `data.remote.generated`), define a tiny interface in `core/network/`:
```kotlin
interface TokenRefreshGateway {
    suspend fun refresh(baseUrl: String, allowCleartext: Boolean, refreshToken: String): TokenRefreshResult
}
```
Implemented inside `data/repository/` using a dedicated `refreshOkHttpClient` (derived from `baseClientBuilder().followRedirects(false).followSslRedirects(false).withLogging().build()`, **without** `DynamicBaseUrlInterceptor` or `AuthInterceptor`, calling `AuthenticationApi.refreshSession` via Retrofit built for `<baseUrl>/api/`).

Inside `AuthInterceptor` (with a `Mutex` owned by a `SessionAuthCoordinator` or `AuthInterceptor` instance):
1. Request proceeds (`val response = chain.proceed(outgoing)`).
2. If `response.code != 401`, return `response`.
3. If `response.code == 401`:
   - If `credential is Credential.TokenPair && !credential.refreshToken.isNullOrBlank() && profile.apiFamily == ServerApiFamily.Modern`:
     - Acquire `refreshMutex.withLock { ... }` (via `runBlocking`).
     - Re-read `latest = sessionManager.requestSnapshot()`.
     - **Case A (profile changed or cleared while in flight):** `latest == null || latest.profileGeneration != snapshot.profileGeneration || latest.credential == null` -> return original `401` `response` untouched (another caller already invalidated or server switched).
     - **Case B (concurrent request already rotated token):** `latest.credentialGeneration != snapshot.credentialGeneration && latest.credential is Credential.TokenPair` -> release lock, close `response`, rebuild `request` with `Bearer ${latest.credential.accessToken}`, execute `val retry = chain.proceed(...)`, and return `retry` (if `retry.code == 401`, trigger `sessionManager.onUnauthorized` for `latest` before returning `retry`).
     - **Case C (we are the first to refresh for `snapshot.credentialGeneration`):**
       - Execute `tokenRefreshGateway.refresh(profile.baseUrl, profile.allowCleartext, credential.refreshToken)`.
       - On **Success (`rotated: Credential.TokenPair`)**:
         - Call `val saved = sessionManager.saveCredential(profile.profileId, snapshot.profileGeneration, rotated)`.
         - Release lock. If `!saved` (profile changed mid-refresh), return original `401` `response`.
         - Close original `response`, rebuild `request` with `Bearer ${rotated.accessToken}`, execute `val retry = chain.proceed(...)`. If `retry.code == 401`, read current snapshot after `saveCredential` (or capture returned `credentialGeneration`) and call `sessionManager.onUnauthorized(...)` so a second `401` clears the newly saved token. Return `retry`.
       - On **Failure** (HTTP error e.g. `401`, invalid JSON, blocked redirect, or `IOException` — rethrow `CancellationException`/`InterruptedException` without clearing):
         - Call `sessionManager.onUnauthorized(profile.profileId, credential, snapshot.credentialGeneration, snapshot.profileGeneration)`.
         - Release lock and return original `401` `response`.
   - Else (`ApiKey`, `LegacySessionCookie`, or `TokenPair` with null/blank `refreshToken`):
     - Call `sessionManager.onUnauthorized(profile.profileId, credential, snapshot.credentialGeneration, snapshot.profileGeneration)` and return `response`.

**Critical detail:** When calling `sessionManager.saveCredential`, returning `Long?` (or keeping `Boolean` and reading `sessionManager.requestSnapshot()` immediately inside `refreshMutex` — which is safe because `SessionManager.saveCredential` synchronously calls `refresh()` in its `finally` block before returning! `[VERIFIED: SessionManager.kt:98-103]`) ensures the retry's `401` check passes the exact new `credentialGeneration`.

### Pattern 4: ZXing QR Code Generation & Dark-Mode Safe Display (`D-04`, `03-UI-SPEC.md`)

`QRCodeWriter.encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)` `[VERIFIED: javap zxing-core-3.5.4.jar]` produces a compact raw `BitMatrix` (1 unit per module) on `DispatcherProvider.default`:
```kotlin
val hints = mapOf(
    EncodeHintType.CHARACTER_SET to "UTF-8",
    EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
    EncodeHintType.MARGIN to 0, // 16dp Surface quiet-zone padding in Compose supplies clean white border
)
```
Then convert `BitMatrix` to a high-contrast `#000000` / `#FFFFFF` `Bitmap` (scaling by integer factor e.g. `maxOf(1, 512 / matrix.width)` or `512` px target with `FilterQuality.None` in `Image(..., filterQuality = FilterQuality.None)`) off the main thread (`withContext(dispatchers.default)`), and render inside:
- `Surface(color = Color.White, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.widthIn(max = 240.dp).fillMaxWidth().aspectRatio(1f))` with `Modifier.padding(16.dp)` around `Image(bitmap = ..., contentDescription = stringResource(R.string.login_qr_cd), filterQuality = FilterQuality.None, contentScale = ContentScale.Fit)`.

### Pattern 5: Navigation, Notice Persistence, and `ViewModel` Scoping (`TeldriveNavHost.kt`)

1. **Fix rotation loss of `sessionExpiredNotice`:** In `TeldriveNavHost.kt:125-130`, `showNotice` currently uses `remember { mutableStateOf(false) }` while calling `sessionManager.consumeSessionExpiredNotice()`. Change to `rememberSaveable` (or pass `login.sessionExpiredNotice` into `LoginViewModel` / hold `sessionExpiredNotice` inside `LoginUiState` and call `sessionManager.consumeSessionExpiredNotice()` once captured, clearing it on `Change server` or sign-in).
2. **Scope `LoginViewModel` key by server identity:**
   `viewModel<LoginViewModel>(key = "login_${login.profile.profileId}_${login.profile.baseUrl}_${login.profile.apiFamily}")`
   - Preserves active QR session / 2FA input / selected tab / pasted API key across device rotation (`03-UI-SPEC.md:173`).
   - Resets cleanly when user edits the server URL or changes `ServerApiFamily`.
3. **`LoginViewModel.onCleared()` cleanup:** Cancels any active HTTP QR poll coroutine `Job` and closes any active `1.8.3` WebSocket cleanly (`webSocket.close(1000, "Left login")` / `cancel()`). Note that temporary app backgrounding (user switches to Telegram after tapping **Open in Telegram**) does **not** invoke `ViewModel.onCleared()` (`D-11`), keeping the poll loop or WebSocket alive while backgrounded!
4. **Files UAT `Reset server` vs `Sign out` (`D-13`, `03-UI-SPEC.md:235-236`):**
   - `SessionManager.signOut()`: best-effort remote logout (`TokenPair` / `LegacySessionCookie`), then under `sessionMutex.withLock`: `credentialStore.clear(DEFAULT_PROFILE_ID)`, `consumeSessionExpiredNotice()`, `refresh()` -> `NeedsAuth(profile, sessionExpiredNotice = false)`.
   - `SessionManager.resetServer()`: best-effort remote logout, then under `sessionMutex.withLock`: `credentialStore.clear(DEFAULT_PROFILE_ID)`, `profileStore.clear(DEFAULT_PROFILE_ID)`, `consumeSessionExpiredNotice()`, `refresh()` -> `NeedsServerSetup`. `reconcileNavigationStack` automatically collapses `backStack` to `listOf(AppRoute.Setup())`.

### Anti-Patterns to Avoid
- **Auto-starting QR on `LoginScreen` composition:** Violates `D-03`; must wait for explicit **Sign in with Telegram** tap.
- **Auto-restarting failed/expired QR or closed WebSocket:** Violates `D-06` and `D-11`; stop cleanly and show **Generate new QR** / **Retry QR sign-in**.
- **Heuristic API Key vs Bearer JWT detection:** Violates `D-08`; always send the header matching the explicit `API Key` / `Bearer JWT` segmented button.
- **Passing `Payload` without `hash`/`expires` to `1.8.3` `POST /api/auth/login`:** `ogen` requires all 7 fields of `SessionCreate`; forward the `JsonObject` payload verbatim or preserve all 7 fields.
- **Calling `AuthenticationApi.telegramQRLoginPoll` directly:** Throws/fails on HTTP `202` because the generated signature expects `TokenPair` (`api/TELDRIVE_VERSION:36-38`).
- **Using `Intent.ACTION_VIEW` on unvalidated server strings:** Validate `tg://` scheme (`uri.scheme.equals("tg", ignoreCase = true)`) before `startActivity` (`ASVS V5`).
- **Storing `Legacy183` cookies in OkHttp `CookieJar`:** Violates `D-12` and `DefaultAppContainerTest` (`CookieJar.NO_COOKIES`).

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| RFC 6455 WebSocket framing & ping/pong | Custom `Socket` frame reader/writer (like deleted `QrLogin.kt`) | `OkHttpClient.newWebSocket` + `WebSocketListener` + `pingInterval` | Handles TLS (`wss://`), HTTP/1.1 negotiation (`ONLY_HTTP1`), masking, control frames, `DynamicBaseUrlInterceptor`, and `HttpLoggingInterceptor` header redaction. |
| `Set-Cookie` header parsing | String `.split(";")` / regex | `okhttp3.Cookie.parseAll(url, headers)` | Handles quoted values, multiple `Set-Cookie` headers, case-insensitive attributes, `Path`/`Domain`, and malformed cookie rejection per RFC 6265. |
| QR matrix generation | Custom Reed-Solomon / finder encoder | `com.google.zxing:core:3.5.4` `QRCodeWriter` | Version selection, error correction, mask optimization, and scanner compatibility across Telegram clients. |
| Encrypted credential persistence | `EncryptedSharedPreferences` or custom AES wrapper | Existing `CredentialStore` (`androidx.datastore:datastore-tink:1.3.0` + `tink-android:1.24.0`) | Already provides Keystore AEAD, atomic generation tracking, `clearIfMatches`, corruption recovery, and backup exclusion (`ARCH-02`). |
| Sensitive clipboard masking | Plain `setPrimaryClip` | `ClipData` with `ClipDescription.EXTRA_IS_SENSITIVE = true` (`"android.content.extra.IS_SENSITIVE"` < API 33) | Hides the `tg://login?token=...` secret in Android 13+ clipboard preview overlays (`03-UI-SPEC.md:119`). |

---

## Common Pitfalls

### Pitfall 1: `Teldrive 1.8.3` `/api/auth/ws` Idle Read Timeout (`SocketTimeoutException` at 30s)
**What goes wrong:** `DefaultAppContainer.baseClientBuilder()` sets `readTimeout(30, SECONDS)` `[VERIFIED: DefaultAppContainer.kt:119]`. When the user opens Telegram via **Open in Telegram** and takes >30s to approve, or before Telegram emits a token rotation frame, an unmodified `readTimeout(30s)` can drop the socket while waiting.
**How to avoid:** Derive `webSocketOkHttpClient` from `authenticatedOkHttpClient.newBuilder().readTimeout(0, TimeUnit.MILLISECONDS).pingInterval(25, TimeUnit.SECONDS).build()`. Bound initial handshake/first-QR arrival with a coroutine `withTimeout(15_000)` rather than `readTimeout`.
**Warning signs:** WebSocket unexpectedly hits `onFailure` with `SocketTimeoutException: timeout` ~30s after receiving the QR code.

### Pitfall 2: `Teldrive 1.8.3` `POST /api/auth/login` Rejecting `SessionCreate` Missing Required Fields
**What goes wrong:** `1.8.3`'s `ogen` OpenAPI spec declares `SessionCreate` with 7 `required` fields (`name`, `userName`, `userId`, `isPremium`, `hash`, `expires`, `session`), even though `prepareSession` leaves `hash = ""` and `expires = "0001-01-01T00:00:00Z"` `[VERIFIED: auth.go:417-427]` and `[VERIFIED: openapi_183.json]`. Omitting `hash` or `expires` (or omitting zero-value fields via `explicitNulls = false` if nullable) fails `ogen` request validation on the server.
**How to avoid:** Decode the WebSocket `"success"` `payload` as `JsonObject` (verifying non-blank `"session"`) and forward that `JsonObject` verbatim as the body of `POST /api/auth/login`, or model all 7 non-nullable fields (`hash: String = ""`, `expires: String = "0001-01-01T00:00:00Z"`).

### Pitfall 3: `Teldrive 1.8.3` `GET /api/auth/session` Returning `204` Instead of `401`
**What goes wrong:** Relying on `GET /api/auth/session` for **Verify session** (`D-13`) returns `HTTP 204` rather than `HTTP 401` when the session is revoked or expired `[VERIFIED: auth.go:144-152]`. `AuthInterceptor` never detects a `401`, so `SessionManager.onUnauthorized` does not fire!
**How to avoid:** Run `GET /api/files?page=1&limit=1` as the primary `1.8.3` `Verify session` call (passes through `ogen` `securityHandler` -> returns `401` on invalid/revoked JWT `[VERIFIED: internal_auth.go:104-118]`, `[VERIFIED: file.go:532-538]`). Optionally call `GET /api/auth/session` after `200` to fetch `name`/`userName` for `"Session is active for %1$s."`.

### Pitfall 4: False `Session expired` Banner on Explicit **Sign out**
**What goes wrong:** Calling `POST /v1/auth/logout` (or `POST /api/auth/logout`) through `authenticatedOkHttpClient` when the server session was already revoked returns `401`, causing `AuthInterceptor` to call `SessionManager.onUnauthorized(..., expired = true)` right before `signOut()`, flashing `"Session expired — sign in again"` after the user intentionally tapped **Sign out**.
**How to avoid:** Inside `SessionManager.signOut()`, call `consumeSessionExpiredNotice()` after clearing credentials (and pass an explicit header / skip `ApiKey` `/logout` since `2.0.14` returns `404` on `ApiKey` `[VERIFIED: teldrive_2014_auth.go:520-523]`).

### Pitfall 5: OkHttp `401` Response Body Leak (`StrictMode.VmPolicy`) & Refresh Recursion
**What goes wrong:** Retrying a `401` inside `AuthInterceptor` without closing the first `Response` triggers `StrictMode.VmPolicy` `detectLeakedClosableObjects()` `[VERIFIED: TeldriveApp.kt:33]`. Routing `POST /v1/auth/refresh` through `authenticatedOkHttpClient` (with `AuthInterceptor`) causes recursion or circular DI initialization.
**How to avoid:** Always call `response.close()` before issuing the single retry; execute `POST /v1/auth/refresh` on a separate clean `OkHttpClient` without `AuthInterceptor` and with `followRedirects(false)`.

### Pitfall 6: `@Contextual` on Generated Enum Properties (`TelegramQRLoginResponse.state`, `UserProfile.role`)
**What goes wrong:** OpenAPI Generator `7.28.0` annotates `@Contextual` on enum properties (`TelegramQRLoginResponse.state`, `UserProfile.role`) `[VERIFIED: TelegramQRLoginResponse.kt:53-54]`, `[VERIFIED: UserProfile.kt:55-56]`. Adding a custom `SerializersModule` that omits them is fine (fallback serializer resolves `@Serializable` enums as verified in `DefaultAppContainerTest.generatedFilesApiDecodesAFolderAndTheOpaqueNextCursor()`), **except** if an unknown enum value is returned by a newer server: `coerceInputValues = true` coerces unknown enum values *only when the property has a Kotlin default value*! Neither `TelegramQRLoginResponse.state` nor `UserProfile.role` has a default value, so wrap `json.decodeFromString` in `try/catch (SerializationException)` cleanly.

### Pitfall 7: `LoginScreen` State Loss Across Rotation or Stale State Across Server Change
**What goes wrong:** `TeldriveNavHost.kt:125-130` currently remembers `showNotice` in `remember { mutableStateOf(false) }` while clearing `SessionManager`'s notice immediately. Rotating loses `"Session expired — sign in again"`. Conversely, keying `LoginViewModel` without `baseUrl` and `apiFamily` preserves stale QR/tab state after editing the server.
**How to avoid:** Key `LoginViewModel` with `"login_${profile.profileId}_${profile.baseUrl}_${profile.apiFamily}"` and hold `sessionExpiredNotice` in `LoginViewModel` / `rememberSaveable` until sign-in or server change (`03-UI-SPEC.md:94`).

### Pitfall 8: QR Code Unscannable in Dark Mode or Blurry on Low-DPI Screens
**What goes wrong:** Rendering transparent background modules in dark mode makes finder patterns dark-on-dark (`D-04`), and Compose `Image` bilinear upscaling blurs small `BitMatrix` grids.
**How to avoid:** Render `#000000` modules on `#FFFFFF` inside a `#FFFFFF` `Surface` with `1dp` `outlineVariant` border and `16dp` padding, and pass `filterQuality = FilterQuality.None` to `Image` (`03-UI-SPEC.md:82,110`).

---

## Code Examples

### 1. Modern `POST /v1/auth/telegram/qr/poll` Manual Adapter (`data/remote/`)
```kotlin
// Verified signatures: AuthenticationApi.kt:198-199, TelegramQRLoginPollRequest.kt:36-40,
// TelegramQRLoginResponse.kt:45-61, TelegramQRLoginState.kt:35-41, TokenPair.kt:43-56
internal interface ModernAuthManualApi {
    @POST("v1/auth/telegram/qr/poll")
    suspend fun telegramQrPollRaw(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body request: TelegramQRLoginPollRequest,
    ): Response<ResponseBody>

    @GET("v1/me")
    suspend fun verifyBearer(@Header("Authorization") authorization: String): Response<UserProfile>

    @GET("v1/me")
    suspend fun verifyApiKey(@Header("X-Api-Key") apiKey: String): Response<UserProfile>
}
```
Decoding `202` vs `200` safely (closing `ResponseBody` / `errorBody`):
```kotlin
when (response.code()) {
    200 -> {
        val raw = response.body()?.use { it.string() } ?: return ModernQrPollResult.Error
        val pair = json.decodeFromString(TokenPair.serializer(), raw)
        ModernQrPollResult.Authenticated(pair)
    }
    202 -> {
        val raw = response.body()?.use { it.string() } ?: return ModernQrPollResult.Error
        val flow = json.decodeFromString(TelegramQRLoginResponse.serializer(), raw)
        ModernQrPollResult.Pending(flow)
    }
    410 -> {
        response.errorBody()?.close()
        ModernQrPollResult.Expired
    }
    else -> {
        response.errorBody()?.close()
        ModernQrPollResult.Error
    }
}
```

### 2. Legacy `1.8.3` WebSocket QR + `POST /api/auth/login` Cookie Extraction (`data/remote/`)
```kotlin
// Verified protocol: tgdrive/teldrive d400a2df pkg/services/auth.go:221-364, 43-129
// Verified OkHttp Cookie.parseAll: javap okhttp-android-classes.jar
override fun onOpen(webSocket: WebSocket, response: okhttp3.Response) {
    // Must send {"authType":"qr"} before 1.8.3 server starts handleQRAuth (auth.go:233)
    webSocket.send("""{"authType":"qr","message":""}""")
}

// Extract access_token cookie from POST /api/auth/login 204 response:
val requestUrl = response.raw().request.url
val accessTokenCookie =
    Cookie.parseAll(requestUrl, response.headers())
        .firstOrNull { it.name == "access_token" && it.value.isNotBlank() }
```

### 3. ZXing `3.5.4` BitMatrix Encoding Off Main Thread (`core/ui/`)
```kotlin
// Verified signatures: javap zxing-core-3.5.4.jar (QRCodeWriter, BarcodeFormat, EncodeHintType, ErrorCorrectionLevel, BitMatrix)
suspend fun encodeQrMatrix(content: String, dispatchers: DispatcherProvider): BitMatrix =
    withContext(dispatchers.default) {
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 0,
        )
        QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
    }
```

### 4. Clipboard Copy with API 33+ Sensitive Preview Redaction (`D-07`, `03-UI-SPEC.md:119`)
```kotlin
// Verified against android-37.1/android.jar via javap
fun copyLoginLink(context: Context, uri: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    val clip = ClipData.newPlainText("Teldrive login link", uri).apply {
        description.extras = PersistableBundle().apply {
            val key =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ClipDescription.EXTRA_IS_SENSITIVE
                } else {
                    "android.content.extra.IS_SENSITIVE"
                }
            putBoolean(key, true)
        }
    }
    clipboard.setPrimaryClip(clip)
}
```

---

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Deleted `QrLogin.kt` raw `java.net.Socket` text frames + `EncryptedSharedPreferences` | OkHttp `5.5.1` `WebSocket` + `POST /api/auth/login` + DataStore Tink AEAD `LegacySessionCookie` (`D-12`) | Phase 1–3 (`2026-12`) | Eliminates raw socket security/TLS gaps and `security-crypto` deprecation. |
| Teldrive `1.8.3` WebSocket-only QR | Dual-family (`2.0.14+` REST QR + API Key/Bearer JWT + `/v1/auth/refresh`, plus `1.8.3` WS QR + cookie) | Phase 02.1–3 (`2026-12`) | Single Android UI supports both active server families cleanly. |

---

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Telegram mobile app installed on physical user test device handles `tg://login?token=...` via `Intent.ACTION_VIEW` without extra package flags | Architecture Patterns / `D-04`, `D-07` | Low — `ActivityNotFoundException` fallback (`Copy login link` + QR scan from second device) is already required by `D-07` and verified in unit tests; physical Telegram handoff stays a manual UAT item per `AGENTS.md`. |
| A2 | `MockWebServer` / host tests cannot exercise Android `ClipboardManager` or Android Keystore hardware backing without Robolectric/device | Validation Architecture | Low — `TestAeadProvider` covers Tink AEAD on JVM (`StorageTestFixture.kt`), and `ClipboardManager` / `ActivityNotFoundException` UI interactions are verified via callback/state tests + manual device UAT. |

---

## Open Questions (RESOLVED)

1. **Network (`IOException`) failure during `POST /v1/auth/refresh` (`D-10`):**
   - What we know: HTTP `401`/non-2xx/malformed refresh response unambiguously rejects the session and clears credentials (`NeedsAuth` + `"Session expired — sign in again"`).
   - What's unclear: If the device drops Wi-Fi *after* receiving an API `401` and the immediate `POST /v1/auth/refresh` hits a transient `IOException`, should it keep the token (letting the next request retry refresh) or clear it immediately?
   - **RESOLVED (`03-01` & `03-02`):** Follow `D-10` literally ("if refresh fails (including `401`)... clear only the matching credential") for HTTP errors, invalid payloads, blocked redirects, and `IOException`, while propagating `CancellationException` / `InterruptedException` without clearing. Covered in `AuthInterceptorTest` and `ModernAuthRepositoryTest`.

2. **Server-side rate limit (`429`) during Modern QR polling:**
   - What we know: `api/teldrive.openapi.yaml:204-209` includes `429` on `/v1/auth/telegram/qr/poll`.
   - **RESOLVED (`03-02`):** Use an injectable `pollIntervalMs = 2_000L` default (fast-overridden in JVM tests); on HTTP `429`, honor integer `Retry-After` clamped to `1..10s` (default `5s` when absent/invalid) for up to 2 consecutive retries before emitting recoverable poll failure (`Retry QR sign-in`). Covered in `ModernAuthRepositoryTest`.

---

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| **JDK 17** (`source /tmp/opencode/env.sh`) | Gradle build, Kotlin compile, JUnit tests | ✓ | `17` (`/tmp/opencode/jdk17`) | — |
| **Android SDK (`compileSdk 37.1`)** | `:app:compileDebugKotlin`, `:app:lintDebug`, `:app:assembleDebug` | ✓ | `37.1` (`/tmp/opencode/android-sdk`) | — |
| **Gradle Wrapper** | All build/test gates | ✓ | `9.9.1` (`./gradlew --no-daemon`) | — |
| **`adb` / Android Emulator / Device** | On-device launch, Telegram `ACTION_VIEW` handoff, live `1.8.3` / `2.0.14` UAT | ✗ | — (`AGENTS.md:5-9`) | Host JVM + `MockWebServer` tests; user runs manual UAT via signed GitHub Pre-release APK (`AGENTS.md:22-43`). |

---

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit `4.13.2`, `kotlinx-coroutines-test` `1.11.0`, `okhttp3:mockwebserver3` `5.5.1`, `okhttp3:okhttp-tls` `5.5.1` |
| Config file | `app/build.gradle.kts`, `gradle/libs.versions.toml`, `.github/workflows/ci.yml` |
| Env activation | `source /tmp/opencode/env.sh` (on this remote host before invoking `./gradlew`) |
| Quick run command | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.feature.auth.*" --no-daemon` |
| Full suite command | `./gradlew :app:openApiGenerate :ktfmtCheckScripts :app:ktfmtCheck :app:verifyGeneratedOpenApiDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:verifyFossDependencies --no-daemon` |

Baseline `:app:testDebugUnitTest --no-daemon` executed during this session in **21s** and passed (`BUILD SUCCESSFUL`).

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| **AUTH-01** | Modern QR `201 -> 202 (pending / updated qrUrl / password_required) -> 200 TokenPair`, `verify-password` `200`/`401`/`410`, `410` expiry, cancel, `Idempotency-Key` UUID header, ZXing `BitMatrix` encoding | JVM Unit (`MockWebServer`) | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.data.repository.ModernAuthRepositoryTest" --tests "io.github.mndl27.teldrive.core.ui.QrCodeEncoderTest" --no-daemon` | ❌ Wave 0 |
| **AUTH-02** | Explicit `API Key` (`X-Api-Key`) vs `Bearer JWT` (`Authorization: Bearer`) `GET /v1/me` pre-save verification, `401`/`403`/redirect/network rejection without saving, save on `200` | JVM Unit (`MockWebServer`) | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.data.repository.ModernAuthRepositoryTest" --tests "io.github.mndl27.teldrive.feature.auth.LoginViewModelTest" --no-daemon` | ❌ Wave 0 |
| **AUTH-03** | Serialized `POST /v1/auth/refresh` on `401` (`TokenPair` rotates & retries once; concurrent `401`s fire 1 refresh; failed refresh or `ApiKey`/`Legacy183` clears matching credential & sets `sessionExpiredNotice`); `signOut` / `resetServer`; `NavHost` notice & edit/stack policy | JVM Unit (`MockWebServer`) | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.core.network.interceptors.AuthInterceptorTest" --tests "io.github.mndl27.teldrive.core.session.SessionManagerTest" --tests "io.github.mndl27.teldrive.navigation.TeldriveNavHostPolicyTest" --no-daemon` | ✅ (extend existing) |
| **LEGACY-02** | `1.8.3` WS `/api/auth/ws` (`{"authType":"qr"}` -> token frames -> 2FA `{"authType":"2fa","password":...}` -> `success` -> `POST /api/auth/login` `204` + `Set-Cookie: access_token`), unexpected close -> Retry (`D-11`), Tink-encrypted `LegacySessionCookie` origin/family scoping & `AuthInterceptor` `Cookie` isolation (`D-12`), `1.8.3` `Verify session` `401` (`GET /api/files?page=1&limit=1`) | JVM Unit (`MockWebServer` WS + HTTP) | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.data.repository.LegacyAuthRepositoryTest" --tests "io.github.mndl27.teldrive.core.storage.CredentialStoreTest" --tests "io.github.mndl27.teldrive.feature.files.FilesPlaceholderViewModelTest" --no-daemon` | ❌ Wave 0 (+ extend `CredentialStoreTest`) |
| **ARCH-01 / ARCH-02** | Generated OpenAPI imports isolated inside `data/`; zero `EncryptedSharedPreferences`; zero non-FOSS runtime deps | JVM Guard + Gradle Task | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.architecture.ArchitectureImportGuardTest" :app:verifyFossDependencies --no-daemon` | ✅ |

### Sampling Rate
- **Per task commit:** Targeted `--tests` for the touched repository / interceptor / ViewModel + `ArchitectureImportGuardTest` (`< 25s`).
- **Per wave merge:** `./gradlew :app:ktfmtCheck :app:lintDebug :app:testDebugUnitTest --no-daemon`.
- **Phase gate:** Full CI command (`openApiGenerate`, `ktfmtCheckScripts`, `ktfmtCheck`, `verifyGeneratedOpenApiDebug`, `lintDebug`, `testDebugUnitTest`, `assembleDebug`, `verifyFossDependencies`) green before `/gsd-verify-work` + manual device UAT via GitHub Pre-release APK.

### Wave 0 Gaps
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/data/repository/ModernAuthRepositoryTest.kt` — covers `AUTH-01`, `AUTH-02`
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/data/repository/LegacyAuthRepositoryTest.kt` — covers `LEGACY-02` (`MockResponse.Builder().webSocketUpgrade(...)` + `/api/auth/login` + `/api/files?page=1&limit=1`)
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/core/ui/QrCodeEncoderTest.kt` — covers ZXing `3.5.4` matrix encoding on `tg://login`
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/feature/auth/LoginViewModelTest.kt` — covers `D-01`–`D-09`, `D-11`, cancellation, rotation survival, and notice handling
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/feature/files/FilesPlaceholderViewModelTest.kt` — covers `D-13` (`Verify session`, `Sign out`, `Reset server`)
- [ ] Extend `AuthInterceptorTest.kt`, `CredentialStoreTest.kt`, `SessionManagerTest.kt`, and `TeldriveNavHostPolicyTest.kt` for `TokenPair` serialized `401` refresh, `LegacySessionCookie` Tink encryption & origin isolation, `signOut`/`resetServer`, and `2.0.14`/`1.8.3` unauthenticated route allowlist.

**Manual-only device checks (cannot run on remote host per `AGENTS.md`):**
1. Live `1.8.3` QR sign-in (with Telegram **Open in Telegram** + backgrounding + optional 2FA), process-death persistence (`FilesPlaceholderScreen`), **Verify session**, live session revocation `401` -> `LoginScreen` (`Session expired — sign in again`), **Sign out**, and **Change server** (`Reset server`).
2. Live `2.0.14+` QR sign-in + API Key / Bearer JWT sign-in + live `401` token refresh / expiry.
3. Missing Telegram `ActivityNotFoundException` fallback + **Copy login link** masked clipboard preview on Android 13+.
4. Light/dark QR contrast, 200% font scale scrolling, IME resize on 2FA / Key fields, and rotation during QR/2FA/Key entry.

---

## Security Domain

### Applicable ASVS Categories (ASVS Level 1)

| ASVS Category | Applies | Standard Control |
|---------------|---------|------------------|
| **V2 Authentication** | yes | Explicit `API Key` vs `Bearer JWT` selection (`D-08`); pre-save `GET /v1/me` validation (`D-09`); single-attempt serialized `/v1/auth/refresh` + generation-guarded `clearIfMatches` on `401` (`D-10`); explicit **Sign in with Telegram** user trigger (`D-03`). |
| **V3 Session Management** | yes | Encrypted `CredentialStore` (`Tink AEAD` + Android Keystore); `CookieJar.NO_COOKIES` & `followRedirects(false)` / `followSslRedirects(false)`; origin + `Legacy183` family binding on `LegacySessionCookie` (`D-12`); best-effort remote `/logout` on sign-out. |
| **V4 Access Control** | yes | `AuthInterceptor` injects credentials only on same-origin `/api/` paths (never unauthenticated routes or external redirects); `reconcileNavigationStack` enforces `SessionState` root gating. |
| **V5 Input Validation** | yes | Reject blank inputs before network requests; validate `tg://` scheme on server-supplied `qrUrl` before launching `Intent.ACTION_VIEW`; verify `access_token` cookie via `Cookie.parseAll` and reject control chars / `;` / `,`; enforce `DynamicBaseUrlInterceptor` cleartext consent (`D-06`). |
| **V6 Cryptography** | yes | Reuse `CredentialStore` (`datastore-tink:1.3.0` + `tink-android:1.24.0`); zero custom crypto; never log `Authorization`, `X-Api-Key`, `Cookie`, `Set-Cookie`, or 2FA passwords (`REDACTED_HEADERS` + `Credential.toString()` redaction). |

### Known Threat Patterns for Android Dual-Backend Auth

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| **Credential / Cookie Leakage Across Redirects or Origins** | Information Disclosure | `followRedirects(false)` & `followSslRedirects(false)` on all auth/runtime clients; `CookieJar.NO_COOKIES`; `LegacySessionCookie.boundOrigin` + `ServerApiFamily.Legacy183` checks in `AuthInterceptor` (`D-12`). |
| **Stale `401` Race Wiping Freshly Rotated / Re-logged Credential** | Elevation / Availability (DoS) | Serialize `POST /v1/auth/refresh` under `refreshMutex`, re-check `ActiveRequestSnapshot` (`profileGeneration`, `credentialGeneration`), and call `CredentialStore.clearIfMatches` (`D-10`). |
| **Intent Hijacking via Server-Supplied QR `qrUrl`** | Tampering / Spoofing | Validate `Uri.parse(qrUrl)` has `scheme.equals("tg", ignoreCase = true)` before `startActivity(Intent(ACTION_VIEW, ...))`. |
| **Sensitive Login Link / Secret Exposure in Logs or Clipboard Preview** | Information Disclosure | Override `toString()` on all `Credential` variants (`[redacted]`); never log request/response bodies containing tokens or 2FA passwords (`Level.HEADERS` + `REDACTED_HEADERS`); set `ClipDescription.EXTRA_IS_SENSITIVE = true` on `Copy login link`. |

---

## Sources

### Primary (HIGH confidence — directly read/verified in session)
- Repository files: `03-CONTEXT.md`, `03-UI-SPEC.md`, `02-CONTEXT.md`, `02.1-RESEARCH.md`, `AGENTS.md`, `teldrive_android_implementation_plan.md`, `api/TELDRIVE_VERSION`, `api/teldrive.openapi.yaml`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, `Credential.kt`, `CredentialStore.kt`, `ServerProfile.kt`, `SessionManager.kt`, `SessionState.kt`, `NetworkConfig.kt`, `DynamicBaseUrlInterceptor.kt`, `AuthInterceptor.kt`, `DefaultAppContainer.kt`, `TeldriveNavHost.kt`, `TeldriveApp.kt`, `ArchitectureImportGuardTest.kt`, `AuthInterceptorTest.kt`, `DefaultAppContainerTest.kt`, `ServerSetupViewModel.kt`, `ServerSetupScreen.kt`
- Generated OpenAPI Kotlin sources: `app/build/generated/openapi/src/main/kotlin/io/github/mndl27/teldrive/data/remote/generated/` (`AuthenticationApi.kt`, `AccountApi.kt`, `TelegramQRLoginResponse.kt`, `TelegramQRLoginState.kt`, `TelegramQRLoginPollRequest.kt`, `TelegramPasswordVerifyRequest.kt`, `TokenPair.kt`, `UserProfile.kt`, `RefreshTokenRequest.kt`, `ErrorEnvelope.kt`, `ErrorDetail.kt`, `FileEntry.kt`)
- Upstream Teldrive `1.8.3` source (`tgdrive/teldrive` commit `d400a2df41db17ba220cd06973fc8df5c6f2854c` & `tgdrive/teldrive-docs` commit `2944a7548c2cbbde220cd06973fc8df5c6f2854c`): `pkg/services/auth.go`, `pkg/services/api.go`, `pkg/services/file.go`, `pkg/services/user.go`, `pkg/types/types.go`, `internal/auth/auth.go`, `cmd/run.go`, `openapi/openapi.json`
- Upstream Teldrive `2.0.14` source (`tgdrive/teldrive` commit `a7c3e59f979e20a1d01bb3be77f5a7e96a9b7dc7`): `internal/authn/service.go`, `internal/api/handler_browser_auth.go`, `internal/api/handler_domains.go`, `internal/api/support.go`, `internal/api/security.go`
- Library bytecode / source verification on host: `okhttp-android-classes.jar` (`RealWebSocket`, `Cookie.parseAll`, `OkHttpClient.Builder`), `mockwebserver3-5.5.1.jar` (`MockResponse.Builder.webSocketUpgrade`), `core-3.5.4.jar` + `core-3.5.4.pom` (`QRCodeWriter`, `EncodeHintType`, `BitMatrix`, `ErrorCorrectionLevel`), `android-37.1/android.jar` (`ClipDescription.EXTRA_IS_SENSITIVE`), `m3src` (`TabRow.kt`, `SegmentedButton.kt`), and live `./gradlew :app:testDebugUnitTest --no-daemon` baseline run.

### Secondary (MEDIUM confidence)
- WebSearch technical reference summaries cross-checked against host JAR bytecode for `OkHttpClient.newWebSocket`, `ZXing QRCodeWriter`, and `ClipDescription.EXTRA_IS_SENSITIVE`.

### Tertiary (LOW confidence)
- None (all behavioral claims verified against source code or bytecode; physical Telegram app handoff & Android hardware Keystore UAT remain manual device checks).

---

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — every coordinate and signature verified in `gradle/libs.versions.toml`, Maven Central POM, and extracted JAR/SDK bytecode.
- Architecture: HIGH — both `2.0.14` and `1.8.3` wire contracts verified directly against upstream Go handlers and generated Kotlin sources; existing Phase 2 tests and `ArchitectureImportGuardTest` establish exact seams.
- Pitfalls: HIGH — uncovered directly by inspecting `1.8.3` (`auth.go`, `file.go`, `openapi.json`), `2.0.14` (`support.go`, `authn/service.go`), OkHttp `RealWebSocket` bytecode, and `TeldriveNavHost.kt`.

**Research date:** 2026-12-08
**Valid until:** 2027-01-07 (30 days — pinned dependency matrix and pinned upstream server versions `1.8.3` / `2.0.14`)
