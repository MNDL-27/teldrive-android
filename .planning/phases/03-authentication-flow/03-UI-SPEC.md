---
phase: "03"
slug: authentication-flow
status: approved
shadcn_initialized: false
preset: none
created: "2026-12-08"
reviewed_at: "2026-12-08"
---

# Phase 03 — UI Design Contract

> Visual and interaction contract for Phase 03: Authentication Flow (`AUTH-01`, `AUTH-02`, `AUTH-03`, `LEGACY-02`). Consumed by `gsd-ui-checker`, `gsd-planner`, `gsd-executor`, and `gsd-ui-auditor`.

`03-CONTEXT.md` D-01–D-13 govern modern (`2.0.14+`) and legacy (`1.8.3`) authentication flows, `401` session refresh/invalidation, and temporary UAT controls on `FilesPlaceholderScreen`. Visual primitives, spacing, typography, and color tokens extend the approved Phase 2 design contract (`02-UI-SPEC.md`).

---

## Design System

| Property | Value |
|---|---|
| Tool | none |
| Preset | Native Android |
| Component library | Jetpack Compose Material 3 through Compose BOM `2026.11.01` (`material3` `1.5.0`) and existing `TeldriveTheme` |
| Icon library | Existing Android vector launcher mark only. Actions use visible text labels; QR bitmap uses pure-FOSS `com.google.zxing:core:3.5.4` (`zxing-core` in `gradle/libs.versions.toml`). |
| Font | Platform sans-serif through `TeldriveTypography` |

Use edge-to-edge `ServerFlowLayout` (`Scaffold` with `WindowInsets.safeDrawing`, `imePadding()`, max width `560dp` centered horizontally, vertically scrollable) and existing `MainActivity` `adjustResize` behavior. `TeldriveTheme` follows system light/dark mode and applies Android 12+ Dynamic Color when available, falling back to `LightColorScheme` and `DarkColorScheme` (`core/ui/theme/Color.kt`).

---

## Spacing Scale

Declared values (multiples of 4dp only, aligned with `02-UI-SPEC.md`):

| Token | Value | Usage |
|---|---|---|
| xs | 4dp | Field helper/error gap, label-to-value separation inside summaries |
| sm | 8dp | Related text lines, spinner-to-label gap inside buttons, vertical gap between stacked buttons |
| md | 16dp | Card padding, QR quiet-zone frame padding, form group spacing, horizontal spacing in `FlowRow` actions |
| lg | 24dp | `ServerFlowLayout` screen gutters and top/bottom padding, section spacing before primary action group |
| xl | 32dp | Separation between header/server-summary block and sign-in content |
| 2xl | 48dp | Minimum interactive touch target height/width (`defaultMinSize(minHeight = 48.dp)`) |
| 3xl | 64dp | Major screen section break when scrolling past long notice banners |

Exceptions: `560dp` maximum column content width (`ServerFlowLayout`) to preserve single-column readability on wide/tablet screens; `240dp` maximum square QR container (`widthIn(max = 240.dp).fillMaxWidth().aspectRatio(1f)`) to keep QR finder modules comfortably scannable without dominating compact viewports; and `1dp` `outlineVariant` border to separate the `#FFFFFF` QR card from `#F8F9FF` light `surface` in light mode (`16dp` inline button spinner diameter uses the `md` scale value).

---

## Typography

4 distinct font sizes (`24sp`, `16sp`, `14sp`, `12sp`) and 2 font weights (`400`, `500`), mapped directly to `TeldriveTypography` (`Typography()`):

| Role | Theme Style | Size | Weight | Line Height | Usage |
|---|---|---|---|---|---|
| Screen title | `headlineSmall` | 24sp | 400 | 32sp | `Sign in to Teldrive` and `Files` headings (`heading()` semantics) |
| Input | `bodyLarge` | 16sp | 400 | 24sp | `Telegram cloud password`, `API key`, `Bearer token` single-line fields and resting labels |
| Body | `bodyMedium` | 14sp | 400 | 20sp | Instructions, saved server URL (LTR), version, notices, QR wait status, dialog body |
| Action & label | `labelLarge` | 14sp | 500 | 20sp | Primary/secondary buttons, tab labels, segmented options, card/section titles |
| Supporting | `bodySmall` | 12sp | 400 | 16sp | Field helper hints, inline validation/auth errors, QR scan tip, floating field labels |

