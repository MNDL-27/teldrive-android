# Teldrive Android

## What This Is

A fast, lightweight, strictly FOSS native Android client for self-hosted **Teldrive 1.8.3 and 2.0.14+** instances. It lets a user configure a Teldrive server, sign in with Telegram QR, browse folders, and download files. It also supports API key and Bearer JWT sign-in on the modern API.

This is a greenfield rewrite of the existing 7-file `v1.8.3` prototype. The prototype is historical context only; its hardcoded host, raw-socket WebSocket reader, `EncryptedSharedPreferences`, and `MainActivity`-bound state are not carried forward.

## Core Value

Secure, reliable, self-hosted Teldrive access from Android — set up once, browse and download anywhere.

## Requirements

### Validated

Shipped in v0.2.0 (MVP-0 Vertical Slice, completed 2026-12-12; archived in `.planning/milestones/v0.2.0-*`):

- Configure a Teldrive 1.8.3 or 2.0.14+ server with URL normalization and automatic API selection (`GET /health/live` probe, legacy `/api/version` fallback).
- Authenticate via Telegram QR (Modern HTTP polling / Legacy WebSocket), same-device phone-code sign-in, or directly with `X-Api-Key` or Bearer JWT (Modern).
- Store server profiles in DataStore and credentials in a Tink-encrypted vault keyed by `profileId`; recover from `401` by clearing only the affected profile credential and returning to sign-in.
- Browse root and nested folders on both families with breadcrumbs/back, cursor/page pagination, and pull-to-refresh; download files to Android Downloads (MediaStore on API 29+, legacy fallback on API 26–28) and open/share them.
- Keep the session across app restarts; support sign-out and change-server flows.
- Device-verified on a live 1.8.3 server (setup, phone-code sign-in, browsing, downloads, session verify). Modern-server device checks remain deferred — see `.planning/milestones/v0.2.0-phases/` UAT records.

### Active

See `.planning/REQUIREMENTS.md` for the full v0.3.0 requirement set. The v0.3.0 scope is:

- Search, sort, and category filtering in the shipped file browser, plus a file details sheet and settings screen.
- File mutations: create folder, rename, move, and delete with confirmation, on both API families.
- Coil 3 authenticated thumbnails and full-screen image preview with URL-independent cache keys.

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
| Greenfield rewrite, prototype as reference only | Existing state/WS/storage patterns are known-bad and would slow the MVP | Validated in v0.2.0 (Phases 1–4 shipped) |
| Single `:app` module with package boundaries | Avoids multi-module overhead while keeping `feature → data → core` isolation | Validated in v0.2.0 |
| OpenAPI-generated Retrofit client + DTO mappers | Keeps the app aligned with upstream releases and isolates breaking changes to `data/` | Validated in v0.2.0 (ARCH-01/ARCH-03 guard-enforced) |
| DataStore + Tink AEAD for secrets | Replaces deprecated `EncryptedSharedPreferences` and supports per-profile keying | Validated in v0.2.0 |
| Navigation 3 with `SessionState`-driven backstack | Makes auth/onboarding transitions explicit and testable | Validated in v0.2.0 |
| Store `profileId="default"` from Day 1 | Future multi-profile support activates without a storage migration | Validated in v0.2.0 (multi-profile still deferred to v0.5.0) |
| Defer multi-profile, LAN/remote failover, TOFU, proxy headers, and background uploads | Protects the four-day MVP-0 target; these are high-risk, high-effort features | Deferred beyond v0.2.0 by design (v0.4.0/v0.5.0) |
| Verify dependency matrix against official sources before Day 1 coding | The plan's pins are specific and must not be trusted blindly | Validated in Phase 1 (01-CONTEXT D-01..D-17) |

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
*Last updated 2026-12-12 at v0.2.0 milestone completion (MVP-0 shipped and archived; v0.3.0 active).*
