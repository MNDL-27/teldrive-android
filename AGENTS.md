# Agent notes

## No Local Builds — Use GitHub CI

> **STRICT BUILD & TEST POLICY:** NEVER run `./gradlew`, `npm run build`, `tsc`, `pytest`, `docker build`, or full test suites locally on `dockerhost`. All compilation, unit tests, linting, and Docker builds MUST run on GitHub Actions CI. After making changes, commit and push to your working branch, then run `gh run watch` (or `gh run list --limit 3`) to monitor CI. If CI fails, inspect logs with `gh run view <run-id> --log-failed` and fix the issue.

## No device access

The agent runs remotely in a browser IDE and is **not** connected to the local PC.
`adb` is not on PATH, `ANDROID_HOME`/`ANDROID_SDK_ROOT` are unset, and no emulator
or physical device is attached. Do not run `adb`, `emulator`, `:app:installDebug`,
or any `connectedAndroidTest` task, and do not ask the user to paste `adb logcat`
output as a step you then consume.

Verify via GitHub Actions CI (`.github/workflows/ci.yml`), which runs:

```sh
./gradlew :app:openApiGenerate :ktfmtCheckScripts :app:ktfmtCheck :app:verifyGeneratedOpenApiDebug :app:lintDebug :app:verifyFossDependencies --no-daemon
./gradlew :app:testDebugUnitTest --no-daemon
./gradlew :app:assembleDebug --no-daemon
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`. On-device checks (launch,
rotation, edge-to-edge, IME, system Back) are the user's manual UAT step — report
them as unverified, never as passing. See `.planning/` deliverable `D-32` and
`01-UI-REVIEW.md` for the standing limitation.

## Getting a build to the user

The **only** installable build the user can obtain is the signed APK published on
GitHub Pre-releases — `./gradlew :app:assembleDebug` on this host produces an
unsigned local artifact the user cannot install, and there is no other channel
(no Play Store, no TestFlight, no file transfer, no dev server). Never tell the
user to install a locally built or downloaded-by-you APK.

After the fix lands on `main`, push and let `release.yml` publish. Then give the
user a GitHub link:

```sh
gh release list --repo MNDL-27/teldrive-android --limit 5   # newest titled "Teldrive Android @ <short-sha>"
gh release download <version-name> -R MNDL-27/teldrive-android -p app-debug.apk   # verification only
```

- Release tag = `versionName`, e.g. `0.2.0.16-debug`; asset name is `app-debug.apk`.
- Page: https://github.com/MNDL-27/teldrive-android/releases
- Tell the user to uninstall any older prerelease or locally signed copy first —
  signing-certificate mismatch blocks the update, and uninstalling clears local data.

If no prerelease carries the commit, say so and stop; do not offer an alternative install path.

## CodeScene

After changing code, run `code_health_review` on the changed files. If Code Health drops, fix the issues, run the review again, and use `code_health_score` to confirm the result. Before finishing, run `pre_commit_code_health_safeguard` and only stop when it passes.
