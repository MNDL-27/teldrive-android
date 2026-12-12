---
gsd_state_version: "1.0"
milestone: v0.2.0
milestone_name: MVP-0 Vertical Slice
current_phase: "04"
current_phase_name: Folder Browsing, Downloads & E2E
status: completed
stopped_at: Phase 4 closed by maintainer decision; legacy device E2E passed, remaining device checks deferred to GitHub issues
last_updated: "2026-12-11T20:01:32Z"
last_activity: 2026-12-12
last_activity_desc: Phase 4 closed. Legacy 1.8.3 browse/download E2E passed on device (0.2.0.70-debug); Modern/API 26–28/layout device checks deferred (no modern server available).
state_head: 163c4e38ecbcc0b4bb4c99d4f5052e283debed09
progress:
  total_phases: 5
  completed_phases: 0
  total_plans: 16
  completed_plans: 16
  percent: 0
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-12-02)

**Core value:** Secure, reliable, self-hosted Teldrive access from Android — set up once, browse and download anywhere.
**Current focus:** Milestone v0.2.0 complete — browsing/downloads shipped and device-verified on 1.8.3 (0.2.0.70-debug); remaining device checks deferred to GitHub issues

## Current Position

Phase: 04 (Folder Browsing, Downloads & E2E)
Plan: 4 of 4
Total Plans in Phase: 4
Status: Completed (with deferred device UAT)
Last activity: 2026-12-12 — Phase 4 closed by maintainer decision
Last Activity Description: All 4 Phase 4 plans executed; 123 JVM tests green. Legacy 1.8.3 device E2E passed (0.2.0.70-debug); Modern/API 26–28/layout checks deferred — no modern server available.

Progress: [██████████] 4/4 Phase 4 plans executed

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
| Phase 01 P06 | 1h 45m | 3 tasks | 4 files |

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
- [Phase 01]: Proved the Wave 3 app shell on the early workflow before widening it — the Wave 3 head fb5f39f was pushed and its CI run 47287053434 was confirmed green with OPENAPI_KOTLIN_COMPILED before any test or workflow change landed, so an app-shell compile break would still have been caught by the narrow gate
- [Phase 01]: Asserted the cookie behavior against a replayable fixture — the no-Cookie assertion alone could pass vacuously, so a companion test drives the identical Set-Cookie through a cookie-storing OkHttpClient and proves the fixture really does replay
- [Phase 01]: Used the generated DTO property names from app/build/generated/openapi rather than re-deriving them from the YAML — the compiled client is the contract the app actually talks to, and FileEntry.size maps to the Kotlin property propertySize
- [Phase 01]: Kept the architecture guard a filesystem scan instead of a compile-time check — it must cover .kt and .java in main, debug and release without the Android SDK, and it must report the offending source path rather than only failing the build
- [Phase 01]: Exempted only io/github/mndl27/teldrive/data/ from the generated-type check — the plan allows exactly that package path, and the guard matches the full path segment so a sibling directory cannot slip through
- [Phase 01]: Kept the CI job single and least-privilege — the workflow stayed read-only (contents: read), added no release action, and only gained triggers and artifact uploads
- [Phase 01]: Added .kotlin/ to .gitignore — the Kotlin DSL writes .kotlin/sessions/*.salive while compiling build scripts, and that local-only artifact must never reach the repository
- [Phase 02.1]: Target Teldrive 1.8.3 and 2.0.14+ in the same app, superseding the original v2-only scope. — The user needs the existing 1.8.3 server. Setup records the API family so sign-in and file operations can use the appropriate contract.
- [Phase 03]: Closed the phase by maintainer decision on 2026-12-12 with remaining device UAT deferred to GitHub issues instead of blocked on exhaustive on-device checks. — Same-device phone-code sign-in against live Teldrive 1.8.3 passed on device (0.2.0.34-debug) after adding phone-code auth for both families and a foreground keep-alive service for background app-switch survival. Modern-server, link-fallback, layout/lifecycle, and the remainder of UAT test 1 were not run on device and are recorded as deferred, not passed.
- [Phase 04]: Closed the phase by maintainer decision on 2026-12-12 with remaining device UAT deferred to GitHub issues. — Dual-family browsing/downloads shipped (123 JVM tests green); legacy 1.8.3 device E2E passed (root/nested browse, action-sheet download/open/share, verify session) on `0.2.0.70-debug`. Modern-server E2E deferred (no modern server available), API 26–28 fallback deferred (no legacy device; compile/lint/unit-verified only), and layout/lifecycle checks deferred — all recorded as deferred, not passed, in `04-UAT.md`.

### Pending Todos

None yet.

### Blockers/Concerns

- **Android build:** Resolved in Plan 01-06 — CI run 47298147778 is green on the exact PR head `ad36ee6` with the full JDK 17 gate, and the `app-debug-apk` / `build-reports` artifacts are attached to it. The remaining checkpoint is the on-device launch (D-32): the host has no Android SDK platform or device, so the user installs the APK and confirms the setup screen.
- **Download fallback:** Decide whether to support API 26–28 downloads or raise `minSdk`; the plan currently targets `minSdk 26`.
- Phase 02.1 legacy 1.8.3 setup UAT passed on device. Phase 02 modern setup UAT still needs a Teldrive 2.0.14+ instance.
- **Phase 03 deferred device UAT:** Remainder of UAT test 1, test 2 (2.0.14+ sign-in), test 3 (Telegram-less link fallback), and test 4 (layout/lifecycle) were deferred by maintainer decision at phase close (2026-12-12). Track any problems as GitHub issues; see `.planning/phases/03-authentication-flow/03-UAT.md`.
- **Phase 04 deferred device UAT:** Test 1 (2.0.14+ E2E — no modern server available), test 3 (API 26–28 fallback — no legacy device available), and test 4 (layout/lifecycle pass) were deferred by maintainer decision at phase close (2026-12-12). Track any problems as GitHub issues; see `.planning/phases/04-folder-browsing-downloads-e2e/04-UAT.md`.

### Roadmap Evolution

- Phase 02.1 inserted after Phase 2: Teldrive 1.8.3 Setup Compatibility (URGENT)

## Deferred Items

Items acknowledged and deferred at milestone close, most recent first:

| Category | Item | Status | Deferred At | Milestone |
|----------|------|--------|-------------|-----------|
| *(none)* | | | | |

## Session Continuity

Last session: 2026-12-11T20:01:32Z
Stopped at: Phase 4 closed by maintainer decision (legacy device E2E passed; remaining device checks deferred); milestone v0.2.0 complete
Resume file: .planning/phases/04-folder-browsing-downloads-e2e/04-UAT.md
