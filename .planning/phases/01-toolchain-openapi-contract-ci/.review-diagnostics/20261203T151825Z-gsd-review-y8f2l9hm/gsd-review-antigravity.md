> [reviewed-without-repo-access] Antigravity reviewed the inline plans and source excerpts.

*(Note: Line numbers are cited directly for the numbered inline repository excerpts; the six inline `*-PLAN.md` excerpts omit line numbers, so plan findings cite file paths and section/task locations.)*

## 01-01

**Scope & Assessment:** `.planning/phases/01-toolchain-openapi-contract-ci/01-01-PLAN.md` upgrades the Gradle wrapper to `9.9.1`, sets JVM/caching flags in `gradle.properties`, retains strict repository rules in `settings.gradle.kts`, creates `gradle/libs.versions.toml`, and updates root `build.gradle.kts` for AGP `9.5.3` + built-in Kotlin (`2.4.21`). Dependency order is clean (Wave 1, `depends_on: []`, prerequisite for `01-03`). It aligns with `TOOL-01` (`.planning/REQUIREMENTS.md:12`) and `D-08`–`D-13`/`D-28`.

**Strengths:**
- Pins `distributionSha256Sum` in `gradle-wrapper.properties` and verifies exact SHA-256 digests and executable permissions (`0755`) for `gradle-wrapper.jar` and `gradlew` (`Task 1`, `<verify>`).
- Retains `RepositoriesMode.FAIL_ON_PROJECT_REPOS` in `settings.gradle.kts:9-15` with `google()`/`mavenCentral()` only, preventing transitive non-FOSS repositories.
- Drops legacy `org.jetbrains.kotlin.android` from `build.gradle.kts:4` for AGP 9.x compatibility (`Task 2`, `<action>`).

**Concerns:**
- **[High] JDK 17 compatibility with Gradle `9.9.1` + AGP `9.5.3` is unverified (`Task 1`, `Task 2`, `<flagged_assumptions>`):** `.planning/ROADMAP.md:18` requires CI to pass on JDK 17, whereas `.planning/phases/01-toolchain-openapi-contract-ci/01-CONTEXT.md:57` (`D-31`) already anticipates needing JDK 21 if required by AGP/Gradle. No Gradle run occurs in `01-01`; incompatibility will block Wave 4 (`01-06`).
- **[Medium] No local build or TOML resolution check (`<flagged_assumptions>`, `Task 2` `<verify>`):** Local checks only assert TOML keys and wrapper hashes via Python. Resolution of all 19 version pins (including staged Phases 2–4 artifacts like `androidx-datastore-tink`, `tink-android`, `coil`, `zxing`) is deferred to Wave 4 CI.
- **[Medium] `ktfmtCheckScripts` vs root `apply false` (`Task 2` `<action>`):** Task 2 expects `build.gradle.kts` formatting to satisfy `ktfmtCheckScripts`, yet `build.gradle.kts` applies `alias(libs.plugins.ktfmt) apply false` while `:app` applies the plugin (`01-03`). Unless `ktfmt` is applied at the root project or configured for root scripts, `:app:ktfmtCheck` will not check root `build.gradle.kts` or `settings.gradle.kts`.
- **[Low] Wrapper binary download lacks transport error/offline fallback handling (`Task 1` `<action>`):** Fetching `gradle-wrapper.jar` and `gradlew` from `raw.githubusercontent.com` specifies no `curl -fsSL` or retry guard, though SHA-256 verification catches corruption.

**Open Questions:**
- Were `Gradle 9.9.1`, `AGP 9.5.3`, `Kotlin 2.4.21`, `composeBom 2026.11.01`, `navigation3 1.2.2`, `openApiGenerator 7.28.0`, `ktfmtGradle 0.28.0`, and `okhttp 5.5.1` verified in `01-RESEARCH.md` (not provided inline), and does `AGP 9.5.3` / `Gradle 9.9.1` run on JDK 17?
- Does `01-RESEARCH.md` document fallback pins for every major dependency as required by `.planning/ROADMAP.md:21`?

**Risk Rating:** Medium

---

## 01-02

**Scope & Assessment:** `.planning/phases/01-toolchain-openapi-contract-ci/01-02-PLAN.md` vendors Teldrive `2.0.14` `api/teldrive.openapi.yaml` verbatim, writes `api/TELDRIVE_VERSION`, adds `app/src/debug/res/values/strings.xml` (`"Teldrive Debug"`), and rewrites `README.md`. Wave 1 ordering has zero file overlap with `01-01` and feeds `01-03` `openApiGenerate`. It supports `ARCH-01` and `TOOL-01`.

