---
phase: 01-toolchain-openapi-contract-ci
plan: 02
subsystem: infra
tags: [openapi, teldrive, contract, sha256, provenance, android-resources, debug-build, readme, ci]

# Dependency graph
requires:
  - phase: 01-01
    provides: "Gradle 9.9.1 wrapper with SHA-256-pinned distribution checksum, verified MVP-0 dependency catalog and AGP 9.5.3 root build"
provides:
  - "Byte-exact upstream Teldrive 2.0.14 OpenAPI 3.0.0 specification vendored at api/teldrive.openapi.yaml (232,736 bytes, SHA-256 bdfcb3c…)"
  - "Machine-parseable upstream provenance (VERSION, COMMIT, SOURCE_URL, SHA256) plus the D-15 endpoint-boundary audit in api/TELDRIVE_VERSION"
  - "D-17 exact-digest OpenAPI Generator 7.28.0 validator exception and public-share exclusion recorded for Plan 01-03"
  - "Debug buildType launcher label \"Teldrive Debug\" at app/src/debug/res/values/strings.xml for side-by-side installs"
  - "README.md rewritten for Teldrive v2.0.14+, io.github.mndl27.teldrive and the final Phase 1 CI verification command"
affects: [01-03, 01-04, 01-05, 01-06, openapi-codegen, auth-flow, files-browsing, ci, onboarding]

# Actuals (#2632) — pairs with the plan's `estimate` to calibrate future estimates.
# Same estimateTokens scale (chars/4 over the realized diff), never a harness token count.
actuals:
  tokens: 61889
  tasks: 2
  commits: 2
plan_head_before: 99937b679f14124db1cd1135debbbafcbaea0126
plan_head_after: e6c363e14501531d4fdeab80b7782466c596478b
plan_merge_ref: feat/phase-01-toolchain-openapi-ci
plan_merge_commit: 0e376f8bd56c54288c8d9f4531cdd214ccee7cb9

# Tech tracking
tech-stack:
  added:
    - "Teldrive 2.0.14 OpenAPI 3.0.0 contract (verbatim upstream specification, vendored)"
  patterns:
    - "Contract provenance as machine-parseable key=value metadata with an immutable commit URL and a SHA-256 pin"
    - "Verbatim upstream spec vendoring — generator quirks are absorbed by build configuration (typeMappings, ignore lists), never by editing the document"
    - "Per-buildType resource overlay for launcher labels so debug and release installs side-by-side"

key-files:
  created:
    - api/teldrive.openapi.yaml
    - api/TELDRIVE_VERSION
    - app/src/debug/res/values/strings.xml
  modified:
    - README.md

key-decisions:
  - "Kept api/teldrive.openapi.yaml byte-exact against upstream commit a7c3e59f979e20a1d01bb3be77f5a7e96a9b7dc7 (SHA-256 bdfcb3c…, 232,736 bytes) and absorbed the OpenAPI Generator 7.28.0 `info.summary` rejection in build configuration instead of patching the document"
  - "Recorded the D-15 manual-adapter boundaries (202-vs-200 QR poll branching, non-streaming download method) as `#` comments inside api/TELDRIVE_VERSION so Phases 2-4 have an in-repo, git-versioned contract audit next to the spec it describes"
  - "Excluded the public-share API from MVP-0 generation because the pinned template emits invalid Kotlin signatures for its four cookie parameters"
  - "Documented the final Phase 1 CI verification command verbatim in README.md, including --no-daemon, so Plan 01-06 can diff the documented command against the workflow"
  - "Kept app/src/main/res/values/strings.xml unchanged and added the debug label as a buildType resource overlay (D-03), so the release label stays \"Teldrive\" without a build script dependency"

patterns-established:
  - "Contract gate: verify the vendored SHA-256 and the four provenance fields before generation (:app:verifyTeldriveOpenApi in Plan 01-03)"
  - "Manual-adapter documentation boundary: wherever a generated Retrofit interface cannot express the server contract (status-code branching, streaming), the required manual client is recorded next to the contract itself"
  - "Provenance-and-audit file: one `key=value` block for machine parsing plus `#` comment blocks for the human-readable endpoint and generator audit"

requirements-completed: [ARCH-01, TOOL-01]

