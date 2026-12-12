---
phase: "02"
slug: storage-session-gate-server-setup
status: verified
nyquist_compliant: true
wave_0_complete: true
created: "2026-12-06"
---

# Phase 2 — Validation Strategy

## Test Infrastructure

| Property | Value |
|---|---|
| Framework | JUnit 4, `kotlinx-coroutines-test`, and OkHttp MockWebServer 3 |
| Configuration | `app/build.gradle.kts`, `gradle/libs.versions.toml`, `.github/workflows/ci.yml` |
| Quick run | `./gradlew :app:testDebugUnitTest` |
| Full suite | `./gradlew :app:openApiGenerate :ktfmtCheckScripts :app:ktfmtCheck :app:verifyGeneratedOpenApiDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:verifyFossDependencies --no-daemon` |
| Host | JDK 17 and Android SDK 37.1 per `README.md` |
| Baseline timing | 20 seconds with a warm cache for the JVM command on the planning host |

## Sampling Rate

- After each task, run its `<automated>` command. Exercise the new behavior with specific test assertions and reuse the existing fast test task.
- After each wave, run the JVM suite. For changes to dependencies, build settings, or Android resources, include the relevant compilation, dependency, and lint checks in that wave.
- Before phase verification, run the full suite and retain its reports. Use a configured Android device for the manual checks below.
- Timebox the local unit feedback target to 90 seconds on a warm cache. The complete CI gate has a separate runtime.

## Per-Task Verification Map

| Task ID | Wave | Plan | Requirement / Decision | Threat Ref | Automated Verification Command | File / Test Status | Status |
|---------|------|------|------------------------|------------|------------------------------|--------------------|--------|
| 02-01-01 | 1 | 02-01 | `SETUP-02`, `ARCH-02`, D-10/D-11 | T-02-03, T-02-SC | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.core.storage.ProfileStoreTest" :app:verifyFossDependencies --no-daemon` | Executed in full phase suite | ✅ passed |
| 02-01-02 | 1 | 02-01 | `ARCH-02`, D-11/D-12/D-16 | T-02-01, T-02-02, T-02-03, T-02-04 | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.core.storage.CredentialStoreTest" --no-daemon` | Executed in full phase suite | ✅ passed |
| 02-01-03 | 1 | 02-01 | `SETUP-02`, `ARCH-02`, D-09/D-10/D-12/D-13/D-16/D-17 | T-02-02, T-02-03, T-02-04 | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.core.session.SessionManagerTest" --tests "io.github.mndl27.teldrive.architecture.ArchitectureImportGuardTest" :app:lintDebug :app:assembleDebug --no-daemon` | Executed in full phase suite | ✅ passed |
| 02-02-01 | 2 | 02-02 | `SETUP-01`, D-01/D-02/D-03/D-04/D-05/D-15 | T-02-05 | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.core.network.HostClassifierTest" --tests "io.github.mndl27.teldrive.core.network.ServerUrlNormalizerTest" --no-daemon` | Executed in full phase suite | ✅ passed |
| 02-02-02 | 2 | 02-02 | `ARCH-02`, `SETUP-02`, D-06/D-14/D-15/D-16/D-18 | T-02-06, T-02-07, T-02-08 | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.core.network.interceptors.*" --no-daemon` | Executed in full phase suite | ✅ passed |
| 02-02-03 | 2 | 02-02 | `SETUP-01`, `SETUP-02`, `ARCH-02`, D-07/D-08/D-14/D-18 | T-02-06, T-02-09, T-02-SC | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.data.repository.ServerHealthRepositoryTest" --tests "io.github.mndl27.teldrive.di.DefaultAppContainerTest" --tests "io.github.mndl27.teldrive.architecture.ArchitectureImportGuardTest" :app:lintDebug :app:assembleDebug --no-daemon` | Executed in full phase suite | ✅ passed |
| 02-04-01 | 2 | 02-04 | `SETUP-01`, `SETUP-02`, D-22 (`WINDOWS.md` #7) | T-02-14, T-02-SC | `./gradlew :app:lintDebug :app:assembleDebug --no-daemon` | Executed in full phase suite | ✅ passed |
| 02-04-02 | 2 | 02-04 | `SETUP-01`, `SETUP-02`, D-22 (`WINDOWS.md` #6, UI-SPEC E7) | T-02-14, T-02-SC | `./gradlew :app:lintDebug :app:assembleDebug --no-daemon` | Executed in full phase suite | ✅ passed |
| 02-03-01 | 3 | 02-03 | `SETUP-01`, D-05/D-07/D-08/D-17/D-18/D-20/D-21/D-22 (`WINDOWS.md` #5, #8; UI-SPEC E1–E3) | T-02-10, T-02-11, T-02-12 | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.feature.setup.ServerSetupViewModelTest" --no-daemon` | Executed in full phase suite | ✅ passed |
| 02-03-02 | 3 | 02-03 | `SETUP-02`, `ARCH-02`, D-16/D-19 (UI-SPEC E4–E6) | T-02-12 | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.architecture.ArchitectureImportGuardTest" --no-daemon` | Executed in full phase suite | ✅ passed |
| 02-03-03 | 3 | 02-03 | `SETUP-01`, `SETUP-02`, `ARCH-02`, D-09/D-16/D-19/D-21 (UI-SPEC E4–E6) | T-02-13, T-02-SC | `./gradlew :app:openApiGenerate :ktfmtCheckScripts :app:ktfmtCheck :app:verifyGeneratedOpenApiDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:verifyFossDependencies --no-daemon` | Executed in full phase suite | ✅ passed |

## Wave 0 Requirements

- [x] JUnit, coroutine test scheduling, and MockWebServer are available. Baseline `:app:testDebugUnitTest` completed successfully.
- [x] Add the storage and session test fixtures alongside their implementation and run the targeted JVM verification before dependent work.
- [x] Add isolated server fixtures and focused tests for URL, request, probe, and setup state behavior in the plans that create those APIs.

Plan 02-02 Task 3 also verifies that the existing Android network config stays linked from the manifest and allows dynamic LAN cleartext. The runtime tests verify the separate app-level consent gate.

## Manual-Only Verifications

| Behavior | Why manual | Test instructions |
|---|---|---|
| Android Keystore and process restart | JVM tests use an injected Tink primitive | Verify creation and recovery with device-backed keys. Kill and relaunch the app and confirm cold-launch routing from persisted state while offline. |
| Setup layout and accessibility | Requires the Android window, IME, and TalkBack | At 200% font scale in landscape, open the URL keyboard, scroll to the field and actions, and read errors and warning reasons in order. Rotate during an edit and while a warning is pending. |
| Dark launch and adaptive icon | Requires the OS splash and launcher renderer | Cold-start in light and dark mode and check the first frame. Inspect the adaptive icon in launcher masks and themed mode when supported. |
| Live server setup and edit | Requires an installed app and reachable Teldrive | Connect to a compatible LAN HTTP or remote HTTPS instance, verify the displayed saved URL and version, then try Change server, Back, and a successful edit. |

## Validation Sign-Off

- [x] Each plan task has an executable automated verification command or a named test prerequisite.
- [x] Planned tests have run and the full suite is green.
- [x] Device checks are tracked in 02-UAT.md. On-device evidence is pending.

**Automated validation** · 44 JVM tests passed, plus formatting, OpenAPI, lint, assembly, and the dependency gate. Device UAT is pending.
