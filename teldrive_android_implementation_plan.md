# Teldrive Android — Phased Implementation Plan

> **Execution Companion to:** `TELDRIVE_ANDROID_BLUEPRINT.md`
> **Target Backend:** Teldrive `v2.0.x` (`v2.0.14` latest on `tgdrive/teldrive`). `v1.8.3` compatibility is explicitly dropped.
> **Verified Against Release Sources:** December 2, 2026
> **Execution Strategy:** Deliver a credible, end-to-end **MVP-0 vertical slice in 4 days** (Setup → Auth → Browse → Download), then layer browsing polish, background uploads, and multi-profile/LAN/TOFU/proxy features in short, isolated phases.

---

## 1. Verified Stable Dependency Matrix (Dec 2, 2026)

Pin all versions in `gradle/libs.versions.toml`. Zero Google Play Services or proprietary telemetry SDKs.

| Component | Verified Stable Pin | Notes & Constraints for Agents |
| :--- | :--- | :--- |
| **Teldrive Backend** | `v2.0.14` | Upgrade local test instance to `v2.0.14` before Day 2. |
| **Gradle Wrapper** | `9.9.1` | Patches critical/high CVEs in `9.6.0`–`9.8.0`. Fall back to `9.8.1` only if a third-party plugin hits a Gradle 9.9 regression on Day 1. |
| **Android Gradle Plugin** | `9.5.3` | Built-in Kotlin enabled by default — **do not** apply `org.jetbrains.kotlin.android`. |
| **Kotlin & Compose Compiler** | `2.4.21` | Must be explicitly declared in `libs.versions.toml` (AGP `9.5.3` defaults to `2.2.10`). |
| **SDK Targets** | `compileSdk = 37.1` / `targetSdk = 36` / `minSdk = 26` | `compileSdk 37.1` required by Compose BOM `2026.11.01`; `targetSdk 36` avoids Android 17 `ACCESS_LOCAL_NETWORK` gating in MVP-0. |
| **Compose BOM** | `2026.11.01` | Maps to Compose `1.13` and Material 3 `1.5.0`. |
| **Navigation 3** | `1.2.2` | `navigation3-runtime` & `navigation3-ui`. |
| **Activity Compose** | `1.13.0` | Stable. |
| **Lifecycle** | `2.10.0` | Minimum required for AGP `9.5+` lifecycle lint checks. |
| **OkHttp + MockWebServer** | `5.5.1` | `okhttp:5.5.1`, `okhttp-logging-interceptor:5.5.1`, `mockwebserver3:5.5.1`. |
| **Retrofit** | `3.0.0` | `retrofit:3.0.0` + `converter-kotlinx-serialization:3.0.0`. |
| **kotlinx.serialization** | `1.13.0` | Configure `Json { ignoreUnknownKeys = true; explicitNulls = false }`. |
| **kotlinx.coroutines** | `1.11.0` | Plus `kotlinx-coroutines-test:1.11.0`. |
| **DataStore + Tink** | `1.3.0` + `1.24.0` | `androidx.datastore:datastore*:1.3.0` + `datastore-tink:1.3.0` + `tink-android:1.24.0`. **Never** use deprecated `EncryptedSharedPreferences`. |
| **ZXing Core** | `3.5.4` | QR matrix rendering. |
| **OpenAPI Generator** | `7.28.0` | `org.openapi.generator` Gradle plugin (`kotlin` / `jvm-retrofit2` / `kotlinx_serialization` / coroutines). |
| **WorkManager** *(Phase 2)* | `2.12.0` | `work-runtime-ktx:2.12.0`. |
| **Coil 3** *(Phase 1.5)* | `3.6.3` | `coil-compose:3.6.3` + `coil-network-okhttp:3.6.3`. |
| **Formatting / Static Checks** | `ktfmt-gradle:0.28.0` | Use `ktfmtCheck` + Android Lint. **Skip Detekt** (`1.23.8` is unmaintained; `2.0.0-alpha.7` is alpha). |

---

## 2. Migration Map from the Existing 7-File Prototype

Replace the prototype cleanly across Days 1–4 rather than patching `MainActivity.kt`.

