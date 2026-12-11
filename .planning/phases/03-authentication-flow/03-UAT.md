---
status: testing
phase: 03-authentication-flow
source: [03-VERIFICATION.md]
---

# Phase 3 Device Acceptance Tests

Use the signed GitHub prerelease whose commit includes Phase 3. Publishing requires a successful CI run on `main`. [GitHub prereleases](https://github.com/MNDL-27/teldrive-android/releases)

## Current Test

number: 1
name: Teldrive 1.8.3 Telegram sign-in and re-authentication
expected: |
  Sign-in starts on tap, survives switching to Telegram, and opens Files after approval.
  A revoked session returns to sign-in with the saved server address and an expiry notice.
awaiting: signed prerelease and device feedback

## Tests

### 1. Teldrive 1.8.3 Telegram sign-in and re-authentication

Open the saved 1.8.3 profile. Tap **Sign in with Telegram**. Without scrolling, the **Telegram on this device?** section and **Open in Telegram** button appear above the QR code — tap **Open in Telegram**. Confirm the sign-in and return to Teldrive. If the account uses Two-Step Verification, enter the Telegram cloud password. Force-stop and reopen Teldrive offline, then reconnect and tap **Verify session**. Revoke the session on the server and tap **Verify session** again. Sign in again and try both **Sign out** and **Change server**.

expected: The legacy screen offers Telegram sign-in. Approval opens Files, an offline relaunch restores Files, and verification confirms the active session. Revocation returns to sign-in with **Session expired — sign in again** and the same server. Sign-out keeps the server address. Confirming **Reset server** returns to the setup screen.

result: [pending]

### 2. Teldrive 2.0.14+ Telegram, API key, and Bearer JWT

Connect to a modern server. Try Telegram approval by deep link or by scanning the displayed QR. Use **Key or Token** to submit a rejected credential, then try both valid **API Key** and **Bearer JWT** credentials. Verify the active session. Exercise a refreshable expired access token and then a revoked session or invalid refresh token.

expected: Both sign-in tabs work. A rejected credential leaves its form editable. Valid credentials open Files and persist across process death. A successful refresh keeps the session active. A failed refresh returns to sign-in with the saved profile.

result: [pending]

### 3. Telegram link fallback

Use a device or Android profile without Telegram. Start QR sign-in and tap **Open in Telegram**. Tap **Copy login link** (always shown under the QR code).

expected: The QR stays visible and the screen shows the missing-app notice and **Login link copied**. Android 13+ masks the sensitive clipboard preview.

result: [pending]

### 4. Layout and lifecycle

Check the QR in light and dark themes. Rotate during QR approval, while editing the two-step password, and while editing a personal credential. Test the fields with the keyboard open in landscape and at 200% font scale. Rotate again after a session expiry notice appears.

expected: The QR remains scannable. Rotation retains the active step, entered values, and expiry notice. The form and actions remain reachable with the keyboard open and text enlarged.

result: [pending]

## Summary

total: 4
passed: 0
issues: 0
pending: 4
skipped: 0
blocked: 0
