---
phase: "01"
milestone: "v0.3.0"
slug: "search-sort-filters-file-details"
status: verified
nyquist_compliant: true
wave_0_complete: true
created: "2026-12-12"
---

# Phase 01 (v0.3.0) — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4 (`4.13.2`), `kotlinx-coroutines-test` (`1.11.0`), OkHttp MockWebServer 3 (`5.5.1`), `okhttp-tls` (`5.5.1`) |
| **Execution** | GitHub Actions with JDK 17 and Android SDK 37.1, per `AGENTS.md` (no local Gradle on the remote host) |
| **Full suite command** | `./gradlew :app:openApiGenerate :ktfmtCheckScripts :app:ktfmtCheck :app:verifyGeneratedOpenApiDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:verifyFossDependencies --no-daemon` |

## Per-Task Verification Map

| Task ID | Plan | Requirement | Secure Behavior | Test Type | Automated Command | Status |
|---------|------|-------------|-----------------|-----------|-------------------|--------|
| 01-01-01 | 01 | FILES-04 | Modern search/sort/order/category params reach `GET /v1/files` correctly; empty query keeps the Phase 4 request shape | unit (`MockWebServer`) | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.data.repository.ModernFileRepositoryTest" --no-daemon` | ✅ green |
| 01-01-02 | 01 | FILES-04 | Legacy `operation=find` + `parentId=nil` root + category union; empty query keeps `operation=list` + root `path=/` | unit (`MockWebServer`) | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.data.repository.LegacyFileRepositoryTest" --no-daemon` | ✅ green |
| 01-01-03 | 01 | SETTINGS-01 | `SettingsStore` theme-mode/dynamic-color round-trip; defaults match Phase 4 behavior | unit | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.core.storage.SettingsStoreTest" --no-daemon` | ✅ green |
| 01-02-01 | 02 | FILES-04, FILES-06 | VM `FolderQuery` debounce/replace/generation-drop, pagination carries query, clear-records resets completion state; screen search/sort/chips/details render | unit + compile/lint/format | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.feature.files.FilesViewModelTest" :app:ktfmtCheck :app:lintDebug --no-daemon` | ✅ green |
| 01-03-01 | 03 | SETTINGS-01 | Settings route/theme wiring/back behavior; sign-out/reset generation discipline; nav policy tests | unit / compile / lint | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.navigation.TeldriveNavHostPolicyTest" --tests "io.github.mndl27.teldrive.feature.settings.SettingsViewModelTest" :app:lintDebug --no-daemon` | ✅ green |
| 01-03-02 | 03 | FILES-04, FILES-06, SETTINGS-01 | Full gate green on phase head; `01-VERIFICATION.md` evidence recorded from that run | full CI gate | full suite command above | ✅ green |
| 01-03-03 | 03 | FILES-04, FILES-06, SETTINGS-01 | Device checklist executed or deferred-with-reason per Phase 3/4 precedent | manual (device) | signed prerelease + `01-UAT.md` steps | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

## Wave 0 Requirements

- [x] Extend `ModernFileRepositoryTest` and `LegacyFileRepositoryTest` with query-param assertions (incl. `parentId=nil` root find and empty-query invariance)
- [x] `app/src/test/kotlin/io/github/mndl27/teldrive/core/storage/SettingsStoreTest.kt`
- [x] Extend `FilesViewModelTest` for `FolderQuery` state machine + clear-records
- [x] `SettingsViewModelTest` (sign-out/reset/theme actions) and nav policy update

## Manual-Only Verifications

| Behavior | Requirement | Test Instructions |
|----------|-------------|-------------------|
| Search narrows a folder live; sort changes order; chips filter correctly on the 1.8.3 server | FILES-04 | `01-UAT.md` tests 1–3 |
| Details sheet shows correct metadata; Settings shows real values; clear-records resets markers without deleting files; sign-out/change-server from Settings | FILES-06, SETTINGS-01 | `01-UAT.md` tests 4–5 |
| Theme preference persists across restart; rotation/theme change during browse keeps state | SETTINGS-01 | `01-UAT.md` test 6 |
| Modern-server behavior (all of the above) | FILES-04/06, SETTINGS-01 | Deferred unless a 2.0.14+ server is available (recorded, not passed) |

Measured evidence: run 49027864290 (branch) and 49028567743 (main), **154 tests, 0 failures/skips**; lint 0 errors, 9 warnings. Signed prerelease **0.2.0.100-debug** published by run 49029002412.