**Strengths:**
- Enforces byte-exact upstream vendoring via commit-pinned URL (`a7c3e59f979e20a1d01bb3be77f5a7e96a9b7dc7`) and SHA-256 verification (`Task 1`, `<prohibitions>`).
- Side-by-side debug app labeling uses standard `src/debug/res/values/strings.xml` override without mutating `src/main/res/values/strings.xml` (`Task 2`).

**Concerns:**
- **[High] Unreconciled contract conflict with `REQUIREMENTS.md` and `ROADMAP.md` (`Task 1` `<action>`, `<must_haves>`):** `01-02` documents Teldrive `2.0.14` endpoints `/health/live`, `/health/ready`, and REST QR polling (`/v1/auth/telegram/qr/start` + `/v1/auth/telegram/qr/poll`). However, `.planning/REQUIREMENTS.md:18,24` and `.planning/ROADMAP.md:45,62,68` still mandate `/api/version` probing and WebSocket (`ws://`/`wss://`, `AuthWebSocketClient`) authentication. Recording this divergence only as `#` comments in `api/TELDRIVE_VERSION` leaves Phases 2–3 requirements contradictory.
- **[Low] Spec validity and `README.md` accuracy unchecked locally (`Task 1`, `Task 2` `<verify>`):** `Task 1` checks SHA-256 and 4 path strings without validating YAML/OpenAPI schema structure (deferred to `01-03`/`01-06`). `Task 2` hardcodes `platforms;android-37.1` and `build-tools;36.0.0` in `README.md` before CI verifies those SDK IDs.

**Open Questions:**
- Does `teldrive.openapi.yaml` (`2.0.14`) retain `/api/version` or `/api/auth/ws` for compatibility, or must `.planning/REQUIREMENTS.md` and `.planning/ROADMAP.md` be updated before Phase 2?

**Risk Rating:** Low-to-Medium

---

## 01-03

**Scope & Assessment:** `.planning/phases/01-toolchain-openapi-contract-ci/01-03-PLAN.md` configures `:app` (`app/build.gradle.kts`), wires `openApiGenerate`, `ktfmt`, `lint`, and `verifyFossDependencies`, updates `app/src/main/AndroidManifest.xml`, and deletes all 7 legacy `com.tgdrive.app` files. Correctly placed in Wave 2 (`depends_on: ["01-01", "01-02"]`), unblocking Wave 3 (`01-04`, `01-05`). Satisfies `TOOL-01`, `ARCH-01`, and `D-01`–`D-07`, `D-12`, `D-16`–`D-19`, `D-28`–`D-29`.

**Strengths:**
- Cleanly deletes all 7 prototype files and `androidx.security:security-crypto`, disables Play `dependenciesInfo`, and gates `debugRuntimeClasspath` via `verifyFossDependencies` (`Task 1`–`Task 3`).
- Excludes generated `**/infrastructure/ApiClient.kt` and `**/auth/**` via `openapiGeneratorIgnoreList` (`Task 1`, `<action>`), preventing callers from bypassing `DefaultAppContainer`.

**Concerns:**
- **[High] `addGeneratedSourceDirectory` likely points to wrong root directory (`Task 1` `<action>`):** Wiring `variant.sources.kotlin?.addGeneratedSourceDirectory(openApiTask, GenerateTask::outputDir)` passes `build/generated/openapi`, whereas OpenAPI Generator `kotlin` (`jvm-retrofit2`) places Kotlin sources under `<outputDir>/src/main/kotlin`. Passing `outputDir` directly can leave `SystemApi`/`FilesApi` outside Kotlin compilation or feed non-source files to AGP/Lint. Notably, `01-06` (`Task 3` `A1`) already plans a fallback for this exact issue.
- **[High] Ignoring `ApiClient.kt` and `auth/**` may break generated `jvm-retrofit2` compilation (`Task 1` `<action>`):** If OpenAPI Generator `7.28.0` generates helper references (`infrastructure/Serializer.kt`, `infrastructure/CollectionFormats.kt`, or `ApiClient` types) imported by `FilesApi` or `SystemApi`, ignoring `**/infrastructure/ApiClient.kt` or `**/auth/**` without checking generated imports can fail Kotlin compilation.
- **[Medium] Global cleartext HTTP remains enabled in `network_security_config.xml` (`Task 1` `<action>`, `app/src/main/AndroidManifest.xml:12`):** Retaining `@xml/network_security_config` keeps `<base-config cleartextTrafficPermitted="true" />` (`app/src/main/res/xml/network_security_config.xml:4`) active for all hosts. While `SETUP-01` (`.planning/REQUIREMENTS.md:18`) handles cleartext warnings in Phase 2, global manifest-level cleartext permission is broader than LAN-only exceptions.
- **[Medium] `verifyFossDependencies` checks only `debugRuntimeClasspath` (`Task 1` `<action>`):** `releaseRuntimeClasspath` is unchecked; if release-specific or future dependencies differ, FOSS violations could slip past debug checks.
- **[Low] Wave 2 leaves `:app` temporarily uncompilable (`Task 1`–`Task 3`):** Deleting `MainActivity.kt` while `AndroidManifest.xml` points to `.TeldriveApp` and `.MainActivity` means Wave 2 cannot compile on its own until Wave 3 (`01-04`, `01-05`) finishes. Also `Task 1` `<verify>` uses substring matching only, not Gradle DSL syntax parsing.

