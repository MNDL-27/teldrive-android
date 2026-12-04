---
gsd_state_version: "1.0"
milestone: v0.2.0
milestone_name: MVP-0 Vertical Slice
current_phase: 01
current_phase_name: Toolchain, OpenAPI Contract & CI
status: executing
stopped_at: Completed 01-05-PLAN.md
last_updated: "2026-12-04T06:36:31.309Z"
last_activity: 2026-12-04
last_activity_desc: Phase 01 execution started
state_head: 66fdbb30c110447884c0f0f4f0ef2c807a9dd946
progress:
  total_phases: 4
  completed_phases: 0
  total_plans: 6
  completed_plans: 5
  percent: 0
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-12-02)

**Core value:** Secure, reliable, self-hosted Teldrive access from Android — set up once, browse and download anywhere.
**Current focus:** Phase 01 — Toolchain, OpenAPI Contract & CI

## Current Position

Phase: 01 (Toolchain, OpenAPI Contract & CI) — EXECUTING
Plan: 6 of 6
Total Plans in Phase: 6
Status: Ready to execute
Last activity: 2026-12-04 — Phase 01 execution started

Progress: [░░░░░░░░░░] 0%

## Performance Metrics

**Velocity:**
- Total plans completed: 0
- Average duration: —
- Total execution time: 0 hours

**By Phase:**

| Phase | Plans | Total | Avg/Plan |
|-------|-------|-------|----------|
| - | - | - | - |
**Per-Plan Metrics:**

| Plan | Duration | Tasks | Files |
|------|----------|-------|-------|
| Phase 01 P01 | 27 min | 2 tasks | 6 files |
| Phase 01 P02 | 10 min | 2 tasks | 4 files |
| Phase 01 P03 | 1h 17m | 4 tasks | 13 files |
| Phase 01 P04 | 48 min | 2 tasks | 5 files |
| Phase 01 P05 | 83 min | 3 tasks | 7 files |

## Accumulated Context

### Decisions

