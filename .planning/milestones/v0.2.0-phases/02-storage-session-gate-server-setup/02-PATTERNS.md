# Phase 2: Storage, Session Gate & Server Setup - Pattern Map

**Mapped:** 2026-12-06
**Files analyzed:** 43 new/modified + 2 verify-only
**Analogs found:** 16 in-place/exact, 15 role-match, 14 new (no analog)

Scope comes from `02-CONTEXT.md` D-01–D-22, the recommended layout in `02-RESEARCH.md:229-270`, the UI/copy contract in `02-UI-SPEC.md`, and the test map in `02-VALIDATION.md`. All anchor paths below are git-tracked source. Generated OpenAPI files are build output and are cited only as verified signatures, never as pattern sources.

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|---|---|---|---|---|
| `app/src/main/kotlin/io/github/mndl27/teldrive/di/AppContainer.kt` | provider | request-response | same file (extend interface) | exact |
| `app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt` | provider | request-response | same file | exact |
| `app/src/main/kotlin/io/github/mndl27/teldrive/TeldriveApp.kt` | provider | event-driven | same file | exact |
| `app/src/main/kotlin/io/github/mndl27/teldrive/MainActivity.kt` | component | event-driven | same file | exact |
| `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/NetworkConfig.kt` | config | request-response | same file | exact |
| `app/build.gradle.kts` | config | transform | same file (`dependencies {}`, `defaultConfig`) | exact |
| `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/HostClassifier.kt` | utility | transform | `NetworkConfig.kt` (stateless Kotlin policy object) | role-match |
| `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/ServerUrlNormalizer.kt` | utility | transform | `NetworkConfig.kt` + `DefaultAppContainer.createRetrofit` preconditions | role-match |
| `.../core/network/interceptors/DynamicBaseUrlInterceptor.kt` | middleware | request-response | `userAgentInterceptor` in `DefaultAppContainer.kt:60-68` | role-match |
| `.../core/network/interceptors/AuthInterceptor.kt` | middleware | request-response | `userAgentInterceptor` in `DefaultAppContainer.kt:60-68` | role-match |
| `.../core/storage/ServerProfile.kt` (`ServerProfile`, `StoredProfiles`, `ProfileStore`) | store | file-I/O | *none* | new |
| `.../core/storage/Credential.kt` (`Credential`, `StoredCredentials`) | model | file-I/O | *none* | new |
| `.../core/storage/AeadProvider.kt` | provider | file-I/O | *none* | new |
| `.../core/storage/CredentialStore.kt` | store | file-I/O | *none* | new |
| `.../core/storage/JsonDataSerializer.kt` | utility | transform | *none* | new |
| `.../core/session/SessionState.kt` | model | event-driven | *none* | new |
| `.../core/session/SessionManager.kt` | store | event-driven | *none* | new |
| `.../data/repository/ServerHealthRepository.kt` | repository | request-response | *none* (boundary fixed by `ArchitectureImportGuardTest`) | new |
| `.../feature/setup/ServerSetupViewModel.kt` | view-model | request-response | *none* (first ViewModel in repo) | new |
| `.../feature/setup/ServerSetupScreen.kt` | component | event-driven | same file (replace shell) | exact |
| `.../feature/auth/LoginPlaceholderScreen.kt` | component | event-driven | `ServerSetupScreen.kt:37-77` shell | role-match |
| `.../feature/files/FilesPlaceholderScreen.kt` | component | event-driven | `ServerSetupScreen.kt:37-77` shell | role-match |
| `.../navigation/AppRoute.kt` | route | event-driven | same file (`Setup` object -> data class) | exact |
| `.../navigation/TeldriveNavHost.kt` | component | event-driven | same file | exact |
| `app/src/main/res/values/strings.xml` | config | file-I/O | same file | exact |
| `app/src/main/res/values/themes.xml` | config | file-I/O | same file | exact |
| `app/src/main/res/values-night/themes.xml` | config | file-I/O | `values/themes.xml` | exact |
| `app/src/main/res/drawable/ic_launcher_foreground.xml` | config | file-I/O | same file (rescale 48dp -> 108dp) | exact |
| `app/src/main/res/drawable/ic_launcher_background.xml` | config | file-I/O | *none* (solid `#006494` layer) | new |
| `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` | config | file-I/O | *none* (directory absent today) | new |
| `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml` | config | file-I/O | *none* | new |
| `app/src/main/res/xml/backup_rules.xml` | config | file-I/O | `res/xml/network_security_config.xml` (XML sibling) | role-match |
| `app/src/main/res/xml/data_extraction_rules.xml` | config | file-I/O | `res/xml/network_security_config.xml` | role-match |
| `app/src/main/AndroidManifest.xml` | config | event-driven | same file | exact |
| `app/src/main/res/xml/network_security_config.xml` | config | file-I/O | same file (verify only; already cleartext-permitted) | exact |
| `gradle/libs.versions.toml` | config | file-I/O | same file (pins already staged) | exact (verify-only) |
| `app/src/test/.../core/network/ServerUrlNormalizerTest.kt` | test | transform | `DefaultAppContainerTest.kt` structure | role-match |
| `app/src/test/.../core/network/HostClassifierTest.kt` | test | transform | `DefaultAppContainerTest.kt` | role-match |
| `app/src/test/.../core/storage/ProfileStoreTest.kt` | test | file-I/O | *none* (first DataStore test) | new |
| `app/src/test/.../core/storage/CredentialStoreTest.kt` | test | file-I/O | *none* | new |
| `app/src/test/.../core/session/SessionManagerTest.kt` | test | event-driven | *none* | new |
| `app/src/test/.../core/network/interceptors/DynamicBaseUrlInterceptorTest.kt` | test | request-response | `DefaultAppContainerTest.kt:70-95,174-197` | role-match |
| `app/src/test/.../core/network/interceptors/AuthInterceptorTest.kt` | test | request-response | `DefaultAppContainerTest.kt:70-95` | role-match |
| `app/src/test/.../data/repository/ServerHealthRepositoryTest.kt` | test | request-response | `DefaultAppContainerTest.kt:70-95` | role-match |
| `app/src/test/.../feature/setup/ServerSetupViewModelTest.kt` | test | event-driven | `DefaultAppContainerTest.kt` (`runTest`) | role-match |

