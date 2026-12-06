# Teldrive Android

## What This Is

A fast, lightweight, strictly FOSS native Android client for self-hosted **Teldrive 1.8.3 and 2.0.14+** instances. It lets a user configure a Teldrive server, sign in with Telegram QR, browse folders, and download files. It also supports API key and Bearer JWT sign-in on the modern API.

This is a greenfield rewrite of the existing 7-file `v1.8.3` prototype. The prototype is historical context only; its hardcoded host, raw-socket WebSocket reader, `EncryptedSharedPreferences`, and `MainActivity`-bound state are not carried forward.

## Core Value

Secure, reliable, self-hosted Teldrive access from Android — set up once, browse and download anywhere.

## Requirements

### Validated

(None yet — ship to validate)

### Active

See `.planning/REQUIREMENTS.md` for the full v0.2.0 requirement set. The MVP-0 scope is:

- Configure a Teldrive 1.8.3 or 2.0.14+ server with URL normalization and automatic API selection. Probe the modern health endpoint first and check the legacy version endpoint when the health route returns 404.
- Authenticate via HTTP QR start and polling with a Telegram deep link, or directly with `X-Api-Key` or Bearer JWT.
- Sign in via the legacy Teldrive WebSocket QR flow and browse and download using the 1.8.3 API.
- Store server profiles in DataStore and credentials in a Tink-encrypted vault keyed by `profileId`.
- Recover from `401` by clearing only the affected profile credential and returning to sign-in.
- Browse root and nested folders with breadcrumbs/back, opaque cursor pagination, and pull-to-refresh.
- Download files to Android Downloads and open/share them via `FileProvider`.
- Keep the session across app restarts; support sign-out and change-server flows.

### Out of Scope

- **Play Services, Firebase, or proprietary analytics** — the app targets GitHub Releases, Obtainium, and F-Droid with a 100% FOSS dependency tree.
- **`EncryptedSharedPreferences`** — deprecated for this use; use DataStore + Tink AEAD.
- **Global trust-all SSL or disabled hostname verification** — security regression; custom trust must be scoped per endpoint and explicitly approved.
- **Location permission for LAN detection** — use `ConnectivityManager` and a timed LAN probe instead.
- **Multi-profile UI, automatic LAN/remote switching, TOFU/custom CA, custom proxy headers, and WorkManager chunked uploads in MVP-0** — deferred to v0.3.0+ to protect the four-day vertical slice.
- **Media streaming, offline directory cache, public share links, DocumentsProvider, scheduled backup, and app lock** — deferred to v1.0.0.

## Context

- **Primary execution plan:** `teldrive_android_implementation_plan.md` (phased MVP-0 and downstream phases). Treat the broader architecture blueprint as reference material after the plan's scope guardrails.
- **Backend targets** · Teldrive 1.8.3 and 2.0.14+ from `tgdrive/teldrive`. The local 1.8.3 instance can verify legacy behavior. A 2.0.14+ instance is needed for modern device checks.
- **Existing codebase:** a 7-file Kotlin/Compose prototype under `app/src/main/kotlin/com/tgdrive/app/` that implements a v1.8.3 QR login, token storage, and a root-only file list. It is a behavioral reference, not an architectural base.
- **Distribution:** GitHub Releases for Obtainium auto-updates and F-Droid; no Play Store dependency.
- **Platform:** Android-only, `minSdk 26`; `targetSdk 36` initially to avoid Android 17's `ACCESS_LOCAL_NETWORK` gate during MVP-0, with a documented path to revisit.
- **Contract source:** vendor `api/teldrive.openapi.yaml` from the Teldrive `v2.0.14` tag and generate Retrofit + `kotlinx.serialization` clients; map generated DTOs into domain models at the `data/` boundary.
- **Testing:** JVM unit tests with MockWebServer; contributors must not need PostgreSQL, Telegram credentials, or a live Teldrive server to run the suite.

## Constraints

- **Tech stack:** Kotlin, Jetpack Compose (Material 3), Navigation 3, OkHttp, Retrofit, kotlinx.serialization, DataStore + Tink, WorkManager (post-MVP-0), Coil 3 (post-MVP-0).
- **Backend compatibility** · The modern adapter uses opaque cursors, `X-Api-Key` and Bearer auth. The 1.8.3 adapter uses the legacy sign-in and paging contracts.
- **Security:** no secrets in logs; redact `Authorization`, `X-Api-Key`, cookies, and custom secret headers. Per-endpoint TLS trust only; no global trust-all.
- **Architecture:** single `:app` Gradle module with `feature → data → core` package boundaries and a manual `AppContainer`; generated DTOs never leave `data/`.
- **Timeline:** MVP-0 is a four-day vertical slice (setup → auth → browse → download). Scope guardrails are explicit; polish and resilience features move to later milestones.
- **Compatibility:** package identity should move from `com.tgdrive.app` to a permanent reverse-domain ID (candidate: `io.github.mndl27.teldrive`) before release; this is a breaking install-identity change.

## Key Decisions

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| Support Teldrive 1.8.3 and 2.0.14+ | The user needs the existing 1.8.3 server. The API families differ in setup, sign-in, and file operations. | Setup in Phase 02.1, sign-in in Phase 3, browsing and downloads in Phase 4 |
| Greenfield rewrite, prototype as reference only | Existing state/WS/storage patterns are known-bad and would slow the MVP | — Pending |
| Single `:app` module with package boundaries | Avoids multi-module overhead while keeping `feature → data → core` isolation | — Pending |
| OpenAPI-generated Retrofit client + DTO mappers | Keeps the app aligned with upstream releases and isolates breaking changes to `data/` | — Pending |
| DataStore + Tink AEAD for secrets | Replaces deprecated `EncryptedSharedPreferences` and supports per-profile keying | — Pending |
| Navigation 3 with `SessionState`-driven backstack | Makes auth/onboarding transitions explicit and testable | — Pending |
| Store `profileId="default"` from Day 1 | Future multi-profile support activates without a storage migration | — Pending |
| Defer multi-profile, LAN/remote failover, TOFU, proxy headers, and background uploads | Protects the four-day MVP-0 target; these are high-risk, high-effort features | — Pending |
| Verify dependency matrix against official sources before Day 1 coding | The plan's pins are specific and must not be trusted blindly | — Pending |

## Evolution

This document evolves at phase transitions and milestone boundaries.

**After each phase transition** (via `/gsd-transition`):
1. Requirements invalidated? → Move to Out of Scope with reason
2. Requirements validated? → Move to Validated with phase reference
3. New requirements emerged? → Add to Active
4. Decisions to log? → Add to Key Decisions
5. "What This Is" still accurate? → Update if drifted

**After each milestone** (via `/gsd-complete-milestone`):
1. Full review of all sections
2. Core Value check — still the right priority?
3. Audit Out of Scope — reasons still valid?
4. Update Context with current state

---
*Last updated 2026-12-07 to add support for Teldrive 1.8.3.*
