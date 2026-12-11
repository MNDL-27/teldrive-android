# Phase 4: Folder Browsing, Downloads & E2E - Patterns

**Mapped:** 2026-12-12
**Purpose:** Closest-analog map for every new Phase 4 file, so executors copy proven in-repo shapes instead of inventing new ones. Analog column cites the file to read first; all paths are under `app/src/main/kotlin/io/github/mndl27/teldrive/` unless noted.

## Pattern Map

| New file (Phase 4) | Closest analog | Match type | What to copy / what differs |
|---|---|---|---|
| `data/model/FileModels.kt` | `data/model/AuthModels.kt` | exact | Immutable data classes + sealed/enum domain types, zero generated/Android imports, KDoc per type. No `equals` tricks needed (all `val` fields). |
| `data/repository/FileRepository.kt` | `data/model/AuthModels.kt` (`AuthResult`) + `core/network/TokenRefreshGateway.kt` (interface style) | role-match | Small interface, `suspend` methods returning `AuthResult<T>`, KDoc stating generation parameter semantics. Differs: `openDownload` returns `okhttp3.ResponseBody` (data layer only). |
| `data/repository/ModernFileRepository.kt` | `data/repository/ModernAuthRepository.kt` | exact | Lazy authenticated Retrofit, `api<T>(profileGeneration)` via `forProfile`, duplicated private `authenticatedCall`/`httpFailure`/`parseIsoInstantEpochMs` helpers (pinned tables per RESEARCH Pattern 2 — copied, not refactored). Differs: generated `FilesApi` list/download instead of auth endpoints. |
| `data/repository/LegacyFileRepository.kt` | `data/repository/LegacyAuthRepository.kt` | exact | Lazy retrofit, snapshot-based `toFailure`, cookie exchange untouched. Differs: page-token arithmetic + manual DTO mapping. |
| `data/remote/LegacyFilesApi.kt` | `data/remote/LegacyAuthApi.kt` (+ `ModernAuthManualApi.kt` for `@Streaming` shape) | exact | Relative paths under authenticated base, `@GET`/`@Streaming` + `Response<ResponseBody>`, `@Query` defaults. Differs: list returns typed `LegacyFileListResponse` instead of `ResponseBody`. |
| `di/AppContainer.kt` additions | existing `modernAuthRepository`/`legacyAuthRepository` properties | exact | Two `val` declarations with KDoc; no other DI changes. |
| `di/DefaultAppContainer.kt` additions | existing lazy repository properties | exact | `by lazy` initializers sharing `createAuthenticatedRetrofit`, `json`, `dispatchers`. No client/timeout/redirect changes. |
| `data/download/StreamDownloader.kt` | `data/repository/ModernAuthRepository.kt` (`observeQrAuth` loop discipline) + `LegacyAuthRepository` socket-loop cleanup | role-match | `use {}` deterministic close on every path, cancellation propagation, failure mapping at the boundary. Differs: chunked stream-to-stream copy with progress callback; pure JVM (no Android types). |
| `core/storage/DownloadsWriter.kt` + `DownloadFileNames.kt` | `core/storage/CredentialStore.kt` (pure-contract style) / `core/ui/QrCodeEncoder.kt` (pure matrix) | role-match | Android-free contract/helpers so JVM tests need no stubs. `DownloadedFile.uri` is a `String` by design (see RESEARCH Pattern 3). |
| `core/storage/MediaStoreDownloadsWriter.kt` | none in-repo (first MediaStore use) | new | Follow RESEARCH Pattern 3 insert/pending/commit/abort sequence exactly; only file allowed to touch `MediaStore`. |
| `core/storage/LegacyExternalDownloadsWriter.kt` | none in-repo (first legacy-storage use) | new | Public Downloads `File` + `FileProvider`; sanitize+dedupe via the pure helpers. |
| `core/storage/DownloadsWriterFactory.kt` | `core/keepalive/AuthKeepAliveService.kt` companion `start/stop` (context-normalizing companion style) | role-match | `applicationContext` normalization inside the factory; SDK branch (`SDK_INT >= Q`). |
| `feature/files/FilesViewModel.kt` | `feature/files/FilesPlaceholderViewModel.kt` + `feature/auth/LoginViewModel.kt` (attempt/state-machine style) | exact evolution | Placeholder session logic migrates verbatim; browsing/download state follows Login VM patterns (snapshot generations, `viewModelScope` jobs, `onCleared` cleanup). Differs: breadcrumb stack + pagination instead of QR states. |
| `feature/files/FilesScreen.kt` | `feature/files/FilesPlaceholderScreen.kt` (header/footer/dialogs) + `feature/auth/LoginScreen.kt` (`FlowRow` actions, `announceChanges`, semantics) | role-match | Header (`ServerSummary`), feedback notice, footer actions, and both confirmation dialogs move unchanged. Differs: full-width `LazyColumn` body + `PullToRefreshBox` + `ModalBottomSheet` (no `ServerFlowLayout` centering for the list). |
| `navigation/TeldriveNavHost.kt` (Files entry) | Login entry in the same file (`viewModel(key=...)` + `LocalContext` keepAwake wiring) | exact | Per-profile VM key, factory lambda capturing `LocalContext` for the writer factory + permission seams. |
| Tests: `ModernFileRepositoryTest.kt` | `ModernAuthRepositoryTest.kt` (`networkTestContainer`, `saveServer`, `expectRequest`, enqueue/response-table style) | exact | Same helpers/fixtures; assert recorded requests (params/headers), not only responses. |
| Tests: `LegacyFileRepositoryTest.kt` | `LegacyAuthRepositoryTest.kt` + cookie assertions in `DefaultAppContainerTest` | exact | `saveServer` with `/proxy%20path`-style base or root base; save `LegacySessionCookie` via `SessionManager` for header assertions. |
| Tests: `StreamDownloaderTest.kt` | `ModernAuthRepositoryTest` MockWebServer flows | role-match | Real repository + MockWebServer for the happy path; fake `DownloadsWriter`/throwing streams for failure/cancel. No Android stub types. |
| Tests: `FilesViewModelTest.kt` | `FilesPlaceholderViewModelTest.kt` (migrated) + `LoginViewModelTest` await helpers | exact evolution | Session-control tests carry over; add `awaitFiles` state helpers patterned on `awaitQr`/`awaitPhone`. |

