---
phase: "01-toolchain-openapi-contract-ci"
reviewed: 2026-12-05T00:00:00Z
depth: standard
files_reviewed: 29
files_reviewed_list:
  - .github/workflows/ci.yml
  - .gitignore
  - README.md
  - api/TELDRIVE_VERSION
  - api/teldrive.openapi.yaml
  - app/build.gradle.kts
  - app/src/debug/res/values/strings.xml
  - app/src/main/AndroidManifest.xml
  - app/src/main/kotlin/io/github/mndl27/teldrive/MainActivity.kt
  - app/src/main/kotlin/io/github/mndl27/teldrive/TeldriveApp.kt
  - app/src/main/kotlin/io/github/mndl27/teldrive/core/dispatchers/DispatcherProvider.kt
  - app/src/main/kotlin/io/github/mndl27/teldrive/core/network/NetworkConfig.kt
  - app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Color.kt
  - app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Theme.kt
  - app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Type.kt
  - app/src/main/kotlin/io/github/mndl27/teldrive/di/AppContainer.kt
  - app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt
  - app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt
  - app/src/main/kotlin/io/github/mndl27/teldrive/navigation/AppRoute.kt
  - app/src/main/kotlin/io/github/mndl27/teldrive/navigation/TeldriveNavHost.kt
  - app/src/test/kotlin/io/github/mndl27/teldrive/architecture/ArchitectureImportGuardTest.kt
  - app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt
  - build.gradle.kts
  - gradle.properties
  - gradle/libs.versions.toml
  - gradle/wrapper/gradle-wrapper.jar
  - gradle/wrapper/gradle-wrapper.properties
  - gradlew
  - settings.gradle.kts
findings:
  critical: 0
  warning: 3
  info: 8
  total: 11
status: issues_found
---

# Phase 01: Code Review Report

**Reviewed:** 2026-12-05T00:00:00Z
**Depth:** standard
**Files Reviewed:** 29
**Status:** issues_found

## Summary

Standard-depth adversarial review of the 29 files in the Phase 01 evaluation scope (toolchain, vendored
OpenAPI contract, CI). The phase's own gates are green — OpenAPI generation, ktfmt, generated-client
compilation, lint, the 11 JVM tests, the debug APK and the FOSS dependency audit — and this review
found the delivered tree to be sound on the axes those gates cover: the provenance gate really does
hash the vendored bytes, the generated client really does match the contract documented in
`README.md` and `api/TELDRIVE_VERSION`, the debug logger really does mask all four sensitive
headers, and the CI workflow really does run with a read-only token.

What follows are the things the gates cannot see. **No critical issues.** Three warnings and eight
info items were raised:

- **WR-01** — the debug HTTP logger redacts **header** values only; the vendored contract also
  defines a *query-parameter* credential (`ticket`), and OkHttp writes that credential verbatim into
  the request URL it logs.
- **WR-02** — the "no redirects on credentialed traffic" policy exists only as prose; the only public
  Retrofit factory hard-wires the redirect-following client, so the policy has no enforcement point.
- **WR-03** — the provenance gate parses `api/TELDRIVE_VERSION` leniently, so the "exactly four
  `key=value` fields" contract that file advertises is not actually enforced.
- **IN-01…IN-08** — dead generator configuration, a stale configuration-cache TODO whose stated
  exit condition has already been met, GitHub Actions pinned to mutable tags while every other build
  input is hash-pinned, a missing CI job timeout, a wrapper check that does not cover the `gradlew`
  script it executes, hardcoded launch-shell strings, a misleading "same defaults" claim about the
  container, and a launcher icon with no adaptive-icon form (this last one duplicates
  `01-UI-REVIEW.md` and is called out as such).

### Scope limitations (honest record)

Two entries in the scope are not line-by-line reviewable. They were reviewed **around their edges**
rather than as source, and no pretense of a full review is made for either:

