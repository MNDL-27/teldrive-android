---
status: partial
phase: 04-folder-browsing-downloads-e2e
source: [04-VERIFICATION.md]
---

# Phase 4 Device Acceptance Tests

Use the signed GitHub prerelease whose commit includes Phase 4. Publishing requires a successful CI run on `main`. [GitHub prereleases](https://github.com/MNDL-27/teldrive-android/releases)

Signed prerelease for this checklist: **`0.2.0.65-debug`** (target commit `51b2bba` on `main`; [release page](https://github.com/MNDL-27/teldrive-android/releases/tag/0.2.0.65-debug), [direct APK](https://github.com/MNDL-27/teldrive-android/releases/download/0.2.0.65-debug/app-debug.apk); automated evidence at code head `3e434b9`, run 48876749652, re-verified on `main` in run 48877459720). Install it over `0.2.0.34-debug` (same signing key).

## Current Test

number: 1
name: Modern (2.0.14+) browsing, download, and session lifecycle
expected: |
  Fresh sign-in opens a browsable root; nested folders, pagination, refresh, download, and open/share all work; kill/relaunch keeps the session.
awaiting: none — phase closed by maintainer decision on 2026-12-12; tests 1, 3, and 4 deferred and tracked as GitHub issues if encountered

## Tests

### 1. Modern server E2E

Install the prerelease, connect to a Teldrive 2.0.14+ server, and sign in (phone code / QR / API key / Bearer as available). Browse the root, drill into a nested folder, use breadcrumbs and system Back, scroll to load a second page (no duplicate rows), pull to refresh. Tap a file: confirm the action sheet opens with details; download a small file (progress + percent; cancel once and re-download), then use **Open** and **Share** from the row/sheet and confirm the file is in Android Downloads. Force-stop and relaunch: the session restores to Files. Revoke the session on the server and tap **Verify session**: sign-in returns with the saved server. Sign out (server URL kept), sign back in, then Change server → Reset server → back to setup.

expected: Every step works on the Modern flow; downloads land in Downloads and open/share correctly; session persistence, revocation, sign-out, and reset behave as in Phase 3.

result: [deferred] No Teldrive 2.0.14+ server is available to the maintainer. Deferred by maintainer decision when closing Phase 4 on 2026-12-12; report any modern-server browsing/download problem as a GitHub issue. (Modern paths remain MockWebServer-verified.)

### 2. Legacy 1.8.3 E2E (incl. offset-quirk + phone-code regression)

Repeat the browsing/download flow against the 1.8.3 server (sign in via **Phone code** tab on the same device as Telegram, as in Phase 3). Specifically confirm: (a) the first entry of the root listing is visible (upstream page-offset quirk check from `04-RESEARCH.md` Pitfall 3); (b) loading page 2 shows no missing or duplicated boundary entry; (c) a small known file downloads byte-identical and opens.

expected: Legacy root/nested browsing, multi-page loading without missing/duplicated boundary entries, streamed download completes correctly, and phone-code sign-in still survives switching to Telegram.

result: [passed] On 2026-12-12 with signed prerelease `0.2.0.70-debug`: root listing loads on the live 1.8.3 server (the earlier load failure on `0.2.0.65-debug` was the phone on mobile data with the LAN server unreachable — not a code path difference, listing code was unchanged between builds), **Verify session** reports the session active, and the maintainer confirmed the instructed flow works fine on device (nested folder browse, file action sheet download, open/share, pull-to-refresh). Phone-code sign-in regression was already passed on this device/server in Phase 3 (`0.2.0.34-debug`). Multi-page boundary behavior beyond the first page was not separately exercised (root fit the first page on this server).

### 3. API 26–28 download fallback

On an Android 8–10 (API 26–28) device or emulator: sign in, tap **Download** on a file, grant the storage permission when prompted, and confirm progress/completion; deny the permission once and confirm the inline denied message with no partial file left in Downloads; open/share the completed file (FileProvider path).

expected: Permission prompt appears at download time only; granted → file lands in Downloads and opens/shares; denied → inline error, no partial file.

result: [deferred] No API 26–28 device is available (maintainer device is current-Android). Deferred by maintainer decision when closing Phase 4 on 2026-12-12; report any legacy-Android download problem as a GitHub issue. (Fallback code path is compile/lint/unit-verified.)

### 4. Layout and lifecycle

Rotate during a download (progress continues or cancels cleanly — never a corrupt completed file), rotate with the action sheet open (sheet state survives), and browse at 200% font scale in light and dark themes with the keyboard unaffected (no text fields on this screen). Confirm rows/actions remain reachable and breadcrumb segments remain tappable.

expected: No state loss beyond the documented sheet/navigation resets; no corrupt downloads after rotation; list remains usable at 200% font in both themes.

result: [deferred] Not exercised as a formal pass before phase close. Deferred by maintainer decision when closing Phase 4 on 2026-12-12; report layout/lifecycle problems as a GitHub issue.

## Summary

total: 4
passed: 1
partial: 0
deferred: 3
issues: 0
pending: 0
skipped: 0
blocked: 0

Phase 4 was closed by maintainer decision on 2026-12-12 (open-source project: remaining device-only checks are deferred, not passed — file a GitHub issue if any misbehave in the wild). Test 2 (legacy 1.8.3 browsing/download E2E) passed on device; tests 1 (modern server), 3 (API 26–28 fallback), and 4 (layout/lifecycle) are deferred with the reasons recorded per test.
