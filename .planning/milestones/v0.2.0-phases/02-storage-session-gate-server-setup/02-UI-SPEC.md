---
phase: "02"
slug: storage-session-gate-server-setup
status: approved
shadcn_initialized: false
preset: none
created: "2026-12-06"
reviewed_at: "2026-12-06"
---

# Phase 02 — UI Design Contract

`02-CONTEXT.md` D-01–D-22 govern server validation, consent, persistence, and routing. This contract defines the Android UI for `SETUP-01` and `SETUP-02`, including the session states exposed by `ARCH-02` and the launch polish in `WINDOWS.md` items 5–8. Login and Files are Phase 2 placeholders. Phase 3 adds authentication and Phase 4 adds file browsing.

## Design System

| Property | Value |
|---|---|
| Tool | none |
| Preset | Native Android |
| Component library | Jetpack Compose Material 3 through Compose BOM `2026.11.01` and the existing `TeldriveTheme` |
| Icon library | Existing Android vector launcher mark. Actions use visible text labels. |
| Font | Platform sans-serif through `TeldriveTypography` |

Use edge-to-edge `Scaffold` with safe drawing insets and the existing `MainActivity` resize behavior. Use Material 3 shapes, component states, and typography. `TeldriveTheme` follows system light or dark mode and uses Dynamic Color on Android 12 and newer when enabled.

## Spacing Scale

| Token | Value | Usage |
|---|---|---|
| xs | 4dp | Field preview, helper, and error separation |
| sm | 8dp | Related text lines and feedback content |
| md | 16dp | Form groups, warning card padding, and action spacing |
| lg | 24dp | Screen gutters and top and bottom padding |
| xl | 32dp | Separation between the heading group and form |
| 2xl | 48dp | Minimum interactive touch target in both dimensions |

## Typography

| Role | Theme Style | Size | Weight | Line Height | Usage |
|---|---|---|---|---|---|
| Screen title | `headlineSmall` | 24sp | 400 | 32sp | Setup, edit, Login, and Files headings |
| URL input | `bodyLarge` | 16sp | 400 | 24sp | Editable URL and resting field label |
| Body | `bodyMedium` | 14sp | 400 | 20sp | Instructions, endpoint and version values, and notices |
| Action and emphasis | `labelLarge` | 14sp | 500 | 20sp | Buttons and warning titles |
| Supporting | `bodySmall` | 12sp | 400 | 16sp | Preview, input hints and errors, and floating field label |

Use scaled typography and allow helper, warning, and status text to reflow. Layout must accommodate multiline action labels without clipping. The URL entry is single-line and scrolls horizontally with the caret. Read-only URLs wrap across lines, including long segments. Set URL values explicitly left-to-right, including values interpolated into preview and redirect messages in RTL layouts.

## Color

| Role | Theme Tokens | Fallback Light / Dark | Usage |
|---|---|---|---|
| Dominant (60%) | `surface` / `onSurface` | `#F8F9FF` / `#101418` surface | Screen background and normal content |
| Secondary (30%) | `surfaceVariant` / `onSurfaceVariant` | `#DDE3EA` / `#41474D` container | Confirmation and redirect cards, secondary text through its foreground token |
| Accent (10%) | `primary` / `onPrimary` | `#006494` / `#8BCEFF` primary | Current primary action, progress indicator, and focused field outline and label |
| Error | `error` | `#BA1A1A` / `#FFB4AB` error | Blocking errors and invalid field outline |

The proportions describe visual hierarchy. Reserve accent for the primary action (`Connect`, `Continue anyway`, `Use redirected URL`, or `Change server`), the active progress indicator, and field focus. In-probe progress uses the appropriate foreground token for its button container. Use the neutral card roles for consent and session notices. The phase exposes no dedicated destructive control. Inline copy identifies errors and required confirmations alongside color and visual treatment.

## Screen Layout and Behavior

### Setup