All text must scale cleanly up to 200% system font scale without clipping. Tab labels, segmented options, and button labels allow multiline wrapping (`maxLines = 2` or unconstrained wrap) and action pairs use `FlowRow` so buttons stack vertically on narrow screens or large font scales. Render `Server URL`, `API key`, and `Bearer token` text and previews explicitly left-to-right (`TextDirection.Ltr` / `isolatedUrl(isRtl)`).

---

## Color

| Role | Theme Tokens | Fallback Light / Dark | Usage |
|---|---|---|---|
| Dominant (60%) | `surface` / `onSurface` | `#F8F9FF` / `#191C20` (light) · `#101418` / `#E1E2E8` (dark) | Screen background, headings, primary body instructions, field input text |
| Secondary (30%) | `surfaceVariant` / `onSurfaceVariant` | `#DDE3EA` / `#41474D` (light) · `#41474D` / `#C1C7CE` (dark) | Saved server summary card, session-expired notice card, missing-Telegram notice card, session-status notice card, supporting hints |
| Accent (10%) | `primary` / `onPrimary` | `#006494` / `#FFFFFF` (light) · `#8BCEFF` / `#003450` (dark) | Active primary CTA, active sign-in tab indicator, active progress indicator, focused field outline |
| Destructive / Error | `error` / `onError` (`errorContainer` / `onErrorContainer`) | `#BA1A1A` / `#FFFFFF` (light) · `#FFB4AB` / `#690005` (dark) | Inline validation/auth/QR errors, invalid field outline, destructive dialog confirmation CTA (`Sign out`, `Reset server`) |

Accent reserved for:
1. The active filled `Button` per step/tab (`Sign in with Telegram`, `Open in Telegram`, `Verify password`, `Generate new QR`, `Retry QR sign-in`, `Sign in with API key`, `Sign in with token`, `Verify session`).
2. The selected indicator of the **Telegram** | **Key or Token** tab switcher on `ServerApiFamily.Modern`.
3. The active `CircularProgressIndicator` during QR startup/polling/verification.
4. The focused `OutlinedTextField` outline and floating label.

High-contrast QR container rule (`D-04`): Render the ZXing QR matrix (`#000000` modules on `#FFFFFF` quiet zone) inside a dedicated `Surface` fixed to `#FFFFFF` with `16dp` internal padding and a `1dp` `outlineVariant` border (`#C1C7CE` light / `#41474D` dark) so dark mode and Dynamic Color never invert or lower contrast on QR finder patterns.

---

## Screen Layout and Behavior

### 1. `LoginScreen` (`AppRoute.Login`, replaces `LoginPlaceholderScreen`)

Single scrollable `ServerFlowLayout` column (`560dp` max width, `24dp` gutters, `imePadding()`, `safeDrawing` insets).

**Visual hierarchy & reading order (top to bottom):**
1. **Screen header:** `Sign in to Teldrive` (`headlineSmall`, `heading()` semantics).
2. **One-shot `401` session-expired banner (conditional):** Shown when `sessionExpiredNotice` is active (`D-10`). `surfaceVariant` `Card` with `announceChanges()`, displaying `Session expired — sign in again` (`bodyMedium`). Cleared when the user leaves for Setup or completes sign-in.
3. **Saved server summary card:** Compact `surfaceVariant` `Card` (`16dp` padding) showing `Server URL` (LTR wrapped), `Teldrive version` (only when `lastVerifiedVersion != null`), and secondary **`Change server`** `OutlinedButton` (`48dp` min height). On `LoginScreen`, tapping **`Change server`** pushes `AppRoute.Setup(isEdit = true)` immediately (not destructive because no credential is active and system Back returns cleanly).
4. **Method switcher (`ServerApiFamily.Modern` only, `D-01`/`D-02`):**
   - `ServerApiFamily.Modern`: Material 3 `PrimaryTabRow` with two tabs: **`Telegram`** and **`Key or Token`**.
   - `ServerApiFamily.Legacy183`: Hide the method switcher completely and render the Telegram QR section directly (`D-02`).
5. **Active sign-in area (Primary Focal Point):**

#### A. Telegram QR Flow (`Modern` Telegram tab & `Legacy183`)
- **Idle (`D-03` — no auto-connect on arrival):**
  - Section heading (`labelLarge`): `Sign in with your Telegram account`
  - Helper text (`bodyMedium`): `Tap Sign in with Telegram to generate a QR code and login link for this server.`
  - Primary focal action: Filled `Button` **`Sign in with Telegram`** (`48dp` min height).