- **`api/teldrive.openapi.yaml`** — a **byte-identical vendored upstream artifact** (232,736 bytes,
  SHA-256 `bdfcb3cac77bef311ac143a25b4c01bc2f93bdeceaad72b9cbdf337f6e392060`, re-verified
  independently during this review). No full OpenAPI specification review was attempted. What *was*
  reviewed is the provenance contract around it: `api/TELDRIVE_VERSION`, the
  `:app:verifyTeldriveOpenApi` gate, the generator's ignore list, and the shape of the generated
  client. Independent counts confirmed the documented facts — 95 paths, 18 tags, 116 component
  schemas, 4 security schemes (`CookieAuth`/`teldrive_access`, `BearerAuth`, `ExternalApiKeyAuth`/
  `X-Api-Key`, `EventTicketAuth`/`ticket` carried in the **query string**), `servers: [{url: /api}]`
  — and the generated client matches the README/`TELDRIVE_VERSION` claims (`telegramQRLoginPoll`
  binds only the 200 `TokenPair` body; the file-download method carries no `@Streaming`;
  `FileEntry.size` is emitted as `propertySize`). One upstream quirk was observed and deliberately
  **not** reported as a defect: the vendored document's own `info.version` is `1.0.0` while the
  release it documents is `2.0.14`. The file is byte-exact and must never be patched locally.
- **`gradle/wrapper/gradle-wrapper.jar`** — a **binary**. It was not read as text. The reviewable
  surface around it was checked instead: `gradle/wrapper/gradle-wrapper.properties` (distribution
  URL `https://services.gradle.org/distributions/gradle-9.9.1-bin.zip` plus
  `distributionSha256Sum=d8a18a7a841dd5df825d35a685fad6f2d7f12ac0c280e57b67c27b4a520ba228`),
  the JAR's own SHA-256 (`621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8`,
  re-verified), its file mode (`-rw-r--r--`, correct for a JAR), and the CI wrapper check that
  re-asserts both digests before Gradle runs. `gradlew` is mode `0755` and is the byte-for-byte
  upstream Gradle 9.9.1 launcher; `gradlew.bat` is absent, which is already recorded as an open
  Windows-ledger deviation and is not re-reported here.

The generated client under `app/build/generated/` was used only as read-only cross-reference
context and is out of scope, as instructed.

## Narrative Findings (AI reviewer)

| ID | Severity | Location | Finding |
|----|----------|----------|---------|
| WR-01 | Warning | `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/NetworkConfig.kt:65` | The debug HTTP logger redacts header names only; the contract's `ticket` query-parameter credential would be logged verbatim. |
| WR-02 | Warning | `app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt:99-118` | The credentialed-traffic redirect policy is prose only — the sole Retrofit factory hard-wires the redirect-following client. |
| WR-03 | Warning | `app/build.gradle.kts:164-169` | Provenance parsing accepts malformed and duplicate `key=value` lines, so the documented "exactly four fields" contract is unenforced. |
| IN-01 | Info | `app/build.gradle.kts:125-127` | `importMappings` maps `kotlinx.serialization.json.JsonElement` to itself — a no-op. |
| IN-02 | Info | `app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt:22-24` | The "JVM tests exercise exactly what ships" claim is false for the default constructor: `BuildConfig.DEBUG` is `true` in the unit-test classpath and `false` in the release APK. |
| IN-03 | Info | `app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt:59,64,69` | Three user-facing strings are hardcoded instead of resources, and the backend release literal is duplicated from two other sources. |
| IN-04 | Info | `.github/workflows/ci.yml:27,36,43,110,120` | The five third-party actions are pinned to mutable major tags while every other build input is hash-pinned. |
| IN-05 | Info | `.github/workflows/ci.yml:22-24` | The `verify` job declares no `timeout-minutes` and inherits the 360-minute platform default. |
| IN-06 | Info | `.github/workflows/ci.yml:51-104` | The wrapper check verifies the distribution and the JAR but never the `gradlew` script it executes. |
| IN-07 | Info | `gradle.properties:4-5` | The configuration-cache TODO's exit condition has been met but the flag is still off; the gate's own `resolvedConfiguration` usage is the blocker. |
| IN-08 | Info | `app/src/main/AndroidManifest.xml:11` | The launcher icon is a foreground-styled vector with no adaptive-icon form and no `roundIcon` (duplicate of `01-UI-REVIEW.md`). |

## Critical Issues

None. No critical (blocker-class) defect was found in the 29 scoped files.

## Warnings

### WR-01: Query-parameter credentials are not redacted by the debug HTTP logger

**File:** `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/NetworkConfig.kt:65`
(applied at `app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt:78-85`)