## Anchor Index (read these before writing)

| Concern | Anchor | What it fixes |
|---|---|---|
| Manual DI contract | `AppContainer.kt:20-54` | Interface to extend; default `PLACEHOLDER_BASE_URL` factories |
| Container construction | `DefaultAppContainer.kt:32-37` | `internal` ctor + injectable `dispatchers`/`debug`/`logger` |
| Lazy client | `DefaultAppContainer.kt:59-88` | `by lazy` keeps TLS/network init off startup |
| Retrofit/API factory | `DefaultAppContainer.kt:99-127` | URL preconditions, trailing `/`, converter factory |
| Startup/StrictMode | `TeldriveApp.kt:26-37`, `MainActivity.kt:21-26` | Container created off the UI path; no disk/Keystore IO |
| Dispatcher injection | `DispatcherProvider.kt:16-26,35-45` | `io/default/main` getters, test substitution |
| Test-side construction | `DefaultAppContainerTest.kt:40-45,206,336-340` | Same-module `internal` ctor + MockWebServer helpers |
| ARCH boundary | `ArchitectureImportGuardTest.kt:47-77,112-119` | Generated types only under `data/`; no deprecated crypto |
| Nav3 shell | `TeldriveNavHost.kt:35-54` | `rememberNavBackStack` + decorators + entry provider |
| Routes | `AppRoute.kt:22-33` | `@Serializable` sealed `NavKey`; `Setup` is a `data object` |
| Compose screen shell | `ServerSetupScreen.kt:37-54` | `Scaffold` + `safeDrawing` + M3 typography |
| Theme/palette | `Theme.kt:25-42`, `Color.kt:18-44,50-75` | Dynamic Color + fallback surface `#F8F9FF` / `#101418` |
| Launch window | `themes.xml:3`, `AndroidManifest.xml:8-22` | Platform theme, no `windowBackground`, icon/backup attrs |
| Launcher asset | `ic_launcher_foreground.xml:1-16` | 48dp vector, `#3B82F6` fill, no adaptive layers |
| Version single source | `app/build.gradle.kts:26,40-46` | `teldriveVersion = "2.0.14"`; add `buildConfigField` |
| Deps/FOSS gate | `app/build.gradle.kts:243-272,274-298` | Where to activate aliases; forbidden-prefix check |