Use one top-aligned column with a content width up to 560dp, centered horizontally on wide screens. Order content as the title, helper, labeled URL field, URL preview or inline error, and the current action or inline feedback card. The field is the first task focus and the filled action is the visual anchor. Keep the column vertically scrollable with `imePadding()` and consume scaffold insets once. Keep wide layouts single-column. At 200% system font scale and with the keyboard open in landscape, the entire field, feedback, and actionable buttons are reachable by scrolling.

- Start with an empty field on first launch. Edit mode pre-fills the saved canonical server URL. The field takes `KeyboardType.Uri`; keyboard Done runs the same submission path as **Connect**, with a blank-input hint when the button is disabled.
- Display the normalized preview whenever a valid canonical URL differs from the raw input. Show the server base, including any proxy subpath, and derive the probe endpoint as `<base>/api/health/live` in accordance with D-01–D-04. Suppress the preview for invalid input. Use the inline validation copy when an invalid candidate is submitted.
- Enable **Connect** for nonblank input in the idle form. Pending consent or a redirect replaces that action with the explicit decision in the card. When a probe runs, keep the field editable, show an inline indeterminate spinner in the disabled primary button, and show **Cancel** beside or below it. Stack the actions when width or text scale requires it. A repeated Done has no effect while the probe, consent, or commit is pending.
- **Cancel** and raw text edits cancel an active 10-second probe. Keep the entered value on cancellation. Any raw text edit clears stale warning, redirect, and error states. A cancelled or superseded result cannot show feedback, save a profile, or navigate. Activity recreation preserves the input and pending decision and avoids duplicate requests.
- Before probing a public HTTP candidate, show the cleartext card. **Continue anyway** authorizes that candidate's probe and allows consent to be saved only with the verified profile. Local HTTP candidates described in D-05 can probe directly.
- After the probe, `ok` with a supported version saves immediately. For a degraded server or an unknown or development version, show the applicable warning copy. If both apply, show both reasons in one card. **Continue anyway** saves the successful candidate. An incompatible parsed version, invalid response, or failed probe shows the matching inline error and keeps the form available for correction or retry.
- When an allowed redirect meets D-18, display its normalized destination in an inline card. **Use redirected URL** replaces the field value and submits the new candidate through the same validation and consent flow. Blocked redirects show the dedicated inline error. Never follow a redirect in the background.
- Saving completes before navigation. After first setup, reset the root to Login. For a successful edit, pop Setup and show the saved profile on Login. Back from edit cancels any pending work and returns to Login with the saved profile. The canonical address controls credential retention in D-17.

### Offline Session Gate

| State | Surface |
|---|---|
| `Loading` | Full-window themed surface with a centered indeterminate progress indicator and the accessible status in the copy table. Hold this view until the stores settle so Setup cannot flash during restoration. |
| `NeedsServerSetup` | Setup form with the initial copy. Missing or reset profile maps to this entry. |
| `NeedsAuth` | Login placeholder with saved canonical URL as its focal content, optional verified version, and **Change server** as the primary action. Display the D-16 one-shot session-expiry notice when present. Credential-store recovery retains the saved endpoint. **Change server** pushes the Setup edit form. |
| `Authenticated` | Files heading and placeholder status. The heading is the visual anchor. |

The cold-launch gate uses persisted state as specified in D-09. Its routing is independent of server reachability. Apply the Setup column width and insets to the Login and Files placeholders. Omit the version row when no verified version is available. Use no login form, credentials, or file controls in the placeholders.

### Accessibility and Launch

- Read the heading, helper, URL field, supporting feedback, and actions in visual order. Associate validation with the field and announce changed errors and warnings using polite live-region semantics. Announce probe status once per attempt. Read each warning reason before its shared action. Give **Cancel** the accessible label “Cancel connection check”. Preserve focus and input on rotation. Keyboard and TalkBack users can reach every action and read the full normalized or saved URL.
- Reuse the launcher check mark in adaptive icon XML under `mipmap-anydpi-v26/` and point the manifest icon and round icon at the adaptive resource. Center the white `onPrimary` mark (`#FFFFFF`) over the blue fallback `primary` background (`#006494`) for circular and rounded launcher masks. Provide the mark as a monochrome layer for Android 13 and newer themed launchers.
- Set the platform `Theme.Teldrive` window background to the light fallback surface and provide the dark fallback `#101418` via `values-night/themes.xml`. Verify light and dark cold launch from the launcher through the first Compose frame.