| Prototype File | Action | Replacement Target |
| :--- | :--- | :--- |
| `MainActivity.kt` | **Replace** | `TeldriveApp.kt`, `di/AppContainer.kt`, thin Nav3 `MainActivity.kt`, `feature/files/FilesScreen.kt`, `FilesViewModel.kt` |
| `OnboardingScreen.kt` | **Delete & Replace** | `feature/setup/ServerSetupScreen.kt` + `ServerSetupViewModel.kt` |
| `auth/TokenStore.kt` | **Delete & Replace** | `core/storage/CredentialStore.kt` (`datastore-tink:1.3.0`) + `core/storage/ProfileStore.kt` |
| `auth/QrLogin.kt` | **Delete & Replace** | `core/network/manual/TelegramQrAuthClient.kt` (HTTP QR start and poll) |
| `auth/QrLoginScreen.kt` | **Refactor** | `feature/auth/LoginScreen.kt` + `LoginViewModel.kt` (QR + `tg://login?token=...` + API Key/JWT) |
| `api/TeldriveClient.kt` | **Delete & Replace** | OpenAPI-generated Retrofit interface (`build/generated/openapi`) + `DynamicBaseUrlInterceptor.kt` + `AuthInterceptor.kt` + `FileRepository.kt` |
| `data/Models.kt` | **Delete & Replace** | Generated OpenAPI DTOs mapped into immutable domain models (`data/model/DriveItem.kt`, `FilePage.kt`) |

---

## 3. MVP-0: 4-Day Vertical Slice (Setup → Auth → Browse → Download)

> **Scope Guardrail:** To protect the 4-day target, MVP-0 **excludes** search, sort menus, category chips, create/rename/move/delete mutations, file details sheet, Coil thumbnails, WorkManager uploads, multi-profile UI, LAN/Remote auto-probing, TOFU certs, and custom proxy headers.
>
> **Future-Proofing Shortcut:** Store a `profileId: String = "default"` key in `ProfileStore` and `CredentialStore` from Day 2 so Phase 3 multi-profile activates with zero storage migration.

### Day 1 — Phase 0: Toolchain, OpenAPI Contract & CI

**Tasks**
- [ ] Upgrade Gradle wrapper to `9.9.1` (`gradle/wrapper/gradle-wrapper.properties`).
- [ ] Create `gradle/libs.versions.toml` with the verified matrix in Section 1.
- [ ] Lock permanent `applicationId` (e.g., `io.github.mndl27.teldrive`) and disable `dependenciesInfo` (`includeInApk = false`, `includeInBundle = false`) in `app/build.gradle.kts`.
- [ ] Vendor `api/teldrive.openapi.yaml` from Teldrive `v2.0.14` and add `api/TELDRIVE_VERSION`.
- [ ] Configure `org.openapi.generator:7.28.0` to generate Retrofit 3 + `kotlinx.serialization` + coroutine interfaces into `app/build/generated/openapi`.
- [ ] Scaffold `TeldriveApp.kt` and manual `di/AppContainer.kt`.
- [ ] Create PR CI at the generated-client compile gate. Extend it with lint, JVM tests, debug assembly and FOSS checks once the app shell and tests land.

**Acceptance Criteria**
1. The reviewed Phase 1 CI gate passes on JDK 17 with zero AGP/Kotlin plugin warnings. See the [Phase 1 validation plan](.planning/phases/01-toolchain-openapi-contract-ci/01-VALIDATION.md) for per-wave checks.
2. Generated REST interfaces and `@Serializable` DTOs compile cleanly.

---

### Day 2 — Storage, Reactive Session Gate & Server Setup

**Tasks**
- [ ] Delete `OnboardingScreen.kt` and `TokenStore.kt`.
- [ ] Implement `core/storage/ProfileStore.kt` (DataStore `1.3.0`) storing a single `"default"` profile record (`profileId`, normalized `baseUrl`, `authMethod`, `lastKnownServerVersion`).
- [ ] Implement `core/storage/CredentialStore.kt` (`datastore-tink:1.3.0` + `tink-android:1.24.0`) storing credentials keyed by `profileId`.
- [ ] Implement `core/session/SessionManager.kt` exposing `StateFlow<SessionState>` (`Loading`, `NeedsServer`, `NeedsAuth(profile)`, `Authenticated(profile)`).
- [ ] Implement `core/network/interceptors/DynamicBaseUrlInterceptor.kt` and `AuthInterceptor.kt` (injects Bearer JWT or `X-Api-Key` on a client with automatic redirects disabled. A `401` clears the credential for `profileId` and transitions `SessionManager` to `NeedsAuth`).
- [ ] Replace `MainActivity.kt` with a thin Jetpack Navigation 3 (`1.2.2`) host driven by `SessionState`.
- [ ] Implement `feature/setup/ServerSetupScreen.kt` + `ServerSetupViewModel.kt`: URL normalization (`https://` default for domains, `http://` for LAN IPs/ports), `GET /health/live` reachability and version check, and unencrypted remote HTTP warning banner.

