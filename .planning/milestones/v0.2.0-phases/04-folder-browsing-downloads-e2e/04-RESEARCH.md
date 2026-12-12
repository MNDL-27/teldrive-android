# Phase 4 Research — Folder Browsing, Downloads & E2E

**Researched:** 2026-12-12
**Artifacts verified:** local `api/teldrive.openapi.yaml` (pinned 2.0.14), in-repo generated-API usage in tests, `tgdrive/teldrive@1.8.3` Go sources, `tgdrive/teldrive-docs` OpenAPI, Compose BOM 2026.11.01 POM (dl.google.com), Material3 1.5.0 sources jar, Android `MediaStore.Downloads` reference, existing app sources/tests.
**Confidence:** High for Modern contract, legacy contract, storage APIs, and Compose APIs (all read directly in this session). Medium for two server-behavior items that only a live device run can settle (flagged in §Open Questions).

---

## Executive Summary

Phase 4 is a dual-backend browsing + download feature over contracts that are already pinned in this repo or verified upstream:

- **Modern (2.0.14+):** `GET /v1/files` is cursor-paginated (`scope=folder`, `parentId`, `limit`, opaque `cursor`/`nextCursor`); downloads stream from `GET /v1/files/{fileId}/content/{fileName}`. Generated Kotlin types already exist (`data.remote.generated`), with `dateLibrary=string` (timestamps arrive as `String`), `UUID → String` type mappings, `UPPERCASE` enum naming, and the `size` JSON field rendered as `propertySize`. A repo test already decodes a folder + opaque cursor through the generated `FilesApi` (`DefaultAppContainerTest.generatedFilesApiDecodesAFolderAndTheOpaqueNextCursor`), which anchors the mapping work.
- **Legacy (1.8.3):** `GET /api/files` is page-based (`operation=list`, `page`/`limit`, `meta{count,totalPages,currentPage}`); **root listing requires `path=/`** (resolves to `parent_id IS NULL`) — `parentId=nil` is only special-cased by the find operation and returns empty for listing. Nested folders use `parentId=<uuid>`. Downloads stream from `GET /api/files/{id}/{name}?download=1` with the existing scoped `access_token` cookie. The upstream mapper emits exactly `id, name, type, mimeType, encrypted, updatedAt` always, plus optional `parentId, size, category, hash` — the manual DTO defaults accordingly.
- **Downloads:** No new dependencies. API 29+ uses `MediaStore.Downloads` (`IS_PENDING` lifecycle, no permission); API 26–28 (kept by Phase 1 `D-04`, `minSdk 26`) writes into public Downloads behind `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion=28`) and shares via `FileProvider`. One download at a time, chunked streaming with progress, partials deleted on failure/cancel.

### Confidence Map

| Area | Level | Basis |
|---|---|---|
| Modern list/download contract | **High** | Pinned local OpenAPI + generated-code config + existing decode test |
| Legacy list/download contract | **High** | Upstream `file.go`/`file_query_builder.go`/`mapper.go` @1.8.3 + docs OpenAPI |
| Legacy page-offset quirk impact | **Low (unverified)** | Server code shows `Offset(max((page-1)*limit, 1))`; real-world effect needs the live 1.8.3 device check in `04-UAT.md` |
| MediaStore / FileProvider APIs | **High** | Android reference + SDK facts (API 26/29 boundaries) |
| Compose pull-to-refresh & list APIs | **High** | Material3 1.5.0 sources jar read directly (`PullToRefreshBox` stable, no opt-in) |
| Encrypted-entry streaming transparency | **Medium** | Both servers stream stored bytes; whether encrypted files decrypt server-side for download is only provable on device |

---

### Locked Decisions

Summary of `04-CONTEXT.md` (the authoritative decision record; research below proves each is implementable as written). The five owner questions in `04-DISCUSSION-LOG.md` (discussed 2026-12-12, after the first research draft) confirmed every recommended option — keep API 26 fallback, both families in Phase 4, stay-in-list Open/Share on completion, public Downloads destination, foreground-only downloads — and explicitly rejected the alternatives (raise `minSdk` to 29, modern-only first, auto-open, ask-every-time, app-private storage, background service now), so no plan restructuring resulted. A second gray-area round the same day (also in `04-DISCUSSION-LOG.md`) then settled the remaining interaction defaults: **file-row tap opens an action sheet** (new `04-CONTEXT.md` D-13 — button-only and tap-to-download alternatives rejected), **pure server order** (folders-first client sorting rejected as approximate across pages; in-phase sort controls deferred to `FILES-04`), auto-rename `(1)` duplicates, Open/Share-only completed rows, and footer session buttons — all now owner-confirmed and reflected in `04-UI-SPEC.md` / Plan 04-03.

