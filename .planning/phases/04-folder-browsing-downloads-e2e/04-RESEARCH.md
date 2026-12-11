# Phase 4 Research — Folder Browsing, Downloads & E2E

**Researched:** 2026-12-12
**Method:** Local OpenAPI (`api/teldrive.openapi.yaml`), generated-API usage in tests, upstream Teldrive 1.8.3 source (`tgdrive/teldrive@1.8.3`, `tgdrive/teldrive-docs` OpenAPI), existing app sources. External fetches `curl`ed during planning; references below are pinned.

---

## 1. Modern (2.0.14+) files contract — verified locally

Source: `api/teldrive.openapi.yaml` (pinned 2.0.14 contract in `api/TELDRIVE_VERSION`).

### Listing — `GET /v1/files` (`listFiles`, yaml line 1674)

Query parameters (all optional, `$ref` components at yaml ~5980+):

| Param | Schema | Phase 4 use |
|---|---|---|
| `cursor` | `Cursor` (opaque string) | Previous response `nextCursor`; omit on first page |
| `limit` | int32, 1..2000, default 200 | Send `100` |
| `scope` | `FileListScope` enum `folder` (default) / `drive` / `recursive` | Send `folder` explicitly |
| `parentId` | `Uuid` | Current folder id; omit at root |
| `path` | string ≤4096 | Not sent (id-based navigation, `D-11`) |
| `kind`, `status`, `search`, `searchType`, `category`, `sort`, `order`, `updatedAfter/Before`, `bookmarked` | filters | **Not sent in Phase 4** (search/sort are `FILES-04`, v0.3.0) |

Response `200`: `{ items: FileEntry[], nextCursor?: Cursor }`. `401`/`404`/`422` return `ErrorEnvelope`.

`FileEntry` (yaml line 7047) required: `id` (Uuid), `name`, `kind` (`FileKind`: `file`|`folder`), `encryption` (boolean), `status` (`FileStatus`), `modTime` (date-time), `generation` (int64), `createdAt`, `updatedAt`. Optional: `parentId` (Uuid), `mimeType`, `size` (int64), `hash`, `parentPath`.

**Generated-code caveats (Phase 1 lessons):**
- The generated Kotlin property for JSON `size` is `propertySize` (Kotlin `size` collision avoidance) — executor must read the generated `FileEntry` after `:app:openApiGenerate`, not guess property names. Same for enums (`FileKind.FOLDER`/`FILE`, `FileListScope.FOLDER` renderings) and the exact `listFiles` parameter names/order/defaults. Existing call sites (`DefaultAppContainerTest`: `container.createAuthenticatedApi<FilesApi>().listFiles()`) prove the interface exists in the authenticated graph.
- `nextCursor` omitted/null = last page.

### Download — `GET /v1/files/{fileId}/content/{fileName}` (`downloadFile`, yaml line 2177)

- Path params: `fileId` (Uuid), `fileName` (string, caller-chosen output name segment).
- Optional query: `range`, `ifNoneMatch`, `download`, `d` — Phase 4 sends none (full stream, no resume, `D-08`).
- `200`/`206`: `application/octet-stream` binary with required `Content-Length`, `Accept-Ranges: bytes`, `ETag`, `Last-Modified`, `Content-Disposition`. `304`/`401`/`404`/`416`/`429`/`503` as `ErrorEnvelope`.
- `HEAD` twin (`headFile`) exists but is unused in Phase 4.
- A filename-less twin `GET /v1/files/{fileId}/content` (`downloadFileLegacy`) also exists; prefer the `{fileName}` form for a sane `Content-Disposition`/name.
- **Decision rule for the executor (04-01):** if generated `FilesApi.downloadFile` returns a streaming `okhttp3.ResponseBody` (check generated signature + `@Streaming`), use it; otherwise add a manual `@Streaming` method in `data/remote/` (the QR-poll manual-adapter precedent in `ModernAuthManualApi`) and record the choice in `04-01-SUMMARY.md`. Either way the download is consumed as `body.byteStream()`, never buffered whole.

---

## 2. Legacy (1.8.3) files contract — verified upstream

Sources: `tgdrive/teldrive@1.8.3` (`pkg/services/file.go`, `pkg/services/file_query_builder.go`, `pkg/models/file.go`) and `tgdrive/teldrive-docs` OpenAPI (`GET /files`, `GET /files/{id}/{name}`, `File`/`FileList`/`Meta` schemas), which is the spec `gen.go` generates the 1.8.3 server from. All routes are under the authenticated base (`…/api/`), exactly like the existing `LegacyAuthApi` (`files`, `auth/session`, …) — our `AuthInterceptor` already injects `Cookie: access_token=…` on same-origin Legacy183 `/api/` routes and the client uses `CookieJar.NO_COOKIES` + `followRedirects(false)`, which the stream endpoint tolerates (it answers `200`/`206` directly, `401` on bad cookie).

