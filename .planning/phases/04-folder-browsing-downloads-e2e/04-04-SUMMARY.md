# 04-04 Summary — Verification Gate, Device UAT & Close-Out Bookkeeping

**Status:** Automated verification complete; device UAT pending on the signed prerelease
**Commits:** Waves 04-01…04-03 (`8e652b6`…`3e434b9`), evidence docs `51b2bba`, bookkeeping follow-up

## Delivered

- **Full gate evidence:** Branch CI run 48876749652 green (123 tests, 0 failures/skips, lint 0 errors/9 warnings) at code head `3e434b9`; promoted to `main` (`51b2bba`) where CI run 48877459720 re-verified green and `release.yml` published signed prerelease **`0.2.0.65-debug`** (run 48878039801, signer verified by the workflow).
- **Records:** `04-VALIDATION.md` flipped to verified with per-task ✅ rows from run evidence; `04-VERIFICATION.md` created with per-requirement automated evidence and honest device-pending cells; the wave summaries `04-01-SUMMARY.md`…`04-03-SUMMARY.md` record each wave's decisions and fixes.
- **04-UAT.md:** Four device tests (Modern E2E, Legacy E2E incl. offset-quirk + byte-identical checks, API 26–28 fallback, layout/lifecycle) all `[pending]` awaiting a device run on `0.2.0.65-debug` — nothing marked passed without a device.
- **Bookkeeping:** ROADMAP Phase 4 verification line, REQUIREMENTS traces (`ARCH-03` implemented/automated; `FILES-*`/`SESSION-01`/`LEGACY-03` implemented, device UAT pending), STATE/state.json advanced to Phase 4 verifying with `/gsd-verify-work 4` as next step.

## Execution notes (fixes during the waves)

- Wave 2's first CI run deadlocked in `StreamDownloaderTest`'s cancellation case (`runBlocking` event-loop thread blocked on latches while the download coroutine inherited the same thread); fixed by running the download and latch waits on `Dispatchers.Default`, plus a missing-import and a byte-count fixture correction. Documented here so the pattern is not repeated.
- Wave 3: missing `remember` import; lint `LocalContextGetResourceValueCall` (transient notice now uses a composition-captured `stringResource`); Kotlin internal-type exposure from a test's inferred return type.
- Wave 1 decision recorded in `04-01-SUMMARY.md`: manual `@Streaming` modern download adapter chosen over the generated operation (unverifiable signature without a local build; streaming guaranteed).
