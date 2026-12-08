# Phase 3: Authentication Flow - Context

**Gathered:** 2026-12-08
**Status:** Ready for planning

<domain>
## Phase Boundary

Phase 3 delivers real authentication on `LoginScreen` for both supported server families (`AUTH-01`, `AUTH-02`, `AUTH-03`, `LEGACY-02`):
- **Teldrive `2.0.14+` (`ServerApiFamily.Modern`):** Segmented login UI with **Telegram** (HTTP QR start `POST /v1/auth/telegram/qr/start`, `POST /v1/auth/telegram/qr/poll` handling `202` pending / `password_required` / `200` `TokenPair`, `POST /v1/auth/telegram/verify-password` for 2FA, ZXing QR rendering, and `tg://login` deep link) and **Key or Token** (explicit `API Key` / `Bearer JWT` selector verified via `GET /v1/me` before saving). Includes single-attempt serialized `POST /v1/auth/refresh` on `401` when `refreshToken` is present before triggering re-auth.
- **Teldrive `1.8.3` (`ServerApiFamily.Legacy183`):** Telegram WebSocket QR flow over `/api/auth/ws` (respecting saved origin/subpath, cleartext consent, and no-redirect policy), handling QR presentation, `Open in Telegram` deep link, inline 2FA prompt when signaled, and `POST /api/auth/login` session exchange into an encrypted, profile-and-origin-scoped `access_token` cookie credential.
- **Post-auth & UAT surface:** Persist credentials via `SessionManager.saveCredential` (DataStore + Tink AEAD) so `TeldriveNavHost` transitions to `AppRoute.Files`, and add minimal **Sign out**, **Verify session**, and **Change server** test controls to `FilesPlaceholderScreen` so device testing can verify sign-in, persistence, and `401` re-authentication before Phase 4 builds the full file browser.

File listing, folder navigation, downloads (`FILES-01`..`03`, `LEGACY-03`), multi-profile UI, custom CAs/TOFU, and proxy headers stay out of scope for Phase 3.

</domain>

<decisions>
## Implementation Decisions

### Login Screen Layout & Entry Flow
- **D-01 (Modern sign-in layout):** On `ServerApiFamily.Modern` (`2.0.14+`), `LoginScreen` presents segmented tabs (**Telegram** | **Key or Token**) alongside the saved server summary, optional `401` session-expired notice, and **Change server** action from `LoginPlaceholderScreen`.
- **D-02 (Legacy 1.8.3 scope):** On `ServerApiFamily.Legacy183` (`1.8.3`), `LoginScreen` exposes Telegram QR sign-in only (hiding the API Key / Bearer JWT tab so unsupported `2.0.14+` credential inputs are not offered on `1.8.3`).
- **D-03 (Explicit tap-to-start QR):** Arriving on `LoginScreen` does NOT automatically open a QR HTTP flow or WebSocket connection. The user taps **Sign in with Telegram** to initiate the QR session, preventing background auth churn when the user intends to paste a key/token or tap **Change server**.
- **D-04 (QR + deep link visibility):** Once a QR session reaches `QrReady`, display both the ZXing-rendered QR code (high-contrast light card safe in dark mode) and the **Open in Telegram** primary button together, supporting both single-device deep linking and second-device scanning.

### QR Lifecycle, Deep Link & 2FA Prompt
- **D-05 (Inline Telegram 2FA):** If either Modern polling (`TelegramQRLoginState.password_required` → `POST /v1/auth/telegram/verify-password`) or Legacy `1.8.3` WebSocket QR signals Telegram Two-Step Verification, display an inline 2FA cloud password step inside `LoginScreen` rather than rejecting 2FA accounts.
- **D-06 (Expiry & error recovery):** When a QR session expires (`410`, server expiry timestamp, or timeout) or fails, stop polling/listening cleanly and show an inline error with an explicit **Retry** / **New QR** action instead of auto-regenerating QR sessions in the background. Explicit **Cancel** returns cleanly to the idle sign-in state.
- **D-07 (Missing Telegram client fallback):** If tapping **Open in Telegram** fails to resolve a Telegram handler (`ActivityNotFoundException`), keep the QR code displayed and show an inline notice with a **Copy login link** action so the user can copy the `tg://login` URL or scan from another device.

