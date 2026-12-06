# Phase 2: Storage, Session Gate & Server Setup - Research

**Researched:** 2026-12-06
**Domain:** Jetpack DataStore (`1.3.0`), Tink AEAD + Android Keystore (`1.24.0`), Reactive Session State, OkHttp 5 Interceptors & Redirect/401 Lifecycle, URL Normalization, Navigation 3 (`1.2.2`) Offline Gate, Material 3 Setup UI
**Confidence:** HIGH (all library signatures, DataStore/Tink/Nav3/OkHttp internals, OpenAPI schemas, and repo contracts verified directly against extracted sources, AAR/JAR bytecode, and local Gradle test execution; device UI/Keystore rendering remains CI/manual-device verified)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### URL Normalization & Path Rules
- **D-01 (Scheme inference):** When the user omits a scheme, infer `http://` for `localhost`, single-label hostnames, RFC 1918 IPv4 addresses (`10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`), Tailscale CGNAT IPv4 addresses (`100.64.0.0/10`), homelab TLDs (`.local`, `.lan`, `.home.arpa`, `.internal`), and local IPv6 literals (`::1`, `fe80::`, `fc00::/7`). Infer `https://` for public multi-label domains and Tailscale MagicDNS (`*.ts.net`, matching Tailscale Serve TLS). Explicit `http://` or `https://` entered by the user always overrides host inference; when no scheme is entered, explicit `:80` infers `http://` and explicit `:443` infers `https://`.
- **D-02 (IPv6 & host/path canonicalization):** Trim leading/trailing whitespace, auto-bracket bare IPv6 literals when unbracketed, lowercase scheme and host, preserve subpath case, normalize default ports (`:80` on `http`, `:443` on `https`), and store the canonical `ServerProfile.baseUrl` without a trailing slash (e.g., `https://host` or `https://host/teldrive`). — **Reversibility:** `one-way` — canonical `baseUrl` formatting is persisted in `ProfileStore` and matched against runtime origins/credentials; changing canonical format later requires a DataStore migration on upgrades.
- **D-03 (Subpaths & `/api/` derivation):** Strip a pasted trailing `/api` or `/api/` suffix from the canonical stored server URL while keeping custom reverse-proxy subpaths intact (`https://host/teldrive` stores as `https://host/teldrive`). Retrofit and `DynamicBaseUrlInterceptor` always target `<storedBase>/api/`. If a user pastes a deeper `/api/...` path (such as `/api/health/live`), do not auto-truncate past `/api` — surface an inline validation hint instead.
- **D-04 (Rejected URL components):** Reject query strings (`?`), fragments (`#`), embedded `user:pass@` userinfo, and non-HTTP(S) schemes with a clear inline validation hint rather than silently stripping them (aligns with `DefaultAppContainer.createRetrofit` preconditions and avoids credential leakage).

#### Cleartext HTTP & Health/Version Policy
- **D-05 (Cleartext gating):** Allow `http://` without extra confirmation for local/LAN/Tailscale IP/homelab hosts (`D-01` local set). For public/remote `http://` hosts (and non-local hosts with explicit `http://`), require an explicit user confirmation warning *before* sending any network probe over cleartext HTTP, and persist `allowCleartext = true` on that `ServerProfile`.
- **D-06 (Runtime cleartext enforcement):** Keep OS `network_security_config` configured to allow dynamic LAN/Tailscale IP cleartext connections at runtime (Android XML `<domain>` cannot statically enumerate arbitrary RFC 1918/Tailscale IPs), while enforcing cleartext policy in app code: `DynamicBaseUrlInterceptor` must reject non-local `http://` requests unless the active `ServerProfile` matches a confirmed `allowCleartext = true` record for that origin.
- **D-07 (Server version policy):** Parse `HealthStatus.version` (`major.minor.patch`, stripping an optional leading `v` and build/prerelease suffixes cleanly against minimum `2.0.14` from `api/TELDRIVE_VERSION`). Block saving parsed versions `< 2.0.14` as incompatible; allow unparseable or `dev` version strings with an explicit non-blocking confirmation warning.
- **D-08 (Health status & TLS failure feedback):** On `GET /health/live` (`HealthStatus`), accept `status == ok` cleanly; treat `status == degraded` as reachable with a non-blocking warning banner + confirmation ("Continue anyway"); block saving on non-2xx HTTP status, malformed JSON, or network error. Surface untrusted/self-signed HTTPS certificate failures with a dedicated TLS certificate error hint (note proxy/HTTP alternatives where applicable; TOFU/custom CAs remain deferred to `v0.5.0`).
- **D-09 (Setup-only network probe vs offline launch):** Run `/health/live` probing during server setup and server edits only, caching `lastVerifiedVersion` on `ServerProfile`. Cold app launch derives `SessionState` purely offline from `ProfileStore` + `CredentialStore` so returning launches are never blocked or invalidated when the server is temporarily unreachable.

#### Storage, Keystore & Session State Contract
- **D-10 (ProfileStore schema & corruption recovery):** Persist a single `ServerProfile` keyed for `profileId = "default"` (holding `profileId`, canonical `baseUrl`, `allowCleartext`, `lastVerifiedVersion`, and `updatedAtEpochMs`) in DataStore (`ProfileStore`). Attach a `ReplaceFileCorruptionHandler` that resets corrupted profile storage cleanly to empty (`NeedsServerSetup`) and clears any orphaned credentials alongside it. — **Reversibility:** `one-way` — changing stored DataStore keys/format after release requires a storage migration.
- **D-11 (Tink AEAD CredentialStore schema):** Encrypt and persist credentials via Tink AEAD (`androidx.datastore:datastore-tink` + `com.google.crypto.tink:tink-android` backed by Android Keystore, no `EncryptedSharedPreferences`). Model `Credential` as a tagged payload supporting Bearer `TokenPair` (`accessToken`, `refreshToken`, `expiresAtEpochMs`) and Personal `ApiKey` (`X-Api-Key`), matching Teldrive's mobile OpenAPI schemes (`teldrive.openapi.yaml`) without maintaining a browser `CookieJar`. — **Reversibility:** `one-way` — changing the encrypted payload contract after Phase 2/3 requires DataStore schema migration or signing users out.
- **D-12 (Backup exclusion & Keystore recovery):** Exclude Tink keysets and encrypted DataStore credential files from Android cloud/device backup rules (`android:fullBackupContent` / `android:dataExtractionRules`). On Tink `GeneralSecurityException` or DataStore `CorruptionException` inside `CredentialStore`, wipe/re-initialize the unreadable keyset and credential store gracefully and fall back to `SessionState.NeedsAuth` while keeping the non-secret `ServerProfile` intact.
- **D-13 (SessionManager reactive gate):** `SessionManager` combines `ProfileStore` and `CredentialStore` into `StateFlow<SessionState>` with four states: `Loading`, `NeedsServerSetup`, `NeedsAuth(profile, sessionExpiredNotice)`, and `Authenticated(profile, credential)`. — **Reversibility:** `costly` — Phase 3–6 navigation and repositories observe this shared state contract.

#### HTTP Interceptors, Redirects & 401 Lifecycle
- **D-14 (DynamicBaseUrlInterceptor fail-fast & subpath rewriting):** Read the active `ServerProfile` on runtime API requests: fail fast with a descriptive `IOException` when no server is configured so `NetworkConfig.PLACEHOLDER_BASE_URL` (`https://placeholder.invalid/`) never triggers DNS resolution; splice any custom reverse-proxy subpath ahead of `/api/`; enforce `D-06` runtime cleartext consent. Candidate probes on `ServerSetupScreen` use a dedicated unauthenticated Retrofit instance built for the candidate URL (bypassing `DynamicBaseUrlInterceptor` and `AuthInterceptor`).
- **D-15 (AuthInterceptor header injection):** Inject `Authorization: Bearer <accessToken>` (for `TokenPair`) or `X-Api-Key: <apiKey>` (for `ApiKey`) only on active-server API calls when the caller has not already explicitly supplied `Authorization` or `X-Api-Key`. Skip credential injection on unauthenticated routes (`/health/live`, `/v1/auth/telegram/*`, `/v1/auth/refresh`, `/v1/public/*`). — **Reversibility:** `costly` — all Phase 3+ authenticated Retrofit clients depend on this header/exclusion behavior.
- **D-16 (HTTP 401 invalidation & Login banner):** When an active-server authenticated call receives `HTTP 401`, atomically clear `CredentialStore` only if the outgoing request carried the currently stored credential (preventing stale/superseded in-flight calls or unauthenticated endpoints from wiping fresh credentials), keep `ServerProfile` intact so `SessionManager` transitions to `NeedsAuth`, and emit a one-shot `"Session expired — sign in again"` notice for the Login screen.
- **D-17 (Credential clearing on server change):** When saving `ServerProfile` from `ServerSetupScreen`, if the canonical `baseUrl` changed (scheme, host, port, or subpath), clear `CredentialStore` immediately before activating the new profile so old tokens never leak to a different server; if the canonical `baseUrl` is unchanged, preserve existing saved credentials.
- **D-18 (Redirect handling — runtime vs setup probe):** Disable both `followRedirects` and `followSslRedirects` on the Phase 2 runtime and setup probe clients. Keep the unauthenticated Phase 1 base client behavior documented in `01-CONTEXT.md` `D-22`. Runtime OkHttp requests fail cleanly on all `3xx` responses so credentials are never forwarded across redirects. During unauthenticated `ServerSetupScreen` `/health/live` probing, inspect `3xx` `Location` headers: reject `HTTPS -> HTTP` downgrades and external cross-site SSO redirects, and surface `HTTP -> HTTPS` or same-registrable-domain HTTPS redirect targets as a clickable `"Use redirected URL"` confirmation rather than auto-following.

