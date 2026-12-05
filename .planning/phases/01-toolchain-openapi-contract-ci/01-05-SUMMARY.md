---
phase: 01-toolchain-openapi-contract-ci
plan: 05
subsystem: ui
tags: [android, compose, material3, dynamic-color, navigation3, navkey, kotlinx-serialization, edge-to-edge, theming, viewmodel-scoping]

# Dependency graph
requires:
  - phase: 01-01
    provides: "Gradle 9.9.1 wrapper with SHA-256-pinned distribution checksum, verified MVP-0 dependency catalog and AGP 9.5.3 root build"
  - phase: 01-02
    provides: "Byte-exact upstream Teldrive 2.0.14 OpenAPI 3.0.0 specification with the D-17 generator exception and the debug `app_name` resource overlay that makes the debug launcher read `Teldrive Debug`"
  - phase: 01-03
    provides: "Permanent app identity `io.github.mndl27.teldrive` with `buildConfig` enabled, the compiled `data.remote.generated` Retrofit client and the manifest registration of `.TeldriveApp`"
  - phase: 01-04
    provides: "`TeldriveApp` Application root that creates exactly one `AppContainer` in `onCreate()` before the launch Activity starts"
provides:
  - "TeldriveTheme — Material 3 theme wrapper applying Android 12+ Dynamic Color with a cloud-blue/teal light/dark fallback palette"
  - "LightColorScheme / DarkColorScheme — the hand-seeded Teldrive Material 3 fallback color tokens"
  - "TeldriveTypography — the stock Material 3 type scale used by the theme"
  - "AppRoute — `@Serializable sealed interface AppRoute : NavKey` with the `Setup`, `Login` and `Files` destinations"
  - "TeldriveNavHost — Navigation 3 `NavDisplay` host wiring `rememberNavBackStack(AppRoute.Setup)` with the SaveableStateHolder and ViewModelStore entry decorators"
  - "ServerSetupScreen — stateless Material 3 launch shell with safe-drawing insets and a `@PreviewLightDark` pair"
  - "MainActivity — thin edge-to-edge `ComponentActivity` hosting `TeldriveTheme` around `TeldriveNavHost`"
affects: [01-06, phase-2-server-setup, phase-3-auth, phase-4-files, ui-architecture, app-shell]

# Actuals (#2632) — pairs with the plan's `estimate` to calibrate future estimates.
# Same estimateTokens scale (chars/4 over the realized diff), never a harness token count.
actuals:
  tokens: 4212
  tasks: 3
  commits: 3
plan_head_before: 047827cf863366215ff6d790768160b8c49d400b
plan_head_after: 2e02cca11d780e5f9f06703f111a03e96c3af713
plan_merge_ref: feat/phase-01-toolchain-openapi-ci
plan_merge_commit: 0e376f8bd56c54288c8d9f4531cdd214ccee7cb9

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Theme wrapper with a Dynamic-Color gate: `TeldriveTheme(darkTheme, dynamicColor, content)` falls back to a hand-seeded cloud-blue/teal palette whenever Dynamic Color is unavailable or disabled, so every preview and every pre-Android-12 device still renders the app's own identity"
    - "Sealed serializable route hierarchy: `AppRoute` is a `@Serializable sealed interface NavKey`, and the closed hierarchy is what makes the platform's reflective `rememberNavBackStack` restoration safe"
    - "Navigation 3 entry decorators as a pair: `rememberSaveableStateHolderNavEntryDecorator()` plus `rememberViewModelStoreNavEntryDecorator()` give every destination its own saved-state scope and its own `ViewModelStore`"
    - "Thin Activity boundary: `MainActivity` only calls `enableEdgeToEdge()` and `setContent { TeldriveTheme { TeldriveNavHost() } }`, so no screen or network concern can leak into the Activity"
    - "Stateless, context-free screens: `ServerSetupScreen` reads its strings from the resource table and its version from `BuildConfig`, and touches no `Context`, no `SharedPreferences` and no generated DTO"

