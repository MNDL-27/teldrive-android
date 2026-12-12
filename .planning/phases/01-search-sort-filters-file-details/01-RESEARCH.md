# Phase 1 (v0.3.0) Research — Search, Sort, Filters, Details & Settings

**Researched:** 2026-12-12
**Method:** Local OpenAPI (`api/teldrive.openapi.yaml`), upstream 1.8.3 `file_query_builder.go` / docs OpenAPI (`tgdrive/teldrive-docs`), Material3 1.5.0 sources jar, existing app sources (repositories, FilesViewModel/Screen, Theme, MainActivity, stores).
**Confidence:** High for both wire contracts (read directly); Medium for category-enum completeness on legacy (`other` coverage depends on server classification).

---

## Executive Summary

Phase 1 is an additive change on the verified Phase 4 browsing stack:

- **Modern search** = `search=<text>` query param on the existing `GET /v1/files` call (keep `scope=folder`, `parentId`, `limit`, cursor). Sort = `sort`/`order`; filter = `category` (array). All three ride the same endpoint, so cursor pagination continues to work with the query held constant across pages.
- **Legacy search** = `operation=find` + `query=<text>` on `GET /api/files`. Whole-drive text search uses `deepSearch=true&path=/` with no `parentId`, covering folders and files across descendants. Direct-child text search in an open folder uses `parentId=<folderId>`; at root it uses the root folder id learned from listing rows' `parentId` (with `nil` only as a fallback). Root sort/category-only changes instead keep `path=/` with no `parentId` so the original root listing is preserved. Legacy text search matches on a cleaned name (`teldrive.clean_name(name) &@~ clean_name(?)`); regex mode (`searchType=regex`) exists but stays out of scope in this phase.
- **Category filter** is an OR-union on both families (`category=image&category=video`…). Legacy treats a special `folder` pseudo-category as `type='folder'`; we deliberately do not expose it (kind badges already cover folders).
- **Sort** is `sort=name|updatedAt|size` + `order=asc|desc` on both families (Modern enum is `FileSort`, Legacy `FileQuerySort`). No folders-first (Phase 4 decision stands — approximate across pages).
- **Details** render from fields already on `DriveEntry` (no extra fetch). Legacy list responses omit `channelId`/`path`, so no channel row this phase.
- **Settings** holds only real state (server info, theme preference, clear in-memory download records, sign-out/change-server). No thumbnail/offline cache exists yet, so no cache-clearing button exists.

No new dependencies: `FilterChip`, `DropdownMenu`, `OutlinedTextField` are all in pinned Material3 1.5.0; DataStore preferences are already in use (`ProfileStore` precedent).

### Confidence Map

| Area | Level | Basis |
|---|---|---|
| Modern search/sort/filter params | **High** | Pinned local OpenAPI (`FileListQuery.search/searchType/category/sort/order`) |
| Legacy find operation + `parentId=nil` root | **High** | `applyFileSpecificFilters` vs `applyListFilters` read at tag 1.8.3 |
| Category enum set (`archive/audio/document/image/video/other`) | **High** (names) / **Medium** (classification coverage) | Docs OpenAPI `Category` enum; server-side classification not verified per-file |
| Theme preference persistence | **High** | `Theme.kt` read; DataStore preferences already used in `ProfileStore` |
| Settings cache semantics | **High** (absence proven) | No Room/offline cache in tree; Coil not yet wired (Phase 3) |

---

### Locked Decisions (CONTEXT recap)

D-01 single `FolderQuery` object; D-02 legacy root search via `parentId=nil`; D-03 search/filter/sort changes restart at page 1 (replace, generation-guarded); D-04 empty-query requests are byte-identical to Phase 4; D-05 details inside existing action sheet; D-06 settings = real state only; D-07 theme preference persisted; D-08 Settings pushed from Files header, Back returns.

---

## Standard Stack

No new third-party dependencies. `FilterChip`, `DropdownMenu`, `OutlinedTextField` (Material3 1.5.0), DataStore preferences (already pinned), existing `SessionManager`/`ProfileStore` patterns.

### Alternatives Considered

| Alternative | Why rejected |
|---|---|
| Whole-drive/deep search in this phase | Owner chose current-folder scope; legacy deep search requires `path` + `deepSearch=true` and recursive CTE — revisit only if asked later. |
| Regex search toggle (`searchType=regex`) | Text mode is the safe default on both families; regex input can error server-side (`applyDateFilters` returns 400 on bad filters) — out of scope. |
| Client-side sorting/filtering | Breaks pagination correctness (only the loaded page would sort). Server-side params are available on both families — use them. |
| Separate "Details" sheet type | Owner chose extending the existing action sheet; avoids a second metadata sheet + navigation state. |
| Thumbnail-cache clearing button in Settings | Coil cache does not exist until Phase 3; offline cache is v1.0.0. A button for nonexistent state would be fake — excluded per D-06. |
| Persisting download records in DataStore | Phase 4 completion state is intentionally in-memory; persisting it is a later hardening task (records already go stale when files move externally). |

