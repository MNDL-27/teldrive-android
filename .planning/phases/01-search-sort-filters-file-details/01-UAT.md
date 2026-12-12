---
status: testing
phase: 01-search-sort-filters-file-details
milestone: v0.3.0
source: [01-VERIFICATION.md]
---

# Phase 1 (v0.3.0) Device Acceptance Tests

Use the signed GitHub prerelease whose commit includes this phase. Publishing requires a successful CI run on `main`. [GitHub prereleases](https://github.com/MNDL-27/teldrive-android/releases)

Signed prerelease for this checklist: **`0.2.0.85-debug`** (target commit `cbdff7e` on `main`; [release page](https://github.com/MNDL-27/teldrive-android/releases/tag/0.2.0.85-debug), [direct APK](https://github.com/MNDL-27/teldrive-android/releases/download/0.2.0.85-debug/app-debug.apk); branch evidence run 48957621561, main run 48958121320). Install over `0.2.0.70-debug` (same signing key).

## Current Test

number: 1
name: Legacy 1.8.3 search, sort, and category filters
expected: |
  Search filters the current folder after debounce; sort changes server-side order; category chips union-filter; pagination/refresh still work with an active query.
awaiting: signed prerelease and device feedback

## Tests

### 1. Legacy 1.8.3 search, sort, and filters

On the live 1.8.3 server, open a folder with mixed files/folders and enough content to scroll. Type a partial filename in **Search in this folder** and wait for the debounce: the listing is replaced with matches, not appended. Clear it: the original listing returns. Change sort to Date then Size and toggle ascending/descending. Select Images + Videos and confirm a union of matching entries appears; deselect to restore. Pull-to-refresh and load more with the query still active.

expected: Current-folder search works (partial text, case/spacing behavior accepted by the server); sort and chips change results predictably; pagination carries the active query without mixing unfiltered rows.

result: [pending]

### 2. File details in the action sheet

Tap an image/file row. In the existing action sheet confirm the details block above the actions: full name, kind, exact byte size, MIME (or Unknown), Encrypted flag where applicable, modified date, and location if present. Open/Share/Download actions still work below it. Tap a folder row: it navigates directly (no sheet).

expected: Details match the listing metadata; no extra loading/fetch; sheet state survives rotation.

result: [pending]

### 3. Settings real-state actions

From Files tap **⋮ Settings**. Confirm server URL/version/auth label match Files. Tap **Clear local download records**, confirm the dialog, and verify previously completed rows in Files show Download again (files in Android Downloads are NOT deleted). Then use **Change server → Reset server** and confirm setup appears, or **Sign out** and confirm Login with the saved profile. System Back from Settings without either action returns to Files with the browsing stack intact.

expected: Only real state changes occur; no thumbnail/offline cache buttons exist; sign-out/reset semantics match Files; Back preserves browse state.

result: [pending]

### 4. Theme preference persistence

In Settings choose Light, then Dark, then System; toggle Dynamic color (on Android 12+). Force-stop and relaunch: the chosen preference persists and applies from the first frame. On Android 12+ dynamic colors update when toggled; on older versions the switch is hidden.

expected: Preference round-trips across restart with no flash of the wrong scheme; defaults remain System + dynamic color on a fresh install.

result: [pending]

### 5. Rotation and font scale

During an active search, rotate the device and verify query/results are retained; rotate with the action sheet open; browse at 200% font scale with the search field focused and IME open, ensuring Settings remains scrollable and all actions reachable. Change theme during browse and verify no browsing-state reset.

expected: No loss of query/browse state or corrupted layout; settings and action sheet remain usable at 200% font and with IME.

result: [pending]

### 6. Modern (2.0.14+) server equivalents

Run tests 1–4 against a Teldrive 2.0.14+ instance.

expected: Search/sort/category filtering, details, and settings behave identically to Legacy.

result: [deferred] No 2.0.14+ server is available to the maintainer. Recorded as deferred, not passed; modern paths are MockWebServer-verified and will be tracked as GitHub issues if encountered.

## Summary

total: 6
passed: 0
partial: 0
deferred: 1
issues: 0
pending: 5
skipped: 0
blocked: 0