# Coverage metadata (#1602) — one entry per shipped deliverable.
coverage:
  - id: D1
    description: "api/teldrive.openapi.yaml holds the byte-exact upstream Teldrive 2.0.14 OpenAPI 3.0.0 document (232,736 bytes) with SHA-256 bdfcb3cac77bef311ac143a25b4c01bc2f93bdeceaad72b9cbdf337f6e392060"
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "python3 sha256 + header + path gate (Task 1 <automated>) -> OPENAPI_VENDOR_OK"
        status: pass
      - kind: other
        ref: "cmp against the curl download from the immutable upstream commit URL -> BYTE_IDENTICAL_TO_UPSTREAM"
        status: pass
    human_judgment: false
  - id: D2
    description: "api/TELDRIVE_VERSION records exactly the four reviewed provenance values (VERSION, COMMIT, SOURCE_URL, SHA256) as key=value lines with no duplicate key"
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "python3 provenance-tuple gate (Task 1 <automated>) -> OPENAPI_VENDOR_OK"
        status: pass
    human_judgment: false
  - id: D3
    description: "api/TELDRIVE_VERSION documents the D-15 Phase 2-4 endpoint boundaries (health probe, REST QR 201/202/200 polling, Idempotency-Key, cursor pagination, manual streaming download) and the D-17 exact-digest generator exception in `#` comments"
    requirement: ARCH-01
    verification:
      - kind: other
        ref: "python3 provenance-tuple gate parsing only non-comment lines, plus a 63-line comment block covering /health/live, /health/ready, /v1/auth/telegram/qr/start, /v1/auth/telegram/qr/poll, /v1/files, @Streaming, D-15, D-17 -> OPENAPI_VENDOR_OK"
        status: pass
    human_judgment: false
  - id: D4
    description: "app/src/debug/res/values/strings.xml is valid Android resource XML with app_name = \"Teldrive Debug\", while the release resource keeps app_name = \"Teldrive\""
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "python3 ElementTree debug + release label gate (Task 2 <automated>) -> STRINGS_AND_README_OK"
        status: pass
    human_judgment: false
  - id: D5
    description: "README.md documents Teldrive v2.0.14+, io.github.mndl27.teldrive, the TeldriveApp + core//data//di//feature//navigation/ package architecture, api/teldrive.openapi.yaml, api/TELDRIVE_VERSION and the full Gradle verification command, with zero stale prototype references"
    requirement: TOOL-01
    verification:
      - kind: other
        ref: "python3 README required-token + exact-gate-command + stale-reference gate (Task 2 <automated>) -> STRINGS_AND_README_OK"
        status: pass
    human_judgment: false

# Metrics
duration: 10 min
completed: 2026-12-03
status: complete
---

# Phase 01 Plan 02: Toolchain, OpenAPI Contract & CI Summary

**Byte-exact upstream Teldrive 2.0.14 OpenAPI contract with SHA-256 provenance, the D-15 endpoint audit for Phases 2-4, a `Teldrive Debug` launcher label, and a README rewritten for `io.github.mndl27.teldrive`**

## Performance

- **Duration:** 10 min
- **Started:** 2026-12-03T23:04:20Z
- **Completed:** 2026-12-03T23:14:47Z
- **Tasks:** 2
- **Files modified:** 4 (3 created, 1 rewritten)

## Accomplishments