## Copywriting Contract

Use string resources for the following English copy. `%1$s` is a value inserted at runtime.

| Element | Copy |
|---|---|
| Initial title and helper | **Connect to Teldrive** · Enter the address you use to open your Teldrive server. |
| Edit title and helper | **Change server** · Enter the address you want to use. Changing the server address requires signing in again. |
| URL field | **Server URL** |
| Normalized preview | Connect to %1$s |
| Idle primary action | **Connect** |
| Probe progress and action | **Checking server…** · **Cancel** |
| Remote cleartext card | **Unencrypted connection** · Connecting to %1$s over HTTP can expose your sign-in details and traffic. Use HTTPS if available. · **Continue anyway** |
| Degraded status warning | **Server health degraded** · Some server features may be unavailable. · **Continue anyway** |
| Unknown or development version warning | **Version could not be verified** · This server may be incompatible. Check its Teldrive version. · **Continue anyway** |
| Eligible redirect card | **Server address changed** · The server redirected to %1$s. · **Use redirected URL** |
| Blank input on Done | Enter your server URL. |
| Invalid or incomplete URL | Enter a valid server address, such as `https://drive.example.com`. |
| Unsupported scheme | Use an HTTP or HTTPS server URL. |
| Query, fragment, or embedded credentials | Remove the query, fragment, or sign-in details from the server URL. |
| Deep API endpoint pasted | Enter the server address up to its Teldrive subpath. Remove the `/api/` endpoint path. |
| DNS failure | Couldn’t find the server. Check the hostname and your network connection. |
| Connection refused | The server refused the connection. Check that Teldrive is running and that the port is correct. |
| Timeout | The server didn’t respond in time. Check your connection and try again. |
| TLS certificate error | The server certificate couldn’t be verified. Use an HTTPS address with a trusted certificate. |
| Local-only TLS alternative | For a local server, you can also enter its HTTP address if available. |
| Probe returned 404 | The server returned HTTP 404 for the Teldrive health check. Make sure your server runs Teldrive %1$s or later. If it does, check the server address, including any subpath, and the reverse proxy. |
| Invalid health response | The server returned an invalid health response. Check that this address serves Teldrive. |
| Incompatible version | This server runs Teldrive %1$s. Update it to Teldrive %2$s or later. |
| Blocked or unusable redirect | The server redirected to an unsupported address. Enter its Teldrive URL directly. |
| Other HTTP or network failure | Couldn’t reach the Teldrive health check. Check the server address and try again. |
| Profile save failure | Couldn’t save the server settings. Try connecting again. |
| Session Loading status | Restoring session… |
| Login | **Sign in to Teldrive** · **Server URL** · **Teldrive version** when available · **Change server** |
| Session expired | Session expired — sign in again |
| Files | **Files** · Your server is connected. File browsing will be available in a later release. |

Take the minimum version in the incompatible-version and HTTP 404 messages from the app's authoritative compatibility value tied to `api/TELDRIVE_VERSION`. The former Phase 1 version footer is replaced by the setup helper. Error text describes the issue and next action without displaying raw response bodies or embedded credentials.

## UI Considerations

27 applicable considerations with 24 explicit acceptance criteria, 3 dismissed items, and 0 unresolved items.

