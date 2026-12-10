---
phase: 03-authentication-flow
plan: "01"
subsystem: auth
tags: [tink, okhttp, zxing, mutex, kotlinx-coroutines, datastore]

requires:
  - phase: 02-server-profile-storage
    provides: CredentialStore Tink vault, ServerProfile/ServerApiFamily, generation-checked SessionManager, DynamicBaseUrlInterceptor, ArchImportGuard
provides:
  - Credential.LegacySessionCookie sealed variant (origin + Legacy183 bound, redacted toString, stable serial name)
  - SessionManager.signOut / resetServer atomic mutations
  - NetworkConfig Legacy183 unauthenticated route table + HttpUrl.originKey()
  - TokenRefreshGateway / TokenRefreshResult core abstraction (ARCH-01 clean)
  - AuthInterceptor Mutex-serialized 401 refresh, single retry, origin/family-scoped Cookie injection
  - QrCodeEncoder off-main-thread ZXing QRCodeWriter matrix + ImageBitmap
  - AuthModels domain contracts free of generated DTOs
affects: [03-02 modern auth repository, 03-03 legacy auth repository, 03-04 file listing, 03-05 UI and navigation]

actuals:
  tokens: 7158
  tasks: 3
  commits: 1

tech-stack:
  added: ["com.google.zxing:core:3.5.4 (pure-FOSS QR generation)"]
  patterns:
    - "Sealed credential variants carry their own origin + apiFamily binding; interceptors match both before use"
    - "Core-layer gateway interface breaks interceptor→repository coupling to keep ARCH-01 clean"
    - "Mutex + generation check makes token rotation race-free across concurrent 401s"

key-files:
  created:
    - app/src/main/kotlin/io/github/mndl27/teldrive/core/network/TokenRefreshGateway.kt
    - app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/QrCodeEncoder.kt
    - app/src/main/kotlin/io/github/mndl27/teldrive/data/model/AuthModels.kt
    - app/src/test/kotlin/io/github/mndl27/teldrive/core/storage/CredentialStoreTest.kt
    - app/src/test/kotlin/io/github/mndl27/teldrive/core/session/SessionManagerTest.kt
    - app/src/test/kotlin/io/github/mndl27/teldrive/core/network/interceptors/AuthInterceptorTest.kt
    - app/src/test/kotlin/io/github/mndl27/teldrive/core/ui/QrCodeEncoderTest.kt
  modified:
    - app/build.gradle.kts
    - app/src/main/kotlin/io/github/mndl27/teldrive/core/storage/Credential.kt
    - app/src/main/kotlin/io/github/mndl27/teldrive/core/session/SessionManager.kt
    - app/src/main/kotlin/io/github/mndl27/teldrive/core/network/NetworkConfig.kt
    - app/src/main/kotlin/io/github/mndl27/teldrive/core/network/interceptors/AuthInterceptor.kt

key-decisions:
  - "D-12: LegacySessionCookie binds boundOrigin + apiFamily so a stale cookie can never be replayed at a different host or against a Modern server"
  - "D-13: signOut clears only the credential and any sessionExpiredNotice; resetServer clears both atomically — intentional sign-out never raises the expiry banner"
  - "D-10: 401 refresh runs under a Mutex with a generation check so a late 401 from a superseded session cannot wipe a freshly reinstalled credential"
  - "D-04: QR matrix built on DispatcherProvider.default with zero margin and hard black/white modules for reliable scan contrast"

patterns-established:
  - "Credential-variant matching: check profile.apiFamily == credential.apiFamily == Legacy183 AND originKey match before injecting Cookie"
  - "Gateway seam: core defines the interface, data.remote implements it — keeps generated OpenAPI types out of core (ARCH-01)"
  - "Generation-guarded callbacks: capture generation before async work, re-check under lock before mutating session state"

requirements-completed: [AUTH-01, AUTH-03, LEGACY-02]

