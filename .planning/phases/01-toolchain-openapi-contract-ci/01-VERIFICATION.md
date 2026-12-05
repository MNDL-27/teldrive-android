---
phase: 01-toolchain-openapi-contract-ci
verified: 2026-12-04T23:56:24Z
status: human_needed
score: 27/28 must-haves verified
covered_files:
  - ".github/workflows/ci.yml"
  - ".gitignore"
  - ".planning/phases/01-toolchain-openapi-contract-ci/01-01-PLAN.md"
  - ".planning/phases/01-toolchain-openapi-contract-ci/01-01-SUMMARY.md"
  - ".planning/phases/01-toolchain-openapi-contract-ci/01-02-PLAN.md"
  - ".planning/phases/01-toolchain-openapi-contract-ci/01-02-SUMMARY.md"
  - ".planning/phases/01-toolchain-openapi-contract-ci/01-03-PLAN.md"
  - ".planning/phases/01-toolchain-openapi-contract-ci/01-03-SUMMARY.md"
  - ".planning/phases/01-toolchain-openapi-contract-ci/01-04-PLAN.md"
  - ".planning/phases/01-toolchain-openapi-contract-ci/01-04-SUMMARY.md"
  - ".planning/phases/01-toolchain-openapi-contract-ci/01-05-PLAN.md"
  - ".planning/phases/01-toolchain-openapi-contract-ci/01-05-SUMMARY.md"
  - ".planning/phases/01-toolchain-openapi-contract-ci/01-06-PLAN.md"
  - ".planning/phases/01-toolchain-openapi-contract-ci/01-06-SUMMARY.md"
  - "README.md"
  - "api/TELDRIVE_VERSION"
  - "api/teldrive.openapi.yaml"
  - "app/build.gradle.kts"
  - "app/src/debug/res/values/strings.xml"
  - "app/src/main/AndroidManifest.xml"
  - "app/src/main/kotlin/io/github/mndl27/teldrive/MainActivity.kt"
  - "app/src/main/kotlin/io/github/mndl27/teldrive/TeldriveApp.kt"
  - "app/src/main/kotlin/io/github/mndl27/teldrive/core/dispatchers/DispatcherProvider.kt"
  - "app/src/main/kotlin/io/github/mndl27/teldrive/core/network/NetworkConfig.kt"
  - "app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Color.kt"
  - "app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Theme.kt"
  - "app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Type.kt"
  - "app/src/main/kotlin/io/github/mndl27/teldrive/di/AppContainer.kt"
  - "app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt"
  - "app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt"
  - "app/src/main/kotlin/io/github/mndl27/teldrive/navigation/AppRoute.kt"
  - "app/src/main/kotlin/io/github/mndl27/teldrive/navigation/TeldriveNavHost.kt"
  - "app/src/test/kotlin/io/github/mndl27/teldrive/architecture/ArchitectureImportGuardTest.kt"
  - "app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt"
  - "build.gradle.kts"
  - "gradle.properties"
  - "gradle/libs.versions.toml"
  - "gradle/wrapper/gradle-wrapper.jar"
  - "gradle/wrapper/gradle-wrapper.properties"
  - "gradlew"
  - "settings.gradle.kts"
covered_digest: "v4:sha256:d9033ca040e3a2b6fdef1ca2370c4b63290125579c94f6e65e3cf657ff3b5089"
behavior_unverified: 0
overrides_applied: 0
deferred:
  - truth: "The Phase 1 launch shell is static — ServerSetupScreen renders app metadata only, with no server URL entry, no URL normalization and no GET /health/live version probe."
    addressed_in: "Phase 2"
    evidence: "ROADMAP Phase 2 goal: \"...and a server setup screen with URL normalization and version probing\"; Phase 2 SC1: \"User can enter a LAN HTTP or remote HTTPS Teldrive URL; the app normalizes it, probes GET /health/live at the configured API base, checks the response version, and warns on incompatible or cleartext remote endpoints\"; plan 02-03: \"Build the server setup screen with URL normalization and a GET /health/live version probe\". Locked by D-25/D-26 in 01-CONTEXT.md (windows-ledger row 2)."
  - truth: "AppRoute.Login and AppRoute.Files exist but are unreachable placeholder entries that render the setup shell."
    addressed_in: "Phase 3 and Phase 4"
    evidence: "ROADMAP Phase 3 goal: \"...persisting credentials securely and routing to the file browser on success\"; Phase 3 SC2: \"On device, signing in via Open in Telegram or API key persists the encrypted credential and routes to the root folder\"; plan 03-02: \"Build LoginScreen and LoginViewModel with QR, Telegram, and API key paths\". ROADMAP Phase 4 goal: \"...browse root and nested folders with opaque cursor pagination...\"; plan 04-03: \"Build FilesScreen/FilesViewModel with drill-down, pagination, refresh, and download\". Locked by D-25/D-26 (windows-ledger row 3)."
human_verification:
  - test: "Install the CI debug APK on a device or emulator (gh run download 47312942390 --name app-debug-apk, then adb install -r app-debug.apk) and launch Teldrive Debug."
    expected: "The setup screen appears with title \"Teldrive Debug\", version \"0.2.0-debug\", target \"Teldrive v2.0.14+\" and the Phase 2 notice; the edge-to-edge layout is correct; system Back at Setup does not leave Setup; the setup screen is restored after rotating the device."
    why_human: "This is the phase's backstop truth (ROADMAP SC3) and the human-check declared in 01-06-PLAN.md Task 3. Application launch on an Android surface is the one claim no static check can settle, this host has no device or emulator (D-32), and no test exercises an application launch."
  - test: "Decide the disposition of the stale 01-01-PLAN.md artifact literal 'gradlew contains: GradleWrapperMain' (windows-ledger row 1): either amend the plan artifact metadata to the Gradle 9.x bootstrap form, or waive the ledger row citing the upstream byte-for-byte evidence."
    expected: "The plan artifact metadata and the windows ledger agree with the delivered launcher; no edit is made to gradlew itself, because its upstream byte-for-byte SHA-256 pin is the higher-priority contract enforced by CI."
    why_human: "Accepting a deviation from a written plan artifact contract is a maintainer decision. The mechanical artifact checker reports 'Missing pattern: GradleWrapperMain' and cannot know that the upstream Gradle 9.9.1 launcher itself never contains that string."
  - test: "On a device, open the setup screen at a large system font scale, launch the app in dark mode, and inspect the launcher icon."
    expected: "No setup-shell text is clipped at large font scales (windows-ledger row 5); the launch window does not flash white before the Compose content appears in dark mode (row 7); the launcher icon renders on-palette and as an adaptive icon (row 6)."
    why_human: "Font-scale clipping, the pre-Compose window background and adaptive-icon drawing are only observable on a rendered Android surface. No device or emulator is reachable from this host, so 01-UI-REVIEW.md could only derive these findings statically."
---

# Phase 01: Toolchain, OpenAPI Contract & CI Verification Report

