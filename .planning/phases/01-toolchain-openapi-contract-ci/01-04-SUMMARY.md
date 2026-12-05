---
phase: 01-toolchain-openapi-contract-ci
plan: 04
subsystem: infra
tags: [android, dependency-injection, okhttp, retrofit, kotlinx-serialization, coroutines, strictmode, appcontainer, network-config]

# Dependency graph
requires:
  - phase: 01-01
    provides: "Gradle 9.9.1 wrapper with SHA-256-pinned distribution checksum, verified MVP-0 dependency catalog and AGP 9.5.3 root build"
  - phase: 01-02
    provides: "Byte-exact upstream Teldrive 2.0.14 OpenAPI 3.0.0 specification with machine-parseable provenance and the D-17 generator exception"
  - phase: 01-03
    provides: "Permanent app identity io.github.mndl27.teldrive with BuildConfig enabled, the compiled data.remote.generated Retrofit client, and the manifest registration of .TeldriveApp"
provides:
  - "DispatcherProvider / DefaultDispatcherProvider — io, default and main dispatchers resolved through getters so startup initializes no dispatcher"
  - "NetworkConfig — placeholder base URL, 15s connect / 30s read / 30s write timeouts, redacted header set, TeldriveAndroid user agent, and the in-repo D-15 / D-22 contract notes"
  - "AppContainer — manual DI root interface (json, baseOkHttpClient, dispatchers, createRetrofit, createApi) plus the reified createApi<T> extension"
  - "DefaultAppContainer — context-free production container owning the shared Json, the lazy base OkHttpClient and the Retrofit factory with a capturable debug logger"
  - "TeldriveApp — Application root that creates exactly one AppContainer in onCreate and enables debug-only StrictMode ThreadPolicy and leaked-closable VmPolicy"
affects: [01-05, 01-06, app-architecture, data-boundary, manual-di, network-layer, security-review, phase-2-auth]

# Actuals (#2632) — pairs with the plan's `estimate` to calibrate future estimates.
# Same estimateTokens scale (chars/4 over the realized diff), never a harness token count.
actuals:
  tokens: 4001
  tasks: 2
  commits: 2
plan_head_before: c15d1ca029be7871be253f1bfb051890e5a07396
plan_head_after: 445687703a50b46ae182eb0645b8875ed084e44e
plan_merge_ref: feat/phase-01-toolchain-openapi-ci
plan_merge_commit: 0e376f8bd56c54288c8d9f4531cdd214ccee7cb9

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Manual DI root: a plain Application-owned AppContainer interface consumed through constructor injection instead of a CompositionLocal (D-21)"
    - "Context-free container: one DefaultAppContainer constructor serves both the Android app and pure-JVM unit tests, so the tested configuration is the shipped configuration"
    - "Lazy HTTP client construction: the OkHttpClient is built by a lazy delegate so application launch initializes neither TLS providers nor a connection"
    - "Seam-for-seam logging: the HttpLoggingInterceptor.Logger is a constructor parameter, letting Plan 01-06 capture and assert header redaction against the production client"
    - "Contract notes as executable documentation: the D-15 manual-adapter boundaries and the D-22 credential redirect policy live in NetworkConfig KDoc next to the constants that implement them"

key-files:
  created:
    - app/src/main/kotlin/io/github/mndl27/teldrive/core/dispatchers/DispatcherProvider.kt
    - app/src/main/kotlin/io/github/mndl27/teldrive/core/network/NetworkConfig.kt
    - app/src/main/kotlin/io/github/mndl27/teldrive/di/AppContainer.kt
    - app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt
    - app/src/main/kotlin/io/github/mndl27/teldrive/TeldriveApp.kt
  modified: []

