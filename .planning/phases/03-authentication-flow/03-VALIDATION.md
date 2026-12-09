---
phase: "03"
slug: "authentication-flow"
status: draft
nyquist_compliant: false
wave_0_complete: false
created: "2026-12-08"
---

# Phase 03 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4 (`4.13.2`), `kotlinx-coroutines-test` (`1.11.0`), OkHttp MockWebServer 3 (`5.5.1`), `okhttp-tls` (`5.5.1`) |
| **Config file** | `app/build.gradle.kts`, `gradle/libs.versions.toml`, `.github/workflows/ci.yml` |
| **Env activation** | `source /tmp/opencode/env.sh` (remote host JDK 17 / Android SDK 37.1) |
| **Quick run command** | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.feature.auth.*" --no-daemon` |
| **Full suite command** | `./gradlew :app:openApiGenerate :ktfmtCheckScripts :app:ktfmtCheck :app:verifyGeneratedOpenApiDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:verifyFossDependencies --no-daemon` |
| **Estimated runtime** | ~21 seconds (warm Gradle daemon / host JVM test suite) |

---

## Sampling Rate

- **After every task commit:** Run the task's targeted `./gradlew :app:testDebugUnitTest --tests "..." --no-daemon` + `ArchitectureImportGuardTest` (`< 25s` warm cache)
- **After every plan wave:** Run `./gradlew :app:ktfmtCheck :app:lintDebug :app:testDebugUnitTest --no-daemon`
- **Before `/gsd-verify-work`:** Full suite must be green (`openApiGenerate`, `ktfmtCheckScripts`, `ktfmtCheck`, `verifyGeneratedOpenApiDebug`, `lintDebug`, `testDebugUnitTest`, `assembleDebug`, `verifyFossDependencies`)
- **Max feedback latency:** 90 seconds (targeted unit suite)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 03-01-01 | 01 | 1 | `AUTH-03`, `LEGACY-02` | T-03-01 / T-03-03 | Tink-encrypted `LegacySessionCookie` + `SessionManager.signOut` / `resetServer` preserving/clearing profile without false expiry banners | unit | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.core.storage.CredentialStoreTest" --tests "io.github.mndl27.teldrive.core.session.SessionManagerTest" --no-daemon` | ✅ (extend) | ⬜ pending |
| 03-01-02 | 01 | 1 | `AUTH-03`, `LEGACY-02` | T-03-01 / T-03-02 | `1.8.3` unauthenticated routes, serialized `TokenRefreshGateway` `401` refresh + retry + `response.close()`, and same-origin `Legacy183` `Cookie` isolation | unit (`MockWebServer`) | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.core.network.interceptors.AuthInterceptorTest" --no-daemon` | ✅ (extend) | ⬜ pending |
| 03-01-03 | 01 | 1 | `AUTH-01` | T-03-SC | ZXing `3.5.4` `BitMatrix` generation on `tg://login` off main thread + domain `AuthModels` (`ARCH-01`, FOSS check) | unit / arch / foss | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.core.ui.QrCodeEncoderTest" --tests "io.github.mndl27.teldrive.architecture.ArchitectureImportGuardTest" :app:verifyFossDependencies --no-daemon` | ❌ W0 | ⬜ pending |
| 03-02-01 | 02 | 2 | `AUTH-02`, `AUTH-03` | T-03-04 / T-03-05 | Explicit `X-Api-Key` / `Authorization: Bearer` `GET /v1/me` pre-save verify, no-redirect `TokenRefreshGateway`, and `TokenPair`-only logout | unit (`MockWebServer`) | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.data.repository.ModernAuthRepositoryTest" --no-daemon` | ❌ W0 | ⬜ pending |
| 03-02-02 | 02 | 2 | `AUTH-01` | T-03-06 / T-03-SC | Modern `201 -> 202 (qrUrl rotation / password_required) -> 200 TokenPair`, `verify-password`, `410`, bounded `429`, and `ARCH-01` | unit (`MockWebServer`) / arch | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.data.repository.ModernAuthRepositoryTest" --tests "io.github.mndl27.teldrive.architecture.ArchitectureImportGuardTest" --no-daemon` | ❌ W0 | ⬜ pending |
| 03-03-01 | 03 | 2 | `LEGACY-02` | T-03-07 | `1.8.3` `/api/auth/ws` (`{"authType":"qr"}` -> rotation -> 7-field `SessionCreate` -> `POST /api/auth/login` `204` + `Cookie.parseAll` `access_token`) | unit (`MockWebServer` WS + HTTP) | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.data.repository.LegacyAuthRepositoryTest" --no-daemon` | ❌ W0 | ⬜ pending |
| 03-03-02 | 03 | 2 | `LEGACY-02`, `AUTH-03` | T-03-08 / T-03-09 | Inline `1.8.3` 2FA (`PASSWORD_HASH_INVALID`), unexpected close recovery (`D-11`), `GET /api/files?page=1&limit=1` `401` check, and `/api/auth/logout` | unit (`MockWebServer` WS + HTTP) | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.data.repository.LegacyAuthRepositoryTest" --tests "io.github.mndl27.teldrive.architecture.ArchitectureImportGuardTest" --no-daemon` | ❌ W0 | ⬜ pending |
| 03-04-01 | 04 | 3 | `AUTH-03`, `LEGACY-02` | T-03-10 / T-03-11 | Acyclic `DefaultAppContainer` (`refreshOkHttpClient`, `webSocketOkHttpClient`, `AuthInterceptor` refresh wiring) and Phase 3 `strings.xml` | unit (`MockWebServer`) | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.di.DefaultAppContainerTest" --no-daemon` | ✅ (extend) | ⬜ pending |
| 03-04-02 | 04 | 3 | `AUTH-03`, `LEGACY-02` | T-03-12 | `FilesPlaceholderViewModel` `Verify session` (Modern + `1.8.3`), duplicate-tap guard, `Sign out`, and `Reset server` | unit (`MockWebServer`) | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.feature.files.FilesPlaceholderViewModelTest" --no-daemon` | ❌ W0 | ⬜ pending |
| 03-04-03 | 04 | 3 | `AUTH-03`, `LEGACY-02` | T-03-11 / T-03-12 | `FilesPlaceholderScreen` `E5` UI-SPEC layout, `FlowRow`, confirmation dialogs, formatting, and lint | format / lint / unit | `./gradlew :app:ktfmtCheck :app:lintDebug :app:testDebugUnitTest --no-daemon` | ✅ (update) | ⬜ pending |
| 03-05-01 | 05 | 4 | `AUTH-01`, `AUTH-02`, `AUTH-03`, `LEGACY-02` | T-03-15 | `LoginViewModel` dual-family state machine (`D-01`–`D-09`, `D-11`, `AUTH-02` concurrency, notice retention, `onCleared`) | unit (`MockWebServer`) | `./gradlew :app:testDebugUnitTest --tests "io.github.mndl27.teldrive.feature.auth.LoginViewModelTest" --no-daemon` | ❌ W0 | ⬜ pending |
| 03-05-02 | 05 | 4 | `AUTH-01`, `AUTH-02`, `LEGACY-02` | T-03-13 / T-03-14 | `LoginScreen` `E1`–`E4` Compose UI, `tg://` scheme validation, `EXTRA_IS_SENSITIVE` clipboard, and formatting | format / compile | `./gradlew :app:ktfmtCheck :app:compileDebugKotlin --no-daemon` | ❌ W0 | ⬜ pending |
| 03-05-03 | 05 | 4 | `AUTH-01`, `AUTH-02`, `AUTH-03`, `LEGACY-02` | T-03-15 / T-03-SC | `TeldriveNavHost` wiring, `LoginPlaceholderScreen` retirement, `TeldriveNavHostPolicyTest`, and full Phase 3 CI gate | full CI gate | `./gradlew :app:openApiGenerate :ktfmtCheckScripts :app:ktfmtCheck :app:verifyGeneratedOpenApiDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebug :app:verifyFossDependencies --no-daemon` | ✅ (extend) | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/data/repository/ModernAuthRepositoryTest.kt` — covers `AUTH-01`, `AUTH-02`
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/data/repository/LegacyAuthRepositoryTest.kt` — covers `LEGACY-02` (`MockResponse.Builder().webSocketUpgrade(...)` + `/api/auth/login` + `/api/files?page=1&limit=1`)
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/core/ui/QrCodeEncoderTest.kt` — covers ZXing `3.5.4` matrix encoding on `tg://login`
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/feature/auth/LoginViewModelTest.kt` — covers `D-01`–`D-09`, `D-11`, cancellation, rotation survival, and notice handling
- [ ] `app/src/test/kotlin/io/github/mndl27/teldrive/feature/files/FilesPlaceholderViewModelTest.kt` — covers `D-13` (`Verify session`, `Sign out`, `Reset server`)
- [ ] Extend `AuthInterceptorTest.kt`, `CredentialStoreTest.kt`, `SessionManagerTest.kt`, and `TeldriveNavHostPolicyTest.kt` for `TokenPair` serialized `401` refresh, `LegacySessionCookie` Tink encryption & origin isolation, `signOut`/`resetServer`, and `2.0.14`/`1.8.3` unauthenticated route allowlist.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Live `1.8.3` Telegram QR sign-in, backgrounding, 2FA, session check, revocation `401`, sign-out, and server reset | `LEGACY-02`, `AUTH-03`, `D-11`, `D-13` | Host has no `adb`/emulator (`AGENTS.md`); requires physical Android device + Telegram app + live Teldrive `1.8.3` | Install signed GitHub Pre-release APK, connect to `1.8.3` server, tap **Sign in with Telegram**, tap **Open in Telegram**, approve (with 2FA if enabled), verify navigation to `FilesPlaceholderScreen`, kill & relaunch offline, tap **Verify session**, revoke session on server and tap **Verify session** to confirm `Session expired — sign in again` return to `LoginScreen`, then test **Sign out** and **Change server**. |
| Live `2.0.14+` Telegram QR, API Key, Bearer JWT, and `401` refresh/re-auth | `AUTH-01`, `AUTH-02`, `AUTH-03` | Host has no `adb`/emulator (`AGENTS.md`); requires live Teldrive `2.0.14+` | Test **Telegram** QR + **Open in Telegram** and **Key or Token** (**API Key** vs **Bearer JWT**), verify process-death persistence, test **Verify session** and live `401` re-auth. |
| Missing Telegram client fallback & Android 13+ masked clipboard | `D-07`, `03-UI-SPEC.md` | `ActivityNotFoundException` + `ClipDescription.EXTRA_IS_SENSITIVE` UI requires Android OS | On a device/profile without Telegram installed, tap **Open in Telegram**, confirm QR stays visible, tap **Copy login link**, verify `Login link copied` and sensitive clipboard masking on Android 13+. |
| Light/dark QR contrast, 200% font scale, IME resize & rotation | `03-UI-SPEC.md`, `AUTH-01` | Visual Compose rendering, font scaling, soft IME, and configuration rotation require real Android window | Check dark-mode `#FFFFFF` QR card contrast, scrollability at 200% font scale and landscape, soft-keyboard clearance on 2FA/Key fields, and state preservation across rotation. |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 90s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
