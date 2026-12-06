<div align="center">

# Teldrive Android

Independent, unofficial Android client for self-hosted **[Teldrive](https://github.com/tgdrive/teldrive) `1.8.3` and `2.0.14+`** servers, built with Jetpack Compose and Material 3 with zero Google Play Services or Firebase dependencies.

[![CI](https://img.shields.io/github/actions/workflow/status/MNDL-27/teldrive-android/ci.yml?branch=main&style=flat&label=CI&labelColor=27303D)](https://github.com/MNDL-27/teldrive-android/actions/workflows/ci.yml)
[![Pre-release](https://img.shields.io/github/v/release/MNDL-27/teldrive-android?include_prereleases&style=flat&label=pre-release&labelColor=27303D)](https://github.com/MNDL-27/teldrive-android/releases)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=flat&labelColor=27303D)](https://developer.android.com/tools/releases/platforms)
[![Teldrive 1.8.3 and 2.0.14+](https://img.shields.io/badge/Teldrive-1.8.3%20%7C%202.0.14%2B-006494?style=flat&labelColor=27303D)](https://github.com/tgdrive/teldrive)
[![No Play Services](https://img.shields.io/badge/Google%20Play%20Services-none-006A6A?style=flat&labelColor=27303D)](#privacy--security)

[Install](#install) · [Features & Roadmap](#features--roadmap) · [Privacy & Security](#privacy--security) · [Building](#building-from-source) · [Architecture](#architecture--api-contract) · [Support](#support--contributing) · [License](#license)

</div>

> [!IMPORTANT]
> **Early preview** · Teldrive Debug sets up Teldrive 1.8.3 and 2.0.14 or newer servers. The sign-in placeholder shows the saved server address and version and reopens offline. Sign-in, folder browsing, and downloads are planned for later builds.

## Install

1. Open [GitHub Releases](https://github.com/MNDL-27/teldrive-android/releases) and download `app-debug.apk` from the latest `Teldrive Android @ <sha>` pre-release.
2. When Android prompts, allow **Install unknown apps** for your browser or file manager and install the APK. Debug builds use application ID `io.github.mndl27.teldrive.debug` and launcher label `Teldrive Debug`, so they install alongside future `Teldrive` (`io.github.mndl27.teldrive`) release builds.
3. To receive updates, add `https://github.com/MNDL-27/teldrive-android` in Obtainium and enable **Include prereleases**. The release tag matches the installed app version, for example `0.2.0.16-debug`. [Obtainium](https://github.com/ImranR98/Obtainium)

> [!WARNING]
> Earlier GitHub prereleases with commit SHA tags and local debug builds use different signing keys. To switch from one of those builds to the signed prerelease channel, uninstall **Teldrive Debug** once, then install the versioned GitHub APK. Uninstalling clears the app’s local data. Future APKs from the signed channel can update in place.

| Channel | Current status | Notes |
| :--- | :--- | :--- |
| GitHub Pre-releases | Available | Signed and auto-published when CI passes on `main` |
| GitHub Releases | Planned (`v1.0.0`) | Signed R8 release APKs + checksums |
| F-Droid | Planned (`v1.0.0`) | Reproducible metadata (`dependenciesInfo` disabled) |

<details>
<summary>How pre-release automation works</summary>

CI assigns a `versionCode` from the CI run number and includes it in the APK version name. After a successful `main` push with changes outside `.planning/`, the release workflow verifies the APK identity and version, signs the artifact with the dedicated prerelease key, checks its certificate fingerprint, and publishes it using the APK version name as the tag. The key is backed up separately from GitHub Actions. Preserve the key when configuring another runner or repository. [CI workflow](.github/workflows/ci.yml) · [Release workflow](.github/workflows/release.yml)

</details>

## Features & Roadmap

The `v0.2.0` milestone delivers one complete single-server vertical slice (setup, sign-in, browse, download) across four phases:

- [x] **Preview launch shell (`0.2.0-debug`, Phase 1):** Material 3 UI with Android 12+ Dynamic Color and a cloud-blue/teal light and dark fallback, Navigation 3 host, OpenAPI `2.0.14` code generation, and automated CI checks.
- [ ] **Server setup & encrypted storage (Phases 2 and 02.1):** Enter your base server URL (e.g., `https://drive.example.com`, without `/api`). Setup checks Teldrive `1.8.3` and `2.0.14+`, asks before connecting over remote plain HTTP, and saves the selected API family. The credential vault uses DataStore and Tink AEAD.
- [ ] **Sign-in (Phase 3):** Authenticate via Telegram QR code and the **Open in Telegram** deep link. Teldrive `2.0.14+` also supports an API key (**Settings → API keys** in the Teldrive Web UI) or Bearer token, with automatic re-auth on `401`.
- [ ] **Folder browsing & downloads (Phase 4):** Browse nested folders, pull to refresh, and stream downloads to Android Downloads to open or share. Modern servers use cursor pagination and `1.8.3` uses numbered pages.

**Later releases (`v0.3.0` to `v1.0.0`):**

- `v0.3.0`: Search, sorting, category filters, folder creation, rename/move/delete, details sheet, and thumbnails.
- `v0.4.0`: Background chunked uploads/downloads via WorkManager, progress notifications, and Android share-sheet uploads.
- `v0.5.0`: Multi-server profiles, LAN/remote failover, custom CAs / TOFU certificates, and proxy headers.
- `v1.0.0`: Signed R8 release builds, F-Droid metadata, media streaming, offline Room cache, and app lock.

### Server compatibility & non-goals

- **Setup supports Teldrive `1.8.3` and `2.0.14+`:** Setup checks `/api/health/live` first and checks `/api/version` if the health endpoint returns HTTP 404. Include any reverse-proxy subpath in the server address.
- **Android support:** Requires Android 8.0+ (`minSdk` 26), targeting SDK 36 (compiled against SDK 37.1 for Compose UI 1.13.0).
- **Explicit non-goals for `v0.2.0`:** Google Play Services, Firebase, deprecated `EncryptedSharedPreferences`, and public-share browsing (`PublicSharesApi`) are excluded.

## Privacy & Security

- **Zero proprietary trackers:** No Google Play Services, Firebase, Play analytics, or ad/crash SDKs are bundled.
- **Direct to your server:** Setup probes your configured server directly without sending credentials.
- **Local credential & backup hardening:** Phase 2 encrypts secrets locally with DataStore + Tink AEAD (never deprecated `EncryptedSharedPreferences`). Android cloud/ADB backups are disabled, and debug HTTP logs redact `Authorization`, `X-Api-Key`, `Cookie`, and `Set-Cookie`.
- **LAN HTTP vs. internet HTTPS:** Plain HTTP is allowed in the Android manifest so arbitrary home LAN IPs (`192.168.x.x`), `.local`/`.lan` hostnames, and Tailscale nodes work out of the box. For internet-facing deployments, always use HTTPS (matching upstream Teldrive's guidance); Phase 2 asks for explicit confirmation before connecting to remote non-HTTPS URLs.
- **Upstream data reminder:** Your Teldrive server stores metadata in PostgreSQL and payloads in Telegram. Respect Telegram's terms and API limits and keep independent backups of important data.

<details>
<summary>How these rules are enforced in Gradle and CI</summary>

- `:app:verifyFossDependencies` resolves both `debugRuntimeClasspath` and `releaseRuntimeClasspath` in [`app/build.gradle.kts`](app/build.gradle.kts) and fails the build if `com.google.android.gms`, `com.google.firebase`, or `com.google.android.play` ever appear.
- [`settings.gradle.kts`](settings.gradle.kts) enforces `RepositoriesMode.FAIL_ON_PROJECT_REPOS`, restricting dependencies to `google()` and `mavenCentral()` (`gradlePluginPortal()` for plugins only), with no JitPack or snapshot repositories.
- [`app/build.gradle.kts`](app/build.gradle.kts) disables `dependenciesInfo` (`includeInApk = false`, `includeInBundle = false`) so APK signing blocks carry no Google Play dependency metadata.
- [`app/src/main/AndroidManifest.xml`](app/src/main/AndroidManifest.xml) sets `android:allowBackup="false"`.
- [`app/src/main/res/xml/network_security_config.xml`](app/src/main/res/xml/network_security_config.xml) sets `<base-config cleartextTrafficPermitted="true" />`.

</details>

## Building from source

No running Teldrive server, Telegram credentials, or database is required to build the app or run the JVM test suite.

### 1. Prerequisites

| Requirement | Pin / Command |
| :--- | :--- |
| **JDK** | JDK 17 (`jvmToolchain(17)`; CI runs Temurin 17) |
| **Android SDK** | Set `ANDROID_HOME`, accept licenses with `sdkmanager --licenses`, and install `sdkmanager "platforms;android-37.1" "build-tools;36.0.0"` |
| **Gradle** | Use `./gradlew` in the repo root (Gradle `9.9.1`, SHA-256 pinned in [`gradle/wrapper/gradle-wrapper.properties`](gradle/wrapper/gradle-wrapper.properties)) |

### 2. Clone, build, and install

OpenAPI generation runs automatically before Kotlin compilation during any app build:

```sh
git clone https://github.com/MNDL-27/teldrive-android.git
cd teldrive-android
./gradlew :app:assembleDebug
```

Output lands at `app/build/outputs/apk/debug/app-debug.apk`. To install on a connected device or emulator, run `./gradlew :app:installDebug` (or `adb install -r app/build/outputs/apk/debug/app-debug.apk`).

### 3. Run the full CI gate

This exact command runs on JDK 17 in [`.github/workflows/ci.yml`](.github/workflows/ci.yml) on every pull request, push to `main`, and manual dispatch:

```sh
./gradlew :app:openApiGenerate :ktfmtCheckScripts :app:ktfmtCheck :app:verifyGeneratedOpenApiDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:verifyFossDependencies --no-daemon
```

> [!NOTE]
> What the gate checks: OpenAPI provenance + codegen (`:app:openApiGenerate`), `ktfmt` `kotlinLangStyle()` formatting (`:ktfmtCheckScripts`, `:app:ktfmtCheck`), compiled generated Retrofit/DTO classes (`:app:verifyGeneratedOpenApiDebug`), Android Lint (`:app:lintDebug`), JVM unit + architecture boundary tests (`:app:testDebugUnitTest`), debug APK assembly (`:app:assembleDebug`), and zero non-FOSS runtime dependencies (`:app:verifyFossDependencies`).

## Architecture & API contract

Handwritten app code lives in `app/src/main/kotlin/io/github/mndl27/teldrive/`, while OpenAPI Generator outputs Retrofit interfaces and `@Serializable` DTOs into gitignored `app/build/generated/openapi/` under package `io.github.mndl27.teldrive.data.remote.generated`. Generated types must never leak outside `data/` (`ArchitectureImportGuardTest` fails `:app:testDebugUnitTest` if any `.kt` or `.java` source outside `data/` references them or deprecated `androidx.security:security-crypto`).

<details>
<summary>Source layout and component boundaries</summary>

```text
app/
├── build/generated/openapi/              # OpenAPI-generated Retrofit + DTOs (gitignored, never hand-edited)
│   └── ... (package io.github.mndl27.teldrive.data.remote.generated)
└── src/
    ├── main/kotlin/io/github/mndl27/teldrive/
    │   ├── TeldriveApp.kt                # Application root: owns AppContainer, enables debug StrictMode
    │   ├── MainActivity.kt               # Edge-to-edge ComponentActivity hosting TeldriveTheme + NavDisplay
    │   ├── core/
    │   │   ├── dispatchers/              # DispatcherProvider (io / default / main)
    │   │   ├── network/                  # NetworkConfig: constants, timeouts, User-Agent, redacted headers
    │   │   └── ui/theme/                 # Material 3 theme (Dynamic Color on Android 12+ & fallback palette)
    │   ├── data/                         # Reserved for repositories, mappers, and domain models (Phases 2–4)
    │   ├── di/                           # AppContainer interface + DefaultAppContainer
    │   ├── feature/setup/                # ServerSetupScreen (static preview shell; interactive setup in Phase 2)
    │   └── navigation/                   # @Serializable AppRoute (NavKey) + TeldriveNavHost
    └── test/kotlin/io/github/mndl27/teldrive/
        ├── architecture/                 # ArchitectureImportGuardTest (boundary & crypto-policy checks)
        └── di/                           # DefaultAppContainerTest (MockWebServer3 contract & redaction tests)
```

- **DI & HTTP stack:** [`TeldriveApp`](app/src/main/kotlin/io/github/mndl27/teldrive/TeldriveApp.kt) initializes one [`DefaultAppContainer`](app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt) in `onCreate()`. [`NetworkConfig`](app/src/main/kotlin/io/github/mndl27/teldrive/core/network/NetworkConfig.kt) defines shared constants (`PLACEHOLDER_BASE_URL`, 15s connect / 30s read & write timeouts, `TeldriveAndroid/<version>` User-Agent, `REDACTED_HEADERS`), and `DefaultAppContainer` wires them into `Json`, a lazy `OkHttpClient` (`CookieJar.NO_COOKIES`, with `Cookie`/`Set-Cookie` redacted in debug logs as defense-in-depth), and `Retrofit.Builder`.
- **Tech stack:** Kotlin `2.4.21`, AGP `9.5.3` (built-in Kotlin), Jetpack Compose BOM `2026.11.01`, Navigation 3 `1.2.2`, OkHttp `5.5.1`, Retrofit `3.0.0`, `kotlinx.serialization` `1.13.0`, OpenAPI Generator `7.28.0`.

</details>

<details>
<summary>Teldrive 2.0.14 OpenAPI contract and targeted endpoints</summary>

| File | Role |
| :--- | :--- |
| [`api/teldrive.openapi.yaml`](api/teldrive.openapi.yaml) | Verbatim upstream OpenAPI `3.0.0` spec from `tgdrive/teldrive` tag `2.0.14` (never edited locally). |
| [`api/TELDRIVE_VERSION`](api/TELDRIVE_VERSION) | Provenance (`VERSION`, `COMMIT`, `SOURCE_URL`, `SHA256`) and endpoint boundary notes. |

`:app:verifyTeldriveOpenApi` checks the spec's SHA-256 and provenance fields before `:app:openApiGenerate` runs. In [`app/build.gradle.kts`](app/build.gradle.kts):

1. **Digest-scoped spec validation skip:** The upstream `3.0.0` YAML includes `info.summary` (an OpenAPI 3.1 field) rejected by OpenAPI Generator `7.28.0`, so spec validation is disabled only after the pinned `SHA256` matches.
2. **Excluded generated helpers:** Generated `ApiClient.kt` and `auth/**` helper classes are excluded because `DefaultAppContainer` owns OkHttp, Retrofit, and auth configuration directly. `PublicSharesApi.kt` is excluded because its cookie parameters emit invalid Kotlin on the `7.28.0` template and public shares are outside `v0.2.0`.
3. **Compile gate:** `:app:verifyGeneratedOpenApiDebug` depends on `compileDebugKotlin`, verifies `SystemApi.class`, `FilesApi.class`, and `HealthStatus.class` exist, and checks that excluded files stayed absent.

The vendored spec defines `servers: [{ url: '/api' }]`, so all paths below resolve under `/api` (for example `/api/health/live` and `/api/v1/files`):

| Area | Endpoint | Client boundary notes |
| :--- | :--- | :--- |
| **Health & readiness** | `GET /health/live`, `GET /health/ready` | Phase 2 probes `GET /health/live` and checks `HealthStatus.version` against `v2.0.14+` (`/health/ready` is available for readiness) |
| **Telegram QR auth** | `POST /v1/auth/telegram/qr/start`, `POST /v1/auth/telegram/qr/poll` | Both require `Idempotency-Key`; manual adapter branches on HTTP `202` (pending) vs. `200` (`TokenPair`) |
| **Session & auth** | `GET /v1/me`, `POST /v1/auth/refresh`, `POST /v1/auth/logout` | Accepts `Authorization: Bearer <jwt>` or `X-Api-Key: <key>` |
| **Folder browsing** | `GET /v1/files` | Cursor pagination via `nextCursor`; DTOs mapped to domain models inside `data/` |
| **File download** | `GET /v1/files/{fileId}/content/{fileName}` | Manual `@Streaming` / OkHttp call so large files never buffer in heap |

</details>

## Support & Contributing

### Where to get help or report bugs

- **Android client issues:** Open an issue in [GitHub Issues](https://github.com/MNDL-27/teldrive-android/issues) with your app build tag/version (shown on screen), Android version/device, Teldrive server version, HTTP/reverse-proxy setup, and `adb logcat` output if applicable.
- **Teldrive server or backend issues:** See [`tgdrive/teldrive`](https://github.com/tgdrive/teldrive), the [Teldrive docs](https://tgdrive.github.io/teldrive/), the [Teldrive API reference](https://tgdrive.github.io/teldrive/api/), or the upstream [Teldrive Discord](https://discord.gg/8QAeCvTK7G).

### Contributing

1. Run the full CI verification gate above before opening a pull request.
2. Keep generated OpenAPI types inside `data/` (`ArchitectureImportGuardTest` enforces this boundary).
3. Planning specs, phase decisions, and verification records live in [`.planning/`](.planning/) and [`teldrive_android_implementation_plan.md`](teldrive_android_implementation_plan.md).

## License

No `LICENSE` file has been committed to this repository yet. An open-source license will be added before stable `v1.0.0` and F-Droid distribution.