**Issue:** The debug logger masks **header values only**. `NetworkConfig.REDACTED_HEADERS` (line 65)
is applied through `HttpLoggingInterceptor.redactHeader(...)` (`DefaultAppContainer.kt:82`), which
only masks the value of a header whose *name* matches. The pinned OkHttp 5.5.1 logger also writes
the full request URL — its `redactUrl` helper returns `url.toString()` verbatim unless query
parameter names are registered through `redactQueryParams(...)`, an API the container never calls.

The vendored contract this client is generated from defines exactly such a credential:
`EventTicketAuth` is `type: apiKey, in: query, name: ticket`
(`api/teldrive.openapi.yaml:8259-8262`), it is an accepted security scheme for `GET /v1/events`
(`:1670-1673`), and the schema it returns documents the value as a "Short-lived credential suitable
for a browser EventSource URL" (`:6981-6991`). The generated Retrofit interface does not model the
`ticket` parameter (security-scheme query parameters are not emitted as `@Query` arguments), so the
ticket has to be appended to the request URL by hand — and if that request travels over the shared
client, the ticket is written verbatim to Logcat in every debug build.

**Fix:**

```kotlin
// core/network/NetworkConfig.kt

/**
 * Query-parameter names whose values must never reach a debug log.
 *
 * The vendored contract defines `EventTicketAuth` as a query-parameter credential
 * (`api/teldrive.openapi.yaml`, `EventTicketAuth`), so the parameter name — not only header
 * names — has to be masked by the logging interceptor.
 */
val REDACTED_QUERY_PARAMS = setOf("ticket")
```

```kotlin
// di/DefaultAppContainer.kt

HttpLoggingInterceptor(logger).apply {
    level = HttpLoggingInterceptor.Level.HEADERS
    NetworkConfig.REDACTED_HEADERS.forEach { redactHeader(it) }
    NetworkConfig.REDACTED_QUERY_PARAMS.forEach { redactQueryParams(it) }
}
```

Extend `DefaultAppContainerTest.debugLoggingRedactsEverySensitiveHeaderValue` with a request that
carries `?ticket=<synthetic secret>` and assert that the secret never appears in the captured log.

### WR-02: The credentialed-redirect policy has no enforcement point in code

**File:** `app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt:99-118`

**Issue:** `NetworkConfig` states the policy explicitly: "Before Phase 2 attaches an API key or a
bearer token, the authenticated client must be derived separately with `followRedirects(false)` and
`followSslRedirects(false)`", and it records that OkHttp strips `Authorization` on an origin change
but **retains `X-Api-Key`** (`core/network/NetworkConfig.kt:29-38`). Nothing in the code enforces
that policy today:

- `createRetrofit` unconditionally attaches `baseOkHttpClient` (`DefaultAppContainer.kt:115`), and
  that client is built with `followRedirects(true)` and `followSslRedirects(true)` (lines 71-72).
- `createApi` delegates straight to `createRetrofit` (lines 126-127), so it inherits the same client.
- `baseOkHttpClient` is part of the **public** `AppContainer` interface
  (`di/AppContainer.kt:28-31`), so the redirect-following client is the only HTTP client a Phase 2
  caller can reach through the DI contract today.

Phase 1 ships no credentials, so nothing leaks at this commit; the defect is that the sole
enforcement point for a documented credential-control policy is a KDoc paragraph, and the API shape
actively steers the next phase toward the wrong client.

**Fix:** make the HTTP client an explicit input of the factory and publish a credential-safe one.

```kotlin
// di/AppContainer.kt

/**
 * Creates a Retrofit instance for [baseUrl].
 *
 * @param baseUrl the configured Teldrive server base. A missing trailing slash is added
 *   automatically because Retrofit requires a base URL that ends with `/`.
 * @param client the HTTP client to use. Credentialed traffic must pass a client built with
 *   `followRedirects(false)` / `followSslRedirects(false)` — see [NetworkConfig].
 */
fun createRetrofit(
    baseUrl: String = NetworkConfig.PLACEHOLDER_BASE_URL,
    client: OkHttpClient = baseOkHttpClient,
): Retrofit

fun <T> createApi(
    serviceClass: Class<T>,
    baseUrl: String = NetworkConfig.PLACEHOLDER_BASE_URL,
    client: OkHttpClient = baseOkHttpClient,
): T
```