**Acceptance Criteria**
1. **Unit (`MockWebServer`):** `DynamicBaseUrlInterceptor` rewrites scheme/host/port cleanly from `ProfileStore`.
2. **Unit (`MockWebServer`):** HTTP `401` triggers `AuthInterceptor` → clears Tink store → flips `SessionManager` to `NeedsAuth` while keeping the saved server URL.
3. **Device Check:** Entering a valid LAN HTTP or remote HTTPS Teldrive `v2.0.14` URL advances to Login and survives process death.

---

### Day 3 — Authentication Flow (HTTP QR + Telegram Deep Link + API Key)

**Tasks**
- [ ] Delete `QrLogin.kt`; refactor `QrLoginScreen.kt` into `feature/auth/LoginScreen.kt` + `LoginViewModel.kt`.
- [ ] Implement `core/network/manual/TelegramQrAuthClient.kt` using HTTP POST to `/v1/auth/telegram/qr/start` and `/v1/auth/telegram/qr/poll`. Read the start response (`201`), keep polling on `202`, and decode the token pair on `200`.
- [ ] Render QR code via ZXing `3.5.4` on a high-contrast white card (dark-mode safe).
- [ ] Read the Telegram deep link from the QR flow's `qrUrl` and wire an **Open in Telegram** button (`Intent.ACTION_VIEW`).
- [ ] Add a secondary tab/sheet for direct `X-Api-Key` or Bearer JWT sign-in.

**Acceptance Criteria**
1. **Unit (`MockWebServer`):** QR login transitions `Connecting → QrReady(deepLink) → Authenticated(token)` through `201`, `202`, and `200` HTTP responses and handles expiry and cancellation.
2. **Device Check:** Signing in via **Open in Telegram** or API Key persists the encrypted credential in Tink and routes automatically to the root folder.

---

### Day 4 — Folder Browsing, Downloads & End-to-End Verification

**Tasks**
- [ ] Delete `TeldriveClient.kt` and `Models.kt`.
- [ ] Create immutable domain models (`data/model/DriveItem.kt`, `FilePage.kt`) and mappers (`data/mapper/FileMapper.kt`) isolating generated OpenAPI DTOs inside `data/`.
- [ ] Implement `data/repository/FileRepository.kt` supporting Teldrive v2.0 opaque cursor pagination.
- [ ] Implement `core/network/manual/StreamDownloader.kt` streaming OkHttp `ResponseBody` (using `d=1`) directly into `MediaStore.Downloads` (`IS_PENDING` on API 29+) with Open/Share via `FileProvider`.
- [ ] Implement `feature/files/FilesScreen.kt` + `FilesViewModel.kt`: folder drill-down, breadcrumb/back navigation, infinite cursor scrolling, pull-to-refresh, tap-to-download on files, and a minimal top-bar menu (Sign Out / Change Server).

**Acceptance Criteria (MVP-0 Ship Gate)**
1. **Unit (`MockWebServer`):** `FileRepository` paginates 2+ cursor pages with zero duplicate items.
2. **Live Device E2E (against Teldrive `v2.0.14`):** Fresh install → enter server URL → sign in via Telegram deep link (or API key) → drill into nested folders & navigate back → download a file to Android `Downloads` and open it → kill & relaunch app (stays signed in) → revoke session on server (auto-routes back to Login).

---

## 4. Downstream Phases (Post MVP-0)