- **D-01** One browsing UI; repository selected by `profile.apiFamily`. **D-02** Domain mapping only inside `data/` (`ARCH-03`). **D-03** Modern: `scope=folder`, `limit=100`, cursor threading, no sort/search params this phase. **D-04** Legacy: `operation=list`, root `path=/`, nested `parentId`, page-token has-more. **D-05** VM-side dedupe by id; pull-to-refresh resets to page 1.
- **D-06** Downloads land in Android Downloads; one at a time; cancel deletes partials. **D-07** MediaStore on API 29+, legacy public-Downloads + `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion=28`) on API 26–28; `minSdk` stays 26. **D-08** Chunked streaming only (never whole-file buffering), no Range/resume this phase. **D-09** Open/Share via `ACTION_VIEW`/`ACTION_SEND` with read-grant flags; `FileProvider` only for legacy-fallback files.
- **D-10** Session controls (Verify/Sign out/Change server) migrate unchanged; live `401` keeps the Phase 3 interceptor contract. **D-11** Breadcrumb stack in VM; system Back pops folders. **D-12** Device checks that cannot run are recorded deferred-with-reason, never passed (Phase 3 closure precedent).

### Claude's Discretion (resolved by research where noted)

- Generated `FilesApi.downloadFile` shaping: **decision rule locked** (see Pattern 1) — executor verifies the generated return type after `:app:openApiGenerate` and falls back to a manual `@Streaming` adapter if it is not a streaming `ResponseBody`.
- Chunk size (64 KiB chosen in 04-02), progress cadence (per chunk), filename cap (200 chars) — all safe defaults, no further research needed.
- Legacy page-offset compensation: **not** decided in code; deferred to device evidence (`04-UAT.md` Test 2) per Pitfall 3.

### Deferred Ideas (OUT OF SCOPE)

Search/sort/filters (`FILES-04`), mutations (`FILES-05`), details sheet (`FILES-06`), thumbnails/preview (`FILES-07`) → v0.3.0. Background WorkManager downloads, resume, queues, transfers screen → v0.4.0. Multi-profile/failover → v0.5.0. None of these block Phase 4.

---

## Standard Stack

**No new third-party dependencies are introduced by this phase.** Everything needed is already pinned and FOSS-verified in `gradle/libs.versions.toml` / `app/build.gradle.kts`:

### Core (already active)

| Library | Version (pinned) | Phase 4 use |
|---|---|---|
| Kotlin + Coroutines | 2.4.21 / coroutines-test 1.11.0 | Repositories, downloader, VM state machines |
| OkHttp + MockWebServer | 5.5.1 | Authenticated clients; streaming bodies; JVM fixtures |
| Retrofit | 3.0.0 | Generated `FilesApi`; manual `LegacyFilesApi` |
| kotlinx-serialization JSON | 1.13.0 | Legacy manual DTOs (`data/remote/`) |
| Compose BOM / Material3 | 2026.11.01 / **1.5.0** (verified via BOM POM on dl.google.com) | `LazyColumn`, `PullToRefreshBox`, rows/dialogs |
| Navigation 3 | 1.2.2 | Existing `AppRoute.Files` entry (rewired in 04-03) |
| JUnit 4 | 4.13.2 | Repository/downloader/VM suites |

### Alternatives Considered (and rejected)

| Alternative | Why rejected |
|---|---|
| `DownloadManager` system service for downloads | Opaque progress/cancel semantics, no progress-to-UI without polling broadcasts, complicates the VM single-download state machine; direct streaming gives exact progress + cleanup (D-08). Revisit only if v0.4.0 background transfers need it. |
| Raising `minSdk` to 29 to skip the legacy writer | Phase 1 `D-04` deliberately kept 26 and reserved the fallback for this phase; the legacy writer is ~1 file behind the same interface. |
| Coil thumbnails / preview | `FILES-07` is v0.3.0 scope; Coil is already catalogued (`coil-network-okhttp`) but unused here. |
| Sharing the raw server (http) URL | Credentials/cookies must never leave via share intents (T-04-07); only downloaded local `Uri`s are shared. |

