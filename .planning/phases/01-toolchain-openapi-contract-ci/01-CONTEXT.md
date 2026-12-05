# Phase 1: Toolchain, OpenAPI Contract & CI - Context

**Gathered:** 2026-12-03
**Status:** Ready for planning

<domain>
## Phase Boundary

Phase 1 establishes the reproducible greenfield Android toolchain, vendors the Teldrive `v2.0.14` OpenAPI contract with generated Retrofit + `kotlinx.serialization` client code isolated under `data/`, replaces the `com.tgdrive.app` prototype with a thin `TeldriveApp` + `AppContainer` + Navigation 3 launch shell (`ServerSetupScreen` placeholder), updates `README.md`, and puts GitHub Actions CI gates in place (`openApiGenerate`, `ktfmtCheck`, `lintDebug`, `testDebugUnitTest`, `assembleDebug`, and FOSS dependency verification).

New user-facing capabilities (DataStore/Tink storage, `SessionManager`, URL normalization + `/api/version` probing, WebSocket QR/Telegram/API-key auth, folder browsing, and downloads) remain in Phases 2–4.

</domain>

<decisions>
## Implementation Decisions

### App Identity, SDK Targets & Manifest
- **D-01:** Lock permanent `applicationId = "io.github.mndl27.teldrive"` in `app/build.gradle.kts`, dropping the hyphen from GitHub handle `MNDL-27` to form a valid reverse-domain Java/Kotlin package identifier — **Reversibility:** `one-way` — Changing `applicationId` after device installs or F-Droid/Obtainium distribution breaks app upgrade identity and Android storage continuity.
- **D-02:** Move Gradle `namespace`, Kotlin source package root, and generated OpenAPI package root to `io.github.mndl27.teldrive` immediately in Phase 1 — **Reversibility:** `costly` — Renaming the package root later updates imports and manifests across every module directory.
- **D-03:** Configure `applicationIdSuffix = ".debug"` and `versionNameSuffix = "-debug"` on the `debug` buildType, with `src/debug/res/values/strings.xml` setting `app_name` to `"Teldrive Debug"` while release keeps `"Teldrive"`.
- **D-04:** Keep `minSdk = 26` (Android 8.0) and `targetSdk = 36` initially in `app/build.gradle.kts`, preserving API 26–28 download fallback support for Phase 4 and deferring Android 17 `ACCESS_LOCAL_NETWORK` permission gating — **Reversibility:** `costly` — Lowering `minSdk` or adopting target 37 gating later affects manifest permissions and storage/network code across phases.
- **D-05:** Default `versionName` to `"0.2.0"` and `versionCode` to `1`, preserving `-PversionCode` and `-PversionName` Gradle property overrides from the existing build script.
- **D-06:** Enable `buildFeatures.buildConfig = true` and disable `dependenciesInfo` (`includeInApk = false`, `includeInBundle = false`) in `app/build.gradle.kts` for F-Droid/reproducible builds.
- **D-07:** Keep `allowBackup = "false"` (critical for DataStore/Tink secrets), `@drawable/ic_launcher_foreground`, `network_security_config.xml` with `<base-config cleartextTrafficPermitted="true" />` (so LAN IPs and `.local`/`.lan`/Tailscale hostnames work alongside Phase 2's remote-HTTP warning), and `windowSoftInputMode="adjustResize"`, while dropping `android:configChanges="orientation|screenSize|keyboardHidden"` from `MainActivity` so standard Activity recreation applies.

### Toolchain, Dependency Policy & Gradle Configuration
- **D-08:** Upgrade the Gradle wrapper to `9.9.1` (fallback `9.8.1` if needed), use the `-bin.zip` distribution flavor, pin the official `distributionSha256Sum` in `gradle/wrapper/gradle-wrapper.properties`, and update/verify the official Gradle `9.x` `gradle-wrapper.jar` via SHA-256 checksum for F-Droid wrapper verification.
- **D-09:** Populate `gradle/libs.versions.toml` upfront with the full verified MVP-0 dependency matrix (declaring Phase 1 libraries in `app/build.gradle.kts` now and staging later-phase libraries cleanly in the catalog), documenting every verified pin and any fallback rationale in TOML comments and `01-RESEARCH.md`.
- **D-10:** Follow a strict dependency verification fallback rule: prefer the implementation plan's stable pins (`Gradle 9.9.1`, `AGP 9.5.3`, `Kotlin 2.4.21`, `Compose BOM 2026.11.01`, `Navigation 3 1.2.2`, `OkHttp 5.5.1`, `Retrofit 3.0.0`, `kotlinx.serialization 1.13.0`, `kotlinx.coroutines 1.11.0`, `OpenAPI Generator 7.28.0`, `ktfmt-gradle 0.28.0`, etc.) when verified against official release sources; if a pin fails live verification or conflicts with Gradle/AGP/`sdkmanager`, select the closest mutually compatible stable release (and verify both Maven/AGP DSL and CI `sdkmanager` availability for `compileSdk`, falling back from `37.1` to the latest CI-installable `compileSdk` + compatible Compose BOM if unavailable).
- **D-11:** Keep `settings.gradle.kts` strictly limited to `google()` and `mavenCentral()` for dependencies (`gradlePluginPortal()` for plugins only) with `FAIL_ON_PROJECT_REPOS` — zero snapshots or JitPack repositories.
- **D-12:** Add an automated Gradle/CI check that rejects `com.google.android.gms`, `com.google.firebase`, and `com.google.android.play` artifacts in both debug and release runtime classpaths.
- **D-13:** Update `gradle.properties` to enable `org.gradle.caching=true`, `org.gradle.parallel=true`, and `-Xmx3072m` (or `-Xmx4096m`), enabling `org.gradle.configuration-cache=true` only if `org.openapi.generator` `7.28.0` is verified configuration-cache compatible, while keeping `local.properties` strictly gitignored/user-local.

### OpenAPI Contract & Codegen Boundary
- **D-14:** Vendor upstream `teldrive.openapi.yaml` from Teldrive `v2.0.14` verbatim at `api/teldrive.openapi.yaml` (resolving any generator quirks via Gradle `openApiGenerate` options/`typeMappings` rather than patching the upstream YAML), and record provenance in `api/TELDRIVE_VERSION` using parseable `key=value` lines (`VERSION=`, `COMMIT=`, `SOURCE_URL=`, `SHA256=`).
- **D-15:** Publish the Teldrive 2.0.14 contract audit for Phases 2–4. Use the configured API base and `GET /health/live` for version probing. Use HTTP QR start (`201`) and poll (`202` pending or `200` token pair). Use manual adapters for QR status branching and streaming downloads when generated interfaces cannot express those behaviors.
- **D-16:** Generate Retrofit + `kotlinx.serialization` + coroutine client sources into gitignored `app/build/generated/openapi` under package `io.github.mndl27.teldrive.data.remote.generated`, wired automatically before Kotlin compilation, with `dateLibrary = "string"`, `generateApiTests = false`, `generateModelTests = false`, `generateApiDocumentation = false`, `generateModelDocumentation = false`, and excluded from `ktfmtCheck` — **Reversibility:** `costly` — Changing generated package root or date type affects all `data/` mappers and repository call sites.
- **D-17:** OpenAPI Generator 7.28.0 rejects `info.summary` in the verbatim Teldrive 2.0.14 OpenAPI 3.0.0 file. Set `validateSpec = false` for this exact SHA-256 pin only. Require `verifyTeldriveOpenApi` before generation and fail on drift in the spec bytes or provenance. Omit `PublicSharesApi.kt` from MVP-0 generation because four unsupported cookie parameters produce invalid Kotlin. Reassess both workarounds if the contract or generator changes. [Phase 1 review](01-REVIEWS.md#findings-verified-against-the-pinned-tools-and-repository)
- **D-18:** Instantiate generated Retrofit interfaces directly via `Retrofit.create(...)` using `DefaultAppContainer`'s `OkHttpClient` + `kotlinx.serialization` converter, bypassing OpenAPI Generator's generated `ApiClient` auth wrappers.

### Prototype Removal, AppContainer & Navigation 3 Launch Shell
- **D-19:** Remove all 7 existing `com.tgdrive.app` prototype Kotlin files (`MainActivity.kt`, `OnboardingScreen.kt`, `auth/TokenStore.kt`, `auth/QrLogin.kt`, `auth/QrLoginScreen.kt`, `api/TeldriveClient.kt`, `data/Models.kt`) and remove `androidx.security:security-crypto` in Phase 1 (prototype remains in git history for behavioral reference).
- **D-20:** Organize greenfield Kotlin code under `io.github.mndl27.teldrive` with root `TeldriveApp.kt` + `MainActivity.kt`, plus `core/`, `data/`, `di/`, `feature/`, and `navigation/` subpackages.
- **D-21:** `TeldriveApp.onCreate()` initializes one `DefaultAppContainer()` and exposes it through the Application's `container: AppContainer` property without CompositionLocal injection. The container exposes Json, the base OkHttp client, dispatcher access, and Retrofit/API creation helpers. The client is lazy to keep network initialization off startup. Defer a Context parameter until an Android-backed dependency needs it. **Reversibility:** costly because later repositories and ViewModels depend on these interfaces.
- **D-22:** Configure Json with `ignoreUnknownKeys = true`, `explicitNulls = false`, and `coerceInputValues = true`. The unauthenticated base OkHttp client uses `CookieJar.NO_COOKIES`, follows redirects, sets 15s connect and 30s read/write timeouts, and sends `TeldriveAndroid/<versionName>`. In debug builds log headers with Authorization, X-Api-Key, Cookie and Set-Cookie values redacted. Phase 2 must disable automatic redirects in the authenticated client before attaching credentials and test redirects across origins and from HTTPS to HTTP.
- **D-23:** Enable debug-only `StrictMode` in `TeldriveApp.onCreate()` (`BuildConfig.DEBUG`) with `penaltyLog()` (`ThreadPolicy` + leaked-closable `VmPolicy`).
- **D-24:** Define sealed `@Serializable AppRoute : NavKey` (`Setup`, `Login`, `Files`) in `navigation/` and wire `TeldriveNavHost` with `rememberNavBackStack` + `NavDisplay` defaulting to `AppRoute.Setup`, including both `SaveableStateHolder` and `ViewModelStore` `NavEntryDecorator`s (subject to verified `Lifecycle 2.10.x` + `Navigation 3 1.2.2` artifact signatures).
- **D-25:** Scaffold `TeldriveTheme` under `core/ui/theme/` following `isSystemInDarkTheme()` with Android 12+ Dynamic Color and a Teldrive cloud-blue/teal Material 3 fallback palette, wire `enableEdgeToEdge()` in `MainActivity`, and render `feature/setup/ServerSetupScreen.kt` as a minimal Material 3 placeholder (`Scaffold` with safe `contentWindowInsets`, app name, `BuildConfig.VERSION_NAME`, `"Target: Teldrive v2.0.14+"`, Phase 2 notice, and light/dark `@Preview` annotations backed by `ui-tooling-preview` + `debugImplementation(ui-tooling)`).
- **D-26:** Skip generating `01-UI-SPEC.md` for Phase 1 (re-run `/gsd-plan-phase 1 --skip-ui`) because Phase 1 delivers only a placeholder Setup shell; generate `UI-SPEC.md` contracts starting in Phase 2 when real user flows begin.
- **D-27:** Rewrite `README.md` in Phase 1 to match `Teldrive v2.0.14+`, `io.github.mndl27.teldrive`, the new package architecture, and the updated Gradle/CI commands.

### Formatting, Lint, Testing & CI Verification
- **D-28:** Configure `ktfmt-gradle` with `kotlinLangStyle()` (4-space indentation matching `kotlin.code.style=official`) excluding generated `build/` files; configure Android `lint` with `abortOnError = true`, `warningsAsErrors = false`, and suppress version-nagging `GradleDependency` and `NewerVersionAvailable` checks.
- **D-29:** Keep `isMinifyEnabled = false` on both `debug` and `release` build types in Phase 1 (deferring R8/ProGuard hardening to `v1.0.0`).
- **D-30:** Add pure-JVM JUnit 4 tests for Json defaults, generated Retrofit/DTO serialization, two-request cookie handling, and debug header redaction using MockWebServer3. Add a fail-closed source guard for generated-type references in all handwritten production Kotlin and Java outside `data/` (ARCH-01) and deprecated encrypted preferences in app source (ARCH-02). Phase 4 owns the file DTO-to-domain mapping (ARCH-03).
- **D-31:** Replace the legacy publishing workflow with a read-only `.github/workflows/ci.yml` in Wave 2. Use JDK 17 to check root and app formatting and compile generated Kotlin from a clean checkout. In Wave 4, extend the same job with explicit generation, generated class verification, lint, JVM unit tests, debug APK assembly, FOSS dependency verification, and APK plus test/lint artifacts. The final workflow runs on PRs to main, pushes to main, and manual dispatch, with concurrency cancellation. **[Amended during Phase 1 UAT 2026-12-06]:** Keep `.github/workflows/ci.yml` read-only (`contents: read`) for PRs and add a separate `.github/workflows/release.yml` (`workflow_run` on successful `CI` `push` to `main`, plus `workflow_dispatch`) that downloads the verified `app-debug-apk` artifact and publishes a GitHub Pre-release (`Teldrive Android @ <short_sha>`), skipping commits that only modify `.planning/`.
- **D-32:** The host lacks the Android SDK and device access, so validate Android builds in GitHub Actions. In Wave 2, create or reuse a feature branch from local main and open a draft PR to main after replacing the publishing workflow. Verify CI for the exact PR head at the end of Waves 2 and 3 and after the full Wave 4 gate. Confirm both artifacts on that run, mark the PR ready, and surface the APK for a manual launch check. Keep the PR open pending device verification and user approval to merge.

### Claude's Discretion
- Exact seed hex colors for the Teldrive cloud-blue/teal Material 3 light/dark fallback palette in `TeldriveTheme`.
- Exact helper/file split inside `core/` (`DispatcherProvider`, theme files) and test class naming under `app/src/test/`.
- Exact Gradle Kotlin DSL wiring for `openApiGenerate` task dependencies (`preBuild` / Kotlin source directory registration) and the FOSS classpath verification check, provided all CI tasks pass cleanly with zero plugin warnings.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Project & Milestone Specs
- `.planning/PROJECT.md` — Project goals, constraints, non-Play-Services FOSS rules, and key architectural decisions
- `.planning/REQUIREMENTS.md` — v0.2.0 MVP-0 requirements (`TOOL-01`, `ARCH-01` mapped to Phase 1) and future deferrals
- `.planning/ROADMAP.md` — Phase 1 goal, plans outline, and 4 verification success criteria
- `.planning/STATE.md` — Accumulated context, blockers/concerns (`minSdk 26` resolved here; toolchain pin & OpenAPI verification remaining for Phase 1)
- `teldrive_android_implementation_plan.md` — Verified dependency matrix candidate pins, Day 1 tasks, and non-negotiable agent guardrails

### Existing Repository Configuration & Reference Files
- `build.gradle.kts` — Current root plugin declarations (`AGP 8.6.1`, `Kotlin 1.9.24` to upgrade via version catalog)
- `app/build.gradle.kts` — Current app build configuration (prototype dependencies, `minSdk 26`, `-PversionCode`/`-PversionName` handling)
- `settings.gradle.kts` — Plugin and dependency repository policy (`FAIL_ON_PROJECT_REPOS`, `google()`, `mavenCentral()`)
- `gradle.properties` — Existing JVM args, `android.useAndroidX`, `nonTransitiveRClass`, `kotlin.code.style=official`
- `gradle/wrapper/gradle-wrapper.properties` — Existing Gradle 8.7 wrapper configuration to upgrade
- `.gitignore` — Confirms `build/` and `/local.properties` are gitignored
- `.github/workflows/android.yml` — Existing CI/release workflow to be replaced by `.github/workflows/ci.yml`
- `app/src/main/AndroidManifest.xml` — Current permissions (`INTERNET`, `ACCESS_NETWORK_STATE`), `allowBackup="false"`, icon, theme, and `MainActivity` attributes
- `app/src/main/res/xml/network_security_config.xml` — Current `<base-config cleartextTrafficPermitted="true" />` policy
- `app/src/main/res/values/strings.xml` — Current `app_name` resource
- `app/src/main/res/values/themes.xml` — Current `Theme.Teldrive` platform style
- `README.md` — Existing prototype README to be rewritten for `v2.0.14+` and `io.github.mndl27.teldrive`

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `app/src/main/res/xml/network_security_config.xml`: Already permits cleartext HTTP for LAN testing; keep intact in Phase 1 while Phase 2 adds remote-HTTP warnings.
- `app/src/main/res/drawable/ic_launcher_foreground.xml` and `app/src/main/res/values/themes.xml`: Existing launcher icon and `Theme.Teldrive` base style can remain in place for MVP-0.
- `app/src/main/AndroidManifest.xml`: Already declares `INTERNET`, `ACCESS_NETWORK_STATE`, and `android:allowBackup="false"`.

### Established Patterns
- `app/build.gradle.kts` already supports optional `-PversionCode` and `-PversionName` Gradle property overrides, which should be preserved alongside the `0.2.0` default.
- `gradle.properties` sets `kotlin.code.style=official`, directly aligning with `ktfmt` `kotlinLangStyle()`.
- No `.planning/codebase/*.md` codebase maps exist yet; the 7 prototype Kotlin files under `app/src/main/kotlin/com/tgdrive/app/` are being removed in Phase 1 (remaining accessible in git history for behavioral reference only).

### Integration Points
- `app/src/main/AndroidManifest.xml` must register `android:name=".TeldriveApp"` and keep `.MainActivity` as the single exported `LAUNCHER` activity.
- `app/build.gradle.kts` must wire `openApiGenerate` output (`app/build/generated/openapi`) into the main Kotlin source set and exclude generated build outputs from `ktfmtCheck`.
- GitHub remote `origin` is `https://github.com/MNDL-27/teldrive-android.git` with `gh` CLI authenticated as `MNDL-27`; local `main` is 1 commit ahead of `origin/main` (`da5b1b3`).

</code_context>

<specifics>
## Specific Ideas

- Use `io.github.mndl27.teldrive` (no hyphen from `MNDL-27`) as permanent `applicationId` and greenfield package root, with `.debug` `applicationIdSuffix` and `"Teldrive Debug"` launcher label so dev and release builds install side-by-side.
- Add a mechanical JVM import-guard unit test so CI fails immediately if any `feature/` or `navigation/` file imports generated OpenAPI classes or `androidx.security.crypto`.
- Keep `api/teldrive.openapi.yaml` strictly verbatim from `tgdrive/teldrive` `v2.0.14` and track provenance with machine-parseable `key=value` metadata in `api/TELDRIVE_VERSION`.
- When running `/gsd-plan-phase 1`, pass `--skip-ui` per D-26 so planning proceeds without generating a `01-UI-SPEC.md` for the placeholder Setup shell.

</specifics>

<deferred>
## Deferred Ideas

- **Android 17 `ACCESS_LOCAL_NETWORK` permission migration:** Deferred beyond MVP-0; revisit when raising `targetSdk` above `36`.
- **Cross-host `X-Api-Key` redirect stripping guard:** OkHttp only strips `Authorization` automatically on cross-host redirects; protect `X-Api-Key` explicitly in Phase 2 `AuthInterceptor` (`02-02`).
- **API 26–28 download storage fallback:** `minSdk = 26` is preserved; pre-MediaStore (`API 26–28`) download path implementation belongs in Phase 4 (`04-02`).
- **UI Design Contracts (`UI-SPEC.md`):** Deferred to Phases 2–4 where actual interactive screens (`ServerSetupScreen`, `LoginScreen`, `FilesScreen`) are built.
- **Robolectric / Compose instrumentation tests & signed R8 release workflow:** Keep Phase 1 tests pure JVM and `isMinifyEnabled = false`; signed R8 release APK publishing and F-Droid metadata remain in `v1.0.0`, while `.github/workflows/release.yml` publishes unsigned debug pre-releases on verified `main` CI passes.

</deferred>

---

*Phase: 01-toolchain-openapi-contract-ci*
*Context gathered: 2026-12-03*