key-files:
  created:
    - app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Color.kt
    - app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Type.kt
    - app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Theme.kt
    - app/src/main/kotlin/io/github/mndl27/teldrive/navigation/AppRoute.kt
    - app/src/main/kotlin/io/github/mndl27/teldrive/navigation/TeldriveNavHost.kt
    - app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt
    - app/src/main/kotlin/io/github/mndl27/teldrive/MainActivity.kt
  modified: []

key-decisions:
  - "Used the active generic `NavDisplay` overload and left `onBack` and `sceneStrategies` at their defaults, because navigation3-ui 1.2.2 hides the older single-`sceneStrategy` parameter at `DeprecationLevel.HIDDEN`; the deprecated form would not even compile against the pinned artifact (L153@add5410)"
  - "Registered `AppRoute.Login` and `AppRoute.Files` as unreachable placeholder entries that render the setup shell instead of adding a `NotImplemented` branch, so the route contract is fixed now without shipping a dead or crashing screen (L155@add5410)"
  - "Disabled Dynamic Color in the preview via `TeldriveTheme(dynamicColor = false)`, so the `@PreviewLightDark` pair always shows the app's own cloud-blue/teal fallback palette instead of the IDE wallpaper-derived scheme (L51@add5410)"
  - "Left the platform `@style/Theme.Teldrive` untouched and let `enableEdgeToEdge()` plus `MaterialTheme` own the rendered system bars, so the pre-Compose launch window keeps working unchanged"
  - "Kept `ServerSetupScreen` free of `Context` and `SharedPreferences`, so the server URL that Phase 2 persists never has to unwind back through the navigation layer"

patterns-established:
  - "Every navigation destination is a `@Serializable NavKey` declared in `AppRoute`; the `NavDisplay` host never names a concrete screen type in a route"
  - "Every screen lives under `feature/<area>/` and every theme token under `core/ui/theme/`; neither may import `data.remote.generated` (ARCH-01)"
  - "The Activity is a pure shell — edge-to-edge, theme, nav host, nothing else — and owns no state of its own"
  - "Preview-only parameters are passed explicitly (`dynamicColor = false`) rather than relying on the preview environment, so a preview and the shipped app can never disagree about which palette is active"

requirements-completed: [TOOL-01, ARCH-01]

