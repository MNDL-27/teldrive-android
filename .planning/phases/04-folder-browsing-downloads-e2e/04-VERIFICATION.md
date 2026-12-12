---
phase: 04-folder-browsing-downloads-e2e
verified: 2026-12-12
status: passed_with_deferred_device_uat
code_head: 3e434b9129d0a7be8251f1d808e74c939a4c89de
automated_tests: 123
automated_failures: 0
automated_skips: 0
---

# Phase 4 Verification

GitHub Actions passed OpenAPI verification and generation, generated Kotlin compilation, ktfmt, Android lint (0 errors, 9 warnings), the FOSS dependency check, 123 JVM tests, and debug APK assembly at `3e434b9`. Unit tests recorded zero failures and skips in run 48876749652. [GitHub Actions run 48876749652](https://github.com/MNDL-27/teldrive-android/actions/runs/48876749652)

| Requirement | Automated evidence | Device evidence pending |
|---|---|---|
| ARCH-03 | `ModernFileRepositoryTest` + `LegacyFileRepositoryTest` map generated/manual DTOs to immutable domain models inside `data/` only; `ArchitectureImportGuardTest` green | — (architecture property, proven by guard + tests) |
| FILES-01 | `FilesViewModelTest` breadcrumb push/pop/popTo + root load; repository tests for root/nested listing on both families | Nested drill-down + Back/breadcrumbs on device (UAT test 1–2) |
| FILES-02 | Cursor threading (Modern, incl. blank-cursor end), legacy page tokens (`meta` has-more), VM append dedupe by id, refresh reset | Multi-page scroll + pull-to-refresh on a live server with >1 page (UAT tests 1–2; legacy boundary-entry check) |
| FILES-03 | `StreamDownloaderTest` (progress, single commit, abort-on-error/cancel), `DownloadFileNamesTest` (sanitize/dedupe); writers compile/lint-verified | Download → Open/Share intents + Downloads contents on device; API 26–28 permission/FileProvider flow (UAT tests 1–3) |
| SESSION-01 | Migrated placeholder session suite (verify both families, sign-out keeps profile, reset clears, revoked 401 → Login) green on `FilesViewModel` | Kill/relaunch persistence, live revocation, sign-out/change-server on device (UAT tests 1–2) |
| LEGACY-03 | `LegacyFileRepositoryTest` root `path=/`, nested `parentId`, cookie-scoped streaming download bytes; shared downloader/UI via `DriveEntry` | Live 1.8.3 browse/download incl. first-entry offset check (UAT test 2) |

Device checks also cover rotation during download/sheet, 200% font scale, and light/dark themes. The signed APK publishes after successful CI on `main`. [Device acceptance checklist](04-UAT.md)

## Closure (2026-12-12)

Automated verification is complete at `3e434b9` (123 tests, 0 failures/skips; lint 0 errors), re-verified on `main` with signed prerelease `0.2.0.65-debug` (later diagnostic build `0.2.0.70-debug` at `a3934e1` changed only load-failure categorization). Device evidence in `04-UAT.md`: **Test 2 (legacy 1.8.3 E2E) passed on device** — root listing, Verify session, nested browse, action-sheet download/open/share, and pull-to-refresh confirmed working by the maintainer on 2026-12-12 (the one earlier load failure on `0.2.0.65-debug` was the phone on mobile data with the LAN server unreachable, not a code defect).

The maintainer closed Phase 4 on 2026-12-12 with the remaining device checks **deferred, not passed**: Test 1 (no Teldrive 2.0.14+ server available), Test 3 (no API 26–28 device available; fallback path is compile/lint/unit-verified only), and Test 4 (layout/lifecycle not exercised as a formal pass). Per decision D-12 and the Phase 3 closure precedent, these are tracked as GitHub issues if encountered in the wild. See the [UAT summary](04-UAT.md#summary).
