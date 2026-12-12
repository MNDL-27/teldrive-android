# Phase 01 (v0.3.0): Search, Sort, Filters & File Details - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-12-12
**Phase:** 01-search-sort-filters-file-details (v0.3.0 — first phase of the new milestone)
**Areas discussed:** Search scope, sort controls, category filters, file details placement, settings scope

---

## Search scope

| Option | Description | Selected |
|--------|-------------|----------|
| Current folder | Searches within the folder you're currently browsing (both servers support path-scoped queries). Predictable and cheap. | ✓ |
| Whole drive | Always searches the whole drive from wherever you are. Supported via deep search on legacy; drive-wide scope on modern. | |
| Both, with a toggle | Default current-folder, optional whole-drive action in results. More UI to build. | |

**User's choice:** Current folder
**Notes:** Root-level search on legacy must be sent via `parentId=nil` (not a bare `path=/`), since `resolvePathID("/")` targets a folder literally named "root" rather than the drive root. Deep search (recursive descendants) stays out of scope for v0.3.0.

## Sort controls

| Option | Description | Selected |
|--------|-------------|----------|
| Name/Date/Size + direction | Small sort menu: Name / Date / Size + ascending/descending. Both servers support name/updatedAt/size with asc/desc order. | ✓ |
| Quick toggle only | Tap cycles A→Z, Z→A, newest, oldest, largest. Fewer choices but faster. | |
| Everything incl. ID/folders-first | All options including ID sort and a folders-first client toggle. Most clutter, and folders-first is approximate across pages. | |

**User's choice:** Name/Date/Size + direction
**Notes:** Maps to `sort=name|updatedAt|size` and `order=asc|desc` on both families. Folders-first remains off (Phase 4 decision: approximate across pages). Sort is server-side, so it works across pagination.

## Category filter chips

| Option | Description | Selected |
|--------|-------------|----------|
| Category multi-select | Server-classified categories: Images, Videos, Audio, Documents, Archives, Other. Multiple chips active = union. | ✓ |
| A few common types only | Just Images / Videos / Documents toggles to keep the bar small. | |
| No category filters yet | Skip category filters in v0.3.0 — search + sort is enough. | |

**User's choice:** Category multi-select
**Notes:** Wire enum is singular (`archive`, `audio`, `document`, `image`, `video`, `other`); UI shows plural labels. Legacy OR-joins categories (verified upstream); modern `category` is an array query param with the same enum. "Other" is a real server category, not "everything not matched client-side".

## File details sheet

| Option | Description | Selected |
|--------|-------------|----------|
| Inside the action sheet | Extend the existing action sheet: full name, kind, exact bytes, MIME, encrypted flag, modified date, and parent/location when available. | ✓ |
| Separate Details action | Separate "Details" entry opens its own sheet with all metadata. Keeps the action sheet short. | |

**User's choice:** Inside the action sheet
**Notes:** Extends the Phase 4 D-13 sheet rather than adding a second sheet type. No separate metadata fetch in v0.3.0 — uses entry fields already on the listing (channel info only if the server supplies it; legacy list responses do not include channelId).

## Settings scope

| Option | Description | Selected |
|--------|-------------|----------|
| Minimal, real items only | Server URL + version + auth label, theme/dynamic-color toggle, sign-out, and clear-downloaded-file records (only things that exist in the app). | ✓ |
| Include thumbnail-cache clearing | Also a clear-thumbnail-cache button (only meaningful once Phase 3 thumbnails exist). | |

**User's choice:** Minimal, real items only
**Notes:** `SETTINGS-01` interpreted as real state only: profile info, theme preference (new in this phase), sign-out/change-server actions, and clearing the in-memory download-completion state of the current folder. No offline directory cache exists in v0.3.0 (CACHE-01 is v1.0.0), and the thumbnail cache does not exist until Phase 3, so there is nothing real to clear there yet. Theme toggle is persisted as a user preference (follows system by default).
