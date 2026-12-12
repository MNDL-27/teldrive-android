---
phase: 03-authentication-flow
plan: "03"
status: complete
requirements: [LEGACY-02, AUTH-03]
---

# Phase 3 Plan 03 — Legacy Authentication

Teldrive 1.8.3 uses one WebSocket for QR rotation and two-step verification. A successful frame forwards the original seven-field session payload to the HTTP login endpoint and parses the `access_token` cookie. The exchange and cookie stay bound to the selected server.

Session verification probes the protected files endpoint before reading optional account metadata. A 401 clears the matching credential and preserves the saved server. Explicit logout uses the captured profile and cookie.

- Implementation commit `66390f4`.
- [GitHub Actions 48835812911](https://github.com/MNDL-27/teldrive-android/actions/runs/48835812911) passed the full gate. MockWebServer covers rotation, 2FA retry, cancellation, disconnect, malformed cookies, redirect handling, profile changes during exchange, and 401 recovery.
- Live Telegram sign-in remains in Phase 3 device acceptance testing.