key-decisions:
  - "Kept DefaultAppContainer context-free with an internal constructor (no unused Android Context), so the JVM tests construct the exact production configuration that ships (L134@add5410)"
  - "Made the HttpLoggingInterceptor.Logger a constructor parameter instead of hard-coding the default logger, so Plan 01-06 can capture synthetic Authorization, X-Api-Key, Cookie and Set-Cookie values through the production client (L49@add5410)"
  - "Bound the base OkHttpClient to an unauthenticated redirect policy (followRedirects/followSslRedirects true) and recorded in NetworkConfig KDoc that Phase 2 must derive a separate credentialed client with followRedirects(false)/followSslRedirects(false), because OkHttp strips Authorization but retains X-Api-Key across an origin change (L49@add5410)"
  - "Deferred the OkHttpClient construction behind a lazy delegate so TeldriveApp.onCreate() does not initialize TLS providers or open a connection at launch"
  - "Normalized the Retrofit base URL through okhttp3.HttpUrl: the query and fragment are rejected and a missing trailing slash is added with newBuilder().addPathSegment(\"\").build(), so both https://host and https://host/api forms are accepted (D-22)"
  - "Encoded the D-15 Teldrive 2.0.14 contract in NetworkConfig KDoc — /health/live + /health/ready with HealthStatus.version, the /v1/auth/telegram/qr/start and /v1/auth/telegram/qr/poll pair with its 202-pending / 200-token branching, and the /v1/files/{fileId}/content/{fileName} streaming boundary — so the manual adapters keep a git-versioned contract reference next to the constants"
  - "Instantiated the generated Retrofit interfaces directly through Retrofit.create and deliberately did not use the generator's ApiClient auth wrappers, which stay excluded by Plan 01-03 (D-18)"

patterns-established:
  - "AppContainer owns the shared Json and the shared base OkHttpClient; repositories and ViewModels receive them through the container instead of building their own (D-21)"
  - "DispatcherProvider is the only place the app touches Dispatchers.IO/Default/Main, so unit tests substitute deterministic dispatchers without mutating global coroutine state"
  - "NetworkConfig is the single source of truth for base URL, timeouts, the user agent and the redacted header set; no other file hard-codes those values"
  - "Debug-only diagnostics are configured through BuildConfig.DEBUG at the construction site, and the strictest safe diagnostic level (Level.HEADERS) is used instead of Level.BODY"

requirements-completed: [TOOL-01, ARCH-01]