- **Connecting:**
  - Disabled filled `Button` with inline `16dp` `CircularProgressIndicator` (`clearAndSetSemantics {}`) + `Starting Telegram sign-in…` (`announceChanges()`).
  - Adjacent/wrapped `TextButton` **`Cancel sign-in`** (`48dp` min height) inside a `FlowRow(16dp, 8dp)`.
- **QrReady (`D-04`):**
  - **Primary visual focal point:** Centered white `#FFFFFF` QR `Surface` (`widthIn(max = 240.dp)`, `aspectRatio(1f)`, `1dp` `outlineVariant` border, `16dp` quiet-zone padding) holding the ZXing QR `Image` (`contentDescription = "Telegram sign-in QR code"`).
  - Status row (`announceChanges()`): `16dp` `CircularProgressIndicator` + `Waiting for Telegram approval…` (or `Confirm sign-in in Telegram…` when legacy `1.8.3` reports scanning).
  - Supporting tip (`bodySmall`, `onSurfaceVariant`): `In Telegram, open Settings › Devices › Link Desktop Device to scan from another device, or tap Open in Telegram below.`
  - Action `FlowRow(16dp, 8dp)`:
    - Primary CTA: Filled `Button` **`Open in Telegram`** (`48dp` min height).
    - Secondary action: `TextButton` **`Cancel sign-in`** (`48dp` min height).
  - **Missing Telegram client fallback (`D-07`):** When `Open in Telegram` raises `ActivityNotFoundException`, keep the QR card and active poll/WebSocket running and reveal an inline `surfaceVariant` `Card` (`announceChanges()`) below the buttons:
    - Title (`labelLarge`): `Telegram app not found`
    - Body (`bodyMedium`): `Install Telegram on this device, scan the QR code from another device, or copy the login link.`
    - Action inside card: `OutlinedButton` **`Copy login link`** (`48dp` min height). Tapping copies the `tg://login` URI to `ClipboardManager` (marking `ClipDescription.EXTRA_IS_SENSITIVE = true` on API 33+) and updates inline status text (`bodySmall`, `announceChanges()`) to `Login link copied`.
- **Two-Step Verification (`D-05` — Modern `password_required` or Legacy `1.8.3` 2FA):**
  - Keeps session state active; replaces the QR image view with an inline form:
  - Heading (`labelLarge`, `announceChanges()`): `Two-Step Verification`
  - Helper (`bodyMedium`): `Enter your Telegram cloud password to finish signing in.`
  - **Primary focus:** Single-line `OutlinedTextField` labeled `Telegram cloud password`, `KeyboardType.Password`, `PasswordVisualTransformation` when hidden, `ImeAction.Done` submits. Trailing `TextButton` toggles visibility with visible label **`Show`** / **`Hide`** and explicit `contentDescription` (`"Show password"` / `"Hide password"`).
  - Inline error text (`bodySmall`, `error`, `announceChanges()`) directly under the field when blank/invalid/failed.
  - Action `FlowRow(16dp, 8dp)`:
    - Primary CTA: Filled `Button` **`Verify password`** (disabled with inline `16dp` spinner + `Verifying password…` while submitting).
    - Secondary action: `TextButton` **`Cancel sign-in`**.
- **Expired / Error (`D-06`, `D-11`):**
  - Stops polling / closes WebSocket cleanly without auto-regenerating a new QR.
  - Renders an inline `errorContainer` `Card` (`16dp` padding, `announceChanges()`) with problem + solution copy.
  - Action `FlowRow(16dp, 8dp)`:
    - Primary CTA: Filled `Button` **`Generate new QR`** (on QR expiration) or **`Retry QR sign-in`** (on network/WebSocket/server failure).
    - Secondary action: `TextButton` **`Cancel sign-in`** (returns cleanly to `Idle`).

