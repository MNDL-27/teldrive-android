---
phase: 01-toolchain-openapi-contract-ci
plan: 03
subsystem: infra
tags: [android, gradle, agp, openapi-generator, retrofit, kotlinx-serialization, codegen, ci, github-actions, foss, ktfmt]

# Dependency graph
requires:
  - phase: 01-01
    provides: "Gradle 9.9.1 wrapper with SHA-256-pinned distribution checksum, verified MVP-0 dependency catalog and AGP 9.5.3 root build"
  - phase: 01-02
    provides: "Byte-exact upstream Teldrive 2.0.14 OpenAPI 3.0.0 specification with machine-parseable provenance and the D-17 generator exception"
provides:
  - "Permanent application identity io.github.mndl27.teldrive (compileSdk 37.1, minSdk 26, targetSdk 36, debug suffixes, BuildConfig, dependenciesInfo disabled)"
  - ":app:verifyTeldriveOpenApi provenance gate asserting the pinned spec SHA-256 and the four upstream provenance fields before any generation"
  - ":app:openApiGenerate emitting 151 Retrofit + kotlinx.serialization Kotlin files under app/build/generated/openapi/src/main/kotlin/io/github/mndl27/teldrive/data/remote/generated"
  - ":app:verifyGeneratedOpenApiDebug compiling the generated client and printing OPENAPI_KOTLIN_COMPILED"
  - ":app:verifyFossDependencies rejecting com.google.android.gms, com.google.firebase and com.google.android.play on both runtime classpaths"
  - "All seven legacy com.tgdrive.app prototype sources and the androidx.security:security-crypto dependency removed"
  - ".github/workflows/ci.yml — least-privilege pull_request CI with Gradle wrapper checksum verification"
  - "Green draft Phase 1 PR https://github.com/MNDL-27/teldrive-android/pull/1 (CI run 47253548399 on tested head 9864d6a)"
affects: [01-04, 01-05, 01-06, app-architecture, data-boundary, codegen, ci, release-tooling]

# Actuals (#2632) — pairs with the plan's `estimate` to calibrate future estimates.
# Same estimateTokens scale (chars/4 over the realized diff), never a harness token count.
actuals:
  tokens: 15096
  tasks: 4
  commits: 3
plan_head_before: 05bd1ad61073902d400150a3dce7fbf56b1f041f
plan_head_after: 9864d6aa26b51ee6066a41260f61e7dc96edad41
plan_merge_ref: feat/phase-01-toolchain-openapi-ci
plan_merge_commit: 0e376f8bd56c54288c8d9f4531cdd214ccee7cb9

# Tech tracking
tech-stack:
  added:
    - "OpenAPI Generator 7.28.0 Gradle plugin (kotlin generator, jvm-retrofit2 library, kotlinx.serialization)"
    - "AGP 9.5.3 Variant API generated-source registration (variant.sources.kotlin.addGeneratedSourceDirectory)"
    - "GitHub Actions pull_request CI on JDK 17 with platforms;android-37.1 and build-tools;36.0.0"
  patterns:
    - "Provenance-gated code generation: a SHA-256 + provenance assertion task runs before the generator task"
    - "Compile-proof gate: a verification task depends on the Kotlin compile task and asserts the expected class files exist in its outputs"
    - "Least-privilege CI: read-only token, no persisted credentials, checkout of the exact pull request head SHA"

key-files:
  created:
    - .github/workflows/ci.yml
  modified:
    - app/build.gradle.kts
    - app/src/main/AndroidManifest.xml
    - build.gradle.kts
    - settings.gradle.kts
  deleted:
    - .github/workflows/android.yml
    - app/src/main/kotlin/com/tgdrive/app/MainActivity.kt
    - app/src/main/kotlin/com/tgdrive/app/OnboardingScreen.kt
    - app/src/main/kotlin/com/tgdrive/app/api/TeldriveClient.kt
    - app/src/main/kotlin/com/tgdrive/app/auth/QrLogin.kt
    - app/src/main/kotlin/com/tgdrive/app/auth/QrLoginScreen.kt
    - app/src/main/kotlin/com/tgdrive/app/auth/TokenStore.kt
    - app/src/main/kotlin/com/tgdrive/app/data/Models.kt