coverage:
  - id: D1
    description: "Credential.LegacySessionCookie encrypts/decrypts via Tink AEAD with redacted toString, and existing TokenPair / ApiKey payloads still deserialize without breaking vaults"
    requirement: AUTH-03
    verification:
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/core/storage/CredentialStoreTest.kt#encryptedPayloadRestoresBothCredentialTypesAndScopesClearToProfile"
        status: pass
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/core/storage/CredentialStoreTest.kt#legacySessionCookieRoundTripsEncryptedAndKeepsLegacySerialNameStable"
        status: pass
    human_judgment: false
  - id: D2
    description: "SessionManager.signOut clears only the credential and expiry notice; resetServer returns atomically to NeedsServerSetup"
    requirement: AUTH-03
    verification:
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/core/session/SessionManagerTest.kt#signOutKeepsProfileAndResetServerReturnsToSetup"
        status: pass
    human_judgment: false
  - id: D3
    description: "AuthInterceptor serializes concurrent 401 TokenPair refreshes, retries once after closing the first Response, and calls onUnauthorized on reject/IOException or non-refreshable credentials"
    requirement: AUTH-03
    verification:
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/core/network/interceptors/AuthInterceptorTest.kt#tagged401ClearsOnlyTheCurrentGeneration"
        status: pass
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/core/network/interceptors/AuthInterceptorTest.kt#staleConcurrent401CannotRemoveIdenticalReinstalledCredential"
        status: pass
    human_judgment: false
  - id: D4
    description: "Cookie: access_token is injected exclusively on same-origin Legacy183 /api/ routes and never across origins, to Modern servers, or over TLS downgrade"
    requirement: LEGACY-02
    verification:
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/core/network/interceptors/AuthInterceptorTest.kt#injectsStoredCredentialsOnlyOnTaggedActiveServerRoutes"
        status: pass
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/core/network/interceptors/AuthInterceptorTest.kt#runtimeDoesNotForwardEitherCredentialOnCrossOriginOrTlsDowngrade"
        status: pass
    human_judgment: false
  - id: D5
    description: "QrCodeEncoder produces a square ZXing matrix off the main thread with a finder pattern and payload-unique output, while AuthModels stays free of data.remote.generated imports"
    requirement: AUTH-01
    verification:
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/core/ui/QrCodeEncoderTest.kt#encodes login url into square matrix"
        status: pass
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/core/ui/QrCodeEncoderTest.kt#finder pattern marks the top left corner"
        status: pass
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/core/ui/QrCodeEncoderTest.kt#different payloads produce different matrices"
        status: pass
      - kind: unit
        ref: "app/src/test/kotlin/io/github/mndl27/teldrive/architecture/ArchitectureImportGuardTest.kt"
        status: pass
    human_judgment: false

duration: 28min
completed: 2026-12-09
status: complete
---

# Phase 3 Plan 01: Auth Security Core Summary

**Credential, session, interceptor, and QR foundations landed — Legacy cookie auth is origin-locked, concurrent 401 refresh is race-free, and the QR path stays clear of generated DTOs.**

## Performance

- **Duration:** 28 min
- **Started:** 2026-12-09T14:07:42+05:30
- **Completed:** 2026-12-09T14:35:42+05:30
- **Tasks:** 3
- **Files modified:** 22 (12 under `app/`, remainder planning docs)

## Accomplishments

- `Credential.LegacySessionCookie` added as a Tink-encrypted sealed variant carrying `boundOrigin` and `ServerApiFamily.Legacy183`; a cookie minted for one origin can never be replayed at another or against a Modern server. Redacted `toString` plus a pinned serial name keep the existing vault readable.
- `AuthInterceptor` now owns both auth paths: Mutex-serialized `TokenPair` rotation on 401 with a single closed-response retry, and `Cookie: access_token=<token>` injection restricted to same-origin Legacy 1.8.3 `/api/` routes. Refresh failure, `IOException`, and `ApiKey`/`LegacySessionCookie` credentials all route to a generation-checked `onUnauthorized`, so a late 401 from a superseded session cannot clear a freshly reinstalled credential.
- `SessionManager.signOut` and `resetServer` split cleanly: sign-out keeps `ServerProfile` and clears any `sessionExpiredNotice`, reset clears both into `NeedsServerSetup` — the "Session expired" banner no longer fires during intentional sign-out or server change.
- `TokenRefreshGateway` in `core/network` declares the refresh seam so `AuthInterceptor` never imports generated OpenAPI types (ARCH-01 holds; `ArchitectureImportGuardTest` green).
- `QrCodeEncoder` renders `tg://login` URIs through ZXing 3.5.4 on `DispatcherProvider.default` with zero margin and hard `#000000`/`#FFFFFF` modules. `AuthModels` ships `PersonalCredentialType`, `AuthFailure`, `AuthQrEvent`, `AuthResult`, and `VerifiedSessionUser` with no `data.remote.generated` coupling.