#### Server Setup UX, Navigation Gate & UI Polish Carryovers
- **D-19 (Cold-launch routing & Nav3 gate):** Hold a neutral `Loading` gate (no `ServerSetupScreen` flash) until `SessionManager` emits from DataStore, then set the Nav3 root to `AppRoute.Setup` (`ServerSetupScreen`), `AppRoute.Login` placeholder (displaying saved canonical server URL, `lastVerifiedVersion` when available, `"Change server"` action, and optional one-shot `401` expiry notice — no fake login fields), or `AppRoute.Files` placeholder.
- **D-20 (Two-step setup flow, preview & warning card):** Present a single URL field (`KeyboardType.Uri`, `ImeAction.Done` submits) on `ServerSetupScreen`. Show a live normalized URL preview caption beneath the field whenever input is normalized/inferred, keep **Connect** enabled only when non-blank (`ImeAction.Done` on blank triggers an inline hint), enforce pre-probe public `http://` consent *before* sending `/health/live`, display an inline spinner + **Cancel** / edit-cancellation support during the `10s` derived setup probe timeout, show tailored inline errors (DNS, connection refused, timeout, TLS certificate, 404 subpath hint, malformed JSON, `< 2.0.14`), and use an inline warning card with **"Continue anyway"** for cleartext / `status: degraded` / unparseable-or-dev version confirmations.
- **D-21 (Save, edit & rotation lifecycle):** `ServerSetupViewModel` preserves user input and warning state across configuration changes/rotation (clearing active probes and warnings whenever raw text edits occur). On valid `/health/live` + required confirmations, save `ServerProfile` immediately without a separate Test-then-Save step: first-time setup resets Nav3 root to `AppRoute.Login`, whereas **Change server** pushes `AppRoute.Setup` pre-filled with the saved canonical URL so system Back cancels edits cleanly back to `AppRoute.Login`.
- **D-22 (Phase 1 UI polish carryovers folded into Phase 2):** Address open UI items tracked in `.planning/WINDOWS.md` alongside `ServerSetupScreen`: make setup layout vertically scrollable with `imePadding()` (large-font & landscape safe), remove the hardcoded `"Target: Teldrive v2.0.14+"` placeholder footer in favor of concise helper copy, wire adaptive launcher icon XML (`mipmap-anydpi-v26/`) with harmonized palette in `ic_launcher_foreground.xml`, and add `values-night/themes.xml` dark window background to remove the cold-start white flash in dark mode.

### Claude's Discretion
- Exact `ServerSetupScreen` helper wording, spacing, iconography, and Material 3 color token mappings within `TeldriveTheme`.
- Exact DataStore serialization library choice between `datastore-preferences` and JSON-backed `DataStore<ServerProfile>` / `DataStore<Credential?>` (keeping `D-10`/`D-11` field contracts intact).
- Internal package/file layout under `core/storage/`, `core/network/`, and `feature/setup/`, plus exact unit/Robolectric/instrumentation test class decomposition.

### Deferred Ideas (OUT OF SCOPE)
- Multi-profile switcher UI and multiple saved server profiles (`v0.5.0`)
- Automatic LAN vs remote endpoint failover (`v0.5.0`)
- TOFU certificate pinning and user-imported custom CAs (`v0.5.0`)
- Custom reverse-proxy headers support (`v0.5.0`)
- Real Telegram phone/OTP/2FA/QR/API-key login flows and token refresh interceptor (`Phase 3`)
- Full file browser screen implementation (`Phase 4`)
</user_constraints>

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| **SETUP-01** | User can add a Teldrive server with normalized URL input, a `GET /health/live` compatibility probe using the response's `version` field, and warnings for incompatible versions or cleartext remote HTTP. | Verified `SystemApi.healthLive()` + `HealthStatus(status, version)` contract (`SystemApi.kt`, `HealthStatus.kt`), `BuildConfig.MIN_TELDRIVE_VERSION` tied to `app/build.gradle.kts` `teldriveVersion` (`2.0.14`), `okhttp3.HttpUrl.topPrivateDomain()` in `okhttp:5.5.1` for `D-18` redirect checks, `ServerUrlNormalizer` + `HostClassifier` rules, and `02-UI-SPEC.md` layout/copy contract. |
| **SETUP-02** | The server profile persists across app restarts and process death. | Verified `androidx.datastore:datastore:1.3.0` (`DataStoreFactory` / `FileStorage` / `ReplaceFileCorruptionHandler`) storing `ServerProfile` keyed by `profileId = "default"`, offline cold-launch `SessionManager` derivation (`D-09`, `D-13`), and Navigation 3 `rememberNavBackStack` + `Loading` gate (`D-19`, `D-21`). |
| **ARCH-02** | Credentials are stored via DataStore + Tink AEAD keyed by `profileId`; `EncryptedSharedPreferences` is not used. | Verified `androidx.datastore:datastore-tink:1.3.0` (`AeadSerializer`) + `com.google.crypto.tink:tink-android:1.24.0` (`AndroidKeysetManager`, `PredefinedAeadParameters.AES256_GCM`, `RegistryConfiguration.get()`), lazy IO-thread initialization avoiding `StrictMode` violations, backup exclusion rules (`fullBackupContent` + `dataExtractionRules`), Keystore/corruption recovery, and existing `ArchitectureImportGuardTest` prohibition of `androidx.security.crypto` / `EncryptedSharedPreferences`. |
</phase_requirements>

---

## Project Constraints (from HERMES.md / Implementation Plan)

No `./HERMES.md` or `./.hermes/HERMES.md` exists in the repository (`ls` confirmed absence). The following locked project constraints apply alongside `02-CONTEXT.md` and `02-UI-SPEC.md`:

- **Implementation Plan Guardrails** `[VERIFIED: teldrive_android_implementation_plan.md:149-157]`:
  1. `No EncryptedSharedPreferences: Always use DataStore 1.3.0 + datastore-tink:1.3.0 + tink-android:1.24.0.`
  2. `No AGP 9 Plugin Conflict: Never apply org.jetbrains.kotlin.android alongside AGP 9.5.3.`
  3. `No Generated DTOs Outside data/: Map OpenAPI DTOs to domain models inside data/mapper/.`
  4. `No Heap Buffering of Large Files: Never call .readBytes() on upload URIs or download streams.`
  5. `No Global Trust-All SSL: Scope all custom TLS trust strictly per endpoint via TlsTrustConfig.`
  6. `No Location Permission for LAN Detection: Use ConnectivityManager + timed LAN probing.`
  7. `No Play Services Dependencies: Keep the dependency tree 100% FOSS for F-Droid.`
- **Mechanical `ARCH-01` & `ARCH-02` Import Guard** `[VERIFIED: app/src/test/kotlin/io/github/mndl27/teldrive/architecture/ArchitectureImportGuardTest.kt:47-80,113-119]`:
  > `const val GENERATED_PACKAGE_MARKER = "data.remote.generated"`
  > `const val DATA_PACKAGE_PATH = "/io/github/mndl27/teldrive/data/"`
  > `const val DEPRECATED_CRYPTO_PACKAGE = "androidx.security.crypto"`
  > `const val DEPRECATED_CRYPTO_CLASS = "EncryptedSharedPreferences"`
  - **Implication for Phase 2:** All code referencing `SystemApi` or `HealthStatus` MUST live under `io.github.mndl27.teldrive.data` (e.g., `data/remote/` or `data/repository/`), never in `core/network/`, `di/`, `navigation/`, or `feature/setup/`.
- **StrictMode in Debug Builds** `[VERIFIED: app/src/main/kotlin/io/github/mndl27/teldrive/TeldriveApp.kt:28-36]`:
  > `StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())`
  > `StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().penaltyLog().build())`
  - **Implication for Phase 2:** Neither `TeldriveApp.onCreate()` nor `DefaultAppContainer` constructor may perform synchronous disk, `SharedPreferences`, or Android Keystore I/O on the main thread.
- **UI & Copy Contract** `[VERIFIED: .planning/phases/02-storage-session-gate-server-setup/02-UI-SPEC.md:93-130]`:
  - All English copy, spacing (`4/8/16/24/32/48dp`), typography, max width (`560dp`), RTL explicit LTR URL display, live-region accessibility announcements, `Cancel` content description (`"Cancel connection check"`), and launch polish (`WINDOWS.md` rows 5–8) are governed by the approved `02-UI-SPEC.md`.
- **CI & Formatting Gates** `[VERIFIED: .github/workflows/ci.yml:107]`:
  > `./gradlew :app:openApiGenerate :ktfmtCheckScripts :app:ktfmtCheck :app:verifyGeneratedOpenApiDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:verifyFossDependencies --no-daemon`

---

## Summary

Phase 2 replaces the Phase 1 placeholder shell with the persistent storage, session-gate, HTTP interceptor, and server-setup foundation (`SETUP-01`, `SETUP-02`, `ARCH-02`). Inspecting the actual `androidx.datastore:datastore:1.3.0`, `androidx.datastore:datastore-tink:1.3.0`, `com.google.crypto.tink:tink-android:1.24.0`, `androidx.navigation3:navigation3-runtime/ui:1.2.2`, and `okhttp:5.5.1` artifacts alongside the existing codebase surfaces five decisive design constraints that must shape the Phase 2 plans:

1. **Tink keyset initialization stays lazy, encrypted, and on IO.** The pinned Android keyset convenience manager can silently generate a cleartext keyset if Keystore is unavailable. Use the pinned encrypted keyset format API with an Android Keystore AEAD and put the app credential payload behind DataStore's `AeadSerializer`. The store coordinates bounded recovery outside DataStore corruption callbacks. A failed recovery leaves the app unauthenticated with the server profile intact.

2. **Deadlock-Safe Cross-Store Recovery & Stale-401 Guard:** `datastore-core` explicitly forbids calling any DataStore API from inside `CorruptionHandler.handleCorruption` (`"This function should not interact with any DataStore API - doing so can result in a deadlock"`). To satisfy `D-10` (clearing orphaned credentials if `ProfileStore` corrupts) without deadlocking, `ProfileStore`'s `ReplaceFileCorruptionHandler` should reset profile state to empty and signal `SessionManager` (or `SessionManager` reconciles `profile == null && credential != null` on `dispatchers.io` outside the corruption callback). Similarly, `AuthInterceptor` must pass the exact `sentCredential` it injected to `sessionManager.onUnauthorized(profileId, sentCredential)` using an atomic `updateData` compare-and-clear so concurrent or superseded `401`s never wipe fresh tokens or emit duplicate expiry banners.
3. **Generated OpenAPI Boundary (`ARCH-01`) & Navigation 3 Root-Reset Rules:** `ArchitectureImportGuardTest` rejects any `data.remote.generated` reference outside `io.github.mndl27.teldrive.data/`. Thus, the `GET /health/live` probe adapter calling `SystemApi.healthLive()` and mapping `HealthStatus` (`status`, `version`) must reside in `data/` (e.g. `data/remote/` or `data/repository/`), returning a `core/` or `data/model/` domain result to `ServerSetupViewModel`. In `TeldriveNavHost` (`navigation3-ui:1.2.2`), `NavDisplay` throws `IllegalArgumentException` if `backStack` is empty (`require(backStack.isNotEmpty())`), and `rememberNavBackStack` caches its initial element on first composition — so `TeldriveNavHost` must render the neutral `Loading` screen *before* composing `rememberNavBackStack`, and perform root resets inside `Snapshot.withMutableSnapshot { ... }`.