- Vendored the **byte-exact** Teldrive `2.0.14` OpenAPI 3.0.0 document at `api/teldrive.openapi.yaml` — `232,736` bytes, SHA-256 `bdfcb3cac77bef311ac143a25b4c01bc2f93bdeceaad72b9cbdf337f6e392060`, fetched from the immutable upstream commit URL `a7c3e59f979e20a1d01bb3be77f5a7e96a9b7dc7` and confirmed byte-identical with `cmp`. The file was **not** patched: the OpenAPI Generator `7.28.0` `info.summary` rejection is absorbed in build configuration, per D-17.
- Wrote `api/TELDRIVE_VERSION` with exactly four machine-parseable provenance fields (`VERSION`, `COMMIT`, `SOURCE_URL`, `SHA256`) plus a 63-line `#` comment audit that records the real 2.0.14 contract for Phases 2-4: `GET /health/live` + `GET /health/ready` for the setup probe, `POST /v1/auth/telegram/qr/start` (`201`) and `POST /v1/auth/telegram/qr/poll` (`202` pending / `200` `TokenPair`) with `Idempotency-Key` on both, the manual `Response<ResponseBody>` poll adapter, `GET /v1/files` cursor pagination, and the non-`@Streaming` download boundary at `/v1/files/{fileId}/content/{fileName}`.
- Added `app/src/debug/res/values/strings.xml` with `app_name = "Teldrive Debug"`, so debug builds (`io.github.mndl27.teldrive.debug`) and release builds (`Teldrive`) install side-by-side. The release resource was left untouched.
- Rewrote `README.md` for `Teldrive v2.0.14+` and `io.github.mndl27.teldrive`: the Phase 1 launch-shell status, the planned setup/sign-in/browse/download capabilities mapped to their real endpoints and status codes, the greenfield package architecture (`TeldriveApp.kt`, `MainActivity.kt`, `core/`, `data/`, `di/`, `feature/`, `navigation/`, generated code under `app/build/generated/openapi`), the contract/provenance table, JDK 17 + `platforms;android-37.1` + `build-tools;36.0.0` prerequisites, the exact CI verification command, and the strict FOSS policy. Every stale prototype reference (`v1.8.3`, `172.19.0.10:8080`, `com.tgdrive.app`, `EncryptedSharedPreferences`, the raw-socket WebSocket reader) is gone.

## Task Commits

Each task was committed atomically:

1. **Task 1: Vendor verbatim Teldrive 2.0.14 OpenAPI spec and write api/TELDRIVE_VERSION** - `5994904` (feat)
2. **Task 2: Add debug app_name string resource and rewrite README.md for v2.0.14+ and new package layout** - `e6c363e` (feat)

**Plan metadata:** committed separately as `docs(01-02): complete toolchain, openapi contract & CI plan` — this SUMMARY, plus `STATE.md`, `ROADMAP.md` and `REQUIREMENTS.md`

## Files Created/Modified

- `api/teldrive.openapi.yaml` - **New.** Verbatim upstream Teldrive 2.0.14 OpenAPI 3.0.0 specification (232,736 bytes, SHA-256 `bdfcb3c…`)
- `api/TELDRIVE_VERSION` - **New.** Machine-parseable provenance (`VERSION`, `COMMIT`, `SOURCE_URL`, `SHA256`) plus the D-15 endpoint-boundary audit and the D-17 generator exception
- `app/src/debug/res/values/strings.xml` - **New.** Debug buildType launcher label (`Teldrive Debug`) for side-by-side installs
- `README.md` - Rewritten greenfield documentation for `Teldrive v2.0.14+`, `io.github.mndl27.teldrive`, the new package architecture and the Phase 1 CI command

## Decisions Made

- **Kept the specification byte-exact.** The plan's prohibition (and D-14) forbid patching `api/teldrive.openapi.yaml` away from the upstream SHA-256. The upstream document's `info.summary` field — which OpenAPI Generator `7.28.0` rejects during validation — is therefore a *build configuration* problem, not a document problem: Plan 01-03 enforces the exact reviewed digest via `:app:verifyTeldriveOpenApi` before `:app:openApiGenerate` runs and compiles the generated Kotlin in the Wave 2 JDK 17 PR gate.
- **Put the endpoint audit in `api/TELDRIVE_VERSION`, not only in the planning directory.** The D-15 manual-adapter boundaries are the contract that Phases 2-4 implement against. Recording them as `#` comments beside the spec keeps them in git, versioned with the contract, and machine-parseable in the same file as the four provenance fields.
- **Excluded the public-share API from MVP-0 generation.** With the pinned template, its four cookie parameters produce invalid Kotlin signatures. Public share links are already out of MVP-0 scope in `PROJECT.md`, so the exclusion costs nothing and is recorded in the D-17 block.
- **Documented the final CI command verbatim, including `--no-daemon`.** Plan `01-06` checks the documented command against the workflow; copying it exactly (rather than paraphrasing) makes that check a string comparison instead of a judgement call.
- **Added the debug label as a resource overlay rather than a build-script value.** `app/src/main/res/values/strings.xml` keeps `Teldrive`; the debug source set overrides it. This satisfies D-03 without making the launcher label depend on a Gradle string substitution.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

