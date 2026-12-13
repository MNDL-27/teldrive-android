# 01-03 Summary — Settings Screen, Verification Gate & UAT

**Status:** Implementation + automated verification complete; device UAT pending
**Commits:** implementation `803f013`, integration fixes `cbdff7e`, verification/bookkeeping follow-up

## Delivered

- `feature/settings/SettingsScreen.kt` + `SettingsViewModel.kt`: real-state Settings with server/auth summary, System/Light/Dark theme segmented control, dynamic-color switch on API 31+, Clear local download records with confirmation (never deletes files), and Sign out/Change server with generation-checked dialogs and 8s best-effort logout.
- `navigation/AppRoute.kt` adds Settings; `TeldriveNavHost.kt` adds the Files ⋮ Settings overlay, Settings entry, `[Files, Settings]` preservation and session-collapse rules, and a per-profile Files VM registry for clear-records/cancel-download delegation.
- `MainActivity.kt` collects `SettingsStore.settings` and applies theme/dynamic color through `TeldriveTheme`, preserving Phase 4 defaults on the first frame.
- DI exposes lazy `settingsStore` (`settings.pb`).
- Tests: `SettingsViewModelTest` (theme delegation, clear-records, sign-out/reset) and `TeldriveNavHostPolicyTest` (route preservation/collapse).

## Verification

- Branch CI run 48957621561 and main CI run 48958121320 green: **147 JVM tests, 0 failures/skips, lint 0 errors/9 warnings**, full OpenAPI/ktfmt/FOSS/APK gate.
- Signed prerelease **0.2.0.85-debug** published (release run 48958436059; target commit `cbdff7e`).
- Integration fixes: `kotlin.coroutines.CoroutineContext` import (was incorrectly kotlinx), named `clearDownloadRecordsAction` argument, omitted empty Modern category on search-only, Settings sign-out cancels active Files downloads first.

## Follow-up root fixes (2026-12-13)

Independent GLM review confirmed the root sort fix and found that root **This folder** text search used `parentId=nil`, which matches only the literal root row and returns empty for ordinary text. The fix now keeps root sort/category requests on `path=/` with no `parentId`, and scopes root direct-child text search by the actual root folder id learned from listing rows. Regression tests cover root sort, root category, root direct-child text search, nested sort, whole-drive scope, and empty category omission. CI is green at **154 tests** and signed prerelease **`0.2.0.100-debug`** is published. The on-device verification agent was attempted but unavailable due to a provider screening outage; a subsequent live check is blocked by the test device being in landscape, where Sort is below the non-scrolling viewport. No device pass is claimed for that last step.

## Follow-up device fixes (2026-12-12)

User testing on `0.2.0.85-debug` found folder-only search too restrictive and sort appearing to reset scope. The follow-up commit `01dc0cc` adds a **This folder / Whole drive** choice with **Whole drive as the new default**: Modern `FileListScope.DRIVE` with no parent narrowing, Legacy `operation=find&deepSearch=true&path=/` with no `parentId`, so folder names and files anywhere in the drive match. Sort/category-only changes retain the current folder. A **This folder** choice preserves the original direct-child behavior. Running downloads now report average bytes/second in the row and sheet. New regression tests cover Modern/Legacy whole-drive requests, nested sort breadcrumbs/params, scope toggling, and the new speed field. CI is green at 151 tests and signed prerelease **`0.2.0.90-debug`** is published.

## Remaining

Device steps in `01-UAT.md` (discovery on legacy, details, settings actions, theme persistence, rotation/font scale) are pending user execution; Modern equivalents are deferred (no 2.0.14+ server). Phase-close status will be updated only from those outcomes.
