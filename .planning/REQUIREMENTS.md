# Requirements: Teldrive Android

**Defined:** 2026-12-12 (v0.3.0 carried over from the completed v0.2.0 set; see `.planning/milestones/v0.2.0-REQUIREMENTS.md`)
**Core Value:** Secure, reliable, self-hosted Teldrive access from Android — set up once, browse and download anywhere.

## v0.3.0 Requirements (Browsing Polish & File Mutations)

Requirements for v0.3.0. Each maps to a roadmap phase.

### Browsing Polish & Mutations

- [ ] **FILES-04**: Debounced search, sort controls (natural name, date, size), and multi-select category filter chips.
- [ ] **FILES-05**: Create folder, rename, move, and delete with confirmation.
- [ ] **FILES-06**: File details bottom sheet (MIME type, exact size, encryption status, updated timestamp, storage channel).
- [ ] **FILES-07**: Coil 3 authenticated thumbnails and full-screen zoomable image preview with URL-independent cache keys.
- [ ] **SETTINGS-01**: Settings screen with server version, active route, theme/dynamic color, cache clearing, and sign-out.

## Future Requirements (v0.4.0+)

Deferred from v0.3.0 but captured so they are not lost.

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
| FILES-04 | Phase 1 (v0.3.0) | Implemented (147 automated tests green), device UAT pending |
| FILES-06 | Phase 1 (v0.3.0) | Implemented, device UAT pending |
| SETTINGS-01 | Phase 1 (v0.3.0) | Implemented, device UAT pending |
| FILES-05 | Phase 2 (v0.3.0) | Pending |
| FILES-07 | Phase 3 (v0.3.0) | Pending |