# Coverage metadata (#1602) — one entry per shipped deliverable.
coverage:
  - id: D1
    description: "Color.kt defines the `LightColorScheme` and `DarkColorScheme` Material 3 fallback palettes — cloud blue `#006494` primary / teal `#006A6A` secondary in light, `#8BCEFF` / `#4CDADA` in dark, with the `#F8F9FF` and `#101418` surface and background tokens and the `#BA1A1A` light error token"
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "python3 Task 1 <automated> gate -> THEME_OK"
        status: pass
    human_judgment: false
  - id: D2
    description: "Type.kt defines `val TeldriveTypography = Typography()`, the unmodified Material 3 type scale used by `TeldriveTheme`"
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "python3 Task 1 <automated> gate -> THEME_OK"
        status: pass
    human_judgment: false
  - id: D3
    description: "Theme.kt defines `@Composable fun TeldriveTheme(darkTheme: Boolean = isSystemInDarkTheme(), dynamicColor: Boolean = true, content: @Composable () -> Unit)` which selects `dynamicDarkColorScheme` / `dynamicLightColorScheme` when `dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S` and falls back to `DarkColorScheme` / `LightColorScheme` otherwise, applying `MaterialTheme(colorScheme, typography, content)`"
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "python3 Task 1 <automated> gate -> THEME_OK"
        status: pass
      - kind: integration
        ref: "./gradlew :app:compileDebugKotlin --no-daemon -> BUILD SUCCESSFUL"
        status: pass
    human_judgment: false
  - id: D4
    description: "AppRoute.kt defines `@Serializable sealed interface AppRoute : NavKey` with the `@Serializable data object` destinations `Setup`, `Login` and `Files`, importing only `androidx.navigation3.runtime.NavKey` and `kotlinx.serialization.Serializable`"
    requirement: ARCH-01
    verification:
      - kind: other
        ref: "python3 Task 2 <automated> gate -> NAV3_HOST_OK"
        status: pass
      - kind: integration
        ref: "./gradlew :app:compileDebugKotlin --no-daemon -> BUILD SUCCESSFUL"
        status: pass
    human_judgment: false
  - id: D5
    description: "TeldriveNavHost.kt defines `@Composable fun TeldriveNavHost(modifier: Modifier = Modifier)` using `rememberNavBackStack(AppRoute.Setup)`, the active `NavDisplay(...)` overload without the deprecated `sceneStrategy` parameter, `rememberSaveableStateHolderNavEntryDecorator()`, `rememberViewModelStoreNavEntryDecorator()` and an `entryProvider { ... }` that routes `AppRoute.Setup` to `ServerSetupScreen()`"
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "python3 Task 2 <automated> gate -> NAV3_HOST_OK"
        status: pass
      - kind: integration
        ref: "./gradlew :app:compileDebugKotlin --no-daemon -> BUILD SUCCESSFUL"
        status: pass
    human_judgment: false
  - id: D6
    description: "ServerSetupScreen.kt renders the app name resource, `Version ${BuildConfig.VERSION_NAME}`, `Target: Teldrive v2.0.14+` and the Phase 2 setup notice inside a `Scaffold` with `contentWindowInsets = WindowInsets.safeDrawing`, and carries a single `@PreviewLightDark` preview that wraps the screen in `TeldriveTheme(dynamicColor = false)`"
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "python3 Task 3 <automated> gate -> SCREEN_AND_ACTIVITY_OK"
        status: pass
      - kind: integration
        ref: "./gradlew :app:compileDebugKotlin --no-daemon -> BUILD SUCCESSFUL"
        status: pass
    human_judgment: false
  - id: D7
    description: "MainActivity.kt is a thin `ComponentActivity` that calls `enableEdgeToEdge()` and `setContent { TeldriveTheme { TeldriveNavHost() } }`, so the `AppContainer` that `TeldriveApp` created in `onCreate()` is already live when the Activity renders the Setup destination"
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "python3 Task 3 <automated> gate -> SCREEN_AND_ACTIVITY_OK"
        status: pass
      - kind: integration
        ref: "./gradlew :app:lintDebug --no-daemon -> 0 errors (the pre-existing `MissingClass: MainActivity` finding from Plan 01-04 is gone)"
        status: pass
    human_judgment: false
  - id: D8
    description: "MainActivity.kt and every source under `core/ui/`, `feature/` and `navigation/` reference no generated OpenAPI client or DTO type, keeping the `data.remote.generated` boundary intact (ARCH-01)"
    requirement: ARCH-01
    verification:
      - kind: other
        ref: "python3 boundary gate over MainActivity.kt + core/ui + feature + navigation -> ARCH01_OK (7 files scanned)"
        status: pass
    human_judgment: false
  - id: D9
    description: "All seven new sources are formatted in the 4-space `kotlinLangStyle()` canonical form and the debug APK assembles with the generated OpenAPI client"
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "./gradlew :app:ktfmtCheck :ktfmtCheckScripts --no-daemon -> BUILD SUCCESSFUL"
        status: pass
      - kind: integration
        ref: "./gradlew :app:assembleDebug :app:testDebugUnitTest :app:verifyGeneratedOpenApiDebug --no-daemon -> BUILD SUCCESSFUL / OPENAPI_KOTLIN_COMPILED"
        status: pass
    human_judgment: false
  - id: D10
    description: "On a device or emulator the debug build launches to `Teldrive Debug`, shows the version, the `Target: Teldrive v2.0.14+` line and the Phase 2 notice, restores Setup across Activity recreation, and exits on system Back from the root destination"
    verification:
      - kind: manual_procedural
        ref: "plan 01-05 <verification> step 3 — launch the checked debug APK, rotate, press Back"
        status: unknown
    human_judgment: true
    rationale: "Activity recreation, system Back dispatch and the rendered system-bar geometry are runtime behaviours of the Compose/Navigation 3 stack; no JVM test or static gate can observe them, so a human must run the APK on a device or emulator."