## Pattern Assignments

### Manual DI group — `AppContainer.kt`, `DefaultAppContainer.kt`, `TeldriveApp.kt`, `MainActivity.kt`

**Analog:** the same files (in-place extension).

**Interface extension** (`AppContainer.kt:42-53`):
```kotlin
fun createRetrofit(baseUrl: String = NetworkConfig.PLACEHOLDER_BASE_URL): Retrofit
fun <T> createApi(serviceClass: Class<T>, baseUrl: String = NetworkConfig.PLACEHOLDER_BASE_URL): T
```
Add `profileStore`, `credentialStore`, `sessionManager`, `serverHealthRepository`, `authenticatedOkHttpClient`, `authenticatedRetrofit`/`createAuthenticatedApi`, and a `createProbeApi(...)` (or probe client factory) here. Keep factories defaulting to `PLACEHOLDER_BASE_URL`; runtime rewriting happens in the interceptor, not in call sites.

**Constructor/test injection** (`DefaultAppContainer.kt:32-37`):
```kotlin
class DefaultAppContainer
internal constructor(
    override val dispatchers: DispatcherProvider = DefaultDispatcherProvider(),
    debug: Boolean = BuildConfig.DEBUG,
    logger: HttpLoggingInterceptor.Logger = HttpLoggingInterceptor.Logger.DEFAULT,
) : AppContainer {
```
Extend with `applicationContext: Context` (D-21 defers Context until now), `aeadProvider: AeadProvider` (JVM-test seam), and optional `profileDataStore`/`credentialDataStore` or a `DataStoreFactory` lambda/test override. `internal` is deliberate: `app/src/test` is a friend source set, so tests construct the real container (`DefaultAppContainerTest.kt:206`). Keep every Android-backed field `by lazy` (`DefaultAppContainer.kt:59`), because `TeldriveApp.onCreate()` runs with `detectAll().penaltyLog()` (`TeldriveApp.kt:28-35`). `TeldriveApp.kt:36` becomes `DefaultAppContainer(this)`; `MainActivity.kt:25` passes the container to `TeldriveNavHost(container = ...)` (or resolves it from the Application once) — do not introduce Compose `CompositionLocal` DI.

### Dispatcher + test-injection pattern

**Analog:** `DispatcherProvider.kt:16-26`.

```kotlin
interface DispatcherProvider {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
    val main: CoroutineDispatcher
}
```
`DefaultDispatcherProvider` resolves each via a getter (`:35-45`) so construction never initializes `Dispatchers.Main`. Follow the same rule for `SessionManager`/`CredentialStore`: accept `DispatcherProvider`, never call `Dispatchers.IO` directly, and expose a suspend/`StateFlow` API rather than `runBlocking`. JVM tests pass `UnconfinedTestDispatcher` or a real `CoroutineScope(Dispatchers.IO + SupervisorJob())`; `StandardTestDispatcher` would deadlock interceptor reads (Research Pitfall 4, `02-RESEARCH.md:439-441`).

### OkHttp/Retrofit group — authenticated client, probe client, interceptors

**Analog:** `DefaultAppContainer.kt:59-88` and `:99-127`.

Current client facts planners must build on (not the assumptions in older research prose):