```kotlin
// di/DefaultAppContainer.kt

override fun createRetrofit(baseUrl: String, client: OkHttpClient): Retrofit {
    /* unchanged URL normalisation */
    return Retrofit.Builder()
        .baseUrl(normalized)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
}
```

Add a `credentialedOkHttpClient` built with `.followRedirects(false).followSslRedirects(false)` and
a JVM test that asserts `followRedirects == false` on it and that an `X-Api-Key` header is not
replayed to a redirected origin.

### WR-03: The provenance gate does not enforce the four-field contract it documents

**File:** `app/build.gradle.kts:164-169`

**Issue:** `api/TELDRIVE_VERSION` advertises "Exactly four `key=value` fields are defined below;
every other line in this file is a `#` comment" (lines 3-4), and the gate is the phase's central
integrity control. Its parser is lenient in two provable ways:

- `associate` keeps the **last** value for a duplicated key, so a second `VERSION=`/`SHA256=` line
  silently replaces the first. A *conflicting* duplicate fails the equality checks below, but an
  identical duplicate passes while breaking the documented four-field shape.
- A line **without** `=` is accepted: `substringBefore('=')` returns the whole line unchanged when
  the delimiter is absent and `substringAfter('=')` returns `""`, so a stray `GARBAGE` line becomes a
  key named `GARBAGE` with an empty value and the four equality checks still pass.

The gate therefore accepts provenance files that violate the contract the file itself states. (The
digest check at lines 148-163 is unaffected — it hashes the spec bytes directly.)

**Fix:** parse strictly and assert the field count.

```kotlin
val fields = teldriveProvenance.asFile
    .readLines()
    .map { it.trim() }
    .filter { it.isNotEmpty() && !it.startsWith("#") }
check(fields.size == 4) {
    "Teldrive provenance must define exactly four key=value fields, found ${fields.size}: $fields"
}
val provenance = fields.associate { line ->
    check(line.count { it == '=' } == 1) { "Malformed Teldrive provenance line: $line" }
    line.substringBefore('=') to line.substringAfter('=')
}
```

## Info

### IN-01: `importMappings` is a self-mapping no-op

**File:** `app/build.gradle.kts:125-127`

**Issue:** `mapOf("kotlinx.serialization.json.JsonElement" to "kotlinx.serialization.json.JsonElement")`
maps a type to itself, which is exactly what the generator already does. The block has no effect and
suggests an import fix-up that is not there. The `typeMappings` entry at line 117 is the one that
actually matters: it is what turns free-form `object` schemas into `Map<String, JsonElement>` in the
generated DTOs.

**Fix:** Delete the `importMappings` block, or map the type to a genuinely different fully-qualified
name if that was the intent.

### IN-02: The container's "same defaults" claim does not hold across build variants

**File:** `app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt:22-24` (default at
line 35)

