# Roadmap: Teldrive Android

## Overview

v0.2.0 (MVP-0: setup → auth → browse → download on Teldrive 1.8.3 and 2.0.14+) is complete and archived in `.planning/milestones/v0.2.0-ROADMAP.md`. v0.3.0 adds browsing polish and file mutations on top of the shipped browsing/download surface. Background transfers, multi-profile, LAN failover, TOFU, and proxy headers follow in later milestones.

## v0.3.0 — Browsing Polish & File Mutations

**Status:** Planning
**Milestone Goal:** Make the shipped file browser productive to use daily: find files (search/sort/filters), inspect them (details), organize them (create/rename/move/delete), and recognize them without opening (thumbnails/preview), plus a settings surface.

### Phase 1: Search, Sort, Filters & File Details

**Goal:** Users can find files fast inside the existing browsing UI: debounced search scoped to the current folder (and deep search where the server supports it), sort controls (natural name, date, size), multi-select category filter chips, and a file details bottom sheet (MIME type, exact size, encryption status, updated timestamp, storage channel). Includes the settings screen skeleton (server version/route, theme, cache clearing, sign-out) if it fits the phase boundary.
**Requirements**: FILES-04, FILES-06, SETTINGS-01
**Depends on:** v0.2.0 (archived)
**Success Criteria**:
  1. MockWebServer tests confirm search/sort/filter parameters reach both family APIs correctly and results replace (never append-duplicate) the current listing.
  2. On device, search narrows a folder, sort changes order predictably on both families, category chips filter, and the details sheet shows correct metadata for a file and a folder.
**Plans**: 3/3 plans executed

**Verification:** Automated CI passed with 151 JVM tests (branch run 48999828915, main run 49000213799; lint 0 errors). Signed prerelease `0.2.0.90-debug` published with whole-drive search, scoped sort, and download-speed fixes; device UAT (`01-UAT.md`) pending.

Plans:
- [x] 01-01-PLAN.md — FolderQuery domain type, Modern + Legacy search/sort/filter repository support (incl. legacy parentId=nil root find), and persisted SettingsStore
- [x] 01-02-PLAN.md — FilesViewModel query state machine, FilesScreen search/sort/chips UI, and details block in the action sheet
- [x] 01-03-PLAN.md — Settings screen + route + MainActivity theme wiring, full gate, 01-VERIFICATION.md, and 01-UAT.md

### Phase 2: File Mutations

**Goal:** Users can organize their drive from the phone: create folder, rename, move, and delete (with confirmation), on both API families, with the listing refreshing in place afterwards.
**Requirements**: FILES-05
**Depends on:** Phase 1
**Success Criteria**:
  1. MockWebServer tests confirm each mutation reaches the correct family endpoint with the profile-scoped credential and that errors surface inline without corrupting the listing.
  2. On device: create a folder, rename a file, move it, delete it (confirmed), and see every change reflected in the list without leaving the screen.
**Plans**: TBD

Plans:
- [ ] 02-01: Mutation repositories/APIs for both families (mkdir/rename/move/delete, incl. legacy endpoints)
- [ ] 02-02: Mutation UI (create folder dialog, rename/move/delete actions with confirmation) wired into FilesScreen

### Phase 3: Thumbnails & Preview

**Goal:** Recognizable files at a glance: Coil 3 authenticated thumbnails in the list (URL-independent cache keys per profile+file generation) and a full-screen zoomable image preview for image entries.
**Requirements**: FILES-07
**Depends on:** Phase 2
**Success Criteria**:
  1. Thumbnail loader tests confirm authenticated requests (family-correct headers/cookie), cache keys scoped by profile + file id + generation, and no credential leakage into logs or shared caches.
  2. On device, image thumbnails render in the list, tapping an image opens a zoomable preview, and non-image entries degrade gracefully (kind icon).
**Plans**: TBD

Plans:
- [ ] 03-01: Coil authenticated image loader + cache-key design in `data/`/`core/`
- [ ] 03-02: Thumbnail rows + full-screen image preview UI

## Future Milestones (Post-v0.3.0)

- **v0.4.0 — Background Transfers & Share Sheet:** WorkManager chunked uploads/downloads, foreground notifications, transfers screen, channel picker, `ACTION_SEND` intake.
- **v0.5.0 — Multi-Profile, LAN/Remote, TOFU & Proxy Headers:** profile switcher, `ConnectivityManager` failover, per-endpoint TOFU/custom CA, proxy headers, scoped 401 isolation, cache keys.
- **v1.0.0 — Release Hardening & Deep Android Integration:** signed R8 release, F-Droid/Obtainium metadata, OpenAPI drift workflow, Media3 streaming, Room cache, shares, DocumentsProvider, scheduled backup, app lock.
