---
phase: 01-toolchain-openapi-contract-ci
plan: 06
subsystem: testing
tags: [jvm-tests, junit4, mockwebserver3, okhttp, retrofit, kotlinx-serialization, architecture-guard, github-actions, ci, artifacts, jdk17, foss]

# Dependency graph
requires:
  - phase: 01-03
    provides: "Least-privilege pull_request CI, :app:verifyGeneratedOpenApiDebug printing OPENAPI_KOTLIN_COMPILED, the pinned OpenAPI 2.0.14 contract and the generated Retrofit/kotlinx.serialization client"
  - phase: 01-04
    provides: "DefaultAppContainer with an internal constructor exposing debug and HttpLoggingInterceptor.Logger seams, NetworkConfig.REDACTED_HEADERS and NetworkConfig.userAgent()"
  - phase: 01-05
    provides: "MainActivity.kt, TeldriveApp.kt and the nonempty core/ui, feature and navigation source trees the architecture guard must cover"
provides:
  - "app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt — 8 pure-JVM tests over the production Json config, the generated SystemApi and FilesApi, the production User-Agent, the two-request no-cookie behavior and debug-only header redaction"
  - "app/src/test/kotlin/io/github/mndl27/teldrive/architecture/ArchitectureImportGuardTest.kt — 3 fail-closed filesystem tests enforcing the data/ boundary and banning androidx.security.crypto"
  - ".github/workflows/ci.yml — the full JDK 17 Phase 1 gate (openApiGenerate, ktfmtCheckScripts, ktfmtCheck, verifyGeneratedOpenApiDebug, lintDebug, testDebugUnitTest, assembleDebug, verifyFossDependencies) triggered by pull_request, push to main and workflow_dispatch"
  - "actions/upload-artifact@v7 uploads named app-debug-apk (if-no-files-found: error) and build-reports (if: always())"
  - "Green ready-for-review Phase 1 PR https://github.com/MNDL-27/teldrive-android/pull/1 (CI run 47298147778 on tested head ad36ee6c048bb9d338b887fe3b731823a1815dfd)"
affects: [01-07, phase-02-storage-session-gate, phase-03-authentication-flow, phase-04-folder-browsing-downloads-e2e, testing, ci, device-verification]

# Actuals (#2632) — pairs with the plan's `estimate` to calibrate future estimates.
# Same estimateTokens scale (chars/4 over the realized diff), never a harness token count.
actuals:
  tokens: 123
  tasks: 3
  commits: 3
plan_head_before: fb5f39fa01c2a02c3365c4034d9ff40f0c45ad1a
plan_head_after: ad36ee6c048bb9d338b887fe3b731823a1815dfd
plan_merge_ref: feat/phase-01-toolchain-openapi-ci
plan_merge_commit: 0e376f8bd56c54288c8d9f4531cdd214ccee7cb9

# Tech tracking
tech-stack:
  added:
    - "Pure-JVM unit-test source set app/src/test/kotlin (JUnit 4 + kotlinx-coroutines-test runTest + mockwebserver3 5.5.1)"
    - "actions/upload-artifact@v7 for the debug APK and the build reports"
  patterns:
    - "Test against the production container: DefaultAppContainer() is constructed with the shipping defaults so the real Json, OkHttp and generated Retrofit interfaces are exercised instead of stand-ins"
    - "Inject the logging seam: the internal constructor parameters debug and HttpLoggingInterceptor.Logger let a test observe exactly what the release build would log"
    - "Non-vacuous negative evidence: a cookie assertion is paired with a control test proving the same Set-Cookie fixture IS replayable by a cookie-storing client"
    - "Filesystem boundary guard: a JUnit test resolves the real source tree and fails closed, so a missing or moved source root can never silently pass the guard"
    - "Always-on diagnostics: the build-reports upload runs with if: always() so a red gate still ships its lint and test evidence"

key-files:
  created:
    - app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt
    - app/src/test/kotlin/io/github/mndl27/teldrive/architecture/ArchitectureImportGuardTest.kt
  modified:
    - .github/workflows/ci.yml
    - .gitignore