### Phase 1.5 — Browsing Polish & File Mutations (Days 5–6)
* **Files:** Expand `feature/files/` + add `feature/settings/SettingsScreen.kt`.
* **Scope:** Debounced search, sort controls (natural name, date, size), multi-select category filter chips, create folder, rename, move, delete (with confirmation), file details bottom sheet, Coil `3.6.3` authenticated image thumbnails & full-screen preview, and basic Settings (server version, theme/dynamic color, sign out).
* **Tests:** Unit tests for mutation repository calls and error mapping; device check for thumbnail loading and CRUD refresh.

### Phase 2 — Background Transfers & Share Sheet (Days 7–9)
* **Files:** `core/network/manual/ChunkedUploadClient.kt`, `data/worker/UploadWorker.kt`, `DownloadWorker.kt`, `feature/transfers/TransfersScreen.kt`, `AndroidManifest.xml` (`ACTION_SEND` / `ACTION_SEND_MULTIPLE`).
* **Scope:** `WorkManager 2.12.0` foreground workers (`foregroundServiceType="dataSync"`), streaming `ContentResolver` `Uri` chunked uploads (flat heap), server-required encryption check, `/users/channels` default channel picker & pre-upload guard, upload receipt handling, exponential backoff on `429`/`502`, cooperative cancellation, Transfers monitor screen, and Android Share Sheet intake. Stamp `profileId` into `InputData` and work tags.
* **Tests:** `MockWebServer` tests for chunk slicing, `429` retry, cancellation, and `ChannelNotConfigured` guard; device E2E sharing a 200 MB+ file from Gallery and locking the screen mid-upload.

### Phase 3 — Multi-Profile, Auto LAN/Remote, TOFU & Proxy Headers (Days 10–12)
* **Files:** `core/network/EndpointResolver.kt`, `TlsTrustManagerFactory.kt`, `ProfileHttpClientFactory.kt`, `EndpointHeadersInterceptor.kt`, `feature/profiles/ProfileSwitcherSheet.kt`, `ProfileEditorScreen.kt`.
* **Scope:** Multi-profile switching (`activeProfileId` teardown resets Nav3 stack while keeping background `WorkManager` jobs pinned to their origin `profileId`); `ConnectivityManager.NetworkCallback` + 1.5s LAN `GET /health/live` probe (zero location permission); per-endpoint TOFU SHA-256 cert pinning + custom PEM CA; per-endpoint custom reverse-proxy headers (Cloudflare Access / Basic Auth) with `Authorization` collision warning; request-tagged `ProfileRequestTag(profileId)` `401` isolation; URL-independent Coil cache keys (`"$profileId:$fileId:$updatedAt"`).
* **Tests:** `MockWebServer` tests for LAN-to-Remote fallback, scoped `401` during profile switch, per-endpoint header isolation, and TOFU fingerprint mismatch rejection; device E2E uploading on Profile A over Wi-Fi → switching UI to Profile B → toggling off Wi-Fi for cellular failover.

### Phase 4 — Release Hardening & `v0.3+` (Post-MVP)
* Signed R8 release workflow (`.github/workflows/release.yml`) + Obtainium APK naming + `SHA256SUMS.txt` + `fastlane/metadata/android/en-US/` for F-Droid.
* Weekly `.github/workflows/upstream-openapi-sync.yml` checking `tgdrive/teldrive` for `openapi/teldrive.openapi.yaml` drift.
* `Media3` (`ExoPlayer`) video/audio streaming (`Range` requests + audio/subtitle tracks), Room offline directory cache keyed by `(profileId, fileId)`, share-link management, and Android `DocumentsProvider` (SAF).

---

## 5. Non-Negotiable Agent Guardrails

1. **No `EncryptedSharedPreferences`:** Always use `DataStore 1.3.0` + `datastore-tink:1.3.0` + `tink-android:1.24.0`.
2. **No AGP 9 Plugin Conflict:** Never apply `org.jetbrains.kotlin.android` alongside AGP `9.5.3`.
3. **No Generated DTOs Outside `data/`:** Map OpenAPI DTOs to domain models inside `data/mapper/`.
4. **No Heap Buffering of Large Files:** Never call `.readBytes()` on upload URIs or download streams.
5. **No Global Trust-All SSL:** Scope all custom TLS trust strictly per endpoint via `TlsTrustConfig`.
6. **No Location Permission for LAN Detection:** Use `ConnectivityManager` + timed LAN probing.
7. **No Play Services Dependencies:** Keep the dependency tree 100% FOSS for F-Droid.