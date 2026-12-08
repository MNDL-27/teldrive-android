# Phase 03: Authentication Flow - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-12-08T19:42:00+05:30
**Phase:** 03-authentication-flow
**Areas discussed:** Login screen layout & entry flow, QR lifecycle, deep link & 2FA prompt, API key & Bearer JWT verification, Legacy 1.8.3 WebSocket QR behavior

---

## Login screen layout & entry flow

| Option | Description | Selected |
|--------|-------------|----------|
| Segmented tabs (Telegram / Key or Token) | Clean separation matching Modern auth paths | ✓ |
| Single page with expandable Key/Token section | Keeps Telegram primary without tabs | |
| You decide | Let Claude choose | |

**User's choice:** Segmented tabs (Telegram / Key or Token)
**Notes:** Applied to `ServerApiFamily.Modern` (`2.0.14+`).

| Option | Description | Selected |
|--------|-------------|----------|
| Tap "Sign in with Telegram" to start QR | Avoids opening WebSocket/QR flows when user wants API key or Change server | ✓ |
| Auto-start QR on screen entry | Shows QR code and Open in Telegram immediately without an extra tap | |
| You decide | Let Claude choose | |

**User's choice:** Tap "Sign in with Telegram" to start QR
**Notes:** Prevents idle QR/WebSocket churn on screen entry.

| Option | Description | Selected |
|--------|-------------|----------|
| Show QR code + Open in Telegram together | Works for both single-device deep link and scanning from another phone | ✓ |
| Open in Telegram primary with collapsible QR | Keeps phone layout compact until QR is needed | |
| You decide | Let Claude choose | |

**User's choice:** Show QR code + Open in Telegram together
**Notes:** Covers both single-device deep linking and secondary-device scanning.

| Option | Description | Selected |
|--------|-------------|----------|
| Telegram QR only on 1.8.3 | Matches LEGACY-02 and avoids exposing an unsupported API-key tab on 1.8.3 | ✓ |
| Telegram QR plus pasted Bearer/session token fallback | Useful if Telegram QR cannot complete on-device | |
| You decide | Let Claude choose | |

**User's choice:** Telegram QR only on 1.8.3
**Notes:** Keeps `1.8.3` login surface focused on `LEGACY-02`.

---

## QR lifecycle, deep link & 2FA prompt

| Option | Description | Selected |
|--------|-------------|----------|
| Inline 2FA password step | Prompts for Telegram cloud password when server signals password_required / 1.8.3 2FA | ✓ |
| Skip 2FA in Phase 3 | Show an error telling 2FA users to sign in with an API key/JWT on Modern servers | |
| You decide | Let Claude choose | |

**User's choice:** Inline 2FA password step
**Notes:** Covers both Modern `password_required` and Legacy `1.8.3` 2FA messages.

| Option | Description | Selected |
|--------|-------------|----------|
| Stop with inline Retry / New QR action | Prevents background session churn and lets user retry on demand | ✓ |
| Auto-refresh QR once/periodically on expiry | Regenerates a new QR code automatically while screen stays open | |
| You decide | Let Claude choose | |

**User's choice:** Stop with inline Retry / New QR action
**Notes:** User triggers regeneration manually on expiry/timeout.

| Option | Description | Selected |
|--------|-------------|----------|
| Show inline notice + Copy login link action | Covers missing Telegram app without losing the QR code | ✓ |
| Show inline notice to scan QR from another device only | No Copy link button | |
| You decide | Let Claude choose | |

**User's choice:** Show inline notice + Copy login link action
**Notes:** Provides resilient fallback when no Telegram client handles `tg://login`.

---

## API key & Bearer JWT verification

| Option | Description | Selected |
|--------|-------------|----------|
| Explicit API Key vs Bearer JWT toggle | Guarantees exact X-Api-Key vs Authorization header without guessing token format | ✓ |
| Auto-detect Bearer JWT by 3-part dot format, otherwise API Key | Fewer taps when pasting standard JWTs | |
| You decide | Let Claude choose | |

**User's choice:** Explicit API Key vs Bearer JWT toggle
**Notes:** Unambiguous header mapping (`X-Api-Key` vs `Authorization: Bearer`).

| Option | Description | Selected |
|--------|-------------|----------|
| Verify via GET /v1/me before saving | Shows invalid-credential or network errors inline on Login instead of bouncing through Files | ✓ |
| Save immediately without probing | Trusts user input and relies on Phase 4 API calls to reject invalid tokens | |
| You decide | Let Claude choose | |

**User's choice:** Verify via GET /v1/me before saving
**Notes:** Prevents saving invalid credentials or immediate Login→Files→401 bounce.

| Option | Description | Selected |
|--------|-------------|----------|
| Refresh once via POST /v1/auth/refresh on 401 when refreshToken exists, else clear and re-auth | Keeps TokenPair sessions alive while revoked refresh still returns to Login | ✓ |
| Immediate 401 re-auth without auto-refresh | Any 401 clears credentials immediately and defers refresh rotation to later | |
| You decide | Let Claude choose | |

**User's choice:** Refresh once via POST /v1/auth/refresh on 401 when refreshToken exists, else clear and re-auth
**Notes:** Preserves `TokenPair` longevity while still recovering cleanly to `NeedsAuth` when refresh fails or no refresh token exists.

---

## Legacy 1.8.3 WebSocket QR behavior

| Option | Description | Selected |
|--------|-------------|----------|
| Stop and show Retry | Prevents silently replacing the QR token the user may already be approving in Telegram | ✓ |
| Auto-reconnect with a fresh QR socket | Automatically restarts /api/auth/ws on disconnect | |
| You decide | Let Claude choose | |

**User's choice:** Stop and show Retry
**Notes:** Avoids swapping the active QR token out from under an in-progress Telegram confirmation.

| Option | Description | Selected |
|--------|-------------|----------|
| Keep WebSocket active while in Telegram | Only cancel on explicit Cancel, expiry, or leaving LoginScreen | ✓ |
| Cancel WebSocket when app leaves foreground | Requires scanning from another device only | |
| You decide | Let Claude choose | |

**User's choice:** Keep WebSocket active while in Telegram
**Notes:** Supports single-device "Open in Telegram" flow on Android.

| Option | Description | Selected |
|--------|-------------|----------|
| Add Sign out, Verify session, and Change server to FilesPlaceholderScreen | Enables testing sign-in and 401 re-auth on device before Phase 4 | ✓ |
| Keep FilesPlaceholderScreen static until Phase 4 | Verify 401 via JVM tests only in Phase 3 | |
| You decide | Let Claude choose | |

**User's choice:** Add Sign out, Verify session, and Change server to FilesPlaceholderScreen
**Notes:** Matches Phase 2's placeholder UAT philosophy so Phase 3 can be tested end-to-end on physical devices before Phase 4 lands.

---

## Claude's Discretion

Exact Kotlin class/package decomposition under `core/network/`, `data/`, and `feature/auth/`, QR polling intervals and OkHttp WebSocket timeouts, and visual styling details (to be formalized in `03-UI-SPEC.md`).

## Deferred Ideas

- Phone-number SMS/OTP login (`/v1/auth/telegram/start` + `verify-code`)
- Full file browser, breadcrumbs, pagination, and downloads (Phase 4)
- Multi-profile switcher and per-profile request-tag isolation (`v0.5.0`)