**Issue:** The class KDoc claims "Android and pure-JVM unit tests construct the very same instance
with the same defaults, so the behaviour exercised by the JVM tests is the behaviour the application
ships". The default `debug = BuildConfig.DEBUG` (line 35) resolves to `true` in the JVM unit-test
classpath (the debug variant's `BuildConfig`) and to `false` in the release APK, so the
default-constructed container in a JVM test is **not** the container the release build ships. The
release branch is reached only by the explicit `debug = false` in
`DefaultAppContainerTest.kt:233`; every other test constructs the debug-flavoured container.

**Fix:** Reword the KDoc to "the same defaults within a build variant", and/or pin the JVM tests to
an explicit `debug` value so the intended flavour is visible at the call site.

### IN-03: Launch-shell strings are hardcoded and the backend release literal is duplicated

**File:** `app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt:59,64,69`

**Issue:** Three user-visible strings are literals inside the composable while the title next to them
uses `stringResource(R.string.app_name)` (line 54); `app/src/main/res/values/strings.xml` holds only
`app_name`. Line 64 additionally hardcodes the backend release that is pinned in two other places
(`app/build.gradle.kts:26` and `api/TELDRIVE_VERSION:8`), so bumping the vendored contract leaves the
UI asserting the old release. The launch shell is a deliberate Phase-2 placeholder (Windows-ledger
entry #2), so this is a localisation/drift risk rather than a broken feature, and
`01-UI-REVIEW.md` already flags the same duplication from the copy angle.

**Fix:** Move the three strings into `strings.xml` and drive the release from `BuildConfig` (or a
build-time resource generated from the `teldriveVersion` constant) so the UI cannot drift from the
pinned contract.

### IN-04: GitHub Actions are pinned to mutable tags

**File:** `.github/workflows/ci.yml:27,36,43,110,120`

**Issue:** Every other build input in this repository is hash-pinned — the Gradle distribution by
`distributionSha256Sum`, the wrapper JAR by SHA-256 inside CI, the vendored spec by SHA-256 — but the
five third-party actions are pinned to mutable major tags (`actions/checkout@v7`,
`actions/setup-java@v6`, `android-actions/setup-android@v4`, `actions/upload-artifact@v7`). A tag can
be repointed at new code, so the runner executes whatever those repositories serve at the moment of
the run.

**Fix:** Pin each action to a full 40-hex commit SHA with the version in a trailing comment, e.g.
`uses: actions/checkout@<sha> # v7`.

### IN-05: The CI job has no timeout

**File:** `.github/workflows/ci.yml:22-24`

**Issue:** The `verify` job declares no `timeout-minutes`, so it inherits the 360-minute platform
default. A Gradle build that hangs — daemon deadlock, stalled dependency download, a wedged
`sdkmanager` — burns the whole budget and delays the pull-request signal instead of failing fast.

**Fix:** Add `timeout-minutes: 30` to the `verify` job.

### IN-06: The wrapper check does not cover the `gradlew` script it executes

**File:** `.github/workflows/ci.yml:51-104`

**Issue:** The step verifies the distribution URL, the distribution SHA-256, the wrapper **JAR**
SHA-256 and that `gradlew` is executable — but never the content of `gradlew`, which is the file CI
actually executes on line 107. The impact is limited (CI already runs untrusted pull-request build
logic under `permissions: contents: read`, and Windows-ledger entry #1 records the script as
intentionally byte-for-byte upstream), but the step name overstates its coverage.

**Fix:** Either extend the check with a pinned digest for `gradlew`, or rename the step to "Verify the
Gradle distribution and wrapper JAR" so the coverage is not overstated.

### IN-07: The configuration-cache TODO's exit condition has already been met

**File:** `gradle.properties:4-5` (blocker at `app/build.gradle.kts:258`)

**Issue:** The comment reads "Keep disabled until first CI PR validates openApiGenerate + ktfmtCheck
under configuration cache" — that condition has been met (the full gate is green on the PR head),
yet the flag remains `false`. The blocker is the gate itself: `:app:verifyFossDependencies` resolves
the runtime classpaths at execution time through `configuration.resolvedConfiguration.resolvedArtifacts`
(line 258), an API that Gradle's configuration cache does not support, because configuration
resolution must happen at configuration time or through an `ArtifactCollection` provider.

**Fix:** Rewrite the task against `configuration.incoming.artifacts` (an `ArtifactCollection` view)
and re-enable `org.gradle.configuration-cache=true`; if the cache stays off, re-date the TODO and
name `verifyFossDependencies` as the reason.

### IN-08: The launcher icon has no adaptive-icon form

**File:** `app/src/main/AndroidManifest.xml:11`

**Issue:** `android:icon="@drawable/ic_launcher_foreground"` points the launcher at a foreground-styled
48dp vector. There is no `mipmap-anydpi-v26/ic_launcher.xml` (the directory is empty and untracked)
and no `android:roundIcon`, so API 26+ devices receive the raw vector as a legacy icon, and its fill
colour `#3B82F6` sits outside the palette defined in `core/ui/theme/Color.kt`. This **duplicates**
`01-UI-REVIEW.md` (Visuals pillar) rather than adding a new defect; it is recorded here because the
manifest line is inside this review's scope.

**Fix:** Add `mipmap-anydpi-v26/ic_launcher.xml` (plus `ic_launcher_round.xml`) with a background and
foreground layer pair, and point `android:icon` / `android:roundIcon` at `@mipmap/ic_launcher`.

---

_Reviewed: 2026-12-05T00:00:00Z_
_Reviewer: gsd-code-reviewer (OpenCode / minimaxai/minimax-m3.1-flash)_
_Depth: standard_