---

## Architecture Patterns

### System Overview

```
FilesScreen (feature/files)  --state/actions-->  FilesViewModel
                                                      |  selects by profile.apiFamily
                                    +-----------------+------------------+
                                    |                                    |
                         ModernFileRepository                 LegacyFileRepository
                         (generated FilesApi)                 (manual LegacyFilesApi)
                                    |                                    |
                                    +-----------------+------------------+
                                                      | listFolder / openDownload
                                              FileRepository (data/repository)
                                                      |
                            AuthInterceptor (existing): Bearer/API-key (Modern)
                            or scoped access_token Cookie (Legacy183), 401 contract

FilesViewModel --owns single Job--> StreamDownloader (data/download)
                                      |  copy loop, progress, abort/commit
                              DownloadsWriter (core/storage)
                                |- MediaStoreDownloadsWriter      (API 29+)
                                |- LegacyExternalDownloadsWriter  (API 26–28, FileProvider)
```

### Recommended Project Structure (new files only; placeholders deleted in 04-03)

```
app/src/main/kotlin/io/github/mndl27/teldrive/
  data/model/FileModels.kt                  # DriveEntry, DriveEntryKind, FilePage
  data/repository/FileRepository.kt         # contract
  data/repository/ModernFileRepository.kt   # generated FilesApi mapping
  data/repository/LegacyFileRepository.kt   # manual API mapping (+ DTOs)
  data/remote/LegacyFilesApi.kt             # manual Retrofit list/stream
  data/download/StreamDownloader.kt         # chunked copy engine + DownloadProgress
  core/storage/DownloadsWriter.kt           # contract + DownloadedFile (string Uri)
  core/storage/DownloadFileNames.kt         # pure sanitize/dedupe
  core/storage/MediaStoreDownloadsWriter.kt
  core/storage/LegacyExternalDownloadsWriter.kt
  core/storage/DownloadsWriterFactory.kt
  feature/files/FilesViewModel.kt           # replaces FilesPlaceholderViewModel
  feature/files/FilesScreen.kt              # replaces FilesPlaceholderScreen
app/src/main/res/xml/file_paths.xml         # FileProvider: external-path Download/ only
```

### Pattern 1: Dual-API Contracts & Verified Wire Payloads

#### 1A. Modern (`2.0.14+`) `[VERIFIED: api/teldrive.openapi.yaml + app/build.gradle.kts generator config + DefaultAppContainerTest]`

- Generator config (`app/build.gradle.kts:89-133`): `kotlin`/`jvm-retrofit2`, `dateLibrary=string` (all date-times are `String` — parse manually), `UUID`/`uuid`/`URI`/`uri → String` type mappings, `enumPropertyNaming=UPPERCASE`, `useCoroutines=true`. Consequences proven by the existing decode test: `folder.id: String`, `folder.kind: FileKind` (`FileKind.FOLDER`), `body.items`, `body.nextCursor: String?`.
- Listing call shape for 04-01 (executor confirms exact parameter names/order in generated `FilesApi` after `:app:openApiGenerate`): `listFiles(cursor = pageToken, limit = 100, scope = FileListScope.FOLDER, parentId = folderId)` with all other parameters defaulted/omitted. **Never send `parentId` at root** and never send sort/search parameters this phase.
- Mapping rules: `kind == FOLDER → DriveEntryKind.Folder` else `File`; `sizeBytes = entry.propertySize` (generated name for JSON `size` — verify in generated source; Phase 1 recorded this rename); `modifiedAtEpochMs` from `modTime` via guarded `Instant.parse` (copy `ModernAuthRepository.parseIsoInstantEpochMs` approach); missing optionals → nulls.
- Download: prefer generated `downloadFile(fileId, fileName)` **iff** it returns a streaming `okhttp3.ResponseBody`; otherwise a manual `@Streaming` method in `data/remote/` (QR-poll precedent). Send no `range`/`ifNoneMatch`/`download` params in this phase. Treat non-200 via the existing `httpFailure` table and close error bodies; on 200 return the body unconsumed (04-02 owns consumption via `use {}`).

#### 1B. Legacy (`1.8.3`) `[VERIFIED: tgdrive/teldrive@1.8.3 pkg/services/file.go, file_query_builder.go, pkg/mapper/mapper.go; tgdrive/teldrive-docs OpenAPI]`

