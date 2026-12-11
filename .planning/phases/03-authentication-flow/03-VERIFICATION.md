---
phase: 03-authentication-flow
verified: 2026-12-11
status: human_needed
code_head: 39b02cb10acd02174d029bab5839c4df06a3261d
automated_tests: 97
automated_failures: 0
automated_skips: 0
---

# Phase 3 Authentication Verification

GitHub Actions passed OpenAPI verification and generation, generated Kotlin compilation, ktfmt, Android lint, the FOSS dependency check, 97 JVM tests, and debug APK assembly at `39b02cb`. Unit tests recorded zero failures and skips. [GitHub Actions run 48838897164](https://github.com/MNDL-27/teldrive-android/actions/runs/48838897164)

| Requirement | Automated evidence | Device evidence pending |
|---|---|---|
| AUTH-01 | `ModernAuthRepositoryTest` covers HTTP 201 start, 202 pending, 200 tokens, QR rotation, expiry, cancellation, and 2FA. `LoginViewModelTest` verifies explicit start and encrypted persistence after approval. | Telegram app handoff and QR scanning. |
| AUTH-02 | Repository and ViewModel tests verify the exact API key or Bearer header, reject unverified credentials, and persist a verified credential. | Sign-in with live credentials on a modern server. |
| AUTH-03 | Container tests verify a single shared refresh, blocked refresh redirects, persistence of a rotated token pair, and rejection of a late refresh after sign-out. Session and navigation tests cover returning to Login after a revoked credential and keeping the saved profile. | Live revocation, refresh, sign-out, and server reset. |
| LEGACY-02 | The WebSocket fixture covers QR rotation, wrong-password recovery on the same socket, cancellation, disconnect, complete session exchange, and rejection of unsafe cookies. Container and interceptor tests verify header redaction, origin and API-family isolation, and profile changes during an exchange. | Telegram approval, restart persistence, and re-authentication on Teldrive 1.8.3. |

Device checks also cover the sensitive clipboard preview, light and dark QR contrast, rotation, keyboard insets, and large text. The signed APK publishes after successful CI on `main`. [Device acceptance checklist](03-UAT.md)