- `baseOkHttpClient` is lazy, `CookieJar.NO_COOKIES`, 15s connect / 30s read-write, `User-Agent` interceptor (`:59-76`).
- It currently sets `.followRedirects(true)` / `.followSslRedirects(true)` (`:71-72`). `NetworkConfig.kt:29-38` already documents that Phase 2 must derive a **separate authenticated client** with both `false` before attaching credentials. Do not "fix" the base client in place: unauthenticated setup probes still inspect 3xx themselves, and Phase 1 tests exercise the base client as-is.
- Logging is inserted during builder construction (`:77-86`). `OkHttpClient.newBuilder().addInterceptor(...)` **appends after** existing interceptors, so adding `DynamicBaseUrlInterceptor`/`AuthInterceptor` that way would log `placeholder.invalid` and would not redact injected headers. Extract a shared `baseClientBuilder()` (or an interceptor list applied once) and install logging last, after the two new interceptors.
- `createRetrofit` rejects query/fragment and appends the trailing slash (`:99-118`); reuse its preconditions for the probe URL rather than re-implementing them.

**Interceptor shape** (`:60-68`):
```kotlin
val userAgentInterceptor = Interceptor { chain ->
    chain.proceed(chain.request().newBuilder().header("User-Agent", ...).build())
}
```
`DynamicBaseUrlInterceptor` and `AuthInterceptor` are genuinely new logic, but copy this single-expression `Interceptor` form. Runtime base-URL rewriting must use `HttpUrl.encodedPath` splicing (never `addPathSegment` on encoded input; Research `02-RESEARCH.md:408,480-499`). Probe client: build a fresh `OkHttpClient` for the candidate origin with `followRedirects(false)`/`followSslRedirects(false)`, `CookieJar.NO_COOKIES`, the 10s derived timeout from `NetworkConfig` (extend `NetworkConfig.kt:50-57`), and no auth interceptors.

**Pinned API to cite:** `okhttp3.HttpUrl.topPrivateDomain()` in OkHttp `5.5.1` for D-18 redirect classification (`02-RESEARCH.md:368,418`). `NetworkConfig.REDACTED_HEADERS` (`NetworkConfig.kt:65`) must still cover `Authorization`, `X-Api-Key`, `Cookie`, `Set-Cookie` after injection.

### Storage/session group — new; preserve the Keystore finding

**Analog:** none. Use the pinned upstream APIs verified in Research Pattern 1/2; do not hand-roll files or crypto.

**ProfileStore** (`02-RESEARCH.md:272-281,463-478`):
- JSON-backed `DataStore<StoredProfiles>` built with `DataStore.Builder(storage = FileStorage(serializer = serializer, produceFile = produceFile), context = ioDispatcher + SupervisorJob())` and `ReplaceFileCorruptionHandler { ... }`.
- `JsonDataSerializer` maps `SerializationException`/`IllegalArgumentException`/empty-but-existing bytes to `CorruptionException` so the handler runs.
- **Never call DataStore from inside the corruption handler** (`datastore-core` warning; `02-RESEARCH.md:276-281,435-437`). The handler returns empty `StoredProfiles()` and increments a corruption epoch; `SessionManager` clears orphaned credentials outside the callback when `profile == null && credential != null`.

**CredentialStore + AeadProvider (the kept Research Pattern 2 finding)** (`02-RESEARCH.md:283-290`):
- Master key: `AndroidKeystoreKmsClient.getOrGenerateNewAeadKey(uri)` backed by Android Keystore, lazy on the IO dispatcher behind a mutex.
- Data keyset: `KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM, configuration)`; persist/read only via `TinkProtoKeysetFormat.serializeEncryptedKeyset(...)` / `parseEncryptedKeyset(bytes, masterAead, associatedData, configuration)`.
- The pinned `AndroidKeysetManager` convenience path can persist a **cleartext** keyset when Keystore fails and can write it before `isUsingKeystore()` can be checked. Therefore do not use it; the encrypted proto format is the contract. Keep keyset storage and the encrypted DataStore credential file distinct and both excluded from backup.
- Wrap a tagged `Credential` serializer in DataStore's `AeadSerializer` with stable `associatedData`. Map `GeneralSecurityException`/provider failures to credential reset (`null`) while leaving `ServerProfile` intact; reset once, outside the corruption callback, and publish signed-out state.
- `AeadProvider` exists so JVM tests inject a real Tink `Aead` or fake; device Keystore behavior stays a manual checkpoint (`02-VALIDATION.md:54`).

