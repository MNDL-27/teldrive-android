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
| 01-01-01 | 01 | 1 | TOOL-01 | T-01-01 | Pinned Gradle `9.9.1` wrapper SHA-256 + `FAIL_ON_PROJECT_REPOS` without JitPack/snapshots; zero `gms`/`firebase`/`play` on `debugRuntimeClasspath` | build + checksum | `echo "621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8  gradle/wrapper/gradle-wrapper.jar" \| sha256sum -c -` & CI `./gradlew verifyFossDependencies` | ❌ W0 | ⬜ pending |
| 01-02-01 | 02 | 1 | TOOL-01, ARCH-01 | T-01-02 | Verbatim `api/teldrive.openapi.yaml` (`2.0.14` SHA-256) generates Retrofit + `@Serializable` DTOs under `app/build/generated/openapi` without `ApiClient.kt` / `auth/**` | codegen + compile | CI `./gradlew openApiGenerate ktfmtCheck lintDebug` | ❌ W0 | ⬜ pending |
| 01-03-01 | 03 | 2 | TOOL-01 | T-01-03 | `DefaultAppContainer` configures `Json` (`ignoreUnknownKeys`, `explicitNulls=false`, `coerceInputValues`), `CookieJar.NO_COOKIES`, and debug-only header-redacting `HttpLoggingInterceptor` | unit (`MockWebServer3`) | `./gradlew :app:testDebugUnitTest --tests "*DefaultAppContainerTest"` | ❌ W0 | ⬜ pending |
| 01-03-02 | 03 | 2 | ARCH-01 | T-01-04 | `feature/` and `navigation/` never import `data.remote.generated`, and no Kotlin source imports `androidx.security.crypto` | unit (import guard) | `./gradlew :app:testDebugUnitTest --tests "*ArchitectureImportGuardTest"` | ❌ W0 | ⬜ pending |
| 01-03-03 | 03 | 2 | TOOL-01 | T-01-SC | Full CI pipeline passes on JDK 17 with `platforms;android-37.1` and uploads `app-debug.apk` | CI full suite | `.github/workflows/ci.yml` (`openApiGenerate ktfmtCheck lintDebug testDebugUnitTest assembleDebug verifyFossDependencies`) | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt` — covers `TOOL-01` (`Json` config + generated OpenAPI Retrofit/DTO serialization against `MockWebServer3`)
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/architecture/ArchitectureImportGuardTest.kt` — covers `ARCH-01` (`feature/` and `navigation/` isolation from `data.remote.generated`) and `ARCH-02` (`androidx.security.crypto` absence)
- [ ] `.github/workflows/ci.yml` — replaces `.github/workflows/android.yml` to run full verification matrix on JDK 17 + `platforms;android-37.1`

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