#### B. Key or Token Tab (`ServerApiFamily.Modern` only, `D-08`/`D-09`)
- Section heading (`labelLarge`): `Sign in with a personal credential`
- Helper text (`bodyMedium`): `Choose API Key or Bearer JWT, paste your credential, and verify it against your server.`
- Mode selector: Material 3 `SingleChoiceSegmentedButtonRow` with two equal-weight options: **`API Key`** and **`Bearer JWT`**. Switching mode clears stale credential errors and updates the field label, helper, and button copy.
- **Primary focus:** Single-line `OutlinedTextField` (wrapped in `LayoutDirection.Ltr` with `TextDirection.Ltr`):
  - Label: `API key` (when `API Key` selected) or `Bearer token` (when `Bearer JWT` selected).
  - Helper text (`bodySmall`, `onSurfaceVariant`): `Sent in the X-Api-Key header.` or `Sent in the Authorization: Bearer header.`
  - Masked by default (`PasswordVisualTransformation`), with trailing `TextButton` **`Show`** / **`Hide`** (`contentDescription` `"Show credential"` / `"Hide credential"`).
  - `ImeAction.Done` runs verification; blank submission triggers inline validation hint (`Enter your API key.` / `Enter your Bearer token.`).
- Inline error text (`bodySmall`, `error`, `announceChanges()`) beneath the field on validation, `401`/`403`, redirect, network, or save failure.
- Primary CTA: Filled `Button` **`Sign in with API key`** or **`Sign in with token`** (`48dp` min height; enabled when input is non-blank and not verifying; shows inline `16dp` spinner + `Verifying credential…` while `GET /v1/me` is in-flight).
- Any active QR polling is cancelled before verifying or saving a Key/Token credential so two auth flows cannot race.

### 2. `FilesPlaceholderScreen` (`AppRoute.Files`, Phase 3 UAT controls per `D-13`)

Single scrollable `ServerFlowLayout` column (`560dp` max width, `24dp` gutters).

**Visual hierarchy & reading order:**
1. **Screen title (`headlineSmall`, `heading()` semantics):** `Files`
2. **Connected status & server summary card (`surfaceVariant`, `16dp` padding):**
   - Body (`bodyMedium`): `Your server is connected. File browsing will be available in a later release.`
   - Saved `Server URL` (LTR wrapped), `Teldrive version` (if available), and active auth summary (`Signed in with Telegram` / `Signed in with API key` / `Signed in with Bearer token` — never displaying raw secrets).
3. **Inline verification feedback (`announceChanges()`, shown after tapping `Verify session`):**
   - Success (`surfaceVariant` `Card` or `bodyMedium`): `Session is active.` (appending username/display name when returned by `/v1/me`).
   - Network/server failure (`errorContainer` `Card`): `Couldn’t verify your session. Check your network connection and try again.`
   - Note: A live `HTTP 401` on `Verify session` (after any single `Modern` `TokenPair` refresh attempt fails per `D-10`) triggers `SessionManager.onUnauthorized(...)`, transitioning automatically to `AppRoute.Login` with `Session expired — sign in again`.
4. **Action group (`FlowRow(16dp, 8dp)`):**
   - **Primary CTA:** Filled `Button` **`Verify session`** (`48dp` min height; disabled with inline `16dp` spinner + `Checking session…` while in-flight to prevent duplicate checks, consistent with `ServerSetupScreen` and `LoginScreen` primary actions).
   - **Destructive action:** `OutlinedButton` **`Sign out`** (`48dp` min height; `error` content color/border, opens confirmation `AlertDialog`).
   - **Secondary destructive reset:** `TextButton` **`Change server`** (`48dp` min height, opens confirmation `AlertDialog` because signing in has already completed and resetting returns to setup).

### Accessibility & Lifecycle Rules

- Keep all QR bitmap encoding and HTTP/WebSocket calls off the main thread (`DispatcherProvider.default` / `io`).
- `CircularProgressIndicator` inside buttons or status rows uses `Modifier.clearAndSetSemantics {}` so TalkBack announces the adjacent status text rather than duplicate progress nodes.
- QR `Image` provides `contentDescription = "Telegram sign-in QR code"`.
- `Show` / `Hide` text buttons on `Telegram cloud password`, `API key`, and `Bearer token` use explicit `contentDescription` (`"Show password"` / `"Hide password"` and `"Show credential"` / `"Hide credential"`).
- Rotate/configuration changes preserve selected tab, `API Key` vs `Bearer JWT` selection, active QR payload / 2FA prompt, and entered input inside `LoginViewModel` without re-starting requests.
- Temporary backgrounding to Telegram after tapping **`Open in Telegram`** keeps the Modern polling loop or Legacy `1.8.3` WebSocket open (`D-11`); leaving `LoginScreen` cancels polling and closes the socket cleanly.

---

## Copywriting Contract

Use string resources in `app/src/main/res/values/strings.xml` for all English copy (`%1$s` denotes runtime-interpolated values). Every interactive action uses a specific verb + noun label.