**SessionManager/SessionState** (`02-RESEARCH.md:205-208,383-401`): new `StateFlow<SessionState>` combining both stores offline; `Loading`, `NeedsServerSetup`, `NeedsAuth(profile, notice)`, `Authenticated(profile, credential)`. Add atomic `saveProfile` (D-17 base-URL compare, clear credentials before activation), `onUnauthorized(profileId, sentCredential)` (D-16 compare-and-clear), and one-shot notice consumption. No coroutine/state abstraction exists in the repo today — this is a new pattern, anchored only by `DispatcherProvider` and the Aead above.

### Health repository group — new, but boundary is mandatory

**Analog:** none in production. `DefaultAppContainerTest.kt:5-8` is the only current `SystemApi`/`HealthStatus` usage and it is a test.

Put `ServerHealthRepository` under `app/src/main/kotlin/io/github/mndl27/teldrive/data/repository/` and keep every generated import there. `ArchitectureImportGuardTest.kt:47-60` fails any `data.remote.generated` reference outside `.../data/`; `:112-119` defines the marker. The guard scans only `main/debug/release`, so tests may import DTOs, but production `core/`, `di/`, `navigation/`, and `feature/` may not.

Contract (verified, not assumed): `api/teldrive.openapi.yaml:31-46` declares `GET /health/live` with `security: [{}]` and `HealthStatus {status: ok|degraded, version: string}` (`:6223-6237`). Generated build output currently exposes `suspend fun healthLive(): Response<HealthStatus>`; treat that as a compile-time fact, not a source anchor. Inject `SystemApi` + the probe `OkHttpClient` (or a `probeApiFactory`) via constructor so `ServerHealthRepositoryTest` can point it at MockWebServer. Map 3xx/`Location`, `IOException`, TLS, 404, malformed JSON, and version to a domain result; the ViewModel must not see Retrofit types.

### Navigation group — `AppRoute.kt`, `TeldriveNavHost.kt`

**Analog:** same files.

Current host (`TeldriveNavHost.kt:35-54`) already wires `rememberNavBackStack(AppRoute.Setup)`, both entry decorators, and one `entry<T>` per route. `AppRoute.kt:22-33` is a `@Serializable sealed interface` with three `data object`s.

Phase 2 changes:
- `Setup` becomes `@Serializable data class Setup(val isEdit: Boolean = false)`; keep `Login`/`Files` serializable keys.
- Render the neutral `Loading` surface **before** calling `rememberNavBackStack`/`NavDisplay`; `NavDisplay` requires a non-empty stack and `rememberNavBackStack` caches its first route (Research `02-RESEARCH.md:383-401`).
- Perform root changes in `Snapshot.withMutableSnapshot { backStack.clear(); backStack.add(target) }`; do not reset away an active `[Login, Setup(isEdit=true)]` edit stack.
- Successful first setup resets to `[Login]`; edit pops back to `Login`; system Back during edit cancels via the existing decorators (the default Android decorator clears the entry on pop and preserves it on configuration change). Keep the file free of generated types (`TeldriveNavHost.kt:33`).

### Compose/theme/UI group — setup screen and placeholders

**Analog:** `ServerSetupScreen.kt:37-77`, `Theme.kt:25-42`, `Color.kt:18-44`.

