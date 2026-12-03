---
phase: "01"
slug: "toolchain-openapi-contract-ci"
status: planned
nyquist_compliant: true
wave_0_complete: false
created: "2026-12-03"
---

# Phase 1 — Validation Strategy

Run local source and provenance checks after each task. GitHub Actions supplies JDK 17 and Android SDK 37.1 for the Android build. The command in each plan defines its failing condition.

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
| 01-01-01 | TOOL-01 | Version-matched wrapper scripts and digests, flags, and repository policy | Pending |
| 01-01-02 | TOOL-01 | Catalog aliases and pins, and root ktfmt application | Pending |
| 01-02-01 | TOOL-01, ARCH-01 | Exact Teldrive version, commit, source URL, and YAML digest | Pending |
| 01-02-02 | TOOL-01 | Debug label resource and README toolchain, endpoint and command references | Pending |
| 01-03-01 | TOOL-01, ARCH-01 | Gradle and manifest configuration, generation integrity and output wiring | Pending |
| 01-03-02 | ARCH-01 | Seven prototype sources removed | Pending |
| 01-03-03 | TOOL-01 | PR-only compile workflow, read-only token permissions and wrapper checks | Pending |
| 01-03-04 | TOOL-01, ARCH-01 | Exact draft PR head has a green compile job and emitted generated class files | Pending |
| 01-04-01 | ARCH-01 | Dispatcher, base client defaults, and container interface | Pending |
| 01-04-02 | TOOL-01, ARCH-01 | Application initialization and debug policy, followed by Wave 3 CI | Pending |
| 01-05-01 | TOOL-01 | Theme structure, followed by Wave 3 CI | Pending |
| 01-05-02 | TOOL-01, ARCH-01 | Navigation structure and import boundary | Pending |
| 01-05-03 | TOOL-01, ARCH-01 | Debug setup title and thin Activity, followed by Wave 3 CI | Pending |
| 01-06-01 | TOOL-01, ARCH-01 | Wave 3 exact-head compile, JVM contract tests and generated-code isolation | Pending |
| 01-06-02 | TOOL-01 | Final workflow and artifact policies | Pending |
| 01-06-03 | TOOL-01, ARCH-01 | Exact PR head, run status, and both artifacts via the Actions API | Pending |

## Wave 0 Requirements

- [ ] Initial CI workflow and compiled generated-class check in Plan 01-03.
- [ ] Pure-JVM container tests in Plan 01-06 covering Json, generated Retrofit DTO decoding, User-Agent, two-request cookie behavior, and debug redaction.
- [ ] Source guard in Plan 01-06 covering all handwritten production Kotlin and Java outside `data/` and deprecated crypto in the app source tree.

## Device Verification

Download `app-debug-apk` using the verified run ID, install the APK, and open Teldrive Debug. Confirm the setup screen shows `Teldrive Debug`, `0.2.0-debug`, the Teldrive 2.0.14+ target, and the Phase 2 notice. Check edge-to-edge layout, rotation restoration, and system Back at the root. This is the manual device checkpoint for TOOL-01. Merge approval remains with the user.
