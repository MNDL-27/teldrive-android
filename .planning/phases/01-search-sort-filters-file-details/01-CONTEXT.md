# Phase 1 (v0.3.0): Search, Sort, Filters & File Details - Context

**Gathered:** 2026-12-12
**Discussed:** 2026-12-12 — owner-confirmed (see `01-DISCUSSION-LOG.md`); all five questions selected the recommended option
**Status:** Ready for planning

<domain>
## Phase Boundary

Phase 1 of v0.3.0 adds discovery features to the shipped Phase 4 file browser (`FILES-04`, `FILES-06`, `SETTINGS-01`):

- **Search** scoped to the current folder on both families: Modern `search` query on `GET /v1/files` (with `scope=folder`, `parentId`), Legacy `operation=find` with `query` + folder scoping (`parentId=<id>`, or `parentId=nil` at root). Debounced input (400ms) replaces the listing rather than appending; stale in-flight results are dropped by generation.
- **Sort controls** Name / Date / Size + direction, mapped to `sort=name|updatedAt|size` + `order=asc|desc` on both families (server-side, so pagination order is consistent). No folders-first (Phase 4 decision stands).
- **Category filter chips** (Images, Videos, Audio, Documents, Archives, Other) multi-select union → `category` array param on both families; "Other" is the real server category, not a client-side catch-all.
- **File details** rendered inside the existing file action sheet (D-13 from Phase 4): full name, kind, exact byte size, MIME type, encrypted flag, modified date, and parent/location when the server supplies it — no extra network fetch.
- **Settings screen** with real state only: server URL/version/auth-method label, theme preference (system/light/dark + dynamic-color toggle on API 31+), **Clear local download records** for the current folder (in-memory completion state only — never deletes files), and the existing Sign out / Change server actions.

Out of scope (unchanged): file mutations (`FILES-05`, Phase 2), thumbnails/preview (`FILES-07`, Phase 3), background transfers (v0.4.0), multi-profile/TOFU/proxy headers (v0.5.0), offline directory cache and thumbnail cache (`CACHE-01` is v1.0.0, thumbnail cache exists only from Phase 3) — so the settings screen deliberately has no cache-clearing button for either of those.

</domain>

<decisions>
## Implementation Decisions

### Discovery (search/sort/filter)

- **D-01 (One query object per folder, no wire branching in the UI):** `FilesViewModel` holds a `FolderQuery(search, sortField, sortOrder, categories)` state; repositories take it as one parameter object. Modern sends `search`, `sort`, `order`, `category` alongside `scope=folder`/`parentId`/`cursor`; Legacy sends `operation=find` when searching, `query`, `parentId` (or `nil` at root), `sort`, `order`, `category` — `operation=list` only when the query is empty. The screen never sees wire enums.
- **D-02 (Legacy root scope depends on query type):** Root sort/category-only changes send `operation=find` with `path=/` and no `parentId`, preserving the original root listing; root direct-child text search uses the root folder id learned from listing rows' `parentId` (with `nil` only as a fallback), and whole-drive text search uses `deepSearch=true&path=/` with no `parentId`. Nested folders always use `parentId=<uuid>`. Using `parentId=nil` for root sort/category would return only the drive's literal root row (verified on device and in `01-RESEARCH.md` Pitfall 1).
- **D-03 (Search replaces, never appends):** Typing debounces 400ms then starts a fresh page-1 load of the current folder with the query applied; pagination continues with the same query parameters. Clearing search restores the unfiltered listing. Stale results are dropped via the existing load-generation counter. Categories/sort changes also restart at page 1 (same as search).
- **D-04 (Empty-query fast path):** An empty search with no category filters and default sort sends exactly the Phase 4 request shape (Modern: `scope=folder` only; Legacy: `operation=list`, root `path=/`), so Phase 4 tests keep passing unchanged and the hot path costs nothing new.

### Details & Settings