Keep the existing shell structure — `Scaffold(modifier.fillMaxSize(), contentWindowInsets = WindowInsets.safeDrawing)` plus one padded `Column` — and extend it:
- `verticalScroll(rememberScrollState())` and `imePadding()` on the content; consume `innerPadding` once (`padding(innerPadding).consumeWindowInsets(innerPadding).imePadding()`) to avoid double keyboard padding (Research `02-RESEARCH.md:447-449`; UI-SPEC `02-UI-SPEC.md:65`).
- Cap content width at 560dp, single column, and reflow action labels; use `MaterialTheme.colorScheme` roles exactly as in `02-UI-SPEC.md:52-59`.
- Copy all English strings to `res/values/strings.xml` (`%1$s`/`%2$s`); remove the hardcoded `"Target: Teldrive v2.0.14+"` (`ServerSetupScreen.kt:64`, `WINDOWS.md` row 8) and the `BuildConfig.VERSION_NAME` shell copy when the real form lands.
- Login/Files placeholders reuse the same column width/insets and M3 styles; they are not new design systems. `LoginPlaceholderScreen` shows profile URL, optional `lastVerifiedVersion`, notice, and **Change server**; `FilesPlaceholderScreen` shows the heading/status only.
- `TeldriveTheme` is unchanged; both placeholders and Loading render inside it. Use `stringResource` for `"Restoring session…"`, expiry notice, and all errors from `02-UI-SPEC.md:93-130`.

### Startup-resource group — manifest, themes, launcher, backup

**Anchors:** `AndroidManifest.xml:8-22`, `values/themes.xml:3`, `res/xml/network_security_config.xml:2-5`, `drawable/ic_launcher_foreground.xml:1-16`.

- Theme: `Theme.Teldrive` is `android:Theme.Material.Light.NoActionBar` with no `windowBackground`. Add the light surface `#F8F9FF` (`Color.kt:34`) as `android:windowBackground` and add `values-night/themes.xml` with `#101418` (`Color.kt:66`) to kill the dark cold-start flash (`02-UI-SPEC.md:91`, `WINDOWS.md` row 7).
- Launcher: manifest points `android:icon` at the plain drawable (`:11`) and has no `roundIcon`. Add `mipmap-anydpi-v26/ic_launcher.xml` + `ic_launcher_round.xml` with background/foreground/monochrome layers, point both manifest attrs at them, rescale `ic_launcher_foreground.xml` from 48dp to a 108dp viewport with the mark inside the 66–72dp safe zone, and replace `#3B82F6` with the palette (`02-RESEARCH.md:451-453`, `02-UI-SPEC.md:90`).
- Cleartext: `network_security_config.xml` already sets `cleartextTrafficPermitted="true"` (`:4`); D-06 keeps it and enforces policy in `DynamicBaseUrlInterceptor`. Expect no change beyond a verification note.
- Backup: `allowBackup="false"` is already present (`:10`). Add `android:fullBackupContent="@xml/backup_rules"` and `android:dataExtractionRules="@xml/data_extraction_rules"` excluding Tink keyset preferences and the DataStore credential file, and verify `:app:lintDebug` (`02-RESEARCH.md:529-532`).

### Build/version group — `app/build.gradle.kts`

**Analog:** same file.

`teldriveVersion = "2.0.14"` already exists (`:26`); `defaultConfig` (`:40-46`) has no build field. Add:
```kotlin
buildConfigField("String", "MIN_TELDRIVE_VERSION", "\"$teldriveVersion\"")
```
so UI messages never hand-copy the version (`WINDOWS.md` row 8, Research `02-RESEARCH.md:421`). Add the three staged aliases in `dependencies {}` (`:274-298`): `libs.androidx.datastore`, `libs.androidx.datastore.tink`, `libs.tink.android` — already pinned at `gradle/libs.versions.toml:42-43,90-93`; do not add `datastore-preferences`. `:app:verifyFossDependencies` (`:243-272`) will reject any Play/Firebase transitive.

## Shared Patterns

### Architecture guard (apply to every new production file)
**Source:** `app/src/test/.../architecture/ArchitectureImportGuardTest.kt:47-77,112-119`
```kotlin
const val GENERATED_PACKAGE_MARKER = "data.remote.generated"
const val DATA_PACKAGE_PATH = "/io/github/mndl27/teldrive/data/"
const val DEPRECATED_CRYPTO_PACKAGE = "androidx.security.crypto"
const val DEPRECATED_CRYPTO_CLASS = "EncryptedSharedPreferences"
```
All `SystemApi`/`HealthStatus` references live in `data/repository/`; `core/storage` and `core/network` use domain models only. No `androidx.security.crypto` anywhere. Do not weaken this test.

