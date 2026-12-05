# Phase 1: Toolchain, OpenAPI Contract & CI - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-12-03
**Phase:** 01-toolchain-openapi-contract-ci
**Areas discussed:** App Identity & Package Namespace, Prototype Transition & Nav3 Launch Shell, OpenAPI Spec Sourcing & Codegen Boundary, CI Workflow & Release Triggers, Local Dev Environment & JDK/SDK Setup, Dependency Verification & Fallback Policy, Base Network, Logging & Serialization Defaults, Emulator Launch & Verification Scope, OpenAPI Endpoint Coverage Audit & Manual Boundary, CI Branch, PR & Merge Workflow, TeldriveTheme Fallback Palette & Debug StrictMode

---

## App Identity & Package Namespace

| Option | Description | Selected |
|--------|-------------|----------|
| `io.github.mndl27.teldrive` | Drop hyphen from MNDL-27, matches implementation plan & F-Droid convention | ✓ |
| `io.github.mndl_27.teldrive` | Keep underscore matching MNDL-27 handle closely | |
| Keep `com.tgdrive.app` | Preserve current prototype install identity | |
| You decide | Let Claude pick F-Droid-friendly ID | |

- **Namespace & package move:** Move Gradle `namespace` and Kotlin/OpenAPI package root to `io.github.mndl27.teldrive` in Phase 1 (vs `applicationId` only). Selected: Move immediately ✓.
- **Debug install coexistence:** Add `applicationIdSuffix = ".debug"` on `debug` buildType + `"Teldrive Debug"` via `src/debug/res/values/strings.xml` + `versionName = "0.2.0"` / `versionNameSuffix = "-debug"` (preserving `-PversionCode` and `-PversionName`).
- **SDK targets:** Keep `minSdk = 26` (API 26–28 downloads supported in Phase 4) and `targetSdk = 36` initially (deferring Android 17 `ACCESS_LOCAL_NETWORK` gating).
- **Package layout:** Root `TeldriveApp` + `MainActivity` in `io.github.mndl27.teldrive`, with `core/`, `data/`, `di/`, `feature/`, and `navigation/` subpackages.
- **Manifest & BuildConfig:** Keep `cleartextTrafficPermitted="true"` in `network_security_config.xml`, enable `buildFeatures.buildConfig = true`, disable `dependenciesInfo`, keep `allowBackup="false"` + existing icon, and drop `configChanges="orientation|screenSize|keyboardHidden"` on `MainActivity`.

---

## Prototype Transition & Nav3 Launch Shell

| Option | Description | Selected |
|--------|-------------|----------|
| Remove all 7 prototype files & `security-crypto` | Clean greenfield baseline for `ktfmtCheck` and `lintDebug` | ✓ |
| Replace only `MainActivity.kt` | Leave unused prototype files until Phases 2–4 | |
| You decide | Cleanest transition | |

- **Setup screen shell:** Minimal placeholder `ServerSetupScreen` (Material 3 surface, Teldrive title, `BuildConfig.VERSION_NAME`, target `v2.0.14+`, Phase 2 notice) + `TeldriveTheme` (`isSystemInDarkTheme()`, dynamic color) + `enableEdgeToEdge()` + Compose preview tooling (`ui-tooling-preview` / `ui-tooling`).
- **UI-SPEC:** Skip `01-UI-SPEC.md` for Phase 1 (`--skip-ui`); generate `UI-SPEC.md` starting in Phase 2.
- **`AppContainer` & Navigation 3:** `AppContainer` interface + `DefaultAppContainer(context)` on `TeldriveApp.container` (no `CompositionLocal`), exposing `Json`, base `OkHttpClient`, `DispatcherProvider`, and Retrofit/OpenAPI factory; sealed `@Serializable AppRoute : NavKey` (`Setup`, `Login`, `Files`) with `rememberNavBackStack` + `NavDisplay` and `SaveableStateHolder` + `ViewModelStore` `NavEntryDecorator`s (if verified in Lifecycle 2.10.x).
- **Tests & Docs:** Pure JVM smoke unit tests (`JUnit 4`, `kotlinx-coroutines-test`, `MockWebServer`, plus `ARCH-01`/`ARCH-02` import guard test); rewrite `README.md` completely in Phase 1.

---

## OpenAPI Spec Sourcing & Codegen Boundary

- **Spec handling:** Keep `api/teldrive.openapi.yaml` verbatim from upstream `v2.0.14`; fix generator quirks via Gradle options/`typeMappings` first.
- **Gradle wiring:** Generate into gitignored `app/build/generated/openapi` under `io.github.mndl27.teldrive.data.remote.generated`, auto-wired before Kotlin compilation and excluded from `ktfmtCheck`.
- **Codegen options:** `dateLibrary = "string"` (mapped in `data/mapper/`), skip generated tests/docs/Gradle wrappers, instantiate Retrofit interfaces directly via `Retrofit.create(...)` (bypassing generated `ApiClient` auth wrappers).

---

## CI Workflow & Release Triggers

- **Workflow file:** Replace `.github/workflows/android.yml` with `.github/workflows/ci.yml` (remove auto-release on every push).
- **Formatting & Lint:** `ktfmt` `kotlinLangStyle()` (4-space); Android Lint `abortOnError = true`, `warningsAsErrors = false`, suppressing `GradleDependency` and `NewerVersionAvailable`.
- **Triggers & Artifacts:** `push` (`main` only), `pull_request` (`main`), `workflow_dispatch`; `cancel-in-progress` concurrency; upload `app-debug.apk` + test/lint reports.