# Metrics
duration: 83 min
completed: 2026-12-04
status: complete
---

# Phase 01 Plan 05: Material 3 Theme, Navigation 3 Host & Launch Shell Summary

**The app now has its launch shell: a Material 3 `TeldriveTheme` with Android 12+ Dynamic Color over a cloud-blue/teal fallback palette, a `@Serializable` `AppRoute` hierarchy driving a Navigation 3 `NavDisplay` host with per-destination saved-state and ViewModel scoping, and a stateless `ServerSetupScreen` rendered by a thin edge-to-edge `MainActivity`**

## Performance

- **Duration:** 83 min
- **Started:** 2026-12-04T05:00:52Z
- **Completed:** 2026-12-04T06:24:40Z
- **Tasks:** 3
- **Files modified:** 7 (7 created)

## Accomplishments

- **Gave the app a Material 3 identity with a guaranteed fallback.** `TeldriveTheme` (`app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Theme.kt`) takes `darkTheme: Boolean = isSystemInDarkTheme()`, `dynamicColor: Boolean = true` and a `content` slot. On Android 12+ (`Build.VERSION_CODES.S`) with Dynamic Color enabled it resolves `dynamicDarkColorScheme(context)` / `dynamicLightColorScheme(context)` from `LocalContext.current`; everywhere else it falls back to the hand-seeded `DarkColorScheme` / `LightColorScheme`. The fallback is not decorative — `Color.kt` (`app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Color.kt`) pins the cloud-blue primary `#006494` / onPrimary `#FFFFFF` / primaryContainer `#CBE6FF` / onPrimaryContainer `#001E30`, the teal secondary `#006A6A` / secondaryContainer `#6FF7F6`, tertiary `#3D5F90`, the `#F8F9FF` surface and background and the `#BA1A1A` error token, with the dark scheme as its tonal inverse (`#8BCEFF` primary on `#003450`, primaryContainer `#004B70`, secondary `#4CDADA`, secondaryContainer `#004F4F`, tertiary `#ACC7FF`, surface and background `#101418`). `Type.kt` (`app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Type.kt`) supplies `TeldriveTypography = Typography()`, the stock Material 3 scale — Phase 1 ships no bespoke brand font, so the platform scale avoids committing an asset before a real user flow exists to justify it.
- **Fixed the navigation contract before any screen depends on it.** `AppRoute` (`app/src/main/kotlin/io/github/mndl27/teldrive/navigation/AppRoute.kt`) is a `@Serializable sealed interface AppRoute : NavKey` with three `@Serializable data object` destinations — `Setup`, `Login` and `Files`. The sealed, closed hierarchy is exactly what makes the Android `rememberNavBackStack` overload safe: that overload restores the back stack through the platform's reflective serializer, and every key that can ever reach the stack is known at compile time and is annotated `@Serializable`. `TeldriveNavHost` (`app/src/main/kotlin/io/github/mndl27/teldrive/navigation/TeldriveNavHost.kt`) starts at `rememberNavBackStack(AppRoute.Setup)` and installs both entry decorators — `rememberSaveableStateHolderNavEntryDecorator()` scopes each entry's saved state to its own `SaveableStateHolder`, and `rememberViewModelStoreNavEntryDecorator()` scopes a `ViewModelStore` to each entry so a screen's ViewModel lives exactly as long as its destination and can read a `SavedStateHandle` (which requires the saveable-state decorator to be present too).
- **Shipped a launch screen that proves the app boots.** `ServerSetupScreen` (`app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt`) renders the app title through `stringResource(R.string.app_name)` — the debug overlay from Plan `01-02` makes the debug build read `Teldrive Debug` — together with `Version ${BuildConfig.VERSION_NAME}`, `Target: Teldrive v2.0.14+` and the notice that server setup and connection validation arrive in Phase 2. It sits in a Material 3 `Scaffold` with `contentWindowInsets = WindowInsets.safeDrawing`, so the content clears the status and navigation bars under edge-to-edge, and it carries a single `@PreviewLightDark` preview that wraps the screen in `TeldriveTheme(dynamicColor = false)` so both halves of the pair show the app's own palette rather than the IDE wallpaper scheme. The screen reads no `Context` and touches no `SharedPreferences`.
- **Kept the Activity free of everything but composition.** `MainActivity` (`app/src/main/kotlin/io/github/mndl27/teldrive/MainActivity.kt`) is a `ComponentActivity` that calls `super.onCreate(savedInstanceState)`, `enableEdgeToEdge()` and `setContent { TeldriveTheme { TeldriveNavHost() } }`. Because `TeldriveApp.onCreate()` (Plan `01-04`) already assigned the `AppContainer` before the Activity starts, the container is live when Setup renders — and the Activity itself holds no server state and performs no network access.
- **Closed the `MissingClass` lint finding.** Plan `01-04` recorded that `:app:lintDebug` failed with `MissingClass: io.github.mndl27.teldrive.MainActivity` because the manifest already registered a class that did not exist. With `MainActivity.kt` created, `:app:lintDebug` now reports **0 errors**; the six remaining findings are pre-existing warnings (`OldTargetApi` on `targetSdk = 36`, `RedundantLabel`, `AndroidGradlePluginVersion`, `InsecureBaseConfiguration`, `DataExtractionRules`, `ObsoleteSdkInt`), none of them introduced by this plan.