**Phase Goal:** Establish a reproducible Android toolchain, vendor the Teldrive v2.0.14 OpenAPI contract, generate a Retrofit + kotlinx.serialization client, and add CI gates so every later phase builds on a verified foundation.
**Verified:** 2026-12-04T23:56:24Z
**Status:** human_needed
**Re-verification:** No — initial verification (no prior `01-VERIFICATION.md` existed)

## Verification Method

Goal-backward verification against the actual tree, not the SUMMARY narrative. The phase's own
gates were already green on the exact PR head `7e755df3…` (CI run `47312942390`), so the work here
was to establish whether the *goal* was achieved and to re-derive the provenance claims from
external sources rather than from the repository's own constants.

- 16 independent static gates over the delivered tree (wrapper/digest pins, repository policy,
  version catalog, provenance file, generator configuration, manifest, CI workflow, DI/core wiring,
  UI shell, ARCH-01 boundary, test inventory, debt markers) — all pass.
- 4 single-named JVM behavioural tests plus `:app:verifyGeneratedOpenApiDebug` and
  `:app:verifyFossDependencies` re-run locally on JDK 17 — all pass.
- 7 CI runs for PR #1 inspected, proving the Wave-2, Wave-3 and full-gate milestones on their exact
  head SHAs.
- 12 live upstream re-verifications (Gradle distribution checksum endpoint, upstream Gradle
  `gradlew` and `gradle-wrapper.jar`, upstream Teldrive tag + spec bytes, and 9 pinned artifact
  coordinates on Google Maven / Maven Central / the Gradle Plugin Portal) — all match.
- `gsd_run` gates: `verify.artifacts` (6 plans), `verify.key-links` (6 plans),
  `check.decision-coverage-verify` (32/32 decisions honoured), `verification.fingerprint`.

