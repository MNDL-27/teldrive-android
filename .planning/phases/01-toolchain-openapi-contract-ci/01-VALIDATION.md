---
phase: "01"
slug: "toolchain-openapi-contract-ci"
status: validated
nyquist_compliant: true
wave_0_complete: true
created: "2026-12-03"
validated_at: "2026-12-04"
---

# Phase 1 — Validation Strategy

Run local source and provenance checks after each task. GitHub Actions supplies JDK 17 and Android SDK 37.1 for the Android build. The command in each plan defines its failing condition.

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4 (Android JVM unit tests) + Gradle verification tasks (`:app:verifyTeldriveOpenApi`, `:app:verifyGeneratedOpenApiDebug`, `:app:verifyFossDependencies`) + ktfmt |
| **Config file** | `app/build.gradle.kts` (test options, verification tasks), root `build.gradle.kts` (ktfmt), `.github/workflows/ci.yml` (the gate itself) |
| **Quick run command** | `./gradlew :app:testDebugUnitTest` |
| **Full suite command** | `./gradlew :app:openApiGenerate :ktfmtCheckScripts :app:ktfmtCheck :app:verifyGeneratedOpenApiDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:verifyFossDependencies --no-daemon` |
| **Estimated runtime** | ~14 min cold on the local JDK 17 + SDK 37.1 host; ~6 min on a GitHub runner |

## Sampling Rate

| Wave | Check | Evidence |
|------|-------|----------|
| 1 | Verify the Gradle wrapper, TOML catalog, repository policy, OpenAPI digest and provenance, and debug label. | Local checks in Plans 01-01 and 01-02. |
| 2 | Compile the generated client in a clean checkout using `:app:verifyGeneratedOpenApiDebug`. This task reaches codegen through `compileDebugKotlin` and checks generated class files. Run root and app formatting in the same job. | Plan 01-03 opens the draft PR and records the first green `ci.yml` run for its exact head. |
| 3 | Run the same CI gate once both UI and application-container plans land. | Plan 01-06 Task 1 pushes the Wave 3 head and records the green app compile before adding the final gate. |
| 4 | Run the complete suite after adding the tests and extending the workflow. Verify `app-debug-apk` and `build-reports` on the successful run for the exact PR head. | Plan 01-06 Tasks 2 and 3. |

The full repository command runs on a configured JDK 17 and Android SDK host:

```sh
./gradlew :app:openApiGenerate :ktfmtCheckScripts :app:ktfmtCheck :app:verifyGeneratedOpenApiDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:verifyFossDependencies --no-daemon
```

## Per-Task Verification Map

| Task | Requirement | Verification | Status |
|------|-------------|--------------|--------|
| 01-01-01 | TOOL-01 | Version-matched wrapper scripts and digests, flags, and repository policy | ✅ green |
| 01-01-02 | TOOL-01 | Catalog aliases and pins, and root ktfmt application | ✅ green |
| 01-02-01 | TOOL-01, ARCH-01 | Exact Teldrive version, commit, source URL, and YAML digest | ✅ green |
| 01-02-02 | TOOL-01 | Debug label resource and README toolchain, endpoint and command references | ✅ green |
| 01-03-01 | TOOL-01, ARCH-01 | Gradle and manifest configuration, generation integrity and output wiring | ✅ green |
| 01-03-02 | ARCH-01 | Seven prototype sources removed | ✅ green |
| 01-03-03 | TOOL-01 | PR-only compile workflow, read-only token permissions and wrapper checks | ✅ green |
| 01-03-04 | TOOL-01, ARCH-01 | Exact draft PR head has a green compile job and emitted generated class files | ✅ green |
| 01-04-01 | ARCH-01 | Dispatcher, base client defaults, and container interface | ✅ green |
| 01-04-02 | TOOL-01, ARCH-01 | Application initialization and debug policy, followed by Wave 3 CI | ✅ green |
| 01-05-01 | TOOL-01 | Theme structure, followed by Wave 3 CI | ✅ green |
| 01-05-02 | TOOL-01, ARCH-01 | Navigation structure and import boundary | ✅ green |
| 01-05-03 | TOOL-01, ARCH-01 | Debug setup title and thin Activity, followed by Wave 3 CI | ✅ green |
| 01-06-01 | TOOL-01, ARCH-01 | Wave 3 exact-head compile, JVM contract tests and generated-code isolation | ✅ green |
| 01-06-02 | TOOL-01 | Final workflow and artifact policies | ✅ green |
| 01-06-03 | TOOL-01, ARCH-01 | Exact PR head, run status, and both artifacts via the Actions API | ✅ green |

