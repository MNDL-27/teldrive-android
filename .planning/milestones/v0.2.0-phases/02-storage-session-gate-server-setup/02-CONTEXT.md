# Phase 2: Storage, Session Gate & Server Setup - Context

**Gathered:** 2026-12-06
**Status:** Ready for planning

<domain>
## Phase Boundary

Phase 2 delivers the persistent foundation and live server-setup flow for the Android client (`SETUP-01`, `SETUP-02`, `ARCH-02`): DataStore-backed `ProfileStore` (`profileId = "default"`), Tink AEAD `CredentialStore` (replacing deprecated `EncryptedSharedPreferences`), reactive `SessionManager` (`StateFlow<SessionState>`), `DynamicBaseUrlInterceptor`, `AuthInterceptor`, `ServerUrlNormalizer`, real `ServerSetupViewModel` + `ServerSetupScreen` backed by `GET /health/live` (`HealthStatus`), cold-launch Nav3 routing across `Setup` / `Login` (placeholder) / `Files` (placeholder), and the carried-over Phase 1 UI polish fixes (`ServerSetupScreen` scroll/copy, adaptive launcher icon, `values-night` launch theme).

Phase 3+ authentication screens, file browsing, multi-profile management UI, LAN/remote endpoint auto-failover, custom CAs/TOFU pinning, and custom proxy headers stay out of scope.

</domain>

<decisions>
## Implementation Decisions

### URL Normalization & Path Rules
- **D-01 (Scheme inference):** When the user omits a scheme, infer `http://` for `localhost`, single-label hostnames, RFC 1918 IPv4 addresses (`10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`), Tailscale CGNAT IPv4 addresses (`100.64.0.0/10`), homelab TLDs (`.local`, `.lan`, `.home.arpa`, `.internal`), and local IPv6 literals (`::1`, `fe80::`, `fc00::/7`). Infer `https://` for public multi-label domains and Tailscale MagicDNS (`*.ts.net`, matching Tailscale Serve TLS). Explicit `http://` or `https://` entered by the user always overrides host inference; when no scheme is entered, explicit `:80` infers `http://` and explicit `:443` infers `https://`.
- **D-02 (IPv6 & host/path canonicalization):** Trim leading/trailing whitespace, auto-bracket bare IPv6 literals when unbracketed, lowercase scheme and host, preserve subpath case, normalize default ports (`:80` on `http`, `:443` on `https`), and store the canonical `ServerProfile.baseUrl` without a trailing slash (e.g., `https://host` or `https://host/teldrive`). — **Reversibility:** `one-way` — canonical `baseUrl` formatting is persisted in `ProfileStore` and matched against runtime origins/credentials; changing canonical format later requires a DataStore migration on upgrades.
- **D-03 (Subpaths & `/api/` derivation):** Strip a pasted trailing `/api` or `/api/` suffix from the canonical stored server URL while keeping custom reverse-proxy subpaths intact (`https://host/teldrive` stores as `https://host/teldrive`). Retrofit and `DynamicBaseUrlInterceptor` always target `<storedBase>/api/`. If a user pastes a deeper `/api/...` path (such as `/api/health/live`), do not auto-truncate past `/api` — surface an inline validation hint instead.
- **D-04 (Rejected URL components):** Reject query strings (`?`), fragments (`#`), embedded `user:pass@` userinfo, and non-HTTP(S) schemes with a clear inline validation hint rather than silently stripping them (aligns with `DefaultAppContainer.createRetrofit` preconditions and avoids credential leakage).

