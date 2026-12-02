---
phase: "01"
slug: "toolchain-openapi-contract-ci"
status: draft
nyquist_compliant: false
wave_0_complete: false
created: "2026-12-03"
---

# Phase 1 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit `4.13.2` + `kotlinx-coroutines-test` `1.11.0` + `MockWebServer3` `5.5.1` |
| **Config file** | `app/build.gradle.kts` (`testImplementation`, pure JVM — no Robolectric in Phase 1) |
| **Quick run command** | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.*"` *(executed in GitHub Actions CI via `.github/workflows/ci.yml` on this host per D-32)* |
| **Full suite command** | `./gradlew openApiGenerate ktfmtCheck lintDebug testDebugUnitTest assembleDebug verifyFossDependencies --no-daemon` |
| **Estimated runtime** | ~180 seconds (CI cold/cached runner); ~15 seconds (pure-JVM unit tests once built) |

---

## Sampling Rate

- **After every task commit:** Verify locally inspectable invariants (`sha256sum`, YAML/TOML/Kotlin syntax checks, `gh` PR push) and trigger `.github/workflows/ci.yml` on the Phase 1 PR branch (since local JDK/Android SDK are absent per D-32)
- **After every plan wave:** Full CI workflow green (`openApiGenerate`, `ktfmtCheck`, `lintDebug`, `testDebugUnitTest`, `assembleDebug`, `verifyFossDependencies`)
- **Before `/gsd-verify-work`:** Full CI suite green on PR + manual device-launch verification of CI `app-debug.apk`
- **Max feedback latency:** ~180 seconds (remote GitHub Actions CI run)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 01-01-01 | 01 | 1 | TOOL-01 | T-01-01, T-01-02 | Pinned Gradle `9.9.1` wrapper JAR (`621008afc...`) & `gradlew` (`e01b5c97...`) SHA-256 + `FAIL_ON_PROJECT_REPOS` without JitPack/snapshots | checksum + policy | `python3` wrapper SHA-256 & `settings.gradle.kts` check (`01-01` Task 1) + CI wrapper check | ✅ | ⬜ pending |
| 01-01-02 | 01 | 1 | TOOL-01 | T-01-SC | Verified MVP-0 `libs.versions.toml` pins and root `build.gradle.kts` plugins without GMS/Firebase/`security-crypto` or legacy `kotlin.android` | TOML + DSL check | `python3` `tomllib` & root `build.gradle.kts` check (`01-01` Task 2) | ✅ | ⬜ pending |
| 01-02-01 | 02 | 1 | ARCH-01, TOOL-01 | T-01-03, T-01-SC | Upstream Teldrive `2.0.14` `teldrive.openapi.yaml` fetched verbatim from commit `a7c3e59f...` with SHA-256 `bdfcb3cac...` recorded in `api/TELDRIVE_VERSION` | checksum + spec parse | `python3` YAML SHA-256 & `TELDRIVE_VERSION` check (`01-02` Task 1) | ✅ | ⬜ pending |
| 01-02-02 | 02 | 1 | TOOL-01 | T-01-04 | Debug `app_name="Teldrive Debug"` XML valid; `README.md` scrubbed of hardcoded `172.19.0.10` / `v1.8.3` / `com.tgdrive.app` prototype references | XML + content check | `python3` `ElementTree` & `README.md` check (`01-02` Task 2) | ✅ | ⬜ pending |
| 01-03-01 | 03 | 2 | TOOL-01, ARCH-01 | T-01-05, T-01-06, T-01-07, T-01-SC | `dependenciesInfo` disabled, `verifyFossDependencies` guards `debugRuntimeClasspath`, `openApiGenerate` excludes `ApiClient.kt`/`auth/**`, `AndroidManifest.xml` keeps `allowBackup="false"` & `.TeldriveApp` | build DSL + manifest XML | `python3` `app/build.gradle.kts` & `AndroidManifest.xml` check (`01-03` Task 1) + CI `./gradlew openApiGenerate ktfmtCheck lintDebug verifyFossDependencies` | ✅ | ⬜ pending |
| 01-03-02 | 03 | 2 | TOOL-01 | T-01-06 | Legacy prototype `TeldriveClient.kt`, `QrLogin.kt`, `TokenStore.kt` (`EncryptedSharedPreferences`), and `Models.kt` deleted | file deletion check | `python3` path absence check (`01-03` Task 2) | ✅ | ⬜ pending |
| 01-03-03 | 03 | 2 | TOOL-01 | T-01-06 | Remaining legacy prototype UI files (`MainActivity.kt`, `OnboardingScreen.kt`, `QrLoginScreen.kt`) deleted with zero `.kt` under `com/tgdrive/` | tree deletion check | `python3` `rglob("*.kt")` emptiness check (`01-03` Task 3) | ✅ | ⬜ pending |
| 01-04-01 | 04 | 3 | TOOL-01, ARCH-01 | T-01-08, T-01-SC | `DispatcherProvider`, `NetworkConfig` (`REDACTED_HEADERS` + `D-15` manual-adapter notes), and `AppContainer` contract created without `feature/`/`navigation/` coupling | source signature check | `python3` `DispatcherProvider`/`NetworkConfig`/`AppContainer` check (`01-04` Task 1) | ✅ | ⬜ pending |
| 01-04-02 | 04 | 3 | TOOL-01, ARCH-01 | T-01-08, T-01-09, T-01-SC | `DefaultAppContainer` enforces `CookieJar.NO_COOKIES` + `BuildConfig.DEBUG`-only `Level.HEADERS` redacting auth/cookie headers; `TeldriveApp` enables debug-only `StrictMode` | source signature check | `python3` `DefaultAppContainer`/`TeldriveApp` check (`01-04` Task 2) | ✅ | ⬜ pending |
| 01-05-01 | 05 | 3 | TOOL-01 | T-01-SC | `TeldriveTheme` supports `isSystemInDarkTheme()`, Android 12+ Dynamic Color, and cloud-blue/teal Material 3 fallback palette | source signature check | `python3` `Color.kt`/`Type.kt`/`Theme.kt` check (`01-05` Task 1) | ✅ | ⬜ pending |
| 01-05-02 | 05 | 3 | ARCH-01, TOOL-01 | T-01-10, T-01-11, T-01-SC | `AppRoute` (`@Serializable NavKey`) + `TeldriveNavHost` (`rememberNavBackStack`, `SaveableStateHolder` & `ViewModelStore` decorators) import zero `data.remote.generated` classes | source + import check | `python3` `AppRoute`/`TeldriveNavHost` & `ARCH-01` check (`01-05` Task 2) | ✅ | ⬜ pending |
| 01-05-03 | 05 | 3 | ARCH-01, TOOL-01 | T-01-10, T-01-SC | `ServerSetupScreen` + `MainActivity` (`enableEdgeToEdge()`) render shell cleanly with zero `data.remote.generated` imports | source + import check | `python3` `ServerSetupScreen`/`MainActivity` & `ARCH-01` check (`01-05` Task 3) | ✅ | ⬜ pending |
| 01-06-01 | 06 | 4 | TOOL-01, ARCH-01 | T-01-13, T-01-SC | `DefaultAppContainerTest` (`Json` + `SystemApi`/`FilesApi` via `MockWebServer3`) and `ArchitectureImportGuardTest` (`ARCH-01` `feature/`/`navigation/` boundary + `ARCH-02` `androidx.security.crypto` guard) implemented | unit (`MockWebServer3` + import guard) | `./gradlew :app:testDebugUnitTest` (plus `01-06` Task 1 `python3` check) | ❌ W0 | ⬜ pending |
| 01-06-02 | 06 | 4 | TOOL-01 | T-01-12, T-01-SC | `.github/workflows/ci.yml` replaces `android.yml` with `contents: read`, zero release publishing, wrapper SHA-256 verification, and 6-task JDK 17 Gradle gate | CI workflow policy | `python3` `ci.yml` policy & `android.yml` absence check (`01-06` Task 2) | ❌ W0 | ⬜ pending |
| 01-06-03 | 06 | 4 | TOOL-01, ARCH-01 | T-01-12, T-01-13, T-01-SC | Remote PR CI executes `openApiGenerate ktfmtCheck lintDebug testDebugUnitTest assembleDebug verifyFossDependencies` on JDK 17 + `platforms;android-37.1` and uploads `app-debug-apk` | CI full suite (`gh`) | `gh run list`/`gh run view` on `.github/workflows/ci.yml` (`01-06` Task 3) | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt` *(Plan `01-06`, Wave 4)* — covers `TOOL-01` (`Json` config + generated OpenAPI Retrofit/DTO serialization against `MockWebServer3`)
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/architecture/ArchitectureImportGuardTest.kt` *(Plan `01-06`, Wave 4)* — covers `ARCH-01` (`feature/` and `navigation/` isolation from `data.remote.generated`) and `ARCH-02` (`androidx.security.crypto` absence)
- [ ] `.github/workflows/ci.yml` *(Plan `01-06`, Wave 4)* — replaces `.github/workflows/android.yml` to run full verification matrix on JDK 17 + `platforms;android-37.1`

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| App launches on Android emulator/device to `ServerSetupScreen` via `TeldriveNavHost` + `AppContainer` | TOOL-01 (SC-3) | Local host lacks JDK, Android SDK/emulator, `adb`, and Agent Device Hub access (D-32) | 1. Download `app-debug-apk` artifact from passing `.github/workflows/ci.yml` run (`gh run download`). 2. Install `app-debug.apk` (`io.github.mndl27.teldrive.debug`) on device/emulator. 3. Verify launcher label `"Teldrive Debug"` opens to `ServerSetupScreen` showing `"Teldrive"`, `"0.2.0-debug"`, `"Target: Teldrive v2.0.14+"`, and Phase 2 notice with edge-to-edge layout. |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 180s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