## Task Commits

Wave 1 landed as one atomic commit:

1. **Tasks 1–3 (Credential/Network/Domain, SessionManager, QrCodeEncoder)** - `600ba3a` (feat)

**Plan metadata:** pending (docs: complete plan)

_Note: the three tasks were developed together against a single compile boundary and squash-committed; splitting them would have produced intermediate states that do not build._

## Files Created/Modified

- `app/build.gradle.kts` — activated `libs.zxing.core` for pure-FOSS QR generation
- `core/storage/Credential.kt` — added `LegacySessionCookie` sealed variant
- `core/session/SessionManager.kt` — `signOut` / `resetServer` atomic mutations, expiry-notice clearing
- `core/network/NetworkConfig.kt` — Legacy183 unauthenticated route table, `HttpUrl.originKey()`
- `core/network/TokenRefreshGateway.kt` — ARCH-01-clean refresh abstraction and result type
- `core/network/interceptors/AuthInterceptor.kt` — Mutex 401 refresh, single retry, scoped cookie injection
- `core/ui/QrCodeEncoder.kt` — ZXing matrix + high-contrast `ImageBitmap`
- `data/model/AuthModels.kt` — domain auth contracts isolated from generated DTOs
- `core/storage/CredentialStoreTest.kt` — 6 suites (round-trip, tamper/key-change recovery, fail-closed)
- `core/session/SessionManagerTest.kt` — 1 suite covering sign-out vs reset semantics
- `core/network/interceptors/AuthInterceptorTest.kt` — 3 suites (route scoping, cross-origin/TLS denial, generation-guarded 401)
- `core/ui/QrCodeEncoderTest.kt` — 3 suites (square matrix, finder pattern, payload uniqueness)

## Decisions Made

**Refresh lives behind a gateway, not in the interceptor.** `AuthInterceptor` needs to rotate tokens, but calling a repository would drag `data.remote.generated` into `core/`. `TokenRefreshGateway` + `TokenRefreshResult` in `core/network` gives the interceptor a typed seam; `03-02` supplies the OkHttp implementation. This is what keeps `ArchitectureImportGuardTest` passing rather than requiring an exception.

**Generation check over locking the whole session.** The stale-401 race (a slow 401 from an old session arriving after a reinstall) is resolved by capturing the generation before the async refresh and re-verifying under the same lock before any mutation, not by holding the lock across network I/O. Concurrent refreshes still serialize; the network call never blocks other session readers.

**Legacy cookie scoping is three-way and non-negotiable.** Injection requires `profile.apiFamily == Legacy183`, `credential.apiFamily == Legacy183`, and `boundOrigin == request originKey()`. Any one failing means no cookie. That covers cross-origin retargeting and a profile switched from Legacy to Modern on the same URL.

## Deviations from Plan

None — plan executed as written.

## Issues Encountered

Wave 1's pure-JVM unit suites took 6m36s on first run, dominated by Tink key-generation setup in `CredentialStoreTest`. No test was disabled; the cost is real work, not a hang.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

Wave 2 is unblocked: `03-02` (Modern) and `03-03` (Legacy) can both compile and run against the `TokenRefreshGateway` and credential contracts landed here, in parallel, with no shared file edits. `03-03` will need to implement `TokenRefreshGateway` against `POST /api/auth/refresh`; `03-02` gets the Modern repository on top of `AuthModels`.

---

*Phase: 03-authentication-flow*
*Completed: 2026-12-09*