## Notes for executors

- Where a match type is **new**, the plan text (04-02 Tasks 1–2) is the spec — do not improvise storage APIs beyond RESEARCH Pattern 3.
- The architecture guard (`ArchitectureImportGuardTest`) is the mechanical backstop: any `data.remote.generated` reference outside `data/` fails CI, regardless of pattern intent.
- `FilesPlaceholderViewModelTest` is renamed, not rewritten: session-control tests should pass with only constructor/setup adaptation before new browsing tests are added.

---

## Plan-Check Record (2026-12-12)

Self-check of 04-01…04-04 against `04-CONTEXT.md` (D-01…D-13), `04-RESEARCH.md`, ROADMAP success criteria 1–5, and requirements `ARCH-03`, `FILES-01`–`FILES-03`, `SESSION-01`, `LEGACY-03`. Findings were fixed in place:

| # | Finding | Severity | Fix applied |
|---|---|---|---|
| 1 | RESEARCH Pattern 2 misstated Modern `httpFailure` (`401 → InvalidCredential`); actual table is `3xx → BlockedRedirect`, else `NetworkError` (401 is post-interceptor), while Legacy maps `401/403 → InvalidCredential` | **blocking** (would have baked wrong test expectations) | RESEARCH corrected with exact tables; 04-01 Tests 3 (Modern) and 4 (Legacy) now pin the per-family values |
| 2 | 04-01 frontmatter omitted `DefaultAppContainerTest.kt` though Task 3 modifies it | minor | Added to `files_modified` |
| 3 | 04-03 frontmatter omitted the placeholder files it deletes/renames | minor | Added `FilesPlaceholderViewModel.kt`, `FilesPlaceholderScreen.kt`, `FilesPlaceholderViewModelTest.kt` |
| 4 | Modern blank-string `nextCursor` not normalized (empty cursor would loop page 1) | medium | 04-01 Task 1: `takeIf { isNotBlank() }` normalization specified |
| 5 | Legacy servers may emit `mimeType: ""` (mapper `NewOptString`) — plan said "entry MIME or fallback" without blank handling | medium | 04-02 Task 2: blank MIME treated as missing → `application/octet-stream` |
| 6 | Action-sheet state in 04-03 was plain `remember` (lost on rotation) inconsistent with Login-screen state discipline | minor | Specified `rememberSaveable` entry-id state resolved against current entries |
| 7 | `FilesViewModel` init with a null snapshot (defensive; unreachable via NavHost gate) would spin forever loading | minor | Specified `loadFailure = StorageError` guard in 04-03 Task 1 |
| 8 | Threat IDs collided across plans (T-04-06/T-04-07 reused) and VALIDATION refs lagged renumbering | minor | Renumbered 04-03 → T-04-07/08, 04-04 → T-04-09/10; VALIDATION rows aligned |

**Coverage verdict after fixes:** every CONTEXT decision D-01…D-13 maps to ≥1 task; every ROADMAP success criterion maps to ≥1 test or UAT step (criterion 4 via the API 26–28 writer + UAT Test 4 deferral rule; criterion 5 via 04-01 Legacy + 04-04 UAT Test 2); no plan references a decision, file, or API that research did not verify. Remaining known unknowns are the three device-evidence items in RESEARCH §Open Questions, owned by 04-04 UAT as designed.
