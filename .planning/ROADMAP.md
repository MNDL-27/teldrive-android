# Roadmap: Teldrive Android

## Overview

MVP-0 delivers setup → auth → browse → download for a single Teldrive 1.8.3 or 2.0.14+ server. Browsing polish, background transfers, multiple profiles, LAN failover, TOFU, and proxy headers follow in later milestones.

## v0.2.0 — MVP-0 Vertical Slice

**Status:** In Progress
**Milestone Goal:** Configure a Teldrive 1.8.3 or 2.0.14+ server, sign in with Telegram QR, browse nested folders, and download a file to Android Downloads. The modern API also supports API key or Bearer JWT sign-in and cursor pagination.

### Phase 1: Toolchain, OpenAPI Contract & CI

**Goal:** Establish a reproducible Android toolchain, vendor the Teldrive v2.0.14 OpenAPI contract, generate a Retrofit + kotlinx.serialization client, and add CI gates so every later phase builds on a verified foundation.
**Requirements**: TOOL-01, ARCH-01
**Depends on:** Nothing
**Success Criteria**:
  1. The PR CI job passes OpenAPI generation, root and app formatting, generated Kotlin compilation, lint, JVM tests, debug APK assembly, and FOSS dependency checks on JDK 17 with no AGP/Kotlin plugin warnings. Wave 2 proves generated Kotlin compilation, and the app shell compiles at the end of Wave 3.
  2. Generated Retrofit interfaces and `@Serializable` DTOs compile under `app/build/generated/openapi` and are isolated from handwritten code outside `data/`.
  3. The app launches to the setup screen on an emulator/device through a thin Navigation 3 host and `AppContainer`.
  4. Every dependency pin is verified against official release sources; any fallback pin is documented.
**Plans**: 6/6 plans executed

Plans:
**Wave 1**
- [x] 01-01-PLAN.md — Upgrade Gradle wrapper to 9.9.1, lock repository policy, and create verified MVP-0 version catalog + root plugins
- [x] 01-02-PLAN.md — Vendor verbatim Teldrive 2.0.14 OpenAPI spec + provenance, add debug app label, and rewrite README

**Wave 2** *(blocked on Wave 1 completion)*
- [x] 01-03-PLAN.md — Configure the app build and OpenAPI codegen, remove the prototype, and verify generated Kotlin compilation on a draft PR

**Wave 3** *(blocked on Wave 2 completion)*
- [x] 01-04-PLAN.md — Implement DispatcherProvider, NetworkConfig, AppContainer, DefaultAppContainer, and TeldriveApp
- [x] 01-05-PLAN.md — Implement TeldriveTheme, Navigation 3 AppRoute + TeldriveNavHost, ServerSetupScreen, and MainActivity

**Wave 4** *(blocked on Wave 3 completion)*
- [x] 01-06-PLAN.md — Verify the Wave 3 app compile, add JVM and architecture tests, and verify full CI and artifacts on the existing PR

### Phase 2: Storage, Session Gate & Server Setup

**Goal:** Replace the prototype's storage and state with DataStore-backed profile storage, Tink-encrypted credentials, a reactive `SessionManager`, and a server setup screen with URL normalization and version probing.
**Requirements**: SETUP-01, SETUP-02, ARCH-02
**Depends on:** Phase 1
**Success Criteria**:
  1. User can enter a LAN HTTP or remote HTTPS Teldrive URL; the app normalizes it, probes `GET /health/live` at the configured API base, checks the response version, and warns on incompatible or cleartext remote endpoints.
  2. The server profile persists across process death and the app routes via `SessionState` to Setup, Login, or Files.
  3. Credentials are stored through DataStore + Tink AEAD keyed by `profileId`; `EncryptedSharedPreferences` is absent.
  4. A `401` clears only the tagged profile credential and flips `SessionManager` to `NeedsAuth` while retaining the saved server URL. Requests carrying credentials disable automatic redirects. A MockWebServer test confirms that a redirect cannot forward the API key or Bearer token to another origin or from HTTPS to HTTP.
**Plans**: 4/4 plans executed

**Verification:** Device UAT pending

Plans:
**Wave 1**
- [x] 02-01-PLAN.md — Implement DataStore profiles, Tink credentials, and offline session state

**Wave 2** *(blocked on Wave 1 completion)*
- [x] 02-02-PLAN.md — Implement URL normalization, server-bound HTTP requests, and the setup health probe
- [x] 02-04-PLAN.md — Update the dark launch window and adaptive launcher icon

**Wave 3** *(blocked on Wave 2 completion)*
- [x] 02-03-PLAN.md — Build the setup screens and wire the Navigation 3 session gate

### Phase 02.1: Teldrive 1.8.3 Setup Compatibility (INSERTED)

**Goal:** Detect Teldrive 1.8.3 during setup and persist which API family future sign-in and file operations should use.
**Requirements**: LEGACY-01
**Depends on:** Phase 2
**Success Criteria**:
  1. A 2.0.14+ server uses the modern health probe. A 404 on that probe triggers the unauthenticated version check at the same API base, and a valid 1.8.3 response reaches sign-in with the saved URL and version.
  2. Unsupported legacy versions and invalid probe responses leave the profile unchanged and give the user a useful error. Setup keeps the existing cleartext, redirect, and cancellation rules.
  3. An offline app restart restores the saved API family and sign-in without probing. Changing the API family at the same URL clears the previous session.
**Plans:** 1/1 plans executed

**Verification:** Device UAT pending

Plans:
- [x] 02.1-01-PLAN.md — Detect Teldrive 1.8.3 and persist its API family

### Phase 3: Authentication Flow