# Coverage metadata (#1602) — one entry per shipped deliverable.
coverage:
  - id: D1
    description: "DispatcherProvider.kt defines the DispatcherProvider interface (io/default/main) and DefaultDispatcherProvider, whose getters resolve Dispatchers.IO, Dispatchers.Default and Dispatchers.Main lazily so constructing the provider initializes no dispatcher"
    requirement: ARCH-01
    verification:
      - kind: other
        ref: "python3 Task 1 <automated> gate -> CORE_AND_APPCONTAINER_OK"
        status: pass
    human_judgment: false
  - id: D2
    description: "NetworkConfig.kt defines PLACEHOLDER_BASE_URL (https://placeholder.invalid/), the 15s/30s/30s connect/read/write timeouts, REDACTED_HEADERS (Authorization, X-Api-Key, Cookie, Set-Cookie), userAgent(versionName), plus the D-15 Teldrive 2.0.14 manual-adapter contract notes and the D-22 credential redirect policy"
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "python3 Task 1 <automated> gate -> CORE_AND_APPCONTAINER_OK"
        status: pass
    human_judgment: false
  - id: D3
    description: "AppContainer.kt defines the manual DI root interface with json, baseOkHttpClient, dispatchers, createRetrofit(baseUrl) and createApi(serviceClass, baseUrl), plus the reified inline AppContainer.createApi<T> extension"
    requirement: ARCH-01
    verification:
      - kind: other
        ref: "python3 Task 1 <automated> gate -> CORE_AND_APPCONTAINER_OK"
        status: pass
    human_judgment: false
  - id: D4
    description: "DefaultAppContainer implements AppContainer with an internal, context-free constructor that takes a DispatcherProvider, a debug flag defaulting to BuildConfig.DEBUG and a capturable HttpLoggingInterceptor.Logger; it owns the shared Json (ignoreUnknownKeys, explicitNulls=false, coerceInputValues), the lazy base OkHttpClient (CookieJar.NO_COOKIES, redirects on, 15s/30s timeouts, TeldriveAndroid User-Agent, debug-only Level.HEADERS logging with the redacted header set) and the Retrofit factory that wires Json.asConverterFactory(\"application/json\")"
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "python3 Task 2 <automated> gate -> CONTAINER_AND_APP_OK"
        status: pass
      - kind: integration
        ref: "./gradlew :app:compileDebugKotlin --no-daemon -> BUILD SUCCESSFUL (all 5 new sources plus the generated client compile)"
        status: pass
    human_judgment: false
  - id: D5
    description: "The Retrofit factory parses the server base with HttpUrl, rejects a query string or fragment, appends the missing trailing slash, and instantiates the generated API interfaces directly through Retrofit.create without the generated ApiClient wrappers"
    requirement: ARCH-01
    verification:
      - kind: other
        ref: "python3 Task 2 <automated> gate -> CONTAINER_AND_APP_OK"
        status: pass
      - kind: integration
        ref: "./gradlew :app:compileDebugKotlin --no-daemon -> BUILD SUCCESSFUL"
        status: pass
    human_judgment: false
  - id: D6
    description: "TeldriveApp extends Application, exposes `lateinit var container: AppContainer` with a private setter, assigns `container = DefaultAppContainer()` exactly once at the end of onCreate, and enables the debug-only StrictMode ThreadPolicy (detectAll + penaltyLog) and VmPolicy (detectLeakedClosableObjects + penaltyLog)"
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "python3 Task 2 <automated> gate -> CONTAINER_AND_APP_OK"
        status: pass
      - kind: integration
        ref: "./gradlew :app:compileDebugKotlin --no-daemon -> BUILD SUCCESSFUL"
        status: pass
    human_judgment: false
  - id: D7
    description: "All five new sources are formatted in the 4-space kotlinLangStyle() canonical form and the app module still compiles with the generated OpenAPI client"
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "./gradlew :app:ktfmtCheck :ktfmtCheckScripts --no-daemon -> BUILD SUCCESSFUL"
        status: pass
    human_judgment: false
  - id: D8
    description: "The handwritten core/ and di/ layers stay free of feature/ and navigation/ dependencies and reference no generated DTO types, keeping the data/ boundary intact (ARCH-01)"
    requirement: ARCH-01
    verification:
      - kind: other
        ref: "python3 boundary gate -> BOUNDARY_OK / ARCH01_OK"
        status: pass
    human_judgment: false

# Metrics
duration: 48 min
completed: 2026-12-04
status: complete
---

# Phase 01 Plan 04: Manual DI Root, Network Defaults & Application Lifecycle Summary

**The app now has its manual dependency-injection root: one Application-owned `AppContainer` exposing a shared `Json`, a lazily built unauthenticated `OkHttpClient` with redacted debug logging, a `DispatcherProvider`, and a Retrofit factory — with the Teldrive 2.0.14 contract and the credential redirect policy recorded next to the constants that enforce them**

## Performance

- **Duration:** 48 min
- **Started:** 2026-12-04T03:27:53Z
- **Completed:** 2026-12-04T04:15:50Z
- **Tasks:** 2
- **Files modified:** 5 (5 created)

## Accomplishments