**Merged must-haves:** 28 = 4 ROADMAP success criteria + 26 plan truths, deduplicated per the
role's merge rule. `01-06`'s backstop truth ("The CI APK launches to ServerSetupScreen via
TeldriveApp, AppContainer and TeldriveNavHost") clearly restates ROADMAP SC3, so it is merged into
SC3 and SC3 carries the `verification: backstop` tier.

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
| --- | ------- | ---------- | -------------- |
| SC1 | The PR CI job passes OpenAPI generation, root and app formatting, generated Kotlin compilation, lint, JVM tests, debug APK assembly and FOSS dependency checks on JDK 17 with no AGP/Kotlin plugin warnings; Wave 2 proves generated Kotlin compilation and the app shell compiles at the end of Wave 3. | ✓ VERIFIED | CI run `47312942390` (head `7e755df3`, success) runs the exact 8-task gate on Temurin 17; log contains `OPENAPI_KOTLIN_COMPILED` and `BUILD SUCCESSFUL in 2m 58s`. Zero `AGP`/`KGP`/`kotlin`/`w:` warning lines in the 1471-line log; the only deprecations are the `actions/checkout` fetch hint, the `sdkmanager` notice and Gradle's own "incompatible with Gradle 10" notice. Wave-2 proof: run `47255542398` (head `c15d1ca`, `OPENAPI_KOTLIN_COMPILED`). Wave-3 app-shell proof: run `47287053434` (head `fb5f39fa`, `:app:compileDebugKotlin` executed, then `OPENAPI_KOTLIN_COMPILED`). |
| SC2 | Generated Retrofit interfaces and `@Serializable` DTOs compile under `app/build/generated/openapi` and are isolated from handwritten code outside `data/`. | ✓ VERIFIED | `:app:verifyGeneratedOpenApiDebug` re-run locally → `OPENAPI_KOTLIN_COMPILED` (asserts `SystemApi.class`, `FilesApi.class`, `HealthStatus.class` in the compiled output). Generated package is `io.github.mndl27.teldrive.data.remote.generated.{api,model,infrastructure}` under `layout.buildDirectory.dir("generated/openapi")`. Isolation: an independent re-scan of all 12 handwritten production sources (`main`/`debug`/`release`) found 0 references to `data.remote.generated` outside `data/`; `ArchitectureImportGuardTest.handwrittenSourcesOutsideDataNeverReferenceGeneratedTypes` re-run green. |
| SC3 | The app launches to the setup screen on an emulator/device through a thin Navigation 3 host and `AppContainer` (merged with the 01-06 backstop truth). | ⚠️ `insufficient_spec` (abstained) | Non-inferable (`verification: backstop`): no directly observed behaviour and no passing held-out test exists, so presence and wiring never qualify. The static chain is complete and wired (`AndroidManifest.xml` → `.TeldriveApp` → `TeldriveApp.onCreate` creates the `AppContainer` → `MainActivity` → `TeldriveNavHost` → `entry<AppRoute.Setup>` → `ServerSetupScreen`), but "launches on a device" needs a rendered Android surface. No device or emulator is reachable from this host (D-32). Routed to human verification — see item 1. |
| SC4 | Every dependency pin is verified against official release sources; any fallback pin is documented. | ✓ VERIFIED | All 19 version pins resolve at their declared official source: AGP 9.5.3, compose-bom 2026.11.01, navigation3-runtime 1.2.2 (Google Maven, HTTP 200); Kotlin 2.4.21, Retrofit 3.0.0, OkHttp 5.5.1, kotlinx-serialization 1.13.0 (Maven Central, 200); AGP/Kotlin/OpenAPI-Generator/ktfmt plugin markers (Google Maven / Plugin Portal, 200). The whole graph resolved from `google()`+`mavenCentral()` under `FAIL_ON_PROJECT_REPOS` in the green CI build. D-08 fallback: `gradle-9.8.1-bin.zip` sha256 `dce76f55…` equals the official `services.gradle.org` checksum endpoint and the CI fallback expectation, and the `gradle-wrapper.jar` nested in `gradle-9.8.1/lib/plugins/gradle-wrapper-main-9.8.1.jar` hashes to `3b8a2577…`, exactly the CI fallback value (documented in `gradle/libs.versions.toml:10-14`, `01-RESEARCH.md:129`, `.github/workflows/ci.yml:71-74`). |
| 01-01-T1 | The Gradle wrapper downloads and verifies the selected distribution with its pinned `distributionSha256Sum` and the matching official wrapper JAR checksum. | ✓ VERIFIED | `distributionUrl=gradle-9.9.1-bin.zip`; `distributionSha256Sum=d8a18a7a…` equals the live official `services.gradle.org/distributions/gradle-9.9.1-bin.zip.sha256`. `gradle/wrapper/gradle-wrapper.jar` is **byte-identical** to the upstream Gradle `v9.9.1` JAR (live fetch, sha256 `621008af…`) **and** byte-identical to the JAR the Gradle 9.9.1 `wrapper` task generates from the official distribution; its manifest declares `Main-Class: org.gradle.wrapper.GradleWrapperMain`. `gradlew` is **byte-identical** to the upstream Gradle `v9.9.1` `gradlew` (live fetch, sha256 `e01b5c97…`), mode `0755`, git mode `100755`. CI re-asserts the distribution URL, ZIP digest and JAR digest before Gradle runs (`ci.yml:51-104`). |
| 01-01-T2 | Root Gradle settings enforce `FAIL_ON_PROJECT_REPOS` with `google()` and `mavenCentral()` only for dependencies and `gradlePluginPortal()` for plugins only. | ✓ VERIFIED | `settings.gradle.kts` sets `RepositoriesMode.FAIL_ON_PROJECT_REPOS`; `gradlePluginPortal()` appears only in the `pluginManagement` block; zero `jitpack`/`snapshot` references in `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts` or `gradle/libs.versions.toml`. |
| 01-01-T3 | The full verified MVP-0 dependency catalog exists in `gradle/libs.versions.toml` and the root build declares AGP 9.5.3 and Kotlin 2.4.21 alignment plugins without the legacy `kotlin-android` plugin. | ✓ VERIFIED | Catalog parses as valid TOML: 19 version pins, 30 library aliases, 5 plugin aliases; `agp=9.5.3`, `kotlin=2.4.21`. Root `build.gradle.kts` applies `android.application`, `kotlin.compose`, `kotlin.serialization`, `openapi.generator` with `apply false` and never references `kotlin.android`. Zero `com.google.android.gms`, `com.google.firebase`, `play-services` or `security-crypto` coordinates. |
| 01-01-T4 | ktfmt is applied in the root project with `kotlinLangStyle()`, so `:ktfmtCheckScripts` verifies the build scripts. | ✓ VERIFIED | Root `build.gradle.kts` applies `alias(libs.plugins.ktfmt)` and configures `ktfmt { kotlinLangStyle() }`; the CI gate runs `:ktfmtCheckScripts` and `:app:ktfmtCheck` (both green in run `47312942390`). |
| 01-02-T1 | The upstream Teldrive 2.0.14 OpenAPI YAML is vendored verbatim with the exact release, commit, source URL and SHA-256 recorded in `api/TELDRIVE_VERSION`. | ✓ VERIFIED | `api/teldrive.openapi.yaml` is **byte-identical** to the live upstream `tgdrive/teldrive@a7c3e59f979e20a1d01bb3be77f5a7e96a9b7dc7/openapi/teldrive.openapi.yaml` (sha256 `bdfcb3ca…`, 232 736 bytes, `openapi: 3.0.0`). The upstream tag `2.0.14` dereferences to exactly that commit. `api/TELDRIVE_VERSION` holds exactly the four documented `key=value` fields with the matching values. |
| 01-02-T2 | The Teldrive 2.0.14 health and REST QR routes, manual polling and streaming boundaries, and the digest-specific validator exception are documented for downstream plans. | ✓ VERIFIED | `api/TELDRIVE_VERSION` documents `/health/live`, `/health/ready`, `/v1/auth/telegram/qr/start`, `/v1/auth/telegram/qr/poll` with the 201/202/200 polling semantics, `Idempotency-Key`, `/v1/files` with `nextCursor`, the `Streaming` response and the `info.summary` validator exception; `NetworkConfig.kt` repeats the same endpoint boundary for Phases 2-4. All six audited paths are present in the vendored spec. |
| 01-02-T3 | The debug launcher name is `Teldrive Debug` while release keeps `Teldrive`, and README.md reflects v2.0.14+, `io.github.mndl27.teldrive` and the Phase 1 CI commands. | ✓ VERIFIED | `app/src/debug/res/values/strings.xml` → `Teldrive Debug`; `app/src/main/res/values/strings.xml` → `Teldrive`. README carries v2.0.14+, the application id, `TeldriveApp`, the four audited endpoints, both provenance file paths and the exact 8-task CI command; zero stale `172.19.0.10` / `com.tgdrive.app` / `v1.8.3` references. |
| 01-03-T1 | The application ID is locked to `io.github.mndl27.teldrive` with debug suffix `.debug`, compileSdk 37.1, targetSdk 36, minSdk 26, and `dependenciesInfo` disabled. | ✓ VERIFIED | `app/build.gradle.kts`: `applicationId = "io.github.mndl27.teldrive"`, `applicationIdSuffix = ".debug"`, `versionNameSuffix = "-debug"`, `minSdk = 26`, `targetSdk = 36`, `compileSdk { version = release(37) { minorApiLevel = 1 } }`, `dependenciesInfo { includeInApk = false; includeInBundle = false }`. |
| 01-03-T2 | `verifyTeldriveOpenApi` checks the pinned upstream commit, source URL and spec SHA-256 before `openApiGenerate` applies the exact 2.0.14 validation exception. | ✓ VERIFIED | `app/build.gradle.kts:142-190` computes the spec SHA-256 and `check()`s all four provenance fields (`VERSION`, `COMMIT`, `SOURCE_URL`, `SHA256`) against pinned constants, then `tasks.named("openApiGenerate") { dependsOn(verifyTeldriveOpenApi) }`. `validateSpec=false` / `skipValidateSpec=true` / `strictSpec=false` are set only inside that generator block, behind the digest gate. Re-run locally: "Teldrive OpenAPI spec verified: 2.0.14 (bdfcb3ca…)". |
| 01-03-T3 | `openApiGenerate` emits Retrofit + kotlinx.serialization + coroutine code under gitignored build output `io.github.mndl27.teldrive.data.remote.generated`, omits `ApiClient.kt`, auth wrappers and `PublicSharesApi.kt`, maps object/AnyType to `JsonElement`, and wires before Kotlin compilation and Android Lint. | ✓ VERIFIED | `generatorName=kotlin`, `library=jvm-retrofit2`, `outputDir=build/generated/openapi`, `packageName`/`apiPackage`/`modelPackage` as above; `configOptions` sets `serializationLibrary=kotlinx_serialization` and `useCoroutines=true`; `typeMappings` maps `object` and `AnyType` to `kotlinx.serialization.json.JsonElement`; `openapiGeneratorIgnoreList` excludes `**/infrastructure/ApiClient.kt`, `**/auth/**`, `**/api/PublicSharesApi.kt`. `androidComponents.onVariants` registers the output via `variant.sources.kotlin?.addGeneratedSourceDirectory(openApiTask, GenerateTask::outputDir)`, and `verifyGeneratedOpenApiDebug` depends on `compileDebugKotlin` (so lint consumes the same sources). `build/` is gitignored. |
| 01-03-T4 | `verifyFossDependencies` fails if `com.google.android.gms`, `com.google.firebase` or `com.google.android.play` appears in the debug or release runtime dependencies. | ✓ VERIFIED | The task resolves both `debugRuntimeClasspath` and `releaseRuntimeClasspath` and checks the three banned coordinates; re-run locally → `BUILD SUCCESSFUL`. The catalog additionally contains zero GMS/Firebase/`security-crypto` coordinates, so the gate is defence-in-depth. |
| 01-03-T5 | All 7 legacy `com.tgdrive.app` prototype Kotlin files and `androidx.security:security-crypto` are removed, and the manifest registers `.TeldriveApp` without legacy `configChanges`. | ✓ VERIFIED | `app/src/main/kotlin/com/tgdrive/app/` no longer exists (all 7 files deleted in commit `ec904e8`); `.github/workflows/android.yml` is gone; no `androidx.security.crypto` / `EncryptedSharedPreferences` reference in any `main`/`debug`/`release` source file; `AndroidManifest.xml` declares `android:name=".TeldriveApp"`, `allowBackup="false"`, and the activity carries no `configChanges`. |
| 01-03-T6 | Before Wave 3, the draft Phase 1 PR had a successful JDK 17 CI run for its exact head that checks root scripts and app formatting and proves generated API and DTO classes compiled. | ✓ VERIFIED | CI run `47255542398` on head `c15d1ca` (end of 01-03, pre-Wave-3) ran `:ktfmtCheckScripts`, `:app:ktfmtCheck`, `:app:verifyGeneratedOpenApiDebug` and logged `OPENAPI_KOTLIN_COMPILED` → `BUILD SUCCESSFUL in 16s`. |
| 01-04-T1 | `TeldriveApp` creates one `AppContainer` in `onCreate` before the launch activity, exposes it through the Application property, and enables debug-only StrictMode ThreadPolicy and leaked-closable VmPolicy. | ✓ VERIFIED | `TeldriveApp.kt` declares `lateinit var container: AppContainer` with a private setter and assigns `container = DefaultAppContainer()` inside `override fun onCreate()`; the assignment is guarded by `if (BuildConfig.DEBUG)` for `StrictMode.setThreadPolicy` and `StrictMode.setVmPolicy` (ThreadPolicy `detectLeakedClosableObjects` + `penaltyLog`). The manifest registers `.TeldriveApp`, so the Application lifecycle ordering (Application `onCreate` → Activity `onCreate`) is a platform guarantee, not a coincidence. |
| 01-04-T2 | `DefaultAppContainer` configures `Json` (`ignoreUnknownKeys`, `explicitNulls=false`, `coerceInputValues`) and `baseOkHttpClient` (`CookieJar.NO_COOKIES`, redirects, 15s/30s timeouts, `TeldriveAndroid` User-Agent, DEBUG-only `Level.HEADERS` logging redacting auth/cookie headers). | ✓ VERIFIED | All settings confirmed in `DefaultAppContainer.kt` and `NetworkConfig.kt` (`CONNECT_TIMEOUT_SECONDS=15L`, `READ/WRITE_TIMEOUT_SECONDS=30L`, `REDACTED_HEADERS` covering `Authorization`, `X-Api-Key`, `Cookie`, `Set-Cookie`). The redaction half is a behaviour, not a presence claim: `debugLoggingRedactsEverySensitiveHeaderValue` re-run green, and `releaseLoggingReceivesNothingAtAll` covers the debug-only half. |
| 01-04-T3 | `DefaultAppContainer` creates Retrofit instances via `Json.asConverterFactory` and instantiates the generated Retrofit interfaces directly, without generated `ApiClient` wrappers. | ✓ VERIFIED | `retrofit2.converter.kotlinx.serialization.asConverterFactory("application/json")` is used in `createRetrofit`; `createApi<T>()` calls `retrofit.create(serviceClass)` directly; `ApiClient.kt` is excluded at generation time and the generated `infrastructure` package is never referenced by handwritten code. |
| 01-04-T4 | Production and pure-JVM unit tests construct the same `DefaultAppContainer`, with an internal logger seam that lets tests observe sensitive-header redaction. | ✓ VERIFIED | `DefaultAppContainer` has an `internal constructor` with an injectable logger sink; `DefaultAppContainerTest` constructs `DefaultAppContainer(...)` directly and asserts on the injected sink; the production path uses the same class with `BuildConfig.DEBUG`. The redaction assertion runs green (see spot-checks). |
| 01-05-T1 | `TeldriveTheme` applies Material 3 Dynamic Color on Android 12+ and a cloud-blue/teal light/dark fallback palette following `isSystemInDarkTheme()`. | ✓ VERIFIED | `Theme.kt` selects `dynamicDarkColorScheme`/`dynamicLightColorScheme` above `Build.VERSION_CODES.S` and falls back to the `LightColorScheme`/`DarkColorScheme` seeds in `Color.kt` (`#006494` primary, `#8BCEFF` dark primary, `#006A6A` secondary); `darkTheme = isSystemInDarkTheme()` by default; `TeldriveTypography` from `Type.kt` is applied. |
| 01-05-T2 | `AppRoute` defines `@Serializable` `NavKey` destinations (Setup, Login, Files) and `TeldriveNavHost` wires `rememberNavBackStack(AppRoute.Setup)` + `NavDisplay` with SaveableStateHolder and ViewModelStore decorators. | ✓ VERIFIED | `AppRoute.kt` declares `sealed interface AppRoute : NavKey` with `@Serializable data object Setup/Login/Files`; `TeldriveNavHost.kt` calls `rememberNavBackStack(AppRoute.Setup)`, installs `rememberSaveableStateHolderNavEntryDecorator()` and `rememberViewModelStoreNavEntryDecorator()`, and renders `NavDisplay` with an `entryProvider` that maps `AppRoute.Setup` to `ServerSetupScreen()`. |
| 01-05-T3 | `MainActivity` enables edge-to-edge display and renders `ServerSetupScreen` via `TeldriveNavHost` after `TeldriveApp` initializes the `AppContainer`; the debug app shows `Teldrive Debug`, `BuildConfig.VERSION_NAME`, `Target: Teldrive v2.0.14+` and the Phase 2 notice. | ✓ VERIFIED | `MainActivity` is a thin `ComponentActivity` calling `enableEdgeToEdge()` then `setContent { TeldriveTheme { TeldriveNavHost() } }`; `ServerSetupScreen` renders `stringResource(R.string.app_name)`, `BuildConfig.VERSION_NAME`, the literal `Target: Teldrive v2.0.14+` and the Phase 2 notice, inside a `Scaffold` with `WindowInsets.safeDrawing` and a `@PreviewLightDark` preview. The rendered result on a device is the declared human-check (item 1). |
| 01-06-T1 | The draft PR passed generated-client and app Kotlin compilation on JDK 17 after Wave 3 and before the full CI gate was added. | ✓ VERIFIED | CI run `47287053434` on head `fb5f39fa` (end of 01-05; the full gate only arrived in `b45343b`) executed `:app:compileDebugKotlin` and logged `OPENAPI_KOTLIN_COMPILED` → `BUILD SUCCESSFUL in 1m`. |
| 01-06-T2 | Pure-JVM tests cover Json behaviour, generated SystemApi and FilesApi deserialization, User-Agent, two-request no-cookie behaviour, and debug-only redaction of sensitive header values. | ✓ VERIFIED | 11 active `@Test` methods (8 in `DefaultAppContainerTest`, 3 in `ArchitectureImportGuardTest`), covering all five named behaviours. The behaviour-dependent member — "the server's `Set-Cookie` is not replayed on the next request" — was exercised by the single named test `generatedSystemApiDoesNotReplayAServerCookieOnTheNextRequest` (green), with `theServerCookieFixtureIsReplayableByACookieStoringClient` proving the fixture is not the cause. |
| 01-06-T3 | `ArchitectureImportGuardTest` rejects generated references anywhere in handwritten production Kotlin and Java outside the `data` package and deprecated encrypted preferences anywhere in app sources. | ✓ VERIFIED | The guard resolves the real app source tree fail-closed (`checkNotNull(sourceRoot)`), asserts `MainActivity.kt` and `TeldriveApp.kt` are inside the scanned set, and asserts zero `data.remote.generated` references outside `data/` plus zero `androidx.security.crypto` / `EncryptedSharedPreferences` uses. The named guard test re-ran green, and an independent re-scan of all 12 handwritten production sources independently reproduced the same result. |
| 01-06-T4 | The current PR head passes the complete JDK 17 CI gate, including root Gradle script formatting, and has both `app-debug-apk` and `build-reports` artifacts. | ✓ VERIFIED | PR #1's head on GitHub is `7e755df3`; CI run `47312942390` is bound to exactly that SHA and concluded `success`. Both artifacts exist on that run and are not expired (`app-debug-apk` 13 864 197 bytes, `build-reports` 44 673 bytes). The local branch is 8 documentation-only commits ahead of that head, and `git diff 7e755df3 HEAD` shows **no** non-`.planning` change, so the green run covers the delivered implementation exactly. |

**Score:** 27/28 truths verified (0 present-but-behavior-unverified, 1 abstained `insufficient_spec`)

### Deferred Items

Items not yet met but explicitly addressed in later milestone phases (Step 9b filter against
`ROADMAP.md` Phases 2-4). Neither is an action item for this phase.

| # | Item | Addressed In | Evidence |
|---|------|-------------|----------|
| 1 | The launch shell is static — no server URL entry, no URL normalization, no `GET /health/live` probe. | Phase 2 | Phase 2 goal and SC1, plan 02-03; locked by D-25/D-26 (windows-ledger row 2). |
| 2 | `AppRoute.Login` and `AppRoute.Files` are unreachable placeholder entries. | Phase 3 and Phase 4 | Phase 3 goal/SC2 and plan 03-02 (LoginScreen); Phase 4 goal and plan 04-03 (FilesScreen); locked by D-25/D-26 (windows-ledger row 3). |

### Required Artifacts

`gsd_run query verify.artifacts` over all six plans: **29/30 artifact contracts pass**. The single
non-pass is analysed below.

| Artifact | Expected | Status | Details |
| -------- | ----------- | ------ | ------- |
| `gradle/wrapper/gradle-wrapper.properties` | Gradle 9.9.1 URL and checksum | ✓ VERIFIED | Exists, substantive, and `distributionSha256Sum` matches the live official checksum endpoint. |
| `gradle/wrapper/gradle-wrapper.jar` | Official wrapper launcher JAR | ✓ VERIFIED | Byte-identical to upstream Gradle `v9.9.1` and to the JAR the 9.9.1 `wrapper` task emits from the official distribution. |
| `gradlew` | Executable official Gradle Unix wrapper script | ✓ VERIFIED | 248 lines, mode `0755`, git mode `100755`, byte-identical to upstream Gradle `v9.9.1` `gradlew` (sha256 `e01b5c97…`). **Deviation:** the plan's `contains: "GradleWrapperMain"` literal does not match, and the upstream script for the very version the plan pins does not contain that string either — it bootstraps via `-jar "$APP_HOME/gradle/wrapper/gradle-wrapper.jar"` and takes the main class from the JAR manifest (`Main-Class: org.gradle.wrapper.GradleWrapperMain`). `gsd_run` reports "Missing pattern: GradleWrapperMain" mechanically; the artifact is not a stub, and editing it to inject the literal would break the byte-exact upstream SHA-256 pin that the same plan requires and CI enforces. Routed to human verification item 2, not to a gap. |
| `gradle.properties` | JVM heap, caching, parallelism, AndroidX/style flags | ✓ VERIFIED | All seven expected flags present; `local.properties` is gitignored. |
| `settings.gradle.kts` | Strict FOSS repository policy and module graph | ✓ VERIFIED | `FAIL_ON_PROJECT_REPOS`, `google()`+`mavenCentral()`, plugin portal restricted to `pluginManagement`. |
| `gradle/libs.versions.toml` | Verified MVP-0 version catalog | ✓ VERIFIED | Valid TOML, 19 pins / 30 libraries / 5 plugins, zero banned coordinates; every pin resolves at its official source. |
| `build.gradle.kts` | Root plugin declarations and ktfmt style | ✓ VERIFIED | Four `apply false` plugin aliases, root ktfmt with `kotlinLangStyle()`, no legacy Kotlin plugin. |
| `api/teldrive.openapi.yaml` | Verbatim upstream 2.0.14 spec | ✓ VERIFIED | Byte-identical to the live upstream document at the recorded commit. |
| `api/TELDRIVE_VERSION` | Machine-parseable provenance and endpoint audit | ✓ VERIFIED | Exactly the four documented fields; all four values checked by the provenance gate. |
| `app/src/debug/res/values/strings.xml` | Debug launcher label | ✓ VERIFIED | `Teldrive Debug`. |
| `README.md` | Updated project documentation | ✓ VERIFIED | Carries the exact CI gate command and the audited endpoints; no stale prototype references. |
| `app/build.gradle.kts` | App config, codegen task, lint/ktfmt/FOSS gates | ✓ VERIFIED | Identity, SDK pins, provenance-gated generation, exclusions, FOSS gate and variant source registration all present. |
| `app/src/main/AndroidManifest.xml` | Manifest registering `.TeldriveApp` | ✓ VERIFIED | `.TeldriveApp`, `allowBackup=false`, no legacy `configChanges`. |
| `.github/workflows/ci.yml` | Least-privilege CI with verified wrapper and generated-client gate | ✓ VERIFIED | Read-only permissions, exact PR head SHA checkout, wrapper digest gate, 8-task gate, 2 artifact uploads. |
| 5 DI/core Kotlin files | `DispatcherProvider`, `NetworkConfig`, `AppContainer`, `DefaultAppContainer`, `TeldriveApp` | ✓ VERIFIED | All exist with the declared exports and are wired into the manifest/activity chain. |
| 7 UI/nav Kotlin files | Theme, routes, nav host, setup screen, activity | ✓ VERIFIED | All exist with the declared exports and are wired into `MainActivity`. |
| 2 JVM test files | Container/contract tests and the architecture guard | ✓ VERIFIED | 11 active tests; 4 re-run green here. |

### Key Link Verification

`gsd_run query verify.key-links`: **18/18 links verified across the six plans** (3 + 2 + 4 + 3 + 3 + 3).

| From | To | Via | Status | Details |
| ---- | --- | --- | ------ | ------- |
| `gradlew` | `gradle/wrapper/gradle-wrapper.jar` | JVM bootstrap | ✓ WIRED | `-jar "$APP_HOME/gradle/wrapper/gradle-wrapper.jar"`; the JAR exists and is digest-pinned. |
| `gradle/wrapper/gradle-wrapper.jar` | `gradle/wrapper/gradle-wrapper.properties` | `distributionUrl` + SHA verification | ✓ WIRED | Wrapper reads the pinned URL and digest; CI re-asserts both. |
| `build.gradle.kts` | `gradle/libs.versions.toml` | Version-catalog plugin aliases | ✓ WIRED | `libs.plugins.*` resolves against the catalog. |
| `api/TELDRIVE_VERSION` | `api/teldrive.openapi.yaml` | SHA-256 provenance and immutable commit URL | ✓ WIRED | The recorded digest equals the vendored file's live digest. |
| `README.md` | `api/teldrive.openapi.yaml` | Documented codegen contract | ✓ WIRED | README documents `openApiGenerate` and the provenance files. |
| `app/build.gradle.kts` | `api/teldrive.openapi.yaml` | `openApiGenerate` depends on `verifyTeldriveOpenApi` and consumes the checked spec | ✓ WIRED | `tasks.named("openApiGenerate") { dependsOn(verifyTeldriveOpenApi) }`; `inputSpec.set(teldriveSpec)`. |
| `app/build.gradle.kts` | `gradle/libs.versions.toml` | `libs.plugins` / `libs.*` | ✓ WIRED | All plugin and library coordinates come from the catalog. |
| `app/build.gradle.kts` | `app/build/generated/openapi` | Generated source registered with AGP before compile/lint | ✓ WIRED | `variant.sources.kotlin?.addGeneratedSourceDirectory(openApiTask, GenerateTask::outputDir)`. |
| `.github/workflows/ci.yml` | `app/build.gradle.kts` | `verifyGeneratedOpenApiDebug` depends on `compileDebugKotlin` and checks its class outputs | ✓ WIRED | The task asserts three generated class files exist in the compiled output. |
| `TeldriveApp.kt` | `DefaultAppContainer.kt` | One-time `onCreate` assignment | ✓ WIRED | `container = DefaultAppContainer()` inside `onCreate`. |
| `DefaultAppContainer.kt` | `NetworkConfig.kt` | Timeouts, placeholder URL, User-Agent, redacted header names | ✓ WIRED | `NetworkConfig.` referenced for every one of those. |
| `DefaultAppContainer.kt` | `AppContainer.kt` | Interface implementation | ✓ WIRED | `DefaultAppContainer : AppContainer`. |
| `MainActivity.kt` | `TeldriveNavHost.kt` | `setContent { TeldriveTheme { TeldriveNavHost() } }` | ✓ WIRED | Present and the only call site. |
| `TeldriveNavHost.kt` | `ServerSetupScreen.kt` | `entryProvider` routes `AppRoute.Setup` | ✓ WIRED | `entry<AppRoute.Setup> { ServerSetupScreen() }`. |
| `TeldriveNavHost.kt` | `AppRoute.kt` | `rememberNavBackStack(AppRoute.Setup)` + `entry<AppRoute.*>` | ✓ WIRED | Both present. |
| `DefaultAppContainerTest.kt` | `DefaultAppContainer.kt` | Production defaults + injected log sink | ✓ WIRED | The test constructs the production class with an internal seam. |
| `ArchitectureImportGuardTest.kt` | `MainActivity.kt` | Mandatory source roots and entry points | ✓ WIRED | The guard asserts `MainActivity.kt`/`TeldriveApp.kt` are inside the scanned tree. |
| `.github/workflows/ci.yml` | `app/build.gradle.kts` | Full JDK 17 gate including `verifyFossDependencies` | ✓ WIRED | The workflow's command matches the documented gate byte for byte. |

### Data-Flow Trace (Level 4)

| Artifact | Data Variable | Source | Produces Real Data | Status |
| -------- | ------------- | ------ | ------------------ | ------ |
| `DefaultAppContainer.kt` | Retrofit / OkHttp stack | `createRetrofit(baseUrl)` → real `Retrofit` + `OkHttpClient` + `Json.asConverterFactory` | Yes | ✓ FLOWING — exercised by the MockWebServer JVM tests. |
| `DefaultAppContainer.kt` | Generated API instances | `createApi<T>()` → `Retrofit.create` on the generated interfaces | Yes | ✓ FLOWING — `SystemApi` and `FilesApi` are exercised end to end in the JVM tests. |
| `DefaultAppContainer.kt` | Base URL | `NetworkConfig.PLACEHOLDER_BASE_URL` (`https://placeholder.invalid/`) | No | ⚠️ STATIC — by design; Phase 2's `DynamicBaseUrlInterceptor` owns the real base URL. |
| `ServerSetupScreen.kt` | App name | `stringResource(R.string.app_name)` | No | ⚠️ STATIC — by design; a build-variant label, not dynamic data. |
| `ServerSetupScreen.kt` | Version | `BuildConfig.VERSION_NAME` | No | ⚠️ STATIC — by design; a build-time constant. |
| `ServerSetupScreen.kt` | Backend target | hardcoded `Target: Teldrive v2.0.14+` | No | ⚠️ STATIC — by design; Phase 2 replaces it with the live `/health/live` probe. |
| `ServerSetupScreen.kt` | Phase 2 notice | hardcoded literal | No | ⚠️ STATIC — by design; it announces the deferred scope. |

Every ⚠️ STATIC row is a locked Phase-1 decision (D-25/D-26) and is covered by a Deferred Item
above. No rendered value is a mock, and no value silently falls back to a static return behind a
live query.

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
| -------- | ------- | ------ | ------ |
| The server's `Set-Cookie` is not replayed on the next request (state-transition invariant) | `./gradlew :app:testDebugUnitTest --tests io.github.mndl27.teldrive.di.DefaultAppContainerTest.generatedSystemApiDoesNotReplayAServerCookieOnTheNextRequest` | `BUILD SUCCESSFUL`; 1/1 test passed | ✓ PASS |
| The debug logger redacts every sensitive header value | `./gradlew :app:testDebugUnitTest --tests io.github.mndl27.teldrive.di.DefaultAppContainerTest.debugLoggingRedactsEverySensitiveHeaderValue` | `BUILD SUCCESSFUL`; passed | ✓ PASS |
| Handwritten production sources outside `data/` never reference generated types | `./gradlew :app:testDebugUnitTest --tests io.github.mndl27.teldrive.architecture.ArchitectureImportGuardTest.handwrittenSourcesOutsideDataNeverReferenceGeneratedTypes` | `BUILD SUCCESSFUL`; passed | ✓ PASS |
| The generated `SystemApi` decodes health and sends the production User-Agent | `./gradlew :app:testDebugUnitTest --tests io.github.mndl27.teldrive.di.DefaultAppContainerTest.generatedSystemApiDecodesHealthAndSendsTheProductionUserAgent` | `BUILD SUCCESSFUL`; passed | ✓ PASS |
| Generated Retrofit interfaces and DTOs compiled into the debug variant, and no banned runtime dependency | `./gradlew :app:verifyGeneratedOpenApiDebug :app:verifyFossDependencies` | `OPENAPI_KOTLIN_COMPILED`; `BUILD SUCCESSFUL` | ✓ PASS |

Only single named tests were run (never the full suite), per the spot-check constraint.

### Probe Execution

| Probe | Command | Result | Status |
| ----- | ------- | ------ | ------ |
| none | — | The phase declares no `scripts/*/tests/probe-*.sh`, no PLAN/SUMMARY mentions probes, and the repository has no `scripts/` directory. | Not applicable |

### Independent Provenance Re-verification (live upstream)

The phase's gates only compare the repository against the repository's own constants. These checks
re-derived the same claims from the external sources of truth.

| Claim | External source | Result | Status |
| ----- | --------------- | ------ | ------ |
| Gradle 9.9.1 distribution digest | `services.gradle.org/distributions/gradle-9.9.1-bin.zip.sha256` | `d8a18a7a…` — matches the tracked pin | ✓ PASS |
| Official Gradle 9.9.1 `gradlew` | `raw.githubusercontent.com/gradle/gradle/v9.9.1/gradlew` | `e01b5c97…` — byte-identical to the tracked script | ✓ PASS |
| Official Gradle 9.9.1 wrapper JAR | `raw.githubusercontent.com/gradle/gradle/v9.9.1/gradle/wrapper/gradle-wrapper.jar` | `621008af…` — byte-identical to the tracked JAR | ✓ PASS |
| Wrapper JAR is what Gradle itself ships | Gradle 9.9.1 `wrapper` task against the official distribution | byte-identical | ✓ PASS |
| D-08 fallback distribution digest | `services.gradle.org/distributions/gradle-9.8.1-bin.zip.sha256` | `dce76f55…` — matches the CI fallback and `01-RESEARCH.md` | ✓ PASS |
| D-08 fallback wrapper JAR digest | nested `gradle-wrapper.jar` in `gradle-9.8.1/lib/plugins/gradle-wrapper-main-9.8.1.jar` | `3b8a2577…` — matches the CI fallback exactly | ✓ PASS |
| Upstream Teldrive tag `2.0.14` | `api.github.com/repos/tgdrive/teldrive/git/tags/2.0.14` | dereferences to `a7c3e59f979e20a1d01bb3be77f5a7e96a9b7dc7` — matches `api/TELDRIVE_VERSION` | ✓ PASS |
| Vendored spec is verbatim upstream | `raw.githubusercontent.com/tgdrive/teldrive@a7c3e59…/openapi/teldrive.openapi.yaml` | `bdfcb3ca…` — byte-identical to the tracked file | ✓ PASS |
| Dependency pins exist at official sources | Google Maven / Maven Central / Gradle Plugin Portal | 9/9 spot-checked coordinates returned HTTP 200 | ✓ PASS |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
| ----------- | ---------- | ----------- | ------ | -------- |
| TOOL-01 | 01-01, 01-02, 01-03, 01-04, 01-05, 01-06 | Build/CI pipeline runs OpenAPI generation, formatting, lint, unit tests and a debug APK on JDK 17. | ✓ SATISFIED | CI run `47312942390` on PR head `7e755df3` (the current PR head) runs all eight gate tasks on Temurin 17 and concludes `success`; re-verified locally via `:app:verifyGeneratedOpenApiDebug`, `:app:verifyFossDependencies` and four named JVM tests. |
| ARCH-01 | 01-02, 01-03, 01-04, 01-05, 01-06 | OpenAPI-generated APIs and DTOs remain behind the `data/` boundary; feature, navigation and other handwritten code outside `data/` cannot reference generated types. | ✓ SATISFIED | `ArchitectureImportGuardTest` (3 fail-closed tests; the boundary test re-run green); an independent re-scan of all 12 handwritten production sources found 0 generated-type references outside `data/`; the generated package root is `io.github.mndl27.teldrive.data.remote.generated`. |

**Orphaned requirements:** none. `REQUIREMENTS.md` maps exactly `TOOL-01` and `ARCH-01` to Phase 1
and both are declared in the plans' `requirements:` fields, so every requirement ID for this phase
is accounted for.

### Anti-Patterns Found

Debt-marker scan across all 27 phase implementation files: **0** `TBD`/`FIXME`/`XXX` markers, so no
debt-marker blocker. The findings below are pre-existing, already-registered observations from
`01-REVIEW.md` / `01-UI-REVIEW.md`; none of them fails a must-have truth, and none is a stub in the
sense of a value that is expected to be live and is not.

| File | Line | Pattern | Severity | Impact |
| ---- | ---- | ------- | -------- | ------ |
| `app/build.gradle.kts` | 164-169 | Provenance parsing uses `associate`, so a malformed or duplicate `key=value` line is silently collapsed | ⚠️ Warning | The documented "exactly four fields" contract in `api/TELDRIVE_VERSION` is not machine-enforced (review WR-03). All four pinned values are still checked, so the spec digest cannot be spoofed. |
| `app/src/main/kotlin/.../core/network/NetworkConfig.kt` | 65 | The debug logger redacts header values only; a credential carried in a query parameter would be logged verbatim | ⚠️ Warning | No Phase 1 route sends credentials in a query parameter, and the redaction truth plus its test are header-scoped by construction. Phase 3's QR `ticket` flow must extend the redaction. |
| `app/src/main/kotlin/.../feature/setup/ServerSetupScreen.kt` | 43 | The setup shell centres an `ElevatedCard` in a `fillMaxSize` column with no scroll container | ⚠️ Warning | At large accessibility font scales the version, backend-target and Phase 2 notice lines are clipped with no way to reach them (UI review; windows-ledger row 5). Device-observable only. |
| `app/src/main/kotlin/.../di/DefaultAppContainer.kt` | 99-118 | The "no redirects on credentialed traffic" policy exists only as prose; the sole Retrofit factory hard-wires the redirect-following client | ℹ️ Info | Phase 2 SC4 explicitly requires the enforcement point and the MockWebServer regression test. |
| `app/src/main/kotlin/.../di/DefaultAppContainer.kt` | 22-24 | The "JVM tests exercise exactly what ships" comment is false for the default constructor | ℹ️ Info | `BuildConfig.DEBUG` is `true` on the unit-test classpath and `false` in the release APK (review IN-02). The internal logger seam, not the default, is what makes the redaction test meaningful. |
| `app/src/main/kotlin/.../feature/setup/ServerSetupScreen.kt` | 64 | `Target: Teldrive v2.0.14+` is a third hand-maintained copy of the backend version | ℹ️ Info | Only `api/TELDRIVE_VERSION` and the `app/build.gradle.kts` constant are machine-compared, so the string shown to the user can drift (review IN-03, windows-ledger row 8). |
| `app/src/main/res/values/themes.xml` | 3 | The platform launch theme inherits `android:Theme.Material.Light.NoActionBar` with no `values-night` variant | ℹ️ Info | A dark-mode launch shows a white window flash before the Compose content appears (windows-ledger row 7). |
| `app/src/main/res/drawable/ic_launcher_foreground.xml` | 9 | The launcher icon hard-codes `fillColor #3B82F6`, outside the seeded light/dark schemes, with no adaptive-icon background or monochrome layer | ℹ️ Info | The launcher is off-palette and `android:icon` points at a bare vector drawable (windows-ledger row 6). |
| `.github/workflows/ci.yml` | 27, 36, 43, 110, 120 | Five third-party actions pinned to mutable major tags while every other build input is hash-pinned | ℹ️ Info | The CI workflow itself is not reproducible across a tag move (review IN-04). The Gradle inputs it guards are hash-pinned. |
| `app/build.gradle.kts` | 125-127 | `importMappings` maps `kotlinx.serialization.json.JsonElement` to itself | ℹ️ Info | No-op generator configuration (review IN-01). |
| build output | — | `Configuration.setVisible(boolean)` deprecation emitted by the OpenAPI Generator Gradle plugin 7.28.0 | ℹ️ Info | Not an AGP or Kotlin plugin warning, so ROADMAP SC1 is unaffected, but the build is not ready for Gradle 11. Detected with `--warning-mode all`; the CI gate does not enable that mode. |

Also recorded and not a truth failure: windows-ledger row 4 — `.gitignore` was changed in a
separate `chore` commit so that 01-06 Task 3 kept an atomic file scope of its own. The net effect
(the stray `.kotlin/sessions` directory is ignored) is correct.

### Human Verification Required

Three items need a human; none can be settled from this host.

#### 1. CI APK launch to the setup screen

**Test:** Install the CI debug APK on a device or emulator
(`gh run download 47312942390 --name app-debug-apk`, then `adb install -r app-debug.apk`) and launch
Teldrive Debug.

**Expected:** The setup screen appears with title "Teldrive Debug", version "0.2.0-debug", target
"Teldrive v2.0.14+" and the Phase 2 notice. Confirm edge-to-edge layout, that system Back at Setup
does not leave Setup, and that the setup screen is restored after rotating the device.

**Why human:** This is the phase's backstop truth (ROADMAP SC3) and the human-check declared in
`01-06-PLAN.md` Task 3. Application launch on an Android surface is the one claim no static check
can settle, this host has no device or emulator (D-32), and no test exercises an application
launch. The static chain behind it is verified — manifest → `TeldriveApp` → `AppContainer` →
`MainActivity` → `TeldriveNavHost` → `ServerSetupScreen` — but presence and wiring never qualify
for a backstop truth.

#### 2. Disposition of the stale `gradlew` artifact literal

**Test:** Decide the disposition of `01-01-PLAN.md`'s artifact literal
`gradlew` / `contains: "GradleWrapperMain"` (windows-ledger row 1): either amend the plan artifact
metadata to the Gradle 9.x bootstrap form, or waive the ledger row citing the upstream evidence.

**Expected:** The plan artifact metadata and the windows ledger agree with the delivered launcher.
No edit is made to `gradlew` itself, because its upstream byte-for-byte SHA-256 pin is the
higher-priority contract that the same plan and the CI gate enforce.

**Why human:** Accepting a deviation from a written plan artifact contract is a maintainer
decision. The mechanical artifact checker reports "Missing pattern: GradleWrapperMain" and cannot
know that the upstream Gradle 9.9.1 launcher itself contains no such string. The verifier's
independent re-verification establishes the facts (`gradlew` is byte-identical to upstream
`v9.9.1`; the JAR manifest supplies `Main-Class: org.gradle.wrapper.GradleWrapperMain`), but only
the maintainer can waive the ledger row or correct the plan metadata.

#### 3. On-device UI pass for the open UI-review findings

**Test:** On a device, open the setup screen at a large system font scale, launch the app in dark
mode, and inspect the launcher icon.

**Expected:** No setup-shell text is clipped at large font scales (windows-ledger row 5); the
launch window does not flash white before the Compose content appears in dark mode (row 7); the
launcher icon renders on-palette and as an adaptive icon (row 6).

**Why human:** Font-scale clipping, the pre-Compose window background and adaptive-icon drawing are
only observable on a rendered Android surface. No device or emulator is reachable from this host, so
`01-UI-REVIEW.md` could only derive these findings statically.

### Gaps Summary

**No gaps.** No must-have truth FAILED, no artifact is MISSING or a genuine STUB, no key link is
NOT_WIRED, and no debt-marker blocker was found. 27 of 28 merged truths are VERIFIED with
independent evidence; the 28th is an abstention on a non-inferable (`verification: backstop`)
truth, which by construction can never be closed by a static check and is routed to human
verification item 1.

Two items are explicitly deferred to later milestone phases by locked decisions (D-25/D-26) and are
listed as Deferred Items rather than gaps. One plan-metadata deviation (`gradlew`'s stale
`contains:` literal) is surfaced as human verification item 2 rather than a gap, because the
delivered file is the byte-exact upstream official launcher and the plan's own authoritative
acceptance criterion (the SHA-256 and mode gate) passes.

The status is therefore `human_needed`, not `passed`: SC3/the backstop truth is unconfirmed, and
the harvested device-launch check plus two further device-observable items remain open.

### Post-Merge History Note (2026-12-05)

PR #1 was merged into `main` as squash commit `0e376f8`. The squash flattened the 49-commit
pre-merge history into one commit on `main`, so the per-plan commit ledger recorded in each
SUMMARY's `plan_head_before` / `plan_head_after` is **no longer walkable from `main`**. A
`find_summaries` commit-claim reconciliation run against `main` therefore reports each Phase 1
SUMMARY as a window mismatch, because `plan_head_after` is not an ancestor of `main`'s HEAD.

This is a **measurement artifact of the squash, not a lost-commit defect**. The recount was done
by hand against the pre-merge ref:

| Plan | `plan_head_before` → `plan_head_after` commits | `actuals.commits` | `plan_head_after` ancestor of `feat/phase-01-toolchain-openapi-ci` |
|------|--------------------------------------------------|-------------------|------------------------------------------------------------------------|
| 01-01 | 2 | 2 | yes |
| 01-02 | 2 | 2 | yes |
| 01-03 | 3 | 3 | yes |
| 01-04 | 2 | 2 | yes |
| 01-05 | 3 | 3 | yes |
| 01-06 | 3 | 3 | yes |

Every measured window matches its claimed count and every `plan_head_after` is an ancestor of the
pre-merge branch. Each SUMMARY now carries `plan_merge_ref: feat/phase-01-toolchain-openapi-ci`
and `plan_merge_commit: 0e376f8…` so the authoritative ledger is discoverable without guesswork.
The merged tree is byte-identical to the verified PR head `b92dc58` (`git diff b92dc58 0e376f8` is
empty), and the push-triggered CI run `47502051380` on `0e376f8` is green with both artifacts
attached and unexpired.

---

_Verified: 2026-12-04T23:56:24Z_
_Verifier: Claude (gsd-verifier)_