- List endpoint `GET /api/files` (`Files_list`/`FilesList`): query defaults `operation=list`, `status=active`, `sort=name`, `order=asc`, `limit=500`, `page=1`. Phase 4 sends `operation=list&status=active&sort=name&order=asc&limit=100&page=<n>` plus exactly one of `path=/` (root) or `parentId=<folderId>` (nested).
- **Root trap (verified in `applyListFilters`, `file_query_builder.go:67`):** with `operation=list`, `parentId` is applied literally (`parent_id = ?`). `parentId=nil` → `parent_id = 'nil'` → empty page. The `"nil"` special case exists only in `applyFileSpecificFilters` (find operation). Root **must** use `path=/` (→ `resolvePathID` nil → `parent_id IS NULL`). Unresolvable paths yield an empty page (`1 = 0`), not an error.
- Response `FileList { items: File[], meta: { count, totalPages, currentPage } }`, `totalPages = ceil(count/limit)`. Has-more ⇔ `currentPage < totalPages`.
- `File` wire fields actually emitted (`mapper.ToFileOut`): always `id, name, type, mimeType, encrypted, updatedAt`; when non-null server-side: `parentId, size, category, hash`. (`path`/`channelId` exist in the docs schema/model but the mapper does not set them on list responses — DTO defaults must not require them.) `type ∈ {"folder","file"}` per docs schema.
- Download `GET /api/files/{id}/{name}?download=1` (`FilesStream`, `file.go:794`): cookie auth (`access_token`) or `?hash=` (unused); `200` full / `206` single-range; headers `Content-Type` (file MIME or default), `Content-Length`, quoted-md5 `ETag`, `Last-Modified`, `Accept-Ranges: bytes`; zero-size → immediate `200` CL 0. Phase 4 sends no `Range`.
- Offset quirk (`buildFileQuery:223`): `Offset(max((page-1)*limit, 1))`. Page 1 therefore starts at offset 1 in the SQL — whether the first row is dropped in practice depends on the CTE scan. **Unresolved until device UAT** (see Open Questions); client requests `page=1` first and must not pre-compensate.

### Pattern 2: Repository Shape & Error Mapping (`data/repository/`)

Mirror `ModernAuthRepository`/`LegacyAuthRepository` exactly, since `AuthInterceptor` owns credential attachment and the `401` lifecycle:

```kotlin
interface FileRepository {
    suspend fun listFolder(folderId: String?, pageToken: String?, profileGeneration: Long?): AuthResult<FilePage>
    suspend fun openDownload(entry: DriveEntry, profileGeneration: Long?): AuthResult<ResponseBody>
}
```

- Lazy `authenticatedRetrofit` via the injected factory; `api<T>(profileGeneration)` copy of the auth repositories' `forProfile` pattern.
- `authenticatedCall` discipline copied per-repo (small private helpers; the auth repos already duplicate this shape — follow suit rather than refactoring auth code in this phase). **Exact tables (verified in source, plan-check 2026-12-12 — earlier draft conflated them):** Modern generic `httpFailure` = `3xx → BlockedRedirect`, else `NetworkError` (a `401` reaching the repository is post-interceptor, i.e. refresh already failed/absent, so `NetworkError` is correct there; only credential-paste `verifiedUser` special-cases `401/403 → InvalidCredential`). Legacy `httpFailure` = `401/403 → InvalidCredential`, `3xx → BlockedRedirect`, else `NetworkError`. Exceptions: Modern `authenticatedCall` maps `IOException → NetworkError` (no `ConnectionLost`); Legacy `toFailure` maps cleartext/TLS precisely and falls back per-call. File repositories copy their own family's helpers verbatim; tests pin these exact values.
- Every `Response` body/errorBody closed deterministically; download bodies returned **unconsumed** on success only.
- A `401` from listing/download is still just a failure return for the repo; the interceptor has already attempted serialized refresh (Modern `TokenPair`) or invalidated the credential (`onUnauthorized` → Login) before the response reaches the repository. Repositories never clear credentials themselves.

### Pattern 3: Streaming Download Engine + Storage Writers (`data/download/`, `core/storage/`)

Android APIs must not leak into JVM-tested layers (`android.net.Uri`, `MediaStore`, `Environment` are stubs/throws under plain JUnit):