- **Established the DI contract Phases 2-4 inherit.** `AppContainer` (`app/src/main/kotlin/io/github/mndl27/teldrive/di/AppContainer.kt`) is the manual DI root locked by `D-21`: it exposes the shared `Json`, the shared base `OkHttpClient`, the `DispatcherProvider`, `createRetrofit(baseUrl)` and `createApi(serviceClass, baseUrl)`, with a reified `inline fun <reified T> AppContainer.createApi(baseUrl)` extension so call sites read `container.createApi<SystemApi>()`. `DispatcherProvider` (`app/src/main/kotlin/io/github/mndl27/teldrive/core/dispatchers/DispatcherProvider.kt`) exposes `io`, `default` and `main`, and `DefaultDispatcherProvider` resolves each through a getter, so building the provider at startup initializes no dispatcher and no Android main looper.
- **Locked the HTTP defaults in one place.** `NetworkConfig` (`app/src/main/kotlin/io/github/mndl27/teldrive/core/network/NetworkConfig.kt`) owns `PLACEHOLDER_BASE_URL = "https://placeholder.invalid/"` (an RFC 2606 reserved TLD that can never resolve), the `15L`/`30L`/`30L` connect/read/write timeouts, `REDACTED_HEADERS = setOf("Authorization", "X-Api-Key", "Cookie", "Set-Cookie")` and `userAgent(versionName) = "TeldriveAndroid/$versionName"`.
- **Recorded the D-15 contract and the D-22 redirect policy as executable documentation.** The `NetworkConfig` KDoc pins the audited Teldrive `2.0.14` surface: health probing on `GET /health/live` and `GET /health/ready` with `HealthStatus.version` on liveness (the `v1.8.3` `GET /api/version` endpoint does not exist in `2.0.14`); the REST QR pair `POST /v1/auth/telegram/qr/start` and `POST /v1/auth/telegram/qr/poll` with the poll answering HTTP `202` while pending and HTTP `200` with the token pair once it succeeds; and the streaming boundary `GET /v1/files/{fileId}/content/{fileName}`. `ApiResult` wrappers and the endpoint adapters stay in their planned later phases. The same KDoc fixes the redirect contract that the review raised at `L49@add5410`: Phase 1's base client carries unauthenticated traffic and follows redirects, and before Phase 2 attaches an API key or a bearer token the authenticated client must be derived separately with `followRedirects(false)` and `followSslRedirects(false)`, reissuing a required redirect only when the location's scheme, host and port match the credential's configured origin — because OkHttp strips `Authorization` on an origin change but retains `X-Api-Key`, so the API key needs its own guard.
- **Built a context-free production container that the JVM tests can construct identically.** `DefaultAppContainer` (`app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt`) uses `internal constructor(override val dispatchers: DispatcherProvider = DefaultDispatcherProvider(), debug: Boolean = BuildConfig.DEBUG, logger: HttpLoggingInterceptor.Logger = HttpLoggingInterceptor.Logger.DEFAULT)` and implements `AppContainer`. The shared `Json` is configured with `ignoreUnknownKeys = true`, `explicitNulls = false` and `coerceInputValues = true`; the base client is created by a lazy delegate with `CookieJar.NO_COOKIES`, `followRedirects(true)`, `followSslRedirects(true)`, the shared timeouts and a `User-Agent` interceptor, so application launch initializes neither TLS providers nor a connection. Inside `if (debug)` the client adds `HttpLoggingInterceptor(logger)` at `Level.HEADERS` and calls `redactHeader` for every name in `REDACTED_HEADERS`; the injectable logger is the seam Plan `01-06` uses to capture synthetic credential headers through the production client.
- **Made the Retrofit factory accept every valid server base.** `createRetrofit` parses the base with `HttpUrl.Companion.toHttpUrl`, rejects a query string or a fragment, appends the missing trailing slash with `newBuilder().addPathSegment("").build()`, and wires `baseOkHttpClient` plus `json.asConverterFactory("application/json".toMediaType())`. `createApi` instantiates the generated interfaces directly through `Retrofit.create`, deliberately bypassing the generator's `ApiClient` auth wrappers that Plan `01-03` excluded.
- **Gave the application a real lifecycle.** `TeldriveApp` (`app/src/main/kotlin/io/github/mndl27/teldrive/TeldriveApp.kt`) exposes `lateinit var container: AppContainer` with a private setter, calls `super.onCreate()`, installs the debug-only `StrictMode` policies (`ThreadPolicy.detectAll().penaltyLog()` and `VmPolicy.detectLeakedClosableObjects().penaltyLog()`) and assigns `container = DefaultAppContainer()` at the end of `onCreate()`, so the production container exists before the launch activity starts.

