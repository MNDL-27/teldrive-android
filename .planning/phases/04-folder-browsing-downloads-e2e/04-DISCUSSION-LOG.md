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

---

## Round 2 — Gray areas (2026-12-12)

Follow-up at the maintainer's prompt ("what about all the gray space??????"): the undecided implementation areas around file interaction, listing order, duplicate handling, re-download, and session-control placement that the first discuss round had left as silent UI-SPEC defaults.

### File tap behavior

| Option | Description | Selected |
|--------|-------------|----------|
| Tap opens action sheet | Tapping a file opens a small sheet: Download (or Open/Share if completed), plus file name/size/date. Extra tap per download, cleaner rows. | ✓ |
| Download button only | Tapping a file row does nothing; actions happen only via the row's trailing buttons. Folder rows still navigate on tap. | |
| Tap downloads immediately | One tap starts the download. Fast, but easy to trigger accidentally while scrolling. | |

**User's choice:** Tap opens action sheet
**Notes:** New decision `04-CONTEXT.md` D-13. Folder rows still navigate directly on tap; the sheet mirrors the row's contextual actions (Download / progress+Cancel / Open+Share / retry) and adds file details. This replaces the button-only default in the first `04-UI-SPEC.md` draft.

### Listing order

| Option | Description | Selected |
|--------|-------------|----------|
| Pure server order (alphabetical) | Exactly as the server returns (name asc interleaved files+folders, correctly paginated). Predictable across pages. | ✓ |
| Folders first, then name | Client-side sort of loaded entries — approximate across pages (verified: neither server offers a folders-first sort; Modern `FileSort` is name/updatedAt/size/id). | |
| Add sort controls now | Pull sort-by (name/date/size) + direction UI from v0.3.0 (`FILES-04`) into Phase 4. | |

**User's choice:** Pure server order (alphabetical)
**Notes:** Confirms `04-CONTEXT.md` D-03/D-04 as planned (no sort parameters beyond server defaults; legacy `sort=name&order=asc` is the server default made explicit). Folders-first client sorting and in-phase sort UI were considered and rejected.

### Duplicate filenames in Downloads

| Option | Description | Selected |
|--------|-------------|----------|
| Auto-rename with (1), (2)… | MediaStore does this automatically on new Android; the legacy writer mirrors it. Original file is never overwritten. | ✓ |
| Overwrite the existing file | Re-download replaces the previous copy. | |
| Ask every time | Dialog before downloading a duplicate: Replace / Rename / Cancel. | |

**User's choice:** Auto-rename with (1), (2)…
**Notes:** Confirms `04-CONTEXT.md` D-06/D-07 as planned (04-02 writers).

### Re-downloading a completed file

| Option | Description | Selected |
|--------|-------------|----------|
| Open/Share only | Row stays completed until you leave/re-enter the folder. To get a fresh copy, delete it in Downloads and re-download. | ✓ |
| Also offer Download again | Completed row also has a re-download button (another copy per the duplicate rule). | |

**User's choice:** Open/Share only
**Notes:** Confirms `04-CONTEXT.md` D-09 as planned. Known MVP caveat recorded in the option: if the external copy is deleted/moved, the row still presents the stale completed state until the folder is re-entered/refreshed.

### Session control placement

| Option | Description | Selected |
|--------|-------------|----------|
| Keep footer buttons | Same visible buttons + confirmation dialogs as the placeholder (migrated verbatim). Maximum discoverability. | ✓ |
| Overflow menu (⋮) | Session actions tucked into the top-bar menu. Cleaner browsing screen, more taps to sign out. | |

**User's choice:** Keep footer buttons
**Notes:** Confirms `04-CONTEXT.md` D-10 as planned.

### Gray areas not put to a vote (defaults retained)

Load-more auto-triggers near the end; cancelling a download is immediate (no confirmation); the root breadcrumb segment shows the account/server label; the storage permission is requested at download time on API 26–28; encrypted entries show a badge only; generic kind icons (no thumbnails this phase). These remain as encoded in `04-UI-SPEC.md` and may be revisited during execution review.