**Goal:** Implement sign-in for both API families with encrypted credential persistence and navigation to the file browser. Modern servers use HTTP QR start and polling or an API key/JWT. Teldrive 1.8.3 uses its WebSocket QR flow.
**Requirements**: AUTH-01, AUTH-02, AUTH-03, LEGACY-02
**Depends on:** Phase 02.1
**Success Criteria**:
  1. A MockWebServer test drives `Connecting → QrReady(deepLink) → Authenticated(token)` using the start response (`201`) and poll responses (`202` pending, `200` token pair). Expiry, cancellation, and failed requests leave the UI in a recoverable state.
  2. On device, signing in via **Open in Telegram** or API key persists the encrypted credential and routes to the root folder.
  3. A `401` during or after login triggers re-auth without losing the saved server profile.
  4. The 1.8.3 flow uses the saved server URL and verified WebSocket protocol, completes the HTTP session exchange, and encrypts the resulting session credential. Device testing covers QR sign-in and re-authentication.
**Plans**: 5/5 plans executed

**Verification:** Complete — automated CI passed (97 JVM tests at `39b02cb`, plus phone-code/keep-alive follow-ups green in CI). On device, same-device phone-code sign-in on Teldrive 1.8.3 passed on 2026-12-12 (`0.2.0.34-debug`). Remaining device checks (modern server, link fallback, layout/lifecycle, and the rest of test 1) were deferred by maintainer decision at phase close and will be tracked as GitHub issues if encountered.

Plans:
**Wave 1**
- [x] 03-01-PLAN.md — Implement LegacySessionCookie, SessionManager sign-out/reset, serialized 401 refresh & cookie isolation in AuthInterceptor, AuthModels, and ZXing QrCodeEncoder

**Wave 2** *(blocked on Wave 1 completion)*
- [x] 03-02-PLAN.md — Implement Teldrive 2.0.14+ ModernAuthRepository (Key/JWT verify, TokenRefreshGateway, HTTP QR start/poll & 2FA)
- [x] 03-03-PLAN.md — Implement Teldrive 1.8.3 LegacyAuthRepository (/api/auth/ws WebSocket QR & 2FA, /api/auth/login cookie exchange & session check)

**Wave 3** *(blocked on Wave 2 completion)*
- [x] 03-04-PLAN.md — Wire DI clients/repositories in DefaultAppContainer, add Phase 3 strings, and build FilesPlaceholder UAT controls

**Wave 4** *(blocked on Wave 3 completion)*
- [x] 03-05-PLAN.md — Build LoginViewModel and LoginScreen, wire TeldriveNavHost, retire LoginPlaceholderScreen, and run Phase 3 CI gate

### Phase 4: Folder Browsing, Downloads & E2E

**Goal:** Browse and download on both API families using the appropriate pagination and authenticated download endpoint. Verify opening and sharing downloads, session persistence, and sign-out.
**Requirements**: ARCH-03, FILES-01, FILES-02, FILES-03, SESSION-01, LEGACY-03
**Depends on:** Phase 3
**Success Criteria**:
  1. MockWebServer test confirms `FileRepository` paginates two or more cursor pages with zero duplicate items. It maps generated DTOs to immutable domain models inside `data/`.
  2. On device: fresh install → server URL → sign in via Telegram or API key → drill into nested folders → navigate back → download a file → open/share it.
  3. Kill and relaunch keeps the session; revoking the session routes back to Login; sign out clears credentials while change-server resets the profile.
  4. Downloads work on API 26–28 via the documented fallback, or `minSdk` is explicitly raised.
  5. A Teldrive 1.8.3 device test confirms QR sign-in, root and nested browsing, loading multiple pages, and an authenticated download through the same app UI.
**Plans**: 4/4 plans executed

**Verification:** Complete — automated CI passed with 123 JVM tests (run 48876749652 at `3e434b9`, re-verified on `main`). Legacy 1.8.3 device E2E passed on 2026-12-12 (`0.2.0.70-debug`); Modern-server, API 26–28 fallback, and layout/lifecycle device checks deferred by maintainer decision at phase close (no modern server available) and tracked via GitHub issues if encountered.

Plans:
- [x] 04-01-PLAN.md — Domain models, Modern cursor-paginated FileRepository, Legacy page-paginated repository (incl. the legacy mapping work), and DI wiring
- [x] 04-02-PLAN.md — StreamDownloader engine plus MediaStore (API 29+) / legacy Downloads (API 26–28) writers and FileProvider
- [x] 04-03-PLAN.md — FilesScreen/FilesViewModel with drill-down, pagination, refresh, download, and retained session controls
- [x] 04-04-PLAN.md — Full verification gate, device E2E checklist (04-UAT.md), and phase-close bookkeeping

## Future Milestones (Post-MVP-0)

- **v0.3.0 — Browsing Polish & File Mutations:** search, sort, category filters, create folder, rename, move, delete, details sheet, Coil thumbnails/preview, settings.
- **v0.4.0 — Background Transfers & Share Sheet:** WorkManager chunked uploads/downloads, foreground notifications, transfers screen, channel picker, `ACTION_SEND` intake.
- **v0.5.0 — Multi-Profile, LAN/Remote, TOFU & Proxy Headers:** profile switcher, `ConnectivityManager` failover, per-endpoint TOFU/custom CA, proxy headers, scoped 401 isolation, cache keys.
- **v1.0.0 — Release Hardening & Deep Android Integration:** signed R8 release, F-Droid/Obtainium metadata, OpenAPI drift workflow, Media3 streaming, Room cache, shares, DocumentsProvider, scheduled backup, app lock.