## Task Commits

Each task was committed atomically:

1. **Task 1: Create TeldriveTheme cloud-blue/teal Material 3 palette, typography, and theme composable** - `ce19c73` (feat)
2. **Task 2: Create Navigation 3 AppRoute and TeldriveNavHost with state and ViewModel decorators** - `68f0a87` (feat)
3. **Task 3: Create ServerSetupScreen launch shell with previews and thin edge-to-edge MainActivity** - `2e02cca` (feat)

**Plan metadata:** committed separately as `docs(01-05): complete material 3 theme, navigation 3 host and launch shell plan` — this SUMMARY, plus `STATE.md`, `ROADMAP.md`, `REQUIREMENTS.md` and the `WINDOWS.md` ledger.

## Files Created/Modified

- `app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Color.kt` - **New.** The `LightColorScheme` and `DarkColorScheme` Material 3 fallback palettes, hand-seeded from the Teldrive cloud-blue/teal identity.
- `app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Type.kt` - **New.** `TeldriveTypography`, the stock Material 3 type scale.
- `app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Theme.kt` - **New.** The `TeldriveTheme` composable: `isSystemInDarkTheme()` default, Android 12+ Dynamic Color gate, cloud-blue/teal fallback.
- `app/src/main/kotlin/io/github/mndl27/teldrive/navigation/AppRoute.kt` - **New.** The `@Serializable sealed interface AppRoute : NavKey` with the `Setup`, `Login` and `Files` destinations.
- `app/src/main/kotlin/io/github/mndl27/teldrive/navigation/TeldriveNavHost.kt` - **New.** The `TeldriveNavHost` composable: `rememberNavBackStack(AppRoute.Setup)`, the active `NavDisplay` overload, the SaveableStateHolder and ViewModelStore decorators and the `entryProvider` routing.
- `app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt` - **New.** The stateless Material 3 launch shell with safe-drawing insets and the `@PreviewLightDark` pair.
- `app/src/main/kotlin/io/github/mndl27/teldrive/MainActivity.kt` - **New.** The thin edge-to-edge `ComponentActivity` hosting `TeldriveTheme` around `TeldriveNavHost`.

## Decisions Made

