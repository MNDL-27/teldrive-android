# Phase 2: Storage, Session Gate & Server Setup - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-12-06
**Phase:** 02-storage-session-gate-server-setup
**Areas discussed:** URL normalization & path rules, Cleartext HTTP & version policy, Setup screen UX & launch gate, Redirects, 401 & keystore recovery, CredentialStore & AuthInterceptor contract, ProfileStore schema & missing-profile guard, Setup proxy redirect scope & probe ergonomics

---

## Area 1: URL normalization & path rules

### Q1 — Scheme inference when no scheme is provided
- **Question:** How should scheme inference work when entering a server host without `http://` or `https://`?
- **User's choice:** `(Recommended) Auto-infer http:// for local/LAN/Tailscale hosts, https:// for public domains — RFC1918/Tailscale IPs, localhost, single-label names, and .local/.lan default to http://; public domains default to https://; explicit scheme always wins`
- **Notes:** Alternatives discussed covered requiring explicit scheme everywhere or defaulting all omitted schemes to `https://`.

### Q2 — `/api` suffix stripping & reverse-proxy subpaths
- **Question:** How should `/api` suffixes and reverse-proxy subpaths be handled?
- **User's choice:** `(Recommended) Normalize server base & derive /api/ cleanly — Strip pasted trailing /api/ so https://host and https://host/api both store as https://host and target https://host/api/; keep custom subpaths like https://host/teldrive → https://host/teldrive/api/`

### Q3 — Whitespace, default ports, embedded credentials & query/fragment parts
- **Question:** How should whitespace, default ports, embedded credentials, and query/fragment parts be handled?
- **User's choice:** `(Recommended) Trim whitespace, normalize trailing slashes & default ports (:80/:443), and reject query/fragment/userinfo/non-HTTP schemes with an inline hint — Matches DefaultAppContainer.createRetrofit guards and prevents user:pass@ URL leakage`

### Q4 — Tailscale MagicDNS (`*.ts.net`) & IPv6 literals
| Option | Selected |
|--------|----------|
| (Recommended) Default `*.ts.net` to `https://` (matches Tailscale Serve TLS), and default Tailscale `100.64.0.0/10` plus local IPv6 (`::1`, `fe80::`, `fc00::/7`) to `http://` with bare IPv6 auto-bracketed — explicit scheme still wins | ✓ |
| Default `*.ts.net` to `http://` (matching `100.64.0.0/10` Tailscale IPs) alongside local IPv6 — users on Tailscale Serve TLS type `https://` | |
| Default `*.ts.net` to `https://`, default local IPv6 to `http://`, and require standard `[::1]:8080` brackets rather than auto-bracketing bare IPv6 | |

**User's choice:** Recommended option (auto-bracket bare IPv6; `*.ts.net` → `https://`; local IPv6 & `100.64.0.0/10` → `http://`).

### Q5 — Homelab TLDs & deep `/api/...` paths (user requested More questions)
| Option | Selected |
|--------|----------|
| (Recommended) Also include `.home.arpa` and `.internal` in local `http://` inference, and strip only trailing `/api` (leave deeper paths like `/teldrive` untouched; show inline hint if user pastes `/api/...`) | ✓ |
| Keep strict Q1 list (`.local`/`.lan` only) and auto-strip any `/api/...` suffix (e.g. `/api/health/live` → base) | |
| Wait — I have a specific URL normalization question or rule I want to specify (pick Other to describe) | |

**User's choice:** Recommended option (include `.home.arpa` & `.internal`, strip only trailing `/api`, hint on deeper `/api/...`).

### Q6 — Explicit `:80`/`:443` inference, casing & stored canonical format
| Option | Selected |
|--------|----------|
| (Recommended) Let explicit `:80` infer `http://` and `:443` infer `https://` when no scheme is typed; lowercase scheme+host, preserve subpath case, and store without trailing slash (e.g. `https://host` or `https://host/teldrive`) | ✓ |
| Ignore port for scheme inference (strictly follow host rules even for `:80`/`:443`); lowercase scheme+host and store without trailing slash | |
| Let `:80`/`:443` infer scheme, lowercase scheme+host+subpath, and store with trailing slash (`https://host/`) | |

**User's choice:** Recommended option. User confirmed moving to Area 2 after Area 1 recap (`"yeah we are ready to move on now"`).