- **The mandatory pre-commit guard aborted the first Task 1 commit.** The guard ran `gsd_run query git.base-branch --is-protected main` without the GSD toolchain on `PATH`, so the verb was not found, the fallback classified `main` as protected, and the commit was refused before anything was staged. No file had been modified by the failed attempt. Re-running the identical commit with `export PATH="$HOME/.hermes/gsd-core/bin:$PATH"` — the PATH setup the dispatch brief requires before any `gsd_run` call — made the verb resolve and the guard correctly report `is_protected=false` (the project sets `git.allow_default_branch_commits: true` with `git.branching_strategy: "none"`). The commit then landed normally. This was an executor-side invocation slip, not a plan or repository defect.
- **Pre-existing untracked artifact.** `.planning/phases/01-toolchain-openapi-contract-ci/.review-diagnostics/20261203T151825Z-gsd-review-y8f2l9hm/` (plan-review tool output from 2026-12-03) was already untracked before this plan started and is not part of Plan 01-02's scope. It was deliberately left untracked rather than committed into this plan's history or added to `.gitignore`.
- **No local JDK or Android SDK (D-32).** Nothing in this plan needs them: both task gates are source- and provenance-level checks that run on the host. The Gradle-level consequences of the vendored contract — generation, digest enforcement and generated Kotlin compilation — are routed to the Wave 2 JDK 17 PR gate in Plan `01-03` and the full suite in Plan `01-06`.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- **Ready for `01-03`:** `api/teldrive.openapi.yaml` and `api/TELDRIVE_VERSION` are in place with a verified digest and the complete provenance tuple, so `:app:verifyTeldriveOpenApi` has a stable input to enforce before `:app:openApiGenerate`. Plan 01-03 still owns `validateSpec = false`, the `typeMappings`/`importMappings` set, the `openapiGeneratorIgnoreList` (including `**/api/PublicSharesApi.kt`), and the generated-source wiring.
- **Ready for `01-04` / `01-05`:** the `Teldrive Debug` launcher label exists, so the setup shell can assert its own title; the package root and the `data/` generation boundary are documented in `README.md` for the `TeldriveApp` / `AppContainer` / Navigation 3 work.
- **Ready for `01-06`:** `README.md` carries the exact final CI command, so the final-gate check is a string comparison against the workflow.
- **Carried into `01-03`:** the AGP `9.5.3` + Gradle `9.9.1` + JDK 17 combination still has to be exercised on real CI, and the D-08 `9.8.1` wrapper fallback remains available should the Wave 2 PR gate expose a Gradle 9.9.1 plugin regression.
- **Open carry-forward:** `TOOL-01` and `ARCH-01` stay open in `REQUIREMENTS.md` until every Phase 1 plan declaring them has produced a `*-SUMMARY.md`, per the shared-requirement-ID gate (Plans 01-03 through 01-06 still declare them).

## Self-Check: PASSED

- All 4 `key-files` paths exist on disk (`FOUND` for each).
- Both task commits are ancestors of `HEAD` (`5994904`, `e6c363e`).
- Task 1 automated gate: `OPENAPI_VENDOR_OK`. Task 2 automated gate: `STRINGS_AND_README_OK`.
- Task 1 acceptance criteria: 2/2 PASS (verbatim SHA-256 spec; exactly four provenance values with the D-15 and D-17 notes in `#` comments). Task 2 acceptance criteria: 2/2 PASS (valid Android resource XML with `app_name = "Teldrive Debug"`; README documents the version, package, package directories, contract paths and the full Gradle command with zero stale references).
- Plan-level verification: both `<verify>` commands re-run clean at plan close; `cmp` confirms the vendored spec is byte-identical to the upstream download; `gsd_run check evaluation-scope --plan "01-02" --commits-only --raw` resolves to exactly the 2 task commits on this branch.
- Broader stale-reference sweep beyond the gate's list: no `com.tgdrive`, no `EncryptedSharedPreferences`, no legacy `/api/auth/ws` route, no hardcoded port.
- Stub scan over the created/modified files: no stub patterns found.

---
*Phase: 01-toolchain-openapi-contract-ci*
*Completed: 2026-12-03*