**Open Questions:**
- Does `openApiGenerate` (`7.28.0`, `jvm-retrofit2`, `kotlinx_serialization`) compile cleanly against verbatim `api/teldrive.openapi.yaml` (`validateSpec = true`) with `**/infrastructure/ApiClient.kt` and `**/auth/**` ignored?
- Is `compileSdk { version = release(37) { minorApiLevel = 1 } }` exact syntax for AGP `9.5.3`, and does `ktfmt-gradle` `0.28.0` exclude `build/generated/openapi` automatically when registered via `addGeneratedSourceDirectory`?

**Risk Rating:** High

---

## 01-04

**Scope & Assessment:** `.planning/phases/01-toolchain-openapi-contract-ci/01-04-PLAN.md` implements `DispatcherProvider`, `NetworkConfig`, `AppContainer`, `DefaultAppContainer`, and `TeldriveApp`. Runs in Wave 3 (`depends_on: ["01-03"]`) in parallel with `01-05` with zero file overlap. Satisfies `D-15`, `D-18`, `D-20`–`D-23`.

**Strengths:**
- `DefaultAppContainer`'s `internal constructor(appContext: Context?, ...)` (`Task 2`, `<action>`) enables pure-JVM `MockWebServer3` testing without Robolectric (`01-06`).
- Security hygiene in `baseOkHttpClient`: `CookieJar.NO_COOKIES`, `BuildConfig.DEBUG`-only `HttpLoggingInterceptor` at `Level.HEADERS` redacting `Authorization`, `X-Api-Key`, `Cookie`, and `Set-Cookie`, and debug-only `StrictMode` (`Task 2`, `<action>`).

**Concerns:**
- **[Medium] Potential `@ExperimentalSerializationApi` opt-in error on `explicitNulls = false` (`Task 2`, `<action>`):** `DefaultAppContainer` configures `Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true }`. Depending on whether `explicitNulls` remains `@ExperimentalSerializationApi` in `kotlinx.serialization` `1.13.0`, compiling without `@OptIn(ExperimentalSerializationApi::class)` will trigger warnings or errors.
- **[Low] Unused `appContext` field in `DefaultAppContainer` (`Task 2`, `<action>`):** `private val appContext: Context?` is stored for Phases 2–4 but unused in Phase 1, which may emit compiler/lint warnings (non-fatal since `warningsAsErrors = false`).
- **[Low] `Retrofit 3.0.0` `asConverterFactory` package and `createRetrofit` normalization (`Task 2`, `<action>`):** `Task 2` does not specify the exact import path (`retrofit2.converter.kotlinx.serialization.asConverterFactory` vs third-party packages), and `createRetrofit(baseUrl)` constructs a new `Retrofit` instance per call without validating non-blank URLs (acceptable in Phase 1).

**Open Questions:**
- Is `explicitNulls` stable (no opt-in required) in `kotlinx-serialization-json:1.13.0`, and does `retrofit-converter-kotlinx-serialization:3.0.0` expose `Json.asConverterFactory(MediaType)` under `retrofit2.converter.kotlinx.serialization`?

**Risk Rating:** Low-to-Medium

---

## 01-05

**Scope & Assessment:** `.planning/phases/01-toolchain-openapi-contract-ci/01-05-PLAN.md` implements `TeldriveTheme` (`Color.kt`, `Type.kt`, `Theme.kt`), Navigation 3 `AppRoute` + `TeldriveNavHost`, `ServerSetupScreen`, and edge-to-edge `MainActivity`. Runs in Wave 3 (`depends_on: ["01-03"]`) with zero overlap against `01-04`. Satisfies `ARCH-01`, `D-20`, `D-24`–`D-26`.

