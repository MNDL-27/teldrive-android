---
phase: "01"
slug: "toolchain-openapi-contract-ci"
status: verified
# threats_open = count of OPEN threats at or above workflow.security_block_on severity (the blocking gate)
threats_open: 0
asvs_level: 1
created: "2026-12-04"
verified_at: "2026-12-04"
---

# Phase 01 — Security

> Per-phase security contract: threat register, accepted risks, and audit trail.

> **Verification mode:** ASVS L1 (grep-depth), per `workflow.security_asvs_level: 1`. The register
> was authored at plan time (all six plans carry a `<threat_model>` block), so this run verified the
> *presence* of each planned mitigation in the delivered tree rather than scanning for new threats.
> `workflow.security_block_on: high` — no threat at or above `high` remains open.

---

## Trust Boundaries

| Boundary | Description | Data Crossing |
|----------|-------------|---------------|
| Gradle distribution download -> build host/CI runner | Wrapper JAR and `-bin.zip` execute arbitrary build logic on CI and developer hosts | Build logic executed with runner privileges |
| Remote Maven / Gradle Plugin registries -> dependency graph | Transitive dependencies enter the APK runtime classpath and the compiler plugins | Third-party bytecode on the runtime and compile classpaths |
| External upstream repo (`tgdrive/teldrive`) -> vendored `api/teldrive.openapi.yaml` | The upstream OpenAPI contract shapes every generated Retrofit API and DTO | Contract bytes that become compiled client code |
| Vendored upstream contract -> Gradle generation | The known validator exception requires the exact spec bytes and the pinned source provenance | Digest + provenance tuple enforced before generation |
| OpenAPI generated code -> App HTTP stack | Generated `ApiClient.kt` / `auth/**` would bypass the `DefaultAppContainer` cookie and logging controls if compiled | Generated client bypassing the app's own HTTP policy |
| `OkHttpClient` -> debug logging output (`Logcat`) | Authentication tokens and session cookies pass through outgoing and incoming HTTP headers | Credential-bearing headers into device logs |
| Future authenticated requests -> redirected destinations | Automatic redirects could forward an API key to a different origin or a cleartext endpoint | Credential material crossing an origin boundary |
| `MainActivity.kt`, `core/ui/`, `feature/`, `navigation/` -> `data/remote/generated/` | UI and navigation code could couple directly to unstable wire DTOs or bypass the mappers | Wire DTO types escaping the `data/` boundary |
| Android OS backup / ADB -> App private storage | `allowBackup="true"` or deprecated `EncryptedSharedPreferences` risks key/token leakage | App-private storage reachable by backup or ADB |
| Build output APK/AAB -> F-Droid / Obtainium users | Play telemetry or `dependenciesInfo` signing blocks break the FOSS and reproducible-build guarantees | Distributed artifact contents |
| Pull request commit -> GitHub Actions runner | The workflow builds the checked PR head with read-only repository permissions | Untrusted PR code executed by the runner |
| GitHub Actions and repository | PR CI uses a read-only token and checks the wrapper pair before executing Gradle | Runner token scope and build-input integrity |
| CI artifacts and device | The installed APK comes from the successful run bound to the open PR head | Published artifact handed to a device |
| Test transport and debug logs | Mock responses exercise generated deserialization and cookie handling; synthetic header values exercise redaction | Synthetic credential-shaped values in test output |
| Navigation state (`AppRoute`) -> Activity recreation / process death | Unvalidated route state could lose position or leak typed objects | Route keys serialized across process boundaries |
| `TeldriveApp` initialization -> Android main thread / file descriptors | Accidental disk I/O or unclosed HTTP/stream resources degrade stability | Resource handles on the main thread |
| Developer / contributor docs (`README.md`) -> build & security usage | A stale LAN IP or deprecated storage documentation misleads contributors | Operational guidance that names endpoints and storage APIs |

---

## Threat Register

