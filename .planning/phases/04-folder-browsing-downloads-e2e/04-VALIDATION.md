---
phase: "04"
slug: "folder-browsing-downloads-e2e"
status: verified
nyquist_compliant: true
wave_0_complete: true
created: "2026-12-12"
---

# Phase 04 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4 (`4.13.2`), `kotlinx-coroutines-test` (`1.11.0`), OkHttp MockWebServer 3 (`5.5.1`), `okhttp-tls` (`5.5.1`) |
| **Config file** | `app/build.gradle.kts`, `gradle/libs.versions.toml`, `.github/workflows/ci.yml` |
| **Execution** | GitHub Actions with JDK 17 and Android SDK 37.1, per `AGENTS.md` (no local Gradle on the remote host) |
| **Full suite command** | `./gradlew :app:openApiGenerate :ktfmtCheckScripts :app:ktfmtCheck :app:verifyGeneratedOpenApiDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:verifyFossDependencies --no-daemon` |
| **Measured runtime** | 3m8s for the CI job in run 48876749652 (123 tests, 0 failures, 0 skips; lint 0 errors, 9 warnings) |

---

## Sampling Rate

Branch pushes run the full CI gate. The commands in the task map identify the matching checks. **After each wave, run the plan's verification commands; after 04-04, update this file's statuses from CI evidence.**

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 04-01-01 | 01 | 1 | `FILES-01`, `FILES-02`, `ARCH-03` | T-04-01 | Modern `GET /v1/files` cursor pagination (`scope=folder`, `parentId`, `limit=100`) maps generated DTOs to immutable domain models inside `data/` only (`ARCH-01` guard) | unit (`MockWebServer`) | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.data.repository.ModernFileRepositoryTest" --tests "io.github.mndl27.teldrive.architecture.ArchitectureImportGuardTest" --no-daemon` | Present | ✅ green |
| 04-01-02 | 01 | 1 | `LEGACY-03`, `FILES-01` | T-04-02 | Legacy page listing (`operation=list`, root `path=/`, nested `parentId`, `meta.totalPages` has-more) with cookie auth via existing interceptor; unsafe names never reach the download path unsanitized | unit (`MockWebServer`) | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.data.repository.LegacyFileRepositoryTest" --no-daemon` | Present | ✅ green |
| 04-01-03 | 01 | 1 | `ARCH-03`, `SESSION-01` | T-04-01 | `AppContainer` exposes both file repositories; family selection by `ServerProfile.family`; `401` responses surface as auth failures (interceptor owns refresh/re-auth) without leaking credentials into logs (`REDACTED_HEADERS`) | unit (`MockWebServer`) | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.data.repository.ModernFileRepositoryTest" --tests "io.github.mndl27.teldrive.data.repository.LegacyFileRepositoryTest" --tests "io.github.mndl27.teldrive.di.DefaultAppContainerTest" --no-daemon` | Present | ✅ green |
| 04-02-01 | 02 | 2 | `FILES-03`, `LEGACY-03` | T-04-06 | `StreamDownloader` chunked copy with progress, deterministic close, partial cleanup on error/cancel; never whole-file buffering | unit (`MockWebServer` + fake writer) | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.data.download.StreamDownloaderTest" --no-daemon` | Present | ✅ green |
| 04-02-02 | 02 | 2 | `FILES-03` | T-04-04 / T-04-05 | MediaStore `IS_PENDING` lifecycle (API 29+), API 26–28 public-Downloads writer behind `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion=28`), filename sanitization/de-dup, `FileProvider` `exported=false` limited to `Download/` | unit (pure logic) / lint / compile | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.core.storage.DownloadFileNamesTest" :app:lintDebug :app:compileDebugKotlin --no-daemon` | Present | ✅ green |
| 04-03-01 | 03 | 3 | `FILES-01`, `FILES-02`, `SESSION-01` | T-04-07 / T-04-08 | `FilesViewModel` breadcrumb stack, load-more dedupe by id, pull-refresh reset, single-download state, retained verify/sign-out/reset semantics incl. mid-download cancellation | unit (`MockWebServer`) | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.feature.files.FilesViewModelTest" --no-daemon` | Present | ✅ green |
| 04-03-02 | 03 | 3 | `FILES-01`, `FILES-02`, `FILES-03` | T-04-07 | `FilesScreen` per `04-UI-SPEC.md` (breadcrumbs, lazy list, pull-refresh, load-more footer, download progress/open/share intents, retained dialogs), placeholders deleted, NavHost wiring | format / lint / compile / unit | `./gradlew :app:ktfmtCheck :app:lintDebug :app:testDebugUnitTest --no-daemon` | Present | ✅ green |
| 04-04-01 | 04 | 4 | `FILES-01`–`FILES-03`, `LEGACY-03`, `SESSION-01`, `ARCH-03` | T-04-01–T-04-10 | Full gate green (OpenAPI gen/verify, ktfmt, lint, FOSS, all JVM tests, assembleDebug) with statuses recorded in this file | full CI gate | `./gradlew :app:openApiGenerate :ktfmtCheckScripts :app:ktfmtCheck :app:verifyGeneratedOpenApiDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:verifyFossDependencies --no-daemon` | Present | ✅ green |
| 04-04-02 | 04 | 4 | `FILES-01`–`FILES-03`, `LEGACY-03`, `SESSION-01` | — | Device E2E checklist executed or explicitly deferred-with-reason per `D-12` (never recorded as passed without a device run) | manual (device) | signed prerelease install + `04-UAT.md` steps | ⬜ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `app/src/test/kotlin/io/github/mndl27/teldrive/data/repository/ModernFileRepositoryTest.kt` — covers `FILES-01`, `FILES-02`, `ARCH-03` (cursor pages, mapping incl. `propertySize`, no duplicates across pages, `401`/`404` mapping)
- [x] `app/src/test/kotlin/io/github/mndl27/teldrive/data/repository/LegacyFileRepositoryTest.kt` — covers `LEGACY-03` (root `path=/`, nested `parentId`, `meta` has-more, cookie header present, stream download bytes)
- [x] `app/src/test/kotlin/io/github/mndl27/teldrive/data/download/StreamDownloaderTest.kt` — covers `FILES-03`/`LEGACY-03` engine (progress values, cancel/error partial cleanup, writer close/commit ordering)
- [x] `app/src/test/kotlin/io/github/mndl27/teldrive/core/storage/DownloadFileNamesTest.kt` — covers `FILES-03` filename sanitization/de-dup pure logic
- [x] `app/src/test/kotlin/io/github/mndl27/teldrive/feature/files/FilesViewModelTest.kt` — covers `FILES-01`/`FILES-02`/`SESSION-01` (breadcrumb push/pop, dedupe append, refresh reset, retained session controls migrated from `FilesPlaceholderViewModelTest`, download state)

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Fresh install → setup → sign-in (phone code / QR / key) → nested browse → back → multi-page load → download → open/share | `FILES-01`–`FILES-03`, `SESSION-01` | No device/emulator on the remote host (`AGENTS.md`); intents + MediaStore need a device | `04-UAT.md` test 1 steps on the signed prerelease |
| Same flow against Teldrive 1.8.3 incl. first-entry/page-offset check and streamed download | `LEGACY-03` | Live legacy server behavior (offset quirk) cannot be proven by MockWebServer fixtures alone | `04-UAT.md` test 2 steps |
| Kill/relaunch persistence, revoked-session → Login, sign-out keeps profile, change-server resets | `SESSION-01` | Process lifecycle + server revocation are device/server interactions | `04-UAT.md` test 1 remainder |
| API 26–28 fallback download (permission prompt, file in Downloads, open/share via FileProvider) | `FILES-03` | No API 26–28 device guaranteed; code path is compile/lint/unit-verified only | `04-UAT.md` test 3; record as deferred-with-reason if no such device (never as passed) |
| Rotation / 200% font / dark-light list legibility during browse+download | `FILES-01`, `FILES-03` | Visual/lifecycle check | `04-UAT.md` test 4 |

---

## Validation Sign-Off

- [x] All task checks are represented in the CI gate.
- [x] The required test files exist and run in the JVM suite.
- [x] The passing run completed 123 tests with zero failures and skips (run 48876749652; task 04-04-02 device checks remain in `04-UAT.md`).

**Automated verification passed.** [Device acceptance checklist](04-UAT.md)
