# Requirements: Teldrive Android

**Defined:** 2026-12-02
**Core Value:** Secure, reliable, self-hosted Teldrive access from Android — set up once, browse and download anywhere.

## v0.2.0 Requirements (MVP-0)

Requirements for MVP-0. Each maps to a roadmap phase.

### Toolchain & Architecture

- [x] **TOOL-01**: Build/CI pipeline runs OpenAPI generation, formatting, lint, unit tests, and a debug APK on JDK 17.
- [x] **ARCH-01**: OpenAPI-generated APIs and DTOs remain behind the `data/` boundary. Feature, navigation, and other handwritten app code outside `data/` cannot reference generated types.
- [ ] **ARCH-02**: Credentials are stored via DataStore + Tink AEAD keyed by `profileId`; `EncryptedSharedPreferences` is not used.

- [ ] **ARCH-03**: The file repository maps generated DTOs to immutable domain models inside `data/` before returning results to callers.

### Setup & Session

- [ ] **SETUP-01**: User can add a Teldrive server with normalized URL input, a `GET /health/live` compatibility probe using the response's `version` field, and warnings for incompatible versions or cleartext remote HTTP.
- [ ] **SETUP-02**: The server profile persists across app restarts and process death.
- [ ] **LEGACY-01**: User can add a Teldrive 1.8.3 server. The app detects it via `GET /api/version` when the modern health route is missing and persists the selected API family across offline restarts. Switching API family at the same URL clears the old session.
- [ ] **SESSION-01**: Session persists across app restart; sign-out clears credentials; change-server resets the saved profile.

### Authentication

- [ ] **AUTH-01**: User can sign in by scanning a QR code or opening a `tg://login` deep link in Telegram, using HTTP QR start and poll at `/v1/auth/telegram/qr/start` and `/v1/auth/telegram/qr/poll`. The UI waits on `202 Accepted` and completes login on `200 OK` with a token pair.
- [ ] **AUTH-02**: User can sign in directly with an `X-Api-Key` or Bearer JWT.
- [ ] **AUTH-03**: A `401` clears only the tagged profile's credential and returns the UI to sign-in while preserving the server profile.
- [ ] **LEGACY-02**: User can sign in to Teldrive 1.8.3 with Telegram QR via its WebSocket flow. The app encrypts the resulting session, limits it to the selected profile and origin, and recovers from expiration or cancellation.

### Files & Downloads

- [ ] **FILES-01**: User can browse root and nested folders with breadcrumbs and back navigation.
- [ ] **FILES-02**: File listings support opaque cursor pagination and pull-to-refresh without duplicate items.
- [ ] **FILES-03**: User can download a file to Android Downloads and open/share it via `FileProvider`.
- [ ] **LEGACY-03**: User can browse root and nested folders and stream downloads from a Teldrive 1.8.3 server using its page-based listings and authenticated download route.

## Future Requirements (v0.3.0+)

Deferred from MVP-0 but captured so they are not lost.

### Browsing Polish & Mutations

- **FILES-04**: Debounced search, sort controls (natural name, date, size), and multi-select category filter chips.
- **FILES-05**: Create folder, rename, move, and delete with confirmation.
- **FILES-06**: File details bottom sheet (MIME type, exact size, encryption status, updated timestamp, storage channel).
- **FILES-07**: Coil 3 authenticated thumbnails and full-screen zoomable image preview with URL-independent cache keys.
- **SETTINGS-01**: Settings screen with server version, active route, theme/dynamic color, cache clearing, and sign-out.

### Background Transfers & Share Sheet

- **TRANSFER-01**: WorkManager foreground chunked uploads from `ContentResolver` URIs with flat heap usage.
- **TRANSFER-02**: WorkManager downloads with progress notifications, cancellation, and open/share actions.
- **TRANSFER-03**: Transfers screen backed by WorkManager state across all profiles.
- **TRANSFER-04**: Android Share Sheet (`ACTION_SEND` / `ACTION_SEND_MULTIPLE`) intake with destination picker.
- **TRANSFER-05**: Upload channel guard and default Telegram channel picker via `/users/channels`.

### Multi-Profile, LAN/Remote & Security

