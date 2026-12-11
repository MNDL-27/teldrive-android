# Phase 4: Folder Browsing, Downloads & E2E - Context

**Gathered:** 2026-12-12
**Discussed:** 2026-12-12 — owner-confirmed in two rounds (see `04-DISCUSSION-LOG.md`); round 1 selected the recommended options, round 2 (gray areas) chose the file action sheet and pure server order over the drafts' defaults
**Status:** Ready for planning

<domain>
## Phase Boundary

Phase 4 replaces the Files placeholder with real browsing and downloading on both server families (`ARCH-03`, `FILES-01`, `FILES-02`, `FILES-03`, `SESSION-01`, `LEGACY-03`):

- **Modern (`ServerApiFamily.Modern`, Teldrive 2.0.14+):** Folder listing via generated `FilesApi` (`GET /v1/files` with `scope=folder`, `parentId`, opaque `cursor`, `limit`), mapped from generated `FileEntry` DTOs to immutable domain models inside `data/` only. Downloads stream from `GET /v1/files/{fileId}/content/{fileName}` through the authenticated client (existing `AuthInterceptor` header injection and serialized `401` refresh apply unchanged).
- **Legacy (`ServerApiFamily.Legacy183`, Teldrive 1.8.3):** Page-based listing via a hand-written manual Retrofit API (`GET /api/files` with `operation=list`, `page`, `limit`, `parentId`/`path`), and downloads streamed from `GET /api/files/{id}/{name}?download=1` with credentials attached exclusively by the existing origin/family-scoped `Cookie` injection. This completes the roadmap line "Legacy work to plan with Phase 4".
- **UI:** One `FilesScreen`/`FilesViewModel` for both families: breadcrumb folder stack with back navigation, cursor/page pagination without duplicates, pull-to-refresh, per-file download with progress/cancel into Android Downloads, and open/share of completed downloads. The Phase 3 session test controls (**Verify session**, **Sign out**, **Change server**, with their confirmation dialogs) are retained.
- **E2E:** Full CI gate plus a device UAT checklist (`04-UAT.md`) covering fresh sign-in → browse → download → open/share, kill/relaunch persistence, revocation, sign-out, and change-server on both families.

Out of scope (later milestones): search/sort/filter controls (`FILES-04`), create/rename/move/delete (`FILES-05`), file details sheet (`FILES-06`), thumbnails/preview (`FILES-07`), background WorkManager transfers/resume/queues (v0.4.0), multi-profile (v0.5.0).

</domain>

<decisions>
## Implementation Decisions

### Repository & Domain Boundaries

- **D-01 (One browsing UI, two repositories):** `FilesViewModel` is constructed per saved `ServerProfile` (as today) and selects its `FileRepository` implementation by `profile.apiFamily`: `ModernFileRepository` (generated `FilesApi`) or `LegacyFileRepository` (manual `LegacyFilesApi`). The UI and ViewModel never branch on wire-format differences beyond that selection. — **Owner-confirmed 2026-12-12** (both families in Phase 4; modern-first alternative rejected).
- **D-02 (Domain mapping inside `data/` only, `ARCH-03`):** Immutable domain models (`DriveEntry`, `DriveEntryKind`, `FilePage`) live in `data/model/` with zero `data.remote.generated` imports. Generated DTOs are mapped to domain models inside `data/repository/` implementations only (enforced by `ArchitectureImportGuardTest`).
- **D-03 (Modern pagination):** Modern listing sends `scope=folder`, `limit=100`, `cursor=<previous nextCursor>` (omitted on first page), and `parentId=<folder id>` (omitted at root). `nextCursor` from the response is the only pagination state; `null` means end of folder. No sort/search parameters are sent in this phase (server defaults apply; sort/search controls are `FILES-04`, v0.3.0).
- **D-04 (Legacy pagination):** Legacy listing sends `operation=list`, `status=active`, `sort=name`, `order=asc`, `limit=100`, and `page=<n>` starting at 1. Root is requested with `path=/`; nested folders with `parentId=<folder id>` (per upstream `applyListFilters`: `path` resolves to `parent_id IS NULL` at root, `parentId` filters directly — `parentId=nil` is only honored by the find operation and must not be used for listing). The opaque page token exposed to the ViewModel is the next page number as a string; `hasMore` is `currentPage < meta.totalPages`. The upstream offset computation (`max((page-1)*limit, 1)`) is a known quirk to verify on device in `04-UAT.md` (first-entry check), not to paper over blindly.
- **D-05 (Duplicate-safe append):** The ViewModel appends pages de-duplicated by entry `id` (first occurrence wins, order preserved) so server-side cursor/page overlap can never render duplicates (`FILES-02`). Pull-to-refresh restarts the current folder at the first page and replaces the list.