### Cleartext HTTP & Health/Version Policy
- **D-05 (Cleartext gating):** Allow `http://` without extra confirmation for local/LAN/Tailscale IP/homelab hosts (`D-01` local set). For public/remote `http://` hosts (and non-local hosts with explicit `http://`), require an explicit user confirmation warning *before* sending any network probe over cleartext HTTP, and persist `allowCleartext = true` on that `ServerProfile`.
- **D-06 (Runtime cleartext enforcement):** Keep OS `network_security_config` configured to allow dynamic LAN/Tailscale IP cleartext connections at runtime (Android XML `<domain>` cannot statically enumerate arbitrary RFC 1918/Tailscale IPs), while enforcing cleartext policy in app code: `DynamicBaseUrlInterceptor` must reject non-local `http://` requests unless the active `ServerProfile` matches a confirmed `allowCleartext = true` record for that origin.
- **D-07 (Server version policy):** Parse `HealthStatus.version` (`major.minor.patch`, stripping an optional leading `v` and build/prerelease suffixes cleanly against minimum `2.0.14` from `api/TELDRIVE_VERSION`). Block saving parsed versions `< 2.0.14` as incompatible; allow unparseable or `dev` version strings with an explicit non-blocking confirmation warning.
- **D-08 (Health status & TLS failure feedback):** On `GET /health/live` (`HealthStatus`), accept `status == ok` cleanly; treat `status == degraded` as reachable with a non-blocking warning banner + confirmation ("Continue anyway"); block saving on non-2xx HTTP status, malformed JSON, or network error. Surface untrusted/self-signed HTTPS certificate failures with a dedicated TLS certificate error hint (note proxy/HTTP alternatives where applicable; TOFU/custom CAs remain deferred to `v0.5.0`).
- **D-09 (Setup-only network probe vs offline launch):** Run `/health/live` probing during server setup and server edits only, caching `lastVerifiedVersion` on `ServerProfile`. Cold app launch derives `SessionState` purely offline from `ProfileStore` + `CredentialStore` so returning launches are never blocked or invalidated when the server is temporarily unreachable.

### Storage, Keystore & Session State Contract
- **D-10 (ProfileStore schema & corruption recovery):** Persist a single `ServerProfile` keyed for `profileId = "default"` (holding `profileId`, canonical `baseUrl`, `allowCleartext`, `lastVerifiedVersion`, and `updatedAtEpochMs`) in DataStore (`ProfileStore`). Attach a `ReplaceFileCorruptionHandler` that resets corrupted profile storage cleanly to empty (`NeedsServerSetup`) and clears any orphaned credentials alongside it. — **Reversibility:** `one-way` — changing stored DataStore keys/format after release requires a storage migration.
- **D-11 (Tink AEAD CredentialStore schema):** Encrypt and persist credentials via Tink AEAD (`androidx.datastore:datastore-tink` + `com.google.crypto.tink:tink-android` backed by Android Keystore, no `EncryptedSharedPreferences`). Model `Credential` as a tagged payload supporting both Bearer `TokenPair` (`accessToken`, `refreshToken`, `expiresAtEpochMs`) and Personal `ApiKey` (`X-Api-Key`), matching Teldrive's mobile OpenAPI schemes (`teldrive.openapi.yaml`) without maintaining a browser `CookieJar`. — **Reversibility:** `one-way` — changing the encrypted payload contract after Phase 2/3 requires DataStore schema migration or signing users out.
- **D-12 (Backup exclusion & Keystore recovery):** Exclude Tink keysets and encrypted DataStore credential files from Android cloud/device backup rules (`android:fullBackupContent` / `android:dataExtractionRules`). On Tink `GeneralSecurityException` or DataStore `CorruptionException` inside `CredentialStore`, wipe/re-initialize the unreadable keyset and credential store gracefully and fall back to `SessionState.NeedsAuth` while keeping the non-secret `ServerProfile` intact.
- **D-13 (SessionManager reactive gate):** `SessionManager` combines `ProfileStore` and `CredentialStore` into `StateFlow<SessionState>` with four states: `Loading`, `NeedsServerSetup`, `NeedsAuth(profile, sessionExpiredNotice)`, and `Authenticated(profile, credential)`. — **Reversibility:** `costly` — Phase 3–6 navigation and repositories observe this shared state contract.

