# 04-02 Summary — Streaming Downloader & Android Storage Writers

**Status:** Complete (automated gate green on branch CI run 48874170309)
**Commits:** `aa505c0` feat(04-02), `a1be034` + `55de7d6` + `58ef3f3` + `0b79f93` test fixes

## Delivered

- `core/storage/DownloadsWriter.kt` — pure-JVM `DownloadsWriter` contract (`open`/`commit`/`abort`) + `DownloadedFile(uri: String, displayName)` (string Uri by design so JVM layers never touch Android stubs).
- `core/storage/DownloadFileNames.kt` — pure sanitization (strip paths/hostile chars, 200-char cap preserving extension, `download` fallback) and `" (n)"` de-duplication.
- `data/download/StreamDownloader.kt` — chunked (64 KiB) copy on `dispatchers.io` with `(bytesCopied,totalBytes)` progress (Content-Length → entry size → indeterminate), body closed on every path, abort-once on error, commit-once on success, cancellation propagates after abort. Timeouts map to `ConnectionLost`, other IO to `NetworkError`.
- `core/storage/MediaStoreDownloadsWriter.kt` (API 29+: `IS_PENDING` insert → stream → clear flag; abort deletes row; blank MIME falls back to octet-stream), `LegacyExternalDownloadsWriter.kt` (API 26–28 public Downloads file, de-duped, `FileProvider` Uri on commit), `DownloadsWriterFactory` (SDK branch, applicationContext-normalizing).
- Manifest: `WRITE_EXTERNAL_STORAGE` with `maxSdkVersion="28"`; `FileProvider` (`exported=false`, `${applicationId}.fileprovider`) with `res/xml/file_paths.xml` limited to `external-path Download/`.

## Verification

- `DownloadFileNamesTest`: sanitize table (traversal, hostile chars, control chars, blanks, trailing dots, 200-char cap) and dedupe (extension, extension-less, dotfile).
- `StreamDownloaderTest`: happy path through real `ModernFileRepository` + MockWebServer (exact bytes, single commit, final progress), open-failure creates no writer, mid-copy failure aborts once/never commits, cancellation aborts and propagates. (Initial version deadlocked on runBlocking's event loop — fixed by running the download on `Dispatchers.Default`; two fixture/import fixes followed, all recorded in commits.)
- Full CI gate green including lint (NewApi/provider checks) on run 48874170309. Android writers themselves are compile/lint-verified only; device behavior is owned by 04-04 UAT.