key-decisions:
  - "Locked the permanent application identity to io.github.mndl27.teldrive with applicationIdSuffix .debug and versionNameSuffix -debug (D-01..D-06), and disabled dependenciesInfo in both the APK and the bundle so F-Droid/Obtainium builds stay reproducible"
  - "Set both validateSpec.set(false) and skipValidateSpec.set(true) (plus strictSpec.set(false)) for the D-17 exception: OpenAPI Generator 7.28.0 applies setValidateSpec(!skipValidateSpec) after setValidateSpec(validateSpec) and the extension defaults skipValidateSpec to false, so validateSpec alone is silently overridden"
  - "Registered the generated source tree with the AGP 9 Variant API (variant.sources.kotlin?.addGeneratedSourceDirectory(openApiTask, GenerateTask::outputDir)) instead of the sourceSet fallback — verified working: 406 generated class files compiled into the debug variant, so the plan's nested-directory fallback was not needed"
  - "Proved generated Kotlin compiles with a classloader-safe generic inspection of compileDebugKotlin's output directories instead of typed Kotlin Gradle Plugin access, so the gate does not depend on KGP internal class names"
  - "Replaced the legacy release workflow (softprops/action-gh-release, contents: write) with a read-only pull_request gate; the release tooling is deferred to Plan 01-06 so the Phase 1 gate stays least-privilege"
  - "Verified the Gradle wrapper supply chain in CI for both the 9.9.1 primary pin and the coordinated D-08 9.8.1 fallback (distribution URL, ZIP SHA-256 and wrapper JAR SHA-256), failing closed on an unknown URL or any mismatch"
  - "Committed the ktfmt fixes to the root build.gradle.kts and settings.gradle.kts alongside the CI workflow in the Task 3 commit, because the new workflow's :ktfmtCheckScripts gate would otherwise fail on the pre-existing unformatted root scripts"

patterns-established:
  - "Contract gate before generator: :app:verifyTeldriveOpenApi -> :app:openApiGenerate, so unreviewed spec bytes can never reach code generation"
  - "Generated-source registration through androidComponents.onVariants, keeping generated Kotlin inside the app module and behind the data/ boundary (D-16, D-18)"
  - "Compile-proof verification task that depends on compileDebugKotlin and asserts concrete class files, making the CI gate a compilation proof rather than a file-existence check"
  - "Wrapper supply-chain check: parse distributionUrl/distributionSha256Sum and compare the wrapper JAR digest before Gradle is allowed to run"

requirements-completed: [TOOL-01, ARCH-01]