| Category | Element(s) | Status | Resolution / Reason |
|---|---|---|---|
| empty | E1 — Setup form | ✅ covered | First-time Setup opens with a blank URL, a visible field label and helper, and disabled Connect. Edit Setup opens with the saved canonical URL. |
| loading | E1 — Setup form | ✅ covered | Starting a probe keeps the URL editable and leaves the normalized preview visible when applicable. A text change cancels the current probe. |
| error | E1 — Setup form | ✅ covered | Input and probe failures render the matching copy beneath the URL field and keep the raw URL available for correction. |
| partial | E1 — Setup form | ✅ covered | The preview appears only when a valid canonical URL differs from the raw value. Done on a blank or invalid URL shows the corresponding field hint without starting a probe. |
| overflow | E1 — Setup form | ✅ covered | At 200% font scale in landscape with the IME open, vertical scrolling keeps the URL, messages, and actions reachable. |
| long-text | E1 — Setup form | ✅ covered | The single-line field follows the caret horizontally and the read-only preview wraps the full canonical URL in left-to-right order. |
| loading | E2 — Connection actions | ✅ covered | The primary button shows in-flight progress while Cancel remains available. One submission starts at most one active probe. |
| error | E2 — Connection actions | ✅ covered | A failed probe or profile save restores Connect for a nonblank URL. Cancellation returns to the idle form without a failure message. |
| long-text | E2 — Connection actions | ✅ covered | Primary and secondary actions stack when width or font scale would otherwise clip an action label. |
| loading | E3 — Confirmation and redirect cards | ✅ covered | A public HTTP URL waits for confirmation before the first probe. Post-probe warnings wait for confirmation before save. An eligible redirect waits for Use redirected URL before probing the target. |
| error | E3 — Confirmation and redirect cards | ✅ covered | A blocked redirect or incompatible parsed version displays its inline error with no Continue anyway action. A change to the raw URL clears stale decisions. |
| overflow | E3 — Confirmation and redirect cards | ✅ covered | Feedback cards remain in the scroll flow and expose their full copy and actions after rotation. |
| long-text | E3 — Confirmation and redirect cards | ✅ covered | Display a full wrapped destination URL. When two compatibility reasons apply, read both before the single Continue anyway action. |
| loading | E4 — Offline session gate | ✅ covered | Initial persistence reads show the Loading view before any destination. A previously configured server can open Login or Files while offline. |
| error | E4 — Offline session gate | ✅ covered | Profile recovery routes to Setup. Credential recovery routes to Login with the saved URL. An active-session 401 retains the server and presents the expiry notice once. |
| overflow | E4 — Offline session gate | ✅ covered | Navigation places one current destination inside safe drawing bounds. Setup edit pushes above Login and system Back returns to it without saving pending work. |
| long-text | E4 — Offline session gate | ✅ covered | Destination titles and route-specific messages wrap inside the destination column without clipping or adding navigation chrome. |
| loading | E5 — Login placeholder | ✅ covered | Login renders from the restored profile immediately after the gate and keeps Change server available without waiting on a health request. |
| error | E5 — Login placeholder | ✅ covered | Login can show the one-shot expiry notice and still exposes the saved URL and Change server action. |
| overflow | E5 — Login placeholder | ✅ covered | Login adapts to the scrollable column at large font scale and hides the version row when no verified version exists. |
| long-text | E5 — Login placeholder | ✅ covered | Long saved URLs and version values wrap without losing their text. |
| overflow | E6 — Files placeholder | ✅ covered | The Files heading and status stay reachable within the safe drawing area at large font scale. |
| long-text | E6 — Files placeholder | ✅ covered | The placeholder status wraps to fit the available width. |
| empty | E7 — Launcher icon | Dismissed | The packaged launcher resource has no empty content state. |
| loading | E7 — Launcher icon | Dismissed | The launcher uses a local vector resource with no asynchronous app load. |
| error | E7 — Launcher icon | Dismissed | Android resource linking checks the manifest references. There is no app-level fallback UI for launcher rendering. |
| populated | E7 — Launcher icon | ✅ covered | The app presents the Teldrive mark through its adaptive icon on supported launchers, including theming with the monochrome layer where available. |

## Registry Safety

| Registry | Blocks Used | Safety Gate |
|---|---|---|
| None | None | Native Compose Material 3 and in-repo Android resources |

## Checker Sign-Off

- [x] Copywriting
- [x] Visual hierarchy
- [x] Color
- [x] Typography
- [x] Spacing
- [x] Registry safety
- [x] Inventory provenance

**Approval** · All seven dimensions passed on 2026-12-06. The independent checker reviewed the contract excerpts. Its accessibility notes are reflected in the reading order, single probe announcement, and explicit URL direction.