| Element | Copy |
|---|---|
| Primary CTA (Telegram idle) | **Sign in with Telegram** |
| Primary CTA (QR ready) | **Open in Telegram** |
| Primary CTA (2FA step) | **Verify password** |
| Primary CTA (QR expired) | **Generate new QR** |
| Primary CTA (QR error) | **Retry QR sign-in** |
| Primary CTA (API Key tab) | **Sign in with API key** |
| Primary CTA (Bearer JWT tab) | **Sign in with token** |
| Primary CTA (Files UAT) | **Verify session** |
| Secondary QR/2FA abort action | **Cancel sign-in** |
| Missing Telegram fallback action | **Copy login link** |
| Server edit action | **Change server** |
| Secret visibility toggle | **Show** / **Hide** (accessibility: `Show password` / `Hide password`, `Show credential` / `Hide credential`) |
| Login method tabs (Modern) | **Telegram** / **Key or Token** |
| Key/Token mode selector options | **API Key** / **Bearer JWT** |
| API key field label & helper | **API key** · `Sent in the X-Api-Key header.` |
| Bearer JWT field label & helper | **Bearer token** · `Sent in the Authorization: Bearer header.` |
| 2FA field label | **Telegram cloud password** |
| Empty state heading (Telegram idle) | **Sign in with your Telegram account** |
| Empty state body (Telegram idle) | Tap Sign in with Telegram to generate a QR code and login link for this server. |
| Empty state heading (Key or Token) | **Sign in with a personal credential** |
| Empty state body (Key or Token) | Choose API Key or Bearer JWT, paste your credential, and verify it against your server. |
| Files placeholder body | Your server is connected. File browsing will be available in a later release. |
| Files auth summary (Telegram) | Signed in with Telegram |
| Files auth summary (API key) | Signed in with API key |
| Files auth summary (Bearer JWT) | Signed in with Bearer token |
| Connecting status | Starting Telegram sign-in… |
| QR ready waiting status | Waiting for Telegram approval… |
| Legacy 1.8.3 scanning status | Confirm sign-in in Telegram… |
| QR ready tip | In Telegram, open Settings › Devices › Link Desktop Device to scan from another device, or tap Open in Telegram below. |
| Missing Telegram client notice | **Telegram app not found** · Install Telegram on this device, scan the QR code from another device, or copy the login link. · **Copy login link** |
| Login link copied confirmation | Login link copied |
| 2FA prompt heading & body | **Two-Step Verification** · Enter your Telegram cloud password to finish signing in. |
| 2FA verifying status | Verifying password… |
| Credential verifying status | Verifying credential… |
| Session checking status (Files) | Checking session… |
| Session active confirmation (Files) | Session is active. (or `Session is active for %1$s.` when display name/username is available) |
| Session expired notice (`401`) | Session expired — sign in again |
| Error: QR start / socket connect | Couldn’t start Telegram sign-in. Check your connection to %1$s and tap Retry QR sign-in. |
| Error: QR expired | This QR code expired before sign-in finished. Tap Generate new QR to try again. |
| Error: QR poll or WebSocket dropped | Connection lost while waiting for Telegram approval. Tap Retry QR sign-in to start a new QR session. |
| Error: Invalid 2FA password | Incorrect Telegram cloud password. Check your password and try again. |
| Error: 2FA blank on Done | Enter your Telegram cloud password. |
| Error: 2FA session expired | Your sign-in session expired before verification finished. Tap Retry QR sign-in to start over. |
| Error: API key blank on Done | Enter your API key. |
| Error: Bearer JWT blank on Done | Enter your Bearer token. |
| Error: Rejected Key/JWT (`401`/`403`) | The server rejected this credential. Check the key or token and try again. |
| Error: Redirect during verification | The server redirected this sign-in request. Tap Change server to verify your server address. |
| Error: Network / timeout / TLS during login | Couldn’t reach the server to complete sign-in. Check your connection and try again. |
| Error: TLS certificate during login | The server certificate couldn’t be verified. Tap Change server to review the HTTPS address. |
| Error: Encrypted storage failure | Couldn’t save your credential securely on this device. Try signing in again. |
| Error: Verify session failure (Files) | Couldn’t verify your session. Check your network connection and try again. |
| Destructive confirmation (`Sign out`) | **Sign out of Teldrive?** · You will need to sign in again to access this server. Your saved server URL will be kept. · Confirm: **Sign out** · Dismiss: **Keep signed in** |
| Destructive confirmation (`Change server` on Files) | **Change Teldrive server?** · Changing servers signs you out and returns you to server setup. · Confirm: **Reset server** · Dismiss: **Stay signed in** |