key-decisions:
  - "Proved the Wave 3 app shell on the early workflow before widening it — the Wave 3 head fb5f39f was pushed and its CI run 47287053434 was confirmed green with OPENAPI_KOTLIN_COMPILED before any test or workflow change landed, so an app-shell compile break would still have been caught by the narrow gate"
  - "Asserted the cookie behavior against a replayable fixture — the no-Cookie assertion alone could pass vacuously, so a companion test drives the identical Set-Cookie through a cookie-storing OkHttpClient and proves the fixture really does replay"
  - "Used the generated DTO property names from app/build/generated/openapi rather than re-deriving them from the YAML — the compiled client is the contract the app actually talks to, and FileEntry.size maps to the Kotlin property propertySize"
  - "Kept the architecture guard a filesystem scan instead of a compile-time check — it must cover .kt and .java in main, debug and release without the Android SDK, and it must report the offending source path rather than only failing the build"
  - "Exempted only io/github/mndl27/teldrive/data/ from the generated-type check — the plan allows exactly that package path, and the guard matches the full path segment so a sibling directory cannot slip through"
  - "Kept the CI job single and least-privilege — the workflow stayed read-only (contents: read), added no release action, and only gained triggers and artifact uploads"
  - "Added .kotlin/ to .gitignore — the Kotlin DSL writes .kotlin/sessions/*.salive while compiling build scripts, and that local-only artifact must never reach the repository"

patterns-established:
  - "Contract test over a live MockWebServer instead of a mocked API — the generated Retrofit interface, the OkHttp client and the JSON converter are all real, so the test pins the wire contract rather than a test double's shape"
  - "Boundary enforcement as a unit test — the data/ isolation and the EncryptedSharedPreferences ban are checked on every test run, not only in review"
  - "CI as the release evidence — the APK and the reports are uploaded by the gate that produced them, so the device checkpoint and the merge decision read from the same run"

requirements-completed: [TOOL-01, ARCH-01]