# Coverage metadata (#1602) — one entry per shipped deliverable.
coverage:
  - id: D1
    description: "app/build.gradle.kts locks the permanent app identity io.github.mndl27.teldrive with compileSdk 37.1, minSdk 26, targetSdk 36, debug applicationIdSuffix .debug, versionNameSuffix -debug, BuildConfig enabled and dependenciesInfo disabled"
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "python3 required-token + banned-token + manifest gate (Task 1 <automated>) -> APP_BUILD_AND_MANIFEST_OK"
        status: pass
    human_judgment: false
  - id: D2
    description: ":app:verifyTeldriveOpenApi asserts the pinned spec SHA-256 bdfcb3c… and the VERSION/COMMIT/SOURCE_URL/SHA256 provenance tuple before :app:openApiGenerate runs, so the D-17 validation exception can only apply to the reviewed bytes"
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "./gradlew :app:verifyTeldriveOpenApi -> \"Teldrive OpenAPI spec verified: 2.0.14 (bdfcb3cac77bef311ac143a25b4c01bc2f93bdeceaad72b9cbdf337f6e392060)\""
        status: pass
    human_judgment: false
  - id: D3
    description: ":app:openApiGenerate emits 151 Retrofit + kotlinx.serialization Kotlin files (17 API interfaces, 119 models) under io.github.mndl27.teldrive.data.remote.generated and excludes ApiClient.kt, auth/** and PublicSharesApi.kt"
    requirement: ARCH-01
    verification:
      - kind: other
        ref: "generation + filesystem audit -> 151 kt files, 17 api interfaces, 119 models, 0 PublicSharesApi.kt, 0 ApiClient.kt, 0 auth/ directory"
        status: pass
    human_judgment: false
  - id: D4
    description: ":app:verifyGeneratedOpenApiDebug depends on compileDebugKotlin, asserts SystemApi.class, FilesApi.class and HealthStatus.class exist in the compile outputs, re-asserts the exclusions and prints OPENAPI_KOTLIN_COMPILED"
    requirement: TOOL-01
    verification:
      - kind: integration
        ref: "./gradlew :app:verifyGeneratedOpenApiDebug --no-daemon -> OPENAPI_KOTLIN_COMPILED (406 compiled generated class files)"
        status: pass
      - kind: integration
        ref: "CI run 47253548399, step \"Verify generated Kotlin\" -> OPENAPI_KOTLIN_COMPILED"
        status: pass
    human_judgment: false
  - id: D5
    description: ":app:verifyFossDependencies resolves debugRuntimeClasspath and releaseRuntimeClasspath and fails when com.google.android.gms, com.google.firebase or com.google.android.play enter either classpath"
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "./gradlew :app:verifyFossDependencies --no-daemon -> BUILD SUCCESSFUL"
        status: pass
    human_judgment: false
  - id: D6
    description: "All seven legacy com.tgdrive.app prototype Kotlin files are removed (they remain in git history), androidx.security:security-crypto is gone from the dependency set, and AndroidManifest.xml registers .TeldriveApp with allowBackup=false, windowSoftInputMode=adjustResize and no android:configChanges"
    requirement: ARCH-01
    verification:
      - kind: other
        ref: "python3 legacy-tree gate (Task 2 <automated>) -> LEGACY_KOTLIN_DELETED_OK"
        status: pass
      - kind: other
        ref: "python3 manifest gate (Task 1 <automated>) -> APP_BUILD_AND_MANIFEST_OK"
        status: pass
    human_judgment: false
  - id: D7
    description: ".github/workflows/ci.yml is a least-privilege pull_request CI on main with contents: read, a ci-<ref> concurrency group, actions/checkout@v7 (persist-credentials: false, exact PR head SHA), actions/setup-java@v6 (Temurin 17, Gradle cache), android-actions/setup-android@v4, the pinned SDK packages, Gradle wrapper checksum verification and the Verify generated Kotlin gate"
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "python3 workflow-content gate (Task 3 <automated>) -> WAVE2_CI_CONFIG_OK"
        status: pass
      - kind: other
        ref: "local execution of the \"Verify the Gradle wrapper\" step plus four negative cases (unknown URL, bad ZIP digest, missing digest, wrong JAR digest) -> all rejected with ::error::"
        status: pass
    human_judgment: false
  - id: D8
    description: "Draft Phase 1 PR https://github.com/MNDL-27/teldrive-android/pull/1 has a successful JDK 17 CI run (47253548399) on the exact tested head 9864d6aa26b51ee6066a41260f61e7dc96edad41, with the generated Kotlin compile proof present in the logs"
    requirement: TOOL-01
    verification:
      - kind: integration
        ref: "python3 exact-head draft PR + workflow run + log gate (Task 4 <automated>) -> WAVE2_CI_GREEN https://github.com/MNDL-27/teldrive-android/pull/1 https://github.com/MNDL-27/teldrive-android/actions/runs/47253548399 9864d6aa26b51ee6066a41260f61e7dc96edad41"
        status: pass
    human_judgment: false

# Metrics
duration: 1h 17m
completed: 2026-12-04
status: complete
---

# Phase 01 Plan 03: Toolchain, OpenAPI Contract & CI Summary

