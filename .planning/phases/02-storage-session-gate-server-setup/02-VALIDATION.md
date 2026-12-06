---
phase: "02"
slug: storage-session-gate-server-setup
status: draft
nyquist_compliant: false
wave_0_complete: false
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

Complete the task IDs, wave numbers, and exact selectors when the plans are drafted. The automated checks below are planned and pending.

| Behavior | Requirement or decision | Verification |
|---|---|---|
| Profile reload and corruption recovery | `SETUP-02`, D-09/D-10/D-13 | Temp-directory DataStore round trip, malformed and empty-file recovery, orphan removal, and offline state derivation |
| Credential encryption, reset, and backup | `ARCH-02`, D-11/D-12 | Tink AEAD round trips, wrong-key and tamper recovery, Keystore failure injection, XML checks, and the existing deprecated crypto source guard |
| Canonical URL and cleartext policy | `SETUP-01`, D-01–D-06 | Table-driven normalization and host-policy assertions including invalid components, IP boundaries, ports, subpaths, and denied remote HTTP |
| Active-server API requests and 401 lifecycle | D-14–D-18 | MockWebServer request-target and header assertions, denied redirects, and stale or concurrent credential/profile transition tests |
| Health and version evaluation | `SETUP-01`, D-07/D-08/D-18 | MockWebServer responses for the health DTO, compatibility boundaries, warning cases, failure mapping, and redirect candidates |
| Setup interaction and session routing | `SETUP-01`, `SETUP-02`, D-19–D-21 | Coroutine tests for consent ordering, edit/cancel and stale results, persisted routing, and navigation decisions |
| Launcher and startup resources | D-22 | Resource checks, lint, and debug APK assembly followed by the device checks below |

## Wave 0 Requirements

- [x] JUnit, coroutine test scheduling, and MockWebServer are available. Baseline `:app:testDebugUnitTest` completed successfully.
- [ ] Add the storage and session test fixtures alongside their implementation and run the targeted JVM verification before dependent work.
- [ ] Add isolated server fixtures and focused tests for URL, request, probe, and setup state behavior in the plans that create those APIs.

## Manual-Only Verifications

| Behavior | Why manual | Test instructions |
|---|---|---|
| Android Keystore and process restart | JVM tests use an injected Tink primitive | Verify creation and recovery with device-backed keys. Kill and relaunch the app and confirm cold-launch routing from persisted state while offline. |
| Setup layout and accessibility | Requires the Android window, IME, and TalkBack | At 200% font scale in landscape, open the URL keyboard, scroll to the field and actions, and read errors and warning reasons in order. Rotate during an edit and while a warning is pending. |
| Dark launch and adaptive icon | Requires the OS splash and launcher renderer | Cold-start in light and dark mode and check the first frame. Inspect the adaptive icon in launcher masks and themed mode when supported. |
| Live server setup and edit | Requires an installed app and reachable Teldrive | Connect to a compatible LAN HTTP or remote HTTPS instance, verify the displayed saved URL and version, then try Change server, Back, and a successful edit. |

## Validation Sign-Off

- [ ] Each plan task has an executable automated verification command or a named test prerequisite.
- [ ] Planned tests have run and the full suite is green.
- [ ] Remaining device evidence is recorded during phase verification.

**Approval** · Pending execution evidence.