**Primary recommendation:** Use JSON-backed `DataStore<StoredProfiles>` (`androidx.datastore:datastore:1.3.0`) for `ProfileStore` and `AeadSerializer`-wrapped JSON `DataStore<StoredCredentials>` (`datastore-tink:1.3.0` + `tink-android:1.24.0`) for `CredentialStore` with an `AeadProvider` abstraction for pure-JVM Tink unit tests; place `DynamicBaseUrlInterceptor` before `AuthInterceptor` on the authenticated `OkHttpClient` (`followRedirects(false)`, `followSslRedirects(false)`); place `SystemApi.healthLive()` behind a `data/` repository using a derived `10s` unauthenticated probe client; and expose `BuildConfig.MIN_TELDRIVE_VERSION` from `app/build.gradle.kts` `teldriveVersion` so UI version messages never drift from `api/TELDRIVE_VERSION`.

---

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| `ServerProfile` persistence & corruption reset | `core/storage/` (`ProfileStore`, `ServerProfile`) | `core/session/` (`SessionManager`) | Owns single-writer `DataStore<StoredProfiles>` keyed by `profileId = "default"` (`SETUP-02`, `D-10`); delegates orphaned credential cleanup to `SessionManager` outside DataStore's `CorruptionHandler` lock. |
| Tink AEAD `Credential` vault & Keystore recovery | `core/storage/` (`CredentialStore`, `AndroidTinkAeadProvider`, `Credential`) | `AndroidManifest.xml` + `res/xml/` backup rules | Isolates Keystore-backed encrypted keysets and `AeadSerializer` behind `AeadProvider` (`ARCH-02`, `D-11`, `D-12`), keeping main thread free of Keystore I/O and enabling pure-JVM Tink tests. |
| Offline session gate & `401` expiry notice | `core/session/` (`SessionManager`, `SessionState`) | `core/storage/` | Combines `ProfileStore` + `CredentialStore` into `StateFlow<SessionState>` offline on launch (`D-09`, `D-13`), handles atomic credential clearing on server URL change (`D-17`) and stale-safe `401` invalidation (`D-16`). |
| URL normalization, host classification & cleartext policy | `core/network/` (`ServerUrlNormalizer`, `HostClassifier`) | `feature/setup/` | Pure-Kotlin normalization, bare IPv6 bracketing, `/api` stripping, deep `/api/...` rejection, and `isLocalHost` classification shared identically between setup UI and `DynamicBaseUrlInterceptor` (`D-01`–`D-06`). |
| Runtime URL rewriting, auth headers & redirect blocking | `core/network/interceptors/` (`DynamicBaseUrlInterceptor`, `AuthInterceptor`) | `di/DefaultAppContainer` | Rewrites placeholder host + splices reverse-proxy subpath ahead of `/api/`, enforces runtime cleartext consent, attaches `Bearer`/`X-Api-Key` only on authenticated routes, and keeps redirects disabled (`D-14`–`D-18`). |
| `/health/live` probe, version check & redirect inspection | `data/repository/` (`ServerHealthRepository`) + `data/remote/` | `di/DefaultAppContainer` (unauthenticated `10s` probe client factory) | Calls generated `SystemApi.healthLive()` inside `data/` (`ARCH-01` guard compliance), classifies exceptions/3xx redirects (`D-07`, `D-08`, `D-18`, `D-20`), and maps `HealthStatus` to domain result. |
| Navigation gate, Setup VM/UI & launch polish | `navigation/` (`TeldriveNavHost`, `AppRoute`) & `feature/setup/` (`ServerSetupViewModel`, `ServerSetupScreen`) + `feature/{auth,files}/` placeholders | `res/values*`, `res/mipmap-anydpi-v26/`, `MainActivity` | Holds neutral `Loading` gate before `NavDisplay`, drives `Setup`/`Login`/`Files` root transitions and `Change server` backstack push/pop, and resolves `WINDOWS.md` items 5–8 (`D-19`–`D-22`). |

---

## Standard Stack

Phase 1 pinned all Phase 2 libraries in `gradle/libs.versions.toml` `[VERIFIED: gradle/libs.versions.toml:41-43,87-93]`. Phase 2 activates three catalog aliases in `app/build.gradle.kts` (`dependencies {}`):

### Core (New Activations in `app/build.gradle.kts` for Phase 2)

| Library | Version | Catalog Alias | Purpose | Verification & Notes |
|---------|---------|---------------|---------|----------------------|
| **Jetpack DataStore** | `1.3.0` | `libs.androidx.datastore` | Typed `DataStore<T>`, `DataStoreFactory`, `FileStorage`, `ReplaceFileCorruptionHandler` | `[VERIFIED: extracted datastore-1.3.0-sources.jar & datastore-core-1.3.0-sources.jar]` Provides `DataStore.Builder`, `FileStorage`, `ReplaceFileCorruptionHandler`. |
| **DataStore Tink** | `1.3.0` | `libs.androidx.datastore.tink` | `AeadSerializer<T>` wrapping `Serializer<T>` with Tink `Aead` + `associatedData` | `[VERIFIED: extracted datastore-tink-1.3.0-sources.jar & .module]` Note: `datastore-tink` `.module` transitively requests `tink-android:1.20.0`. |
| **Google Tink Android** | `1.24.0` | `libs.tink.android` | `TinkProtoKeysetFormat`, `AndroidKeystoreKmsClient`, `PredefinedAeadParameters.AES256_GCM`, `RegistryConfiguration` | `[VERIFIED: tink-android-1.24.0.jar & -sources.jar]` Must be explicitly declared in `app/build.gradle.kts` to upgrade transitive `1.20.0` to `1.24.0`. |

### Existing Phase 1 Stack Used Directly in Phase 2

| Library | Version | Purpose in Phase 2 | Verification |
|---------|---------|--------------------|--------------|
| `okhttp` + `logging-interceptor` + `mockwebserver3` | `5.5.1` | `DynamicBaseUrlInterceptor`, `AuthInterceptor`, `HttpUrl.topPrivateDomain()`, `10s` probe client, JVM tests | `[VERIFIED: okhttp-android-classes.jar & gradle/libs.versions.toml:37,74-76]` |
| `retrofit` + `converter-kotlinx-serialization` | `3.0.0` | Candidate probe Retrofit instance + runtime authenticated Retrofit (`placeholder.invalid/api/`) | `[VERIFIED: app/build.gradle.kts:288-289 & DefaultAppContainer.kt:113-117]` |
| `kotlinx-serialization-json` | `1.13.0` | `StoredProfiles` / `StoredCredentials` DataStore JSON serialization + `HealthStatus` | `[VERIFIED: app/build.gradle.kts:290]` |
| `kotlinx-coroutines-android` + `test` | `1.11.0` | `StateFlow<SessionState>`, `Mutex`, `runTest`, `UnconfinedTestDispatcher` | `[VERIFIED: app/build.gradle.kts:291,296]` |
| `navigation3-runtime` + `ui` + `lifecycle-viewmodel-navigation3` | `1.2.2` / `2.10.0` | `rememberNavBackStack`, `NavDisplay`, `ViewModelStoreNavEntryDecorator` | `[VERIFIED: /tmp/opencode/nav3src]` |
| `compose-bom` (`material3`, `ui`, `foundation`) | `2026.11.01` | `ServerSetupScreen`, `OutlinedTextField`, `ElevatedCard`/`Card`, `Scaffold`, `imePadding`, `liveRegion` | `[VERIFIED: gradle/libs.versions.toml:31,60-65]` |

### Alternatives Considered (Claude's Discretion)

| Instead of | Could Use | Decision & Rationale |
|------------|-----------|----------------------|
| JSON-backed `DataStore<StoredProfiles>` (`androidx.datastore:datastore`) | `androidx.datastore:datastore-preferences` | **Use JSON-backed `DataStore<StoredProfiles>`.** Avoids adding `datastore-preferences` to `app/build.gradle.kts`, keeps atomic multi-field updates of `(profileId, baseUrl, allowCleartext, lastVerifiedVersion, updatedAtEpochMs)` without manual key/string-concatenation drift, uses the exact same `JsonSerializer` pattern as `CredentialStore`, works identically in pure-JVM `FileStorage` tests without Android `Preferences` boilerplate, and naturally scales to `v0.5.0` multi-profile (`Map<String, ServerProfile>`) with zero migration. |
| Encrypted Tink keysets + `AeadSerializer` | Convenience manager with implicit recovery | Use `TinkProtoKeysetFormat` with an Android Keystore AEAD. This preserves encrypted keysets and the D-11/D-12 recovery contract. |

**Installation diff in `app/build.gradle.kts` (`dependencies {}`):**
```kotlin
implementation(libs.androidx.datastore)
implementation(libs.androidx.datastore.tink)
implementation(libs.tink.android)
```

---

## Package Legitimacy Audit

> Every artifact activated in Phase 2 was already live-verified in Phase 1 (`01-RESEARCH.md:171-199`, `gradle/libs.versions.toml:5-17`) and re-verified directly against Google Maven / Maven Central files in `/tmp/phase2-inspect` (`datastore-tink-android-1.3.0.module`, `tink-android-1.24.0.pom`).

| Artifact Coordinate | Registry | Transitive `gms`/`firebase` Check | Verdict | Disposition |
|---------------------|----------|-----------------------------------|---------|-------------|
| `androidx.datastore:datastore:1.3.0` | Google Maven | Pure AndroidX (`datastore-core`, `okio`, `coroutines`) — zero `gms`/`firebase` | `OK` | Approved — add to `app/build.gradle.kts` |
| `androidx.datastore:datastore-tink:1.3.0` | Google Maven | Verified `datastore-tink-android-1.3.0.module`: depends only on `datastore-core:1.3.0`, `tink-android:1.20.0`, `kotlin-stdlib` | `OK` | Approved — add to `app/build.gradle.kts` |
| `com.google.crypto.tink:tink-android:1.24.0` | Maven Central | Verified `tink-android-1.24.0.pom` & Phase 1 audit (`annotation-jvm`, `jsr305`, `gson`, `error_prone_annotations`) — zero `gms`/`firebase` | `OK` | Approved — add to `app/build.gradle.kts` |

**Packages removed due to `[SLOP]` / `[SUS]` verdict:** None. CI task `:app:verifyFossDependencies` (`app/build.gradle.kts:243-272`) mechanically rejects `com.google.android.gms`, `com.google.firebase`, and `com.google.android.play` on both `debugRuntimeClasspath` and `releaseRuntimeClasspath` after adding these dependencies.

---

## Architecture Patterns

### System Architecture Diagram