### API Key, Bearer JWT & 401 Lifecycle
- **D-08 (Explicit Key vs Token mode):** On the **Key or Token** tab (`Modern`), provide an explicit segmented toggle between **API Key** (`X-Api-Key`) and **Bearer JWT** (`Authorization: Bearer`) so credential header placement never relies on heuristic token-format guessing.
- **D-09 (Pre-save credential verification):** Submitting an API Key or Bearer JWT must verify the credential against the active server (`GET /v1/me` using the candidate credential without saving it first, disabling redirects and respecting cleartext rules). Persist via `SessionManager.saveCredential` and navigate to `Files` only on verification success; show invalid-credential (`401`/`403`) or network errors inline on `LoginScreen`.
- **D-10 (Serialized TokenPair refresh before 401 re-auth):** When an authenticated `Modern` `TokenPair` request receives `HTTP 401` and a non-blank `refreshToken` exists, attempt one serialized `POST /v1/auth/refresh` (with no automatic redirects) before invalidating the session. If refresh succeeds, persist the rotated `TokenPair` and retry the failed request once; if refresh fails (including `401`), or for `ApiKey` / `Legacy183` credentials with no refresh path, clear only the matching credential and flip `SessionManager` to `NeedsAuth` with the `"Session expired — sign in again"` notice while keeping `ServerProfile` intact. — **Reversibility:** `costly` — `AuthInterceptor`, `SessionManager`, and Phase 4 repositories/downloaders share this `401` refresh-then-clear contract.

### Legacy 1.8.3 WebSocket QR & Credential Contract
- **D-11 (Legacy WebSocket disconnect & backgrounding):** Keep the `/api/auth/ws` WebSocket active while the user temporarily switches to the Telegram app after tapping **Open in Telegram** (cancelling only on explicit **Cancel**, expiry/close, or leaving `LoginScreen`). If the WebSocket drops or closes unexpectedly while waiting for approval, stop and present an inline **Retry** action rather than silently opening a new socket and replacing the active QR token.
- **D-12 (Encrypted profile-and-origin-scoped 1.8.3 credential):** Extend `Credential` (`core/storage/Credential.kt`) with an encrypted legacy session variant storing the exchanged `access_token` cookie bound to the `ServerProfile`'s origin and `Legacy183` family, while keeping `OkHttpClient` on `CookieJar.NO_COOKIES` and `followRedirects(false)` / `followSslRedirects(false)`. Attach the `access_token` cookie only on same-origin `Legacy183` authenticated `/api/` routes (`AuthInterceptor`), never across origins or to `Modern` servers. — **Reversibility:** `one-way` — modifying the Tink-encrypted `Credential` sealed schema after users sign in requires a storage migration or forcing re-login (extends `02-CONTEXT.md` D-11).
- **D-13 (Phase 3 Files placeholder test controls):** Add minimal **Sign out**, **Verify session** (`GET /v1/me` on Modern or authenticated `1.8.3` session check), and **Change server** actions to `FilesPlaceholderScreen` so device UAT can verify sign-in, process-death persistence, sign-out, and live `401` re-authentication before Phase 4 replaces the screen with `FilesScreen`.