- **PROFILE-01**: Multiple saved profiles with a switcher and profile editor.
- **ROUTE-01**: Automatic LAN/remote failover via `ConnectivityManager` and a 1.5s LAN probe.
- **TLS-01**: Per-endpoint TOFU certificate pinning and custom PEM CA support.
- **PROXY-01**: Per-endpoint custom reverse-proxy headers with secret redaction and `Authorization` collision warnings.
- **AUTH-04**: Request-tagged `ProfileRequestTag(profileId)` so a stale 401 from Profile A never logs out Profile B.

### Release & Deep Integration

- **RELEASE-01**: Signed R8 release workflow with `SHA256SUMS.txt`, Obtainium APK naming, and F-Droid metadata.
- **RELEASE-02**: Weekly upstream OpenAPI drift-check workflow.
- **MEDIA-01**: Media3 video/audio streaming with `Range` requests and track selection.
- **CACHE-01**: Room offline directory cache keyed by `(profileId, fileId)`.
- **SHARE-01**: Public share-link creation, expiration/password configuration, and revocation.
- **SAF-01**: Android `DocumentsProvider` integration.
- **BACKUP-01**: Scheduled background folder/camera backup with Wi-Fi and charging constraints.
- **LOCK-01**: Optional biometric/device-credential app lock.

## Out of Scope

Explicitly excluded from the project.

| Feature | Reason |
|---------|--------|
| Google Play Services, Firebase, proprietary analytics | Violates the FOSS/F-Droid distribution goal. |
| `EncryptedSharedPreferences` | Deprecated for this use; DataStore + Tink is the chosen path. |
| Global trust-all SSL or disabled hostname verification | Security regression; custom trust must be per endpoint and explicitly approved. |
| Location permission for LAN detection | Use `ConnectivityManager` + timed LAN probing; no location permission. |
| Multi-profile UI, LAN/remote failover, TOFU, proxy headers in MVP-0 | Deferred to v0.5.0 to protect the four-day vertical slice. |
| WorkManager chunked uploads in MVP-0 | Deferred to v0.4.0; uploads are not part of the first end-to-end slice. |
| Media streaming, offline cache, shares, DocumentsProvider in MVP-0 | Deferred to v1.0.0. |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| TOOL-01 | Phase 1 | Complete |
| ARCH-01 | Phase 1 | Complete |
| SETUP-01 | Phase 2 | Pending |
| SETUP-02 | Phase 2 | Pending |
| ARCH-02 | Phase 2 | Pending |
| LEGACY-01 | Phase 02.1 | Pending |
| AUTH-01 | Phase 3 | Implemented; modern-server device UAT deferred at phase close (2026-12-12), track via GitHub issues |
| AUTH-02 | Phase 3 | Implemented; modern-server device UAT deferred at phase close (2026-12-12), track via GitHub issues |
| AUTH-03 | Phase 3 | Implemented; live revocation/refresh device UAT deferred at phase close (2026-12-12), track via GitHub issues |
| LEGACY-02 | Phase 3 | Implemented; same-device phone-code sign-in passed on device (2026-12-12, `0.2.0.34-debug`), remaining device checks deferred, track via GitHub issues |
| ARCH-03 | Phase 4 | Implemented (automated evidence + architecture guard) |
| FILES-01 | Phase 4 | Implemented; legacy device E2E passed 2026-12-12, modern-server device UAT deferred (no modern server) |
| FILES-02 | Phase 4 | Implemented; legacy device E2E passed 2026-12-12, modern-server device UAT deferred (no modern server) |
| FILES-03 | Phase 4 | Implemented; legacy device E2E passed 2026-12-12, modern/API 26–28 device UAT deferred |
| SESSION-01 | Phase 4 | Implemented; legacy device evidence passed (verify/sign-in persistence), modern/revocation device UAT deferred |
| LEGACY-03 | Phase 4 | Implemented; device E2E passed 2026-12-12 (0.2.0.70-debug) |

**Coverage:**
- v0.2.0 requirements: 16 total
- Mapped to phases: 16
- Unmapped: 0

---
*Requirements defined: 2026-12-02*
*Last updated 2026-12-07 to add support for Teldrive 1.8.3.*