```
Cold Launch
    │
    ▼
TeldriveApp.onCreate() ──(no disk/Keystore/network IO; StrictMode active)──▶ DefaultAppContainer(appContext)
    │
    ▼
TeldriveNavHost observes SessionManager.sessionState (StateFlow<SessionState>)
    │
    ├── Loading ──────────────────────────────────────────────────────────▶ Neutral Loading Surface
    │                                                                        (no Setup flash; waits for stores)
    ├── ProfileStore (DataStore<StoredProfiles>, IO)
    │       ├── CorruptionException ─▶ ReplaceFileCorruptionHandler ─▶ empty ─▶ signal SessionManager ─▶ clear orphaned credentials
    │       ▼
    ├── CredentialStore (DataStore<StoredCredentials> + AeadSerializer + lazy mutex-guarded Keystore-backed keyset provider, IO)
    │       ├── Keyset/Keystore GeneralSecurityException / ProviderException / CharConversionException
    │       │       └─▶ delete keyset prefs + Keystore alias + credential file ─▶ rebuild fresh keyset ─▶ null credential
    │       └── AeadSerializer GeneralSecurityException ─▶ CorruptionException ─▶ ReplaceFileCorruptionHandler ─▶ null credential
    │
    ▼
SessionManager combines (ProfileStore, CredentialStore, expiryNoticeFlow) offline:
    ├── profile == null ──────────────────────────▶ NeedsServerSetup ──▶ Nav3 root = AppRoute.Setup(isEdit=false)
    ├── profile != null && credential == null ────▶ NeedsAuth(profile, notice) ─▶ Nav3 root = AppRoute.Login
    └── profile != null && credential != null ────▶ Authenticated(profile, cred) ─▶ Nav3 root = AppRoute.Files

Setup / Change-Server Flow (ServerSetupViewModel):
    raw input ─▶ ServerUrlNormalizer + HostClassifier
                    ├── invalid / query / fragment / userinfo / deep /api/... ─▶ inline validation error
                    ├── public http:// without consent ─▶ Remote Cleartext card ("Continue anyway")
                    └── candidate ready ─▶ ServerHealthRepository (in data/) using 10s unauthenticated probe client
                                              ├── 3xx Location ─▶ evaluate redirect (block downgrade/external/query; suggest HTTPS target)
                                              ├── network / TLS / 404 / malformed / < 2.0.14 ─▶ tailored inline error
                                              ├── status=degraded or unparseable/dev version ─▶ warning card ("Continue anyway")
                                              └── ok (or confirmed) ─▶ save profile (clear CredentialStore iff baseUrl changed)
                                                                          ├── first setup ─▶ root = AppRoute.Login
                                                                          └── edit mode   ─▶ pop AppRoute.Setup -> AppRoute.Login

Runtime Authenticated API Call (Retrofit base = https://placeholder.invalid/api/):
    OkHttpClient(followRedirects=false, followSslRedirects=false)
        └─▶ DynamicBaseUrlInterceptor (fail-fast IOException if no profile; reject unconsented remote http://; rewrite host + splice subpath)
        └─▶ AuthInterceptor (skip /health/*, /v1/auth/telegram/*, /v1/auth/refresh, /v1/public/*; inject Bearer or X-Api-Key if absent)
        └─▶ Wire ─▶ HTTP 401 & sentCredential != null ─▶ atomic clearIfMatches(profileId, sentCredential) ─▶ NeedsAuth(profile, notice)
```

### Recommended Package Layout

```
app/src/main/kotlin/io/github/mndl27/teldrive/
├── TeldriveApp.kt                        # passes applicationContext to DefaultAppContainer(this)
├── MainActivity.kt                       # thin ComponentActivity + TeldriveTheme + TeldriveNavHost(container)
├── core/
│   ├── dispatchers/DispatcherProvider.kt # existing
│   ├── network/
│   │   ├── NetworkConfig.kt              # + PROBE_TIMEOUT_SECONDS = 10L
│   │   ├── HostClassifier.kt             # shared local/LAN/Tailscale/homelab host & IP CIDR checks
│   │   ├── ServerUrlNormalizer.kt        # D-01..D-04 normalization, bare IPv6 bracketing, redirect target sanitization
│   │   └── interceptors/
│   │       ├── DynamicBaseUrlInterceptor.kt
│   │       └── AuthInterceptor.kt
│   ├── storage/
│   │   ├── ServerProfile.kt              # ServerProfile, StoredProfiles, ProfileStore
│   │   ├── Credential.kt                 # Credential sealed model (TokenPair, ApiKey), StoredCredentials
│   │   ├── AeadProvider.kt               # AeadProvider interface + AndroidTinkAeadProvider (lazy IO + recovery)
│   │   ├── CredentialStore.kt            # DataStore<StoredCredentials> + AeadSerializer + compare-and-clear
│   │   └── JsonDataSerializer.kt         # kotlinx.serialization DataStore Serializer wrapping SerializationException -> CorruptionException
│   └── session/
│       ├── SessionState.kt               # Loading, NeedsServerSetup, NeedsAuth, Authenticated
│       └── SessionManager.kt             # reactive combine + atomic saveProfile/onUnauthorized/consumeNotice
├── data/
│   └── repository/
│       └── ServerHealthRepository.kt     # ONLY layer touching SystemApi / HealthStatus (ARCH-01); version & error mapping
├── di/
│   ├── AppContainer.kt                   # exposes stores, sessionManager, healthRepository, authenticatedRetrofit
│   └── DefaultAppContainer.kt            # lazy OkHttp/DataStore wiring; unauthenticated probe client builder
├── feature/
│   ├── setup/
│   │   ├── ServerSetupScreen.kt          # real scrollable Compose UI + previews
│   │   └── ServerSetupViewModel.kt       # probe job cancellation, 2-step warnings, redirect confirmation, rotation-safe UiState
│   ├── auth/
│   │   └── LoginPlaceholderScreen.kt     # Phase 2 Login placeholder (saved URL, version, expiry notice, Change server)
│   └── files/
│       └── FilesPlaceholderScreen.kt     # Phase 2 Files placeholder
└── navigation/
    ├── AppRoute.kt                       # Setup(isEdit: Boolean = false), Login, Files
    └── TeldriveNavHost.kt                # Loading gate + rememberNavBackStack + NavDisplay + Snapshot root resets
```

### Pattern 1: `ProfileStore` & `JsonDataSerializer` (Deadlock-Safe Corruption Recovery)

**What:** Persist `StoredProfiles(activeProfileId = "default", profiles = mapOf("default" to ServerProfile(...)))` via `androidx.datastore.core.DataStoreFactory` / `FileStorage` with a `kotlinx.serialization` serializer and `ReplaceFileCorruptionHandler`.
**Why:**
- Reading `CorruptionHandler.kt:29` (`datastore-core:1.3.0`) proves `handleCorruption` MUST NOT call any DataStore API (`"This function should not interact with any DataStore API - doing so can result in a deadlock"`).
- `JsonDataSerializer` MUST catch `SerializationException` and `IllegalArgumentException` (and empty/0-byte input when `requireNonEmpty = false` vs `defaultValue`!) and rethrow `androidx.datastore.core.CorruptionException` so `ReplaceFileCorruptionHandler` catches all corrupt JSON bytes!
  - **Empty-file nuance verified in `FileStorage.kt:160-182` & `AeadSerializer.kt:61-74`:** When a DataStore file does NOT exist yet, `FileReadScope.readData()` catches `FileNotFoundException` and returns `serializer.defaultValue` WITHOUT calling `serializer.readFrom(...)`. When the file DOES exist with 0 bytes (e.g., crash during truncation), `serializer.readFrom(input)` IS called with 0 bytes! `JsonDataSerializer.readFrom` should treat `bytes.isEmpty()` by throwing `CorruptionException` (so `ReplaceFileCorruptionHandler` runs and cleans up the truncated file to `defaultValue`) rather than returning `defaultValue` silently, OR return `defaultValue` cleanly if `ProfileStore` prefers; throwing `CorruptionException` on empty-but-existing file ensures `onCorrupted` hooks still run!
- To satisfy `D-10` ("clears any orphaned credentials alongside it") without deadlocking `ReplaceFileCorruptionHandler`:
  - `ProfileStore`'s `ReplaceFileCorruptionHandler` sets an `AtomicBoolean` / increments a `MutableStateFlow<Long>` (`corruptionEpoch`) and returns `StoredProfiles()`.
  - `SessionManager` observes `ProfileStore.profile` alongside `CredentialStore.credential`: whenever `profile == null && credential != null` (whether from `ProfileStore` corruption recovery or any orphaned state), `SessionManager` calls `credentialStore.clear()` outside DataStore's `CorruptionHandler` lock!

### Pattern 2: Keystore-backed Tink keyset and encrypted CredentialStore

- Use `AndroidKeystoreKmsClient.getOrGenerateNewAeadKey(uri)` for the master AEAD. The API is available at the app's minSdk and validates the Keystore primitive.
- Generate the data keyset with `KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM, configuration)`. Persist encrypted bytes using `TinkProtoKeysetFormat.serializeEncryptedKeyset(handle, masterAead, associatedData, configuration)`. Read using `parseEncryptedKeyset(bytes, masterAead, associatedData, configuration)`. Use `RegistryConfiguration.get()` with the registered AEAD primitives.
- The pinned `AndroidKeysetManager` documentation at lines 107–114 explicitly allows cleartext persistence on Keystore failure. Its build path can write a keyset before a caller can check `isUsingKeystore()`. Use the encrypted format API for both creation and reads.
- Keep AEAD initialization lazy, on an IO dispatcher, and serialized. Wrap the tagged credential serializer in `AeadSerializer` using stable associated data. Keep the credentials file and encrypted keyset distinct and place both in the paths excluded by the cloud and device-transfer XML.
- Turn corrupt file data into `CorruptionException`. Serialize reset with credential operations and publish the cleared credential state even if Keystore stays unavailable. Keyset load, AEAD decrypt, and AEAD encrypt failures can invalidate the credential. Reset the unreadable state once and preserve the server profile. Coordinate recovery outside a DataStore corruption callback, avoid deleting a live DataStore file, and require a fresh credential after recovery.
- Use temp-directory DataStore and injectable AEAD/provider fakes in JVM tests to verify round trip, recovery, stale generation rejection, and no plaintext keyset fallback. Check the real Android Keystore behavior on device.

### Pattern 3: `ServerUrlNormalizer` & `HostClassifier` (`D-01`–`D-05`)