# Coverage metadata (#1602) — one entry per shipped deliverable.
coverage:
  - id: D1
    description: "The Wave 3 app shell compiles and passes the JDK 17 gate on the exact PR head before the tests and the widened workflow are introduced"
    requirement: TOOL-01
    verification:
      - kind: integration
        ref: "CI run 47287053434 on head fb5f39fa01c2a02c3365c4034d9ff40f0c45ad1a — conclusion success, OPENAPI_KOTLIN_COMPILED present in the logs"
        status: pass
    human_judgment: false
  - id: D2
    description: "DefaultAppContainerTest proves the production Json configuration ignores unknown keys, coerces an unknown enum value to its default and omits a null field on encode"
    requirement: TOOL-01
    verification:
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt#jsonIgnoresUnknownKeysAndCoercesAnUnknownEnumValueToItsDefault"
        status: pass
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt#jsonOmitsANullFieldWhenEncoding"
        status: pass
    human_judgment: false
  - id: D3
    description: "DefaultAppContainerTest drives the generated SystemApi.healthLive() and FilesApi.listFiles() against mockwebserver3, asserting the /api/health/live and /api/v1/files paths, the decoded payload, the opaque nextCursor and the production User-Agent"
    requirement: TOOL-01
    verification:
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt#generatedSystemApiDecodesHealthAndSendsTheProductionUserAgent"
        status: pass
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt#generatedFilesApiDecodesAFolderAndTheOpaqueNextCursor"
        status: pass
    human_judgment: false
  - id: D4
    description: "The production client sends no Cookie on a follow-up request after the server set one, and the same Set-Cookie fixture is proven replayable by a cookie-storing client so the assertion cannot be vacuous"
    requirement: TOOL-01
    verification:
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt#generatedSystemApiDoesNotReplayAServerCookieOnTheNextRequest"
        status: pass
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt#theServerCookieFixtureIsReplayableByACookieStoringClient"
        status: pass
    human_judgment: false
  - id: D5
    description: "The real HttpLoggingInterceptor redacts Authorization, X-Api-Key, Cookie and Set-Cookie in debug builds, leaks no synthetic value, and logs nothing at all when debug is false"
    requirement: TOOL-01
    verification:
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt#debugLoggingRedactsEverySensitiveHeaderValue"
        status: pass
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt#releaseLoggingReceivesNothingAtAll"
        status: pass
    human_judgment: false
  - id: D6
    description: "ArchitectureImportGuardTest resolves the real app/src tree, fails closed when it is missing, proves the scan covers MainActivity.kt, TeldriveApp.kt and the nonempty core/ui, feature and navigation trees, rejects generated OpenAPI references outside io/github/mndl27/teldrive/data/ and rejects androidx.security.crypto or EncryptedSharedPreferences anywhere in the production sources"
    requirement: ARCH-01
    verification:
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/architecture/ArchitectureImportGuardTest.kt#theScanCoversTheMandatoryApplicationSources"
        status: pass
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/architecture/ArchitectureImportGuardTest.kt#handwrittenSourcesOutsideDataNeverReferenceGeneratedTypes"
        status: pass
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/architecture/ArchitectureImportGuardTest.kt#productionSourcesNeverUseDeprecatedEncryptedPreferences"
        status: pass
      - kind: other
        ref: "negative control — a temporary FileEntry import under feature/setup made handwrittenSourcesOutsideDataNeverReferenceGeneratedTypes fail with the offending path, and the temporary file was removed"
        status: pass
    human_judgment: false
  - id: D7
    description: ".github/workflows/ci.yml runs the complete Phase 1 gate on JDK 17 — :app:openApiGenerate, :ktfmtCheckScripts, :app:ktfmtCheck, :app:verifyGeneratedOpenApiDebug, :app:lintDebug, :app:testDebugUnitTest, :app:assembleDebug and :app:verifyFossDependencies — triggered by pull_request to main, push to main and workflow_dispatch, with contents: read, the exact-head checkout, the pinned SDK packages and the Gradle wrapper checksum validation"
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "python3 workflow-content gate (Task 2 <automated>) -> CI_WORKFLOW_OK"
        status: pass
      - kind: integration
        ref: "CI run 47298147778, step \"Run the full Phase 1 gate\" -> BUILD SUCCESSFUL"
        status: pass
    human_judgment: false
  - id: D8
    description: "The gate uploads the debug APK as app-debug-apk with if-no-files-found: error and the lint plus JVM test reports as build-reports with if: always(), and both artifacts are nonexpired on the verified run"
    requirement: TOOL-01
    verification:
      - kind: integration
        ref: "CI run 47298147778 artifacts API -> app-debug-apk (id 15822937074) and build-reports (id 15823501189), both expired=false, both verified by gh run download"
        status: pass
    human_judgment: false
  - id: D9
    description: "Phase 1 PR #1 is open against main, marked ready for review, and its exact head ad36ee6c048bb9d338b887fe3b731823a1815dfd carries a successful CI run with both artifacts"
    requirement: TOOL-01
    verification:
      - kind: integration
        ref: "python3 exact-head PR + workflow run + artifact gate (Task 3 <automated>) -> REMOTE_CI_GREEN_PR_1 ad36ee6c048bb9d338b887fe3b731823a1815dfd https://github.com/MNDL-27/teldrive-android/actions/runs/47298147778"
        status: pass
    human_judgment: false
  - id: D10
    description: "The uploaded debug APK installs and launches to the setup screen with the Teldrive Debug label and the 0.2.0-debug version on a real device or emulator"
    verification: []
    human_judgment: true
    rationale: "The host has no Android SDK platform or device access (D-32). The APK is produced and verified as a valid package (io.github.mndl27.teldrive.debug, application-label 'Teldrive Debug', versionName 0.2.0-debug, targetSdkVersion 36), but the on-device launch, the setup screen content, the edge-to-edge layout, the system Back behaviour and the rotation restoration can only be observed by a human with a device."

# Metrics
duration: 1h 45m
completed: 2026-12-04
status: complete
---

# Phase 01 Plan 06: Toolchain, OpenAPI Contract & CI Summary

**The Phase 1 gate now runs end to end on JDK 17 — 11 pure-JVM tests prove the production JSON, networking, logging and data/ boundary contracts, and CI on the ready-for-review PR publishes a verified debug APK plus its lint and test reports**

## Performance

- **Duration:** 1h 45m
- **Started:** 2026-12-04T07:08:57Z
- **Completed:** 2026-12-04T08:54:00Z
- **Tasks:** 3
- **Files modified:** 4 (2 created, 2 modified)

## Accomplishments

