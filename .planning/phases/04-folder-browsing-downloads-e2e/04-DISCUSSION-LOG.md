# Phase 04: Folder Browsing, Downloads & E2E - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-12-12
**Phase:** 04-folder-browsing-downloads-e2e
**Areas discussed:** Old-Android (API 26–28) support, legacy 1.8.3 scope, download completion behavior, download destination, background downloads

**Process note:** Planning (04-CONTEXT/RESEARCH/PLANS) was drafted first in this session and the discuss step was run afterward at the maintainer's request ("You didn't discuss or research why???"). The maintainer's answers below confirmed every recommended option, so no plan restructures were required; the alternatives were explicitly considered and rejected/deferred as recorded here. Areas not put to the maintainer (file-row tap targets, server-default sorting, session-control placement in the footer) keep the defaults encoded in `04-UI-SPEC.md` / `04-CONTEXT.md` D-10/D-11 and may be revisited during execution review.

---

## Old Android support

| Option | Description | Selected |
|--------|-------------|----------|
| Keep API 26 fallback | Downloads also work on Android 8–10 via a legacy writer + storage permission. More code, wider device support — matches the original Phase 1 decision. | ✓ |
| Raise minSdk to 29 | MediaStore-only downloads, much simpler. Drops Android 8, 9, and 10 devices permanently. | |

**User's choice:** Keep API 26 fallback
**Notes:** Confirms Phase 1 `D-04` and `04-CONTEXT.md` D-07. The API 26–28 legacy writer, runtime permission, and `FileProvider` exposure in 04-02 stay in scope.

---

## Legacy 1.8.3 scope

| Option | Description | Selected |
|--------|-------------|----------|
| Both families in Phase 4 | Matches the roadmap and the maintainer's live 1.8.3 server. Slightly larger phase: manual page-based API alongside the generated one. | ✓ |
| Modern first, Legacy later | Smaller Phase 4, but the app can't browse files on the maintainer's own 1.8.3 server until a follow-up phase. | |

**User's choice:** Both families in Phase 4
**Notes:** Confirms `04-CONTEXT.md` D-01/D-04 and the roadmap line "Legacy work to plan with Phase 4" (folded into 04-01).

---

## Download completion behavior

| Option | Description | Selected |
|--------|-------------|----------|
| Stay in list, show Open/Share | Progress shows on the file's row; when done, Open and Share buttons appear on that row. You stay browsing. | ✓ |
| Auto-open when done | Download completes and the file immediately opens in its viewer app. Fewer taps, but interrupts browsing. | |
| Ask every time | A dialog after each download: Open / Share / Done. Most control, most taps. | |

**User's choice:** Stay in list, show Open/Share
**Notes:** Confirms `04-CONTEXT.md` D-09 and the `04-UI-SPEC.md` completed-row state.

---

## Download destination

| Option | Description | Selected |
|--------|-------------|----------|
| Public Downloads folder | Visible in the system Files/Downloads app and survives clearing app data. Matches requirement FILES-03 wording. | ✓ |
| App-only storage | Files live in private storage, reachable only via Open/Share from inside the app. Private, but invisible to gallery/file managers. | |

**User's choice:** Public Downloads folder
**Notes:** Confirms `04-CONTEXT.md` D-06 (MediaStore Downloads on API 29+, public Downloads directory on API 26–28).

---

## Background downloads

| Option | Description | Selected |
|--------|-------------|----------|
| Foreground only for MVP | Progress in-app, cancel anytime; switching away may pause/kill a large download. Background transfers are already roadmap v0.4.0 scope. | ✓ |
| Background service now | Foreground-service downloads with a persistent notification (like the Phase 3 auth keep-alive). Bigger scope: notification controls, resume-after-kill questions. | |

**User's choice:** Foreground only for MVP
**Notes:** Confirms `04-CONTEXT.md` D-06/D-08 scope boundary. Background downloads remain v0.4.0 (WorkManager) roadmap scope; the Phase 3 `AuthKeepAliveService` precedent is noted in `04-RESEARCH.md` Pitfall 8 as the known limitation, not a Phase 4 deliverable.