---

## Local Dev Environment & JDK/SDK Setup

- **Host environment:** No local JDK or Android SDK is installed on this Linux machine; rely on GitHub Actions CI (`ci.yml`) via feature/PR branch verified via `gh` CLI.
- **JDK policy:** Use JDK 17 in CI if verified AGP 9 / Gradle 9 pins support it; upgrade CI runner JDK to 21 only if required while keeping `jvmToolchain(17)`.
- **Gradle & Wrapper:** `org.gradle.caching=true`, `org.gradle.parallel=true`, `-Xmx3072m`/`-Xmx4096m`, conditional configuration cache; strictly `google()` + `mavenCentral()` (`gradlePluginPortal()` for plugins only); `-bin.zip` wrapper with pinned `distributionSha256Sum` and verified official Gradle `9.x` `gradle-wrapper.jar`.

---

## Dependency Verification & Fallback Policy

- **Resolution rule:** Prefer verified stable implementation-plan pins first; fall back to closest mutually compatible stable release on verification failure or conflict.
- **Catalog scope:** Populate `gradle/libs.versions.toml` with the full verified MVP-0 matrix upfront, documenting pins/fallbacks in TOML comments and `01-RESEARCH.md`.
- **`compileSdk` check:** Verify both Maven/AGP DSL and CI `sdkmanager` availability; fall back from `37.1` to latest CI-installable `compileSdk` + compatible Compose BOM if needed.
- **FOSS check:** Automated dependency/CI check confirming zero `com.google.android.gms` / `com.google.firebase` / Play Services artifacts.

---

## Base Network, Logging & Serialization Defaults

- **Logging:** Debug-only `HttpLoggingInterceptor` at `Level.HEADERS` redacting `Authorization`, `X-Api-Key`, `Cookie`, `Set-Cookie`.
- **Serialization & HTTP:** `Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true }`; placeholder `https://placeholder.invalid/` + `createRetrofit(baseUrl)`; 15s connect / 30s read-write timeouts; `TeldriveAndroid/<versionName>` `User-Agent`; `CookieJar.NO_COOKIES`; `followRedirects(true)` + `followSslRedirects(true)` (with `X-Api-Key` cross-host guard deferred to Phase 2 `AuthInterceptor`); `DispatcherProvider` on `AppContainer`; keep `core/network/` minimal until Phase 2.

---

## Emulator Launch & Verification Scope

- **Launch verification:** Verify via CI `app-debug.apk` + pure-JVM unit tests (no Robolectric in Phase 1) and manual device-launch human-verify checkpoint with the CI APK artifact.
- **Build scope:** `isMinifyEnabled = false` on both debug and release in Phase 1; CI runs `openApiGenerate`, `ktfmtCheck`, `lintDebug`, `testDebugUnitTest`, `assembleDebug`, and FOSS dependency check (no `assembleRelease`).

---

## OpenAPI Endpoint Coverage Audit & Manual Boundary

- **`api/TELDRIVE_VERSION`:** Machine-parseable `key=value` lines (`VERSION=`, `COMMIT=`, `SOURCE_URL=`, `SHA256=`).
- **Endpoint audit:** Audit `v2.0.14` OpenAPI spec coverage during Phase 1 research; keep `teldrive.openapi.yaml` verbatim and route any uncovered endpoints through manual adapters in `data/` or `core/network/manual/`.
- **Validation:** `validateSpec = true` default; fall back to `validateSpec = false` only on non-fatal upstream schema warnings.

---

## CI Branch, PR & Merge Workflow

- **PR flow:** Branch from local `main` (carrying `.planning/` + Phase 1 commits), open ready PR against `origin/main` (`ci.yml` push scoped to `main` only to avoid duplicate runs), watch CI pass via `gh`, ask user before regular merge + deleting remote feature branch.

---

## TeldriveTheme Fallback Palette & Debug StrictMode

- **Theme & placement:** `TeldriveTheme` in `core/ui/theme/` with cloud-blue/teal Material 3 light/dark fallback palette following `isSystemInDarkTheme()` + transparent edge-to-edge bars; `ServerSetupScreen` in `feature/setup/`.
- **Debug safety:** Enable `StrictMode` (`penaltyLog()` for ThreadPolicy + leaked-closable VmPolicy) in `BuildConfig.DEBUG` inside `TeldriveApp.onCreate()`.

---

## Claude's Discretion

- Seed hex values for the cloud-blue/teal Material 3 fallback palette
- Exact helper/test class layout inside `core/` and `app/src/test/`
- Exact Gradle Kotlin DSL wiring for `openApiGenerate` and FOSS classpath verification

## Deferred Ideas

- Android 17 `ACCESS_LOCAL_NETWORK` permission revisit (`targetSdk > 36`)
- Cross-host `X-Api-Key` redirect guard in Phase 2 `AuthInterceptor`
- API 26–28 download storage fallback in Phase 4
- Phase 2–4 `UI-SPEC.md` design contracts
- Robolectric/instrumented UI tests & signed R8 release workflow (`v1.0.0`)