### HTTP Interceptors, Redirects & 401 Lifecycle
- **D-14 (DynamicBaseUrlInterceptor fail-fast & subpath rewriting):** Read the active `ServerProfile` on runtime API requests: fail fast with a descriptive `IOException` when no server is configured so `NetworkConfig.PLACEHOLDER_BASE_URL` (`https://placeholder.invalid/`) never triggers DNS resolution; splice any custom reverse-proxy subpath ahead of `/api/`; enforce `D-06` runtime cleartext consent. Candidate probes on `ServerSetupScreen` use a dedicated unauthenticated Retrofit instance built for the candidate URL (bypassing `DynamicBaseUrlInterceptor` and `AuthInterceptor`).
- **D-15 (AuthInterceptor header injection):** Inject `Authorization: Bearer <accessToken>` (for `TokenPair`) or `X-Api-Key: <apiKey>` (for `ApiKey`) only on active-server API calls when the caller has not already explicitly supplied `Authorization` or `X-Api-Key`. Skip credential injection on unauthenticated routes (`/health/live`, `/v1/auth/telegram/*`, `/v1/auth/refresh`, `/v1/public/*`). — **Reversibility:** `costly` — all Phase 3+ authenticated Retrofit clients depend on this header/exclusion behavior.
- **D-16 (HTTP 401 invalidation & Login banner):** When an active-server authenticated call receives `HTTP 401`, atomically clear `CredentialStore` only if the outgoing request carried the currently stored credential (preventing stale/superseded in-flight calls or unauthenticated endpoints from wiping fresh credentials), keep `ServerProfile` intact so `SessionManager` transitions to `NeedsAuth`, and emit a one-shot `"Session expired — sign in again"` notice for the Login screen.
- **D-17 (Credential clearing on server change):** When saving `ServerProfile` from `ServerSetupScreen`, if the canonical `baseUrl` changed (scheme, host, port, or subpath), clear `CredentialStore` immediately before activating the new profile so old tokens never leak to a different server; if the canonical `baseUrl` is unchanged, preserve existing saved credentials.
- **D-18 (Redirect handling — runtime vs setup probe):** Disable both `followRedirects` and `followSslRedirects` on the Phase 2 runtime and setup probe clients. Keep the unauthenticated Phase 1 base client behavior documented in `01-CONTEXT.md` `D-22`. Runtime OkHttp requests fail cleanly on all `3xx` responses so credentials are never forwarded across redirects. During unauthenticated `ServerSetupScreen` `/health/live` probing, inspect `3xx` `Location` headers: reject `HTTPS -> HTTP` downgrades and external cross-site SSO redirects, and surface `HTTP -> HTTPS` or same-registrable-domain HTTPS redirect targets as a clickable `"Use redirected URL"` confirmation rather than auto-following.

