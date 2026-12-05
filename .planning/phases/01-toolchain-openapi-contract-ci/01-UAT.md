---
status: testing
phase: 01-toolchain-openapi-contract-ci
source: [01-VERIFICATION.md]
started: 2026-12-05T00:00:00Z
updated: 2026-12-06T00:55:00Z
---

## Current Test

number: 1
name: CI debug APK launches to the setup screen
expected: |
  Download `app-debug.apk` from GitHub Pre-release `Teldrive Android @ 42205a8`
  (https://github.com/MNDL-27/teldrive-android/releases/tag/42205a8, built by
  verified CI run 47559402538), install it, and launch "Teldrive Debug".
  The setup screen shows the title "Teldrive Debug", version "0.2.0-debug",
  target "Teldrive v2.0.14+" and the Phase 2 notice. The edge-to-edge layout
  is correct against the status and navigation bars. System Back at Setup does
  not leave Setup. The setup screen is restored after rotating the device.
awaiting: user response

## Tests

### 1. CI debug APK launches to the setup screen
expected: Install the CI debug APK from GitHub Pre-release `Teldrive Android @ 42205a8` (https://github.com/MNDL-27/teldrive-android/releases/tag/42205a8 or `gh release download 42205a8 -p app-debug.apk`, then `adb install -r app-debug.apk`) and launch Teldrive Debug. The setup screen appears with title "Teldrive Debug", version "0.2.0-debug", target "Teldrive v2.0.14+" and the Phase 2 notice; the edge-to-edge layout is correct; system Back at Setup does not leave Setup; the setup screen is restored after rotating the device.
result: [pending]

### 2. Disposition of the `gradlew` artifact-metadata deviation
expected: The stale `01-01-PLAN.md` artifact literal `gradlew contains: GradleWrapperMain` is either amended in the plan artifact metadata to the Gradle 9.x bootstrap form, or the windows-ledger row 1 is waived citing the upstream byte-for-byte evidence. No edit is made to `gradlew` itself, because its upstream byte-for-byte SHA-256 pin is the higher-priority contract enforced by CI.
result: [pending]

### 3. On-device UI pass for the open UI-review findings
expected: With the app installed, open the setup screen at a large system font scale, launch the app in dark mode, and inspect the launcher icon. No setup-shell text is clipped at large font scales (windows-ledger row 5); the launch window does not flash white before the Compose content appears in dark mode (row 7); the launcher icon renders on-palette and as an adaptive icon (row 6).
result: [pending]

## Summary

total: 3
passed: 0
issues: 0
pending: 3
skipped: 0
blocked: 0

## Gaps
