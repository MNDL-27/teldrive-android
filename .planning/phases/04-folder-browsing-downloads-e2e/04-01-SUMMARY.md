# 04-01 Summary — Domain Models & Dual-Family File Repositories

**Status:** Complete (automated gate green on branch CI run 48870304540)
**Commit:** `8e652b6` feat(04-01)

## Delivered

- `data/model/FileModels.kt` — `DriveEntry`, `DriveEntryKind`, `FilePage` (opaque string page token).
- `data/repository/FileRepository.kt` — `listFolder(folderId, pageToken, profileGeneration)` / `openDownload(entry, profileGeneration)` returning `AuthResult`.
- `data/repository/ModernFileRepository.kt` — generated `FilesApi.listFiles` with `scope=FOLDER`, `limit=100`, cursor threading (blank cursor normalized to end), DTO mapping incl. `propertySize`, guarded `modTime` parsing. Private error helpers copied verbatim from `ModernAuthRepository` (generic `httpFailure`: 3xx→BlockedRedirect, else NetworkError; 401 reaching the repo is post-interceptor).
- `data/repository/LegacyFileRepository.kt` + `data/remote/LegacyFilesApi.kt` — manual Retrofit list (`operation=list`, root `path=/`, nested `parentId`, `meta` has-more) and `@Streaming` download; DTOs live in `LegacyFilesApi.kt` with upstream-accurate defaults; legacy `httpFailure` copied verbatim (`401/403 → InvalidCredential`).
- DI: `AppContainer.modernFileRepository` / `legacyFileRepository`, lazy in `DefaultAppContainer`.

## Decision recorded

Modern downloads use a **manual `@Streaming` endpoint** added to `ModernAuthManualApi` (`v1/files/{fileId}/content/{fileName}`) rather than the generated `downloadFile`: the generated signature could not be verified without a local build, and the manual adapter (QR-poll precedent) guarantees a streaming `ResponseBody` with path-encoded names. Listing still uses the generated `FilesApi`.

## Verification

- `ModernFileRepositoryTest`: root params (scope/limit, no cursor/parentId), cursor+parentId threading, blank-cursor end, DTO mapping (size/mime/epoch/encrypted), pinned error tables (401/404/500→NetworkError, 302→BlockedRedirect), download path + bytes.
- `LegacyFileRepositoryTest`: root `path=/` request shape, nested `parentId` + last-page token null, missing-optionals tolerance, legacy error table (401/403→InvalidCredential), cookie-scoped list+download with no Authorization header.
- `DefaultAppContainerTest` extended: both repositories through the container attach family-scoped credentials (Bearer vs cookie).
- Full CI gate green on first run (OpenAPI gen/verify, ktfmt, lint, FOSS, all JVM tests, assembleDebug).