### Server Setup UX, Navigation Gate & UI Polish Carryovers
- **D-19 (Cold-launch routing & Nav3 gate):** Hold a neutral `Loading` gate (no `ServerSetupScreen` flash) until `SessionManager` emits from DataStore, then set the Nav3 root to `AppRoute.Setup` (`ServerSetupScreen`), `AppRoute.Login` placeholder (displaying saved canonical server URL, `lastVerifiedVersion` when available, `"Change server"` action, and optional one-shot `401` expiry notice — no fake login fields), or `AppRoute.Files` placeholder.
- **D-20 (Two-step setup flow, preview & warning card):** Present a single URL field (`KeyboardType.Uri`, `ImeAction.Done` submits) on `ServerSetupScreen`. Show a live normalized URL preview caption beneath the field whenever input is normalized/inferred, keep **Connect** enabled only when non-blank (`ImeAction.Done` on blank triggers an inline hint), enforce pre-probe public `http://` consent *before* sending `/health/live`, display an inline spinner + **Cancel** / edit-cancellation support during the `10s` derived setup probe timeout, show tailored inline errors (DNS, connection refused, timeout, TLS certificate, 404 subpath hint, malformed JSON, `< 2.0.14`), and use an inline warning card with **"Continue anyway"** for cleartext / `status: degraded` / unparseable-or-dev version confirmations.
- **D-21 (Save, edit & rotation lifecycle):** `ServerSetupViewModel` preserves user input and warning state across configuration changes/rotation (clearing active probes and warnings whenever raw text edits occur). On valid `/health/live` + required confirmations, save `ServerProfile` immediately without a separate Test-then-Save step: first-time setup resets Nav3 root to `AppRoute.Login`, whereas **Change server** pushes `AppRoute.Setup` pre-filled with the saved canonical URL so system Back cancels edits cleanly back to `AppRoute.Login`.
- **D-22 (Phase 1 UI polish carryovers folded into Phase 2):** Address open UI items tracked in `.planning/WINDOWS.md` alongside `ServerSetupScreen`: make setup layout vertically scrollable with `imePadding()` (large-font & landscape safe), remove the hardcoded `"Target: Teldrive v2.0.14+"` placeholder footer in favor of concise helper copy, wire adaptive launcher icon XML (`mipmap-anydpi-v26/`) with harmonized palette in `ic_launcher_foreground.xml`, and add `values-night/themes.xml` dark window background to remove the cold-start white flash in dark mode.

### Claude's Discretion
- Exact `ServerSetupScreen` helper wording, spacing, iconography, and Material 3 color token mappings within `TeldriveTheme`.
- Exact DataStore serialization library choice between `datastore-preferences` and JSON-backed `DataStore<ServerProfile>` / `DataStore<Credential?>` (keeping `D-10`/`D-11` field contracts intact).
- Internal package/file layout under `core/storage/`, `core/network/`, and `feature/setup/`, plus exact unit/Robolectric/instrumentation test class decomposition.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Project Planning & Prior Decisions
- `.planning/PROJECT.md` — Project vision, constraints, single-profile `v0.1.0` scope, and key decisions
- `.planning/REQUIREMENTS.md` — `SETUP-01`, `SETUP-02`, `ARCH-02`, and `v0.5.0` deferrals
- `.planning/ROADMAP.md` — Phase 2 goal, success criteria, and phase dependencies
- `.planning/STATE.md` — Current milestone progress and recorded session state
- `.planning/WINDOWS.md` — Open UI/polish items (rows 5–8) carried from Phase 1 into Phase 2
- `.planning/phases/01-toolchain-openapi-contract-ci/01-CONTEXT.md` — Carried-forward architectural constraints (`D-21`, `D-22`, `D-24`, `D-25`, `D-31`)
- `teldrive_android_implementation_plan.md` — Reference Day 2 component names (`ProfileStore`, `CredentialStore`, `SessionManager`, `DynamicBaseUrlInterceptor`, `AuthInterceptor`)

### API Contract & Build Pins
- `api/teldrive.openapi.yaml` — `GET /health/live` (`HealthStatus`), `TokenPair`, `securitySchemes` (`BearerAuth`, `ExternalApiKeyAuth`, `CookieAuth`, `EventTicketAuth`), unauthenticated auth/public paths
- `api/TELDRIVE_VERSION` — Minimum supported server version target (`2.0.14`)
- `gradle/libs.versions.toml` — Pinned `datastore = "1.3.0"` and `tink = "1.24.0"` dependencies