- **D-05 (Details inside the existing sheet):** The Phase 4 `ModalBottomSheet` grows a details block (full name, kind, formatted exact bytes, MIME, encrypted flag, modified date, parent/location if present) above the contextual actions. No second sheet type, no extra fetch (legacy list responses omit `channelId`, so no channel row is shown in this phase).
- **D-06 (Real state only in Settings):** Settings shows server URL/version/auth label; theme preference (System/Light/Dark + Dynamic color toggle visible on API 31+); **Clear local download records** resets the ViewModel's per-entry completion state for the current folder (download records are in-memory only in v0.3.0 — it never deletes files in Downloads); Sign out / Change server keep the existing confirmation dialogs. A thumbnail-cache button and an offline-directory-cache button are explicitly excluded (neither cache exists yet).
- **D-07 (Theme preference is persisted):** A small `SettingsStore` (DataStore preferences, `core/storage/`) persists `theme_mode` (`system|light|dark`) and `dynamic_color` (bool, default true) across restarts. `MainActivity` passes these to `TeldriveTheme`. Defaults are unchanged from Phase 4 behavior (system theme, dynamic color on API 31+).
- **D-08 (Settings reachable from Files, back returns to Files):** Settings is a new `AppRoute.Settings` pushed from an overflow (⋮) action on the Files header; system Back pops back to Files without losing the browse stack. Settings does not clear the browsing ViewModel unless sign-out/reset actually executes.

### Claude's Discretion

- Exact chip/sort-menu components from pinned Material3 1.5.0 (`FilterChip`, `DropdownMenu`) — stable, no new dependencies.
- Whether category chips include a "Folders" pseudo-category: no — server `folderCategory` handling on legacy is type-based, not a category; Phase 4 kind badges already cover folders.
- Exact copy for the settings entries (locked in `01-UI-SPEC.md`).
- Whether the search field is an always-visible text field under the breadcrumbs (chosen in UI-SPEC) vs an expanding icon field.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Project Planning & Prior Decisions
- `.planning/ROADMAP.md` (v0.3.0 Phase 1 goal/criteria)
- `.planning/REQUIREMENTS.md` — FILES-04, FILES-06, SETTINGS-01
- `.planning/STATE.md` — carried decisions/blockers
- `.planning/milestones/v0.2.0-phases/04-folder-browsing-downloads-e2e/04-CONTEXT.md` — D-01/D-02 (repository selection), D-03/D-04 (pagination), D-13 (file action sheet), D-12 (UAT deferral rule)
- `.planning/milestones/v0.2.0-phases/04-folder-browsing-downloads-e2e/04-RESEARCH.md` — verified wire contracts both families
- `.planning/milestones/v0.2.0-phases/03-authentication-flow/03-CONTEXT.md` — D-10 (401 contract)

### API Contract & Code
- `api/teldrive.openapi.yaml` — `GET /v1/files` (`search`, `searchType`, `category`, `sort`, `order` params; `FileSearchType`, `FileCategory`, `FileSort`, `SortOrder` enums)
- Legacy 1.8.3 (verified in `01-RESEARCH.md`): `file_query_builder.go` `applyFindFilters`, `applyFileSpecificFilters` (`parentId=nil` special case), `applyCategoryFilter` (OR-union), `applySearchQuery` (text = clean_name match)
- `app/src/main/kotlin/io/github/mndl27/teldrive/data/repository/{ModernFileRepository,LegacyFileRepository,FileRepository}.kt`
- `app/src/main/kotlin/io/github/mndl27/teldrive/feature/files/{FilesViewModel,FilesScreen}.kt`
- `app/src/main/kotlin/io/github/mndl27/teldrive/navigation/{TeldriveNavHost,AppRoute}.kt`
- `app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Theme.kt`, `MainActivity.kt`
- `app/src/main/kotlin/io/github/mndl27/teldrive/core/storage/{ProfileStore,ServerProfile}.kt` (preference-store precedent)

</canonical_refs>