---

## Architecture Patterns

### Query flow

```
FilesScreen ─ search text / sort / chips ─▶ FilesViewModel.FolderQuery
                                                │ (debounce 400ms on text only)
                                                ▼  restart at page 1 (generation++)
                                    FileRepository.listFolder(folderId, pageToken, query, profileGeneration)
                                        ├── Modern: GET /v1/files?scope=folder&parentId&search&sort&order&category&cursor&limit=100
                                        └── Legacy: GET /api/files?operation=find|list&query&parentId|nil&sort&order&category&page&limit=100
```

`FolderQuery` is a plain domain data class (`search: String`, `sortField: SortField`, `ascending: Boolean`, `categories: Set<DriveCategory>`) in `data/model/` — no generated enums cross the boundary (`ARCH-03` guard). Repositories map `DriveCategory`/`SortField` to wire strings (`updatedAt`, `name`, `size`; `image`, `video`, …).

### Modern call shape (verified params)

`listFiles(search = query.search.takeIf { it.isNotBlank() }, sort = query.sortField.toWire(), order = if (ascending) SortOrder.ASC else SortOrder.DESC, category = CSVParams(query.categories.sortedBy { it.ordinal }.map { it.toWire() }), scope = FileListScope.FOLDER, parentId = folderId, cursor = pageToken, limit = 100)`. The generated `FilesApi` types `category` as `CollectionFormats.CSVParams` (confirmed by the executing agent from the generated signature): the spec declares `explode: false`, so multiple selections serialize as a single comma-separated value (`category=image,video`), **not** repeated keys. Legacy keeps repeated keys. Executor reads the generated signature for exact names/types; enum rendering follows Phase 4 decode-test conventions.

### Legacy call shape (verified upstream)

When `query.search.isNotBlank()` or filters present: `operation=find`, `query=<text>` (only when non-blank), `parentId = folderId ?: "nil"`, `sort`, `order`, `category`. When query is empty (default state): `operation=list`, root `path=/` (Phase 4 behavior), nested `parentId=<id>`.

- `parentId=nil` → `parent_id is NULL`, i.e. the literal root row only. That is correct only as a fallback for direct-child root text search, not for root sort/category: sort/category must keep `path=/` so the root folder's children remain listed. Whole-drive search omits `parentId` and uses `deepSearch=true&path=/` (Pitfall 1).
- Text search is `teldrive.clean_name(name) &@~ teldrive.clean_name(?)` (case/spacing-insensitive match).
- Category chips union via OR (`category=? OR category=?`), `folder` pseudo-category maps to `type='folder'` (not exposed).

### Details block

Reads `DriveEntry` fields only: `name`, `kind`, `sizeBytes` (exact bytes formatted `1,234,567 B` + human-readable), `mimeType` (or "Unknown"), `encrypted`, `modifiedAtEpochMs` (medium date), `parentId` (shown as location id only if non-null; legacy `path` not mapped since mapper omits it).

### Settings & theme

- `SettingsStore` in `core/storage/` over DataStore preferences (`preferencesDataStoreFile(name = "settings")` or reuse the existing profile/preferences infrastructure): `theme_mode: String` (`system|light|dark`), `dynamic_color: Boolean` (default true), `Flow<Settings>` + `setThemeMode`/`setDynamicColor`. `MainActivity` collects and passes to `TeldriveTheme(darkTheme = …, dynamicColor = …)`.
- Settings screen gets `ServerProfile` (URL/version/apiFamily label) + auth-method label from the session gate; Sign out / Reset server reuse `FilesViewModel`'s dialog flow (or the shared `SessionManager.signOut/resetServer` directly with the same confirmation dialog pattern — executor picks the least-duplication route and records it).
- **Clear local download records** = `FilesViewModel.clearDownloadRecords()` → `state.download = null` (resets per-entry completion records for the current folder). Never deletes files. FilesScreen is reachable from Settings via Back without losing browse state (the Files ViewModel is keyed by profile and stays in the back stack).

---

## Pitfalls

### Pitfall 1: Legacy root find has different parameters for text search vs sort/category
`parentId=nil` matches only the literal root row, so using it for root sort/category replaces the root listing with that single row. Root sort/category-only changes must keep `path=/` with no `parentId`. Root direct-child text search instead uses the root folder id learned from listing rows' `parentId` (fallback `nil`), and whole-drive text search uses `deepSearch=true&path=/` with no `parentId`. Covered by `rootSortUsesPathInsteadOfNilToPreserveTheRootListing`, `rootSearchSendsFindWithNilParentIdAndNeverPath`, and `legacyRootTextSearchUsesParentIdLearnedFromTheListing`.

### Pitfall 2: Search state must not append or resurrect stale results
Debounced text creates a new query each keystroke; only generation-checked results land (the existing load-generation counter handles this). Pagination must carry the same `FolderQuery` across pages or results would mix filtered and unfiltered pages. Covered by VM tests (query captured per request, stale generation dropped).