- **Used the active `NavDisplay` overload and left `onBack` and `sceneStrategies` at their defaults.** The review flagged uncertainty about the Navigation 3 API surface (`L153@add5410`, `L158@add5410`). The pinned `navigation3-ui` 1.2.2 sources confirm that the older overload taking a single `sceneStrategy` is deprecated at `DeprecationLevel.HIDDEN`, so it cannot be used against the pinned artifact at all; the active generic overload takes `sceneStrategies: List<SceneStrategy<T>>` and defaults to the single-pane strategy. Its default `onBack` pops the mutable back stack, and the Navigation event handler only engages when there are previous entries, so system Back at the root destination remains ordinary Activity behaviour. The plan's verify gate asserts `"sceneStrategy =" not in nh`, and it passes.
- **Registered `Login` and `Files` as placeholder entries rather than omitting them.** The plan's own instruction was to register both as unreachable placeholders reusing the setup shell. Doing it this way fixes the navigation contract for Phases 3 and 4 now, without shipping a `NotImplemented` branch that could crash if a deep link ever reached it, and without introducing a navigation action or a user-facing screen in this phase.
- **Disabled Dynamic Color in the preview.** `@PreviewLightDark` gives both the light and the dark variant, but in the IDE the dynamic scheme resolves against the host wallpaper. Passing `dynamicColor = false` makes the preview render the exact `LightColorScheme` / `DarkColorScheme` pair that a pre-Android-12 device gets, so the preview and the fallback path can never disagree.
- **Left `@style/Theme.Teldrive` untouched.** The platform theme still uses the `android:Theme.Material.Light.NoActionBar` parent with no custom system-bar attributes. `enableEdgeToEdge()` and the Compose theme own the rendered UI; the platform theme only has to keep the pre-Compose launch window valid.
- **Kept the screen stateless and context-free.** `ServerSetupScreen` takes only a `Modifier` and reads its strings from the resource table and its version from `BuildConfig`. The server URL that Phase 2 will persist must not have to unwind back through the navigation layer, and a preview must never need the Application or a network client.
- **Documented the deliberate Phase 1 placeholders instead of hiding them.** The launch shell's "arrives in Phase 2" notice and the two unreachable routes are intentional scope boundaries, not unfinished work in this plan. They are listed under *Known Stubs* below and recorded in the cross-phase `.planning/WINDOWS.md` defect register so the ship gate can see them.

## Deviations from Plan

- **The shared-requirement-ID gate keeps `TOOL-01` and `ARCH-01` at `Pending` in `REQUIREMENTS.md`.** `requirements.ready-ids` reports both IDs as **blocked**, because all six Phase 1 plans declare them and Plan `01-06` — the last declarer — has not produced its `*-SUMMARY.md` yet. This plan therefore declares both IDs in `requirements-completed` but does not check them off; Plan `01-06` owns the final mark-complete. The same carry-forward was recorded by Plan `01-04`.

None - plan executed exactly as written.

## Known Stubs

Both stubs are deliberate Phase 1 scope boundaries named by the plan itself. Neither prevents this plan's goal from being achieved — the goal is a verifiable launch shell, not the setup flow — and each has an owning future phase.

| Stub | File | Line | Reason | Resolved by |
|------|------|------|--------|-------------|
| The launch shell renders static app metadata only; the server setup form and the `GET /health/live` connection validation are absent | `app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt` | 69 | Phase 1 ships the shell that proves the theme, navigation and Activity work end to end; the screen says so on its face | Phase 2 (`02-storage-session-gate-server-setup`) |
| `AppRoute.Login` and `AppRoute.Files` are unreachable placeholder entries that render the setup shell | `app/src/main/kotlin/io/github/mndl27/teldrive/navigation/TeldriveNavHost.kt` | 50 | The route contract is fixed now so Phases 3 and 4 build on it; neither route is navigable in Phase 1 and no navigation action exists | Phase 3 (real sign-in) and Phase 4 (real file browser) |

Both are recorded in the cross-phase defect register at `.planning/WINDOWS.md` (entries 2 and 3).

## Issues Encountered

