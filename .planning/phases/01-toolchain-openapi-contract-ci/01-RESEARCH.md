# Phase 1: Toolchain, OpenAPI Contract & CI - Research

**Researched:** 2026-12-03
**Domain:** Android Gradle / Kotlin Toolchain, OpenAPI Codegen (`jvm-retrofit2` + `kotlinx.serialization`), Jetpack Navigation 3, GitHub Actions CI
**Confidence:** HIGH (all dependency pins, AAR metadata, plugin sources, SDK manifests, and upstream Teldrive `2.0.14` OpenAPI/Go sources verified live; local execution unverified due to absent local JDK/Android SDK per D-32)

## User Constraints

> Copied verbatim from `.planning/phases/01-toolchain-openapi-contract-ci/01-CONTEXT.md`.

### Implementation Decisions

#### App Identity, SDK Targets & Manifest
- **D-01:** Lock permanent `applicationId = "io.github.mndl27.teldrive"` in `app/build.gradle.kts`, dropping the hyphen from GitHub handle `MNDL-27` to form a valid reverse-domain Java/Kotlin package identifier — **Reversibility:** `one-way` — Changing `applicationId` after device installs or F-Droid/Obtainium distribution breaks app upgrade identity and Android storage continuity.
- **D-02:** Move Gradle `namespace`, Kotlin source package root, and generated OpenAPI package root to `io.github.mndl27.teldrive` immediately in Phase 1 — **Reversibility:** `costly` — Renaming the package root later updates imports and manifests across every module directory.
- **D-03:** Configure `applicationIdSuffix = ".debug"` and `versionNameSuffix = "-debug"` on the `debug` buildType, with `src/debug/res/values/strings.xml` setting `app_name` to `"Teldrive Debug"` while release keeps `"Teldrive"`.
- **D-04:** Keep `minSdk = 26` (Android 8.0) and `targetSdk = 36` initially in `app/build.gradle.kts`, preserving API 26–28 download fallback support for Phase 4 and deferring Android 17 `ACCESS_LOCAL_NETWORK` permission gating — **Reversibility:** `costly` — Lowering `minSdk` or adopting target 37 gating later affects manifest permissions and storage/network code across phases.
- **D-05:** Default `versionName` to `"0.2.0"` and `versionCode` to `1`, preserving `-PversionCode` and `-PversionName` Gradle property overrides from the existing build script.
- **D-06:** Enable `buildFeatures.buildConfig = true` and disable `dependenciesInfo` (`includeInApk = false`, `includeInBundle = false`) in `app/build.gradle.kts` for F-Droid/reproducible builds.
- **D-07:** Keep `allowBackup = "false"` (critical for DataStore/Tink secrets), `@drawable/ic_launcher_foreground`, `network_security_config.xml` with `<base-config cleartextTrafficPermitted="true" />` (so LAN IPs and `.local`/`.lan`/Tailscale hostnames work alongside Phase 2's remote-HTTP warning), and `windowSoftInputMode="adjustResize"`, while dropping `android:configChanges="orientation|screenSize|keyboardHidden"` from `MainActivity` so standard Activity recreation applies.

#### Toolchain, Dependency Policy & Gradle Configuration
- **D-08:** Upgrade the Gradle wrapper to `9.9.1` (fallback `9.8.1` if needed), use the `-bin.zip` distribution flavor, pin the official `distributionSha256Sum` in `gradle/wrapper/gradle-wrapper.properties`, and update/verify the official Gradle `9.x` `gradle-wrapper.jar` via SHA-256 checksum for F-Droid wrapper verification.
- **D-09:** Populate `gradle/libs.versions.toml` upfront with the full verified MVP-0 dependency matrix (declaring Phase 1 libraries in `app/build.gradle.kts` now and staging later-phase libraries cleanly in the catalog), documenting every verified pin and any fallback rationale in TOML comments and `01-RESEARCH.md`.
- **D-10:** Follow a strict dependency verification fallback rule: prefer the implementation plan's stable pins (`Gradle 9.9.1`, `AGP 9.5.3`, `Kotlin 2.4.21`, `Compose BOM 2026.11.01`, `Navigation 3 1.2.2`, `OkHttp 5.5.1`, `Retrofit 3.0.0`, `kotlinx.serialization 1.13.0`, `kotlinx.coroutines 1.11.0`, `OpenAPI Generator 7.28.0`, `ktfmt-gradle 0.28.0`, etc.) when verified against official release sources; if a pin fails live verification or conflicts with Gradle/AGP/`sdkmanager`, select the closest mutually compatible stable release (and verify both Maven/AGP DSL and CI `sdkmanager` availability for `compileSdk`, falling back from `37.1` to the latest CI-installable `compileSdk` + compatible Compose BOM if unavailable).
- **D-11:** Keep `settings.gradle.kts` strictly limited to `google()` and `mavenCentral()` for dependencies (`gradlePluginPortal()` for plugins only) with `FAIL_ON_PROJECT_REPOS` — zero snapshots or JitPack repositories.
- **D-12:** Add an automated Gradle/CI check verifying zero `com.google.android.gms`, `com.google.firebase`, or Play Services artifacts enter the debug classpath.
- **D-13:** Update `gradle.properties` to enable `org.gradle.caching=true`, `org.gradle.parallel=true`, and `-Xmx3072m` (or `-Xmx4096m`), enabling `org.gradle.configuration-cache=true` only if `org.openapi.generator` `7.28.0` is verified configuration-cache compatible, while keeping `local.properties` strictly gitignored/user-local.

#### OpenAPI Contract & Codegen Boundary
- **D-14:** Vendor upstream `teldrive.openapi.yaml` from Teldrive `v2.0.14` verbatim at `api/teldrive.openapi.yaml` (resolving any generator quirks via Gradle `openApiGenerate` options/`typeMappings` rather than patching the upstream YAML), and record provenance in `api/TELDRIVE_VERSION` using parseable `key=value` lines (`VERSION=`, `COMMIT=`, `SOURCE_URL=`, `SHA256=`).
- **D-15:** Audit `v2.0.14` OpenAPI spec coverage against Phases 2–4 needs during Phase 1 research; document any omitted or untyped endpoints (beyond WebSocket `/api/auth/ws` and streaming `d=1` downloads) so Phases 2–4 route them cleanly through manual OkHttp/Retrofit adapters in `data/` or `core/network/manual/`.
- **D-16:** Generate Retrofit + `kotlinx.serialization` + coroutine client sources into gitignored `app/build/generated/openapi` under package `io.github.mndl27.teldrive.data.remote.generated`, wired automatically before Kotlin compilation, with `dateLibrary = "string"`, `generateApiTests = false`, `generateModelTests = false`, `generateApiDocumentation = false`, `generateModelDocumentation = false`, and excluded from `ktfmtCheck` — **Reversibility:** `costly` — Changing generated package root or date type affects all `data/` mappers and repository call sites.
- **D-17:** Run `openApiGenerate` with `validateSpec = true` by default, falling back to `validateSpec = false` only if unmodified upstream `v2.0.14` YAML emits non-fatal validator warnings while generating compilable Kotlin.
- **D-18:** Instantiate generated Retrofit interfaces directly via `Retrofit.create(...)` using `DefaultAppContainer`'s `OkHttpClient` + `kotlinx.serialization` converter, bypassing OpenAPI Generator's generated `ApiClient` auth wrappers.

#### Prototype Removal, AppContainer & Navigation 3 Launch Shell
- **D-19:** Remove all 7 existing `com.tgdrive.app` prototype Kotlin files (`MainActivity.kt`, `OnboardingScreen.kt`, `auth/TokenStore.kt`, `auth/QrLogin.kt`, `auth/QrLoginScreen.kt`, `api/TeldriveClient.kt`, `data/Models.kt`) and remove `androidx.security:security-crypto` in Phase 1 (prototype remains in git history for behavioral reference).
- **D-20:** Organize greenfield Kotlin code under `io.github.mndl27.teldrive` with root `TeldriveApp.kt` + `MainActivity.kt`, plus `core/`, `data/`, `di/`, `feature/`, and `navigation/` subpackages.
- **D-21:** Define an `AppContainer` interface and `DefaultAppContainer(context)` implementation owned by `TeldriveApp.container` (accessed via Application property, no `CompositionLocal` injection), exposing `json`, `baseOkHttpClient`, `dispatchers: DispatcherProvider` (`io`/`default`/`main`), and `createRetrofit(baseUrl)` / API creation helpers — **Reversibility:** `costly` — `AppContainer` and `DispatcherProvider` signatures form the DI contract for all Phases 2–4 repositories and ViewModels.
- **D-22:** Configure `DefaultAppContainer`'s `kotlinx.serialization` `Json` with `ignoreUnknownKeys = true`, `explicitNulls = false`, and `coerceInputValues = true`; configure `baseOkHttpClient` with `CookieJar.NO_COOKIES`, `followRedirects(true)`, `followSslRedirects(true)` (noting Phase 2 `AuthInterceptor` must guard `X-Api-Key` against cross-host redirects), `15s` connect / `30s` read & write timeouts, a `TeldriveAndroid/<versionName>` `User-Agent` header, and a `BuildConfig.DEBUG`-only `HttpLoggingInterceptor` at `Level.HEADERS` redacting `Authorization`, `X-Api-Key`, `Cookie`, and `Set-Cookie`. Keep `core/network/` minimal in Phase 1 (defer `ApiResult` wrappers and interceptors to Phase 2).
- **D-23:** Enable debug-only `StrictMode` in `TeldriveApp.onCreate()` (`BuildConfig.DEBUG`) with `penaltyLog()` (`ThreadPolicy` + leaked-closable `VmPolicy`).
- **D-24:** Define sealed `@Serializable AppRoute : NavKey` (`Setup`, `Login`, `Files`) in `navigation/` and wire `TeldriveNavHost` with `rememberNavBackStack` + `NavDisplay` defaulting to `AppRoute.Setup`, including both `SaveableStateHolder` and `ViewModelStore` `NavEntryDecorator`s (subject to verified `Lifecycle 2.10.x` + `Navigation 3 1.2.2` artifact signatures).
- **D-25:** Scaffold `TeldriveTheme` under `core/ui/theme/` following `isSystemInDarkTheme()` with Android 12+ Dynamic Color and a Teldrive cloud-blue/teal Material 3 fallback palette, wire `enableEdgeToEdge()` in `MainActivity`, and render `feature/setup/ServerSetupScreen.kt` as a minimal Material 3 placeholder (`Scaffold` with safe `contentWindowInsets`, app name, `BuildConfig.VERSION_NAME`, `"Target: Teldrive v2.0.14+"`, Phase 2 notice, and light/dark `@Preview` annotations backed by `ui-tooling-preview` + `debugImplementation(ui-tooling)`).
- **D-26:** Skip generating `01-UI-SPEC.md` for Phase 1 (re-run `/gsd-plan-phase 1 --skip-ui`) because Phase 1 delivers only a placeholder Setup shell; generate `UI-SPEC.md` contracts starting in Phase 2 when real user flows begin.
- **D-27:** Rewrite `README.md` in Phase 1 to match `Teldrive v2.0.14+`, `io.github.mndl27.teldrive`, the new package architecture, and the updated Gradle/CI commands.

#### Formatting, Lint, Testing & CI Verification
- **D-28:** Configure `ktfmt-gradle` with `kotlinLangStyle()` (4-space indentation matching `kotlin.code.style=official`) excluding generated `build/` files; configure Android `lint` with `abortOnError = true`, `warningsAsErrors = false`, and suppress version-nagging `GradleDependency` and `NewerVersionAvailable` checks.
- **D-29:** Keep `isMinifyEnabled = false` on both `debug` and `release` build types in Phase 1 (deferring R8/ProGuard hardening to `v1.0.0`).
- **D-30:** Add fast, pure-JVM unit tests (`JUnit 4` + `kotlinx-coroutines-test` + `MockWebServer`, no Robolectric in Phase 1) under `app/src/test/` covering: (a) `DefaultAppContainer` `Json` configuration and generated OpenAPI Retrofit/DTO serialization against `MockWebServer`, and (b) a source-import guard test failing `testDebugUnitTest` if `feature/` or `navigation/` imports generated OpenAPI classes (`ARCH-01`) or anything imports `androidx.security.crypto` (`ARCH-02`).
- **D-31:** Replace `.github/workflows/android.yml` with `.github/workflows/ci.yml` triggered on `push` (`main` only), `pull_request` (`main`), and `workflow_dispatch`, with `cancel-in-progress` concurrency, running `openApiGenerate`, `ktfmtCheck`, `lintDebug`, `testDebugUnitTest`, `assembleDebug`, and the FOSS dependency check (no auto-release on push), and uploading `app-debug.apk` plus test/lint reports via `actions/upload-artifact`. Use JDK 17 in CI if supported by verified AGP/Gradle pins, upgrading the CI runner JDK to 21 only if required while keeping `jvmToolchain(17)`.
- **D-32:** Because this Linux host currently has no JDK or Android SDK (`java`, `javac`, `adb`, `sdkmanager` absent) and Agent Device Hub access is off, Phase 1 execution will branch from local `main` (syncing `.planning/` + Phase 1 changes), open a ready PR against `origin/main`, verify `.github/workflows/ci.yml` passes remotely via `gh`, surface the CI `app-debug.apk` artifact for a manual device-launch human-verify checkpoint (Success Criterion 3), and ask the user before performing a regular merge + remote branch deletion.

### Claude's Discretion
- Exact seed hex colors for the Teldrive cloud-blue/teal Material 3 light/dark fallback palette in `TeldriveTheme`.
- Exact helper/file split inside `core/` (`DispatcherProvider`, theme files) and test class naming under `app/src/test/`.
- Exact Gradle Kotlin DSL wiring for `openApiGenerate` task dependencies (`preBuild` / Kotlin source directory registration) and the FOSS classpath verification check, provided all CI tasks pass cleanly with zero plugin warnings.

### Deferred Ideas
- **Android 17 `ACCESS_LOCAL_NETWORK` permission migration:** Deferred beyond MVP-0; revisit when raising `targetSdk` above `36`.
- **Cross-host `X-Api-Key` redirect stripping guard:** OkHttp only strips `Authorization` automatically on cross-host redirects; protect `X-Api-Key` explicitly in Phase 2 `AuthInterceptor` (`02-02`).
- **API 26–28 download storage fallback:** `minSdk = 26` is preserved; pre-MediaStore (`API 26–28`) download path implementation belongs in Phase 4 (`04-02`).
- **UI Design Contracts (`UI-SPEC.md`):** Deferred to Phases 2–4 where actual interactive screens (`ServerSetupScreen`, `LoginScreen`, `FilesScreen`) are built.
- **Robolectric / Compose instrumentation tests & signed R8 release workflow:** Keep Phase 1 tests pure JVM and `isMinifyEnabled = false`; signed R8 release (`.github/workflows/release.yml`) and F-Droid metadata remain in `v1.0.0`.

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| **TOOL-01** | Build/CI pipeline runs OpenAPI generation, formatting, lint, unit tests, and a debug APK on JDK 17. | Verified `Gradle 9.9.1`, `AGP 9.5.3` (bytecode classfile 61 = JDK 17; supports `compileSdk 37.1` via `compileSdk { version = release(37) { minorApiLevel = 1 } }`), `Kotlin 2.4.21` aligned via Compose/Serialization plugins, `OpenAPI Generator 7.28.0` on Gradle Plugin Portal, `ktfmt-gradle 0.28.0` (`kotlinLangStyle()`), `platforms;android-37.1` + `build-tools;36.0.0` in `repository2-3.xml`, and `.github/workflows/ci.yml` on JDK 17. |
| **ARCH-01** | OpenAPI-generated DTOs are isolated under `data/` and mapped into immutable domain models; feature/UI code never imports generated classes. | Verified `openApiGenerate` outputs under `app/build/generated/openapi/src/main/kotlin/io/github/mndl27/teldrive/data/remote/generated`, excluding `ApiClient.kt` + `auth/**` via `openapiGeneratorIgnoreList`, remapping `object`/`AnyType`/`UUID`/`URI` cleanly for `kotlinx.serialization`, and enforced mechanically by a JVM source-import guard test in `app/src/test/`. |
</phase_requirements>

## Project Constraints (from HERMES.md / Implementation Plan)

No `./HERMES.md` or `./.hermes/HERMES.md` file exists in the repository (checked with `ls`). However, `.planning/config.json` enables `security_enforcement: true` and `workflow.nyquist_validation: true`, and `teldrive_android_implementation_plan.md:149-157` defines the project's non-negotiable engineering guardrails (`[VERIFIED: teldrive_android_implementation_plan.md:149-157]`):

> `1. **No EncryptedSharedPreferences:** Always use DataStore 1.3.0 + datastore-tink:1.3.0 + tink-android:1.24.0.`
> `2. **No AGP 9 Plugin Conflict:** Never apply org.jetbrains.kotlin.android alongside AGP 9.5.3.`
> `3. **No Generated DTOs Outside data/:** Map OpenAPI DTOs to domain models inside data/mapper/.`
> `4. **No Heap Buffering of Large Files:** Never call .readBytes() on upload URIs or download streams.`
> `5. **No Global Trust-All SSL:** Scope all custom TLS trust strictly per endpoint via TlsTrustConfig.`
> `6. **No Location Permission for LAN Detection:** Use ConnectivityManager + timed LAN probing.`
> `7. **No Play Services Dependencies:** Keep the dependency tree 100% FOSS for F-Droid.`

---

## Summary

Live verification against Google Maven, Maven Central, Gradle Plugin Portal, Gradle Distributions, Google's Android SDK repository (`repository2-3.xml`), and `tgdrive/teldrive` tag `2.0.14` confirmed **every primary toolchain pin in `teldrive_android_implementation_plan.md` exists and is mutually compatible on JDK 17** — while uncovering **four critical upstream/codegen realities** that would break Phase 1 or Phase 2–4 if left unaddressed:

1. **Toolchain & SDK 37.1 Verification (All Primary Pins Verified):** `Gradle 9.9.1`, `AGP 9.5.3` (classfile version 61 = **JDK 17**), `Kotlin 2.4.21`, `Compose BOM 2026.11.01` (`ui:1.13.0`, `material3:1.5.0`), `Navigation 3 1.2.2`, `Activity Compose 1.13.0`, `Lifecycle 2.10.0`, `OkHttp 5.5.1`, `Retrofit 3.0.0`, `kotlinx.serialization 1.13.0`, `kotlinx.coroutines 1.11.0`, `DataStore 1.3.0` (including `datastore-tink:1.3.0`), `Tink 1.24.0`, `ZXing 3.5.4`, `WorkManager 2.12.0`, `Coil 3.6.3`, `ktfmt-gradle 0.28.0`, and `OpenAPI Generator 7.28.0` are all real published releases. Crucially, `compose-ui-android:1.13.0` and `compose-ui-tooling-android:1.13.0` declare `minCompileSdk=37, minCompileMinorSdk=1` in their `aar-metadata.properties`, `platforms;android-37.1` exists on Google's SDK repository (`repository2-3.xml`), and AGP 9.5.3 configures minor SDK levels using `compileSdk { version = release(37) { minorApiLevel = 1 } }` (while `targetSdk = 36` remains inside `defaultConfig`). Note one subtle registry detail: `openapi-generator-gradle-plugin:7.28.0` is published on **Gradle Plugin Portal** (`plugins.gradle.org/m2`), while Maven Central stops at `7.14.0` for the Gradle plugin artifact (`openapi-generator` core `7.28.0` is on both).

2. **OpenAPI Generator `7.28.0` + `kotlinx_serialization` + `teldrive 2.0.14` Quirks:** Inspecting the actual `openapi-generator-7.28.0` Mustache templates and `KotlinClientCodegen` revealed two compile-time traps if left unconfigured:
   - `jvm-retrofit2` generates `infrastructure/ApiClient.kt` importing `retrofit2.converter.scalars.ScalarsConverterFactory` (not in our dependency matrix and bypassed per D-18). Excluding `**/infrastructure/ApiClient.kt` and `**/auth/**` via `openapiGeneratorIgnoreList` avoids needing `converter-scalars` and enforces D-18 structurally.
   - `teldrive.openapi.yaml` has 15+ schema fields with `type: object, additionalProperties: {}` (e.g., `ErrorDetail.details`). OpenAPI Generator maps `object`/`AnyType` to `kotlin.Any`, emitting `@Contextual val details: Map<String, kotlin.Any>?`, which fails `kotlinx.serialization` compilation because `kotlin.Any` has no serializer. Adding `typeMappings` + `importMappings` mapping `"object"` and `"AnyType"` to `kotlinx.serialization.json.JsonElement` (and `"UUID"`/`"uuid"`/`"URI"`/`"uri"` to `"kotlin.String"` alongside `dateLibrary = "string"`) produces 100% compilable `@Serializable` models compatible with `DefaultAppContainer`'s `Json` instance.

3. **Teldrive `2.0.14` Backend Contract Shift (Major Finding for Phases 2–4):** Git tag in `tgdrive/teldrive` is `2.0.14` (no `v` prefix; commit `a7c3e59f979e20a1d01bb3be77f5a7e96a9b7dc7`, `openapi/teldrive.openapi.yaml` SHA-256 `bdfcb3cac77bef311ac143a25b4c01bc2f93bdeceaad72b9cbdf337f6e392060`). Inspecting both `openapi/teldrive.openapi.yaml` and the `2.0.14` Go router (`internal/app/webui.go`) proves that Teldrive v2.0.14 **eliminated** the v1.8.3 `/api/version` and `/api/auth/ws` endpoints. Instead, v2.0.14 serves `/health/live` & `/health/ready` (`HealthStatus.version`), stateless REST QR polling (`POST /v1/auth/telegram/qr/start` + `POST /v1/auth/telegram/qr/poll` returning `202` while pending and `200 TokenPair` on success), `/v1/files` (`FileEntry.kind`, `encryption`, `nextCursor`), and `/v1/files/{fileId}/content/{fileName}`. Furthermore, generated `FilesApi.downloadFile` lacks Retrofit `@Streaming`, and `AuthenticationApi.telegramQRLoginPoll` binds only HTTP `200` (`TokenPair`) while throwing on `202` (`TelegramQRLoginResponse`). Phase 1 still vendors `openapi/teldrive.openapi.yaml` verbatim and builds the clean `data/remote/generated` layer, while documenting these exact manual-adapter boundaries for Phases 2–4.

**Primary recommendation:** Pin the verified plan stack (`Gradle 9.9.1`, `AGP 9.5.3`, `Kotlin 2.4.21`, `compileSdk 37.1` / `targetSdk 36` / `minSdk 26`, `Compose BOM 2026.11.01`, `Navigation 3 1.2.2`, `OpenAPI Generator 7.28.0`, `ktfmt-gradle 0.28.0`) on **JDK 17** in CI, configure `openApiGenerate` with `openapiGeneratorIgnoreList` + `JsonElement`/`String` `typeMappings`, keep `org.gradle.configuration-cache` disabled until the first remote CI PR run confirms `openApiGenerate` + `ktfmtCheck` pass under it, and route all Phase 2–4 work against the actual `2.0.14` `/health/live` and `/v1/*` contract.

---

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Build orchestration, SDK target enforcement, FOSS classpath audit | Gradle Build (`build.gradle.kts`, `app/build.gradle.kts`, `libs.versions.toml`) | CI (`.github/workflows/ci.yml`) | Enforces reproducible pins, disables `dependenciesInfo`, fails build if `gms`/`firebase` enter runtime classpath (`TOOL-01`, D-06, D-12). |
| OpenAPI contract vendoring & Retrofit/DTO codegen | Build-time Data Layer (`api/teldrive.openapi.yaml` → `app/build/generated/openapi`) | — | Keeps `teldrive.openapi.yaml` verbatim, isolates generated interfaces & DTOs under `data.remote.generated` (`ARCH-01`, D-14, D-16). |
| Application lifecycle, StrictMode, manual DI root | App & DI Layer (`TeldriveApp`, `di/AppContainer`, `di/DefaultAppContainer`) | `core/dispatchers/` (`DispatcherProvider`) | Owns singleton `Json`, base `OkHttpClient`, `DispatcherProvider`, and `createRetrofit(baseUrl)` without `CompositionLocal` or third-party DI (`D-21`, `D-22`, `D-23`). |
| Navigation 3 routing & ViewModel scoping | Navigation Tier (`navigation/AppRoute`, `navigation/TeldriveNavHost`) | Feature Tier (`feature/setup/`) | Manages `@Serializable NavKey` back stack (`rememberNavBackStack` + `NavDisplay`) with `SaveableStateHolder` and `ViewModelStore` decorators (`D-24`). |
| Design system & launch placeholder UI | Core UI (`core/ui/theme/TeldriveTheme`) & Feature (`feature/setup/ServerSetupScreen`) | `MainActivity` (`enableEdgeToEdge()`) | Thin Material 3 shell displaying app metadata and Phase 2 notice; never imports `data.remote.generated` (`D-25`, `ARCH-01`). |
| Contract & boundary verification | JVM Unit Test Tier (`app/src/test/`) | GitHub Actions CI (`ci.yml`) | Pure-JVM `MockWebServer3` + `Json` round-trip tests and source-import guard tests enforce `ARCH-01` and `ARCH-02` on every PR (`D-30`, `D-31`). |

---

## Standard Stack

Every version below was verified live against official Maven repositories, Gradle distributions, and Google's Android SDK XML manifest on **2026-12-03**.

### Core (Applied in Phase 1 `app/build.gradle.kts` & Root Build)

| Component / Library | Verified Pin | Artifact / Registry | Publish / Tag Verification & Compatibility Notes |
|---------------------|--------------|---------------------|--------------------------------------------------|
| **Gradle Wrapper** | `9.9.1` | `services.gradle.org/distributions/gradle-9.9.1-bin.zip` | `[VERIFIED: services.gradle.org/versions/all & gradle.org/release-checksums/]` Built `2026-11-10`. Patches 3 CVEs (9.3 Critical, 8.6 High, 7.0 High). `-bin.zip` SHA-256: `d8a18a7a841dd5df825d35a685fad6f2d7f12ac0c280e57b67c27b4a520ba228`; `gradle-wrapper.jar` SHA-256: `621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8`. (Fallback per D-08: `9.8.1` SHA-256 `dce76f55f8e251a3a1f130eb120f30b3d271de2b76c9b0729d316b5a1b6dc01f`; note `9.9.3` also exists from `2026-11-27`.) |
| **Android Gradle Plugin (AGP)** | `9.5.3` | `com.android.tools.build:gradle:9.5.3` (Google Maven) | `[VERIFIED: dl.google.com/.../gradle-9.5.3.module & AppPlugin.class]` Compiled with classfile `61.0` (**JDK 17**); `org.gradle.jvm.version=17`. Min Gradle `9.6.0`, min Build Tools `36.0.0`, max API level `37` (`[CITED: developer.android.com/build/releases/gradle-plugin]`). Built-in Kotlin enabled by default (defaults KGP to `2.2.10` unless aligned by Kotlin plugins). **Never apply `org.jetbrains.kotlin.android`**. |
| **Kotlin & Compiler Plugins** | `2.4.21` | `org.jetbrains.kotlin.plugin.compose`, `org.jetbrains.kotlin.plugin.serialization` (Maven Central) | `[VERIFIED: repo1.maven.org/.../kotlin-stdlib/maven-metadata.xml & compose-compiler-gradle-plugin-2.4.21.pom]` Declaring `compose` + `serialization` plugins at `2.4.21` in root `plugins {}` brings `kotlin-gradle-plugin:2.4.21` onto the buildscript classpath, automatically upgrading AGP 9.5.3's built-in Kotlin from `2.2.10` to `2.4.21` (`[CITED: developer.android.com/build/migrate-to-built-in-kotlin]`). (Note: `2.5.0` is also on Maven Central, but plan pin `2.4.21` matches `ktfmt-gradle:0.28.0` stdlib `2.4.21`.) |
| **Android SDK Targets** | `compileSdk = 37.1` / `targetSdk = 36` / `minSdk = 26` | `platforms;android-37.1`, `build-tools;36.0.0` (Android SDK Repo) | `[VERIFIED: dl.google.com/android/repository/repository2-3.xml]` `platforms;android-37.1` (rev 1, `channel-0`) and `build-tools;36.0.0` / `37.0.0` are live in `repository2-3.xml`. Required because `compose.ui:1.13.0` declares `minCompileSdk=37, minCompileMinorSdk=1` in `aar-metadata.properties`. |
| **Compose BOM** | `2026.11.01` | `androidx.compose:compose-bom:2026.11.01` (Google Maven) | `[VERIFIED: dl.google.com/.../compose-bom-2026.11.01.pom & ui-android-1.13.0.aar]` Maps to `ui:1.13.0`, `ui-tooling:1.13.0`, `ui-tooling-preview:1.13.0`, `material3:1.5.0`, `foundation:1.13.0`, `runtime:1.13.0`. (`2026.12.00` also exists with `ui:1.13.1`, `material3:1.5.0`; `2026.11.01` verified per D-10.) |
| **AndroidX Core KTX** | `1.18.0` | `androidx.core:core-ktx:1.18.0` (Google Maven) | `[VERIFIED: dl.google.com/.../core-ktx-1.18.0.aar]` `minCompileSdk=36`. (Latest stable `1.19.1` also verified on Google Maven with `minCompileSdk=37`; `1.18.0` is conservative and compatible with `compileSdk 37.1`.) |
| **Activity Compose** | `1.13.0` | `androidx.activity:activity-compose:1.13.0` (Google Maven) | `[VERIFIED: dl.google.com/.../activity-compose-1.13.0.aar]` `minCompileSdk=36`. Provides `ComponentActivity.enableEdgeToEdge()` and `setContent`. |
| **Lifecycle** | `2.10.0` | `androidx.lifecycle:lifecycle-runtime-compose`, `lifecycle-viewmodel-compose`, `lifecycle-viewmodel-navigation3` (Google Maven) | `[VERIFIED: dl.google.com/.../lifecycle-viewmodel-navigation3-android-2.10.0.aar]` `minCompileSdk=36` (matching `navigation3-ui:1.2.2`, which depends directly on `lifecycle-runtime:2.10.0`). Satisfies AGP 9.5+ lifecycle lint checks. (`2.11.1` also exists with `minCompileSdk=37`.) |
| **Navigation 3** | `1.2.2` | `androidx.navigation3:navigation3-runtime:1.2.2`, `navigation3-ui:1.2.2` (Google Maven) | `[VERIFIED: dl.google.com/.../navigation3-runtime-android-1.2.2.aar]` `minCompileSdk=36`. Provides `@Serializable NavKey`, `rememberNavBackStack`, `NavDisplay`, `entryProvider`, and `rememberSaveableStateHolderNavEntryDecorator`. |
| **OkHttp + Logging + MockWebServer3** | `5.5.1` | `com.squareup.okhttp3:okhttp`, `logging-interceptor`, `mockwebserver3` (Maven Central) | `[VERIFIED: repo1.maven.org/.../okhttp/5.5.1/okhttp-5.5.1.module]` Latest stable (`5.5.1`). Note: `mockwebserver3:5.5.1` uses package `mockwebserver3` (and optional `mockwebserver3-junit4:5.5.1` provides `MockWebServerRule`). |
| **Retrofit + Serialization Converter** | `3.0.0` | `com.squareup.retrofit2:retrofit:3.0.0`, `converter-kotlinx-serialization:3.0.0` (Maven Central) | `[VERIFIED: repo1.maven.org/.../retrofit/3.0.0/retrofit-3.0.0.pom]` Latest stable (`3.0.0`). Built-in `retrofit2.converter.kotlinx.serialization.asConverterFactory`. |
| **kotlinx.serialization** | `1.13.0` | `org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0` (Maven Central) | `[VERIFIED: repo1.maven.org/.../kotlinx-serialization-json/1.13.0/]` Latest stable (`1.13.0`). |
| **kotlinx.coroutines** | `1.11.0` | `org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0`, `kotlinx-coroutines-test:1.11.0` (Maven Central) | `[VERIFIED: repo1.maven.org/.../kotlinx-coroutines-android/1.11.0/]` Latest stable (`1.11.0`). |
| **OpenAPI Generator Plugin** | `7.28.0` | `org.openapi.generator` (`org.openapitools:openapi-generator-gradle-plugin:7.28.0`) | `[VERIFIED: plugins.gradle.org/m2/org/openapitools/openapi-generator-gradle-plugin/7.28.0/]` Latest release on Gradle Plugin Portal; core JAR `org.openapitools:openapi-generator:7.28.0` exists on Maven Central & Plugin Portal. Bytecode Java 11 (`major=55`). |
| **ktfmt-gradle** | `0.28.0` | `com.ncorti.ktfmt.gradle:0.28.0` (Gradle Plugin Portal) | `[VERIFIED: plugins.gradle.org/m2/com/ncorti/ktfmt/gradle/plugin/0.28.0/]` Bundles `org.jetbrains.kotlinx:ktfmt:0.65`, compiled for JDK 17 (`major=61`), supports AGP `CommonExtension.sourceSets` (`kotlin.directories`). (`0.29.0` also exists bundling `ktfmt:0.65.1`; `0.28.0` matches D-10.) |
| **JUnit 4** | `4.13.2` | `junit:junit:4.13.2` (Maven Central) | `[VERIFIED: repo1.maven.org/.../junit/junit/4.13.2/]` Standard pure-JVM test runner. |

### Supporting (Staged in `gradle/libs.versions.toml` for Phases 2–4 & Post-MVP-0 per D-09)

| Component / Library | Verified Pin | Artifact / Registry | Target Phase & Notes |
|---------------------|--------------|---------------------|----------------------|
| **DataStore Core & Preferences** | `1.3.0` | `androidx.datastore:datastore:1.3.0`, `datastore-preferences:1.3.0` (Google Maven) | `[VERIFIED: dl.google.com/.../datastore-1.3.0.module]` Phase 2 (`ProfileStore`). |
| **DataStore Tink Integration** | `1.3.0` | `androidx.datastore:datastore-tink:1.3.0` (Google Maven) | `[VERIFIED: dl.google.com/.../datastore-tink-android-1.3.0.module]` Phase 2 (`CredentialStore`). Note: transitively pulls `tink-android:1.20.0` unless explicit `tink-android:1.24.0` upgrades it via Gradle version resolution. |
| **Google Tink Android** | `1.24.0` | `com.google.crypto.tink:tink-android:1.24.0` (Maven Central) | `[VERIFIED: repo1.maven.org/.../tink-android/1.24.0/tink-android-1.24.0.pom]` Phase 2 AEAD credential encryption (`ARCH-02`). |
| **ZXing Core** | `3.5.4` | `com.google.zxing:core:3.5.4` (Maven Central) | `[VERIFIED: repo1.maven.org/.../com/google/zxing/core/3.5.4/]` Phase 3 QR code matrix rendering. |
| **WorkManager** | `2.12.0` | `androidx.work:work-runtime-ktx:2.12.0` (Google Maven) | `[VERIFIED: dl.google.com/.../work-runtime-ktx/2.12.0/]` Post-MVP-0 (`v0.4.0` background transfers); `minCompileSdk=35`. |
| **Coil 3** | `3.6.3` | `io.coil-kt.coil3:coil-compose:3.6.3`, `coil-network-okhttp:3.6.3` (Maven Central) | `[VERIFIED: repo1.maven.org/.../coil-compose/3.6.3/]` Post-MVP-0 (`v0.3.0` authenticated thumbnails). |
| **Material Icons Extended** | `1.7.8` | `androidx.compose.material:material-icons-extended` (BOM-managed, Google Maven) | `[VERIFIED: compose-bom-2026.11.01.pom]` Optional catalog entry for Phases 2–4 UI icons (managed by Compose BOM `2026.11.01`). |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| `compileSdk 37.1` + `Compose BOM 2026.11.01` | `compileSdk 36` + `Compose BOM 2026.06.01` (or earlier) | Locked by D-10 to prefer plan pins when verified; `platforms;android-37.1` and `Compose BOM 2026.11.01` both verified live, so fallback is unnecessary. |
| `Gradle 9.9.1` | `Gradle 9.9.3` (2026-11-27) | `9.9.3` patches 4 additional CVEs from `9.9.2` and shares the exact same `gradle-wrapper.jar` SHA-256 (`621008...`); `9.9.1` is retained per D-08/D-10 and `9.9.3` is noted as a trivial drop-in upgrade. |
| `ktfmt-gradle 0.28.0` | `ktfmt-gradle 0.29.0` | `0.29.0` bumps bundled `ktfmt` from `0.65` to `0.65.1`; `0.28.0` is retained per D-10. |
| `mockwebserver3:5.5.1` (`mockwebserver3.*`) | `mockwebserver:5.5.1` (`okhttp3.mockwebserver.*`) | OkHttp 5 migrated to `com.squareup.okhttp3:mockwebserver3` (modern Kotlin API, `MockResponse(code, headers, body)` / `Builder`). Using `mockwebserver3` matches `teldrive_android_implementation_plan.md:25`. |

**Verification note on `core-ktx`:** `teldrive_android_implementation_plan.md` did not specify a `core-ktx` pin; `androidx.core:core-ktx:1.18.0` (`minCompileSdk=36`) and `1.19.1` (`minCompileSdk=37`) are both verified on Google Maven. Recommending `1.18.0` (or `1.19.1`) cleanly satisfies `compileSdk 37.1`.

---

## Package Legitimacy Audit

> **Ecosystem note:** `gsd-tools query package-legitimacy check` supports `npm`, `pypi`, and `crates` only. For Android/JVM artifacts, legitimacy, publisher identity, official POM/Gradle module provenance, and **FOSS / zero-Play-Services transitive dependency compliance** (D-11, D-12) were verified directly against official repositories (`dl.google.com/dl/android/maven2`, `repo1.maven.org/maven2`, `plugins.gradle.org/m2`) and upstream GitHub releases (`tgdrive/teldrive`, `gradle/gradle`).

| Artifact Coordinate | Registry | Publisher / Provenance | Transitive `gms`/`firebase` Check | Verdict | Disposition |
|---------------------|----------|------------------------|-----------------------------------|---------|-------------|
| `com.android.tools.build:gradle:9.5.3` | Google Maven | The Android Open Source Project (`android.googlesource.com/platform/tools/base`) | None in app runtime classpath (Gradle build tool only) | `OK` | Approved |
| `org.jetbrains.kotlin.plugin.compose:2.4.21`, `org.jetbrains.kotlin.plugin.serialization:2.4.21`, `kotlin-stdlib:2.4.21` | Maven Central | JetBrains (`github.com/JetBrains/kotlin`, Apache-2.0) | None | `OK` | Approved |
| `androidx.compose:compose-bom:2026.11.01` (`ui`, `ui-tooling`, `ui-tooling-preview`, `material3`) | Google Maven | The Android Open Source Project (Apache-2.0) | None | `OK` | Approved |
| `androidx.core:core-ktx:1.18.0` | Google Maven | The Android Open Source Project (Apache-2.0) | None | `OK` | Approved |
| `androidx.activity:activity-compose:1.13.0` | Google Maven | The Android Open Source Project (Apache-2.0) | None | `OK` | Approved |
| `androidx.lifecycle:lifecycle-*-2.10.0` | Google Maven | The Android Open Source Project (Apache-2.0) | None | `OK` | Approved |
| `androidx.navigation3:navigation3-{runtime,ui}:1.2.2` | Google Maven | The Android Open Source Project (Apache-2.0) | None | `OK` | Approved |
| `com.squareup.okhttp3:{okhttp,logging-interceptor,mockwebserver3}:5.5.1` | Maven Central | Square, Inc. (`github.com/square/okhttp`, Apache-2.0) | None | `OK` | Approved |
| `com.squareup.retrofit2:{retrofit,converter-kotlinx-serialization}:3.0.0` | Maven Central | Square, Inc. (`github.com/square/retrofit`, Apache-2.0) | None | `OK` | Approved |
| `org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0` | Maven Central | JetBrains (Apache-2.0) | None | `OK` | Approved |
| `org.jetbrains.kotlinx:kotlinx-coroutines-{android,test}:1.11.0` | Maven Central | JetBrains (Apache-2.0) | None | `OK` | Approved |
| `androidx.datastore:{datastore,datastore-preferences,datastore-tink}:1.3.0` | Google Maven | The Android Open Source Project (Apache-2.0) | Verified POM/module: depends only on `datastore-core`, `tink-android`, `okio`, `coroutines-core`, `kotlin-stdlib` — zero `gms`/`firebase` | `OK` | Approved |
| `com.google.crypto.tink:tink-android:1.24.0` | Maven Central | Google Tink (`tink-android-1.24.0.pom`, Apache-2.0) | Verified POM: depends only on `androidx.annotation:annotation-jvm`, `jsr305`, `gson`, `error_prone_annotations` — zero `gms`/`firebase` | `OK` | Approved |
| `com.google.zxing:core:3.5.4` | Maven Central | ZXing (`github.com/zxing/zxing`, Apache-2.0) | None | `OK` | Approved |
| `androidx.work:work-runtime-ktx:2.12.0` | Google Maven | The Android Open Source Project (Apache-2.0) | Verified POM: pure AndroidX (`work-runtime`, `lifecycle-service`, `room-runtime`, `startup`) — zero `gms`/`firebase` | `OK` | Approved |
| `io.coil-kt.coil3:{coil-compose,coil-network-okhttp}:3.6.3` | Maven Central | Coil (`github.com/coil-kt/coil`, Apache-2.0) | None | `OK` | Approved |
| `org.openapitools:openapi-generator-gradle-plugin:7.28.0` | Gradle Plugin Portal | OpenAPI Tools (Apache-2.0) | Build-time plugin only (`openapi-generator:7.28.0`) | `OK` | Approved |
| `com.ncorti.ktfmt.gradle:0.28.0` | Gradle Plugin Portal | Nicola Corti (`github.com/cortinico/ktfmt-gradle`, MIT) | Build-time plugin only (`ktfmt:0.65`) | `OK` | Approved |
| `junit:junit:4.13.2` | Maven Central | JUnit Team (EPL-1.0) | Test-only | `OK` | Approved |
| `androidx.security:security-crypto:1.1.0` *(removed)* | Google Maven | Deprecated prototype dependency | Removed per D-19 & `ARCH-02` | `REMOVED` | Deleted in Phase 1 |

**Packages removed due to `[SLOP]` verdict:** None (`[VERIFIED]`: all 20 candidate artifact groups exist on official Google/Central/Plugin Portal registries).
**Packages flagged as suspicious `[SUS]`:** None.

---

## Architecture Patterns

### System Architecture Diagram

```mermaid
flowchart TD
    CI["GitHub Actions CI (.github/workflows/ci.yml) on JDK 17"] --> GradleTasks["./gradlew openApiGenerate ktfmtCheck lintDebug testDebugUnitTest assembleDebug verifyFossDependencies"]
    Spec["api/teldrive.openapi.yaml (Teldrive 2.0.14 verbatim)"] --> GenTask["openApiGenerate (7.28.0)"]
    GenTask --> GenOut["app/build/generated/openapi/src/main/kotlin/.../data/remote/generated"]
    GenOut --> KotlinCompile["AGP 9.5.3 Built-in Kotlin (KGP 2.4.21)"]
    SrcMain["app/src/main/kotlin/io/github/mndl27/teldrive/"] --> KotlinCompile
    TestUnit["app/src/test/ (MockWebServer3 + Import Guard)"] --> KotlinCompile

    subgraph AppRuntime["Android Runtime (io.github.mndl27.teldrive)"]
        TeldriveApp["TeldriveApp (Application) -> StrictMode (DEBUG) + container"] --> DefaultContainer["DefaultAppContainer(context): Json, OkHttpClient, DispatcherProvider, createRetrofit()"]
        MainActivity["MainActivity (enableEdgeToEdge) -> TeldriveTheme"] --> NavHost["TeldriveNavHost (NavDisplay + rememberNavBackStack)"]
        NavHost --> Routes["AppRoute (Setup | Login | Files)"]
        Routes --> SetupScreen["feature/setup/ServerSetupScreen (Placeholder)"]
    end

    DataRepos["data/ (Future Phases 2-4 repositories & mappers)"] -.->|"Calls generated Retrofit interfaces"| GenOut
    SetupScreen -.->|"ARCH-01 Boundary: NEVER imports"| GenOut
```

### Recommended Project Structure

```text
teldrive-android/
├── .github/workflows/
│   └── ci.yml                              # Replaces android.yml (D-31)
├── api/
│   ├── TELDRIVE_VERSION                    # VERSION, COMMIT, SOURCE_URL, SHA256 (D-14)
│   └── teldrive.openapi.yaml               # Verbatim Teldrive 2.0.14 spec (D-14)
├── gradle/
│   ├── libs.versions.toml                  # Full verified MVP-0 catalog (D-09)
│   └── wrapper/
│       ├── gradle-wrapper.jar              # Official Gradle 9.9.1 wrapper JAR (D-08)
│       └── gradle-wrapper.properties       # 9.9.1-bin.zip + distributionSha256Sum (D-08)
├── build.gradle.kts                        # Root plugin declarations (NO kotlin.android!)
├── settings.gradle.kts                     # google() + mavenCentral() + pluginPortal (D-11)
├── gradle.properties                       # caching, parallel, -Xmx4096m (D-13)
├── README.md                               # Rewritten for v2.0.14+ & io.github.mndl27.teldrive (D-27)
└── app/
    ├── build.gradle.kts                    # AGP 9.5.3 + compileSdk 37.1 + openApiGenerate + ktfmt + lint + FOSS task
    └── src/
        ├── debug/res/values/strings.xml    # app_name = "Teldrive Debug" (D-03)
        ├── main/
        │   ├── AndroidManifest.xml         # android:name=".TeldriveApp", no configChanges (D-07)
        │   ├── res/...                     # Existing launcher icon, themes.xml, network_security_config.xml
        │   └── kotlin/io/github/mndl27/teldrive/
        │       ├── TeldriveApp.kt          # Application owning AppContainer + DEBUG StrictMode (D-21, D-23)
        │       ├── MainActivity.kt         # Thin edge-to-edge Nav3 host activity (D-20, D-25)
        │       ├── core/
        │       │   ├── dispatchers/
        │       │   │   └── DispatcherProvider.kt
        │       │   ├── network/            # Minimal placeholder / shared OkHttp constants only (D-22)
        │       │   └── ui/theme/
        │       │       ├── Color.kt
        │       │       ├── Theme.kt        # TeldriveTheme (Dynamic Color + cloud-blue/teal fallback) (D-25)
        │       │       └── Type.kt
        │       ├── data/                   # Empty/package marker for Phase 2–4; generated code goes to build/
        │       ├── di/
        │       │   ├── AppContainer.kt
        │       │   └── DefaultAppContainer.kt
        │       ├── feature/setup/
        │       │   └── ServerSetupScreen.kt # Placeholder Material 3 shell + @PreviewLightDark (D-25)
        │       └── navigation/
        │           ├── AppRoute.kt         # @Serializable sealed interface AppRoute : NavKey (D-24)
        │           └── TeldriveNavHost.kt  # rememberNavBackStack + NavDisplay + decorators (D-24)
        └── test/kotlin/io/github/mndl27/teldrive/
            ├── di/DefaultAppContainerTest.kt        # Json config + OpenAPI Retrofit + MockWebServer3 smoke test (D-30)
            └── architecture/ArchitectureImportGuardTest.kt  # ARCH-01 & ARCH-02 mechanical import guard (D-30)
```

### Pattern 1: AGP 9.5.3 Built-in Kotlin + Minor `compileSdk` 37.1 + Built-in KGP Alignment

- **What:** AGP 9.0+ enables built-in Kotlin (`android.builtInKotlin=true`) by default and bundles KGP `2.2.10`. Applying `org.jetbrains.kotlin.android` throws `Failed to apply plugin 'org.jetbrains.kotlin.android'`. To compile with Kotlin `2.4.21` while keeping built-in Kotlin active, declare `alias(libs.plugins.kotlin.compose) apply false` and `alias(libs.plugins.kotlin.serialization) apply false` (at version `2.4.21`) in root `build.gradle.kts` — verified in official docs (`[CITED: developer.android.com/build/migrate-to-built-in-kotlin]`) and confirmed via `compose-compiler-gradle-plugin-2.4.21.pom` (`kotlin-gradle-plugin:2.4.21`).
- **Minor SDK DSL:** Verified in `gradle-common-api-9.5.3-sources.jar` (`CompileSdkSpec.kt` and `CompileSdkReleaseSpec.kt`):
  ```kotlin
  compileSdk {
      version = release(37) {
          minorApiLevel = 1
      }
  }
  ```
  While `defaultConfig` holds `minSdk = 26` and `targetSdk = 36`.
- **Kotlin source registration for generated code:** Under AGP 9 built-in Kotlin, `kotlin.sourceSets` and `android.sourceSets["main"].java` are NOT supported for Kotlin directories. Official AGP 9 docs mandate using either `android.sourceSets.named("main") { kotlin.directories += ... }` or the Variant API `androidComponents.onVariants { variant -> variant.sources.kotlin?.addGeneratedSourceDirectory(...) }`. Note a crucial detail for `openApiGenerate`: `GenerateTask.outputDir` points to `app/build/generated/openapi`, whereas `KotlinClientCodegen` writes files into `outputDir/src/main/kotlin/...` (unless `sourceFolder` is overridden to `""`!). Setting `"sourceFolder" to ""` (empty string) or `android.sourceSets.named("main") { kotlin.directories += ... }` + `tasks.named("preBuild") { dependsOn("openApiGenerate") }` (or `tasks.withType<KotlinCompilationTask<*>>().configureEach { dependsOn("openApiGenerate") }`) avoids any path mismatch! Wait — verify how `KotlinClientCodegen` handles `sourceFolder = ""`: `KotlinClientCodegen.java` line 498 does `(sourceFolder + File.separator + packageName + File.separator + "infrastructure").replace(".", "/")` — if `sourceFolder` is `""`, it starts with `/packageName/...` (relative to `outputDir` via `File(outputFolder)` — dangerous!). **Keep default `sourceFolder = "src/main/kotlin"`**, set `outputDir = layout.buildDirectory.dir("generated/openapi")`, and register `layout.buildDirectory.dir("generated/openapi/src/main/kotlin")` into `android.sourceSets.named("main") { kotlin.directories += layout.buildDirectory.dir("generated/openapi/src/main/kotlin").get().asFile.path }` (or wire a `TaskProvider` output subdirectory `DirectoryProperty` via `flatMap` to `variant.sources.kotlin?.addGeneratedSourceDirectory` AND wire `openApiGenerate` task dependency onto `preBuild` / Kotlin compile / lint tasks!).
- **Wait — `ktfmtCheck` exclusion:** Verified in `ktfmt-gradle:0.28.0` `KtfmtPluginUtils.kt:163-172` and `KtfmtExtension.kt:144`: `DEFAULT_SRC_SET_PATH_EXCLUSION_PATTERN = Regex("^(.*[\\\\/])?build([\\\\/].*)?\$")` automatically filters out any directory inside `build/`! Additionally, registering via `variant.sources.kotlin?.addGeneratedSourceDirectory` does not even add to `CommonExtension.sourceSets`, giving double protection against `ktfmtCheck` scanning generated code. Note also `KtfmtPlugin.kt:143` registers `ktfmtCheckScripts` on `*.kts` in `projectDir`, so `build.gradle.kts`, `settings.gradle.kts`, and `app/build.gradle.kts` MUST themselves conform to `kotlinLangStyle()` (4-space indent)!

### Pattern 2: OpenAPI Generator `7.28.0` (`jvm-retrofit2` + `kotlinx_serialization`)

- **What:** Configure `org.openapi.generator` (`7.28.0` from Gradle Plugin Portal) with `generatorName.set("kotlin")`, `library.set("jvm-retrofit2")`, `validateSpec.set(true)`, `inputSpec` pointing to `rootProject.file("api/teldrive.openapi.yaml")`, `outputDir` pointing to `layout.buildDirectory.dir("generated/openapi")`, and package coordinates `io.github.mndl27.teldrive.data.remote.generated`.
- **Verified mandatory `openapiGeneratorIgnoreList` & `typeMappings`:**
  1. `openapiGeneratorIgnoreList` MUST ignore `**/infrastructure/ApiClient.kt` and `**/auth/**` (plus `README.md`, `build.gradle`, `settings.gradle`, `proguard-rules.pro` and `omitGradleWrapper = "true"`), because `ApiClient.kt.mustache` unconditionally imports `retrofit2.converter.scalars.ScalarsConverterFactory` and D-18 explicitly bypasses generated `ApiClient` auth wrappers.
  2. `typeMappings` + `importMappings` MUST map `"object"` and `"AnyType"` to `kotlinx.serialization.json.JsonElement` so `additionalProperties: {}` schemas (like `ErrorDetail.details`) generate `Map<String, JsonElement>` instead of `@Contextual Map<String, kotlin.Any>` (which fails `kotlinx.serialization` compilation).
  3. Mapping `"UUID"`, `"uuid"`, `"URI"`, `"uri"` to `"kotlin.String"` (matching `dateLibrary = "string"`) ensures every generated `@Serializable` DTO uses standard `String` types compatible directly with `DefaultAppContainer`'s `Json` instance (`ignoreUnknownKeys = true`, `explicitNulls = false`, `coerceInputValues = true`) without requiring `Serializer.kotlinxSerializationAdapters`.

### Pattern 3: Manual `AppContainer` & `DefaultAppContainer` (`di/`)

- **What:** `TeldriveApp : Application` creates `val container: AppContainer by lazy { DefaultAppContainer(this) }` (or initializes in `onCreate()`), enables debug `StrictMode` when `BuildConfig.DEBUG`, and exposes `AppContainer` with:
  - `json: Json`
  - `baseOkHttpClient: OkHttpClient`
  - `dispatchers: DispatcherProvider` (`io`, `default`, `main`)
  - `createRetrofit(baseUrl: String = PLACEHOLDER_BASE_URL): Retrofit`
  - Inline/typed helper `inline fun <reified T> createApi(baseUrl: String = PLACEHOLDER_BASE_URL): T = createRetrofit(baseUrl).create(T::class.java)` (or `createApi(serviceClass: Class<T>, baseUrl: String)`).
- **Important baseUrl rule:** Retrofit requires `baseUrl` to end with `/` (e.g. `"https://placeholder.invalid/"`). Because `KotlinClientCodegen` strips the leading `/` from `@GET("v1/files")` and `@GET("health/live")`, `Retrofit.Builder().baseUrl(normalizedBaseUrl)` works seamlessly with both root-mounted (`https://host/`) and `/api/`-prefixed (`https://host/api/`) server URLs.

### Pattern 4: Navigation 3 (`1.2.2`) Host + Lifecycle `ViewModelStoreNavEntryDecorator` (`2.10.0`)

- **What:** Verified against `navigation3-runtime-android:1.2.2`, `navigation3-ui-android:1.2.2`, and `lifecycle-viewmodel-navigation3-android:2.10.0` sources:
  - `AppRoute` is a `@Serializable sealed interface AppRoute : NavKey` (`Setup`, `Login`, `Files`).
  - `rememberNavBackStack(AppRoute.Setup)` creates a process-death-safe `NavBackStack<NavKey>`.
  - **Crucial signature detail:** In `navigation3-ui:1.2.2`, the legacy single-`sceneStrategy` `NavDisplay(...)` overload is **`@Deprecated(..., level = DeprecationLevel.HIDDEN)`**. Use the active overload taking `sceneStrategies: List<SceneStrategy<T>> = listOf(SinglePaneSceneStrategy())` (or omit `sceneStrategies` to use the default), plus `entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator())` and `entryProvider = entryProvider { entry<AppRoute.Setup> { ... } ... }`.

### Anti-Patterns to Avoid

- **Applying `org.jetbrains.kotlin.android` with AGP 9.5.3:** Causes immediate Gradle configuration failure (`Cannot add extension with name 'kotlin'`).
- **Using `kotlin.sourceSets` or `android.sourceSets["main"].java` for generated Kotlin sources:** Unsupported under AGP 9 built-in Kotlin; use `android.sourceSets["main"].kotlin` or Variant API `variant.sources.kotlin?.addGeneratedSourceDirectory(...)`.
- **Using `com.squareup.okhttp3:mockwebserver` package imports (`okhttp3.mockwebserver.*`) with `mockwebserver3:5.5.1`:** `mockwebserver3:5.5.1` uses package `mockwebserver3` (`MockWebServer`, `MockResponse`, `RecordedRequest`).
- **Calling generated `FilesApi.downloadFile` for file downloads or `AuthenticationApi.telegramQRLoginPoll` directly in Phase 3/4:** `downloadFile` lacks `@Streaming` (OOM risk), and `telegramQRLoginPoll` binds only HTTP `200` (`TokenPair`) and throws on `202 Accepted` (`TelegramQRLoginResponse`).
- **Enabling `org.gradle.configuration-cache=true` blindly without testing CI:** Although `GenerateTask` (`7.28.0`) uses `WorkerExecutor` and `FileSystemOperations` in `doWork()`, `GenerateTask` still calls `project.objects.fileCollection()` on `schemaLocations` and `inputSpecFiles`, and `ktfmt-gradle` + AGP 9.5 + `openApiGenerate` interaction under configuration cache has not been run locally. Keep `false` initially or test in a CI commit before locking `true`.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| REST client & Teldrive JSON DTOs | Hand-written `HttpURLConnection` / manual `OkHttp` JSON parsing (`TeldriveClient.kt`, `Models.kt`) | `org.openapi.generator:7.28.0` (`kotlin` / `jvm-retrofit2` / `kotlinx_serialization`) + `Retrofit 3.0.0` | Teldrive `2.0.14` exposes 95 paths and 116 schemas; hand-rolling invites schema drift and subtle serialization bugs. |
| Kotlin formatting checks | Custom regex / editorconfig scripts | `com.ncorti.ktfmt.gradle:0.28.0` (`kotlinLangStyle()`) | Deterministic AST formatting across `.kt` and `.kts` files with zero style debates. |
| Navigation back-stack state saving & per-route ViewModel scoping | Custom `when (route)` mutableStateOf state machine in `MainActivity` | `androidx.navigation3:navigation3-{runtime,ui}:1.2.2` + `lifecycle-viewmodel-navigation3:2.10.0` | Handles `SavedState` persistence across process death and scopes `ViewModelStore` per `NavEntry`. |
| Mock HTTP test server | Custom `ServerSocket` loop in unit tests | `com.squareup.okhttp3:mockwebserver3:5.5.1` | Deterministic request capture, TLS/WebSocket testing, zero raw socket bugs. |
| OpenAPI spec YAML edits | Local patches to `api/teldrive.openapi.yaml` | Gradle `openApiGenerate` `typeMappings` + `importMappings` + `openapiGeneratorIgnoreList` | Preserves SHA-256 parity with upstream `tgdrive/teldrive` `2.0.14` (D-14). |

**Key insight:** Every custom replacement in the 7-file prototype (`QrLogin.kt` raw RFC 6455 socket, `TeldriveClient.kt` string-concatenated URLs, `MainActivity.kt` inline screen switching) broke on real-world edge cases (TLS, URL encoding, process death, error envelopes). Phase 1 replaces the foundation with battle-tested libraries verified from official sources.

---

## Runtime State Inventory

> Phase 1 performs an identity & package migration (`com.tgdrive.app` → `io.github.mndl27.teldrive`) and deletes the 7 prototype Kotlin files + `androidx.security:security-crypto`.

| Category | Items Found | Action Required |
|----------|-------------|------------------|
| **Stored data** | Prototype `MainActivity.kt:65` (`getSharedPreferences("td_onboard", Context.MODE_PRIVATE)`), `OnboardingScreen.kt:58` (`context.getSharedPreferences("td_onboard", Context.MODE_PRIVATE)`), and `TokenStore.kt:16` (`"td_tokens"` / `const val KEY = "teldrive_jwt"` at `TokenStore.kt:31`) stored prototype preferences under `com.tgdrive.app` (`app/build.gradle.kts:12`: `applicationId = "com.tgdrive.app"`). | **None (clean break by design):** Changing `applicationId` from `"com.tgdrive.app"` to `"io.github.mndl27.teldrive"` (D-01) isolates the new app in a fresh Android app sandbox; prototype installs remain separate (`com.tgdrive.app`) with no shared storage or migration needed (D-01, D-19). Delete prototype files in Phase 1. |
| **Live service config** | None in external services; prototype `README.md:18` (`Verified live against http://172.19.0.10:8080/api:`) & `MainActivity.kt:47-49` (`private val tdHost = "172.19.0.10"`, `private val tdPort = 8080`, `private val tdApiBase = "http://$tdHost:$tdPort/api"`) hardcoded local LAN IP targeting `v1.8.3` (`README.md:3`). | **Code/doc edit:** Delete `MainActivity.kt` hardcoding in Phase 1 and rewrite `README.md` for `Teldrive v2.0.14+` and dynamic server setup in Phase 2 (D-19, D-27). Also update `.github/workflows/` from `android.yml` to `ci.yml` (D-31). |
| **OS-registered state** | Existing `.github/workflows/android.yml:47-63` (`uses: softprops/action-gh-release@v2`, `files: app/build/outputs/apk/debug/app-debug.apk`) created prerelease GitHub Releases on every push to `main`; Android launcher registered `com.tgdrive.app` via `AndroidManifest.xml:17` (`android:name=".MainActivity"`). | **Workflow replacement:** Replace `.github/workflows/android.yml` with `.github/workflows/ci.yml` removing push auto-releases (D-31). Android manifest updates `application` `android:name=".TeldriveApp"` inside `io.github.mndl27.teldrive` with debug `applicationIdSuffix = ".debug"` (`"Teldrive Debug"`) for side-by-side install (D-03, D-07). |
| **Secrets/env vars** | `.github/workflows/android.yml:65` (`GITHUB_TOKEN: ${{ secrets.GITHUB_TOKEN }}`) referenced the default Actions token for `softprops/action-gh-release`. No other secrets or `.env` files exist in the repo. | **Remove release step:** New `ci.yml` only needs `permissions: contents: read` for `actions/checkout` and `actions/upload-artifact` (no release publishing on CI). |
| **Build artifacts** | Prototype `build/` outputs are gitignored (`.gitignore:3`: `build/`); `gradle/wrapper/gradle-wrapper.properties:1` (`distributionUrl=https\://services.gradle.org/distributions/gradle-8.7-bin.zip`) and `gradle/wrapper/gradle-wrapper.jar` (`SHA-256 cb0da6751c2b753a16ac168bb354870ebb1e162e9083f116729cec9c781156b8`) are Gradle `8.7`. | **Wrapper upgrade:** Replace `gradle/wrapper/gradle-wrapper.jar`, `gradlew` (`SHA-256 e01b5c97892572c82405c02b96a3382379100e7d825ce7c48883d95c26928750` for `9.9.1`), and `gradle-wrapper.properties` with Gradle `9.9.1` official artifacts and pinned SHA-256s (D-08). Remove any stale IDE `.idea/`/`build/` caches on developer machines. |

---

## OpenAPI `2.0.14` Contract & Endpoint Coverage Audit (Per D-14, D-15)

### Provenance Metadata (Verified Live from `tgdrive/teldrive`)

- **Tag:** `2.0.14` *(note: upstream Git tags do **not** use a `v` prefix — tag ref is `refs/tags/2.0.14`, published `2026-11-20T07:05:19Z`)* (`[VERIFIED: gh api repos/tgdrive/teldrive/git/ref/tags/2.0.14]`)
- **Tag Object SHA:** `0e8be6c4fab55137a1fa96c5353a8a30c4c7a7c3`
- **Dereferenced Commit SHA:** `a7c3e59f979e20a1d01bb3be77f5a7e96a9b7dc7`
- **Upstream Path:** `openapi/teldrive.openapi.yaml` (`232,736` bytes, `8,266` lines)
- **Immutable Source URL:** `https://raw.githubusercontent.com/tgdrive/teldrive/a7c3e59f979e20a1d01bb3be77f5a7e96a9b7dc7/openapi/teldrive.openapi.yaml` (tag URL: `https://raw.githubusercontent.com/tgdrive/teldrive/2.0.14/openapi/teldrive.openapi.yaml`)
- **SHA-256:** `bdfcb3cac77bef311ac143a25b4c01bc2f93bdeceaad72b9cbdf337f6e392060`
- **Spec Metadata:** OpenAPI `3.0.0`, `servers: [{ url: '/api' }]`, `95` paths (`18` API tags), `116` component schemas, `4` security schemes (`CookieAuth` `teldrive_access`, `BearerAuth`, `ExternalApiKeyAuth` `X-Api-Key`, `EventTicketAuth` `ticket`).

### Critical Contract Differences (`v1.8.3` Prototype/Plan vs Actual `2.0.14` Server & Spec)

Inspecting `openapi/teldrive.openapi.yaml` and `tgdrive/teldrive` Go server code (`internal/app/webui.go`, `internal/health/service.go`, `internal/api/handler_domains.go`, `internal/api/raw.go`, `internal/api/security.go`) revealed major differences between the legacy `v1.8.3` assumptions and `2.0.14`:

| Capability (Phase) | Legacy / Plan Assumption | Actual Teldrive `2.0.14` Contract | Generated vs Manual Boundary (D-15) |
|--------------------|--------------------------|-------------------------------------|-------------------------------------|
| **Reachability & Version Probe (Phase 2 `SETUP-01`)** | `GET /api/version` | **`/api/version` does NOT exist in `2.0.14`.** `routeApplication()` mounts only `ogen` routes at `/api/*`, `/v1/*`, `/health/*`. Version & liveness are **`GET /health/live`** (`healthLive`) and **`GET /health/ready`** (`healthReady`), returning `HealthStatus { status: "ok" \| "degraded", version: String }`. | **Generated:** `SystemApi.healthLive()` / `SystemApi.healthReady()`. Note: strips leading `/` so `baseUrl("https://host/api/")` calls `/api/health/live` (equivalent to `/health/live`). |
| **Telegram QR Login (Phase 3 `AUTH-01`)** | WebSocket `GET /api/auth/ws` | **`/api/auth/ws` does NOT exist in `2.0.14`.** Replaced by stateless REST polling: `POST /v1/auth/telegram/qr/start` (`201 TelegramQRLoginResponse { flowId, expiresAt, state, qrUrl, qrExpiresAt }`, requires `Idempotency-Key` UUID header) + `POST /v1/auth/telegram/qr/poll` (`{ flowId }`, requires `Idempotency-Key` header), returning **`202` (`TelegramQRLoginResponse`) while pending** or **`200` (`TokenPair { accessToken, refreshToken, tokenType, expiresIn }`) on completion**, plus `POST /v1/auth/telegram/verify-password` for 2FA. | **Hybrid (Manual Adapter Required for Poll):** `AuthenticationApi.telegramQRLoginStart()` and `telegramLoginVerifyPassword()` work from generated Retrofit, **HOWEVER `AuthenticationApi.telegramQRLoginPoll()` generates `Response<TokenPair>` (ignoring the `202` response schema) and throws `SerializationException` on `202 Accepted`!** Phase 3 must use a manual Retrofit/OkHttp call in `core/network/manual/` returning `Response<ResponseBody>` and branching on `code() == 200` vs `202`. |
| **API Key / Bearer Auth & Token Refresh (Phase 3 `AUTH-02`, `SESSION-01`)** | Single static JWT; no refresh endpoint | Supports `Authorization: Bearer <jwt>` AND `X-Api-Key: <key>`. `GET /v1/me` (`AccountApi.getCurrentUser()`) validates either auth method and returns `UserProfile`. `POST /v1/auth/refresh` (`AuthenticationApi.refreshSession()`) rotates `TokenPair`. `POST /v1/auth/logout` (`AccountApi.logoutSession()`) revokes session (`204`). | **Generated:** `AccountApi.getCurrentUser()`, `AccountApi.logoutSession()`, `AuthenticationApi.refreshSession()`. |
| **Folder Browsing & Cursor Pagination (Phase 4 `FILES-01`, `FILES-02`)** | `GET /api/files` returning `TeldriveFile` (`type`, `encrypted`, `meta.totalPages`) | **`GET /v1/files`** (`FilesApi.listFiles(...)`) returns `ListFiles200Response { items: List<FileEntry>, nextCursor: String? }`. `FileEntry` fields are `id`, `parentId?`, `name`, `kind` (`"file"` \| `"folder"`), `mimeType?`, `size?`, `hash?`, `encryption: Boolean`, `status`, `modTime`, `generation`, `createdAt`, `updatedAt`, `parentPath?`. | **Generated:** `FilesApi.listFiles(...)` + `FileEntry` mapped in `data/mapper/FileMapper.kt` to domain `DriveItem` / `FilePage`. |
| **Streaming File Downloads (Phase 4 `FILES-03`)** | `/api/files/{id}/{name}?d=1` | **`GET /v1/files/{fileId}/content/{fileName}`** (and legacy `GET /v1/files/{fileId}/content`) with `?d=1` / `?download=1`, `Range`, and `If-None-Match` (`200` / `206` `application/octet-stream`, `x-ogen-raw-response: true`). | **Manual OkHttp (Required):** `api.mustache` in OpenAPI Generator `7.28.0` **does NOT add `@Streaming`** to `Response<ResponseBody>` methods, which causes Retrofit to buffer the entire download in heap! Phase 4 `StreamDownloader` in `core/network/manual/` must use `OkHttpClient.newCall(Request)` directly (or a `@Streaming` manual Retrofit interface). |
| **Post-MVP-0 SSE & Chunked Uploads (`v0.4.0` / `v1.0.0`)** | `/events`, `/uploads/{id}` | `GET /v1/events` (`text/event-stream`) and `PUT /v1/uploads/{uploadId}/parts/{partNo}` (`application/octet-stream`). | **Manual OkHttp / `@Streaming`:** Same lack of `@Streaming` / streaming `RequestBody` chunking; route via `core/network/manual/` in `v0.4.0+`. |

### Additional `openApiGenerate` Audit Notes on `2.0.14` YAML
- **Tag-to-interface names:** 18 generated interfaces under `io.github.mndl27.teldrive.data.remote.generated.api`: `SystemApi`, `AuthenticationApi`, `AccountApi`, `FilesApi`, `FoldersApi`, `ChannelsApi`, `UploadsApi`, `SharesApi`, `PublicsharesApi`, `APIkeysApi`, `SessionsApi`, `UsersApi`, `AdministrationApi`, `BotsApi`, `EventsApi`, `JobsApi`, `PeriodicJobsApi`, `StorageApi`.
- **`allOf` enum parameters:** Query parameters like `FileListQuery.scope`, `status`, `searchType`, `sort`, `order` use `allOf: [$ref: ...]` with `default`. Generated `enum_class.mustache` overrides `toString()` to emit the lowercase wire value (`"folder"`, `"active"`, `"asc"`), ensuring Retrofit `@Query` serialization matches the server contract.
- **No Kotlin reserved-word field collisions:** Checked all 116 schema property names against Kotlin hard keywords (`in`, `object`, `val`, `var`, `is`, `when`, `class`, `fun`, `typealias`, etc.) — zero collisions found.

---

## Common Pitfalls

### Pitfall 1: OpenAPI Generator `AdditionalProperties` (`@Contextual Any`) Compilation Failure
**What goes wrong:** `teldrive.openapi.yaml` defines 15 `type: object, additionalProperties: {}` fields (including `ErrorDetail.details`). By default, OpenAPI Generator emits `@Contextual @SerialName("details") val details: kotlin.collections.Map<kotlin.String, kotlin.Any>? = null`. The `kotlinx.serialization` compiler plugin fails at compile time because `@Contextual` is attached to the `Map` property rather than the `Any` value type (`Serializer has not been found for type 'Any'`).
**Why it happens:** `data_class_opt_var.mustache` checks `{{^isEnum}}{{^isArray}}{{^isPrimitiveType}}{{^isModel}}@Contextual ...`, placing `@Contextual` before `Map<String, Any>` instead of `Any`.
**How to avoid:** Configure `typeMappings` + `importMappings` in `openApiGenerate` mapping `"object"` and `"AnyType"` to `kotlinx.serialization.json.JsonElement` (`Map<String, JsonElement>`). Verified against `ContextualSerializer.kt` in `kotlinx-serialization-core:1.13.0`: when a `@Contextual` property's type is itself `@Serializable`, `ContextualSerializer` falls back cleanly to the compiler-generated `MapSerializer(String.serializer(), JsonElement.serializer())`.
**Warning signs:** `Serializer has not been found for type 'Any'` during `compileDebugKotlin`.

### Pitfall 2: Generated `ApiClient.kt` Failing Compilation (`Unresolved reference: scalars`)
**What goes wrong:** `library = "jvm-retrofit2"` unconditionally generates `infrastructure/ApiClient.kt` containing `import retrofit2.converter.scalars.ScalarsConverterFactory` plus `auth/ApiKeyAuth.kt` and `auth/HttpBearerAuth.kt`. Compiling without `com.squareup.retrofit2:converter-scalars` fails build.
**Why it happens:** `KotlinClientCodegen.processJVMRetrofit2Library()` adds `ApiClient.kt` as a supporting file regardless of whether callers use it.
**How to avoid:** Add `"**/infrastructure/ApiClient.kt"`, `"**/auth/**"`, `"README.md"`, `"build.gradle"`, `"settings.gradle"`, `"proguard-rules.pro"` to `openapiGeneratorIgnoreList` and set `additionalProperties.put("omitGradleWrapper", "true")`. Keep `CollectionFormats.kt`, `ResponseExt.kt`, and `Serializer.kt` (because `*Api.kt` imports `CollectionFormats.*`). Also map `UUID`/`uuid`/`URI`/`uri` to `kotlin.String` so `DefaultAppContainer.json` never needs `Serializer.kotlinxSerializationAdapters`.
**Warning signs:** `Unresolved reference: scalars` or stray `build.gradle` inside `app/build/generated/openapi`.

### Pitfall 3: `compileSdk 37.1` Minor Version Syntax & CI `sdkmanager` Platform Mismatch
**What goes wrong:** Setting `compileSdk = 36` or `compileSdk = 37` fails dependency resolution / AAR metadata check on `compose-ui-android:1.13.0`, which explicitly requires `minCompileSdk=37, minCompileMinorSdk=1` (`[VERIFIED: ui-android-1.13.0.aar]`). Writing `compileSdk = 37.1` fails Kotlin DSL type-checking (`var compileSdk: Int?`).
**Why it happens:** AGP 9.5 uses `CompileSdkSpec` for minor API levels; `Int?` properties cannot accept `37.1`.
**How to avoid:** Use the verified AGP 9.5 DSL:
```kotlin
compileSdk {
    version = release(37) {
        minorApiLevel = 1
    }
}
```
And in `.github/workflows/ci.yml`, install `"platforms;android-37.1" "build-tools;36.0.0"` (both verified live in `repository2-3.xml`).
**Warning signs:** `AAR metadata check failed: minCompileSdk=37, minCompileMinorSdk=1` or `Failed to find target with hash string 'android-37.1'`.

### Pitfall 4: AGP 9.5.3 Built-in Kotlin Plugin Conflict & Source Set Wiring
**What goes wrong:** Applying `org.jetbrains.kotlin.android`, adding generated sources to `kotlin.sourceSets`, or adding Kotlin files to `android.sourceSets["main"].java` breaks AGP 9.5.3 builds. Similarly, omitting any Kotlin `2.4.21` plugin from root `build.gradle.kts` silently leaves built-in Kotlin on AGP 9.5.3's bundled `2.2.10`.
**Why it happens:** AGP 9 enables `android.builtInKotlin=true` and `android.newDsl=true` by default (`[CITED: developer.android.com/build/migrate-to-built-in-kotlin]`).
**How to avoid:** Do NOT apply `org.jetbrains.kotlin.android`; declare `alias(libs.plugins.kotlin.compose) apply false` and `alias(libs.plugins.kotlin.serialization) apply false` (`2.4.21`) in root `build.gradle.kts` (and apply both in `app/build.gradle.kts`), and register generated OpenAPI Kotlin sources via `variant.sources.kotlin?.addGeneratedSourceDirectory(...)` or `android.sourceSets.named("main") { kotlin.directories += ... }`.

### Pitfall 5: `ktfmtCheck` Failing on Gradle `.kts` Build Scripts or `build/` Sources
**What goes wrong:** `ktfmt-gradle:0.28.0` automatically creates `ktfmtCheckScripts` covering all `*.kts` files in `projectDir` (`KtfmtPlugin.kt:143`). An unformatted `build.gradle.kts`, `settings.gradle.kts`, or `app/build.gradle.kts` fails `./gradlew ktfmtCheck` in CI even when all `.kt` files pass!
**Why it happens:** `createScriptsTasks(project, project.projectDir, ...)` runs independently of Android source sets.
**How to avoid:** Format `build.gradle.kts`, `settings.gradle.kts`, and `app/build.gradle.kts` strictly with 4-space indentation, `kotlinLangStyle()` trailing commas, and 100-column max width (same as Kotlin files). Verify generated files in `app/build/generated/openapi` stay inside `build/` so `DEFAULT_SRC_SET_PATH_EXCLUSION_PATTERN` (`^(.*[\\/])?build([\\/].*)?$`) skips them.

### Pitfall 6: `openApiGenerate` Must Run Before `lintDebug` and `compileDebugKotlin`
**What goes wrong:** Running `./gradlew lintDebug` or `./gradlew testDebugUnitTest` without `openApiGenerate` wired as a task dependency causes Android Lint or Kotlin compilation to fail with unresolved generated API classes if `clean` ran first.
**Why it happens:** Simply adding a static path to `android.sourceSets["main"].kotlin.directories` does not automatically register the Gradle producer task dependency for `openApiGenerate`.
**How to avoid:** Wire `openApiGenerate` output through AGP 9 Variant API `androidComponents.onVariants { variant -> variant.sources.kotlin?.addGeneratedSourceDirectory(openApiTask, GenerateTask::outputDir) }` (which automatically propagates task-producer dependencies to Kotlin compile and Android Lint) **or** explicitly wire `android.sourceSets.named("main") { kotlin.directories += openApiKotlinSrc.get().asFile.path }` plus `tasks.withType<KotlinCompilationTask<*>>().configureEach { dependsOn("openApiGenerate") }` and `tasks.named("preBuild") { dependsOn("openApiGenerate") }`.
**Warning signs:** `./gradlew lintDebug` passing after `openApiGenerate` locally, then failing on a clean CI runner when run out of order.

### Pitfall 7: `MockWebServer3` Package & `NavDisplay` Deprecated Overload
**What goes wrong:** Using `okhttp3.mockwebserver.MockWebServer` (OkHttp 4) fails to compile with `mockwebserver3:5.5.1`; using `NavDisplay(backStack, sceneStrategy = SinglePaneSceneStrategy())` fails to resolve because the single-`sceneStrategy` overload in `navigation3-ui:1.2.2` is `@Deprecated(..., level = DeprecationLevel.HIDDEN)`.
**How to avoid:** Import `mockwebserver3.MockWebServer` and `mockwebserver3.MockResponse`; omit `sceneStrategies` (or pass `sceneStrategies = listOf(SinglePaneSceneStrategy())`) on `NavDisplay`.

### Pitfall 8: `validateSpec = true` Warnings vs Failures & Retrofit Missing `validateSpec`
**What goes wrong:** `teldrive.openapi.yaml` (`2.0.14`) uses vendor extensions (`x-ogen-raw-response`), empty security objects (`security: [{}]`), `format: http-date`, and `explode: false` on query params. While valid OpenAPI `3.0.0`, strict spec validation could emit warnings or reject unrecognised formats if `strictSpec` were true.
**How to avoid:** Keep `validateSpec.set(true)` and `strictSpec.set(false)` by default per D-17; only toggle `validateSpec.set(false)` if CI `openApiGenerate` fails on a non-fatal OpenAPI validator warning in the unmodified `2.0.14` spec.

---

## Code Examples

Verified patterns derived from official artifacts inspected during this session:

### 1. `gradle/wrapper/gradle-wrapper.properties` (Gradle `9.9.1`, D-08)

```properties
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-9.9.1-bin.zip
distributionSha256Sum=d8a18a7a841dd5df825d35a685fad6f2d7f12ac0c280e57b67c27b4a520ba228
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
networkTimeout=10000
validateDistributionUrl=true
```
*(Source: `[VERIFIED: https://gradle.org/release-checksums/]` — `gradle-wrapper.jar` SHA-256: `621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8`.)*

### 2. `gradle.properties` (D-13)

```properties
org.gradle.jvmargs=-Xmx4096m -Dfile.encoding=UTF-8
org.gradle.caching=true
org.gradle.parallel=true
# Keep disabled until first CI PR validates openApiGenerate + ktfmtCheck under configuration cache
org.gradle.configuration-cache=false
android.useAndroidX=true
android.nonTransitiveRClass=true
kotlin.code.style=official
```

### 3. `gradle/libs.versions.toml` (Full MVP-0 Catalog, D-09)

```toml
[versions]
# Verified 2026-12-03 against Google Maven, Maven Central, and Gradle Plugin Portal
agp = "9.5.3"
kotlin = "2.4.21"
composeBom = "2026.11.01"
coreKtx = "1.18.0"
activityCompose = "1.13.0"
lifecycle = "2.10.0"
navigation3 = "1.2.2"
okhttp = "5.5.1"
retrofit = "3.0.0"
kotlinxSerialization = "1.13.0"
kotlinxCoroutines = "1.11.0"
datastore = "1.3.0"
tink = "1.24.0"
zxing = "3.5.4"
work = "2.12.0"
coil = "3.6.3"
openApiGenerator = "7.28.0"
ktfmtGradle = "0.28.0"
junit = "4.13.2"

[libraries]
androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }
androidx-activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }

androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
androidx-compose-ui = { group = "androidx.compose.ui", name = "ui" }
androidx-compose-ui-tooling = { group = "androidx.compose.ui", name = "ui-tooling" }
androidx-compose-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
androidx-compose-material3 = { group = "androidx.compose.material3", name = "material3" }
androidx-compose-material-icons-extended = { group = "androidx.compose.material", name = "material-icons-extended" }

androidx-lifecycle-runtime-compose = { group = "androidx.lifecycle", name = "lifecycle-runtime-compose", version.ref = "lifecycle" }
androidx-lifecycle-viewmodel-compose = { group = "androidx.lifecycle", name = "lifecycle-viewmodel-compose", version.ref = "lifecycle" }
androidx-lifecycle-viewmodel-navigation3 = { group = "androidx.lifecycle", name = "lifecycle-viewmodel-navigation3", version.ref = "lifecycle" }

androidx-navigation3-runtime = { group = "androidx.navigation3", name = "navigation3-runtime", version.ref = "navigation3" }
androidx-navigation3-ui = { group = "androidx.navigation3", name = "navigation3-ui", version.ref = "navigation3" }

okhttp = { group = "com.squareup.okhttp3", name = "okhttp", version.ref = "okhttp" }
okhttp-logging-interceptor = { group = "com.squareup.okhttp3", name = "logging-interceptor", version.ref = "okhttp" }
okhttp-mockwebserver3 = { group = "com.squareup.okhttp3", name = "mockwebserver3", version.ref = "okhttp" }

retrofit = { group = "com.squareup.retrofit2", name = "retrofit", version.ref = "retrofit" }
retrofit-converter-kotlinx-serialization = { group = "com.squareup.retrofit2", name = "converter-kotlinx-serialization", version.ref = "retrofit" }

kotlinx-serialization-json = { group = "org.jetbrains.kotlinx", name = "kotlinx-serialization-json", version.ref = "kotlinxSerialization" }
kotlinx-coroutines-android = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-android", version.ref = "kotlinxCoroutines" }
kotlinx-coroutines-test = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-test", version.ref = "kotlinxCoroutines" }

# Staged for Phases 2-4 and Post-MVP-0 (declared in app/build.gradle.kts when activated)
androidx-datastore = { group = "androidx.datastore", name = "datastore", version.ref = "datastore" }
androidx-datastore-preferences = { group = "androidx.datastore", name = "datastore-preferences", version.ref = "datastore" }
androidx-datastore-tink = { group = "androidx.datastore", name = "datastore-tink", version.ref = "datastore" }
tink-android = { group = "com.google.crypto.tink", name = "tink-android", version.ref = "tink" }
zxing-core = { group = "com.google.zxing", name = "core", version.ref = "zxing" }
androidx-work-runtime-ktx = { group = "androidx.work", name = "work-runtime-ktx", version.ref = "work" }
coil-compose = { group = "io.coil-kt.coil3", name = "coil-compose", version.ref = "coil" }
coil-network-okhttp = { group = "io.coil-kt.coil3", name = "coil-network-okhttp", version.ref = "coil" }

junit = { group = "junit", name = "junit", version.ref = "junit" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
openapi-generator = { id = "org.openapi.generator", version.ref = "openApiGenerator" }
ktfmt = { id = "com.ncorti.ktfmt.gradle", version.ref = "ktfmtGradle" }
```

### 4. Root `build.gradle.kts` & `app/build.gradle.kts` Key Wiring

```kotlin
// Root build.gradle.kts
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.openapi.generator) apply false
    alias(libs.plugins.ktfmt) apply false
}
```

```kotlin
// app/build.gradle.kts (key verified blocks — format with 4-space ktfmt kotlinLangStyle)
import org.openapitools.generator.gradle.plugin.tasks.GenerateTask

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.openapi.generator)
    alias(libs.plugins.ktfmt)
}

val openApiGeneratedRoot = layout.buildDirectory.dir("generated/openapi")
val openApiKotlinSrc = layout.buildDirectory.dir("generated/openapi/src/main/kotlin")

android {
    namespace = "io.github.mndl27.teldrive"

    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "io.github.mndl27.teldrive"
        minSdk = 26
        targetSdk = 36
        versionCode = (project.findProperty("versionCode") as? String)?.toIntOrNull() ?: 1
        versionName = project.findProperty("versionName") as? String ?: "0.2.0"
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        disable += setOf("GradleDependency", "NewerVersionAvailable")
    }
}

kotlin {
    jvmToolchain(17)
}

ktfmt {
    kotlinLangStyle()
}

openApiGenerate {
    generatorName.set("kotlin")
    library.set("jvm-retrofit2")
    inputSpec.set(rootProject.file("api/teldrive.openapi.yaml").absolutePath)
    outputDir.set(openApiGeneratedRoot.get().asFile.absolutePath)
    packageName.set("io.github.mndl27.teldrive.data.remote.generated")
    apiPackage.set("io.github.mndl27.teldrive.data.remote.generated.api")
    modelPackage.set("io.github.mndl27.teldrive.data.remote.generated.model")
    invokerPackage.set("io.github.mndl27.teldrive.data.remote.generated.infrastructure")
    validateSpec.set(true)
    generateApiTests.set(false)
    generateModelTests.set(false)
    generateApiDocumentation.set(false)
    generateModelDocumentation.set(false)
    cleanupOutput.set(true)
    configOptions.set(
        mapOf(
            "serializationLibrary" to "kotlinx_serialization",
            "useCoroutines" to "true",
            "dateLibrary" to "string",
            "enumPropertyNaming" to "UPPERCASE",
            "omitGradleWrapper" to "true",
        ),
    )
    typeMappings.set(
        mapOf(
            "object" to "kotlinx.serialization.json.JsonElement",
            "AnyType" to "kotlinx.serialization.json.JsonElement",
            "UUID" to "kotlin.String",
            "uuid" to "kotlin.String",
            "URI" to "kotlin.String",
            "uri" to "kotlin.String",
        ),
    )
    importMappings.set(
        mapOf(
            "kotlinx.serialization.json.JsonElement" to "kotlinx.serialization.json.JsonElement",
        ),
    )
    openapiGeneratorIgnoreList.set(
        listOf(
            "**/infrastructure/ApiClient.kt",
            "**/auth/**",
            "README.md",
            "build.gradle",
            "settings.gradle",
            "proguard-rules.pro",
        ),
    )
}

// Wire openApiGenerate automatically into AGP 9 Kotlin compilation & lint via Variant API
// (Also avoids adding build/ directory to CommonExtension.sourceSets checked by ktfmt)
androidComponents {
    onVariants { variant ->
        val openApiTask = tasks.named<GenerateTask>("openApiGenerate")
        variant.sources.kotlin?.addGeneratedSourceDirectory(openApiTask, GenerateTask::outputDir)
    }
}
```
*(Note: Verified against `SourceDirectories.kt` in `gradle-api-9.5.3-sources.jar`: `addGeneratedSourceDirectory(TaskProvider<T>, (T) -> DirectoryProperty)` calls `.convention(...)` on the returned `DirectoryProperty`, which leaves explicit `outputDir.set(...)` intact (`app/build/generated/openapi`) and wires Kotlin compile + Android Lint task dependencies automatically. If multiple variants emit a duplicate-producer warning, fall back to `android.sourceSets.named("main") { kotlin.directories += openApiKotlinSrc.get().asFile.path }` plus `tasks.named("preBuild") { dependsOn("openApiGenerate") }` and `tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach { dependsOn("openApiGenerate") }`.)*

Let's also verify `verifyFossDependencies` task pattern:
```kotlin
tasks.register("verifyFossDependencies") {
    val runtimeClasspath = configurations.named("debugRuntimeClasspath")
    doLast {
        val forbidden = listOf("com.google.android.gms", "com.google.firebase", "com.google.android.play")
        val offenders =
            runtimeClasspath
                .get()
                .resolvedConfiguration
                .resolvedArtifacts
                .map { it.moduleVersion.id }
                .filter { id -> forbidden.any { prefix -> id.group.startsWith(prefix) } }
        if (offenders.isNotEmpty()) {
            error("Forbidden non-FOSS dependencies found on debugRuntimeClasspath: $offenders")
        }
    }
}
```

### 5. `Navigation 3` (`1.2.2`) + `Lifecycle` (`2.10.0`) Shell (`TeldriveNavHost.kt`)

```kotlin
// Source: navigation3-runtime-1.2.2, navigation3-ui-1.2.2, lifecycle-viewmodel-navigation3-2.10.0
package io.github.mndl27.teldrive.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.mndl27.teldrive.feature.setup.ServerSetupScreen
import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute : NavKey {
    @Serializable data object Setup : AppRoute
    @Serializable data object Login : AppRoute
    @Serializable data object Files : AppRoute
}

@Composable
fun TeldriveNavHost(modifier: Modifier = Modifier) {
    val backStack = rememberNavBackStack(AppRoute.Setup)
    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators =
            listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
        entryProvider =
            entryProvider {
                entry<AppRoute.Setup> { ServerSetupScreen() }
                entry<AppRoute.Login> { ServerSetupScreen() }
                entry<AppRoute.Files> { ServerSetupScreen() }
            },
    )
}
```

### 6. `DefaultAppContainer` (`Json`, `OkHttpClient`, `Retrofit`, D-21, D-22)

```kotlin
// Source: retrofit-3.0.0 converter-kotlinx-serialization & okhttp-5.5.1 logging-interceptor
val json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
}

val logging =
    HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.HEADERS
        redactHeader("Authorization")
        redactHeader("X-Api-Key")
        redactHeader("Cookie")
        redactHeader("Set-Cookie")
    }

val baseOkHttpClient =
    OkHttpClient.Builder()
        .cookieJar(CookieJar.NO_COOKIES)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(
                chain
                    .request()
                    .newBuilder()
                    .header("User-Agent", "TeldriveAndroid/${BuildConfig.VERSION_NAME}")
                    .build(),
            )
        }
        .apply { if (BuildConfig.DEBUG) addInterceptor(logging) }
        .build()

fun createRetrofit(baseUrl: String = PLACEHOLDER_BASE_URL): Retrofit {
    val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
    return Retrofit.Builder()
        .baseUrl(normalized)
        .client(baseOkHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
}
```

### 7. `MockWebServer3` (`5.5.1`) Smoke Test Pattern (D-30)

```kotlin
// Source: mockwebserver3-5.5.1-sources.jar
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer

val server = MockWebServer()
server.start()
try {
    server.enqueue(
        MockResponse(
            code = 200,
            body = """{"status":"ok","version":"2.0.14"}""",
        ),
    )
    val api = container.createApi<SystemApi>(server.url("/api/").toString())
    val response = api.healthLive()
    assertEquals(200, response.code())
    assertEquals("2.0.14", response.body()?.version)
} finally {
    server.close()
}
```

### 8. `.github/workflows/ci.yml` (D-31)

```yaml
name: CI

on:
  push:
    branches: [main]
  pull_request:
    branches: [main]
  workflow_dispatch:

concurrency:
  group: ci-${{ github.ref }}
  cancel-in-progress: true

permissions:
  contents: read

jobs:
  verify:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v7

      - name: Setup JDK 17
        uses: actions/setup-java@v6
        with:
          java-version: "17"
          distribution: "temurin"
          cache: "gradle"

      - name: Setup Android SDK
        uses: android-actions/setup-android@v4
        with:
          packages: ""

      - name: Install Android 37.1 platform & build-tools 36.0.0
        run: sdkmanager "platforms;android-37.1" "build-tools;36.0.0"

      - name: Verify Gradle wrapper JAR checksum
        run: |
          echo "621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8  gradle/wrapper/gradle-wrapper.jar" | sha256sum -c -
          chmod +x gradlew

      - name: Verify OpenAPI, format, lint, unit tests, debug APK, and FOSS deps
        run: ./gradlew openApiGenerate ktfmtCheck lintDebug testDebugUnitTest assembleDebug verifyFossDependencies --no-daemon

      - name: Upload debug APK
        uses: actions/upload-artifact@v7
        with:
          name: app-debug-apk
          path: app/build/outputs/apk/debug/app-debug.apk
          if-no-files-found: error

      - name: Upload test and lint reports
        if: always()
        uses: actions/upload-artifact@v7
        with:
          name: build-reports
          path: |
            app/build/reports/tests/testDebugUnitTest/
            app/build/reports/lint-results-debug.*
          if-no-files-found: warn
```

---

## State of the Art

| Old Approach (Existing Repo) | Current Approach (Phase 1) | When Changed | Impact |
|------------------------------|----------------------------|--------------|--------|
| Gradle `8.7` + AGP `8.6.1` + `org.jetbrains.kotlin.android` `1.9.24` (`[VERIFIED: build.gradle.kts:3-4]`: `id("com.android.application") version "8.6.1"`, `id("org.jetbrains.kotlin.android") version "1.9.24"`) | Gradle `9.9.1` + AGP `9.5.3` built-in Kotlin (`2.4.21`) | AGP `9.0` (Jan 2026) | Removes `kotlin-android` plugin & `composeOptions.kotlinCompilerExtensionVersion`. |
| `compileSdk = 34`, `targetSdk = 34` (`[VERIFIED: app/build.gradle.kts:9,14]`: `compileSdk = 34`, `targetSdk = 34`) | `compileSdk { version = release(37) { minorApiLevel = 1 } }`, `targetSdk = 36` | Android 17 / Compose `1.13` (late 2026) | Satisfies Compose BOM `2026.11.01` `minCompileSdk=37.1` while deferring Android 17 `ACCESS_LOCAL_NETWORK` gating. |
| Raw `OkHttp` + hand-rolled RFC 6455 `QrLogin.kt` + `EncryptedSharedPreferences` | OpenAPI Generator `7.28.0` (`jvm-retrofit2` + `kotlinx.serialization`) + Navigation 3 `1.2.2` + DataStore/Tink staged | Teldrive `2.0.14` / `2026` | Replaces `v1.8.3` prototype with type-safe REST contract and modern Compose navigation. |
| `.github/workflows/android.yml` auto-releasing on every push | `.github/workflows/ci.yml` verification gates + artifact upload only | Phase 1 (`D-31`) | Prevents broken/unreviewed commits from publishing GitHub Releases. |

**Deprecated/outdated:**
- `org.jetbrains.kotlin.android`: incompatible with AGP 9.x built-in Kotlin.
- `androidx.security:security-crypto:1.1.0` (`EncryptedSharedPreferences`): deprecated; removed in Phase 1 (`D-19`).
- Single-`sceneStrategy` `NavDisplay` overload: `@Deprecated(..., level = DeprecationLevel.HIDDEN)` in `navigation3-ui:1.2.2`.
- `compileSdkVersion(Int)` DSL: deprecated for removal in AGP 10.0 (`CommonExtension.kt:528`).

---

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | `addGeneratedSourceDirectory(openApiTask, GenerateTask::outputDir)` binds `openApiGenerate` cleanly across `debug`/`release` variants in AGP `9.5.3` without warning. | Code Examples / Pattern 1 | Build/lint warning or ordering failure in CI; configured in Plan `01-03` (`app/build.gradle.kts`) and trivially resolved during Plan `01-06` remote CI verification by switching to `android.sourceSets.named("main") { kotlin.directories += openApiKotlinSrc.get().asFile.path }` + `tasks.named("preBuild") { dependsOn("openApiGenerate") }` + `KotlinCompilationTask` `dependsOn`. |
| A2 | `org.gradle.configuration-cache=true` compatibility with `openapi-generator-gradle-plugin:7.28.0` + `ktfmt-gradle:0.28.0` + AGP `9.5.3` is unverified at runtime locally (static source shows `WorkerExecutor` / `ProjectLayout` / `FileSystemOperations` in `GenerateTask.doWork()`, plus `project.objects.fileCollection()` at configuration time). | Pitfalls / `gradle.properties` | Enabling `configuration-cache=true` prematurely could fail CI; keeping it `false` initially per D-13 eliminates risk and allows testing in PR CI. |
| A3 | `openApiGenerate` with `validateSpec = true` passes without fatal error on unmodified `api/teldrive.openapi.yaml` (`2.0.14`). | Pitfall 8 / Code Examples | If OpenAPI Generator's parser flags a non-fatal warning as an error, flip `validateSpec.set(false)` per D-17 in Plan `01-03`'s `app/build.gradle.kts` during Plan `01-06` CI verification. |

---

## Open Questions (RESOLVED)

1. **Gradle `addGeneratedSourceDirectory(openApiTask, GenerateTask::outputDir)` vs `sourceSets.kotlin.directories` for `openApiGenerate`** — **RESOLVED:** Wire `variant.sources.kotlin?.addGeneratedSourceDirectory(openApiTask, GenerateTask::outputDir)` in Plan `01-03` (`app/build.gradle.kts`), with deterministic `android.sourceSets.named("main") { kotlin.directories += ... }` fallback in Plan `01-06` Task 3 remote CI if AGP emits any warning.
   - What we know: `GenerateTask.outputDir` is `app/build/generated/openapi`, while generated Kotlin files live under `src/main/kotlin/` inside `outputDir`. `addGeneratedSourceDirectory(openApiTask, GenerateTask::outputDir)` passes `GenerateTask`'s own `DirectoryProperty` and carries Gradle producer dependencies directly (`[VERIFIED: SourceDirectories.kt in gradle-api-9.5.3-sources.jar]`).
   - Disposition: Plan `01-03` configures `variant.sources.kotlin?.addGeneratedSourceDirectory(openApiTask, GenerateTask::outputDir)` in `app/build.gradle.kts`, and Plan `01-06` Task 3 verifies it on the remote Phase 1 PR CI run (`ubuntu-latest`, JDK 17) — switching cleanly to `android.sourceSets.named("main") { kotlin.directories += openApiKotlinSrc.get().asFile.path }` paired with `tasks.withType<KotlinCompilationTask<*>>().configureEach { dependsOn("openApiGenerate") }` and `tasks.named("preBuild") { dependsOn("openApiGenerate") }` if any multi-variant warning appears (since `build/` is excluded from `ktfmtCheck` automatically).

2. **Teldrive `2.0.14` vs `2.0.15` upstream release & `2.0.14` QR/Health endpoint naming in downstream Phase 2–3 docs** — **RESOLVED:** Lock `tgdrive/teldrive` `2.0.14` verbatim in Plan `01-02` (`D-14`) and document `2.0.14` `/health/live` & REST QR endpoints across `api/TELDRIVE_VERSION` (`01-02`), `README.md` (`01-02`), and `NetworkConfig.kt` (`01-04`) for downstream Phases 2–4.
   - What we know: `tgdrive/teldrive` released tag `2.0.15` on `2026-12-02` with identical path/schema sets (`Added paths: []`, `Removed paths: []`, `Added schemas: []`, `Removed schemas: []`, only minor doc/description edits). Meanwhile, `2.0.14` uses `GET /health/live` and `POST /v1/auth/telegram/qr/{start,poll}` instead of `v1.8.3`'s `/api/version` and `/api/auth/ws`.
   - Disposition: Keep `2.0.14` locked verbatim per `D-14` in Plan `01-02` (`api/teldrive.openapi.yaml` + `api/TELDRIVE_VERSION`), record the `2.0.14` manual-adapter notes (`GET /health/live`, REST QR `202` vs `200` polling, `@Streaming` downloads) in `api/TELDRIVE_VERSION` (`01-02`), `README.md` (`01-02`), and `NetworkConfig.kt` KDoc (`01-04`), and retain the full endpoint audit in `01-RESEARCH.md` so Phases 2–4 plan against the real `2.0.14` endpoints.

---

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| `gh` CLI | Remote GitHub inspection & Phase 1 PR/CI monitoring (D-32) | ✓ | Authenticated (`MNDL-27`) | — |
| `git` | Branching, commits, PR workflow | ✓ | Installed | — |
| `curl` / `python3` / `sha256sum` | Verifying & downloading upstream OpenAPI YAML & Gradle wrapper JAR | ✓ | Installed | — |
| `java` / `javac` (JDK 17) | Local Gradle builds & unit tests | ✗ | — | GitHub Actions `.github/workflows/ci.yml` (`ubuntu-latest` + Temurin JDK 17) per D-32 |
| `adb` / `sdkmanager` / Android SDK | Local lint, APK build, emulator launch | ✗ | — | GitHub Actions CI `android-actions/setup-android@v4` + manual human-verify APK launch per D-32 |

**Missing dependencies with no fallback:**
- None for Phase 1 codegen/CI execution (remote CI is explicitly authorized by D-32). Device launch verification (Success Criterion 3) requires a human-verify checkpoint with the CI `app-debug.apk` artifact.

---

## Validation Architecture

> Included because `workflow.nyquist_validation` is `true` in `.planning/config.json`.

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit `4.13.2` + `kotlinx-coroutines-test` `1.11.0` + `MockWebServer3` `5.5.1` |
| Config file | `app/build.gradle.kts` (`testImplementation` dependencies; no Robolectric in Phase 1) |
| Quick run command | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.*"` |
| Full suite command | `./gradlew openApiGenerate ktfmtCheck lintDebug testDebugUnitTest assembleDebug verifyFossDependencies` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| **TOOL-01** | OpenAPI codegen, `ktfmtCheck`, `lintDebug`, `testDebugUnitTest`, `assembleDebug`, and zero-GMS/Firebase check pass on JDK 17 | CI Build & Verification | `./gradlew openApiGenerate ktfmtCheck lintDebug testDebugUnitTest assembleDebug verifyFossDependencies` (CI) | ❌ Wave 0 |
| **TOOL-01** | `DefaultAppContainer` `Json` configuration (`ignoreUnknownKeys`, `explicitNulls=false`, `coerceInputValues`) + generated `SystemApi` / `FilesApi` Retrofit serialization against `MockWebServer3` | Pure-JVM Unit Test | `./gradlew :app:testDebugUnitTest --tests "*DefaultAppContainerTest"` | ❌ Wave 0 |
| **ARCH-01** | Source-import guard fails if any file under `feature/` or `navigation/` imports `data.remote.generated`, or if any source imports `androidx.security.crypto` | Pure-JVM Unit Test | `./gradlew :app:testDebugUnitTest --tests "*ArchitectureImportGuardTest"` | ❌ Wave 0 |
| **TOOL-01** (SC-3) | App launches on Android emulator/device to `ServerSetupScreen` via `TeldriveNavHost` + `AppContainer` | Manual Device Smoke | Install CI `app-debug.apk` (`io.github.mndl27.teldrive.debug`) and verify launch (D-32) | ❌ Human Verify |

### Sampling Rate
- **Per task commit:** Commit locally; push to Phase 1 PR branch and verify `.github/workflows/ci.yml` status via `gh run watch` (since local JDK/SDK are absent per D-32).
- **Per wave merge:** Full CI suite green (`openApiGenerate ktfmtCheck lintDebug testDebugUnitTest assembleDebug verifyFossDependencies`).
- **Phase gate:** Full CI suite green + manual device-launch verification of CI `app-debug.apk` before `/gsd-verify-work`.

### Wave 0 Gaps
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt` — covers `TOOL-01` (`Json` defaults + generated OpenAPI Retrofit/DTO serialization via `MockWebServer3`)
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/architecture/ArchitectureImportGuardTest.kt` — covers `ARCH-01` (`feature/` & `navigation/` import boundary) and `ARCH-02` (`androidx.security.crypto` absence)
- [ ] `.github/workflows/ci.yml` — replaces `.github/workflows/android.yml` for JDK 17 + `platforms;android-37.1` remote execution

---

## Security Domain

> Required because `security_enforcement` is `true` in `.planning/config.json`.

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | No (deferred to Phase 3) | No auth flows implemented in Phase 1; `CookieJar.NO_COOKIES` enforced on `baseOkHttpClient` (D-22). |
| V3 Session Management | No (deferred to Phase 2–3) | `allowBackup="false"` retained in `AndroidManifest.xml` (D-07); `androidx.security:security-crypto` removed (D-19). |
| V4 Access Control | No | — |
| V5 Input Validation | Yes (toolchain & spec integrity) | Pin `distributionSha256Sum` + verify `gradle-wrapper.jar` SHA-256 (D-08); verify `api/teldrive.openapi.yaml` SHA-256 (`api/TELDRIVE_VERSION`, D-14); `strict` FOSS repository policy (`FAIL_ON_PROJECT_REPOS`, `google()` + `mavenCentral()`, D-11). |
| V6 Cryptography | No (deferred to Phase 2) | Tink (`tink-android:1.24.0` + `datastore-tink:1.3.0`) staged in version catalog only. |

### Known Threat Patterns for Android / Gradle Supply Chain & Base HTTP Client

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Compromised Gradle wrapper / rogue binary repository | Tampering | Pin `distributionSha256Sum` in `gradle-wrapper.properties`, verify `gradle-wrapper.jar` SHA-256 (`621008afc...`) in CI, enforce `FAIL_ON_PROJECT_REPOS` without JitPack/snapshots (D-08, D-11). |
| Proprietary telemetry / Play Services leakage into FOSS build | Information Disclosure | Disable `dependenciesInfo` (`includeInApk = false`, `includeInBundle = false`), enforce `verifyFossDependencies` failing on `com.google.android.gms` / `com.google.firebase` / `com.google.android.play` (D-06, D-12). |
| Secret header leakage in HTTP debug logs | Information Disclosure | Restrict `HttpLoggingInterceptor` to `BuildConfig.DEBUG`, `Level.HEADERS`, and explicitly `redactHeader` for `Authorization`, `X-Api-Key`, `Cookie`, `Set-Cookie` (D-22). |
| Backup extraction of app data or closable leaks | Information Disclosure / DoS | Retain `android:allowBackup="false"` in `AndroidManifest.xml` (D-07) and enable `StrictMode` (`ThreadPolicy` + `detectLeakedClosableObjects()`) in `BuildConfig.DEBUG` (D-23). |

---

## Sources

### Primary (HIGH confidence — Live Registry & Published Source Artifact Inspection)
- Google Maven Repository (`https://dl.google.com/dl/android/maven2/...`) — Verified `com.android.tools.build:gradle:9.5.3` (`.module`, `.pom`, `AppPlugin.class` classfile `61.0`), `gradle-common-api:9.5.3-sources.jar` (`CompileSdkSpec.kt`, `CompileSdkReleaseSpec.kt`, `Lint.kt`), `gradle-api:9.5.3-sources.jar` (`CommonExtension.kt`, `BuildFeatures.kt`), `androidx.compose:compose-bom:2026.11.01` (`.pom`), `ui-android:1.13.0` (`aar-metadata.properties` `minCompileSdk=37, minCompileMinorSdk=1`), `material3-android:1.5.0`, `ui-tooling-preview-android:1.13.0` (`PreviewLightDark`), `navigation3-{runtime,ui}-android:1.2.2`, `activity-compose:1.13.0`, `lifecycle-*-2.10.0`, `datastore-*-1.3.0`, `work-runtime-ktx:2.12.0`, `core-ktx:1.18.0`.
- Maven Central (`https://repo1.maven.org/maven2/...`) — Verified `kotlin-stdlib:2.4.21`, `org.jetbrains.kotlin.plugin.{compose,serialization}:2.4.21`, `okhttp:5.5.1`, `logging-interceptor:5.5.1`, `mockwebserver3:5.5.1`, `retrofit:3.0.0`, `converter-kotlinx-serialization:3.0.0`, `kotlinx-serialization-{json,core}:1.13.0`, `kotlinx-coroutines-{android,test}:1.11.0`, `tink-android:1.24.0`, `zxing/core:3.5.4`, `coil-compose:3.6.3`, `coil-network-okhttp:3.6.3`, `junit:4.13.2`, `openapi-generator:7.28.0` (`KotlinClientCodegen.java`, `AbstractKotlinCodegen.java`, `DefaultGenerator.java`, Mustache templates).
- Gradle Plugin Portal (`https://plugins.gradle.org/m2/...`) — Verified `org.openapitools:openapi-generator-gradle-plugin:7.28.0` (`GenerateTask.kt`, `OpenApiGeneratorPlugin.kt`) and `com.ncorti.ktfmt.gradle:0.28.0` (`KtfmtPlugin.kt`, `KtfmtAndroidUtils.kt`, `KtfmtExtension.kt`, `KtfmtPluginUtils.kt`).
- Gradle Official Distributions & Checksums (`https://services.gradle.org/versions/all`, `https://gradle.org/release-checksums/`, `https://docs.gradle.org/9.9.1/release-notes.html`, `https://raw.githubusercontent.com/gradle/gradle/v9.9.1/gradle/wrapper/gradle-wrapper.jar`) — Verified `9.9.1` `-bin.zip` SHA-256 and `gradle-wrapper.jar` SHA-256.
- Google Android SDK Repository (`https://dl.google.com/android/repository/repository2-3.xml`) — Verified `platforms;android-37.1`, `platforms;android-36`, `build-tools;36.0.0`, and `build-tools;37.0.0`.
- Upstream `tgdrive/teldrive` tag `2.0.14` (`https://github.com/tgdrive/teldrive/tree/2.0.14`) — Verified commit `a7c3e59f979e20a1d01bb3be77f5a7e96a9b7dc7`, `openapi/teldrive.openapi.yaml` (`SHA256: bdfcb3cac77bef311ac143a25b4c01bc2f93bdeceaad72b9cbdf337f6e392060`), `internal/app/webui.go`, `internal/health/service.go`, `internal/api/handler_domains.go`, `internal/api/raw.go`, `internal/api/security.go`.
- GitHub Actions Official Releases (`actions/checkout@v7.0.1`, `actions/setup-java@v6.3.0`, `android-actions/setup-android@v4.0.4`, `actions/upload-artifact@v7.0.2`) — Verified `node24` runtime and action inputs.

### Secondary (MEDIUM confidence — Official Developer Documentation)
- Android Developers AGP 9.5 Release Notes (`https://developer.android.com/build/releases/gradle-plugin`) — Compatibility table (Gradle min `9.6.0`, Build Tools min `36.0.0`, JDK `17`, max API level `37`).
- Android Developers AGP 9.0 Release Notes & Built-in Kotlin Migration (`https://developer.android.com/build/releases/agp-9-0-0-release-notes`, `https://developer.android.com/build/migrate-to-built-in-kotlin`) — KGP version alignment (`2.4.21`) and `AndroidSourceSet.kotlin` / `addGeneratedSourceDirectory` requirements.
- Android Developers StrictMode Reference (`https://developer.android.com/reference/android/os/StrictMode.VmPolicy.Builder`) — Verified `detectLeakedClosableObjects()` method name.

### Tertiary (LOW confidence)
- None (no unverified web searches used).

---

## Metadata

**Confidence breakdown:**
- Standard stack: **HIGH** — Every version pin, AAR `minCompileSdk`, JDK bytecode version, checksum, and transitive dependency list verified directly from official published registries/binaries.
- Architecture & OpenAPI Contract: **HIGH** — Inspected OpenAPI Generator `7.28.0` templates/source, Navigation 3 `1.2.2` source, Retrofit `3.0.0` source, and upstream Teldrive `2.0.14` OpenAPI YAML + Go router directly.
- Runtime execution (Gradle build/CI): **MEDIUM** — Host machine lacks JDK/Android SDK (D-32), so first-run Gradle configuration cache behavior and AGP Variant API generated-dir wiring (`A1`–`A3`) must be confirmed on the Phase 1 PR CI run.

**Research date:** 2026-12-03
**Valid until:** 2027-01-02 (30 days for stable pinned toolchain; Teldrive upstream `2.0.14` spec SHA is immutable)