```kotlin
// core/storage/DownloadsWriter.kt — pure Kotlin, zero Android imports
interface DownloadsWriter {
    suspend fun open(): OutputStream
    suspend fun commit(): DownloadedFile          // string Uri by design
    suspend fun abort()
}
data class DownloadedFile(val uri: String, val displayName: String)
```

Engine invariants (04-02): single writer instance per download; `abort()` exactly once on error/cancel, `commit()` exactly once on success; body closed via `use {}` on every path; `ensureActive()` per 64 KiB chunk; progress `(copied, total)` with total = `Content-Length` → `entry.sizeBytes` → null.

Writer specifics (verified against Android reference in this session):
- **MediaStore (API 29+):** insert `MediaStore.Downloads.EXTERNAL_CONTENT_URI` with `DISPLAY_NAME` (sanitized), `MIME_TYPE` (entry MIME or `application/octet-stream`), `RELATIVE_PATH = "Download/"`, `IS_PENDING = 1`; stream via `openOutputStream(uri, "w")`; commit = `IS_PENDING = 0` update; abort = `resolver.delete(uri, null, null)`. Duplicate names are auto-renamed by the resolver.
- **Legacy (API 26–28):** `File(Environment.getExternalStoragePublicDirectory(DIRECTORY_DOWNLOADS), dedupedName)` + `FileOutputStream`; commit returns `FileProvider.getUriForFile(ctx, "${packageName}.fileprovider", file)`; abort deletes the file. Requires the runtime grant (04-03 owns the request; 04-02 writers assume it).
- **Factory:** `DownloadsWriterFactory.create(ctx, entry)` picks by `SDK_INT >= Q`, normalizing `applicationContext` internally.

### Pattern 4: `FilesViewModel` State Machine (`feature/files/`)

Evolve `FilesPlaceholderViewModel` (do not fork-and-abandon): keep `FilesConfirmationDialog`/`FilesSessionFeedback`, snapshot-generation discipline, duplicate-tap guards, and the 8s best-effort logout verbatim; add:

- Breadcrumb stack `List<FolderRef>` with root sentinel `FolderRef(null, "")`; a monotonically increasing navigation generation so stale page results (slower earlier folder) are dropped.
- Page state per current folder: `entries`, `nextPageToken`, `isLoading/isRefreshing/isLoadingMore`, `endReached (= token == null after a successful page)`, first-page vs load-more failures kept separate so pull-to-refresh/retry semantics stay independent.
- Append dedupe by `DriveEntry.id` (first wins) — defense against cursor/page overlap and the legacy offset quirk producing a repeated boundary row in some conditions.
- Single `downloadJob`: `download()` no-ops while one is active; permission gate (`NeedsPermission`) only when `SDK < 29 && !hasPermission` (injected seams, defaults never consult Android on API 29+); `confirmDialog()` cancels the job before sign-out/reset; `onCleared()` cancels.

### Pattern 5: Compose Browsing UI (`feature/files/FilesScreen.kt`)

Verified against **Material3 1.5.0 sources** (the version the pinned BOM 2026.11.01 resolves to — confirmed in the BOM POM):

```kotlin
@Composable
fun PullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    state: PullToRefreshState = rememberPullToRefreshState(),
    contentAlignment: Alignment = Alignment.TopStart,
    indicator: @Composable BoxScope.() -> Unit = { ... },
    enabled: Boolean = true,
    threshold: Dp = PullToRefreshDefaults.PositionalThreshold,
    content: @Composable BoxScope.() -> Unit,
)
```