---

## Area 2: Cleartext HTTP & version policy

### Q1 — Cleartext `http://` gating
| Option | Selected |
|--------|----------|
| (Recommended) Allow `http://` silently for local/LAN/Tailscale IPs and homelab hosts; require an explicit confirmation warning for public/remote `http://` hosts and persist consent per saved server | ✓ |
| Show an explicit cleartext warning for ALL `http://` URLs (including LAN and Tailscale IPs) before probing or saving | |
| Allow `http://` for local/LAN/Tailscale IPs and homelab hosts, and hard-block `http://` for public/remote hosts completely | |

**User's choice:** Recommended option.

### Q2 — Runtime cleartext enforcement
| Option | Selected |
|--------|----------|
| (Recommended) Permit cleartext at the OS `network_security_config` layer for dynamic LAN/Tailscale IPs, and enforce cleartext consent in `DynamicBaseUrlInterceptor` (reject non-local `http://` unless saved profile matches confirmed `allowCleartext`) | ✓ |
| Permit cleartext in OS `network_security_config` and check cleartext consent on `ServerSetupScreen` only (runtime requests trust stored `ServerProfile` without re-checking) | |
| Block all cleartext except localhost in OS `network_security_config` and warn users to enable HTTPS even on LAN IPs | |

**User's choice:** Recommended option.

### Q3 — Server version checks against `GET /health/live` (`>= 2.0.14`)
| Option | Selected |
|--------|----------|
| (Recommended) Parse `major.minor.patch` (handling optional `v` prefix and suffixes): block saving versions `< 2.0.14` as incompatible, and let unparseable or `dev` builds pass with an explicit warning banner | ✓ |
| Strict semver `>= 2.0.14` only — reject both versions `< 2.0.14` and unparseable/dev version strings | |
| Warn-only for older versions — show an incompatibility warning on `< 2.0.14` or dev builds, but still allow saving after confirmation | |

**User's choice:** Recommended option.

### Q4 — `HealthStatus.status == degraded` & probe failures
| Option | Selected |
|--------|----------|
| (Recommended) Accept `status: ok` cleanly; show a warning banner on `status: degraded` while letting the user save/continue; block saving on non-2xx, malformed JSON, or network error with a retryable message | ✓ |
| Require `status: ok` strictly — block saving if `GET /health/live` reports `status: degraded` | |
| Ignore `HealthStatus.status` completely as long as HTTP 200 JSON parses and version passes | |

**User's choice:** Recommended option.

### Q5 — When `/health/live` version probe runs vs offline cold launch (More questions)
| Option | Selected |
|--------|----------|
| (Recommended) Probe `/health/live` only during setup/server-edit (and store `lastVerifiedVersion` on `ServerProfile`); cold launch derives `SessionState` offline from `ProfileStore` + `CredentialStore` without blocking on network | ✓ |
| Re-probe `/health/live` on every cold launch before entering Login/Files (block/warn if offline or server downgraded below `2.0.14`) | |
| Derive cold launch offline, and also run a non-blocking background `/health/live` refresh once authenticated (update banner if server `< 2.0.14`) | |

**User's choice:** Recommended option.

### Q6 — Self-signed / untrusted TLS certificate failures
| Option | Selected |
|--------|----------|
| (Recommended) Reject untrusted/self-signed TLS certificates cleanly with a dedicated certificate error hint (and note `http://` / proxy options where applicable; custom CA/TOFU stays deferred to `v0.5.0`) | ✓ |
| Show only a generic network connection error on TLS failures without distinguishing certificate errors from offline/DNS errors | |
| Allow a debug-only or one-tap untrusted certificate bypass during Phase 2 instead of deferring TOFU/custom CAs to `v0.5.0` | |

**User's choice:** Recommended option. User confirmed moving to Area 3 after Area 2 recap (`"yes move on now"`).

---

## Area 3: Setup screen UX & launch gate