### Listing — `GET /api/files` (`Files_list` → `FilesList`)

Query parameters (`FileQuery.*` components): `operation` (`list` default | `find`), `status` (`active` default | `pending_deletion`), `path`, `parentId`, `name`, `query`, `searchType` (`text` default | `regex`), `deepSearch` (bool), `type` (`folder`|`file`), `category`, `updatedAt`, `shared` (bool), `sort` (`name` default | `updatedAt` | `size` | `id`), `order` (`asc` default | `desc`), `limit` (default 500), `page` (default 1).

Server behavior (`file_query_builder.go`, `operation=list` → `applyListFilters`, line 67):

- `parentId` non-empty → `parent_id = <value>` (literal; `parentId=nil` is **not** special-cased in the list path — omitting folder children would return empty).
- `path` non-empty and `parentId` empty → `resolvePathID(path)`; root (`path=/`) resolves to `nil` → `parent_id IS NULL`; unresolvable path → `1 = 0` (empty page, no error). **Phase 4 therefore lists root with `path=/` and nested folders with `parentId=<uuid>`** (`D-04`).
- Response: `FileList { items: File[], meta: { count, totalPages, currentPage } }`; `totalPages = ceil(count/limit)` (division by zero if `limit=0` — always send a positive limit).
- **Offset quirk (verify on device):** `buildFileQuery` applies `Offset(max((page-1)*limit, 1))` — page 1 starts at offset 1, not 0. Whether the first row is actually skipped depends on the CTE/scan shape; `04-UAT.md` includes an explicit first-entry check on the maintainer's live 1.8.3 server. Do not pre-compensate in the client without that evidence.

`File` JSON (docs schema + `pkg/mapper.ToFileOut` over `models.File`): required `name`, `type` (`folder`|`file`); fields `id`, `uploadId`, `parts[]`, `mimeType`, `category`, `channelId`, `path`, `parentId`, `size` (int64), `encrypted` (bool), `hash`, `updatedAt` (date-time). Older servers may omit optionals — the manual DTO must default everything except `name`/`type` (and tolerate missing `id` only by dropping the entry defensively; real servers always send it).

### Download — `GET /api/files/{id}/{name}?download=1` (`Files_stream` → `FilesStream`, `file.go:794`)

- Auth: `access_token` cookie (our interceptor) or `?hash=` (not used).
- Query: `download=1` flips `Content-Disposition` to `attachment`; `Range` header supported single-range (`206`), `416` on no-overlap/multiple ranges. Phase 4 sends no `Range` (full download, `D-08`).
- Headers: `Content-Type` = file MIME (or default), `Content-Length`, `ETag` (md5 of id+size, quoted), `Last-Modified`, `Accept-Ranges: bytes`. Zero-size files return `200` with `Content-Length: 0` immediately.
- The `{name}` segment is ignored server-side for content but required by the route; Retrofit `@Path` handles encoding of names containing spaces/specials (executor must not hand-concatenate URLs).

---

## 3. Existing app patterns to reuse (verified in-tree)

| Concern | Existing pattern |
|---|---|
| Authenticated API access | `AppContainer.createAuthenticatedApi<T>()` over `createAuthenticatedRetrofit()`; placeholder VM/repository tests construct real repos over `networkTestContainer` + `MockWebServer` |
| Error mapping | Repositories map `IOException`/HTTP → `AuthFailure` (`toFailure`/`httpFailure` privates in `ModernAuthRepository`/`LegacyAuthRepository`); file repositories follow the same shape so the interceptor's `401` contract (`D-10`) is inherited |
| Manual Retrofit APIs in `data/remote/` | `LegacyAuthApi` (`@Streaming GET files` session probe already exists — the new `LegacyFilesApi` sits beside it), `ModernAuthManualApi` (`Response<ResponseBody>` precedent) |
| DI | Manual graph in `DefaultAppContainer` with `lazy` repositories; NavHost constructs per-profile ViewModels with both family repos + `SessionManager` + `Dispatchers` (placeholder pattern) |
| Session controls | `FilesPlaceholderViewModel` (`verifySession`, sign-out/reset dialogs, 8s logout timeout) migrates into `FilesViewModel` unchanged in behavior (08 tests in `FilesPlaceholderViewModelTest` carry over) |
| Architecture guard | `ArchitectureImportGuardTest`: `data.remote.generated` may be referenced **only** under `data/`; fail-closed scan of main/debug/release sources |
| Layout system | `ServerFlowLayout` (560dp max, scroll, IME padding) for setup/login; `FilesScreen` needs a full-width list layout instead — plan reuses theme/strings/spacing tokens but not the centered column for the list body |
| Stream-while-keeping-alive precedent | `AuthKeepAliveService` (Phase 3) covers auth waits only; downloads in Phase 4 run while the app is foreground (progress UI). Background/long downloads are v0.4.0 (WorkManager) — no FGS reuse needed here, but downloads must be cancellable so leaving the screen doesn't strand a half-written file |

