---
status: awaiting_human_verify
trigger: "did you changed the apk signature??? i tried to update the app but its showing apk not installed as package conflicts with an existing package/gsd-debug-work 02"
created: 2026-12-06T16:16:31Z
updated: 2026-12-06T16:16:31Z
---

# Phase 02 APK signing conflict

## Current Focus

hypothesis: Android rejects the in-place update because the installed GitHub build and Phase 02 have different signers.
test: Install the Phase 02 GitHub APK after removing the older Teldrive Debug package.
expecting: Android installs the APK and opens Teldrive Debug for the first UAT test.
next_action: Confirm the fresh install on the phone before starting the live setup test.

## Symptoms

The user installed Teldrive Debug through GitHub Releases or Obtainium. Android reported that the APK conflicts with an existing package when they tried the Phase 02 update.

## Evidence

`aapt` shows package `io.github.mndl27.teldrive.debug` and `versionCode` 1 on all three GitHub APKs. `apksigner verify --print-certs` verified each APK and returned these certificate SHA-256 digests.

| GitHub build | Signing certificate SHA-256 |
|---|---|
| `42205a8` | `6c6905162ed549034ea0f816a48aa0654fee06e1d9f71c93c0434502156fb710` |
| `a632e1e` | `e128921aafa2c8e740f143518d21d69d482b2087213b36b270a583b8dc5e07ee` |
| `8ea6e67` | `96f59eb56e6dade31032f3bc3d66ac36e4bb9a062c53eafa8baeafb9f7b2ec76` |

The local Phase 02 APK uses a fourth certificate. GitHub CI uses Gradle's default debug signing configuration on a hosted runner and publishes the resulting APK. The earlier CI run retains the APK and build reports. An in-place upgrade would require the original signing key or a valid signing lineage authorized by it.

## Resolution

For this UAT, download the Phase 02 APK, save any settings you need, then uninstall the older **Teldrive Debug** and install the downloaded APK. Uninstalling removes the debug app's local data. Device verification is pending. [Phase 02 APK](https://github.com/MNDL-27/teldrive-android/releases/download/8ea6e67/app-debug.apk)

Numbered GitHub prereleases use a persistent key and increasing `versionCode` values. Migrating from a commit SHA prerelease to the numbered channel requires a fresh install. [Update research](../research/OTA-UPDATES.md)