- **v0.2.0:** Target Teldrive v2.0.14+ only; greenfield rewrite with `profileId="default"` from Day 1.
- **v0.2.0:** Defer multi-profile, LAN/remote failover, TOFU, proxy headers, and background uploads to later milestones.
- **v0.2.0:** Verify the dependency matrix against official release sources before writing build files.
- [Phase 01]: Kept the SHA-256-pinned official Gradle 9.9.1 `gradlew` byte-for-byte; the 9.9.1 script bootstraps via `-jar` and the main class comes from the pinned JAR manifest (Main-Class: org.gradle.wrapper.GradleWrapperMain), so the plan's stale `contains: GradleWrapperMain` artifact literal was not satisfied by editing the script. — Editing the script would break the SHA-256 provenance pin that the task's own verify gate and the Wave 2 CI wrapper check enforce, and that F-Droid relies on.
- [Phase 01]: Set `git.allow_default_branch_commits: true` in `.planning/config.json` so the executor's mandatory pre-commit guard matches the project's declared `git.branching_strategy: "none"`. — Without the framework's documented override the protected-branch guard aborts every commit, while the orchestrator's handle_branching step explicitly continues on `main` for the `none` strategy.
- [Phase 01]: No D-10 fallback pin was required: all 19 version pins and all 30 library / 5 plugin coordinates resolved live against Google Maven, Maven Central and the Gradle Plugin Portal on 2026-12-04 (45/45 HTTP 200). — D-10 requires the closest compatible stable release only when a primary pin fails publication or compatibility verification; every primary pin published, so the catalog keeps one canonical version per artifact.
- [Phase 01]: Resolved the AGP `com.android.application` plugin marker on Google Maven rather than the Gradle Plugin Portal. — AGP is published to Google Maven only, which is exactly why `pluginManagement` must keep `google()`; the existing `settings.gradle.kts` already did, so no repository change was needed.
- [Phase 01]: Kept api/teldrive.openapi.yaml byte-exact against upstream commit a7c3e59f979e20a1d01bb3be77f5a7e96a9b7dc7 (SHA-256 bdfcb3c…, 232,736 bytes) and absorbed the OpenAPI Generator 7.28.0 info.summary rejection in build configuration instead of patching the document
- [Phase 01]: Recorded the D-15 manual-adapter boundaries (202-vs-200 QR poll branching, non-streaming download method) as # comments inside api/TELDRIVE_VERSION so Phases 2-4 have an in-repo, git-versioned contract audit next to the spec it describes
- [Phase 01]: Excluded the public-share API from MVP-0 generation because the pinned template emits invalid Kotlin signatures for its four cookie parameters
- [Phase 01]: Documented the final Phase 1 CI verification command verbatim in README.md, including --no-daemon, so Plan 01-06 can diff the documented command against the workflow
- [Phase 01]: Added the debug launcher label as a buildType resource overlay (app/src/debug/res/values/strings.xml) instead of a Gradle string substitution, so the release label stays "Teldrive" without a build-script dependency
- [Phase 01]: Locked the permanent application identity to io.github.mndl27.teldrive with applicationIdSuffix .debug and versionNameSuffix -debug (D-01..D-06), and disabled dependenciesInfo in both the APK and the bundle so F-Droid/Obtainium builds stay reproducible
- [Phase 01]: Set both validateSpec.set(false) and skipValidateSpec.set(true) (plus strictSpec.set(false)) for the D-17 exception: OpenAPI Generator 7.28.0 applies setValidateSpec(!skipValidateSpec) after setValidateSpec(validateSpec) and the extension defaults skipValidateSpec to false, so validateSpec alone is silently overridden
- [Phase 01]: Registered the generated source tree with the AGP 9 Variant API (variant.sources.kotlin?.addGeneratedSourceDirectory(openApiTask, GenerateTask::outputDir)) instead of the sourceSet fallback — verified working: 406 generated class files compiled into the debug variant, so the plan's nested-directory fallback was not needed
- [Phase 01]: Proved generated Kotlin compiles with a classloader-safe generic inspection of compileDebugKotlin's output directories instead of typed Kotlin Gradle Plugin access, so the gate does not depend on KGP internal class names
- [Phase 01]: Replaced the legacy release workflow (softprops/action-gh-release, contents: write) with a read-only pull_request gate; the release tooling is deferred to Plan 01-06 so the Phase 1 gate stays least-privilege
- [Phase 01]: Verified the Gradle wrapper supply chain in CI for both the 9.9.1 primary pin and the coordinated D-08 9.8.1 fallback (distribution URL, ZIP SHA-256 and wrapper JAR SHA-256), failing closed on an unknown URL or any mismatch
- [Phase 01]: Committed the ktfmt fixes to the root build.gradle.kts and settings.gradle.kts alongside the CI workflow in the Task 3 commit, because the new workflow's :ktfmtCheckScripts gate would otherwise fail on the pre-existing unformatted root scripts
- [Phase 01]: Kept DefaultAppContainer context-free with an internal constructor (no unused Android Context), so the JVM tests construct the exact production configuration that ships (L134@add5410)
- [Phase 01]: Made the HttpLoggingInterceptor.Logger a constructor parameter instead of hard-coding the default logger, so Plan 01-06 can capture synthetic Authorization, X-Api-Key, Cookie and Set-Cookie values through the production client (L49@add5410)
- [Phase 01]: Bound the base OkHttpClient to an unauthenticated redirect policy (followRedirects/followSslRedirects true) and recorded in NetworkConfig KDoc that Phase 2 must derive a separate credentialed client with followRedirects(false)/followSslRedirects(false), because OkHttp strips Authorization but retains X-Api-Key across an origin change (L49@add5410)
- [Phase 01]: Deferred the OkHttpClient construction behind a lazy delegate so TeldriveApp.onCreate() does not initialize TLS providers or open a connection at launch
- [Phase 01]: Normalized the Retrofit base URL through okhttp3.HttpUrl: the query and fragment are rejected and a missing trailing slash is added with newBuilder().addPathSegment("").build(), so both https://host and https://host/api forms are accepted (D-22)
- [Phase 01]: Encoded the D-15 Teldrive 2.0.14 contract in NetworkConfig KDoc — /health/live + /health/ready with HealthStatus.version, the /v1/auth/telegram/qr/start and /v1/auth/telegram/qr/poll pair with its 202-pending / 200-token branching, and the /v1/files/{fileId}/content/{fileName} streaming boundary — so the manual adapters keep a git-versioned contract reference next to the constants
- [Phase 01]: Instantiated the generated Retrofit interfaces directly through Retrofit.create and deliberately did not use the generator's ApiClient auth wrappers, which stay excluded by Plan 01-03 (D-18)
- [Phase 01]: Kept AppRoute a @Serializable sealed interface NavKey, because the closed hierarchy is exactly what makes the platform's reflective rememberNavBackStack restoration safe
- [Phase 01]: Used the active generic NavDisplay overload and left onBack and sceneStrategies at their defaults, because navigation3-ui 1.2.2 hides the older single-sceneStrategy parameter at DeprecationLevel.HIDDEN
- [Phase 01]: Registered AppRoute.Login and AppRoute.Files as unreachable placeholder entries that render the setup shell instead of adding a NotImplemented branch, so the route contract is fixed now without shipping a dead screen
- [Phase 01]: Disabled Dynamic Color in the preview via TeldriveTheme(dynamicColor = false) so the @PreviewLightDark pair always shows the app's own cloud-blue/teal fallback palette instead of the IDE wallpaper scheme
- [Phase 01]: Left the platform @style/Theme.Teldrive untouched and let enableEdgeToEdge() plus MaterialTheme own the rendered system bars, so the pre-Compose launch window keeps working unchanged
- [Phase 01]: Kept ServerSetupScreen free of Context and SharedPreferences, so the server URL that Phase 2 persists never has to unwind back through the navigation layer

### Pending Todos

None yet.

### Blockers/Concerns

- **Android build:** Verify the pinned toolchain and generated classes on the Wave 2 draft PR. Wave 4 verifies full CI and the debug artifact.
- **Backend contract:** Confirm the local Teldrive instance runs v2.0.14+ and vendor its OpenAPI spec before building auth/file flows.
- **Download fallback:** Decide whether to support API 26–28 downloads or raise `minSdk`; the plan currently targets `minSdk 26`.

## Deferred Items

Items acknowledged and deferred at milestone close, most recent first:

| Category | Item | Status | Deferred At | Milestone |
|----------|------|--------|-------------|-----------|
| *(none)* | | | | |

## Session Continuity

Last session: 2026-12-04T06:35:28.325Z
Stopped at: Completed 01-05-PLAN.md
Resume file: None