**Strengths:**
- Strictly honors `ARCH-01`: zero imports from `data.remote.generated` in `feature/` or `navigation/`.
- Properly applies `enableEdgeToEdge()`, `WindowInsets.safeDrawing` `Scaffold` padding, Material 3 Dynamic Color + light/dark fallback tokens, and `SaveableStateHolder` + `ViewModelStore` entry decorators (`Task 1`–`Task 3`).

**Concerns:**
- **[Medium] Navigation 3 (`1.2.2`) & `NavKey` polymorphic state-saving APIs unverified (`Task 2`, `<action>`):** `TeldriveNavHost` uses `rememberNavBackStack(AppRoute.Setup)`, `NavDisplay(backStack = ..., onBack = { backStack.removeLastOrNull() }, entryDecorators = ..., entryProvider = entryProvider { ... })`, and `rememberViewModelStoreNavEntryDecorator()`. Any parameter signature mismatch in `navigation3:1.2.2` / `lifecycle-viewmodel-navigation3:2.10.0` or missing `SavedStateConfiguration` for `@Serializable sealed interface AppRoute : NavKey` will fail Wave 4 compilation or crash on state restoration.
- **[Low] `MainActivity` does not touch `AppContainer` (`Task 3`, `<action>`):** `.planning/ROADMAP.md:20` requires the app to launch "through a thin Navigation 3 host and `AppContainer`." Because `TeldriveApp.container` is `by lazy` (`01-04` `Task 2`) and `MainActivity` never accesses `(application as TeldriveApp).container`, `DefaultAppContainer` is never instantiated on app launch in Phase 1.
- **[Low] Stub `Login`/`Files` routes render `ServerSetupScreen()` (`Task 2`, `<action>`):** Mapping `AppRoute.Login` and `AppRoute.Files` to `ServerSetupScreen()` works as a Phase 1 placeholder while unreachable, though distinct stub labels would avoid confusion.

**Open Questions:**
- Do `navigation3-runtime:1.2.2`, `navigation3-ui:1.2.2`, and `lifecycle-viewmodel-navigation3:2.10.0` match the exact `NavDisplay`, `onBack`, `rememberNavBackStack`, and decorator signatures in `Task 2` without extra `SavedStateConfiguration`?
- Does `app/src/main/res/values/themes.xml` (referenced in `Task 1` `read_first`, not shown inline) define `@style/Theme.Teldrive` cleanly alongside `enableEdgeToEdge()` without legacy XML attributes conflicting with Material 3?

**Risk Rating:** Medium

---

## 01-06

**Scope & Assessment:** `.planning/phases/01-toolchain-openapi-contract-ci/01-06-PLAN.md` adds `DefaultAppContainerTest.kt` and `ArchitectureImportGuardTest.kt`, replaces `.github/workflows/android.yml` with `.github/workflows/ci.yml`, and runs the 6-task Gradle gate via a GitHub PR (`gh`), surfacing `app-debug-apk` for manual device testing. Wave 4 (`depends_on: ["01-04", "01-05"]`) completes `TOOL-01`, `ARCH-01`, and `D-30`–`D-32`.

**Strengths:**
- Eliminates `.github/workflows/android.yml:9-49` security risks (`contents: write`, auto-release on push) in favor of `contents: read`, `cancel-in-progress: true`, `gradle-wrapper.jar` SHA-256 verification, and artifact uploads (`Task 2`).
- `ArchitectureImportGuardTest` guards against vacuous passes (`scannedCount > 0`), resolves both root and `:app` working directories, and enforces `ARCH-01` and `ARCH-02` mechanically (`Task 1`).
- Explicitly anticipates CI remediation (`A1`, `A3`) and preserves human approval before PR merge (`Task 3`).

**Concerns:**
- **[High] First compilation/codegen/lint execution happens only in `01-06` `Task 3`:** All build, OpenAPI generation, `ktfmt`, `lintDebug`, and unit-test risks from `01-01`–`01-05` converge on remote CI in `01-06`. Furthermore, `01-06` lists `app/build.gradle.kts` in `files_modified` to apply `A1`/`A3` fixes, potentially mutating `01-03` artifacts outside `01-03`.
- **[Medium] `DefaultAppContainerTest` makes unverified assumptions about generated OpenAPI endpoints and DTOs (`Task 1`, `<action>`):**
  - Test 2 calls `SystemApi.healthLive()` using base URL `server.url("/api/").toString()` and asserts recorded path `"/api/health/live"`. If `teldrive.openapi.yaml` defines `/health/live` with a leading slash in Retrofit's `@GET("/health/live")`, Retrofit will strip `/api/` and request `"/health/live"`, failing the test. Also, whether OpenAPI tags generate `SystemApi` and `FilesApi` (with zero required args on `listFiles()`) and exact `FileEntry` fields is unverified against `api/teldrive.openapi.yaml`.
