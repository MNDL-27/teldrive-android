# Phase 4 UI Spec — FilesScreen (Folder Browsing & Downloads)

**Phase:** 04-folder-browsing-downloads-e2e
**Status:** Locked for planning (densify from existing `FilesPlaceholderScreen` patterns; see `04-CONTEXT.md` D-10/D-11)

## Layout

Full-width browsing surface (not the centered `ServerFlowLayout` column used by setup/login):

1. **Header block** (retained from placeholder): `Files` headline, compact `ServerSummary` card (server URL, Teldrive version, auth-method label), session feedback notice when present.
2. **Breadcrumb bar**: horizontally scrollable row of segments — root segment (account/server label from session feedback if known, else server host) followed by each open folder name. Current folder is non-clickable emphasized text; ancestors are 48dp touch targets that pop the stack to that level. Root segment pops to root.
3. **List** (`LazyColumn`, weight 1): one row per entry.
   - Folder row: folder icon, name (1 line, ellipsis), subtitle `Folder` + modified date when known. Whole row clickable → push folder.
   - File row: file icon (by kind only in this phase — no MIME iconography/thumbnails), name, subtitle with size (human readable) + modified date when known; `Encrypted` badge text when the entry is encrypted. **Tapping a file row opens the action sheet** (D-13, below). Trailing actions (48dp each, quick-action shortcuts mirroring the sheet):
     - Not downloaded / idle: **Download** icon-button.
     - Downloading this entry: linear progress (determinate when total known, else indeterminate) + percent text + **Cancel** icon-button; other rows' download buttons disabled.
     - Completed: **Open** and **Share** icon-buttons.
     - Failed: error text under the name + **Download** (retry) icon-button.
4. **Footer actions** (retained verbatim from placeholder): **Verify session** (primary, busy spinner), **Sign out** (outlined, error color), **Change server** (text) in a wrapping `FlowRow`, with the existing confirmation dialogs/toasts semantics unchanged.
5. **Load-more footer**: spinner row while the next page loads; silent no-op at end of folder. Pull-to-refresh (`PullToRefreshBox`) reloads page 1 of the current folder. Scrolling near the end triggers load-more exactly once per in-flight page (VM-guarded).
6. **File action sheet** (D-13, owner-confirmed): `ModalBottomSheet` for the tapped file showing its name, size/date subtitle, and encrypted badge, with the same contextual actions as the row — **Download** (idle), progress + **Cancel** (running; sheet stays in sync with row progress), **Open**/**Share** (completed), error text + **Download** retry (failed). Selecting an action dismisses the sheet (except Cancel-download state changes, which dismiss back to the row). Folder rows never open a sheet.

## States

| State | Rendering |
|---|---|
| First load | Centered progress + `Loading files…` (announced) |
| Empty folder | `This folder is empty` notice, list area otherwise blank |
| Load error (first page) | Error notice (`login_error_connection`-style copy family, files-specific strings) + **Retry** button |
| Load-more error | Existing entries stay; small error row with **Retry** at list end |
| Refreshing | Pull-refresh indicator; existing entries stay visible |
| Downloading | Per-row progress + cancel (above); breadcrumb/footer remain usable except sign-out/change-server are disabled while a download runs (they must cancel it first — VM enforces) |
| Completed download | Open/Share enabled on that row; a transient confirmation notice names the saved file |
| Session expired (`401`) | No files-specific UI: existing interceptor/`SessionManager` path routes to Login (placeholder behavior preserved) |

Accessibility: heading semantics on `Files`, breadcrumb segments are buttons with folder-name descriptions, row actions carry content descriptions (`Download <name>`, `Open <name>`, `Share <name>`, `Cancel download`), progress is a labeled semantics node, min touch target 48dp, layouts must remain usable at 200% font scale and with IME closed (no text fields on this screen except none — search is out of scope).

## Strings (new, `files_*` prefix)

`files_loading`, `files_empty_folder`, `files_load_failed`, `files_retry`, `files_download`, `files_downloading` (with percent placeholder), `files_cancel_download`, `files_open`, `files_share`, `files_download_completed` (with file name), `files_download_failed`, `files_storage_permission_denied`, `files_root_label` fallback, plus per-action content descriptions reusing the verbs above. Existing `files_title`, `files_verify_session`, `files_sign_out`, dialog strings, and `setup_edit_title` are reused unchanged.

## Out of scope (visual)

Search field, sort/filter chips, grid view, thumbnails/previews, multi-select, details sheet, transfer queue screen — v0.3.0/v0.4.0 per ROADMAP.
