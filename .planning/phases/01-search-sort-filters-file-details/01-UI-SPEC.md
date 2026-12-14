# Phase 1 (v0.3.0) UI Spec — Discovery (Search/Sort/Filter), Details & Settings

**Phase:** 01-search-sort-filters-file-details (v0.3.0)
**Status:** Locked for planning (extends the Phase 4 FilesScreen; decisions D-01…D-08 owner-confirmed)

## FilesScreen additions (top to bottom)

1. **Header overflow (⋮):** one action — **Settings** — pushed above Files (Back returns). Placed in the Files header row, right-aligned, 48dp target, content description `Settings`. Below that row, a compact server header shows the server host (semibold) and `Teldrive <version> · <auth label>` (small, muted) instead of the full `ServerSummary` card on Files (b8dcea7 polish).
2. **Search field** (always visible, below breadcrumbs): `OutlinedTextField`, placeholder `Search in this folder`, single-line, `ImeAction.Search`, debounce 400ms on text change. Empty field = unfiltered browse (D-04). Text is not logged.
3. **Sort control + search scope (combined row):** a `Sort` text button opening a `DropdownMenu`: Name / Date / Size + a direction item (Ascending / Descending). Current choice is reflected in the button label (e.g. `Sort: Name ↑`). Default Name ascending. The sort control and the search-scope control share one compact wrapping row below the search field (b8dcea7 polish); their behavior is unchanged.
4. **Category chips row** (horizontally scrollable `FilterChip`s): Images, Videos, Audio, Documents, Archives, Other — multi-select (union). No chips selected = no filter. Selection restarts page 1 like search/sort (D-03).
5. **Action sheet details block** (top of the existing file sheet): full name; kind label (Folder/File); exact size (`1,234,567 B` plus human-readable); MIME type or `Unknown`; `Encrypted` when true; modified date (medium). Parent/location row only when `parentId` is present. Actions (Download/Open/Share/Cancel/retry) stay below the details block, unchanged.

List body (breadcrumbs, paged `LazyColumn`, pull-to-refresh, load-more, footer session actions) is unchanged except results are replaced on query changes (D-03), an active-query empty result shows `No files match` (distinct from `This folder is empty`), and rows are icon-led `ListItem`s (leading folder/file kind icon, headline name, supporting subtitle, trailing file actions, divider between rows) with download progress/failure shown below the row (b8dcea7 polish).

## SettingsScreen (new, pushed from Files header)

- Server card: `ServerSummary` (URL, version) + auth-method label (same strings as Files).
- **Appearance** section: theme preference — `System` / `Light` / `Dark` segmented control; `Dynamic color` switch visible only on API 31+. Persisted across restarts via `SettingsStore`.
- **Local data** section: **Clear local download records** — text button + confirmation dialog (`Clears "Downloaded" markers in this folder view. Files in Downloads are not deleted.`). Calls `FilesViewModel.clearDownloadRecords()` on the active profile (Settings is reachable with the Files VM alive).
- **Account** section: **Sign out** and **Change server** with the existing confirmation dialogs and generation discipline (identical behavior to Files footer).
- System Back returns to Files with browse state intact.

Accessibility: 48dp targets, content descriptions on the ⋮ action and chips, live-region on result-count changes (`announceChanges()`), IME-safe scrolling on Settings (reuse `ServerFlowLayout`), all states render at 200% font scale.

## Strings (new)

`settings_title`, `files_settings_action`, `files_search_hint`, `files_sort_label`, `files_sort_name`, `files_sort_date`, `files_sort_size`, `files_sort_asc`, `files_sort_desc`, `files_category_images`, `files_category_videos`, `files_category_audio`, `files_category_documents`, `files_category_archives`, `files_category_other`, `files_no_results`, `files_detail_kind`, `files_detail_size`, `files_detail_mime_unknown`, `files_detail_modified`, `files_detail_location`, `settings_appearance`, `settings_theme_system`, `settings_theme_light`, `settings_theme_dark`, `settings_dynamic_color`, `settings_local_data`, `settings_clear_download_records`, `settings_clear_download_records_body`, `settings_account` (plus reusing all existing sign-out/change-server strings).