---

## UI Considerations

26 applicable considerations with 26 explicit acceptance criteria, 0 backstop items, and 0 unresolved items (`ui-consideration-probe.cjs`).

| Category | Element(s) | Status | Resolution / Reason |
|---|---|---|---|
| loading | E1 — Login summary, expiry banner & tabs | ✅ covered | `LoginScreen` renders immediately from the restored `ServerProfile` with **Change server** enabled and omits the Modern tab switcher on `ServerApiFamily.Legacy183` without waiting on a network call. |
| error | E1 — Login summary, expiry banner & tabs | ✅ covered | When `sessionExpiredNotice` is active from a prior `401`, `LoginScreen` renders the polite live-region `Session expired — sign in again` banner above the server summary and clears it on server change or sign-in. |
| overflow | E1 — Login summary, expiry banner & tabs | ✅ covered | `ServerFlowLayout` scrolls vertically with `imePadding()` and `safeDrawing` insets while tab labels allow multiline wrapping so headers, server summary, and tabs remain reachable at 200% font scale and landscape. |
| long-text | E1 — Login summary, expiry banner & tabs | ✅ covered | Saved `Server URL` renders left-to-right (`TextDirection.Ltr` / `isolatedUrl`) and wraps across lines without clipping; the `Teldrive version` row is omitted when `lastVerifiedVersion` is `null`. |
| empty | E2 — Telegram QR sign-in surface & QR card | ✅ covered | Idle state shows **Sign in with your Telegram account**, helper copy, and **Sign in with Telegram** without auto-starting QR HTTP polling or `/api/auth/ws` (`D-03`) and without showing an empty QR container. |
| loading | E2 — Telegram QR sign-in surface & QR card | ✅ covered | Connecting disables the primary button with an inline `16dp` spinner and `Starting Telegram sign-in…` while keeping **Cancel sign-in** active; `QrReady` displays `Waiting for Telegram approval…` (or `Confirm sign-in in Telegram…` when `1.8.3` reports scanning) and keeps polling/WebSocket open while backgrounded in Telegram (`D-11`). |
| error | E2 — Telegram QR sign-in surface & QR card | ✅ covered | QR expiry (`410`/timeout) or poll/WebSocket failure stops polling/closes the socket cleanly, renders the inline `errorContainer` card with solution copy, and shows **Generate new QR** or **Retry QR sign-in** plus **Cancel sign-in** (`D-06`, `D-11`); `ActivityNotFoundException` on **Open in Telegram** keeps the QR visible and reveals the **Telegram app not found** card with **Copy login link** (`D-07`). |
| populated | E2 — Telegram QR sign-in surface & QR card | ✅ covered | `QrReady` displays the `#000000` ZXing QR image inside a dedicated `#FFFFFF` `Surface` (`widthIn(max = 240.dp)`, `aspectRatio(1f)`, `1dp` `outlineVariant` border, `16dp` quiet-zone padding, `contentDescription = "Telegram sign-in QR code"`) alongside **Open in Telegram** and **Cancel sign-in** (`D-04`). |
| overflow | E2 — Telegram QR sign-in surface & QR card | ✅ covered | The QR `Surface` bounds to `240dp` max square width inside `ServerFlowLayout`'s vertical scroll, and `FlowRow` stacks **Open in Telegram** and **Cancel sign-in** vertically at narrow widths or 200% font scale. |
| long-text | E2 — Telegram QR sign-in surface & QR card | ✅ covered | QR status copy, scan tip, missing-Telegram fallback card, `Login link copied` confirmation, and error messages wrap inside the `560dp` max column without truncating action labels. |
| empty | E3 — Telegram 2FA inline form | ✅ covered | 2FA step opens with an empty masked `Telegram cloud password` field (with **Show**/**Hide** toggle) and **Verify password** + **Cancel sign-in** actions; submitting blank shows `Enter your Telegram cloud password.` inline without making a network request. |
| loading | E3 — Telegram 2FA inline form | ✅ covered | Submitting a password disables **Verify password** and displays an inline `16dp` spinner with `Verifying password…` while keeping **Cancel sign-in** available. |
| error | E3 — Telegram 2FA inline form | ✅ covered | An invalid cloud password displays `Incorrect Telegram cloud password. Check your password and try again.` below the field and keeps the form editable; an expired 2FA session transitions to the error card with **Retry QR sign-in** and **Cancel sign-in**. |
| partial | E3 — Telegram 2FA inline form | ✅ covered | Entered cloud password text and **Show**/**Hide** visibility state survive configuration rotation in `LoginViewModel` without restarting the session; **Cancel sign-in** clears password state and returns to Idle. |
| overflow | E3 — Telegram 2FA inline form | ✅ covered | `ServerFlowLayout` vertical scroll with `imePadding()` keeps the 2FA heading, password field, inline error, and `FlowRow` actions reachable when the soft keyboard is open at 200% font scale. |
| long-text | E3 — Telegram 2FA inline form | ✅ covered | Long cloud passwords scroll horizontally inside the single-line `OutlinedTextField` while helper and validation error messages wrap across lines. |
| empty | E4 — Key or Token verification form | ✅ covered | **Key or Token** tab starts with an empty masked credential field under the **API Key** / **Bearer JWT** segmented selector and disables **Sign in with API key** / **Sign in with token** until non-blank; keyboard Done on blank input displays `Enter your API key.` or `Enter your Bearer token.`. |
| loading | E4 — Key or Token verification form | ✅ covered | Submitting cancels any active QR polling, disables the primary CTA, and shows an inline `16dp` spinner with `Verifying credential…` while `GET /v1/me` probes the candidate credential without saving it first (`D-09`). |
| error | E4 — Key or Token verification form | ✅ covered | `401`/`403`, redirect, TLS, network, or encrypted-storage failure keeps the entered credential in the field for correction and displays the matching solution-oriented inline error underneath (`D-09`). |
| partial | E4 — Key or Token verification form | ✅ covered | Switching between **API Key** and **Bearer JWT** updates the field label, header helper (`X-Api-Key` vs `Authorization: Bearer`), and CTA label while clearing stale errors (`D-08`); mode selection and field text survive rotation. |
| overflow | E4 — Key or Token verification form | ✅ covered | Segmented selector labels allow multiline wrap and `ServerFlowLayout` scrolls with `imePadding()` so selector, field, **Show**/**Hide** toggle, error text, and primary CTA remain reachable at 200% font scale. |
| long-text | E4 — Key or Token verification form | ✅ covered | Long API keys and Bearer JWTs render left-to-right (`TextDirection.Ltr`) and scroll horizontally inside the single-line field without expanding layout width. |
| loading | E5 — Files placeholder UAT & dialogs | ✅ covered | Tapping **Verify session** disables the button and displays an inline `16dp` spinner with `Checking session…` to prevent duplicate session verification calls. |
| error | E5 — Files placeholder UAT & dialogs | ✅ covered | Network/server failures display `Couldn’t verify your session. Check your network connection and try again.` inline; a live `401` after any Modern `TokenPair` refresh attempt triggers `SessionManager.onUnauthorized` and navigates to `LoginScreen` with `Session expired — sign in again` (`D-10`, `D-13`). |
| overflow | E5 — Files placeholder UAT & dialogs | ✅ covered | **Verify session**, **Sign out**, and **Change server** sit inside a responsive `FlowRow` within `ServerFlowLayout`, and **Sign out** / **Change server** open confirmation `AlertDialog`s before clearing credentials or resetting the profile. |
| long-text | E5 — Files placeholder UAT & dialogs | ✅ covered | Saved `Server URL` (LTR wrapped), `Teldrive version`, auth method summary, and dynamic `Session is active for %1$s.` feedback wrap cleanly without clipping or exposing raw credentials. |

---

## Registry Safety

| Registry | Blocks Used | Safety Gate |
|---|---|---|
| None | None | Native Compose Material 3, in-repo Android resources, and staged FOSS `zxing-core` (`3.5.4`) |

---

## Checker Sign-Off

- [x] Dimension 1 Copywriting: PASS
- [x] Dimension 2 Visuals: PASS
- [x] Dimension 3 Color: PASS
- [x] Dimension 4 Typography: PASS
- [x] Dimension 5 Spacing: PASS
- [x] Dimension 6 Registry Safety: PASS
- [x] Dimension 7 Inventory Provenance: PASS

**Approval:** approved 2026-12-08 (7/7 dimensions PASS; 26/26 UI-consideration state checks resolved)