`PullToRefreshBox` is **stable** in 1.5.0 (no `@ExperimentalMaterial3Api` on the component), designed to wrap a `LazyColumn`. Load-more trigger: `LazyListState.snapshotFlow { layoutInfo.visibleItemsInfo.lastOrNull()?.index }` collected in `LaunchedEffect`, firing `loadMore()` when within 3 of the end and the VM is idle — the VM-side in-flight guard makes duplicate triggers harmless. System Back uses `BackHandler(enabled = breadcrumbs.size > 1)`. The list body must be full-width (not `ServerFlowLayout`'s centered 560dp column); header/footer reuse existing components.

### Anti-Patterns to Avoid

- Hand-concatenating download URLs from entry names (always Retrofit `@Path` encoding).
- Sending `parentId=nil` for legacy root listing (returns empty — Pitfall 2).
- Referencing `data.remote.generated` from `feature/` or `core/` (guard test fails the build).
- Holding an open download `ResponseBody` across profile/sign-out changes (cancel the job first — Pattern 4).
- Requesting `WRITE_EXTERNAL_STORAGE` on API 29+ or treating denial as a generic network error (dedicated permission-denied copy).
- Buffering download bodies (`readBytes()`, `body.string()`) — streaming only (Pitfall 5).

---

## Pitfalls

### Pitfall 1: Generated DTO property/enum naming surprises
`size`→`propertySize`, `dateLibrary=string` (timestamps are `String`, not `Instant`), `UUID→String`, UPPERCASE enums (`FileKind.FOLDER`). **Avoidance:** executor reads generated sources after `:app:openApiGenerate` in 04-01 Task 1 (already in the plan's `read_first`/action); never copy property names from the YAML or from memory. The existing decode test (`DefaultAppContainerTest:416-439`) is the ground-truth example.

### Pitfall 2: Legacy root listing via `parentId=nil` silently returns empty
`applyListFilters` (1.8.3) treats `parentId` literally; only the *find* operation special-cases `"nil"`. **Avoidance:** root = `path=/`, nested = `parentId`, asserted from recorded MockWebServer requests in `LegacyFileRepositoryTest` (04-01 Task 2) — not from response shapes alone.

### Pitfall 3: Legacy page-offset quirk may drop or repeat a boundary row
`buildFileQuery` offsets by `max((page-1)*limit, 1)`. If page 1 truly skips the first row, listings would miss an entry; VM id-dedupe (D-05) masks repeats but not omissions. **Avoidance:** ship `page=1`-first as planned; `04-UAT.md` Test 2 explicitly checks the first root entry on the maintainer's live 1.8.3 server; any compensation (e.g. indexing shift) is a follow-up decision recorded in `04-01-SUMMARY.md`, not a blind pre-fix.

### Pitfall 4: `401` mid-download and interceptor replay
The authenticated client disables redirects and the interceptor replays a `401`'d request once after refresh. For a streaming `GET` this replay happens **before** body consumption (the downloader hasn't opened the writer yet), so retry is safe — but only if `openDownload` returns the *final* response body and the engine never retries a partially-copied stream itself. **Avoidance:** engine does zero retries; a second `401` surfaces as `InvalidCredential` failure with partial abort; session routing to Login remains the interceptor/`SessionManager` contract (D-10).

### Pitfall 5: Whole-file buffering / unbounded memory on large files
Teldrive files routinely exceed heap limits. **Avoidance:** 64 KiB chunk loop with `use {}` closes (04-02), progress per chunk, cancellation checked per chunk; tests use streaming fakes that would OOM/behave observably differently if buffered (byte-count assertions on the fake writer).

### Pitfall 6: MediaStore pending rows leaked as visible partials
Inserting without `IS_PENDING`, or forgetting delete-on-abort, litters Downloads with truncated files other apps can open. **Avoidance:** `IS_PENDING=1` at insert, cleared only in `commit()`; `abort()` deletes the row/file on every error/cancel path (engine tests assert abort-exactly-once; device UAT Test 1 checks Downloads contents after a cancelled download).

### Pitfall 7: Filename traversal and collisions from server-controlled names
Entry names are untrusted strings rendered into paths/intents. **Avoidance:** `sanitizeDownloadDisplayName` (strip separators/`..`/controls, cap 200 chars) + `dedupeDownloadDisplayName` for the legacy writer; MediaStore receives only `DISPLAY_NAME` values. Covered by pure-JVM table tests (04-02).

### Pitfall 8: Background throttling kills long downloads (accepted MVP limitation)
Without a foreground service, Android may throttle/kill the process during a long download while the user is elsewhere — the same failure class Phase 3 fixed for auth sockets with `AuthKeepAliveService`. Phase 4 downloads are foreground-only by design (progress UI in-app); background transfers are v0.4.0 scope. **Avoidance for MVP:** single-download + visible progress + cancel; do not claim background reliability in UAT or copy.

---

## Code Examples

### Modern list call (04-01 Task 1; confirm names against generated source)

```kotlin
val response = filesApi.listFiles(
    cursor = pageToken,               // null on first page
    limit = 100,
    scope = FileListScope.FOLDER,
    parentId = folderId,              // null at root
)
val body = response.body()
val page = FilePage(
    entries = body.items.map { entry -> DriveEntry(...) },   // propertySize, kind, modTime...
    nextPageToken = body.nextCursor,                          // null = end of folder
)
```

### Legacy manual API (04-01 Task 2)

```kotlin
internal interface LegacyFilesApi {
    @GET("files")
    suspend fun listFiles(
        @Query("operation") operation: String = "list",
        @Query("status") status: String = "active",
        @Query("path") path: String?,
        @Query("parentId") parentId: String?,
        @Query("page") page: Int,
        @Query("limit") limit: Int = 100,
        @Query("sort") sort: String = "name",
        @Query("order") order: String = "asc",
    ): Response<LegacyFileListResponse>

    @Streaming
    @GET("files/{id}/{name}")
    suspend fun download(
        @Path("id") id: String,
        @Path("name") name: String,
        @Query("download") download: Int = 1,
    ): Response<ResponseBody>
}
```

### Stream copy loop (04-02 Task 1, abridged)

```kotlin
body.use { input ->
    val writer = writerFactory(entry)
    try {
        writer.open().use { out ->
            val buffer = ByteArray(64 * 1024)
            var copied = 0L
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = input.read(buffer)
                if (read < 0) break
                out.write(buffer, 0, read)
                copied += read
                onProgress(DownloadProgress(copied, totalBytes))
            }
        }
    } catch (e: CancellationException) { writer.abort(); throw e }
      catch (e: IOException) { writer.abort(); return AuthResult.Failure(...) }
    writer.commit()
}
```

### MediaStore insert (04-02 Task 2, abridged)

```kotlin
val values = ContentValues().apply {
    put(MediaStore.Downloads.DISPLAY_NAME, sanitizeDownloadDisplayName(entry.name))
    put(MediaStore.Downloads.MIME_TYPE, entry.mimeType ?: "application/octet-stream")
    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
    put(MediaStore.Downloads.IS_PENDING, 1)
}
val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
    ?: throw IOException("Downloads insert failed")
```

---

## Validation Architecture

Framework and commands are set in `04-VALIDATION.md` (JUnit 4 + coroutines-test + MockWebServer 3; execution on GitHub Actions via `ci.yml` per `AGENTS.md`). This research adds three decisions the validation file already encodes:

1. **Repository contracts are proven at the wire level** (recorded MockWebServer requests: query params, headers, paths) — not just response mapping — because the legacy root/offset traps (Pitfalls 2–3) are invisible to response-only assertions.
2. **The download engine is proven without Android types** (fake `DownloadsWriter` + string Uris), reserving device-only verification for the two Android writers, permission flow, and intent behavior (`04-UAT.md` Tests 1–4).
3. **Generated-API drift is a build-time gate**, not a review hope: `:app:openApiGenerate` + `:app:verifyGeneratedOpenApiDebug` run before tests in CI, so a signature surprise fails fast in 04-01's verify step.

Manual-only verifications (device E2E, legacy-live-server quirks, API 26–28 fallback, rotation/200% font) are enumerated in `04-VALIDATION.md` §Manual-Only and owned by 04-04's `04-UAT.md`, with the Phase 3 deferral rule (D-12) governing anything that cannot run.

---

## Security (ASVS Level 1 — project `security_asvs_level: 1`)

Applicable categories and where Phase 4 addresses them (consolidated threat register lives in the plans):

- **V2 Authentication / V3 Session** (inherited): listing/download requests ride the existing `AuthInterceptor` (header/cookie scoping, serialized refresh, generation-checked invalidation). No new credential handling is introduced; repository tests assert header placement and redaction inheritance.
- **V4 Access Control**: entries and streams are only ever requested by id through the authenticated client for the snapped `profileGeneration`; stale-generation results are dropped in the VM (Pattern 4). Downloads are bound to the profile active at start and cancelled on sign-out/reset.
- **V5 Input Validation**: server names/ids are untrusted — Retrofit `@Path` encoding, filename sanitization/de-dup (T-04-04), guarded timestamp parsing, opaque-token handling (page int parsed with fallback).
- **V6 Cryptography/Storage**: no new crypto; downloaded files are user content in shared Downloads storage (the app's Tink vault is untouched). `IS_PENDING` + abort-delete prevents partial-file confusion (T-04-06).
- **V7 Error Handling/Logging**: failures map to typed `AuthFailure`s with generic UI copy; no URIs with credentials, tokens, or cookie values are logged or placed in share intents (only local file `Uri`s are shared, T-04-07).
- **V10/XSS-injection surface**: entry names are rendered as `Text` only (no HTML/markdown parsing); Open/Share intent MIME types come from sanitized entry metadata with an `application/octet-stream` fallback, and receivers are chosen by the system chooser.

---

## Open Questions

### Resolved

1. **Modern download return type** — *Resolved by decision rule:* executor checks the generated `downloadFile` signature after `:app:openApiGenerate`; streaming `ResponseBody` → use it, otherwise manual `@Streaming` adapter (Pattern 1A). Recorded in `04-01-SUMMARY.md`.
2. **`PullToRefreshBox` availability/opt-in** — *Resolved:* stable in pinned Material3 1.5.0 (sources jar inspected; signature in Pattern 5). No `@OptIn` needed.
3. **Legacy root representation** — *Resolved:* `path=/` for list (Pattern 1B); `parentId=nil` trap documented with upstream line references.
4. **API 26–28 strategy** — *Resolved (Phase 1 D-04, reaffirmed):* keep `minSdk 26`, implement the legacy writer + permission + `FileProvider` in 04-02; do not raise `minSdk`.

### Unresolved (device-evidence items, owned by `04-UAT.md`)

1. **Legacy offset quirk impact** — does the live 1.8.3 server drop/repeat a boundary entry per page? Test 2 checks the first root entry and multi-page integrity on the maintainer's server. **Confidence: Low** until then; client ships `page=1`-first regardless (MockWebServer contract is spec-faithful).
2. **Encrypted-entry download transparency** — do both servers stream decrypted bytes for `encrypted=true` entries, or ciphertext (requiring client-side handling that is out of scope)? Badge-only in Phase 4 (D-10/UI-SPEC); device download of an encrypted file in UAT Tests 1–2 settles it. **Confidence: Medium.**
3. **API 26–28 physical/emulator availability** — fallback code is compile/lint/unit-verified; the permission + FileProvider flow needs a legacy device to mark passed, else it closes as deferred-with-reason (D-12). **Confidence: Medium** (APIs are standard; OEM variance is the unknown).

---

## Sources

### Primary (HIGH confidence — directly read/verified in session)

- `api/teldrive.openapi.yaml` — `GET /v1/files` (`listFiles`), `FileEntry`, `Cursor`, `FileListScope`, `FileKind`, `GET|HEAD /v1/files/{fileId}/content/{fileName}` (`yaml:1674, 2177, 5980+, 6768, 6993+, 7047`).
- `app/build.gradle.kts:89-133` — generator config (`jvm-retrofit2`, `dateLibrary=string`, UUID→String mappings, UPPERCASE enums).
- `app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt:416-439, 515-531` — generated `FilesApi.listFiles()` decode proof (`folder.id/name/kind`, `body.nextCursor`).
- `tgdrive/teldrive@1.8.3` — `pkg/services/file.go` (`FilesList:532`, `FilesStream:794`, cookie/`download=1`/Range handling), `pkg/services/file_query_builder.go` (`applyListFilters:67`, meta computation, offset line), `pkg/mapper/mapper.go` (`ToFileOut:9` emitted fields), `pkg/models/file.go`.
- `tgdrive/teldrive-docs` OpenAPI — `GET /files` (`FileQuery.*` params/defaults), `GET /files/{id}/{name}`, `File`/`FileList`/`Meta` schemas.
- Compose BOM `2026.11.01` POM (dl.google.com) → `material3 = 1.5.0`; Material3 1.5.0 sources jar → `PullToRefreshBox` signature/stability (`pulltorefresh/PullToRefresh.kt:135`).
- Android `MediaStore.Downloads` reference — `EXTERNAL_CONTENT_URI`, `IS_PENDING`, `RELATIVE_PATH`, `DISPLAY_NAME`, `MIME_TYPE` columns.
- Existing app sources cited in Patterns 2–4 (`ModernAuthRepository`, `LegacyAuthRepository`, `LegacyAuthApi`, `FilesPlaceholderViewModel/Screen`, `AppContainer`, `ArchitectureImportGuardTest`).

### Secondary (MEDIUM confidence)

- Server behavior for encrypted-entry streaming and the legacy offset quirk (code-read but not live-verified; see Open Questions).
- OEM variance on API 26–28 storage permission behavior (standard APIs; device-specific prompts vary).

*Research complete. Plans 04-01…04-04 already encode these findings; execution should re-verify the two Medium items in `04-UAT.md` rather than re-litigate the High-confidence contracts.*
