---
phase: 01-search-sort-filters-file-details
milestone: v0.3.0
verified: 2026-12-13
status: human_needed
code_head: b8dcea741df36c88844f06954afde4276733a6ce
automated_tests: 154
automated_failures: 0
automated_skips: 0
---

# Phase 1 (v0.3.0) Verification

GitHub Actions passed OpenAPI verification and generation, generated Kotlin compilation, ktfmt, Android lint (0 errors, 9 warnings), the FOSS dependency check, **154 JVM tests**, and debug APK assembly at `b373953`. Unit tests recorded zero failures and skips in run 49027864290 on the phase branch, re-verified on `main` in run 49028567743. Signed prerelease **0.2.0.100-debug** was published by release run 49029002412.

Follow-up UI polish at `b8dcea7` (compact Files header, combined sort/scope row, icon-led `ListItem` rows; `FilesScreen.kt`, `TeldriveNavHost.kt`): GitHub Actions run 49127620055 at that head concluded `success` (Verify job checks, unit tests, and debug APK assembly steps succeeded). Signed prerelease **0.2.0.108-debug** was published with asset `app-debug.apk`. This is automated evidence only; no device pass for `0.2.0.108-debug` is recorded here, and no new test count for run 49127620055 is asserted here (the 154-test count above is scoped to `b373953`).

| Requirement | Automated evidence | Device evidence pending |
|---|---|---|
| FILES-04 | `ModernFileRepositoryTest`: empty-query invariance, search/sort/order + CSV `category=image,video`, query threading across pages, search-only omits empty category. `LegacyFileRepositoryTest`: root `operation=find` with `parentId=nil` and no `path=/`, nested repeated categories + sort/order, default `operation=list` root `path=/`. `FilesViewModelTest`: debounced single request, replace-not-append, query across pages/navigation, sort/chip restart, clear-records, active-query state. | Current-folder search behavior, sort and chip results on a live 1.8.3 server; modern-server equivalents deferred unless an instance is available (01-UAT tests 1, 6). |
| FILES-06 | Action-sheet details block uses `DriveEntry` fields only (full name/kind/exact bytes/MIME fallback/encrypted/date/location); no extra fetch; architecture guard stays green. | Details correctness in the action sheet and rotation behavior (01-UAT test 2). |
| SETTINGS-01 | `SettingsStoreTest`: defaults, persisted Dark/false round-trip, flow emissions. `SettingsViewModelTest`: theme delegation, clear-records callback, modern + legacy sign-out/reset semantics. `TeldriveNavHostPolicyTest`: Settings-above-Files preservation, sign-out/reset collapse. | Real settings values, clear-records does not delete files, theme persistence across restart, Back behavior (01-UAT tests 3–5). |

The earlier phase's session, repository, download, and architecture suites all stayed green in the same run (147 total tests).

## Closure

Automated verification is complete at `b373953`. Follow-up device feedback on `0.2.0.85-debug` found that folder-only search was too restrictive and that sort could appear to reset scope. Whole-drive search was added (Modern `scope=drive`, Legacy `deepSearch=true&path=/`) with a **This folder** alternative, plus average download speed.

A later live reproduction and independent GLM review found two root-specific defects: root sort/category used `parentId=nil` and returned only the literal root row, and root **This folder** text search returned empty for ordinary text. The fix uses `path=/` with no `parentId` for root sort/category, and uses the actual root folder id learned from listing rows for root direct-child text search. Regression tests now cover both paths plus nested sort and scope toggling; **154 tests pass on `main`**. Device verification by a separate agent was attempted but is currently blocked by a stale device lease and a provider screening outage; it is not marked passed here.

UI-polish follow-up at `b8dcea7`: automated verification is recorded in the introduction above (CI 49127620055, `success`; prerelease `0.2.0.108-debug`). No on-device evidence for `0.2.0.108-debug` is recorded in this reconciliation, so no device test is marked passed for this build.

Device outcomes are recorded in `01-UAT.md`: on 2026-12-13 the maintainer confirmed **UAT test 1 passed** on `0.2.0.100-debug` (root sort and root **This folder** text search on the live 1.8.3 server), following earlier confirmations of whole-drive search, category filters, details, and downloads. Remaining device checks are tests 2–5 (details, Settings, theme persistence, rotation); test 6 remains deferred with no Modern server. No additional device step is marked passed without user evidence. On `0.2.0.108-debug`, tests 2–5 remain pending/unverified; test 6 remains deferred (no Modern server available) and API 26–28 remains deferred (no legacy-Android device available).