### Existing Android Entry Points & Network Scaffolding
- `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/NetworkConfig.kt` — `PLACEHOLDER_BASE_URL`, timeouts, `REDACTED_HEADERS`
- `app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt` — `AppContainer` graph, `createRetrofit`, the Phase 1 base client's redirect settings, and logging
- `app/src/main/kotlin/io/github/mndl27/teldrive/navigation/TeldriveNavHost.kt` — Nav3 `backStack` and `NavDisplay` routing (`AppRoute.Setup`, `Login`, `Files`)
- `app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt` — Phase 1 shell to be replaced by real setup UI

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `AppContainer` / `DefaultAppContainer`: Already wires `Json`, `DispatcherProvider`, `baseOkHttpClient` (with redirects enabled per Phase 1 D-22 and redacted HTTP logging via `NetworkConfig.REDACTED_HEADERS`), `createRetrofit(baseUrl)`, and `createApi(serviceClass, baseUrl)`.
- `TeldriveTheme`: Existing Material 3 theme composable ready for `ServerSetupScreen` and Phase 2 placeholders (`Login`, `Files`, `Loading`).
- Staged version catalog pins in `gradle/libs.versions.toml`: `androidx-datastore`, `androidx-datastore-preferences`, `androidx-datastore-tink` (`1.3.0`), and `tink-android` (`1.24.0`) are already declared.

### Established Patterns
- Manual constructor DI (`AppContainer` instantiated via `TeldriveApp` without Hilt/Koin, per `01-CONTEXT.md` `D-17`/`D-18` and deferred `Context` initialization in `D-21`). Phase 2 extends `AppContainer` (`DefaultAppContainer(context)`) to wire `ProfileStore`, `CredentialStore`, `SessionManager`, and authenticated `OkHttpClient`/`Retrofit`.
- `DefaultAppContainer.createRetrofit` rejects non-null `query`/`fragment` on base URLs and guarantees a trailing `/` on the Retrofit base URL, matching `D-02`–`D-04`.
- OpenAPI-generated Retrofit interface (`SystemApi.healthLive()`) expects relative `@GET("health/live")` against a `<serverBase>/api/` URL.

### Integration Points
- `TeldriveApp` (`app/src/main/kotlin/io/github/mndl27/teldrive/TeldriveApp.kt`) and `MainActivity` (`app/src/main/kotlin/io/github/mndl27/teldrive/MainActivity.kt`) connect `AppContainer` lifecycle with Compose/Nav3 UI.
- `TeldriveNavHost` (`app/src/main/kotlin/io/github/mndl27/teldrive/navigation/TeldriveNavHost.kt`) binds `SessionManager.sessionState` to Nav3 `AppRoute` (`Setup`, `Login`, `Files`).
- `AndroidManifest.xml`, `res/xml/` backup/network configs, `res/values/themes.xml` (+ new `res/values-night/`), and `res/mipmap-anydpi-v26/` integrate backup exclusion, OS cleartext permissions, dark-mode launch styling, and adaptive launcher icon updates.

</code_context>

<specifics>
## Specific Ideas

- **Setup ergonomics:** Inline live normalized-URL caption below the URL input field (shown when input differs/scheme was inferred), `10s` derived timeout on `/health/live` with cancellation on **Cancel** tap or text edit, and tailored error hints for DNS/refused/timeout/TLS/404-subpath/version mismatch.
- **Testability on device:** Keeping **Login** placeholder informative (displaying saved server URL, `lastVerifiedVersion`, and a **Change server** button) allows manual end-to-end validation of setup, persistence across app kills, redirect prompts, and cleartext warnings directly on physical Android devices before Phase 3 lands.

</specifics>

<deferred>
## Deferred Ideas

- Multi-profile switcher UI and multiple saved server profiles (`v0.5.0`)
- Automatic LAN vs remote endpoint failover (`v0.5.0`)
- TOFU certificate pinning and user-imported custom CAs (`v0.5.0`)
- Custom reverse-proxy headers support (`v0.5.0`)
- Real Telegram phone/OTP/2FA/QR/API-key login flows and token refresh interceptor (`Phase 3`)
- Full file browser screen implementation (`Phase 4`)

</deferred>

---

*Phase: 02-storage-session-gate-server-setup*
*Context gathered: 2026-12-06*