## Task Commits

Each task was committed atomically:

1. **Task 1: Create DispatcherProvider, NetworkConfig, and AppContainer interface** - `60b44a3` (feat)
2. **Task 2: Implement DefaultAppContainer and TeldriveApp with debug StrictMode** - `4456877` (feat)

**Plan metadata:** committed separately as `docs(01-04): complete manual DI root, network defaults and application lifecycle plan` — this SUMMARY, plus `STATE.md`, `ROADMAP.md` and `REQUIREMENTS.md`

## Files Created/Modified

- `app/src/main/kotlin/io/github/mndl27/teldrive/core/dispatchers/DispatcherProvider.kt` - **New.** The `DispatcherProvider` interface (`io`, `default`, `main`) and `DefaultDispatcherProvider`, whose getters resolve the standard dispatchers lazily.
- `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/NetworkConfig.kt` - **New.** The `NetworkConfig` object: placeholder base URL, connect/read/write timeouts, redacted header set, user-agent builder, and the D-15 contract plus D-22 redirect-policy KDoc.
- `app/src/main/kotlin/io/github/mndl27/teldrive/di/AppContainer.kt` - **New.** The `AppContainer` DI root interface and the reified `createApi<T>` extension.
- `app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt` - **New.** The production container: shared `Json`, lazy base `OkHttpClient` with debug-only redacted logging, and the Retrofit/API factories.
- `app/src/main/kotlin/io/github/mndl27/teldrive/TeldriveApp.kt` - **New.** The `Application` root owning the container and the debug-only `StrictMode` policies.

## Decisions Made

- **Kept the container context-free.** The review flagged an unused Android `Context` in the container (`L134@add5410`). The constructor takes no `Context` at all, so the Android app and the pure-JVM tests instantiate the very same class with the same defaults and the tested configuration is the shipped configuration. A `Context` is introduced only when the first Android-backed dependency needs one.
- **Turned the logging sink into an injectable parameter.** Rather than hard-coding `HttpLoggingInterceptor.Logger.DEFAULT`, the logger is a constructor parameter. Plan `01-06` passes a capturing logger to assert that `Authorization`, `X-Api-Key`, `Cookie` and `Set-Cookie` are redacted, and sets `debug = false` to exercise the release branch that installs no logging interceptor at all.
- **Fixed the redirect contract before it can leak a credential.** The base client follows redirects because it is unauthenticated. The credentialed client does not exist yet, so the KDoc in `NetworkConfig` states the rule that Phase 2 must implement — a separately derived client with `followRedirects(false)` and `followSslRedirects(false)`, a reissued request only against a same-scheme/host/port origin, and JVM tests for cross-origin and HTTPS-to-HTTP responses. OkHttp's own `Authorization` stripping is not sufficient because `X-Api-Key` survives an origin change.
- **Deferred client construction to first use.** The `OkHttpClient` is built by a lazy delegate. `TeldriveApp.onCreate()` therefore stays cheap and does not initialize TLS providers or open a connection, which also keeps `StrictMode`'s `detectAll` policy from firing on the launch path.
- **Normalized the base URL through `HttpUrl` rather than string surgery.** Parsing with `toHttpUrl()` rejects malformed input at the boundary, and the trailing slash is added with `newBuilder().addPathSegment("").build()` — the operation Retrofit requires — so `https://host` and `https://host/api` are both accepted without Phase 2's user-input normalization having to know about Retrofit's rule.
- **Used `Level.HEADERS`, not `Level.BODY`.** Header logging already exposes method, URL, status and headers; body logging would put request and response payloads into Logcat for no diagnostic gain in a client that only ever exchanges metadata in Phase 1.
- **Documented the contract in the file that implements it.** The D-15 manual-adapter boundaries and the D-22 redirect policy live in `NetworkConfig` KDoc rather than in a separate planning document, so the contract travels with the constants that enforce it and is reviewable in the same diff as the behaviour.