- **Proved the Wave 3 app shell before widening the gate.** The Wave 3 commits (`c15d1ca..fb5f39f`) were pushed to the draft PR and CI run [47287053434](https://github.com/MNDL-27/teldrive-android/actions/runs/47287053434) completed **successfully** on the exact head `fb5f39fa01c2a02c3365c4034d9ff40f0c45ad1a`, with `OPENAPI_KOTLIN_COMPILED` present in the log. The narrow early workflow still caught app-shell compile issues, exactly as the plan required.
- **Added 11 pure-JVM tests that exercise the real production stack.** `DefaultAppContainerTest` builds the shipping `DefaultAppContainer()` — the real `Json`, the real OkHttp client and the real generated Retrofit interfaces — and proves eight contracts: unknown JSON keys are ignored, an unknown enum value falls back to its default, a null field is omitted on encode, `SystemApi.healthLive()` resolves to `/api/health/live` under a `/api/` base and sends `TeldriveAndroid/<version>`, `FilesApi.listFiles()` resolves to `/api/v1/files` and decodes one folder plus an opaque `nextCursor`, the client never replays a server cookie, and the interceptor redacts `Authorization`, `X-Api-Key`, `Cookie` and `Set-Cookie` in debug while logging **nothing** when `debug = false`.
- **Made the two security assertions non-vacuous.** The no-Cookie assertion is paired with a control test that drives the identical `Set-Cookie` through a cookie-storing `OkHttpClient` and proves the fixture really does replay; the architecture guard was validated with a temporary `FileEntry` import under `feature/setup` that made it fail with the offending path, and the temporary file was then removed. The guard itself fails closed — if `app/src` cannot be resolved, the test errors instead of passing.
- **Extended CI to the full Phase 1 gate with artifacts.** `.github/workflows/ci.yml` now triggers on `pull_request` to main, `push` to main and `workflow_dispatch`, keeps `contents: read`, the exact-head checkout, the JDK 17 / `platforms;android-37.1` / `build-tools;36.0.0` pins and the version-aware wrapper checksum validation, and runs `./gradlew :app:openApiGenerate :ktfmtCheckScripts :app:ktfmtCheck :app:verifyGeneratedOpenApiDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:verifyFossDependencies --no-daemon`. The debug APK uploads as `app-debug-apk` with `if-no-files-found: error`; the lint and JVM test reports upload as `build-reports` with `if: always()` so a red gate still ships its diagnostics.
- **Closed the phase on a green, ready-for-review PR.** Run [47298147778](https://github.com/MNDL-27/teldrive-android/actions/runs/47298147778) completed successfully on the exact tested head `ad36ee6c048bb9d338b887fe3b731823a1815dfd` with every step green — including `Run the full Phase 1 gate`, which prints `Teldrive OpenAPI spec verified: 2.0.14 (bdfcb3c…)` and `OPENAPI_KOTLIN_COMPILED`. Both artifacts are nonexpired and were verified by download: the APK is a valid `io.github.mndl27.teldrive.debug` package labelled **Teldrive Debug**, version `0.2.0-debug`, `targetSdkVersion 36`; the reports contain `0 errors, 5 warnings` from lint and both test classes. PR [#1](https://github.com/MNDL-27/teldrive-android/pull/1) was marked **ready for review** and left open for the device checkpoint and the user's merge approval.
- **Re-verified the branch after the metadata commits.** The task commits above are the last change to the application; this SUMMARY and the `STATE.md` / `ROADMAP.md` / `REQUIREMENTS.md` updates are metadata-only commits that follow them, exactly as Plans 01-01 through 01-05 recorded. They were pushed to the branch and put through the same full JDK 17 gate: branch head `6cc1f1117ae69ff02cb9f475c13bfe11d45c9940` completed CI run [47307098886](https://github.com/MNDL-27/teldrive-android/actions/runs/47307098886) successfully with both `app-debug-apk` and `build-reports` nonexpired, so the PR head, the green run and the published artifacts all describe the same tree.

## Task Commits

Each task was committed atomically:

1. **Task 1: Verify the Wave 3 app compile and add JVM contract and architecture tests** - `ec6d7e1` (test)
2. **Task 2: Extend the existing CI job to run the full debug gate and upload artifacts** - `b45343b` (ci)
3. **Task 3: Verify full CI and both artifacts for the current PR head, then mark the PR ready** - `ad36ee6` (chore)

**Plan metadata:** committed separately as `docs(01-06): complete toolchain, openapi contract & CI plan` — this SUMMARY, plus `STATE.md`, `ROADMAP.md` and `REQUIREMENTS.md`

_Note: Task 3's own tracked change is the `.gitignore` entry for the local Gradle Kotlin session directory; the push, the CI verification and the `gh pr ready` transition for that task are remote actions, not file changes._

## Files Created/Modified

- `app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt` - **New.** Eight pure-JVM tests over the production container: JSON configuration, the generated `SystemApi` and `FilesApi`, the production `User-Agent`, the two-request no-cookie behavior with a replayability control, and debug-only header redaction.
- `app/src/test/kotlin/io/github/mndl27/teldrive/architecture/ArchitectureImportGuardTest.kt` - **New.** Three fail-closed filesystem tests: source-root coverage of `MainActivity.kt`, `TeldriveApp.kt` and the `core/ui`, `feature` and `navigation` trees; the `data/`-only exemption for generated OpenAPI types; and the ban on `androidx.security.crypto` / `EncryptedSharedPreferences`.
- `.github/workflows/ci.yml` - **Extended.** Added `push` to main and `workflow_dispatch`; replaced the narrow `Verify generated Kotlin` step with `Run the full Phase 1 gate` (eight Gradle tasks); added the `app-debug-apk` and `build-reports` uploads.
- `.gitignore` - Added `.kotlin/` so the Kotlin DSL's local `sessions/*.salive` files cannot be committed.

## Decisions Made

- **Proved the app shell on the early workflow before touching it.** Task 1 required the Wave 3 head to pass the JDK 17 gate *before* the new tests and the widened CI exist. Pushing `fb5f39f` first and waiting for its green run meant an app-shell compile break would still have surfaced against the narrow gate rather than against the full one.
- **Paired the cookie assertion with a replayability control.** `CookieJar.NO_COOKIES` makes "the second request carries no Cookie" trivially true. A negative assertion that cannot fail proves nothing, so a companion test drives the same `Set-Cookie` through a cookie-storing client and asserts the cookie *is* replayed — the fixture is real, and the production client is what declines to replay it.
- **Read the contract from the compiled client, not from the YAML.** `FileEntry.size` is a wire name; the Kotlin property is `propertySize`. The generated sources under `app/build/generated/openapi` are what the app actually binds to, so they are the ground truth for every fixture in the test.
- **Kept the architecture guard a filesystem scan.** A compile-time check would need the Android SDK and would not report the offending path. The guard resolves `app/src` from the module or the repository root, errors out when the tree is missing, and scans `main`, `debug` and `release` for `.kt` and `.java` files — so a source root that silently disappears is a failure, not a skipped check.
- **Matched the `data/` exemption on the full path segment.** The plan allows exactly `io/github/mndl27/teldrive/data/`, so the guard matches that whole segment rather than a bare `data` substring, and the generated-type check still sees fully qualified references because it scans raw source text.
- **Kept the workflow single, read-only and free of release tooling.** No `action-gh-release`, no `contents: write`. The phase needed a verification gate and two artifacts, not a publishing path; the release tooling stays deferred to a later milestone.
- **Exercised the production `Json` rather than a local copy.** Building the fixture around `container.json` means the test pins the configuration the app ships. That is why the unknown-enum fallback and the null-omission are meaningful: they are properties of the production `Json`, not of a test-only builder.

## Deviations from Plan

- **The `.gitignore` entry for `.kotlin/` was added as a separate `chore` commit.** Task 3's `<files>` list is `.github/workflows/ci.yml`, and the plan's Task 3 action is entirely remote (push, CI verification, `gh pr ready`) with no file change of its own. The Kotlin DSL nevertheless writes `.kotlin/sessions/*.salive` into the repository root while compiling build scripts, which left a stray untracked directory in the tree. Adding one `.gitignore` line keeps the working tree clean and makes Task 3 an atomic commit like the other two; no other file scope changed.

## Issues Encountered

- **Retrofit 3 refuses to close a converted raw response.** The first draft of `DefaultAppContainerTest` called `response.raw().close()` after a successful body conversion, which fails with `IllegalStateException: Cannot read raw response body of a converted body` — Retrofit 3 consumes and closes the raw body itself once the converter has read it. The `close()` calls were removed from the three Retrofit-backed tests and kept only on the direct OkHttp calls, which genuinely need an explicit close. The class KDoc now records the rule so the next author does not reintroduce it.
- **`MockResponse` in mockwebserver3 5.5.1 is constructed with named arguments, not a builder.** The artifact on the test classpath is `com.squareup.okhttp3:mockwebserver3:5.5.1` (package `mockwebserver3`), and there is no `mockwebserver3-junit4` artifact on the classpath, so the tests use `MockWebServer()` directly and `takeRequest(timeout, unit)` with bounded waits instead of the JUnit 4 rule. The API surface was confirmed against the compiled jar before the tests were written.
- **`MockWebServer.takeRequest()` pops from a queue.** The cookie-replay control initially read only the first recorded request and asserted a `Cookie` header on it, which cannot hold — the jar is empty on the first request. The control now drains the first request, asserts it carries no cookie, and then asserts the *second* request carries the replayed one.
- **`jsonOmitsANullFieldWhenEncoding` used the enum's default value on both sides.** The original assertion paired `JsonFixtureMode.STANDARD` with a `contains("\"mode\"")` check, so the assertion could not distinguish "the field was written" from "the field was omitted and the default was coincidentally present". The test now encodes `JsonFixtureMode.ADVANCED`, so the presence check is meaningful.

## Known Stubs

None. The plan introduced no stub, placeholder or `TODO` in production or test code.

## User Setup Required

None - no external service configuration required.

The debug APK is ready for the device checkpoint:

```sh
gh run download 47298147778 --name app-debug-apk
adb install -r app-debug.apk
```

The APK is `io.github.mndl27.teldrive.debug`, label **Teldrive Debug**, version `0.2.0-debug`, `targetSdkVersion 36`. Expected on launch: the setup screen with title "Teldrive Debug", version "0.2.0-debug", target "Teldrive v2.0.14+" and the Phase 2 notice. Confirm edge-to-edge layout, system Back at Setup, and setup restoration after rotating the device.

## Next Phase Readiness

- **Phase 1 is complete and its two requirements are satisfied.** TOOL-01 (a JDK 17 pipeline that runs OpenAPI generation, formatting, lint, unit tests and a debug APK) and ARCH-01 (generated APIs and DTOs stay behind the `data/` boundary) are both proven by green CI on the exact PR head.
- **The data/ boundary is now mechanically enforced, not just documented.** `ArchitectureImportGuardTest` runs on every test execution, so a Phase 2-4 file that imports a generated type outside `data/` fails CI instead of review. The same guard keeps `EncryptedSharedPreferences` out, which is exactly the Phase 2 `ARCH-02` constraint the plan reserves for DataStore + Tink.
- **The networking seams Phase 2 needs are already proven.** The no-cookie behavior, the redirect policy bound to the base client and the `NetworkConfig` redaction list are covered by tests that will extend rather than restart as the credentialed client arrives.
- **One blocker remains, and it needs the user:** the on-device launch of the downloaded APK (D-32). The host has no Android SDK platform or device access, so the APK was verified as a package and by `aapt2 dump badging` but never installed. The user controls both that checkpoint and the merge of PR #1.

## Self-Check: PASSED

- **Created files exist:**
  - `app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt` — FOUND
  - `app/src/test/kotlin/io/github/mndl27/teldrive/architecture/ArchitectureImportGuardTest.kt` — FOUND
- **Modified files exist:**
  - `.github/workflows/ci.yml` — FOUND
  - `.gitignore` — FOUND
- **Commits exist (ancestors of HEAD):** `ec6d7e1`, `b45343b`, `ad36ee6` — all FOUND
- **Measured actuals:** `plan_head_before` `fb5f39fa01c2a02c3365c4034d9ff40f0c45ad1a`, `plan_head_after` `ad36ee6c048bb9d338b887fe3b731823a1815dfd`, `commits` 3 (measured with `git rev-list --count`)
- **Task verification gates:** `JVM_TESTS_WRITTEN_OK` (Task 1), `CI_WORKFLOW_OK` (Task 2), `REMOTE_CI_GREEN_PR_1 ad36ee6c048bb9d338b887fe3b731823a1815dfd https://github.com/MNDL-27/teldrive-android/actions/runs/47298147778` (Task 3) — all printed
- **Local test run:** `./gradlew :app:testDebugUnitTest` — BUILD SUCCESSFUL, 11 tests, 0 failures, 0 errors
- **Remote run:** CI 47298147778 on the task head `ad36ee6` — completed / success, every step green, both artifacts nonexpired; re-verified after the metadata commits by CI 47307098886 on branch head `6cc1f11` — completed / success, both artifacts nonexpired
- **PR state:** OPEN, base `main`, head `feat/phase-01-toolchain-openapi-ci` @ `ad36ee6c048bb9d338b887fe3b731823a1815dfd`, isDraft `false`

---
*Phase: 01-toolchain-openapi-contract-ci*
*Completed: 2026-12-04*
