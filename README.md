# Teldrive Android

A fast, lightweight, strictly FOSS native Android client for self-hosted **Teldrive v2.0.14+**
instances. Configure your server, sign in with a Telegram QR code or an API key, browse folders,
and download files — no Google Play Services, no proprietary telemetry, no closed-source SDKs.

- **Application ID:** `io.github.mndl27.teldrive` (debug builds: `io.github.mndl27.teldrive.debug`)
- **Launcher label:** `Teldrive` (release) / `Teldrive Debug` (debug, side-by-side install)
- **Min SDK:** 26 · **Target SDK:** 36 · **Compile SDK:** 37.1
- **Language:** Kotlin · **UI:** Jetpack Compose (Material 3) · **DI:** manual `AppContainer`

> **Project status — Phase 1 (toolchain, contract, and CI).** The current milestone builds the
> reproducible toolchain, vendors the audited upstream OpenAPI contract, and wires the CI gates.
> The app launches into a **launch shell**: a setup screen that names the target backend and
> shows the app version. Server setup, sign-in, browsing, and downloads land in the phases
> described under [Planned capabilities](#planned-capabilities).

## Planned capabilities

Each capability below is designed against the **Teldrive v2.0.14** HTTP contract vendored in
[`api/teldrive.openapi.yaml`](api/teldrive.openapi.yaml). Server setup, sign-in, and file
browsing are planned for Phases 2–4 of the MVP-0 vertical slice.

### Server setup (Phase 2)

- The setup screen normalizes the server URL you type (scheme, host, optional port, optional
  `/api` base path) and stores it as a server profile.
- Reachability and compatibility are probed with **`GET /health/live`**, which answers with a
  `HealthStatus` payload whose `version` field is compared against the supported release.
  `GET /health/ready` is the readiness endpoint. The legacy `/api/version` route does not
  exist in 2.0.x and is never called.
- Cleartext HTTP is permitted for LAN addresses and `.local` / `.lan` / Tailscale hostnames;
  a remote cleartext URL is surfaced with an explicit warning rather than silently accepted.

### Sign-in (Phase 3)

Telegram QR sign-in uses stateless REST polling against the pinned 2.0.14 contract:

| Step | Request | Response |
|------|---------|----------|
| Start | `POST /v1/auth/telegram/qr/start` (`Idempotency-Key` header) | `201` with the QR flow payload (`flowId`, `qrUrl`, `state`, expiry timestamps) |
| Poll | `POST /v1/auth/telegram/qr/poll` (`Idempotency-Key` header, `flowId` body) | `202` while pending, `200` with a `TokenPair` once the code is scanned |
| Refresh | `POST /v1/auth/refresh` | `200` with a rotated `TokenPair` |
| Sign out | `POST /v1/auth/logout` | `204` |

The poll response needs a **manual adapter**: the generated Retrofit interface binds only the
`200` token body, so the client issues a manual call that returns the raw response and branches
on the status code — `202` means "keep waiting", `200` means "signed in".

Credentials are accepted in two forms and both are first-class:

| Header | Use |
|--------|-----|
| `Authorization: Bearer <jwt>` | Telegram QR / session tokens, refreshed via `POST /v1/auth/refresh` |
| `X-Api-Key: <key>` | A Teldrive API key issued by the server operator |

`GET /v1/me` validates either credential. A `401` clears only the affected server profile's
credential and returns the app to sign-in — other profiles are untouched. Secrets are stored in
a Tink-encrypted vault keyed by the profile ID; they are never written to logs, and debug HTTP
logging redacts `Authorization`, `X-Api-Key`, `Cookie`, and `Set-Cookie` values.

### Browsing and downloads (Phase 4)

- **`GET /v1/files`** lists a folder with **opaque cursor pagination** (`nextCursor`), plus
  breadcrumbs and back navigation for nested folders.
- **`GET /v1/files/{fileId}/content/{fileName}`** streams file content. The download path uses
  a manual streaming client (Retrofit `@Streaming` or a direct OkHttp call) so large files are
  never buffered in heap.
- Downloads land in the Android Downloads collection and can be opened or shared via
  `FileProvider`.
- The session survives app restarts; sign-out and change-server flows are supported.

## Project layout

```
app/src/main/kotlin/io/github/mndl27/teldrive/
  TeldriveApp.kt          # Application: owns the AppContainer, debug-only StrictMode
  MainActivity.kt         # Thin edge-to-edge host for the Navigation 3 back stack
  core/                   # Cross-cutting utilities
    dispatchers/          # DispatcherProvider (io / default / main)
    network/              # NetworkConfig: base URL rules, timeouts, redacted header names
    ui/theme/             # TeldriveTheme: Material 3 + Dynamic Color fallback palette
  data/                   # Repositories, mappers, and domain models
    remote/generated/     # Generated Retrofit interfaces + @Serializable DTOs (never hand-edited)
  di/                     # AppContainer interface + DefaultAppContainer implementation
  feature/                # Feature packages (setup, login, files)
    setup/                # ServerSetupScreen
  navigation/             # AppRoute (sealed NavKey) + TeldriveNavHost
```

**Generated code never leaves `data/`.** OpenAPI-generated Retrofit interfaces and DTOs are
compiled from `app/build/generated/openapi` into the
`io.github.mndl27.teldrive.data.remote.generated` package, and handwritten code outside
`data/` is forbidden from referencing them — a JVM unit test enforces the boundary
mechanically. DTOs are mapped into immutable domain models inside `data/` before they reach
any UI code.

### OpenAPI contract and provenance

| File | Purpose |
|------|---------|
| [`api/teldrive.openapi.yaml`](api/teldrive.openapi.yaml) | The byte-exact upstream Teldrive 2.0.14 OpenAPI 3.0.0 document. It is vendored verbatim and is never patched locally. |
| [`api/TELDRIVE_VERSION`](api/TELDRIVE_VERSION) | Machine-parseable provenance (`VERSION`, `COMMIT`, `SOURCE_URL`, `SHA256`) plus the endpoint-boundary notes and the generator exception below. |

The spec is fetched from an immutable upstream commit URL and pinned by SHA-256, so a build
cannot silently drift onto a different contract. The Gradle task `:app:verifyTeldriveOpenApi`
re-checks the digest and the provenance metadata before `:app:openApiGenerate` runs.

Two upstream quirks are handled in the build configuration rather than by editing the spec:

- The upstream document contains `info.summary`, which OpenAPI Generator 7.28.0 rejects during
  validation. Spec validation is disabled for this exact reviewed digest only.
- The pinned template emits invalid Kotlin signatures for the public-share API's cookie
  parameters, so that one interface is excluded from generation. It is outside MVP-0 scope.

## Prerequisites

- **JDK 17** — the AGP 9.5.3 toolchain targets Java 17 bytecode.
- **Android SDK** with `platforms;android-37.1` and `build-tools;36.0.0`
  (`sdkmanager "platforms;android-37.1" "build-tools;36.0.0"`).
- The **committed Gradle wrapper** (`gradlew` + `gradle/wrapper/`) — use it instead of a
  system Gradle. The distribution SHA-256 is pinned in
  `gradle/wrapper/gradle-wrapper.properties`.

No local PostgreSQL, Telegram credentials, or a running Teldrive server are needed to build the
project or run the test suite.

## Building

### From the command line

```sh
./gradlew :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Debug and release
builds install side-by-side because the debug variant uses the `.debug` application ID suffix
and the `Teldrive Debug` launcher label.

### From Android Studio

Open the repository root, let Gradle sync with the committed wrapper, and run the `app` debug
configuration.

## Verification

The full gate — OpenAPI generation and digest verification, root and app formatting, generated
Kotlin compilation, lint, JVM unit tests, debug APK assembly, and the FOSS dependency audit — is
the same command CI runs:

```sh
./gradlew :app:openApiGenerate :ktfmtCheckScripts :app:ktfmtCheck :app:verifyGeneratedOpenApiDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:verifyFossDependencies --no-daemon
```

CI runs this gate on JDK 17 for pull requests, pushes, and manual dispatch. It also verifies
the Gradle wrapper version and the Android SDK packages named above before the build starts.

## FOSS policy

This project is strictly FOSS and stays that way:

- **No Google Play Services, Firebase, or proprietary analytics.** A Gradle check
  (`:app:verifyFossDependencies`) fails the build if `com.google.android.gms`,
  `com.google.firebase`, or `com.google.android.play` ever enter the debug or release runtime
  classpath.
- **No closed-source dependencies.** Only Google Maven, Maven Central, and the Gradle Plugin
  Portal are used; snapshots and third-party repository mirrors are rejected by the Gradle
  repository policy.
- **No Play Store.** Releases are published on GitHub Releases for Obtainium and F-Droid.
- **No global trust-all TLS.** Any custom trust must be scoped per endpoint and explicitly
  approved.

## Scope

MVP-0 is deliberately narrow: one server, setup → sign-in → browse → download. Multi-profile
management, LAN/remote automatic failover, TOFU/custom CAs, custom proxy headers, background
chunked uploads, media streaming, offline caching, public share links, and app lock are
planned for later milestones.

## Documentation

- [`teldrive_android_implementation_plan.md`](teldrive_android_implementation_plan.md) — the
  phased implementation plan and dependency matrix.
- `.planning/` — project context, requirements, roadmap, and the per-phase research and
  decision records.
