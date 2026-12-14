---
status: testing
phase: 01-search-sort-filters-file-details
milestone: v0.3.0
source: [01-VERIFICATION.md]
---

# Phase 1 (v0.3.0) Device Acceptance Tests

Use the signed GitHub prerelease whose commit includes this phase. Publishing requires a successful CI run on `main`. [GitHub prereleases](https://github.com/MNDL-27/teldrive-android/releases)

Signed prerelease for this checklist: **`0.2.0.108-debug`** (target commit `b8dcea7` on `main`; [release page](https://github.com/MNDL-27/teldrive-android/releases/tag/0.2.0.108-debug), [direct APK](https://github.com/MNDL-27/teldrive-android/releases/download/0.2.0.108-debug/app-debug.apk); main evidence run 49127620055 concluded `success`).

Previous checklist build: `0.2.0.100-debug` (target commit `b373953` on `main`; main evidence run 49028567743, 154 tests). Test 1's recorded pass below is for `0.2.0.100-debug` only and has not been re-recorded for `0.2.0.108-debug`.

**Retest note (2026-12-13):** this build also fixes the root-specific failures found during independent review and live reproduction: root sort/category requests now preserve the original `path=/` root listing instead of returning the drive's literal root row, and root **This folder** text search scopes by the actual root folder id learned from listing entries (so it no longer returns empty for normal text). Whole-drive search and transfer speed are unchanged.

**UI polish note (2026-12-13):** `b8dcea7` changes only Files header/row layout (compact header with the header Settings action, combined sort/scope row, icon-led `ListItem` rows) in `FilesScreen.kt`/`TeldriveNavHost.kt`. CI run 49127620055 at `b8dcea7` concluded `success`, and `0.2.0.108-debug` is published with asset `app-debug.apk`. No device evidence for this build is recorded here: tests 2–5 remain pending/unverified on `0.2.0.108-debug`, and API 26–28 coverage remains deferred (no legacy-Android device available).

## Current Test

number: 1
name: Legacy 1.8.3 search, sort, and category filters
expected: |
  Search filters the current folder after debounce; sort changes server-side order; category chips union-filter; pagination/refresh still work with an active query.
awaiting: tests 2–5 pending/unverified on `0.2.0.108-debug` (details, settings, theme persistence, rotation); test 6 remains deferred (no Modern server)

## Tests

### 1. Legacy 1.8.3 search, sort, and filters

On the live 1.8.3 server, open a folder with mixed files/folders and enough content to scroll. Leave the scope at **Whole drive** and type part of a folder name or filename in **Search files and folders**: both matching folders and files across the entire drive should appear, not just direct children. Switch the scope to **This folder** and confirm only direct children of the open folder match. At root, also search for a known direct-child name and confirm it appears (this previously returned empty). Clear the field to restore the listing. While in a nested folder, change sort to Date then Size and toggle ascending/descending: the breadcrumbs and folder must not change. Select Images + Videos and confirm a union of matching entries appears; deselect to restore. Pull-to-refresh and load more with the query still active.

expected: Whole-drive search returns both folders and files from every directory; This folder limits results to direct children; sort never navigates or changes folder; chips union-filter; pagination carries the active query without mixing unfiltered rows. Downloads show live average speed (e.g. 1.2 MB/s) while progressing.

result: [passed] On 2026-12-13 with signed prerelease `0.2.0.100-debug`, the maintainer confirmed root sort and root **This folder** text search now pass on the live 1.8.3 server. Earlier device feedback had already confirmed whole-drive search, category filters, details, and downloads. Root sort/category previously collapsed to the literal root row; that is fixed and user-confirmed. (Historical pass on `0.2.0.100-debug` only; not re-run/recorded for `0.2.0.108-debug`.)

### 2. File details in the action sheet

Tap an image/file row. In the existing action sheet confirm the details block above the actions: full name, kind, exact byte size, MIME (or Unknown), Encrypted flag where applicable, modified date, and location if present. Open/Share/Download actions still work below it. Tap a folder row: it navigates directly (no sheet).

expected: Details match the listing metadata; no extra loading/fetch; sheet state survives rotation.

result: [pending] Unverified on `0.2.0.108-debug` — no device evidence recorded for this build.

### 3. Settings real-state actions

From Files tap **⋮ Settings**. Confirm server URL/version/auth label match Files. Tap **Clear local download records**, confirm the dialog, and verify previously completed rows in Files show Download again (files in Android Downloads are NOT deleted). Then use **Change server → Reset server** and confirm setup appears, or **Sign out** and confirm Login with the saved profile. System Back from Settings without either action returns to Files with the browsing stack intact.

expected: Only real state changes occur; no thumbnail/offline cache buttons exist; sign-out/reset semantics match Files; Back preserves browse state.

result: [pending] Unverified on `0.2.0.108-debug` — no device evidence recorded for this build.

### 4. Theme preference persistence

In Settings choose Light, then Dark, then System; toggle Dynamic color (on Android 12+). Force-stop and relaunch: the chosen preference persists and applies from the first frame. On Android 12+ dynamic colors update when toggled; on older versions the switch is hidden.

expected: Preference round-trips across restart with no flash of the wrong scheme; defaults remain System + dynamic color on a fresh install.

result: [pending] Unverified on `0.2.0.108-debug` — no device evidence recorded for this build.

### 5. Rotation and font scale

During an active search, rotate the device and verify query/results are retained; rotate with the action sheet open; browse at 200% font scale with the search field focused and IME open, ensuring Settings remains scrollable and all actions reachable. Change theme during browse and verify no browsing-state reset.

expected: No loss of query/browse state or corrupted layout; settings and action sheet remain usable at 200% font and with IME.

result: [pending] Unverified on `0.2.0.108-debug` — no device evidence recorded for this build.

### 6. Modern (2.0.14+) server equivalents

Run tests 1–4 against a Teldrive 2.0.14+ instance.

expected: Search/sort/category filtering, details, and settings behave identically to Legacy.

result: [deferred] No 2.0.14+ server is available to the maintainer. Recorded as deferred, not passed; modern paths are MockWebServer-verified and will be tracked as GitHub issues if encountered.

## Summary

total: 6
passed: 1
partial: 0
deferred: 1
issues: 0
pending: 4
skipped: 0
blocked: 0

Note: `passed: 1` is the historical test 1 pass on `0.2.0.100-debug`; tests 2–5 are pending on `0.2.0.108-debug`. API 26–28 device coverage is deferred (no legacy-Android device available) and is not counted above.