*Status vocabulary: ✅ green · ❌ red · ⚠️ flaky · ⬜ pending*

### Evidence per task

| Task | Evidence that closed the row |
|------|------------------------------|
| 01-01-01 | Wrapper JAR `621008af…`, `gradlew` `e01b5c97…` (mode `0755`) and `distributionSha256Sum=d8a18a7a…` for `gradle-9.9.1-bin.zip`, each checked against the upstream source and the official `services.gradle.org` checksum endpoint. `gradle.properties` pins `-Xmx4096m`, caching and parallelism; `settings.gradle.kts` keeps `RepositoriesMode.FAIL_ON_PROJECT_REPOS` with `google()` + `mavenCentral()` only. |
| 01-01-02 | `gradle/libs.versions.toml`: 19 pins, 30 library aliases, 5 plugin aliases, **45/45 coordinates live-verified HTTP 200** on 2026-12-04, zero Play Services / Firebase / deprecated-crypto coordinates. Root `build.gradle.kts` applies ktfmt with `kotlinLangStyle()`, so `:ktfmtCheckScripts` covers both root build scripts. |
| 01-02-01 | `api/teldrive.openapi.yaml` is byte-identical to upstream commit `a7c3e59f…` — 232,736 bytes, SHA-256 `bdfcb3c…` — confirmed with `cmp`. `api/TELDRIVE_VERSION` carries exactly four provenance fields (`VERSION`, `COMMIT`, `SOURCE_URL`, `SHA256`). The digest is re-asserted on every build by `:app:verifyTeldriveOpenApi`, which gates `:app:openApiGenerate`. |
| 01-02-02 | `app/src/debug/res/values/strings.xml` sets `app_name = "Teldrive Debug"`; the release resource is untouched. The rewritten `README.md` drops every stale prototype reference (`v1.8.3`, `172.19.0.10:8080`, `com.tgdrive.app`, `EncryptedSharedPreferences`). |
| 01-03-01 | `app/build.gradle.kts` pins `io.github.mndl27.teldrive`, compileSdk 37.1, minSdk 26, targetSdk 36, `applicationIdSuffix = ".debug"`, `isMinifyEnabled = false`. Generation emitted **151** Kotlin files (17 APIs, 119 models) and **406** generated class files; `:app:verifyGeneratedOpenApiDebug` asserts `SystemApi.class`, `FilesApi.class`, `HealthStatus.class` and prints `OPENAPI_KOTLIN_COMPILED`. |
| 01-03-02 | All seven `com/tgdrive/app` sources are `git rm`-ed and absent from the tree. `ArchitectureImportGuardTest.handwrittenSourcesOutsideDataNeverReferenceGeneratedTypes` fails closed on any generated-type reference outside `data/`. |
| 01-03-03 | `.github/workflows/ci.yml` runs on `pull_request` with `contents: read`, `persist-credentials: false`, an exact-head checkout, the `ci-${{ github.ref }}` concurrency group, and the wrapper distribution + JAR digest checks. |
| 01-03-04 | CI run `47253548399` completed successfully on the exact tested head `9864d6aa…` with `OPENAPI_KOTLIN_COMPILED` in the log. |
| 01-04-01 | `DispatcherProvider`, `NetworkConfig` and `AppContainer` exist with the D-15 / D-22 contracts recorded as executable KDoc. `DefaultAppContainerTest` exercises the shipping `Json`, the real OkHttp client and the real generated Retrofit interfaces. |
| 01-04-02 | `TeldriveApp.onCreate()` installs the debug-only StrictMode policies and assigns `container = DefaultAppContainer()` before the Activity starts. CI run `47287053434` on head `fb5f39fa…` is green. |
| 01-05-01 | `TeldriveTheme` + `Color.kt` (cloud-blue `#006494` / teal `#006A6A` light, `#8BCEFF` / `#4CDADA` dark) + `Type.kt`. `:app:lintDebug` reports **0 errors**. |
| 01-05-02 | `AppRoute` is a closed `@Serializable` sealed `NavKey` hierarchy; `TeldriveNavHost` installs the saveable-state and ViewModelStore entry decorators. The import boundary is enforced by `ArchitectureImportGuardTest`. |
| 01-05-03 | `ServerSetupScreen` renders the app title through `stringResource(R.string.app_name)` (the debug overlay makes it read `Teldrive Debug`), `Version ${BuildConfig.VERSION_NAME}`, `Target: Teldrive v2.0.14+` and the Phase 2 notice. `MainActivity` is a thin `ComponentActivity`; the `MissingClass` lint finding from Plan 01-04 is closed. |
| 01-06-01 | CI run `47287053434` on head `fb5f39fa…` is green, and the 11 pure-JVM tests are green locally (`11 tests, 0 failures, 0 skipped`). The architecture guard was validated non-vacuously by a temporary breaking import that was then removed. |
| 01-06-02 | `ci.yml` runs the complete Phase 1 gate and uploads `app-debug-apk` (`if-no-files-found: error`) plus `build-reports` (`if: always()`). |
| 01-06-03 | CI run `47312942390` succeeded on the exact tested head `7e755df3…`; both artifacts were verified by download — the APK is a valid `io.github.mndl27.teldrive.debug` package labelled **Teldrive Debug**, version `0.2.0-debug`, `targetSdkVersion 36`; the reports carry `0 errors` and both test classes. PR #1 is open and marked ready for review. |