### Q1 — Cold-launch `SessionState` gate & Nav3 routing
| Option | Selected |
|--------|----------|
| (Recommended) Hold a neutral `Loading` gate (no Setup-screen flash) until `SessionManager` emits from DataStore, then set Nav3 root to `Setup` (`ServerSetupScreen`), `Login` placeholder (showing saved URL + Change server action), or `Files` placeholder | ✓ |
| Start Nav3 on `Setup` immediately while `SessionManager` loads asynchronously, replacing the root once DataStore emits | |
| Hold `Loading` gate until DataStore emits, and keep `Setup` underneath on the back stack when transitioning to `Login` or `Files` | |

**User's choice:** Recommended option.

### Q2 — Phase 1 UI polish carryovers (`WINDOWS.md` rows 5–8)
| Option | Selected |
|--------|----------|
| (Recommended) Fold all 4 Phase 1 UI polish fixes into Phase 2 (scrollable setup layout with `imePadding`, adaptive launcher icon XML + harmonized palette, `values-night` launch background, and replace `"Target: Teldrive v2.0.14+"` with concise setup helper text) | ✓ |
| Make `ServerSetupScreen` scrollable + remove placeholder footer in Phase 2, and defer adaptive icon & `values-night` launch background to a separate polish task | |
| Keep the existing Phase 1 layout and footer string mostly untouched, only wiring the TextField and Connect button | |

**User's choice:** Recommended option.

### Q3 — Live URL preview, inline errors & confirmation warnings
| Option | Selected |
|--------|----------|
| (Recommended) Single URL field (`KeyboardType.Uri`, `ImeAction.Done` submits) showing a live normalized URL preview caption below when input is modified/inferred, inline error text, spinner inside Connect button, and an inline warning card + `Continue anyway` action for public `http://`, degraded health, or dev-version confirmations | ✓ |
| Show a modal `AlertDialog` whenever public `http://`, degraded health, or dev-version needs confirmation, keeping the form screen without a live URL preview caption | |
| Validate only on Connect button press without a live preview caption, displaying errors and warnings via Snackbar | |

**User's choice:** Recommended option.

### Q4 — Submission, editing existing server (`Change server`) & back navigation
| Option | Selected |
|--------|----------|
| (Recommended) Lock Connect while probing (or cancel in-flight probe if user edits input), save `ServerProfile` immediately once `/health/live` + any warnings pass, pre-fill the current canonical URL when opened via `Change server` (keeping `Login` below so system Back cancels the edit cleanly, while first-time setup resets root to `Login`) | ✓ |
| Require a separate two-step `"Test connection"` then `"Save server"` flow on `ServerSetupScreen` before navigating to `Login` | |
| Clear the input field whenever returning to `Setup` via `Change server` and always reset the back stack without allowing Back to cancel editing | |

**User's choice:** Recommended option.

### Q5 — Two-step warning ordering & submit enablement (More questions)
| Option | Selected |
|--------|----------|
| (Recommended) Check public `http://` consent BEFORE sending the `/health/live` probe (no unconfirmed cleartext packet hits the network), then check version/degraded warnings after `/health/live` responds; keep Connect enabled only for non-blank input (`ImeAction.Done` on blank triggers inline error) | ✓ |
| Probe `/health/live` first over `http://` and combine cleartext + degraded/dev warnings into a single confirmation step before saving | |
| Disable both Connect and `ImeAction.Done` while input is blank, and require re-tapping Connect after acknowledging any warning card instead of continuing directly from `Continue anyway` | |

**User's choice:** Recommended option.

### Q6 — Rotation state preservation & Login placeholder content
| Option | Selected |
|--------|----------|
| (Recommended) Keep `ServerSetupViewModel` state across rotation (clearing active probe/warnings whenever raw text changes), and have `Login` placeholder display the configured server URL, `lastVerifiedVersion` (if present), and a `"Change server"` button (no fake login inputs yet) | ✓ |
| Reset `ServerSetupScreen` to empty/default on rotation, and render a non-functional mock Login form on the Phase 2 `Login` placeholder | |
| Auto-navigate directly back to `Setup` on `Login` placeholder whenever `/health/live` fails instead of keeping a `"Change server"` button on `Login` | |

**User's choice:** Recommended option. User confirmed moving to Area 4 (`"next"`).

---

## Area 4: Redirects, 401 & keystore recovery