## Deviations from Plan

- **The `HttpLoggingInterceptor` was installed with `Level.HEADERS` plus explicit `redactHeader` calls for each name in `REDACTED_HEADERS`, exactly as the plan specified.** No deviation; noted only because the plan's prohibition ("MUST NOT emit unredacted `Authorization`, `X-Api-Key`, `Cookie`, or `Set-Cookie` headers in HTTP debug logs or store cookies in OkHttp CookieJar") is resolved by configuration in this plan and is exercised with synthetic headers in Plan `01-06`.
- **The shared-requirement-ID gate forced `TOOL-01` and `ARCH-01` back to `Pending` in `REQUIREMENTS.md`.** `requirements.ready-ids` reports both IDs as **blocked**, because all six Phase 1 plans declare them and `01-05` and `01-06` have not produced their summaries yet. Plan `01-03` had already checked both boxes off in its metadata commit, which contradicts the gate (#2388) and the carry-forward that `01-03`'s own summary recorded. This plan's metadata commit restores both the checkbox and the traceability-table rows to `Pending`; the last declaring plan (`01-06`) releases and marks them complete. No other requirement was touched.

None - plan executed exactly as written.

## Issues Encountered

- **The `okhttp` core artifact is not in the local Gradle module cache.** Only `logging-interceptor` was cached, so `javap` could not inspect `okhttp3.HttpUrl`, `CookieJar` or the `OkHttpClient.Builder` API surface directly. The signatures were instead verified against the upstream OkHttp `5.5.1` sources jar (HttpUrl.kt, CookieJar.kt, OkHttpClient.kt and Interceptor.kt) and the `logging-interceptor` `5.5.1` sources jar, and the whole set was proven by a successful `:app:compileDebugKotlin`.
- **`:app:lintDebug` fails on the missing `MainActivity`.** Lint reports `MissingClass` for `io.github.mndl27.teldrive.MainActivity`, which `AndroidManifest.xml` already registers but which Plan `01-05` creates. This is the expected Wave 3 state — the two plans are independent and the integrated compile is Wave 4 / Plan `01-06`'s job — and no file in this plan's scope contributes to the finding. The one warning alongside it, `OldTargetApi` on `targetSdk = 36`, is pre-existing from Plan `01-03`.
- **The first `:app:lintDebug` run died with a vanished Gradle daemon** (the host has 9.4 GB RAM with the swap exhausted). Re-running with a constrained `-Dorg.gradle.jvmargs=-Xmx1536m` produced the report normally; the daemon loss was environmental, not a code defect.
- **A stray full-filesystem `find` was killed while it was still running.** It had been launched to locate a cached `okhttp` jar and was still walking `/` after the artifact had already been located in the Gradle transform cache. It was terminated to release the I/O and memory it was holding; no repository state was affected.
- **Pre-existing untracked artifact.** `.planning/phases/01-toolchain-openapi-contract-ci/.review-diagnostics/` was already untracked before this plan started and is not part of Plan 01-04's scope. It was deliberately left untracked rather than committed into this plan's history or added to `.gitignore`.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- **Ready for `01-05`:** `TeldriveApp` is registered by the manifest and now exists with a live `container` before the launch activity starts. `MainActivity` can obtain the container through the `Application` property, and `NetworkConfig` exposes the placeholder base URL that the setup screen will replace with a user-supplied server.
- **Ready for `01-06`:** `DefaultAppContainer()` constructs directly in a pure-JVM test with production defaults, and `logger` is a constructor parameter, so the `MockWebServer3` tests can capture the interceptor output, assert the redaction of synthetic `Authorization` / `X-Api-Key` / `Cookie` / `Set-Cookie` values, and assert that no cookie is stored (`CookieJar.NO_COOKIES`). The `debug = false` branch exercises the release path.
- **Carried into `01-06`:** the integrated Wave 3 compile (`MainActivity` + theme + navigation) and the full `:app:lint` run still have to happen once `01-05` lands; only the five files created here were compiled in this plan.
- **Carried into Phase 2:** the authenticated client with `followRedirects(false)` / `followSslRedirects(false)`, the same-origin reissue rule, and the `X-Api-Key`-specific guard are specified in `NetworkConfig` KDoc and must be implemented and JVM-tested before credentials are enabled.
- **Carried into Phase 2/3/4:** the D-15 manual adapters — the QR poll `202`-pending / `200`-token branching and the streaming download — are recorded in `NetworkConfig` KDoc and belong to their planned phases; `ApiResult` wrappers likewise stay out of this plan.
- **Open carry-forward:** `TOOL-01` and `ARCH-01` stay `Pending` in `REQUIREMENTS.md` until every Phase 1 plan declaring them has produced a `*-SUMMARY.md`, per the shared-requirement-ID gate. `01-05` and `01-06` still declare both, so Plan `01-06` owns the final mark-complete.

## Self-Check: PASSED

- All 5 `key-files` paths resolved on disk: `FOUND` for `app/src/main/kotlin/io/github/mndl27/teldrive/core/dispatchers/DispatcherProvider.kt`, `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/NetworkConfig.kt`, `app/src/main/kotlin/io/github/mndl27/teldrive/di/AppContainer.kt`, `app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt`, `app/src/main/kotlin/io/github/mndl27/teldrive/TeldriveApp.kt`.
- Both task commits are ancestors of `HEAD`: `FOUND` for `60b44a3`, `4456877`.
- Both plan `<verify>` gates re-run clean from the PLAN.md source at plan close: `CORE_AND_APPCONTAINER_OK` (Task 1), `CONTAINER_AND_APP_OK` (Task 2).
- Task 1 acceptance criteria: 3/3 PASS — `DispatcherProvider.kt` defines the interface and the default implementation; `NetworkConfig.kt` defines the placeholder URL, the `15L`/`30L` timeouts, `REDACTED_HEADERS`, `userAgent(...)` and the D-15 manual-adapter notes; `AppContainer.kt` defines the DI interface and the reified `createApi<T>`.
- Task 2 acceptance criteria: 2/2 PASS — `DefaultAppContainer.kt` uses a context-free internal constructor, the shared lazy client uses `NO_COOKIES`, the unauthenticated redirect policy, the 15s/30s timeouts, the `User-Agent` and debug-only redacted logging with a capturable logger, and the Retrofit factory accepts bases with or without a trailing `/`; `TeldriveApp.kt` initializes the container once in `onCreate()`, exposes it with a private setter and configures debug-only `StrictMode`.
- Plan `<verification>` step 2: `core/` and `di/` reference neither `feature/` nor `navigation/` (`BOUNDARY_OK`), and no handwritten code outside `data/` references a generated DTO type (`ARCH01_OK`).
- Build and format: `:app:compileDebugKotlin` BUILD SUCCESSFUL (the five new sources plus the generated client), `:app:ktfmtCheck :ktfmtCheckScripts` BUILD SUCCESSFUL in the 4-space `kotlinLangStyle()` canonical form.
- Prohibition check: no unredacted credential header can reach the debug log (redaction is configured for all four names) and no cookie is stored (`CookieJar.NO_COOKIES`).
- Stub scan over the created files: no `TODO`, `FIXME`, `NotImplementedError` or `stub` markers found.

---
*Phase: 01-toolchain-openapi-contract-ci*
*Completed: 2026-12-04*