- **The hand-written formatting of `Color.kt` and `Type.kt` did not match ktfmt's canonical output.** The first `:app:ktfmtCheck` run reported `Invalid formatting` for both files — ktfmt collapses a trailing argument list onto the call differently from the shape I wrote. Fixed by running `:app:ktfmtFormatMain` and re-verifying; `:app:ktfmtCheck :ktfmtCheckScripts` now passes. This was a formatting-only difference in code the plan specified in substance, so no design decision changed.
- **`javap` could not find `WindowInsets.safeDrawing` on the `WindowInsets$Companion` class.** The property is not a plain companion getter in the compiled artifact: it resolves through `androidx.compose.foundation.layout.WindowInsets_androidKt.getSafeDrawing(Companion, Composer, int)` — a `@Composable` extension on the companion, backed by `WindowInsetsHolder.getSafeDrawing()`. The import `androidx.compose.foundation.layout.safeDrawing` and the call `WindowInsets.safeDrawing` are the correct public spelling, and the successful `:app:compileDebugKotlin` proves it.
- **The `NavDisplay` API surface had to be read from the pinned sources rather than from the bytecode alone.** The deprecated single-`sceneStrategy` overload and the active `sceneStrategies: List<SceneStrategy<T>>` overload coexist in the artifact, and only the sources make the `DeprecationLevel.HIDDEN` distinction visible. The Navigation 3 runtime, UI and lifecycle `ViewModelStore` source jars were downloaded from Google Maven and read directly to confirm `rememberNavBackStack(NavKey[] vararg)`, `entryProvider { }`, `EntryProviderScope.entry<K>(key)`, `rememberSaveableStateHolderNavEntryDecorator()` and `rememberViewModelStoreNavEntryDecorator()`.
- **Pre-existing untracked artifact.** `.planning/phases/01-toolchain-openapi-contract-ci/.review-diagnostics/` was already untracked before this plan started and is not part of Plan 01-05's scope. It was deliberately left untracked rather than committed into this plan's history or added to `.gitignore`.
- **The Gradle daemon is unstable on this host** (9.4 GB RAM with the swap exhausted; Plan `01-04` saw a daemon vanish mid-build). Every Gradle invocation in this plan ran with `--no-daemon -Dorg.gradle.jvmargs=-Xmx1536m`, which forks a single-use daemon and produced stable builds.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- **Ready for `01-06`:** the integrated Wave 3 head compiles. `:app:compileDebugKotlin` and `:app:assembleDebug` both succeed with Plan `01-04`'s DI root and this plan's UI shell in the same variant, and the `MissingClass: MainActivity` lint error that Plan `01-04` reported is gone — `:app:lintDebug` is at 0 errors. The seven new sources are in ktfmt's 4-space `kotlinLangStyle()` canonical form, so the `:ktfmtCheckScripts` gate that `01-06` adds to CI will pass on them.
- **Ready for Phase 2:** `ServerSetupScreen` is the shell the server-setup form replaces. It is stateless and context-free, so Phase 2 can add the URL field, the `GET /health/live` probe and the persisted server preference without first untangling state out of the navigation layer. `NetworkConfig.PLACEHOLDER_BASE_URL` (Plan `01-04`) is the default the form will replace.
- **Ready for Phase 3/4:** the `AppRoute.Login` and `AppRoute.Files` destinations are already declared, serializable and registered in the `entryProvider`, so those phases replace the placeholder entries with real screens and add their navigation actions without touching the route contract.
- **Carried into `01-06`:** the device-level check — launch the debug APK to `Teldrive Debug`, rotate to recreate the Activity and confirm Setup restores, and press system Back from Setup — still has to run on a real device or emulator. It is recorded as coverage deliverable `D10` with `human_judgment: true`, because Activity recreation and Back dispatch are runtime behaviours that no static gate can observe.
- **Carried into `01-06`:** `TOOL-01` and `ARCH-01` stay `Pending` in `REQUIREMENTS.md` until every Phase 1 plan declaring them has produced a `*-SUMMARY.md`, per the shared-requirement-ID gate. `01-06` is the last declarer and owns the final mark-complete.
- **Carried into `01-06`:** the cross-phase `.planning/WINDOWS.md` register now carries three open entries — the `gradlew` metadata deviation inherited from `01-01`, plus this plan's two intentional stubs. `01-06` owns the ship-time triage.

## Self-Check: PASSED