| Threat ID | Category | Component | Severity | Disposition | Mitigation | Status |
|-----------|----------|-----------|----------|-------------|------------|--------|
| T-01-01 | Tampering | `gradle/wrapper/gradle-wrapper.jar` & `gradle-wrapper.properties` | high | mitigate | 9.9.1 distribution pinned with `distributionSha256Sum=d8a18a7a…` (`gradle-wrapper.properties:3-4`); JAR SHA-256 `621008af…`; CI verifies the distribution URL, the ZIP digest and the JAR digest (`.github/workflows/ci.yml:67,81,92-93`) | closed |
| T-01-02 | Tampering | `settings.gradle.kts` repository configuration | high | mitigate | `RepositoriesMode.FAIL_ON_PROJECT_REPOS` (`settings.gradle.kts:10`); `google()` + `mavenCentral()` for dependencies, `gradlePluginPortal()` confined to `pluginManagement` (`:3-5,12-13`); zero JitPack / `mavenLocal` / snapshot repositories in any tracked Gradle file | closed |
| T-01-SC (01-01) | Tampering | `gradle/libs.versions.toml` supply-chain pins | medium | mitigate | 19 pins / 30 library aliases / 5 plugin aliases, every coordinate live-verified HTTP 200 against Google Maven, Maven Central and the Plugin Portal; zero `[ASSUMED]`/`[SUS]`/`[SLOP]` markers in the file | closed |
| T-01-03 | Tampering | `api/teldrive.openapi.yaml` & `api/TELDRIVE_VERSION` | high | mitigate | Spec byte-identical to upstream commit `a7c3e59f…` (232,736 bytes, SHA-256 `bdfcb3c…`); `api/TELDRIVE_VERSION` carries exactly four provenance fields; `:app:verifyTeldriveOpenApi` re-asserts the digest and all four values (`app/build.gradle.kts:143,160,170-182`) and `:app:openApiGenerate` depends on it (`:192`) | closed |
| T-01-04 | Information Disclosure | `README.md` | low | mitigate | No occurrence of `172.19.0.10`, `v1.8.3`, `EncryptedSharedPreferences` or `com.tgdrive.app`; only `io.github.mndl27.teldrive` and the v2.0.14+ contract remain | closed |
| T-01-SC (01-02) | Tampering | Upstream OpenAPI YAML supply chain | medium | mitigate | `SOURCE_URL` is an immutable 40-hex commit path (`api/TELDRIVE_VERSION:10`) with a 64-hex `SHA256` (`:11`) | closed |
| T-01-05 | Information Disclosure | `app/build.gradle.kts` (`dependenciesInfo`, `verifyFossDependencies`) | high | mitigate | `dependenciesInfo { includeInApk = false; includeInBundle = false }` (`:61-63`); `:app:verifyFossDependencies` rejects `com.google.android.gms`, `com.google.firebase` and `com.google.android.play` across both `debugRuntimeClasspath` and `releaseRuntimeClasspath` (`:244,249,254,268-269`) | closed |
| T-01-06 | Information Disclosure | `AndroidManifest.xml` & `TokenStore.kt` removal | high | mitigate | `android:allowBackup="false"` (`app/src/main/AndroidManifest.xml:10`); no `TokenStore.kt` tracked or present; `androidx.security:security-crypto` absent from the catalog and the app build | closed |
| T-01-07 | Tampering | `openApiGenerate` (`openapiGeneratorIgnoreList`) | medium | mitigate | Ignore list excludes `**/infrastructure/ApiClient.kt`, `**/auth/**` and `**/api/PublicSharesApi.kt` (`app/build.gradle.kts:128-132`); `:app:verifyGeneratedOpenApiDebug` re-asserts the exclusions and the generated class outputs, and prints `OPENAPI_KOTLIN_COMPILED` (`:203-238`) | closed |
| T-01-SC (01-03) | Tampering | Gradle plugin & AndroidX dependency resolution | medium | mitigate | Plugins and libraries consumed exclusively through catalog aliases (root `build.gradle.kts:9-13`; `app/build.gradle.kts:14,275-297`) against the three pinned repositories | closed |
| T-01-08 | Information Disclosure | `DefaultAppContainer` (`baseOkHttpClient`, `HttpLoggingInterceptor`) | high | mitigate | Logging guarded by `debug = BuildConfig.DEBUG` (`DefaultAppContainer.kt:35,78`) at `Level.HEADERS` (`:81`) with all four sensitive headers redacted via `NetworkConfig.REDACTED_HEADERS` (`:82`; `NetworkConfig.kt:65`); `CookieJar.NO_COOKIES` (`:70`); exercised by `DefaultAppContainerTest` (redaction assertions `:200,213-216`, cookie assertion `:118`) | closed |
| T-01-09 | Denial of Service | `TeldriveApp.onCreate()` (`StrictMode`) | low | mitigate | `StrictMode` `ThreadPolicy.detectAll()` and `VmPolicy.detectLeakedClosableObjects()` with `penaltyLog()`, inside a `BuildConfig.DEBUG` block that closes before the container is built (`TeldriveApp.kt:28-36`) | closed |
| T-01-SC (01-04) | Tampering | `OkHttp 5.5.1`, `Retrofit 3.0.0`, `kotlinx.serialization 1.13.0` | medium | mitigate | Pinned in `gradle/libs.versions.toml:37-39` and consumed through catalog aliases | closed |
| T-01-10 | Information Disclosure | `MainActivity.kt`, `core/ui/`, `feature/`, `navigation/` | medium | mitigate | No `data.remote.generated` reference in any of those trees; `ArchitectureImportGuardTest` scans them by name and fails closed (`:24,32,36,40-42`) and asserts the absence (`:47`, marker `:113`) | closed |
| T-01-11 | Tampering | `navigation/AppRoute.kt` & `TeldriveNavHost.kt` | low | mitigate | `@Serializable sealed interface AppRoute : NavKey` (`AppRoute.kt:22-23`); `rememberNavBackStack(AppRoute.Setup)` with both the saveable-state and the ViewModelStore entry decorators (`TeldriveNavHost.kt:37,44-45`) | closed |
| T-01-SC (01-05) | Tampering | Compose BOM `2026.11.01`, Navigation 3 `1.2.2`, Lifecycle `2.10.0` | medium | mitigate | Pinned in `gradle/libs.versions.toml:31,34,35` from Google Maven | closed |
| T-01-12 | Elevation of Privilege | Actions token | high | mitigate | Workflow-level `permissions: contents: read` only (`.github/workflows/ci.yml:12-13`), no job-level override, and no write scope declared for `contents`, `packages`, `id-token`, `actions`, `deployments`, `repository-projects`, `security-events`, `checks` or `discussions`; the workflow only uses `checkout`, `setup-java`, `setup-android` and two artifact uploads (`:110,120`); the wrapper pair is digest-checked before Gradle runs (`:51,81,92-93`) | closed |
| T-01-13 | Information Disclosure | JVM networking tests and APK handoff | medium | mitigate | Synthetic credentials only (`DefaultAppContainerTest.kt:254-255,289-290`) with assertions that the secret never reaches the log (`:217-220`); CI publishes the named artifacts `app-debug-apk` (`:112`) and `build-reports` (`:122`), both verified by download against the exact PR head | closed |

*Status: open · closed · open — below `high` threshold (non-blocking)*
*Severity: critical > high > medium > low — only open threats at or above `workflow.security_block_on` count toward `threats_open`*
*Disposition: mitigate (implementation required) · accept (documented risk) · transfer (third-party)*

---

## Accepted Risks Log

| Risk ID | Threat Ref | Rationale | Accepted By | Date |
|---------|------------|-----------|-------------|------|

*Accepted risks do not resurface in future audit runs.*

No accepted risks. Every register entry carries a `mitigate` disposition and its mitigation was
found present in the delivered tree, so no risk was accepted, transferred or left open.

---

## Security Audit Trail

| Audit Date | Threats Total | Closed | Open | Run By |
|------------|---------------|--------|------|--------|
| 2026-12-04 | 18 | 18 | 0 | gsd-executor (orchestrator), ASVS L1 evidence sweep |

---

## Sign-Off

- [x] All threats have a disposition (mitigate / accept / transfer)
- [x] Accepted risks documented in Accepted Risks Log
- [x] `threats_open: 0` confirmed
- [x] `status: verified` set in frontmatter

**Approval:** verified 2026-12-04 — 18/18 mitigations present, 0 open, 0 accepted.