### Q1 — `3xx` redirects at runtime vs during `ServerSetupScreen` probing
| Option | Selected |
|--------|----------|
| (Recommended) Fail all `3xx` redirects at runtime in OkHttp (never forward credentials across redirects); during `ServerSetupScreen` `/health/live`, inspect `3xx` `Location` cleanly — block `HTTPS→HTTP` downgrades and prompt the user to switch if a valid same-host HTTPS redirect target exists | ✓ |
| Allow automatic same-origin (exact scheme + host + port) redirects everywhere up to a small hop limit while rejecting cross-origin and `HTTPS→HTTP` redirects | |
| Treat any `3xx` response as an opaque network error everywhere without inspecting `Location` or offering a redirect target hint during setup | |

**User's choice:** Recommended option (later refined in Deep-Dive Area C to also allow `http→https` and same-registrable-domain HTTPS redirect suggestions).

### Q2 — HTTP `401` handling & concurrent/stale request guard
| Option | Selected |
|--------|----------|
| (Recommended) On HTTP `401` for an authenticated request whose sent credential matches the current stored one, clear `CredentialStore` atomically (keep `ServerProfile`) and show a one-shot `"Session expired"` banner on `Login`; ignore `401`s on unauthenticated or superseded requests | ✓ |
| Clear `CredentialStore` on every HTTP `401` without comparing sent vs current token or showing a `"Session expired"` banner on `Login` | |
| Clear both `CredentialStore` and `ServerProfile` on HTTP `401` so the user re-runs `ServerSetupScreen` | |

**User's choice:** Recommended option.

### Q3 — Stored credentials when updating `ServerProfile`
| Option | Selected |
|--------|----------|
| (Recommended) Whenever the canonical `ServerProfile` `baseUrl` changes, clear `CredentialStore` immediately before activating the new profile so old tokens never leak to a new server; if `baseUrl` is unchanged, preserve saved credentials | ✓ |
| Always clear `CredentialStore` on every `ServerSetupScreen` save, even when re-verifying the same canonical URL | |
| Keep existing saved credentials across server URL changes and rely on the new server returning `401` | |

**User's choice:** Recommended option.

### Q4 — Tink AEAD Keystore / Auto-Backup corruption recovery
| Option | Selected |
|--------|----------|
| (Recommended) Exclude Tink keyset + encrypted DataStore files from Android backup rules, and recover from Tink `GeneralSecurityException` or DataStore `CorruptionException` in `CredentialStore` by wiping/re-initializing credentials and falling back to `NeedsAuth` (keep `ServerProfile` intact) | ✓ |
| Wipe both `CredentialStore` and `ProfileStore` on any Tink/Keystore error so the user restarts from `ServerSetupScreen` | |
| Propagate Tink `GeneralSecurityException` / DataStore `CorruptionException` uncaught without automatic recovery | |

**User's choice:** Recommended option.

---

## Deep-Dive Area A: CredentialStore & AuthInterceptor contract

*(Selected by user when choosing "Explore more gray areas".)*

### Q1 — `CredentialStore` schema
| Option | Selected |
|--------|----------|
| (Recommended) Model `Credential` as a tagged payload supporting Bearer `TokenPair` (`accessToken`, `refreshToken`, `expiresAtEpochMs`) and API Key (`X-Api-Key`) — no browser `CookieJar` needed on mobile | ✓ |
| Store only a single opaque secret string in Phase 2 and expand `CredentialStore` in Phase 3 when `refreshToken`/`expiresIn` are added | |
| Support Bearer `TokenPair`, API Key, AND `CookieAuth` session cookies inside `CredentialStore` | |

**User's choice:** Recommended option.

### Q2 — `AuthInterceptor` injection & route exclusions
| Option | Selected |
|--------|----------|
| (Recommended) Attach `Authorization: Bearer` or `X-Api-Key` only for active server API calls when neither header is already set by the caller, skipping unauthenticated setup/auth/public paths (`/health/live`, `/v1/auth/telegram/*`, `/v1/auth/refresh`, `/v1/public/*`) | ✓ |
| Attach stored credentials unconditionally to every OkHttp request unless explicitly omitted by a custom Retrofit tag header | |
| Let callers manually pass auth headers everywhere instead of centralizing injection in `AuthInterceptor` | |

**User's choice:** Recommended option.

---

## Deep-Dive Area B: ProfileStore schema & missing-profile guard

