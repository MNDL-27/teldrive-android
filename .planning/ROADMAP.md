# Roadmap: Teldrive Android

## Overview

Four-day MVP-0 vertical slice for a FOSS native Android client targeting Teldrive v2.0.x. The milestone delivers setup → auth → browse → download on a single server, then defers browsing polish, background transfers, and multi-profile/LAN/TOFU/proxy features to later milestones.

## v0.2.0 — MVP-0 Vertical Slice

**Status:** In Progress
**Milestone Goal:** Deliver a credible, end-to-end single-server Android client: configure a Teldrive v2.0.14+ server, authenticate via QR/Telegram deep link or API key, browse nested folders with cursor pagination, and download a file to Android Downloads.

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

### Phase 3: Authentication Flow

**Goal:** Implement HTTP QR start and polling with a Telegram deep link, plus an API key/JWT fallback, persisting credentials securely and routing to the file browser on success.
**Requirements**: AUTH-01, AUTH-02, AUTH-03
**Depends on:** Phase 2
**Success Criteria**:
  1. A MockWebServer test drives `Connecting → QrReady(deepLink) → Authenticated(token)` using the start response (`201`) and poll responses (`202` pending, `200` token pair). Expiry, cancellation, and failed requests leave the UI in a recoverable state.
  2. On device, signing in via **Open in Telegram** or API key persists the encrypted credential and routes to the root folder.
  3. A `401` during or after login triggers re-auth without losing the saved server profile.
**Plans**: TBD

Plans:
- [ ] 03-01: Implement an HTTP QR adapter preserving start and poll status codes and Telegram deep-link state
- [ ] 03-02: Build LoginScreen and LoginViewModel with QR, Telegram, and API key paths
- [ ] 03-03: Wire credential persistence and post-auth navigation

### Phase 4: Folder Browsing, Downloads & E2E

**Goal:** Deliver the end-to-end MVP-0 loop: browse root and nested folders with opaque cursor pagination, download files to MediaStore, open/share them, and verify session persistence and sign-out.
**Requirements**: ARCH-03, FILES-01, FILES-02, FILES-03, SESSION-01
**Depends on:** Phase 3
**Success Criteria**:
  1. MockWebServer test confirms `FileRepository` paginates two or more cursor pages with zero duplicate items. It maps generated DTOs to immutable domain models inside `data/`.
  2. On device: fresh install → server URL → sign in via Telegram or API key → drill into nested folders → navigate back → download a file → open/share it.
  3. Kill and relaunch keeps the session; revoking the session routes back to Login; sign out clears credentials while change-server resets the profile.
  4. Downloads work on API 26–28 via the documented fallback, or `minSdk` is explicitly raised.
**Plans**: TBD

Plans:
- [ ] 04-01: Implement domain models, mappers, and cursor-paginated FileRepository
- [ ] 04-02: Implement StreamDownloader with MediaStore/FileProvider integration
- [ ] 04-03: Build FilesScreen/FilesViewModel with drill-down, pagination, refresh, and download
- [ ] 04-04: Run the MVP-0 device E2E and session-persistence checks

## Future Milestones (Post-MVP-0)

- **v0.3.0 — Browsing Polish & File Mutations:** search, sort, category filters, create folder, rename, move, delete, details sheet, Coil thumbnails/preview, settings.
- **v0.4.0 — Background Transfers & Share Sheet:** WorkManager chunked uploads/downloads, foreground notifications, transfers screen, channel picker, `ACTION_SEND` intake.
- **v0.5.0 — Multi-Profile, LAN/Remote, TOFU & Proxy Headers:** profile switcher, `ConnectivityManager` failover, per-endpoint TOFU/custom CA, proxy headers, scoped 401 isolation, cache keys.
- **v1.0.0 — Release Hardening & Deep Android Integration:** signed R8 release, F-Droid/Obtainium metadata, OpenAPI drift workflow, Media3 streaming, Room cache, shares, DocumentsProvider, scheduled backup, app lock.