- All 7 `key-files` paths resolved on disk: `FOUND` for `app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Color.kt`, `.../core/ui/theme/Type.kt`, `.../core/ui/theme/Theme.kt`, `.../navigation/AppRoute.kt`, `.../navigation/TeldriveNavHost.kt`, `.../feature/setup/ServerSetupScreen.kt`, `.../MainActivity.kt`.
- All 3 task commits are ancestors of `HEAD`: `FOUND` for `ce19c73`, `68f0a87`, `2e02cca`.
- All 3 plan `<verify>` gates re-run clean from the PLAN.md source at plan close: `THEME_OK` (Task 1), `NAV3_HOST_OK` (Task 2), `SCREEN_AND_ACTIVITY_OK` (Task 3).
- Task 1 acceptance criteria: PASS — `Color.kt` defines the cloud-blue/teal light and dark tokens, `Type.kt` defines `TeldriveTypography`, and `Theme.kt` compiles with `isSystemInDarkTheme()`, the Android 12+ Dynamic Color gate and the fallback palettes.
- Task 2 acceptance criteria: 3/3 PASS — `AppRoute.kt` defines `@Serializable sealed interface AppRoute : NavKey` with `Setup`, `Login` and `Files`; `TeldriveNavHost.kt` uses `rememberNavBackStack(AppRoute.Setup)`, the active `NavDisplay(...)` without the deprecated `sceneStrategy`, `rememberSaveableStateHolderNavEntryDecorator()` and `rememberViewModelStoreNavEntryDecorator()`; neither file imports a generated OpenAPI type.
- Task 3 acceptance criteria: 2/2 PASS — `ServerSetupScreen.kt` renders the safe insets, the app name resource (debug value `Teldrive Debug`), the version, the backend target and the Phase 2 notice, with one `@PreviewLightDark` covering both variants through `TeldriveTheme`; `MainActivity.kt` invokes `enableEdgeToEdge()` and renders `TeldriveTheme { TeldriveNavHost() }` on top of the `TeldriveApp`-initialized container.
- Plan `<verification>` step 1 (symbols): all three task gates pass; `:app:compileDebugKotlin` BUILD SUCCESSFUL; `:app:ktfmtCheck :ktfmtCheckScripts` BUILD SUCCESSFUL in the 4-space `kotlinLangStyle()` canonical form.
- Plan `<verification>` step 2 (architecture guard): `MainActivity.kt` plus every source under `core/ui/`, `feature/` and `navigation/` — 7 files scanned — reference no `data.remote.generated` type and no deprecated `androidx.security.crypto` / `security-crypto` dependency (`ARCH01_OK`).
- Plan `<verification>` step 3 (device): NOT RUN — no device or emulator was available in this environment. Recorded as coverage deliverable `D10` with `human_judgment: true` and carried into `01-06`.
- Prohibition check (ARCH-01): `MainActivity.kt`, `core/ui/`, `feature/` and `navigation/` are free of generated OpenAPI client interfaces and DTOs.
- Screen-context check: `ServerSetupScreen`'s code contains no `Context`, `LocalContext`, `SharedPreferences`, `getSharedPreferences` or `android.content` reference.
- Activity-thinness check: `MainActivity`'s code contains no `OkHttp`, `Retrofit`, `HttpUrl`, `SharedPreferences`, `buildString` or coroutine reference.
- Build and lint: `:app:compileDebugKotlin` BUILD SUCCESSFUL; `:app:assembleDebug :app:testDebugUnitTest :app:verifyGeneratedOpenApiDebug` BUILD SUCCESSFUL with `OPENAPI_KOTLIN_COMPILED`; `:app:lintDebug` reports **0 errors** and only the six pre-existing warnings (`OldTargetApi`, `RedundantLabel`, `AndroidGradlePluginVersion`, `InsecureBaseConfiguration`, `DataExtractionRules`, `ObsoleteSdkInt`).
- Stub scan over the created files: exactly 2 intentional stubs found (the Phase 2 setup notice and the two unreachable route entries), both documented under *Known Stubs* and recorded in `.planning/WINDOWS.md`.
- Threat-surface scan: no new network endpoint, authentication path, file-access pattern or schema change was introduced by this plan — the Activity and the screen perform no I/O — so no threat flag beyond the plan's own `T-01-10` / `T-01-11` / `T-01-SC` register applies.

---
*Phase: 01-toolchain-openapi-contract-ci*
*Completed: 2026-12-04*