### Claude's Discretion
- Exact package/file names for the Modern QR adapter, Legacy 1.8.3 WebSocket QR + `/api/auth/login` adapter, `LoginViewModel`, `LoginScreen`, and QR bitmap helper (provided generated DTOs stay strictly inside `data/` per `ARCH-01`).
- Exact OkHttp WebSocket client configuration/timeouts and polling interval/backoff for `POST /v1/auth/telegram/qr/poll` (`Idempotency-Key` UUID generation per request/attempt).
- Exact copy/layout tokens for `LoginScreen` and `FilesPlaceholderScreen`, to be locked in `03-UI-SPEC.md` via `/gsd-ui-phase 3`.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Project Planning & Prior Decisions
- `.planning/PROJECT.md` — Project scope, dual-backend (`1.8.3` + `2.0.14+`) constraints, FOSS dependency rules
- `.planning/REQUIREMENTS.md` — `AUTH-01`, `AUTH-02`, `AUTH-03`, `LEGACY-02`, `ARCH-01`, `ARCH-02`
- `.planning/ROADMAP.md` — Phase 3 goal, 4 verification success criteria, and Phase 4 handoff
- `.planning/STATE.md` — Current milestone progress and device UAT status
- `.planning/phases/02-storage-session-gate-server-setup/02-CONTEXT.md` — `D-10`..`D-18` (Tink `CredentialStore`, `SessionManager`, `DynamicBaseUrlInterceptor`, `AuthInterceptor`, `401` lifecycle, no-redirect policy)
- `.planning/phases/02.1-teldrive-1-8-3-setup-compatibility/02.1-CONTEXT.md` — `D-01`..`D-04` (dual `Modern` / `Legacy183` family model)
- `.planning/phases/02.1-teldrive-1-8-3-setup-compatibility/02.1-RESEARCH.md` — Verified Teldrive `1.8.3` `/api/auth/ws`, `POST /api/auth/login` (`204` + `access_token` cookie), 2FA handling, and upstream source links
- `teldrive_android_implementation_plan.md` — MVP-0 Day 3 auth targets and non-negotiable agent guardrails

### API Contract & Dependencies
- `api/teldrive.openapi.yaml` — `/v1/auth/telegram/qr/start` (`201` `TelegramQRLoginResponse`), `/v1/auth/telegram/qr/poll` (`202` `TelegramQRLoginResponse` / `200` `TokenPair`), `/v1/auth/telegram/verify-password`, `/v1/auth/refresh`, `/v1/me`, `IdempotencyHeader`
- `api/TELDRIVE_VERSION` — Audited `2.0.14` contract notes (`202` vs `200` manual adapter requirement)
- `gradle/libs.versions.toml` — Staged `zxing-core` (`3.5.4`), `okhttp` (`5.5.1`), `retrofit` (`3.0.0`), `kotlinx-serialization-json` (`1.13.0`), `tink-android` (`1.24.0`)

### Existing Android Codebase Entry Points
- `app/src/main/kotlin/io/github/mndl27/teldrive/core/storage/ServerProfile.kt` — `ServerApiFamily` (`Modern`, `Legacy183`) and `ProfileStore`
- `app/src/main/kotlin/io/github/mndl27/teldrive/core/storage/Credential.kt` — `@Serializable sealed interface Credential` (`TokenPair`, `ApiKey`)
- `app/src/main/kotlin/io/github/mndl27/teldrive/core/session/SessionManager.kt` — `saveCredential`, `onUnauthorized`, `consumeSessionExpiredNotice`, `sessionState`
- `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/NetworkConfig.kt` — Unauthenticated route allowlist and HTTP timeouts
- `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/interceptors/DynamicBaseUrlInterceptor.kt` — Runtime URL rewriting, subpath splicing, cleartext guard, `ActiveRequestSnapshot` tagging
- `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/interceptors/AuthInterceptor.kt` — Header injection and `401` credential invalidation
- `app/src/main/kotlin/io/github/mndl27/teldrive/di/AppContainer.kt` & `DefaultAppContainer.kt` — Manual DI graph and `OkHttpClient`/`Retrofit` builders
- `app/src/main/kotlin/io/github/mndl27/teldrive/feature/auth/LoginPlaceholderScreen.kt` — Phase 2 login placeholder to replace
- `app/src/main/kotlin/io/github/mndl27/teldrive/feature/files/FilesPlaceholderScreen.kt` — Phase 2 files placeholder to augment with session test controls
- `app/src/main/kotlin/io/github/mndl27/teldrive/navigation/TeldriveNavHost.kt` — Nav3 `AppRoute.Login` / `AppRoute.Files` binding and `reconcileNavigationStack`

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `DefaultAppContainer`: Provides `json`, `dispatchers`, `sessionManager`, `authenticatedOkHttpClient` (`followRedirects=false`, `DynamicBaseUrlInterceptor` + `AuthInterceptor`, `CookieJar.NO_COOKIES`), and `probeOkHttpClient` (no redirects, 10s timeout, `CookieJar.NO_COOKIES`).
- `SessionManager`: Exposes `saveCredential(profileId, expectedProfileGeneration, credential)` (checks profile generation before writing to prevent stale auth saving after server edit), `onUnauthorized(...)`, `consumeSessionExpiredNotice()`, and `requestSnapshot()`.
- `ServerFlowLayout` & `announceChanges` (`core/ui/ServerFlowLayout.kt`): Existing responsive scrollable column layout (max width 560dp, `imePadding()`, safe insets) and TalkBack live-region modifier ready for `LoginScreen` and `FilesPlaceholderScreen`.
- `zxing-core` (`3.5.4`) in `gradle/libs.versions.toml`: Ready to add to `app/build.gradle.kts` for pure-FOSS QR matrix generation.