### MockWebServer test conventions
**Source:** `DefaultAppContainerTest.kt:70-95,174-197,336-340`
```kotlin
val server = MockWebServer()
server.start()
try {
    server.enqueue(MockResponse(code = 200, body = HEALTH_BODY))
    val api = container.createApi<SystemApi>(server.url("/api/").toString())
    ...
    val request = server.takeRequestWithin()
    assertEquals("/api/health/live", request.url.encodedPath)
} finally { server.close() }
```
Reuse JUnit 4 + `runTest` + `mockwebserver3` + `takeRequestWithin`; assert request path/headers, not just decoded bodies. Extend the same file or sibling tests for interceptor headers, 3xx non-forwarding, stale 401, and probe 404/TLS/DNS mapping. `okhttp-mockwebserver3` is already a `testImplementation` (`app/build.gradle.kts:297`).

### Version/health contract
**Source:** `api/teldrive.openapi.yaml:31-46,6223-6237` + `api/TELDRIVE_VERSION`
`HealthStatus.status` is `ok|degraded`; `version` is an unconstrained string, so parse `v?major.minor.patch`, compare to `BuildConfig.MIN_TELDRIVE_VERSION`, and treat unparseable/`dev` as a warning path (`D-07`). Never use the removed `v1.8.3` `/api/version` endpoint.

### Compose copy/accessibility
**Source:** `02-UI-SPEC.md:65-91,93-130`
All setup copy is string-resource based; URL values are explicitly LTR even in RTL layouts; errors/warnings use polite live-region semantics; **Cancel** has content description `"Cancel connection check"`. The planner should reference the copy table row directly rather than inventing text.

### Pinned APIs to cite in plans (not re-derive)
- DataStore `DataStore.Builder` / `FileStorage` / `ReplaceFileCorruptionHandler` — `02-RESEARCH.md:463-478`.
- `AeadSerializer` + Tink encrypted keyset APIs — `02-RESEARCH.md:283-290,459-461`.
- OkHttp `topPrivateDomain()` — `02-RESEARCH.md:368,418`.
- Nav3 empty-stack assert / first-composition route caching / `withMutableSnapshot` — `02-RESEARCH.md:383-401`.

## No Analog Found

| File group | Role | Reason |
|---|---|---|
| `core/storage/*` (`ServerProfile`, `ProfileStore`, `Credential`, `CredentialStore`, `AeadProvider`, `JsonDataSerializer`) | store/model/provider | No persistence or crypto code exists; only Phase 1 pins and tests |
| `core/session/*` | store/model | No `StateFlow`/session abstraction exists |
| `data/repository/ServerHealthRepository.kt` | repository | No production repository exists; `data/` is currently only generated output |
| `feature/setup/ServerSetupViewModel.kt` | view-model | First ViewModel in the repo |
| `res/mipmap-anydpi-v26/*`, `res/drawable/ic_launcher_background.xml` | config | Adaptive-icon directory is empty today |
| `res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml` | config | No backup/data-extraction XML exists |
| `ProfileStoreTest`, `CredentialStoreTest`, `SessionManagerTest` | test | No DataStore/Tink/session test harness exists |

## Metadata

**Analog search scope:** `app/src/main/kotlin/io/github/mndl27/teldrive/**`, `app/src/test/kotlin/**`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `api/`, `app/src/main/res/**`
**Files scanned:** 20 tracked anchors + 4 Phase 2 planning docs
**Tracked-source check:** every analog path above passes `git ls-files`; generated OpenAPI files under `app/build/` were used only to confirm signatures and are not pattern sources.
**Pattern extraction date:** 2026-12-06

*Phase: 02-storage-session-gate-server-setup*