### Q1 — Persisted `ServerProfile` fields & `ProfileStore` corruption handling
| Option | Selected |
|--------|----------|
| (Recommended) Persist `ServerProfile` (`profileId = "default"`, `baseUrl`, `allowCleartext`, `lastVerifiedVersion`, `updatedAtEpochMs`) in `ProfileStore` DataStore, with `ReplaceFileCorruptionHandler` resetting corrupt data to empty (`NeedsServerSetup`) and clearing stale credentials | ✓ |
| Persist only `baseUrl` + `allowCleartext` without `lastVerifiedVersion`/timestamps, letting DataStore `CorruptionException` fail loudly | |
| Encrypt `ServerProfile` together inside Tink `CredentialStore` instead of using a separate non-secret `ProfileStore` DataStore | |

**User's choice:** Recommended option.

### Q2 — `DynamicBaseUrlInterceptor` fail-fast guard & candidate setup probes
| Option | Selected |
|--------|----------|
| (Recommended) Have `DynamicBaseUrlInterceptor` fail fast with a clear `IOException` whenever no `ServerProfile` is configured (never letting `placeholder.invalid` reach DNS) and splice any reverse-proxy subpath ahead of `/api/`; run `ServerSetupScreen` probes via an unauthenticated candidate Retrofit instance without `DynamicBaseUrlInterceptor` or `AuthInterceptor` | ✓ |
| Route `ServerSetupScreen` candidate probes through `DynamicBaseUrlInterceptor` using a temporary in-memory override instead of a dedicated candidate Retrofit instance | |
| Let OkHttp throw a DNS `UnknownHostException` on `placeholder.invalid` if an API call accidentally fires before `ServerProfile` is saved | |

**User's choice:** Recommended option.

---

## Deep-Dive Area C: Setup proxy redirect scope & probe ergonomics

### Q1 — `3xx` `Location` scope on `ServerSetupScreen`
| Option | Selected |
|--------|----------|
| (Recommended) During `ServerSetupScreen` `/health/live`, allow suggesting any valid `http→https` or same-registrable-domain HTTPS redirect `Location` (never auto-following; user confirms `"Use redirected URL"`), while still blocking `HTTPS→HTTP` downgrades and external SSO/cross-site redirects | ✓ |
| Prompt only for exact same-host redirects (same host, different port/path or `http→https`); reject subdomain switches like `example.com → drive.example.com` | |
| Suggest any valid HTTPS `Location` target regardless of host (even different domains), requiring explicit user tap before probing it | |

**User's choice:** Recommended option.

### Q2 — Setup probe timeout, cancellation & failure diagnostics
| Option | Selected |
|--------|----------|
| (Recommended) Derive the setup probe `OkHttpClient` from `baseOkHttpClient` with a snappier `10s` call/connect timeout, support cancelling an active probe cleanly (both Cancel tap and URL edit), and show tailored error messages for DNS, refused port, timeout, TLS/certificate, 404 subpath hint, and malformed response | ✓ |
| Reuse `baseOkHttpClient`'s full `15s` connect / `30s` read timeouts with no Cancel button until the request finishes or times out | |
| Use a `10s` timeout with generic `"Could not connect"` error text for all network/TLS/HTTP failures except version mismatch | |

**User's choice:** Recommended option. After an additional confirmation pass, user confirmed no further gray areas (`"nothing else comes in mind tbh"`).

---

## Claude's Discretion

- Exact `ServerSetupScreen` helper wording, spacing, iconography, and Material 3 token mappings within `TeldriveTheme`.
- DataStore serialization format (`datastore-preferences` vs JSON-backed `DataStore<T>`) satisfying locked `ProfileStore` (`D-10`) and `CredentialStore` (`D-11`) schemas.
- Internal package/file organization under `core/storage/`, `core/network/`, and `feature/setup/`, plus unit/Robolectric/instrumentation test class boundaries.

## Deferred Ideas

- Multi-profile switcher UI and multiple saved profiles (`v0.5.0`)
- Automatic LAN vs remote endpoint failover (`v0.5.0`)
- TOFU certificate pinning and custom user CA import (`v0.5.0`)
- Custom reverse-proxy headers (`v0.5.0`)
- Real Telegram phone/OTP/2FA/QR/API-key login flows and token refresh authenticator (`Phase 3`)
- Full file browser screen implementation (`Phase 4`)