### Established Patterns
- **Generated DTO isolation (`ARCH-01`):** `ArchitectureGuardTest` fails on any generated OpenAPI import outside `io.github.mndl27.teldrive.data`. All generated Retrofit APIs and DTOs (`AuthenticationApi`, `AccountApi`, `TelegramQRLoginResponse`, `TokenPair`, `UserProfile`, etc.) must stay inside `data/` and map to domain types before reaching `feature/auth/`.
- **Manual adapter for `202` vs `200`:** As documented in `NetworkConfig.kt` and `api/TELDRIVE_VERSION`, generated `telegramQRLoginPoll` only decodes `200` `TokenPair`; Phase 3 needs a manual `Response<ResponseBody>` (or OkHttp) call in `data/` branching on `202` (`TelegramQRLoginResponse`) vs `200` (`TokenPair`).
- **No-redirect & secret redaction:** All credentialed/auth clients must disable `followRedirects` and `followSslRedirects`, keep `CookieJar.NO_COOKIES`, and never log `Authorization`, `X-Api-Key`, `Cookie`, `Set-Cookie`, or 2FA passwords.

### Integration Points
- `TeldriveNavHost.kt` (`AppRoute.Login` and `AppRoute.Files`): Replace `LoginPlaceholderScreen` with real `LoginScreen` + `LoginViewModel` (scoped to the active `ServerProfile`), and wire `FilesPlaceholderScreen` actions to `SessionManager` / `TeldriveNavHost`.
- `AppContainer` / `DefaultAppContainer`: Wire auth repositories/clients (Modern QR + Key/JWT verifier + refresh client; Legacy 1.8.3 WebSocket QR + `/api/auth/login` client) and a `signOut` / session-clear helper on `SessionManager`.

</code_context>

<specifics>
## Specific Ideas

- **Dark-mode safe QR rendering:** Render the ZXing QR matrix inside a dedicated white high-contrast container with quiet-zone padding so dark theme never inverts QR finder modules.
- **Legacy `1.8.3` behavioral reference:** The removed prototype's `QrLogin.kt` (in git history) handled `1.8.3` `/api/auth/ws` frames, while `02.1-RESEARCH.md` clarifies the full `1.8.3` contract: `/api/auth/ws` QR + 2FA -> session data -> `POST /api/auth/login` (`204` + `access_token` cookie). Build the greenfield implementation on OkHttp WebSocket + Retrofit/OkHttp rather than raw sockets.
- **Device UAT readiness:** Including **Sign out**, **Verify session**, and **Change server** on `FilesPlaceholderScreen` lets the user run live Phase 3 sign-in + `401` re-auth UAT against their `1.8.3` LAN server immediately without waiting for Phase 4.

</specifics>

<deferred>
## Deferred Ideas

- Phone-number SMS/OTP login (`/v1/auth/telegram/start` + `verify-code`) — MVP-0 focuses on QR/`tg://login` and API Key/JWT per `AUTH-01`/`AUTH-02`.
- Full file browser, folder breadcrumbs, pagination, and downloads (`Phase 4`).
- Multi-profile switcher and per-profile `ProfileRequestTag` isolation (`v0.5.0`).

</deferred>

---

*Phase: 03-authentication-flow*
*Context gathered: 2026-12-08*