**Algorithm order matters — apply steps in exact sequence:**
1. `val trimmed = rawInput.trim()` -> if empty, return `ValidationError.Blank`.
2. **Quick pre-parse rejections (`D-04`):**
   - If `trimmed.contains('?')` or `trimmed.contains('#')` -> `ValidationError.HasQueryOrFragmentOrUserInfo` (`"Remove the query, fragment, or sign-in details from the server URL."`).
   - Detect non-HTTP(S) schemes:
     - If `trimmed` contains `"://"`: extract `scheme = trimmed.substringBefore("://").lowercase()`. If `scheme != "http" && scheme != "https"` -> `ValidationError.UnsupportedScheme` (`"Use an HTTP or HTTPS server URL."`).
     - If `trimmed` does NOT contain `"://"`: reject schemes without `//` such as `mailto:...`, `javascript:...`, `data:...`, `ftp:...` while NOT rejecting `host:port` (digits after `:`) or IPv6 literals (starts with `[` or contains `>= 2` colons). Specifically, if `!trimmed.startsWith("[")` and `trimmed.count { it == ':' } == 1`: check the substring after `:` up to `/` — if it is NOT a valid port (`1..65535` digits only), treat as unsupported scheme / invalid URL!
3. **Authority extraction & bare IPv6 auto-bracketing (`D-02`):**
   - Split off explicit `scheme://` if present (`explicitScheme: String?`).
   - Split remainder at first `'/'` into `(authorityRaw, pathRaw)` (note `pathRaw` includes leading `'/'` or is `""`).
   - If `authorityRaw.contains('@')` -> `ValidationError.HasQueryOrFragmentOrUserInfo` (before `toHttpUrlOrNull()`, catches `user@host` and `user:pass@host`).
   - If `authorityRaw` contains `>= 2` colons and does NOT contain `'['` or `']'`: validate whether `authorityRaw` is a valid IPv6 address literal (e.g., regex/parser for IPv6 or `InetAddress.getByName(authorityRaw) is Inet6Address` — **never** call `InetAddress.getByName` on non-IPv6 hostnames because that triggers a blocking DNS lookup!). Note: check IPv6 character set (`[0-9a-fA-F:]+`, optional IPv4-mapped suffix) before calling `InetAddress.getByName` so DNS is NEVER touched! If valid IPv6 literal, wrap in `[$authorityRaw]`. (Reject zone IDs like `%eth0` cleanly as invalid URL.)
4. **Scheme inference (`D-01`) when `explicitScheme == null`:**
   - Extract host (strip `[` `]` if IPv6, strip `:port` suffix if present) and optional `:port`.
   - Note: validate port (`1..65535`) if present; if port == `80` -> `http`, else if port == `443` -> `https`, else `if (HostClassifier.isLocalHost(host)) "http" else "https"`.
5. **Parse with `OkHttp HttpUrl` (`toHttpUrlOrNull()`):**
   - Build `"$effectiveScheme://$bracketedAuthority$pathRaw".toHttpUrlOrNull()` -> if `null`, `ValidationError.InvalidUrl` (`"Enter a valid server address, such as https://drive.example.com."`).
   - Re-verify `url.encodedUsername.isNotEmpty() || url.encodedPassword.isNotEmpty() || url.query != null || url.fragment != null`.
   - Reject empty host or trailing-dot/invalid edge cases if needed.
6. **Subpath & `/api` rule (`D-03`):**
   - Take `segments = url.encodedPathSegments.dropLastWhile { it.isEmpty() }`.
   - Check if `"api"` appears anywhere BEFORE the last segment (or `segments.dropLast(1).any { it == "api" }`, e.g., `/api/health/live`, `/teldrive/api/v1/files`) -> return `ValidationError.DeepApiPath` (`"Enter the server address up to its Teldrive subpath. Remove the /api/ endpoint path."`).
   - If `segments.lastOrNull() == "api"` -> drop that trailing `"api"` segment (`canonicalSegments = segments.dropLast(1)`).
   - Rebuild canonical `baseUrl` with `url.newBuilder().encodedPath("/" + canonicalSegments.joinToString("/")).build().toString().trimEnd('/')`!
     - `HttpUrl` automatically lowercases `scheme` and `host`, omits `:80` on `http` and `:443` on `https`, preserves subpath case (`encodedPath`), and stripping trailing `/` yields `"https://host"` or `"https://host/teldrive"` or `"http://[::1]:8080"`.
7. **`HostClassifier.isLocalHost(host: String)` (`D-01`, `D-05`, `D-06`):**
   - Normalize `val h = host.removeSurrounding("[", "]").lowercase()`.
   - Local if:
     - `h == "localhost"`
     - Single-label hostname (`!h.contains('.') && !h.contains(':')`)
     - Ends with `.local`, `.lan`, `.home.arpa`, `.internal`
     - IPv4 literal matching:
       - `10.0.0.0/8` (`b0 == 10`)
       - `172.16.0.0/12` (`b0 == 172 && b1 in 16..31`)
       - `192.168.0.0/16` (`b0 == 192 && b1 == 168`)
       - `100.64.0.0/10` (`b0 == 100 && b1 in 64..127` — Tailscale CGNAT)
       - `127.0.0.0/8` (`b0 == 127` — IPv4 loopback, consistent with `localhost`/`::1`)
     - IPv6 literal (`h.contains(':')`, parsed to 16 bytes via `Inet6Address` after hex-only check):
       - Loopback `::1` (`inet6.isLoopbackAddress`)
       - Link-local `fe80::/10` (`(bytes[0].toInt() and 0xFF) == 0xFE && (bytes[1].toInt() and 0xC0) == 0x80`)
       - Unique Local `fc00::/7` (`(bytes[0].toInt() and 0xFE) == 0xFC`)
   - **Explicitly NOT local (`https://` default + cleartext warning if `http://`):**
     - `*.ts.net` (Tailscale MagicDNS)
     - Public multi-label domains & public IPv4/IPv6 addresses.

### Pattern 4: `DynamicBaseUrlInterceptor` & `AuthInterceptor` Ordering (`D-14`–`D-18`)

The checked-in Phase 1 `baseOkHttpClient` follows both general and cross-scheme redirects (`DefaultAppContainer.kt:71–72`). Explicitly set both flags to `false` when building the Phase 2 authenticated and setup probe clients so they implement D-18. Keep the Phase 1 base client behavior for its existing callers.

**Interceptor chain order on `authenticatedOkHttpClient` (`followRedirects(false)`, `followSslRedirects(false)`):**
1. `User-Agent` interceptor (from `baseOkHttpClient`)
2. `DynamicBaseUrlInterceptor` (rewrites `https://placeholder.invalid/api/...` -> `<profile.baseUrl>/api/...`)
3. `AuthInterceptor` (inspects the *rewritten* or route-stripped path, injects `Authorization` / `X-Api-Key`, catches `401` with stale-credential guard)
4. `HttpLoggingInterceptor` (added LAST — logs final rewritten URL with `NetworkConfig.REDACTED_HEADERS` masking `Authorization`, `X-Api-Key`, `Cookie`, `Set-Cookie`!)

