---
status: testing
phase: 02-storage-session-gate-server-setup
source: [02-VERIFICATION.md]
started: 2026-12-06T14:54:34Z
updated: 2026-12-06T16:23:19Z
---

# Phase 02 User Acceptance Tests

Install `app-debug.apk` from the latest versioned GitHub prerelease and open **Teldrive Debug**. If you installed an older prerelease with a commit SHA tag or a locally signed build, uninstall it before switching channels. Uninstalling clears the app’s local data. [GitHub Releases](https://github.com/MNDL-27/teldrive-android/releases) · [Signing conflict investigation](../../debug/phase-02-apk-signing-conflict.md)

For local builds signed with the same debug key as the installed copy, use `adb install -r app/build/outputs/apk/debug/app-debug.apk`.

## Current Test

number: 2
name: Large text, keyboard, TalkBack, and rotation
expected: |
  The whole form and actions are reachable. TalkBack reads feedback before its action and announces Cancel connection check. URL text and pending decisions survive rotation, and the probe runs once per attempt.
awaiting: user response

## Tests

### 1. Live setup, edits, and offline restoration

Install the Phase 2 debug APK on Android API 26 or later. Connect to a Teldrive 2.0.14+ server, check the saved URL and version, try Change server and Back, then save an edit. Relaunch after stopping the app with the network offline. Check the public HTTP consent card before continuing with a server that uses public HTTP.

expected: The first setup and successful edit show the saved URL on Login. Back discards pending changes. Relaunch restores Login without a Setup flash or a network request.
result: blocked
blocked_by: server
reason: "The test server reports Teldrive 1.8.3 at /api/version and returns HTTP 404 at /api/health/live. Retry with a Teldrive 2.0.14 or newer server."

### 2. Large text, keyboard, TalkBack, and rotation

Set font scale to 200%, rotate to landscape, and open the URL keyboard. Scroll through setup, trigger validation and warning states, and use TalkBack. Rotate during an edit and while a warning is pending.

expected: The whole form and actions are reachable. TalkBack reads feedback before its action and announces Cancel connection check. URL text and pending decisions survive rotation, and the probe runs once per attempt.
result: [pending]

### 3. Cold start and adaptive icon

Cold-launch from a launcher in light and dark mode. Check circular and rounded masks, including themed icons on Android 13 and later.

expected: The launch window uses the matching light or dark background, and the white mark fits the launcher masks and is recognizable as a monochrome icon.
result: [pending]

### 4. Android Keystore credential write and recovery

When a real login flow or a device fixture can write a credential, persist one on a physical device, restart, then invalidate the wrapped keyset and restart again.

expected: The credential survives a normal restart. Invalidated keys leave the saved server URL intact and return to Login, with no crash or plaintext credential on disk.
result: [pending]

## Summary

total: 4
passed: 0
issues: 0
pending: 3
skipped: 0
blocked: 1

## Gaps