**The app now builds under its permanent `io.github.mndl27.teldrive` identity, generates and compiles a provenance-gated Retrofit client from the pinned Teldrive 2.0.14 contract, and proves it on a green draft-PR CI run**

## Performance

- **Duration:** 1h 17m
- **Started:** 2026-12-04T01:28:43Z
- **Completed:** 2026-12-04T02:46:28Z
- **Tasks:** 4
- **Files modified:** 13 (1 created, 4 modified, 8 deleted)

## Accomplishments

- **Locked the permanent app identity.** `app/build.gradle.kts` now declares `namespace`/`applicationId` `io.github.mndl27.teldrive`, `compileSdk { version = release(37) { minorApiLevel = 1 } }`, `minSdk = 26`, `targetSdk = 36`, `applicationIdSuffix = ".debug"`, `versionNameSuffix = "-debug"`, `buildConfig = true`, `isMinifyEnabled = false` on release, and `dependenciesInfo { includeInApk = false; includeInBundle = false }` so F-Droid and Obtainium builds stay reproducible. Java 17 source/target and a `jvmToolchain(17)` match the D-32 JDK pin, and lint runs with `abortOnError = true`.
- **Gated generation behind the contract's own provenance.** `:app:verifyTeldriveOpenApi` streams the vendored spec through SHA-256 and asserts `bdfcb3cac77bef311ac143a25b4c01bc2f93bdeceaad72b9cbdf337f6e392060` plus the `VERSION` / `COMMIT` / `SOURCE_URL` / `SHA256` tuple from `api/TELDRIVE_VERSION`; `:app:openApiGenerate` depends on it, so the D-17 validation exception can only ever apply to the reviewed bytes. Generation emitted **151** Kotlin files (17 API interfaces, 119 models) under `io.github.mndl27.teldrive.data.remote.generated`, with `ApiClient.kt`, `auth/**` and `PublicSharesApi.kt` excluded and `object`/`AnyType` mapped to `kotlinx.serialization.json.JsonElement`.
- **Proved the generated client compiles, not merely exists.** The generated tree is registered with the AGP 9 Variant API (`variant.sources.kotlin?.addGeneratedSourceDirectory(...)`), so `:app:compileDebugKotlin` consumes it automatically — **406** generated class files land in the debug variant. `:app:verifyGeneratedOpenApiDebug` depends on that compile task, asserts `SystemApi.class`, `FilesApi.class` and `HealthStatus.class` exist in its outputs, re-asserts the exclusions, and prints `OPENAPI_KOTLIN_COMPILED`.
- **Added the FOSS runtime gate.** `:app:verifyFossDependencies` resolves both `debugRuntimeClasspath` and `releaseRuntimeClasspath` and fails if `com.google.android.gms`, `com.google.firebase` or `com.google.android.play` ever enter the dependency graph. Only the reviewed Phase 1 catalog dependencies are declared, and `androidx.security:security-crypto` is gone.
- **Removed the prototype.** All seven `com/tgdrive/app` sources (MainActivity, OnboardingScreen, TeldriveClient, QrLogin, QrLoginScreen, TokenStore, Models) were `git rm`-ed and stay available in git history. `AndroidManifest.xml` now registers `.TeldriveApp`, keeps `allowBackup="false"` and `windowSoftInputMode="adjustResize"`, and no longer carries the legacy `android:configChanges`.
- **Shipped a least-privilege CI gate.** `.github/workflows/ci.yml` replaces the legacy release workflow: `pull_request` on `main`, `contents: read`, `ci-${{ github.ref }}` concurrency with cancel-in-progress, `actions/checkout@v7` on the exact PR head SHA with `persist-credentials: false`, `actions/setup-java@v6` (Temurin 17, Gradle cache), `android-actions/setup-android@v4` with `packages: ""`, `sdkmanager "platforms;android-37.1" "build-tools;36.0.0"`, a Gradle wrapper supply-chain check (distribution URL + ZIP digest + wrapper JAR digest for 9.9.1 and the D-08 9.8.1 fallback) and the `Verify generated Kotlin` step running `./gradlew :ktfmtCheckScripts :app:ktfmtCheck :app:verifyGeneratedOpenApiDebug --no-daemon`.
- **Proved it on real CI.** Draft PR [#1](https://github.com/MNDL-27/teldrive-android/pull/1) (`feat/phase-01-toolchain-openapi-ci`) is green: run `47253548399` completed successfully on the exact tested head `9864d6aa26b51ee6066a41260f61e7dc96edad41`, and the `Verify generated Kotlin` step prints `OPENAPI_KOTLIN_COMPILED` on a clean runner with no cached build output.

## Task Commits

Each task was committed atomically:

1. **Task 1: Configure the app build, OpenAPI generation and manifest** - `886c749` (feat)
2. **Task 2: Remove all seven legacy prototype sources** - `ec904e8` (refactor)
3. **Task 3: Replace the release workflow with the generated-client PR gate** - `9864d6a` (ci)

**Plan metadata:** committed separately as `docs(01-03): complete toolchain, openapi contract & CI plan` — this SUMMARY, plus `STATE.md`, `ROADMAP.md` and `REQUIREMENTS.md`

## Files Created/Modified

- `app/build.gradle.kts` - **Rewritten.** AGP 9.5.3 app configuration, the `openApiGenerate` task with the reviewed D-17 exception, the `verifyTeldriveOpenApi` provenance gate, the Variant API generated-source registration, `verifyGeneratedOpenApiDebug`, `verifyFossDependencies`, ktfmt/lint configuration and the Phase 1 dependency set.
- `app/src/main/AndroidManifest.xml` - Registers `.TeldriveApp`, keeps `allowBackup="false"` and `windowSoftInputMode="adjustResize"`, drops the legacy `android:configChanges`.
- `.github/workflows/ci.yml` - **New.** Least-privilege `pull_request` CI with the wrapper supply-chain check and the generated-Kotlin compile gate.
- `build.gradle.kts` - Reformatted to the ktfmt `kotlinLangStyle()` canonical form so the new root formatter gate passes.
- `settings.gradle.kts` - Reformatted (blank line before `include(":app")`) so the new root formatter gate passes.
- `.github/workflows/android.yml` - **Deleted.** The legacy release workflow (`softprops/action-gh-release`, `contents: write`) is replaced by the read-only CI gate.
- `app/src/main/kotlin/com/tgdrive/app/{MainActivity,OnboardingScreen}.kt`, `app/src/main/kotlin/com/tgdrive/app/api/TeldriveClient.kt`, `app/src/main/kotlin/com/tgdrive/app/auth/{QrLogin,QrLoginScreen,TokenStore}.kt`, `app/src/main/kotlin/com/tgdrive/app/data/Models.kt` - **Deleted.** The seven prototype sources, preserved in git history.

## Decisions Made

- **Absorbed the generator's `info.summary` rejection in build configuration, with the digest as the gate.** The D-17 exception is only meaningful if it cannot be applied to unreviewed bytes, so `verifyTeldriveOpenApi` runs first and the pinned SHA-256 plus the four provenance fields must match before `openApiGenerate` is allowed to run.
- **Set `skipValidateSpec` as well as `validateSpec`.** OpenAPI Generator 7.28.0's Gradle plugin applies `configurator.setValidateSpec(!skipValidateSpec)` *after* `setValidateSpec(validateSpec)`, and the extension's `skipValidateSpec.convention(false)` means `validateSpec.set(false)` alone is silently overridden. Both flags — plus `strictSpec.set(false)` — must agree for the exception to work.
- **Used the Variant API rather than the sourceSet fallback.** The plan allowed `android.sourceSets.named("main") { kotlin.directories += ... }` with explicit `preBuild`/`KotlinCompilationTask` dependencies as a fallback. The primary wiring (`variant.sources.kotlin?.addGeneratedSourceDirectory(...)`) was verified to work end-to-end — the generated nested `src/main/kotlin/**` tree is recursive in AGP 9.5.3, so the fallback (and its extra task-graph coupling) was unnecessary.
- **Proved compilation via generic task outputs instead of typed KGP access.** `compileDebugKotlin` is a KGP `KotlinCompile`, but depending on its internal class names would make the gate brittle across plugin versions. Inspecting `compileTask.outputs.files.files.filter { it.isDirectory }` is classloader-safe and yields the same proof.
- **Kept the CI gate read-only and deferred release tooling.** The legacy workflow wrote releases and used `contents: write`. Phase 1 needs a verification gate, not a release path, so the new workflow drops the release action entirely and Plan 01-06 owns the final triggers, tasks and artifacts.
- **Verified the Gradle wrapper in CI for both the primary and fallback versions.** The gate parses `distributionUrl` and `distributionSha256Sum`, matches the exact official URL to its reviewed ZIP and wrapper JAR digests, and fails closed on an unknown URL, a missing property, a digest mismatch or a non-executable `gradlew`. The 9.8.1 fallback is included so a Gradle incompatibility can be resolved without a second workflow edit.
- **Shipped the root ktfmt fixes with the workflow that enforces them.** `:ktfmtCheckScripts` failed on the root `build.gradle.kts` and `settings.gradle.kts` committed by Plan 01-02. Because the Task 3 workflow introduces that gate, the reformatting belongs in the same commit rather than in a follow-up that would leave CI red.

## Deviations from Plan

- **The root `build.gradle.kts` / `settings.gradle.kts` ktfmt reformatting was added to the Task 3 commit.** The plan listed only the workflow files for Task 3, but its `Verify generated Kotlin` step runs `:ktfmtCheckScripts`, which fails on the pre-existing unformatted root scripts from Plan 01-02. Fixing them in the same commit keeps the introduced gate green on its first run; no other file scope changed.
- **The generated-source fallback was not needed.** The plan's Task 1 fallback (`sourceSets`-based registration plus explicit `preBuild`/Kotlin compilation dependencies) was unnecessary because the primary Variant API wiring compiled the full nested generated tree. No deviation from the intent — only from the contingency path.

## Issues Encountered

- **No local JDK or Android SDK existed (D-32).** The host had neither a JDK 17 nor an Android SDK, so the Gradle-level gates could not run locally at all. A pinned Temurin JDK 17, an Android SDK with `platforms;android-37.1` and `build-tools;36.0.0`, and a `GRADLE_USER_HOME` were provisioned under `/tmp/opencode` to make generation, compilation and formatting verifiable before pushing. `local.properties` was written with `sdk.dir` and is gitignored; nothing in the repository was changed to accommodate the local toolchain.
- **The OpenAPI Generator validation exception did not take effect on the first attempt.** `validateSpec.set(false)` alone was overridden by the plugin's internal `setValidateSpec(!skipValidateSpec)`, and the build still failed with `attribute info.summary is unexpected`. Setting `skipValidateSpec.set(true)` alongside it produced the expected generation run with only that single validation complaint remaining, which the D-17 exception is scoped to cover.
- **The pre-existing root scripts failed the formatter gate.** `:ktfmtCheckScripts` failed on the root `build.gradle.kts` and `settings.gradle.kts` as committed by Plan 01-02 — `ktfmt { kotlinLangStyle() }` is the canonical single-line form and `settings.gradle.kts` was missing a separator line before `include(":app")`. Both were reformatted with `:ktfmtFormatScripts` and committed with the workflow that runs the check.
- **Pre-existing untracked artifact.** `.planning/phases/01-toolchain-openapi-contract-ci/.review-diagnostics/` was already untracked before this plan started and is not part of Plan 01-03's scope. It was deliberately left untracked rather than committed into this plan's history or added to `.gitignore`.
- **The plan's own branch target did not exist on the remote.** `origin/main` was at `c02e411` (the pre-planning prototype history) while the local `main` carried the Wave 1 planning and Plan 01-01/01-02 commits. The feature branch was therefore created from the local implementation history and pushed as `feat/phase-01-toolchain-openapi-ci`, exactly as Task 4 specifies, leaving `origin/main` untouched.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- **Ready for `01-04` / `01-05`:** the `data.remote.generated` package exists with a compiled Retrofit client and the `data/` boundary is enforced by the package layout and the generated-source registration. `TeldriveApp` and `MainActivity` are referenced by the manifest and are expected to arrive in Wave 3.
- **Ready for `01-06`:** `.github/workflows/ci.yml` is the single CI workflow, runs on `pull_request` against `main` with `contents: read`, and already executes `:ktfmtCheckScripts`, `:app:ktfmtCheck` and `:app:verifyGeneratedOpenApiDebug`. Plan 01-06 adds the final triggers, lint, APK assembly, JVM tests and artifacts.
- **Carried into `01-06`:** the release path from the deleted legacy workflow (`softprops/action-gh-release`) still has to be rebuilt under least-privilege rules, and the full `:app:lint` / `assembleDebug` / JVM test suite has not yet run anywhere.
- **Open carry-forward:** `TOOL-01` and `ARCH-01` stay open in `REQUIREMENTS.md` until every Phase 1 plan declaring them has produced a `*-SUMMARY.md`, per the shared-requirement-ID gate (Plan 01-06 still declares them).
- **Recorded for `01-06`:** draft PR `https://github.com/MNDL-27/teldrive-android/pull/1`, CI run `47253548399`, CI run URL `https://github.com/MNDL-27/teldrive-android/actions/runs/47253548399`, tested head `9864d6aa26b51ee6066a41260f61e7dc96edad41`.

## Self-Check: PASSED

- All 4 `key-files` paths resolved on disk: `FOUND` for `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `.github/workflows/ci.yml`; `ABSENT` (deleted as planned) for `.github/workflows/android.yml`.
- All 3 task commits are ancestors of `HEAD`: `FOUND` for `886c749`, `ec904e8`, `9864d6a`.
- All 4 plan `<verify>` gates re-run clean from the PLAN.md source at plan close: `APP_BUILD_AND_MANIFEST_OK` (Task 1), `LEGACY_KOTLIN_DELETED_OK` (Task 2), `WAVE2_CI_CONFIG_OK` (Task 3), `WAVE2_CI_GREEN https://github.com/MNDL-27/teldrive-android/pull/1 https://github.com/MNDL-27/teldrive-android/actions/runs/47253548399 9864d6aa26b51ee6066a41260f61e7dc96edad41` (Task 4).
- Task 1 acceptance criteria: 4/4 PASS — permanent identity and SDK pins present; `openApiGenerate` depends on `verifyTeldriveOpenApi` and carries the D-17 exception plus the reviewed mappings and exclusions; `verifyFossDependencies` resolves both runtime classpaths and ktfmt/lint are configured; the manifest registers `.TeldriveApp` with `allowBackup="false"`, `windowSoftInputMode="adjustResize"` and no `android:configChanges`.
- Task 2 acceptance criteria: 1/1 PASS — zero Kotlin files remain under `app/src/main/kotlin/com/tgdrive/`.
- Task 3 acceptance criteria: 4/4 PASS — workflow named `CI` with job `verify` on `ubuntu-latest`; `pull_request` on `main` with `contents: read`; the three reviewed actions at `v7`/`v6`/`v4` and the pinned SDK packages; the wrapper verification step rejects an unknown URL, a wrong ZIP digest, a missing digest and a wrong wrapper JAR digest in four local negative cases.
- Task 4 acceptance criteria: 2/2 PASS — the draft PR's exact head has a successful JDK 17 CI run, and `OPENAPI_KOTLIN_COMPILED` appears exactly once in the run log; the PR URL, run ID, run URL and tested SHA are recorded above.
- Generation audit: 151 generated `.kt` files, 17 API interfaces, 119 models, 0 `PublicSharesApi.kt`, 0 `ApiClient.kt`, 0 `auth/` directory, 406 compiled generated class files.
- Stub scan over the created and modified files: no `TODO`, `FIXME`, `NotImplementedError` or `stub` markers found.

---
*Phase: 01-toolchain-openapi-contract-ci*
*Completed: 2026-12-04*
