---
status: partial
phase: 03-authentication-flow
source: [03-VERIFICATION.md]
---

# Phase 3 Device Acceptance Tests

Use the signed GitHub prerelease whose commit includes Phase 3. Publishing requires a successful CI run on `main`. [GitHub prereleases](https://github.com/MNDL-27/teldrive-android/releases)

## Current Test

number: 1
name: Teldrive 1.8.3 Telegram sign-in and re-authentication
expected: |
  Phone-code sign-in sends a code into Telegram on this device, survives switching to Telegram to read it, and opens Files after the code (and cloud password, if asked) is entered.
  A revoked session returns to sign-in with the saved server address and an expiry notice.
awaiting: none — phase closed by maintainer decision on 2026-12-12; the remainder of test 1 and tests 2–4 are deferred and will be tracked as GitHub issues if encountered in the wild

## Tests

### 1. Teldrive 1.8.3 Telegram sign-in and re-authentication

Open the saved 1.8.3 profile. On the **Phone code** tab, enter your Telegram number with country code (spaces are OK) and tap **Send login code**. Switch to Telegram, read the login code, return to Teldrive, and enter it. First submit a wrong code and confirm the inline rejection, then the latest code. If the account uses Two-Step Verification, enter the Telegram cloud password. Force-stop and reopen Teldrive offline, then reconnect and tap **Verify session**. Revoke the session on the server and tap **Verify session** again. Sign in again (phone code) and try both **Sign out** and **Change server**. Optionally also try QR sign-in by scanning the code with Telegram on another device — note Telegram refuses to approve a QR/link login from the same device it is installed on, so do not use a login link for approval there.

expected: The legacy screen offers QR and phone-code sign-in. A correct code (and password, when asked) opens Files, an offline relaunch restores Files, and verification confirms the active session. Revocation returns to sign-in with **Session expired — sign in again** and the same server. Sign-out keeps the server address. Confirming **Reset server** returns to the setup screen.

result: [partial] Phone-code sign-in on 1.8.3 from the same device as Telegram passed on 2026-12-12 (signed prerelease 0.2.0.34-debug, commit 9c7b8c3): the session survived switching to Telegram to read the code and the Files screen reported the session active. Wrong-code rejection, two-step verification (if enabled), offline relaunch, revocation, Sign out, and Change server remain pending.

### 2. Teldrive 2.0.14+ Telegram, API key, and Bearer JWT

Connect to a modern server. On the **Phone code** tab, request a code for your number, submit a wrong code, then the latest code (plus the cloud password if asked). Try scanning the displayed QR with Telegram on another device. Use **Key or Token** to submit a rejected credential, then try both valid **API Key** and **Bearer JWT** credentials. Verify the active session. Exercise a refreshable expired access token and then a revoked session or invalid refresh token.

expected: All sign-in tabs work. A rejected code or credential leaves its form editable. Valid sign-ins open Files and persist across process death. A successful refresh keeps the session active. A failed refresh returns to sign-in with the saved profile.

result: [deferred] No Teldrive 2.0.14+ server was available for this check. Deferred by maintainer decision when closing Phase 3 on 2026-12-12; report any modern-server sign-in problem as a GitHub issue.

### 3. Telegram link fallback

Use a device or Android profile without Telegram. Start QR sign-in and tap **Open Telegram QR scanner**. Tap **Copy login link** (always shown under the QR code).

expected: The QR stays visible and the screen shows the missing-app notice and **Login link copied**. Android 13+ masks the sensitive clipboard preview. On a device with Telegram, **Open Telegram QR scanner** opens Telegram's own QR-login scanner (it cannot approve from a link on the same device; use phone code there).

result: [deferred] Not exercised on a Telegram-less device or profile. Deferred by maintainer decision when closing Phase 3 on 2026-12-12; report problems as a GitHub issue.

### 4. Layout and lifecycle

Check the QR in light and dark themes. Rotate during QR approval, while editing the two-step password, and while editing a personal credential. Test the fields with the keyboard open in landscape and at 200% font scale. Rotate again after a session expiry notice appears.

expected: The QR remains scannable. Rotation retains the active step, entered values, and expiry notice. The form and actions remain reachable with the keyboard open and text enlarged.

result: [deferred] Rotation, keyboard, and 200% font-scale checks were not exercised as a formal pass. Deferred by maintainer decision when closing Phase 3 on 2026-12-12; report problems as a GitHub issue.

## Summary

total: 4
passed: 0
partial: 1
deferred: 3
issues: 0
pending: 0
skipped: 0
blocked: 0

Phase 3 was closed by maintainer decision on 2026-12-12 (open-source project: remaining device-only checks are deferred, not passed — file a GitHub issue if any of them misbehave in the wild). Test 1's core path — same-device phone-code sign-in on Teldrive 1.8.3 surviving a switch to Telegram — passed on device; its offline-relaunch, revocation, sign-out, and change-server remainder is deferred with tests 2–4.