### Downloads & Storage

- **D-06 (Destination: Android Downloads, one at a time):** Completed downloads land in the public Downloads collection/folder so they survive app data clearing and are visible to other apps. Exactly one download runs at a time in this phase (tapping download on another file while one runs is ignored with the running item's progress shown; a queue is v0.4.0 scope). Cancelling a download deletes the partial file. Downloads are foreground-only in this phase (background/foreground-service transfers are v0.4.0 scope, per Pitfall 8 in `04-RESEARCH.md`). — **Owner-confirmed 2026-12-12** (public Downloads destination; foreground-only MVP; app-private storage and background-service alternatives rejected/deferred).
- **D-07 (API 29+ via MediaStore, API 26–28 fallback kept):** `minSdk` stays 26 (Phase 1 `D-04`). On API 29+ downloads insert into `MediaStore.Downloads` with `IS_PENDING=1` until complete (no storage permission). On API 26–28, downloads write a real file into the public Downloads directory after a runtime `WRITE_EXTERNAL_STORAGE` request (`maxSdkVersion=28`), exposed for open/share through the app's `FileProvider`. Raising `minSdk` was rejected for this phase in favor of the documented fallback (Roadmap success criterion 4). — **Owner-confirmed 2026-12-12** (raise-to-29 alternative rejected).
- **D-08 (Stream, never buffer):** Downloads copy the response body stream to the destination stream in chunks on `dispatchers.io`, reporting `(bytesCopied, totalBytes)` progress (total from `Content-Length`, falling back to the entry's known size, else indeterminate). Whole-file heap buffering (`readBytes()` on the body) is prohibited. Range/resume is out of scope for this phase even though both servers support `Range`.
- **D-09 (Open/share from the completed download):** A completed row offers **Open** (`ACTION_VIEW` with the download `Uri`, MIME type, and `FLAG_GRANT_READ_URI_PERMISSION`) and **Share** (`ACTION_SEND`). MediaStore `Uri`s are shared directly; legacy-fallback files go through `FileProvider.getUriForFile` with authority `${applicationId}.fileprovider` (`exported=false` provider, `external-path` limited to `Download/`). Completion does not auto-open and does not prompt every time — the user stays in the list and taps Open/Share on the row. — **Owner-confirmed 2026-12-12** (auto-open and ask-every-time alternatives rejected).

### Session & Navigation

- **D-10 (Session controls retained):** **Verify session**, **Sign out** (keeps profile, no false expiry banner), and **Change server** (clears profile, returns to setup) migrate from `FilesPlaceholderViewModel` into `FilesViewModel` with identical semantics and dialogs. A live `401` during browsing/downloading follows the existing interceptor contract (serialized refresh for Modern `TokenPair`, otherwise `onUnauthorized` → Login with the saved profile intact, `AUTH-03`/`SESSION-01`).
- **D-11 (Breadcrumb stack, system Back):** Folder navigation is an in-ViewModel stack rendered as tappable breadcrumbs (root label from the saved server/account, not a hard-coded brand). System Back pops one breadcrumb level; at root, Back exits the app (existing Nav3 behavior). Rotation/process recreation restores the stack from the ViewModel (no persisted browse state in this phase).
- **D-12 (Device-UAT deferral rule):** Device-only checks that cannot be completed in this environment (e.g. a physical API 26–28 device, a 2.0.14+ server) are recorded in `04-UAT.md` as **deferred with reasons**, never as passed. Following the Phase 3 closure precedent (2026-12-12), the maintainer may close the phase with deferred items tracked as GitHub issues; simulated/env-blocked checks must say so explicitly.
- **D-13 (File tap opens an action sheet):** Tapping a file row opens a modal action sheet for that entry (name, size/date, encrypted badge) mirroring the row's contextual actions — **Download** when idle, progress + **Cancel** while running, **Open**/**Share** when completed, error + retry when failed. The row's trailing quick-action buttons remain as shortcuts. Folder rows still navigate directly on tap (no sheet). — **Owner-confirmed 2026-12-12** (gray-area round 2; button-only and tap-to-download alternatives rejected). Listing order is pure server order (D-03/D-04 confirmed; folders-first and in-phase sort controls rejected), duplicate filenames auto-rename with `(1)`, `(2)`… (D-06/D-07 confirmed), completed rows offer Open/Share only with no re-download button (D-09 confirmed), and session controls stay as footer buttons (D-10 confirmed).

### Claude's Discretion

- Exact generated `FilesApi` call shaping (named arguments, `propertySize` for the `size` JSON field, enum rendering) — read the generated sources after `:app:openApiGenerate` rather than guessing (Phase 1 lesson); if the generated download operation does not return a streaming `ResponseBody`, add a manual `@Streaming` API in `data/remote/` following the QR-poll manual-adapter precedent and record the choice in the plan summary.
- Exact chunk size, progress-throttle interval, filename sanitization character set beyond the prohibitions in the plans, and `FileHolder` naming/package placement consistent with `core/storage/` and `data/download/` boundaries.
- Exact copy/layout tokens, to be locked in `04-UI-SPEC.md`.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Project Planning & Prior Decisions
- `.planning/PROJECT.md` — Scope, dual-backend constraints, FOSS rules
- `.planning/REQUIREMENTS.md` — `ARCH-03`, `FILES-01`..`FILES-03`, `SESSION-01`, `LEGACY-03`
- `.planning/ROADMAP.md` — Phase 4 goal, five success criteria, plan outline
- `.planning/STATE.md` — Phase 3 closure (deferred-UAT precedent `D-12` builds on)
- `.planning/phases/01-toolchain-openapi-contract-ci/01-CONTEXT.md` — `D-04` (`minSdk 26` + API 26–28 fallback reserved for `04-02`)
- `.planning/phases/03-authentication-flow/03-CONTEXT.md` — `D-10` (401 contract), `D-12` (legacy cookie scoping), `D-13` (session controls to migrate)

### API Contract & Dependencies
- `api/teldrive.openapi.yaml` — `GET /v1/files` (`listFiles`: `cursor`, `limit`, `scope`, `parentId`, …), `FileEntry`, `Cursor`, `GET|HEAD /v1/files/{fileId}/content/{fileName}` (`downloadFile`), `FileListScope`, `FileKind`
- `api/TELDRIVE_VERSION` — Audited 2.0.14 contract notes (manual-adapter boundaries)
- Legacy 1.8.3 (verified in `04-RESEARCH.md`): `tgdrive/teldrive@1.8.3` `pkg/services/file.go` (`FilesList`, `FilesStream`), `pkg/services/file_query_builder.go` (list filters, page meta), `tgdrive/teldrive-docs` OpenAPI (`GET /files`, `GET /files/{id}/{name}`)

### Existing Android Codebase Entry Points
- `app/src/main/kotlin/io/github/mndl27/teldrive/di/AppContainer.kt` & `DefaultAppContainer.kt` — manual DI graph, `createAuthenticatedApi<T>()`, lazy repository wiring
- `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/interceptors/AuthInterceptor.kt` — header/cookie injection + serialized 401 refresh (download/list requests inherit it)
- `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/NetworkConfig.kt` — placeholder base URL, unauthenticated-route allowlist, redacted headers
- `app/src/main/kotlin/io/github/mndl27/teldrive/data/repository/ModernAuthRepository.kt` / `LegacyAuthRepository.kt` — repository, error-mapping, and manual-adapter patterns to mirror
- `app/src/main/kotlin/io/github/mndl27/teldrive/data/remote/LegacyAuthApi.kt` — manual Retrofit API precedent (`@Streaming GET files` already used for the session check)
- `app/src/main/kotlin/io/github/mndl27/teldrive/feature/files/FilesPlaceholderViewModel.kt` & `FilesPlaceholderScreen.kt` — session controls to migrate, then delete
- `app/src/main/kotlin/io/github/mndl27/teldrive/navigation/TeldriveNavHost.kt` — `AppRoute.Files` entry wiring to swap to the real screen
- `app/src/test/kotlin/io/github/mndl27/teldrive/architecture/ArchitectureImportGuardTest.kt` — `ARCH-01` mechanical guard

</canonical_refs>
