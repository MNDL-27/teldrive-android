---
phase: 03-authentication-flow
plan: "02"
subsystem: auth
tags: [retrofit, okhttp, kotlin-serialization, telegram-qr, mockwebserver]

requires:
  - phase: 03-01
    provides: AuthModels, Credential, TokenRefreshGateway, and the session-aware AuthInterceptor
provides:
  - Explicit API Key and Bearer JWT verification against GET /v1/me
  - Telegram QR session start, polling, rotation, and two-step password verification
  - Modern TokenRefreshGateway and active-session verification and logout
affects: [03-04 client and repository wiring, 03-05 login and session UI]

actuals:
  tasks: 2
  commits: 4

tech-stack:
  added: []
  patterns:
    - One raw Retrofit endpoint maps the HTTP 202 and 200 QR poll payloads
    - Caller-supplied credential headers bypass stored credential injection
    - The refresh gateway uses a dedicated Retrofit factory for the captured server URL

key-files:
  created:
    - app/src/main/kotlin/io/github/mndl27/teldrive/data/remote/ModernAuthManualApi.kt
    - app/src/main/kotlin/io/github/mndl27/teldrive/data/repository/ModernAuthRepository.kt
    - app/src/test/kotlin/io/github/mndl27/teldrive/data/repository/ModernAuthRepositoryTest.kt
    - .planning/phases/03-authentication-flow/03-02-SUMMARY.md

requirements-completed: [AUTH-01, AUTH-02, AUTH-03]
completed: 2026-12-11
status: complete
---

# Phase 3 Plan 02 — Modern Authentication Data Layer Summary

**Teldrive 2.0.14+ credential verification, Telegram QR and 2FA, token refresh, and session checks now use domain results from `ModernAuthRepository`.**

## Accomplishments

- **AUTH-01, D-04, D-05, D-06** — QR start and poll emit the server’s Telegram URL and subsequent rotations. Polling stops on completion, password-required, expiry, or terminal failure. Each POST carries a fresh UUID idempotency key. Polling honors two consecutive rate-limit retries with 1–10 second delays and a 5-second default. The known flow expiry bounds waits and in-flight polls.
- **AUTH-02, D-08, D-09** — `GET /v1/me` verifies the exact selected header and returns the candidate credential only on a valid HTTP 200. Input validation, unauthorized responses, redirects, certificate failures, and transport failures map to typed results.
- **AUTH-03, D-10** — `TokenRefreshGateway` exchanges the refresh token via a separate Retrofit factory for the saved origin and encoded subpath. It checks remote cleartext consent before constructing the client and returns the rotated credential, rejection, or failure to the caller.
- **D-13** — Active-session verification maps the stored user’s display name and username. Token-pair logout sends an explicit Bearer header, so revoked sessions skip the interceptor’s expiry handling. API Key and Legacy credentials skip Modern logout.
- **ARCH-01** — The generated models and raw adapter stay inside `data/`. Authentication returns credentials for the caller to save. Raw poll bodies and Retrofit error bodies are closed deterministically.

## Task Commits

1. `a77df22` — `feat(03-02): verify Modern credentials and rotate tokens`
2. `b384cf1` — `feat(03-02): implement Modern Telegram QR and 2FA`
3. `4ed568b` — `test(03-02): isolate the untrusted TLS fixture`
4. `4cc0ba4` — `style(03-02): format the TLS test setup`

## Files Created

- `data/remote/ModernAuthManualApi.kt` — Raw QR poll, explicit-header verification, and Bearer logout endpoints.
- `data/repository/ModernAuthRepository.kt` — Modern QR lifecycle, 2FA, credential verification, refresh, and session operations.
- `data/repository/ModernAuthRepositoryTest.kt` — MockWebServer coverage for wire formats, status mapping, credential-store isolation, virtual-time backoff and expiry, and in-flight cancellation.
- `03-02-SUMMARY.md` — Plan results and integration handoff.

## Verification

- Both tasks were developed test-first. The initial runs failed on the missing repository or QR entry points. Task 1 then passed 9 tests.
- The original targeted Gradle gate passed 18 Modern auth tests, 3 architecture tests, and `:app:ktfmtCheck` before verification moved to CI.
- GitHub Actions passed the full Gradle gate on `4cc0ba4`, including OpenAPI generation and compilation, ktfmt, lint, the unfiltered unit suite, debug assembly, and the FOSS dependency check. The unit report recorded 76 tests with zero failures or skips. [CI run 48659487109](https://github.com/MNDL-27/teldrive-android/actions/runs/48659487109)

## Deviations from Plan

The 2FA check rejects whitespace-only input and sends the original password for all other input. This preserves Telegram passwords with leading or trailing spaces. The full unit suite and host build gates ran in GitHub Actions under the updated build policy.

## Issues Encountered

The first full CI run exposed a runner-dependent untrusted TLS test. The updated fixture uses an explicit trust store and the mock server’s bound address while exercising a real TLS handshake. The next runs exposed formatting and a transient Compose plugin fetch error. Formatting was corrected, and retrying the pinned plugin resolved the fetch error.

## Next Phase Readiness

Plan 03-04 supplies the redirect-disabled refresh factory with its own OkHttp dispatcher and without session interceptors. Plan 03-05 consumes the repository results and saves credentials against the generation of the original server profile. Dynamically routed TLS failures use the generic certificate classification because Retrofit exposes the placeholder host. Live server and device UAT remain unverified.

---

*Phase 03 authentication flow · Completed 2026-12-11*