- **[Medium] `ArchitectureImportGuardTest` skips `core/` and `MainActivity`/`TeldriveApp` (`Task 1`, `<action>`):** Scanning only `feature/` and `navigation/` satisfies the letter of `D-30`, but fails to prevent generated DTO imports from leaking into `core/ui/` or `MainActivity.kt` (`ARCH-01` in `.planning/REQUIREMENTS.md:13`).
- **[Low] Unverified GitHub Action major tags and `ktfmt` script coverage (`Task 2`, `<action>`):** Uses `actions/checkout@v7`, `actions/setup-java@v6`, `android-actions/setup-android@v4`, and `actions/upload-artifact@v7` (versus `v4`/`v3` in `.github/workflows/android.yml:16-26`), and runs `ktfmtCheck` without `ktfmtCheckScripts`.

**Open Questions:**
- What exact API class names (`SystemApi`, `FilesApi`), `@GET` paths (leading `/` or relative), and `FileEntry`/`HealthStatus` required properties does OpenAPI Generator `7.28.0` produce from `api/teldrive.openapi.yaml`?
- Are `actions/checkout@v7`, `actions/setup-java@v6`, `actions/upload-artifact@v7`, and `sdkmanager "platforms;android-37.1"` valid on `ubuntu-latest` in GitHub Actions?

**Risk Rating:** High

---

## Cross-Plan Findings

1. **[High] Validation cadence mismatch across waves (`.planning/phases/01-toolchain-openapi-contract-ci/01-VALIDATION.md:31` vs `01-01`–`01-06`):** `01-VALIDATION.md:31` calls for the full 6-task CI suite to pass after *every plan wave*. In reality, Wave 1 has no `:app` OpenAPI config, Wave 2 (`01-03`) deletes `MainActivity.kt` while referencing `.TeldriveApp`/`.MainActivity` in `AndroidManifest.xml`, and Wave 3 splits `TeldriveApp` (`01-04`) and `MainActivity` (`01-05`). Only Wave 4 (`01-06`) can compile and pass CI.
2. **[High] Unresolved Teldrive `2.0.14` vs `v1.8.3` spec divergence (`.planning/REQUIREMENTS.md:18,24`, `.planning/ROADMAP.md:45,62,68` vs `01-02`, `01-04`):** `01-02` (`api/TELDRIVE_VERSION`) and `01-04` (`NetworkConfig`) target `2.0.14` `/health/live` and REST QR polling, directly contradicting `REQUIREMENTS.md` (`SETUP-01` `/api/version`, `AUTH-01` `ws://`/`wss://`) and `ROADMAP.md` (`AuthWebSocketClient`). Reconcile `REQUIREMENTS.md` and `ROADMAP.md` in Phase 1 before Phase 2 planning begins.
3. **[High] Concentrated deferred compilation risk (`01-01`–`01-06`):** Because the local host has no JDK or Android SDK (`D-32`), zero Kotlin, Gradle, OpenAPI codegen, or Compose code is compiled before `01-06` `Task 3`. Pre-validating `addGeneratedSourceDirectory` (`outputDir/src/main/kotlin` vs `outputDir`), JDK 17 compatibility with `AGP 9.5.3`/`Gradle 9.9.1`, and `api/teldrive.openapi.yaml` generated signatures early in `01-06` will likely require a few CI fix-up commits.
4. **[Medium] `ROADMAP.md` Success Criterion 3 & `ARCH-01` edge gaps (`.planning/ROADMAP.md:20`, `.planning/REQUIREMENTS.md:13`):** `MainActivity` (`01-05`) never initializes `TeldriveApp.container` at runtime, and `ArchitectureImportGuardTest` (`01-06`) omits `core/` and `MainActivity.kt` from the generated-DTO import guard. Touching `container` lightly (or documenting it as lazy-verified via unit tests) and expanding the guard test to `core/ui/` closes both gaps cleanly.
5. **[Low] Cleartext policy deferral (`app/src/main/res/xml/network_security_config.xml:4`):** Global `cleartextTrafficPermitted="true"` remains active across Phase 1; ensure Phase 2 enforces `SETUP-01` cleartext warnings or restricts cleartext exceptions via `NetworkSecurityConfig` / OkHttp checks.