## Wave 0 Requirements

- [x] Initial CI workflow and compiled generated-class check in Plan 01-03.
- [x] Pure-JVM container tests in Plan 01-06 covering Json, generated Retrofit DTO decoding, User-Agent, two-request cookie behavior, and debug redaction.
- [x] Source guard in Plan 01-06 covering all handwritten production Kotlin and Java outside `data/` and deprecated crypto in the app source tree.

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| On-device launch of the setup shell | TOOL-01 | No Android device or emulator is reachable from the build host (project constraint D-32); the APK is verified as a valid package and its resources are asserted, but the rendered screen cannot be observed. | Download `app-debug-apk` using the verified run ID `47312942390`, `adb install -r app-debug.apk`, open **Teldrive Debug**, and confirm the setup screen shows `Teldrive Debug`, `0.2.0-debug`, `Target: Teldrive v2.0.14+` and the Phase 2 notice. Then check edge-to-edge layout against the status and navigation bars, rotation restoration, and system Back at the root. Merge approval remains with the user. |

## Device Verification

Download `app-debug-apk` using the verified run ID, install the APK, and open Teldrive Debug. Confirm the setup screen shows `Teldrive Debug`, `0.2.0-debug`, the Teldrive 2.0.14+ target, and the Phase 2 notice. Check edge-to-edge layout, rotation restoration, and system Back at the root. This is the manual device checkpoint for TOOL-01. Merge approval remains with the user.

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 900s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-12-04 — 16/16 tasks green, 0 gaps, 1 manual-only (device launch).

## Validation Audit 2026-12-04

| Metric | Count |
|---|---|
| Tasks audited | 16 |
| Gaps found | 0 |
| Resolved | 0 |
| Escalated | 0 |
| Manual-only | 1 |