---

## 4. Android storage facts (minSdk 26, targetSdk 36)

- **API 29+:** `MediaStore.Downloads.EXTERNAL_CONTENT_URI` insert (`DISPLAY_NAME`, `MIME_TYPE`, `RELATIVE_PATH=Download/`, `IS_PENDING=1`), stream into `openOutputStream(uri, "w")`, then `IS_PENDING=0`. No permission. Duplicate display names are auto-renamed by MediaStore (`name (1).ext`).
- **API 26–28:** No `MediaStore.Downloads`. Write a `File` under `Environment.getExternalStoragePublicDirectory(DIRECTORY_DOWNLOADS)` after runtime `WRITE_EXTERNAL_STORAGE` (declare with `android:maxSdkVersion="28"`). Scoped-storage does not apply pre-29, but direct `File` IO still needs the permission. Sanitize the display name (strip path separators/`..`/control chars) and de-dupe by appending ` (n)` before the extension when the file exists.
- **Open/share:** MediaStore `Uri` works directly with `ACTION_VIEW`/`ACTION_SEND` + `FLAG_GRANT_READ_URI_PERMISSION`. Legacy files need `androidx.core.content.FileProvider` (`${applicationId}.fileprovider`, `exported=false`, `grantUriPermissions=true`) with an `external-path` entry for `Download/`. No provider paths beyond that are exposed.
- **Cleanup:** On any failure/cancellation after insert/create, delete the pending row/file so Downloads never shows partials as complete. `IS_PENDING` also hides partials from other apps during transfer.

---

## 5. Risks & open questions for execution

1. **Legacy first-entry offset quirk** (`Offset(max((page-1)*limit, 1))`): confirm on the live 1.8.3 server in `04-UAT.md`; if the first entry of each page is missing, the fix belongs in a follow-up client/server-compat decision recorded in `04-01-SUMMARY.md`, with a MockWebServer test documenting the chosen page indexing.
2. **Generated modern download signature**: unknown until `:app:openApiGenerate` output is read (streaming `ResponseBody` vs buffered). Decision rule in `D-08`/`04-RESEARCH` §1 resolves it during 04-01 without a plan change.
3. **Encrypted entries**: both servers stream decrypted bytes transparently (the `encrypted` flag is metadata); Phase 4 shows a badge only. If a device check shows ciphertext downloads for encrypted items, that is a server-behavior finding for a GitHub issue, not a Phase 4 redesign.
4. **Huge files / disk full**: copy loop must surface `IOException` (including `ENOSPC`) as a DownloadFailed state with partial cleanup; no pre-flight free-space check in MVP (documented limitation).
5. **Logout/reset mid-download**: `signOut`/`resetServer` (and leaving via change-server) must cancel the active download job first (partial cleanup), mirroring the auth keep-alive/session generation discipline.
6. **API 26–28 device availability**: no physical legacy device is guaranteed in this environment; `04-UAT.md` marks the fallback check deferred-with-reason if unavailable (per `D-12`), while the code path is still implemented and lint/compile-verified.

---

## 6. Requirement coverage sketch

| Requirement | Plan(s) |
|---|---|
| `ARCH-03` DTO→domain mapping in `data/` | 04-01 |
| `FILES-01` browse root/nested + breadcrumbs/back | 04-01 (repo), 04-03 (UI) |
| `FILES-02` cursor pagination + pull-to-refresh, no duplicates | 04-01 (cursor), 04-03 (UI/dedupe/refresh) |
| `FILES-03` download to Downloads + open/share via FileProvider | 04-02 (engine+writers+provider), 04-03 (actions) |
| `SESSION-01` persistence/sign-out/change-server on the real screen | 04-03 (retained controls), 04-04 (E2E) |
| `LEGACY-03` 1.8.3 page listings + authenticated stream downloads | 04-01 (legacy repo), 04-02 (shared downloader), 04-03 (same UI) |