### Pitfall 3: `category` serialization differs by family
Modern OpenAPI declares `explode: false`, and the generated client uses `CSVParams`: multiple categories must be one comma-separated value (`category=image,video`). Sending repeated Modern keys (`category=image&category=video`) makes the server read only the first value. Legacy uses Retrofit `List<String>` repeated keys, which ogen decodes correctly. Tests assert each family's exact form rather than assuming both repeat.

### Pitfall 4: Empty-state must be free
D-04 requires the default (no search/filters, default sort) request to equal the Phase 4 request exactly (Legacy `operation=list`, root `path=/`). A regression here silently switches every browse to find-mode. VM/repo tests assert default-path request shapes unchanged.

### Pitfall 5: Theme preference toggles should not nuke browsing state
`TeldriveTheme` recomposition recolors but the NavHost/Files ViewModel is keyed by profile; changing theme must not clear the browsing stack. Verified in the UAT checklist (rotation/theme change during browse).

### Pitfall 6: Settings Back behavior
Settings is pushed above Files; system Back must pop to Files (not exit), and Sign out from Settings must clear session and return to Login (SessionManager-driven, same as Files). Both covered in `TeldriveNavHostPolicyTest` if it asserts routes, else UAT.

---

## Validation Architecture

Framework/commands follow the project standard (`04-VALIDATION.md` pattern; JUnit4 + coroutines-test + MockWebServer, CI on GitHub Actions only). This research adds:

1. **Request-shape assertions** for the three query features on both families (recorded MockWebServer requests incl. repeated category params and `parentId=nil`).
2. **Default-path invariance** tests proving empty queries emit the Phase 4 request shape.
3. **VM query-state tests**: debounce generation, replace-on-search, pagination carries query, clear-records resets completion state.
4. **SettingsStore round-trip** (preferences read/write via existing JVM store patterns).
5. Device-only checks (theme toggle, chips/sort/search UX, details sheet content) live in `01-UAT.md` with the Phase 3/4 deferral rule.

Manual-only: search/sort/filter UX on a live server with enough files to paginate; details sheet; settings sign-out/back behavior; theme changes; rotation.

---

## Security (ASVS L1)

- Query text/categories/sort are user input → sent as Retrofit query params (encoded, never concatenated); legacy `searchType` fixed to `text` so no regex-injection surface is exposed.
- Credentials continue to attach only via `AuthInterceptor` (no new headers/paths). No new storage of secrets (SettingsStore holds only theme booleans).
- Details sheet shows entry metadata only — no server URLs with credentials, no log of search text.
- Settings "clear records" touches only in-memory UI state (no file deletion), so no destructive-action permission concerns; Sign out/Reset keep the existing generation-checked dialogs.

---

## Open Questions

### Resolved
1. Legacy root find representation → query-type specific: sort/category `path=/` with no `parentId`; root text search uses the learned root folder id (fallback `nil`); whole-drive uses `deepSearch=true&path=/` (verified by regression tests and the independent GLM review).
2. Details needs extra fetch? → No, entry fields suffice; legacy channel info unavailable → no channel row this phase.
3. Settings cache buttons? → None exist in this milestone; excluded per D-06.
4. Folders-first sorting → stays off (Phase 4 decision stands).

### Unresolved (device-evidence, owned by `01-UAT.md`)
1. Legacy clean-name text search behavior on real data (partial-word matches, case folding) — confirmed only by server code, needs live check on the maintainer's 1.8.3 server.
2. Category classification coverage (does the server mark everything the user expects as image/video/document, or does a lot land in `other`?) — device check.
3. Modern server behavior remains device-deferred globally (no 2.0.14+ instance available); MockWebServer covers params, not real responses.

---

## Sources

### Primary (HIGH — read directly this session)

- `api/teldrive.openapi.yaml:6049-6100` — `FileListQuery.searchType` (default text), `category` (array of `FileCategory`), `sort`/`order` (`FileSort`, `SortOrder`); enum bodies at 7010-7030.
- `tgdrive/teldrive@1.8.3` `pkg/services/file_query_builder.go`: `applyFindFilters`, `applyFileSpecificFilters` (`parentId=nil` special case, root `path` resolution), `applySearchQuery` (clean_name text match), `applyCategoryFilter` (OR-union, folder pseudo-category).
- `tgdrive/teldrive-docs` OpenAPI `Category` enum (`archive,audio,document,image,other,video`).
- `app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Theme.kt` (dynamic color + darkTheme parameters).
- `app/src/main/kotlin/io/github/mndl27/teldrive/data/repository/{ModernFileRepository,LegacyFileRepository}.kt`, `data/remote/LegacyFilesApi.kt` (Phase 4 call shapes).
- Material3 1.5.0 sources jar (BOM 2026.11.01) — `FilterChip`/`DropdownMenu`/`PullToRefreshBox` stable (as verified in Phase 4 research).

### Secondary (MEDIUM)

- Server-side category classification coverage per file type (needs live data).
- Legacy text-search matching behavior beyond the SQL function name (needs live data).