**Wait — check `HttpLoggingInterceptor` order in `DefaultAppContainer.baseOkHttpClient`!**
Look at `DefaultAppContainer.kt:76-86`:
`baseOkHttpClient` ALREADY has `userAgentInterceptor` and `HttpLoggingInterceptor` in its `interceptors` list!
If you call `baseOkHttpClient.newBuilder().addInterceptor(dynamicBaseUrlInterceptor).addInterceptor(authInterceptor)`, then `HttpLoggingInterceptor` (already in `interceptors`) would run **BEFORE** `DynamicBaseUrlInterceptor` and `AuthInterceptor`! That means debug logs would log `https://placeholder.invalid/api/...` instead of the real URL AND wouldn't even show redacted auth headers!
**CRITICAL CATCH:** Either:
- Build `authenticatedOkHttpClient` with `DynamicBaseUrlInterceptor` and `AuthInterceptor` **inserted before** `HttpLoggingInterceptor` (e.g. extract a shared `baseBuilderWithoutLogging()` helper in `DefaultAppContainer` and append `HttpLoggingInterceptor` at the end of each client's interceptor chain, OR put `AuthInterceptor` / `DynamicBaseUrlInterceptor` cleanly before `HttpLoggingInterceptor`)!
- Also verify in `DefaultAppContainerTest` / new interceptor unit tests that `HttpLoggingInterceptor` still redacts `Authorization` and `X-Api-Key` injected by `AuthInterceptor`!

**Unauthenticated route exclusions in `AuthInterceptor` (`D-15`, verified against `api/teldrive.openapi.yaml`):**
Strip the active profile's base path + `"/api"` prefix from `request.url.encodedPath` to get `apiRoutePath` (e.g. `"/health/live"`, `"/v1/auth/telegram/qr/start"`):
- Skip credential injection if `apiRoutePath` matches:
  - `"/health/live"` or `"/health/ready"`
  - `apiRoutePath.startsWith("/v1/auth/telegram/")`
  - `apiRoutePath == "/v1/auth/refresh"`
  - `apiRoutePath.startsWith("/v1/auth/cookie/")` (defensive — mobile avoids cookie auth, and OpenAPI marks these `security: [{}]`)
  - `apiRoutePath.startsWith("/v1/public/")`
- Also skip injection if `request.header("Authorization") != null || request.header("X-Api-Key") != null`.
- Note: `/v1/auth/logout` IS authenticated (`BearerAuth`, `ExternalApiKeyAuth` in `teldrive.openapi.yaml:762-782`) and MUST receive credentials!

### Pattern 5: `3xx` Redirect Inspection During Setup Probe (`D-18`)

**Verified OkHttp 5.5.1 API:** `okhttp3.HttpUrl.topPrivateDomain(): String?` (uses OkHttp's embedded Mozilla Public Suffix List).
When `SystemApi.healthLive()` returns `response.code() in 300..399` (possible only because `probeOkHttpClient` sets `followRedirects(false)` and `followSslRedirects(false)`):
1. Read `Location` header from `response.headers()["Location"]`. If null/blank -> `BlockedRedirect`.
2. Resolve relative to request URL: `val target = response.raw().request.url.resolve(location) ?: return BlockedRedirect`.
3. Reject if `target.scheme != "https"` (blocks `HTTPS -> HTTP` downgrades and non-HTTP schemes; note also per `D-18`, eligible prompts are `HTTP -> HTTPS` or same-registrable-domain HTTPS targets).
4. Reject if `target.query != null || target.fragment != null || target.encodedUsername.isNotEmpty() || target.encodedPassword.isNotEmpty()` (blocks SSO login redirects carrying `?next=`/`?rd=` parameters and embedded credentials).
5. Check domain alignment:
   - `val reqTop = requestUrl.topPrivateDomain()`
   - `val tgtTop = target.topPrivateDomain()`
   - Allowed if `(reqTop != null && reqTop == tgtTop)` OR `requestUrl.host.equals(target.host, ignoreCase = true)`. (Wait: for `http://example.com` -> `https://sso.otherdomain.com`, `reqTop != tgtTop` -> `BlockedRedirect`!)
6. Strip probe suffix from `target.encodedPath`:
   - If `target.encodedPath` ends with `"/api/health/live"` (or `"/api/health/live/"`), strip `"/api/health/live"` to recover `<candidateBase>` (e.g., `https://host/teldrive/api/health/live` -> `https://host/teldrive`).
   - Otherwise normalize via `ServerUrlNormalizer` (which strips trailing `/api` if present, rejects unexpected deep `/api/...` paths, and formats canonical `<base>`).
7. Surface `RedirectPrompt(suggestedCanonicalUrl)` card with **"Use redirected URL"**; tapping replaces field text and runs the normal validation + consent + probe flow.

### Pattern 6: Offline Navigation 3 Gate & Backstack Lifecycle (`D-19`, `D-21`)

**Verified from `NavDisplay.kt:361` & `RememberNavBackStack.android.kt:57-63` (`navigation3:1.2.2`):**
- `NavDisplay` asserts `require(backStack.isNotEmpty()) { "NavDisplay backstack cannot be empty" }`.
- `rememberNavBackStack(initialRoute)` captures `initialRoute` only on its first composition (backed by `rememberSerializable`).
- Therefore:
  1. **Before `SessionManager` leaves `Loading`:** `TeldriveNavHost` renders the neutral `Loading` screen (`Surface` matching theme background + centered `CircularProgressIndicator` + `"Restoring session…"` semantics) WITHOUT calling `rememberNavBackStack(...)` or `NavDisplay(...)`. This prevents any `ServerSetupScreen` flash on cold launch.
  2. **Once `SessionState` is non-`Loading`:** Render `TeldriveNavContent(sessionState, ...)`, which calls `val backStack = rememberNavBackStack(initialRouteFor(sessionState))`.
  3. **Atomic root resets (`LaunchedEffect(sessionState)`):**
     Wrap root replacement in `androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot { backStack.clear(); backStack.add(target) }` so Compose never observes an empty `backStack`:
     - On `SessionState.NeedsServerSetup`: reset to `[AppRoute.Setup(isEdit = false)]` unless already `[AppRoute.Setup(isEdit = false)]`.
     - On `SessionState.NeedsAuth`: if current root is NOT `AppRoute.Login` (e.g., came from `Setup(isEdit = false)` or `401` from `Files`), reset to `[AppRoute.Login]`. Do **not** reset if `backStack` is `[AppRoute.Login, AppRoute.Setup(isEdit = true)]` (user is actively editing server via **Change server**).
     - On `SessionState.Authenticated`: reset to `[AppRoute.Files]` unless already `[AppRoute.Files]`.
  4. **Edit mode (`Change server`):**
     - `AppRoute.Setup` becomes `@Serializable data class Setup(val isEdit: Boolean = false) : AppRoute`.
     - **Change server** on `LoginPlaceholderScreen` pushes `AppRoute.Setup(isEdit = true)` onto `backStack`.
     - On successful save in edit mode, `ServerSetupViewModel` saves the profile first (`D-17` clears credentials if `baseUrl` changed, preserves if unchanged), then invokes `onSetupFinished` which pops `AppRoute.Setup(isEdit = true)` (`backStack.removeLastOrNull()`) back to `AppRoute.Login` (which reactively renders the updated `NeedsAuth.profile`!).
     - System Back during edit mode uses `NavDisplay`'s default `onBack`, popping `AppRoute.Setup(isEdit = true)` cleanly; `ViewModelStoreNavEntryDecorator` (the Android default distinguishes a real pop from configuration change) clears `ServerSetupViewModel`, cancelling `viewModelScope` and any in-flight probe!

### Anti-Patterns to Avoid
- **DO NOT** initialize the keyset or open DataStore synchronously in `TeldriveApp.onCreate()` (`StrictMode` violations).
- **DO NOT** call `credentialStore.clear()` or any `DataStore` method directly inside `ReplaceFileCorruptionHandler` (`CorruptionHandler.kt:29` deadlock warning).
- **DO NOT** import `io.github.mndl27.teldrive.data.remote.generated.*` in `core/`, `di/`, `navigation/`, or `feature/` (`ArchitectureImportGuardTest` will fail).
- **DO NOT** use `NetworkConfig.PLACEHOLDER_BASE_URL` without `DynamicBaseUrlInterceptor` fail-fast check, or attach `HttpLoggingInterceptor` *before* `DynamicBaseUrlInterceptor`/`AuthInterceptor`.
- **DO NOT** pass `windowInsets` both via `Scaffold(contentWindowInsets = WindowInsets.safeDrawing)` and `.imePadding()` without `.consumeWindowInsets(innerPadding)` — that double-pads keyboard height!
- **DO NOT** use `addPathSegment(...)` with already-percent-encoded path segments on `HttpUrl.Builder`; use `encodedPath(...)` or `addEncodedPathSegment(...)` to avoid double-encoding `%20`.
- **DO NOT** leave `EncryptedSharedPreferences` or `androidx.security.crypto` anywhere in dependencies or code (`ARCH-02`, `ArchitectureImportGuardTest`).

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Authenticated encrypted file persistence | Custom AES/GCM `Cipher` file I/O or `EncryptedSharedPreferences` | `androidx.datastore:datastore-tink:1.3.0` (`AeadSerializer`) + `com.google.crypto.tink:tink-android:1.24.0` | Handles Tink keyset management, IV generation, AAD binding, atomic temp-file rename + `fsync`, and maps `GeneralSecurityException` to `CorruptionException`. |
| Same-registrable-domain check on `3xx` redirects | Custom TLD string suffix tables (`.co.uk`, `.com.au`, `.ts.net`) | `okhttp3.HttpUrl.topPrivateDomain()` (`okhttp:5.5.1`) | Uses OkHttp's embedded Mozilla Public Suffix List cleanly, handling multi-label public suffixes and returning `null` for IPs/homelab domains. |
| URL parsing, port normalization & query/fragment splitting | Ad-hoc regex URL parsers | `okhttp3.HttpUrl.toHttpUrlOrNull()` (after bare IPv6 bracketing & pre-parse guards) | Handles RFC 3986 authority/port/path normalization, IDN/punycode host canonicalization, and default `:80`/`:443` port omission automatically. |
| Backstack persistence & entry ViewModel scoping across rotation | Manual `SavedStateRegistry` + `ViewModelProvider` map | `rememberNavBackStack`, `rememberSaveableStateHolderNavEntryDecorator`, `rememberViewModelStoreNavEntryDecorator` (`navigation3:1.2.2`) | Already wired in `TeldriveNavHost.kt` and handles `SavedStateHandle` + `ViewModelStore` cleanup on pop. |
| Authoritative min-version constant | Hardcoded `"2.0.14"` string in Kotlin/XML resources | `buildConfigField("String", "MIN_TELDRIVE_VERSION", "\"$teldriveVersion\"")` in `app/build.gradle.kts` | Single source of truth tied directly to `api/TELDRIVE_VERSION` via `:app:verifyTeldriveOpenApi`. |

---

## Common Pitfalls

### Pitfall 1: Synchronous Disk and Keystore I/O

Android Keystore initialization and durable encrypted keyset persistence run on IO behind a shared mutex. Constructing the dependency container on main stays free of disk and Keystore access.

### Pitfall 2: Recovery outside the payload serializer

The Keystore master key or wrapped keyset can fail before `AeadSerializer` receives an AEAD. Treat keyset and DataStore failures as credential recovery events. Serialize reset outside the DataStore corruption handler and keep the public state signed out until a fresh credential is explicitly written.

### Pitfall 3: `CorruptionHandler` Deadlock
**What goes wrong:** Calling `credentialStore.clear()` inside `ProfileStore`'s `ReplaceFileCorruptionHandler` risks deadlock or violates `CorruptionHandler` contract (`CorruptionHandler.kt:29`).
**How to avoid:** Keep `ReplaceFileCorruptionHandler` pure (return empty `StoredProfiles()` and flag corruption), and let `SessionManager` clear orphaned credentials (`profile == null && credential != null`) on `dispatchers.io` outside the corruption callback.

### Pitfall 4: OkHttp `TestDispatcher` Deadlock in `AuthInterceptor` Unit Tests
**What goes wrong:** Using `runBlocking` inside `AuthInterceptor` when `DataStore` is backed by a paused `StandardTestDispatcher` from `runTest` deadlocks the test thread.
**How to avoid:** Run `DataStore` on a real background `CoroutineScope(Dispatchers.IO + SupervisorJob())` (or `UnconfinedTestDispatcher`), and maintain an initialized `AtomicReference` / `StateFlow` snapshot in `SessionManager` for non-blocking reads in `DynamicBaseUrlInterceptor` and `AuthInterceptor` (return an immediate configuration error until the snapshot is loaded).

### Pitfall 5: Reverse-Proxy Subpath & `/api/health/live` on Redirect Targets
**What goes wrong:** If a user enters `http://drive.example.com` and the reverse proxy redirects `http://drive.example.com/api/health/live` to `https://drive.example.com/api/health/live` (or `https://drive.example.com/teldrive/api/health/live`), surfacing the raw `Location` directly into `ServerUrlNormalizer` fails `D-03`'s deep `/api/...` rejection!
**How to avoid:** Strip the trailing `/api/health/live` (or `/api/health/live/`) probe path from eligible `3xx` `Location` URLs *before* normalizing and displaying `"The server redirected to %1$s."` (`D-18`).

### Pitfall 6: `Scaffold(WindowInsets.safeDrawing)` + `.imePadding()` Double-Padding
**What goes wrong:** Applying `.imePadding()` inside `Scaffold(contentWindowInsets = WindowInsets.safeDrawing)` without `.consumeWindowInsets(innerPadding)` doubles the IME inset padding, shrinking the scrollable viewport in landscape / 200% font scale.
**How to avoid:** Apply `.padding(innerPadding).consumeWindowInsets(innerPadding).imePadding()` (or let `Scaffold` consume `safeDrawing` cleanly once per `02-UI-SPEC.md:65`).

### Pitfall 7: Adaptive Launcher Icon Safe Zone (`48dp` vs `108dp`)
**What goes wrong:** Using the existing `48dp` full-bleed vector drawable directly as `<foreground>` in `<adaptive-icon>` causes circular/squircle launchers to clip the checkmark corners.
**How to avoid:** Adaptive icons require a `108dp x 108dp` viewport with the foreground mark centered inside the inner `66dp`–`72dp` safe zone (`ic_launcher_foreground.xml` scaled to `108dp` with centered white `#FFFFFF` checkmark, `#006494` background in `ic_launcher_background.xml`, and monochrome vector in `<monochrome>` inside `mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml`).

---

## Code Examples

### 1. Keystore-backed Tink setup

The pinned sources expose `AndroidKeystoreKmsClient.getOrGenerateNewAeadKey`, `KeysetHandle.generateNew`, `TinkProtoKeysetFormat` encrypted serialization, and DataStore's `AeadSerializer`. Use Pattern 2 as the integration contract. Verify the concrete construction and recovery paths against these pinned sources during implementation.

### 2. `DataStore.Builder` + `FileStorage` + `ReplaceFileCorruptionHandler` (`datastore:1.3.0`)
```kotlin
// Verified from DataStore.kt:93-121, FileStorage.kt:39-45, ReplaceFileCorruptionHandler.jvmAndAndroid.kt:34-40
val dataStore: DataStore<StoredProfiles> =
    DataStore.Builder(
        storage = FileStorage(serializer = profileSerializer, produceFile = produceFile),
        context = ioDispatcher + SupervisorJob(),
    )
        .setCorruptionHandler(
            ReplaceFileCorruptionHandler {
                onProfileCorrupted()
                StoredProfiles()
            },
        )
        .build()
```

### 3. `DynamicBaseUrlInterceptor` Subpath Splicing (`okhttp:5.5.1`)
```kotlin
// Verified from DefaultAppContainer.kt:100-112 & okhttp-android-classes.jar HttpUrl
val targetBase = profile.baseUrl.toHttpUrl()
val original = request.url
val basePath = targetBase.encodedPath.trimEnd('/')
val combinedEncodedPath =
    if (basePath.isEmpty() || basePath == "/") {
        original.encodedPath
    } else {
        "$basePath${original.encodedPath}"
    }
val rewritten =
    original.newBuilder()
        .scheme(targetBase.scheme)
        .host(targetBase.host)
        .port(targetBase.port)
        .encodedPath(combinedEncodedPath)
        .build()
```

---

## State of the Art

| Old Approach (Prototype / Legacy) | Current Phase 2 Approach | Impact |
|-----------------------------------|--------------------------|--------|
| `androidx.security:security-crypto` (`EncryptedSharedPreferences`) | `androidx.datastore:datastore-tink:1.3.0` (`AeadSerializer`) + `tink-android:1.24.0` (`AES256_GCM`) | Eliminates deprecated Jetpack crypto artifact, enforces `ARCH-02`, supports per-`profileId` schemas and graceful corruption recovery. |
| Teldrive `v1.8.3` `GET /api/version` | Teldrive `v2.0.14` `GET /health/live` (`HealthStatus.status`, `HealthStatus.version`) | Matches vendored `api/teldrive.openapi.yaml`; supports `ok`/`degraded` health checks and `>= 2.0.14` gating. |
| `MainActivity`-owned mutable state & `android:configChanges` | Thin `MainActivity` + Navigation 3 `1.2.2` + `SessionManager` `StateFlow<SessionState>` + `ViewModelStoreNavEntryDecorator` | Clean offline cold-launch gate, survives rotation and process death cleanly. |

---

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | `Local-only` `http://` -> `http://` subpath redirects (e.g. `http://192.168.1.10` -> `http://192.168.1.10/teldrive`) are NOT surfaced as `"Use redirected URL"` under `D-18` (only `HTTP -> HTTPS` or same-registrable-domain `HTTPS` redirects are suggested; same-scheme `http -> http` redirects show `Blocked or unusable redirect`). | Pattern 5 (`3xx` Redirect Inspection) | If a LAN reverse proxy redirects `http://host` to `http://host/teldrive`, user would have to enter `/teldrive` manually unless same-host `http -> http` is also allowed. |
| A2 | Android Lint (`:app:lintDebug`) accepts `android:allowBackup="false"` combined with `android:fullBackupContent` and `android:dataExtractionRules` without an error (and if `allowBackup="false"` triggers a lint warning/error, `allowBackup="true"` with `exclude` rules vs `allowBackup="false"` alone must be checked when running `:app:lintDebug`). | Pattern 2 (Backup exclusion) | `:app:lintDebug` has `abortOnError = true`; easily verified immediately during implementation via `./gradlew :app:lintDebug`. |

---

## Open Questions

1. **Same-host `http -> http` subpath redirect during setup (`D-18`)**
   - What we know: `D-18` specifies rejecting `HTTPS -> HTTP` downgrades and external cross-site redirects, and surfacing `HTTP -> HTTPS` or same-registrable-domain HTTPS redirect targets.
   - What's unclear: Whether a LAN reverse proxy redirecting `http://lan-ip` -> `http://lan-ip/teldrive` should also be suggested or rejected as non-HTTPS.
   - Recommendation: Follow `D-18` literally (require `target.scheme == "https"`) to avoid accidental cleartext redirect loops, and keep the predicate isolated in `RedirectEvaluator` so changing it later is a 1-line edit.

2. **Keeping `AndroidManifest.xml` `allowBackup="false"` alongside `fullBackupContent` / `dataExtractionRules` (`D-12`)**
   - What we know: `AndroidManifest.xml:10` currently has `android:allowBackup="false"`; `D-12` requires excluding Tink keysets and encrypted DataStore credential files via `android:fullBackupContent` and `android:dataExtractionRules`.
   - What's unclear: Whether Android Lint's `DataExtractionRules` check emits any warning when `allowBackup="false"` is present alongside `fullBackupContent`.
   - Recommendation: Add `@xml/backup_rules` and `@xml/data_extraction_rules` explicitly excluding both Tink `sharedpref` and DataStore `datastore/` credential files, keep `allowBackup="false"`, and verify `:app:lintDebug` passes with 0 errors.

---

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK 17 | Gradle, Kotlin, Android Lint, JVM unit tests | ✓ | JDK 17 (`/tmp/opencode/jdk17` via `/tmp/opencode/env.sh`) | GitHub Actions `ci.yml` (`temurin` 17) |
| Android SDK | `:app:compileDebugKotlin`, `:app:lintDebug`, `:app:assembleDebug` | ✓ | `platforms;android-37.1`, `build-tools;36.0.0` (`/tmp/opencode/android-sdk`) | GitHub Actions `ci.yml` (`sdkmanager`) |
| Gradle Wrapper | Build & test runner | ✓ | `9.9.1` (`./gradlew --no-daemon`) | — |
| Connected Android Device / Emulator | On-device APK verification (`D-32`, Keystore, cold launch) | ✗ | `adb devices` returns 0 attached devices | Download `app-debug-apk` from CI or local `assembleDebug` for manual device verification |

---

## Validation Architecture

`workflow.nyquist_validation` is `true` in `.planning/config.json:26`.

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit `4.13.2` + `kotlinx-coroutines-test:1.11.0` + `mockwebserver3:5.5.1` + Gradle verification tasks (`:app:verifyTeldriveOpenApi`, `:app:verifyGeneratedOpenApiDebug`, `:app:verifyFossDependencies`, `:app:lintDebug`, `:app:ktfmtCheck`, `:ktfmtCheckScripts`) |
| Config file | `app/build.gradle.kts`, `build.gradle.kts`, `.github/workflows/ci.yml` |
| Quick run command | `./gradlew :app:testDebugUnitTest --no-daemon` |
| Full suite command | `./gradlew :app:openApiGenerate :ktfmtCheckScripts :app:ktfmtCheck :app:verifyGeneratedOpenApiDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:verifyFossDependencies --no-daemon` |

### Unit / Integration / Device Verification Split
- **JVM Unit Tests (`app/src/test/`, Android SDK for the AGP build, no device needed):**
  - `ServerUrlNormalizerTest` & `HostClassifierTest`: scheme inference (`localhost`, single-label, RFC 1918, `100.64.0.0/10`, `.local`/`.lan`/`.home.arpa`/`.internal`, `::1`/`fe80::`/`fc00::/7` -> `http://`; public domains & `*.ts.net` -> `https://`; `:80`/`:443` override; explicit scheme override), bare IPv6 bracketing, subpath case preservation, `/api` suffix stripping, deep `/api/...` rejection, query/fragment/`user:pass@`/non-HTTP(S) rejection.
  - `ProfileStoreTest`: `profileId = "default"` save/read/clear persistence across fresh `DataStore` instance reload on `TemporaryFolder`, `ReplaceFileCorruptionHandler` recovery from malformed/empty file.
  - `CredentialStoreTest`: real Tink `AES256_GCM` `Aead` + `AeadSerializer` + `FileStorage` round-trip (`TokenPair` and `ApiKey`), ciphertext tampering/wrong-key `GeneralSecurityException` -> `CorruptionException` recovery to `null`, `clearIfMatches` atomic compare-and-clear, `AeadProvider` failure recovery.
  - `SessionManagerTest`: offline cold-launch state derivation (`Loading` -> `NeedsServerSetup` / `NeedsAuth` / `Authenticated`), orphaned-credential cleanup on `ProfileStore` corruption, credential clearing on canonical `baseUrl` change vs preservation when `baseUrl` unchanged (`D-17`), one-shot `sessionExpiredNotice` consumption.
  - `ServerHealthRepositoryTest` (`MockWebServer3`): `SystemApi.healthLive()` `ok` vs `degraded`, version comparison (`< 2.0.14` blocked, `>= 2.0.14` + `v`/suffixes accepted, `dev`/unparseable warning), 404 subpath hint, malformed JSON, `3xx` redirect classification (`HTTP -> HTTPS` + same-registrable-domain HTTPS with `/api/health/live` stripped -> prompt; `HTTPS -> HTTP`, external cross-site SSO, query-bearing redirect -> blocked), DNS/refused/timeout/TLS exception mapping.
  - `DynamicBaseUrlInterceptorTest` & `AuthInterceptorTest` (`MockWebServer3`): fail-fast `IOException` with no DNS when unconfigured (`placeholder.invalid`), subpath splicing preserving percent-encoding, runtime rejection of unconsented remote `http://`, `Bearer` & `X-Api-Key` injection vs caller-supplied header preservation, unauthenticated path skipping (`/health/live`, `/v1/auth/telegram/*`, `/v1/auth/refresh`, `/v1/public/*`), `/v1/auth/logout` header injection, `followRedirects(false)` blocking `3xx` credential forwarding (`X-Api-Key` and `Bearer`), and stale/concurrent/unauthenticated `401` guard (`D-16`).
  - `ServerSetupViewModelTest`: blank Done hint, live normalized preview, pre-probe remote `http://` consent before network call, `10s` probe cancellation on **Cancel** and raw text edit, rotation/recreation state preservation, `degraded` + `dev` combined warning card, redirect `"Use redirected URL"` flow, edit mode vs first-time save navigation callbacks.
  - `ArchitectureImportGuardTest` (existing): enforces `ARCH-01` (`data.remote.generated` confined to `data/`) and `ARCH-02` (no `androidx.security.crypto` / `EncryptedSharedPreferences`).
- **Build / CI Integration (`:app:lintDebug`, `:app:assembleDebug`, `:app:verifyFossDependencies`):**
  - Verifies adaptive icon resources (`mipmap-anydpi-v26/`), `values-night/themes.xml`, backup XML schemas (`@xml/backup_rules`, `@xml/data_extraction_rules`), string resource formatting (`%1$s` / `%2$s`), and zero Play Services/Firebase artifacts in debug + release classpaths.
- **Manual Device Checkpoint (No connected device/emulator in build host):**
  - Install `app-debug.apk` on a physical Android device (`minSdk 26+`), verify dark/light cold launch (no white flash in dark mode, no Setup flash on returning launch), adaptive/themed launcher icon, 200% font scale + landscape IME scrolling on `ServerSetupScreen`, TalkBack reading order, live LAN/HTTPS Teldrive `v2.0.14+` probe + persistence across process kill, and `Change server` backstack cancel/save behavior.

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| `SETUP-01` | URL normalization, host classification, `/health/live` probe, version & redirect rules, setup VM flow | unit (`MockWebServer3`) | `./gradlew :app:testDebugUnitTest --tests "*.ServerUrlNormalizerTest" --tests "*.ServerHealthRepositoryTest" --tests "*.ServerSetupViewModelTest"` | ❌ Wave 0 |
| `SETUP-02` | `ProfileStore` persistence & corruption reset, `SessionManager` offline cold-launch state | unit | `./gradlew :app:testDebugUnitTest --tests "*.ProfileStoreTest" --tests "*.SessionManagerTest"` | ❌ Wave 0 |
| `ARCH-02` | Tink AEAD `CredentialStore` encryption/recovery, no `EncryptedSharedPreferences`, FOSS deps | unit + Gradle gate | `./gradlew :app:testDebugUnitTest --tests "*.CredentialStoreTest" --tests "*.ArchitectureImportGuardTest" :app:verifyFossDependencies` | ⚠️ Partial (`ArchitectureImportGuardTest` exists; `CredentialStoreTest` Wave 0) |
| `D-14`–`D-18` | `DynamicBaseUrlInterceptor`, `AuthInterceptor`, non-forwarding `3xx`, stale `401` guard | unit (`MockWebServer3`) | `./gradlew :app:testDebugUnitTest --tests "*.DynamicBaseUrlInterceptorTest" --tests "*.AuthInterceptorTest"` | ❌ Wave 0 |

### Sampling Rate
- **Per task commit:** `./gradlew :app:ktfmtCheck :app:testDebugUnitTest --no-daemon`
- **Per wave merge / phase gate:** Full CI suite (`:app:openApiGenerate :ktfmtCheckScripts :app:ktfmtCheck :app:verifyGeneratedOpenApiDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:verifyFossDependencies --no-daemon`)

### Wave 0 Gaps
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/core/network/ServerUrlNormalizerTest.kt` + `HostClassifierTest.kt` — covers `SETUP-01` (`D-01`–`D-05`)
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/core/storage/ProfileStoreTest.kt` — covers `SETUP-02` (`D-10`)
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/core/storage/CredentialStoreTest.kt` — covers `ARCH-02` (`D-11`, `D-12`)
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/core/session/SessionManagerTest.kt` — covers `SETUP-02`, `D-09`, `D-13`, `D-16`, `D-17`
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/core/network/interceptors/DynamicBaseUrlInterceptorTest.kt` & `AuthInterceptorTest.kt` — covers `D-06`, `D-14`–`D-18`
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/data/repository/ServerHealthRepositoryTest.kt` — covers `SETUP-01`, `D-07`, `D-08`, `D-18`, `ARCH-01`
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupViewModelTest.kt` — covers `D-20`, `D-21`

*(Optional: `NavDisplay` Compose UI / Robolectric tests are not yet configured in `app/build.gradle.kts`; keep `TeldriveNavHost` logic testable via pure-Kotlin root-reconciliation helpers tested in JVM unit tests.)*

---

## Security Domain

### Applicable ASVS Categories
| ASVS Category | Applies | Standard Control |
|---------------|---------|------------------|
| V2 Authentication | Yes | `AuthInterceptor` skips unauthenticated `/health/*`, `/v1/auth/telegram/*`, `/v1/auth/refresh`, `/v1/public/*` (`D-15`); explicit `user:pass@` URLs rejected (`D-04`). |
| V3 Session Management | Yes | Atomic `401` credential clearing gated on exact `sentCredential` match (`D-16`); credential wipe on server `baseUrl` change (`D-17`); `CookieJar.NO_COOKIES` enforced (`DefaultAppContainer.kt:70`). |
| V4 Access Control | Yes | Automatic redirects disabled (`followRedirects(false)`, `followSslRedirects(false)`) preventing cross-origin `Authorization`/`X-Api-Key` leaks; `DynamicBaseUrlInterceptor` enforces per-origin `allowCleartext` consent (`D-06`). |
| V5 Input Validation | Yes | `ServerUrlNormalizer` rejects query, fragment, userinfo, non-HTTP(S) schemes, deep `/api/...` paths; setup probe rejects `HTTPS -> HTTP` downgrades, external cross-site redirects, and `< 2.0.14` servers. |
| V6 Cryptography | Yes | Tink AEAD (`AES256_GCM`) via `datastore-tink:1.3.0` + `tink-android:1.24.0` backed by Android Keystore with file-bound `associatedData` (`ARCH-02`); no `EncryptedSharedPreferences`. |

### Known Threat Patterns
| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Credential leakage via `3xx` redirects (`X-Api-Key` / `Bearer`) | Information Disclosure | `followRedirects(false)` + `followSslRedirects(false)` on authenticated and probe clients (`D-18`). |
| Credential leakage to a new/edited server | Information Disclosure | Clear `CredentialStore` before activating a changed canonical `baseUrl` (`D-17`). |
| Stale `401` wiping newly refreshed/signed-in credentials | Denial of Service / Tampering | Compare `sentCredential == currentStored` inside `CredentialStore` atomic `updateData` (`D-16`). |
| Cleartext token transmission to remote host | Information Disclosure | Pre-probe consent dialog (`D-05`) + runtime `DynamicBaseUrlInterceptor` block unless `allowCleartext == true` for non-local host (`D-06`). |
| Backup/D2D extraction or Keystore desync crash | Information Disclosure / DoS | Exclude Tink keyset `sharedpref` & DataStore `datastore/` credential file in `backup_rules` + `data_extraction_rules`, and recover gracefully to `NeedsAuth` (`D-12`). |
| Secrets logged in debug HTTP logs | Information Disclosure | `HttpLoggingInterceptor` ordered *after* `AuthInterceptor` with `NetworkConfig.REDACTED_HEADERS` (`Authorization`, `X-Api-Key`, `Cookie`, `Set-Cookie`). |

---

## Sources

### Primary (HIGH confidence — verified in repo & extracted upstream artifacts)
- `02-CONTEXT.md` & `02-UI-SPEC.md` — Phase 2 locked decisions (`D-01`–`D-22`) and approved UI/copy contract
- `api/teldrive.openapi.yaml` & `api/TELDRIVE_VERSION` — `GET /health/live` (`HealthStatus`), `TokenPair`, `securitySchemes`, unauthenticated endpoints (`security: [{}]`)
- `app/build/generated/openapi/.../SystemApi.kt`, `HealthStatus.kt`, `TokenPair.kt`, `AuthenticationApi.kt` — compiled OpenAPI contracts
- `app/src/main/kotlin/io/github/mndl27/teldrive/**` & `app/src/test/kotlin/**` — existing `AppContainer`, `DefaultAppContainer`, `NetworkConfig`, `TeldriveApp`, `TeldriveNavHost`, `ArchitectureImportGuardTest`
- `androidx.datastore:datastore-tink:1.3.0` (`AeadSerializer.kt`), `datastore:1.3.0` (`DataStoreFile.android.kt`), `datastore-core:1.3.0` (`DataStore.kt`, `FileStorage.kt`, `CorruptionHandler.kt`, `ReplaceFileCorruptionHandler.jvmAndAndroid.kt`) — extracted from Google Maven AAR/sources JARs
- `com.google.crypto.tink:tink-android:1.24.0` (`AndroidKeysetManager.java`, `AndroidKeystoreKmsClient.java`, `AndroidKeystore.java`, `PredefinedAeadParameters`, `RegistryConfiguration`) — extracted from Maven Central JAR/sources JAR
- `androidx.navigation3:navigation3-runtime/ui:1.2.2` (`NavDisplay.kt`, `NavBackStack.kt`, `RememberNavBackStack.android.kt`, `ViewModelStoreNavEntryDecorator.kt`) — inspected from `/tmp/opencode/nav3src`
- `com.squareup.okhttp3:okhttp:5.5.1` (`HttpUrl.topPrivateDomain()`) — inspected via `javap` on `/tmp/opencode/okhttp-android-classes.jar`

### Secondary (MEDIUM confidence)
- Official Android Backup & Data Extraction Rules documentation (`developer.android.com`) — `<full-backup-content>` and `<data-extraction-rules>` (`<cloud-backup>` / `<device-transfer>`) structure verified against `DataStoreFile.android.kt` paths.

---

## Metadata

**Confidence breakdown:**
- Standard stack & artifact signatures: HIGH — verified directly against extracted 1.3.0/1.24.0/1.2.2/5.5.1 sources and local Gradle test execution.
- Architecture & lifecycle patterns: HIGH — verified against `ArchitectureImportGuardTest`, `StrictMode`, `CorruptionHandler`, `AndroidKeysetManager`, and `NavDisplay` source.
- Pitfalls & backup/lint interaction: HIGH (code paths) / MEDIUM (exact lint interaction on `allowBackup="false"` + `dataExtractionRules`, flagged in Open Questions & Assumptions Log).

**Research date:** 2026-12-06
**Valid until:** 2027-01-05 (pinned dependencies; valid until catalog versions or `api/teldrive.openapi.yaml` change)
