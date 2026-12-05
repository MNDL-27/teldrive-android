---
schema_version: 1
open_count: 8
waived_count: 0
fixed_count: 0
total_count: 8
last_updated: 2026-12-04T23:28:31.426Z
---

# Broken Windows Ledger

> Cross-phase defect register. With `workflow.windows_enforce` enabled, `/gsd-ship` blocks while `open_count > 0`.
> Waive with `gsd-tools windows waive <id> "<reason>"` (reason required).
> Mark fixed with `gsd-tools windows fixed <id>`.

| id | phase | kind | file | line | description | status | reason | recorded_at | resolved_at |
|----|-------|------|------|------|-------------|--------|--------|-------------|-------------|
| 1 | 01 | deviation | gradlew |  | PLAN 01-01 must_haves.artifacts requires the literal string GradleWrapperMain inside gradlew, but the SHA-256-pinned official Gradle 9.9.1 script bootstraps via -jar $APP_HOME/gradle/wrapper/gradle-wrapper.jar and the main class comes from the JAR manifest Main-Class: org.gradle.wrapper.GradleWrapperMain. Upstream script kept byte-for-byte; plan artifact metadata is stale. | open |  | 2026-12-03T22:42:24.507Z |  |
| 2 | 01 | stub | app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt | 69 | Phase 1 launch shell renders static app metadata only; the server setup form and the GET /health/live connection validation are owned by Phase 2 (02-storage-session-gate-server-setup) and are the reason this screen shows the 'arrive in Phase 2' notice. | open |  | 2026-12-04T06:15:53.895Z |  |
| 3 | 01 | stub | app/src/main/kotlin/io/github/mndl27/teldrive/navigation/TeldriveNavHost.kt | 50 | AppRoute.Login and AppRoute.Files are unreachable placeholder entries that render the setup shell; the real sign-in screen is owned by Phase 3 and the real file browser by Phase 4, so neither route is navigable in Phase 1. | open |  | 2026-12-04T06:15:54.200Z |  |
| 4 | 01 | deviation | .gitignore |  | PLAN 01-06 Task 3 lists only .github/workflows/ci.yml, but the Kotlin DSL writes .kotlin/sessions/*.salive into the repository root while compiling build scripts, leaving a stray untracked directory. One .gitignore line was added in a separate chore commit so Task 3 had an atomic file change of its own; no other file scope changed. | open |  | 2026-12-04T10:04:35.177Z |  |
| 5 | 01 | lint-warning | app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt | 43 | ServerSetupScreen centres its ElevatedCard in a fillMaxSize Column with no scroll container, so at large accessibility font scales the version, backend-target and Phase 2 notice lines are clipped at both ends with no way to reach them. Found by the 01-UI-REVIEW.md audit. | open |  | 2026-12-04T23:28:30.582Z |  |
| 6 | 01 | lint-warning | app/src/main/res/drawable/ic_launcher_foreground.xml | 9 | Launcher icon hard-codes fillColor #3B82F6, which is in neither the seeded light nor dark ColorScheme (primary #006494/#8BCEFF, secondary #006A6A/#4CDADA), and app/src/main/res/mipmap-anydpi-v26/ is empty so android:icon points at a bare vector drawable with no adaptive-icon background/monochrome layers and no android:roundIcon. Found by 01-UI-REVIEW.md. | open |  | 2026-12-04T23:28:30.841Z |  |
| 7 | 01 | lint-warning | app/src/main/res/values/themes.xml | 3 | Platform launch theme Theme.Teldrive inherits android:Theme.Material.Light.NoActionBar and has no values-night variant, so a dark-mode launch shows a white flash in the window before Compose content is set. Found by 01-UI-REVIEW.md. | open |  | 2026-12-04T23:28:31.134Z |  |
| 8 | 01 | lint-warning | app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt | 64 | The backend release literal "Target: Teldrive v2.0.14+" is a third hand-maintained copy of the backend version alongside api/TELDRIVE_VERSION and the teldriveVersion constant in app/build.gradle.kts; only the latter two are machine-compared, so the string shown to the user can silently drift from the contract the app builds against. Found by 01-UI-REVIEW.md and 01-REVIEW.md IN-03. | open |  | 2026-12-04T23:28:31.426Z |  |

````json
[
  {
    "id": 1,
    "kind": "deviation",
    "phase": "01",
    "file": "gradlew",
    "line": null,
    "description": "PLAN 01-01 must_haves.artifacts requires the literal string GradleWrapperMain inside gradlew, but the SHA-256-pinned official Gradle 9.9.1 script bootstraps via -jar $APP_HOME/gradle/wrapper/gradle-wrapper.jar and the main class comes from the JAR manifest Main-Class: org.gradle.wrapper.GradleWrapperMain. Upstream script kept byte-for-byte; plan artifact metadata is stale.",
    "status": "open",
    "reason": "",
    "recorded_at": "2026-12-03T22:42:24.507Z",
    "resolved_at": null,
    "milestone": "v0.2.0"
  },
  {
    "id": 2,
    "kind": "stub",
    "phase": "01",
    "file": "app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt",
    "line": 69,
    "description": "Phase 1 launch shell renders static app metadata only; the server setup form and the GET /health/live connection validation are owned by Phase 2 (02-storage-session-gate-server-setup) and are the reason this screen shows the 'arrive in Phase 2' notice.",
    "status": "open",
    "reason": "",
    "recorded_at": "2026-12-04T06:15:53.895Z",
    "resolved_at": null,
    "milestone": "v0.2.0"
  },
  {
    "id": 3,
    "kind": "stub",
    "phase": "01",
    "file": "app/src/main/kotlin/io/github/mndl27/teldrive/navigation/TeldriveNavHost.kt",
    "line": 50,
    "description": "AppRoute.Login and AppRoute.Files are unreachable placeholder entries that render the setup shell; the real sign-in screen is owned by Phase 3 and the real file browser by Phase 4, so neither route is navigable in Phase 1.",
    "status": "open",
    "reason": "",
    "recorded_at": "2026-12-04T06:15:54.200Z",
    "resolved_at": null,
    "milestone": "v0.2.0"
  },
  {
    "id": 4,
    "kind": "deviation",
    "phase": "01",
    "file": ".gitignore",
    "line": null,
    "description": "PLAN 01-06 Task 3 lists only .github/workflows/ci.yml, but the Kotlin DSL writes .kotlin/sessions/*.salive into the repository root while compiling build scripts, leaving a stray untracked directory. One .gitignore line was added in a separate chore commit so Task 3 had an atomic file change of its own; no other file scope changed.",
    "status": "open",
    "reason": "",
    "recorded_at": "2026-12-04T10:04:35.177Z",
    "resolved_at": null,
    "milestone": "v0.2.0"
  },
  {
    "id": 5,
    "kind": "lint-warning",
    "phase": "01",
    "file": "app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt",
    "line": 43,
    "description": "ServerSetupScreen centres its ElevatedCard in a fillMaxSize Column with no scroll container, so at large accessibility font scales the version, backend-target and Phase 2 notice lines are clipped at both ends with no way to reach them. Found by the 01-UI-REVIEW.md audit.",
    "status": "open",
    "reason": "",
    "recorded_at": "2026-12-04T23:28:30.582Z",
    "resolved_at": null,
    "milestone": "v0.2.0"
  },
  {
    "id": 6,
    "kind": "lint-warning",
    "phase": "01",
    "file": "app/src/main/res/drawable/ic_launcher_foreground.xml",
    "line": 9,
    "description": "Launcher icon hard-codes fillColor #3B82F6, which is in neither the seeded light nor dark ColorScheme (primary #006494/#8BCEFF, secondary #006A6A/#4CDADA), and app/src/main/res/mipmap-anydpi-v26/ is empty so android:icon points at a bare vector drawable with no adaptive-icon background/monochrome layers and no android:roundIcon. Found by 01-UI-REVIEW.md.",
    "status": "open",
    "reason": "",
    "recorded_at": "2026-12-04T23:28:30.841Z",
    "resolved_at": null,
    "milestone": "v0.2.0"
  },
  {
    "id": 7,
    "kind": "lint-warning",
    "phase": "01",
    "file": "app/src/main/res/values/themes.xml",
    "line": 3,
    "description": "Platform launch theme Theme.Teldrive inherits android:Theme.Material.Light.NoActionBar and has no values-night variant, so a dark-mode launch shows a white flash in the window before Compose content is set. Found by 01-UI-REVIEW.md.",
    "status": "open",
    "reason": "",
    "recorded_at": "2026-12-04T23:28:31.134Z",
    "resolved_at": null,
    "milestone": "v0.2.0"
  },
  {
    "id": 8,
    "kind": "lint-warning",
    "phase": "01",
    "file": "app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt",
    "line": 64,
    "description": "The backend release literal \"Target: Teldrive v2.0.14+\" is a third hand-maintained copy of the backend version alongside api/TELDRIVE_VERSION and the teldriveVersion constant in app/build.gradle.kts; only the latter two are machine-compared, so the string shown to the user can silently drift from the contract the app builds against. Found by 01-UI-REVIEW.md and 01-REVIEW.md IN-03.",
    "status": "open",
    "reason": "",
    "recorded_at": "2026-12-04T23:28:31.426Z",
    "resolved_at": null,
    "milestone": "v0.2.0"
  }
]
````
