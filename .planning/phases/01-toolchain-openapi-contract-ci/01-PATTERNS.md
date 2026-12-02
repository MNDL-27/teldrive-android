# Phase 1: Toolchain, OpenAPI Contract & CI - Pattern Map

**Mapped:** 2026-12-03
**Files analyzed:** 28 (9 modified/verified existing files + 19 new files; 8 tracked legacy/prototype files deleted)
**Analogs found:** 13 / 28

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `gradle/wrapper/gradle-wrapper.properties` | config | file-I/O | `gradle/wrapper/gradle-wrapper.properties` | exact |
| `gradle/wrapper/gradle-wrapper.jar` | config | file-I/O | `gradle/wrapper/gradle-wrapper.jar` | exact |
| `gradlew` | config | file-I/O | `gradlew` | exact |
| `gradle.properties` | config | file-I/O | `gradle.properties` | exact |
| `settings.gradle.kts` | config | file-I/O | `settings.gradle.kts` | exact |
| `build.gradle.kts` | config | file-I/O | `build.gradle.kts` | exact |
| `app/build.gradle.kts` | config | transform | `app/build.gradle.kts` | exact |
| `app/src/main/AndroidManifest.xml` | config | event-driven | `app/src/main/AndroidManifest.xml` | exact |
| `README.md` | config | file-I/O | `README.md` | exact |
| `app/src/debug/res/values/strings.xml` | config | file-I/O | `app/src/main/res/values/strings.xml` | exact |
| `.github/workflows/ci.yml` | config | event-driven | `.github/workflows/android.yml` | role-match |
| `app/src/main/kotlin/io/github/mndl27/teldrive/MainActivity.kt` | component | event-driven | `app/src/main/kotlin/com/tgdrive/app/MainActivity.kt` *(to delete)* | role-match |
| `app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt` | component | event-driven | `app/src/main/kotlin/com/tgdrive/app/OnboardingScreen.kt` *(to delete)* | role-match |
| `gradle/libs.versions.toml` | config | file-I/O | *None* | no-analog |
| `api/teldrive.openapi.yaml` | config | transform | *None* | no-analog |
| `api/TELDRIVE_VERSION` | config | file-I/O | *None* | no-analog |
| `app/src/main/kotlin/io/github/mndl27/teldrive/TeldriveApp.kt` | provider | event-driven | *None* | no-analog |
| `app/src/main/kotlin/io/github/mndl27/teldrive/core/dispatchers/DispatcherProvider.kt` | provider | event-driven | *None* | no-analog |
| `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/NetworkConfig.kt` | config | request-response | *None* | no-analog |
| `app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Color.kt` | config | transform | *None* | no-analog |
| `app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Type.kt` | config | transform | *None* | no-analog |
| `app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Theme.kt` | component | event-driven | *None* | no-analog |
| `app/src/main/kotlin/io/github/mndl27/teldrive/di/AppContainer.kt` | provider | request-response | *None* | no-analog |
| `app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt` | provider | request-response | *None* | no-analog |
| `app/src/main/kotlin/io/github/mndl27/teldrive/navigation/AppRoute.kt` | route | event-driven | *None* | no-analog |
| `app/src/main/kotlin/io/github/mndl27/teldrive/navigation/TeldriveNavHost.kt` | component | event-driven | *None* | no-analog |
| `app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt` | test | request-response | *None* | no-analog |
| `app/src/test/kotlin/io/github/mndl27/teldrive/architecture/ArchitectureImportGuardTest.kt` | test | file-I/O | *None* | no-analog |

## Pattern Assignments

### `gradle/wrapper/gradle-wrapper.properties` (config, file-I/O)

**Analog:** `gradle/wrapper/gradle-wrapper.properties` (in-place upgrade)

**Current properties** (line 1):
```properties
distributionUrl=https\://services.gradle.org/distributions/gradle-8.7-bin.zip
```

**Phase 1 delta (D-08, `01-RESEARCH.md:445-457`):** Upgrade `distributionUrl` to `gradle-9.9.1-bin.zip`, add `distributionBase=GRADLE_USER_HOME`, `distributionPath=wrapper/dists`, `distributionSha256Sum=d8a18a7a841dd5df825d35a685fad6f2d7f12ac0c280e57b67c27b4a520ba228`, `zipStoreBase=GRADLE_USER_HOME`, `zipStorePath=wrapper/dists`, `networkTimeout=10000`, `validateDistributionUrl=true`.

---

### `gradle/wrapper/gradle-wrapper.jar` (config, file-I/O)

**Analog:** `gradle/wrapper/gradle-wrapper.jar` (binary replacement, currently Gradle 8.7: `43,453` bytes, SHA-256 `cb0da6751c2b753a16ac168bb354870ebb1e162e9083f116729cec9c781156b8`)

**Phase 1 delta (D-08, `01-RESEARCH.md:129,351`):** Replace with official Gradle `9.9.1` `gradle-wrapper.jar` verified via SHA-256 `621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8`. Note `.gitignore:4` already explicitly preserves `!gradle/wrapper/gradle-wrapper.jar`.

---

### `gradlew` (config, file-I/O)

**Analog:** `gradlew` (in-place replacement, git mode `100755`)

**Current wrapper header & invocation** (lines 1-8, 42-46):
```sh
#!/bin/sh
#
# Gradle start up script for UNIX
#

APP_NAME="Gradle"
APP_BASE_NAME=$(basename $0)
DEFAULT_JVM_OPTS='-Xmx64m -Xms64m'
...
exec "$JAVACMD" \
    $DEFAULT_JVM_OPTS \
    -Dorg.gradle.appname="$APP_BASE_NAME" \
    -classpath "$GRADLE_Wrapper_DIR/gradle-wrapper.jar" \
    org.gradle.wrapper.GradleWrapperMain "$@"
```

**Phase 1 delta (`01-RESEARCH.md:351`):** Replace with the official Gradle `9.9.1` `gradlew` script (`SHA-256 e01b5c97892572c82405c02b96a3382379100e7d825ce7c48883d95c26928750`) and keep executable git mode `100755`.

---

### `gradle.properties` (config, file-I/O)

**Analog:** `gradle.properties` (in-place modification)

**Current properties** (lines 1-4):
```properties
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
android.nonTransitiveRClass=true
kotlin.code.style=official
```

**Phase 1 delta (D-13, `01-RESEARCH.md:459-470`):** Preserve lines 2-4 (`android.useAndroidX=true`, `android.nonTransitiveRClass=true`, `kotlin.code.style=official`), bump `org.gradle.jvmargs` to `-Xmx4096m -Dfile.encoding=UTF-8`, add `org.gradle.caching=true`, `org.gradle.parallel=true`, and set `org.gradle.configuration-cache=false` initially until verified on PR CI.

---

### `settings.gradle.kts` (config, file-I/O)

**Analog:** `settings.gradle.kts` (retain policy & enforce `ktfmt` style)

**Repository policy pattern** (lines 1-18):
```kotlin
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "teldrive-android"
include(":app")
```

**Phase 1 delta (D-11, `01-RESEARCH.md:420-423`):** Repository rules (`google()`, `mavenCentral()`, `gradlePluginPortal()` for plugins only, `FAIL_ON_PROJECT_REPOS`) already match D-11. Ensure formatting passes `ktfmtCheckScripts` (`kotlinLangStyle()`).

---

### `build.gradle.kts` (config, file-I/O)

**Analog:** `build.gradle.kts` (in-place modification)

**Current top-level plugin declarations** (lines 1-5):
```kotlin
// Top-level build.gradle.kts — declares plugins & version catalog
plugins {
    id("com.android.application") version "8.6.1" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
}
```

**Phase 1 delta (D-09, D-10, `01-RESEARCH.md:279,549-557`):** Remove `org.jetbrains.kotlin.android` (incompatible with AGP 9.5.3 built-in Kotlin). Replace with version-catalog plugin aliases (`apply false`) for `android.application` (`9.5.3`), `kotlin.compose` (`2.4.21`), `kotlin.serialization` (`2.4.21`), `openapi.generator` (`7.28.0`), and `ktfmt` (`0.28.0`), formatted with 4-space `kotlinLangStyle()`.

---

### `app/build.gradle.kts` (config, transform)

**Analog:** `app/build.gradle.kts` (in-place rewrite retaining version property override convention)

**Current plugin & Android identity pattern** (lines 1-36):
```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android") version "1.9.24"
    id("org.jetbrains.kotlin.plugin.serialization") version "1.9.24"
}

android {
    namespace = "com.tgdrive.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.tgdrive.app"
        minSdk = 26
        targetSdk = 34
        versionCode = (project.findProperty("versionCode") as? String)?.toIntOrNull() ?: 1
        versionName = project.findProperty("versionName") as? String ?: "0.1.0"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    composeOptions {
        // Compose-Kotlin map: compiler 1.5.14 <-> Kotlin 1.9.24
        kotlinCompilerExtensionVersion = "1.5.14"
    }
}

kotlin {
    jvmToolchain(17)
}
```

**Current dependencies block to migrate/prune** (lines 38-56):
```kotlin
dependencies {
    // UI
    implementation("androidx.compose.ui:ui:1.6.0")
    implementation("androidx.compose.material3:material3:1.2.0")
    implementation("androidx.activity:activity-compose:1.8.2")

    // Network
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.0")

    // Secure token storage
    implementation("androidx.security:security-crypto:1.1.0")

    // Lifecycle
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")

    // QR code generation for the Telegram sign-in QR (matches teldrive's QR tab)
    implementation("com.google.zxing:core:3.5.3")
}
```

**Phase 1 delta (D-01–D-06, D-09–D-12, D-16–D-19, D-28–D-29, `01-RESEARCH.md:560-711`):**
- Preserve lines 15-16 `-PversionCode` / `-PversionName` override pattern while bumping default `versionName` to `"0.2.0"` (D-05).
- Preserve `minSdk = 26` (D-04), `JavaVersion.VERSION_17`, and `jvmToolchain(17)` (lines 23-26, 34-36).
- Remove `org.jetbrains.kotlin.android`, `composeOptions` (lines 28-31), and `androidx.security:security-crypto` (line 49, D-19). Defer `com.google.zxing:core` (cataloged for Phase 3).
- Update `namespace` and `applicationId` to `"io.github.mndl27.teldrive"` (D-01, D-02), `compileSdk { version = release(37) { minorApiLevel = 1 } }` (Pitfall 3), `targetSdk = 36` (D-04), `debug` suffixes (`".debug"`, `"-debug"`, D-03), `release { isMinifyEnabled = false }` (D-29), `buildFeatures.buildConfig = true` & `dependenciesInfo` disabled (D-06), `lint` config (D-28), `ktfmt { kotlinLangStyle() }` (D-28), `openApiGenerate` + Variant API generated-dir wiring (D-16–D-18, Pitfalls 1, 2, 6), `verifyFossDependencies` task (D-12), and `libs.*` Phase 1 dependencies (`Compose BOM`, `Navigation 3`, `Lifecycle`, `OkHttp`, `Retrofit`, `kotlinx.serialization`, `kotlinx.coroutines`, `JUnit 4`, `MockWebServer3`).

---

### `app/src/main/AndroidManifest.xml` (config, event-driven)

**Analog:** `app/src/main/AndroidManifest.xml` (in-place modification)

**Current manifest structure** (lines 1-31):
```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <!-- Network access for the teldrive API (LAN or cloudflared tunnel) -->
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />

    <application
        android:allowBackup="false"
        android:icon="@drawable/ic_launcher_foreground"
        android:label="@string/app_name"
        android:networkSecurityConfig="@xml/network_security_config"
        android:supportsRtl="true"
        android:theme="@style/Theme.Teldrive">

        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:configChanges="orientation|screenSize|keyboardHidden"
            android:label="@string/app_name"
            android:theme="@style/Theme.Teldrive"
            android:windowSoftInputMode="adjustResize">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

    </application>

</manifest>
```

**Phase 1 delta (D-07, `01-CONTEXT.md` Integration Points):** Keep permissions (lines 5-6), `allowBackup="false"`, `icon`, `label`, `networkSecurityConfig`, `supportsRtl`, `theme` (lines 9-14), and `windowSoftInputMode="adjustResize"` (line 22). Add `android:name=".TeldriveApp"` to `<application>` and remove `android:configChanges="orientation|screenSize|keyboardHidden"` (line 19) from `.MainActivity`.

---

### `README.md` (config, file-I/O)

**Analog:** `README.md` (in-place rewrite retaining section outline)

**Current structure** (lines 1-6, 28-62):
```markdown
# Teldrive Android

Companion Android app for your teldrive v1.8.3 homelab instance.
...
## Project layout
```
app/src/main/kotlin/com/tgdrive/app/
  MainActivity.kt            # Compose app: login screen ↔ files screen
  ...
```

## Building
...
### From CLI
```
cd teldrive-android
./gradlew assembleDebug
```
```

**Phase 1 delta (D-27):** Rewrite for Teldrive `v2.0.14+` (`/health/live`, `/v1/*`), permanent package `io.github.mndl27.teldrive`, new greenfield package layout (`TeldriveApp`, `core/`, `data/`, `di/`, `feature/`, `navigation/`), OpenAPI codegen (`api/teldrive.openapi.yaml`), and updated Gradle/CI commands (`./gradlew openApiGenerate ktfmtCheck lintDebug testDebugUnitTest assembleDebug verifyFossDependencies`).

---

### `app/src/debug/res/values/strings.xml` (config, file-I/O)

**Analog:** `app/src/main/res/values/strings.xml`

**Resource XML pattern** (lines 1-4):
```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">Teldrive</string>
</resources>
```

**Phase 1 delta (D-03):** Copy structure verbatim into `app/src/debug/res/values/strings.xml`, changing the string value to `Teldrive Debug` so debug and release builds install side-by-side (`io.github.mndl27.teldrive.debug` vs `io.github.mndl27.teldrive`).

---

### `.github/workflows/ci.yml` (config, event-driven)

**Analog:** `.github/workflows/android.yml` (replaced & deleted per D-31)

**Workflow trigger, SDK setup, and Gradle build pattern** (`.github/workflows/android.yml` lines 1-46):
```yaml
name: Build Teldrive Android

on:
  push:
    branches: [ main ]
  pull_request:
    branches: [ main ]

permissions:
  contents: write

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4

      - name: Setup JDK 17
        uses: actions/setup-java@v4
        with:
          java-version: '17'
          distribution: 'temurin'
          cache: gradle

      - name: Setup Android SDK
        uses: android-actions/setup-android@v3
        with:
          # Skip 'tools' (removed in cmdline-tools 16+); we only need build-tools + platform.
          packages: ''

      - name: Install platform + build tools
        run: sdkmanager "platforms;android-34" "build-tools;34.0.0"

      - name: Fix wrapper permissions
        run: chmod +x gradlew
...
      - name: Build debug APK
        run: |
          ./gradlew assembleDebug --no-daemon \
...
```

**APK output path pattern** (`.github/workflows/android.yml` line 63):
```yaml
          files: app/build/outputs/apk/debug/app-debug.apk
```

**Phase 1 delta (D-31, `01-RESEARCH.md:835-897`):**
- Keep `push`/`pull_request` on `main`, `ubuntu-latest`, Temurin JDK `17`, `android-actions/setup-android` with `packages: ""`, `chmod +x gradlew`, `--no-daemon`, and `app/build/outputs/apk/debug/app-debug.apk`.
- Add `workflow_dispatch` and `concurrency: { group: ci-${{ github.ref }}, cancel-in-progress: true }`.
- Downgrade `permissions` from `contents: write` (lines 9-10) to `contents: read` and delete `softprops/action-gh-release@v2` (lines 47-65).
- Upgrade actions (`checkout@v7`, `setup-java@v6`, `setup-android@v4`, `upload-artifact@v7`), install `"platforms;android-37.1" "build-tools;36.0.0"`, verify `gradle-wrapper.jar` SHA-256 (`621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8`), run `./gradlew openApiGenerate ktfmtCheck lintDebug testDebugUnitTest assembleDebug verifyFossDependencies --no-daemon`, and upload `app-debug-apk` + `build-reports`.

---

### `app/src/main/kotlin/io/github/mndl27/teldrive/MainActivity.kt` (component, event-driven)

**Analog:** `app/src/main/kotlin/com/tgdrive/app/MainActivity.kt` *(prototype deleted in Phase 1 per D-19)*

**Activity host entry pattern** (`com/tgdrive/app/MainActivity.kt` lines 1-6, 44, 55-60):
```kotlin
package com.tgdrive.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
...
class MainActivity : ComponentActivity() {
...
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tokenStore = TokenStore(this)
        setContent {
            MaterialTheme {
```

**What NOT to copy (replaced per D-19, D-20, D-24, D-25):** Do NOT copy lines 47-53 (`tdHost`/`tdPort`/`Json`), line 57 (`TokenStore`), line 65 (`getSharedPreferences("td_onboard", ...)`), or lines 68-86 (inline `when` screen state machine). Replace with `enableEdgeToEdge()`, `TeldriveTheme { TeldriveNavHost() }` under `package io.github.mndl27.teldrive`.

---

### `app/src/main/kotlin/io/github/mndl27/teldrive/feature/setup/ServerSetupScreen.kt` (component, event-driven)

**Analog:** `app/src/main/kotlin/com/tgdrive/app/OnboardingScreen.kt` and `MainActivity.kt` `FilesScreen` *(prototypes deleted in Phase 1 per D-19)*

**Compose screen & `Scaffold` padding pattern** (`MainActivity.kt` lines 120-128; `OnboardingScreen.kt` lines 53-73):
```kotlin
// MainActivity.kt lines 120-128: Scaffold content padding pattern
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Teldrive") },
                actions = { TextButton(onClick = onLogout) { Text("Log out") } },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
```
```kotlin
// OnboardingScreen.kt lines 53-73: Stateless layout alignment pattern (minus Context/prefs)
@Composable
fun OnboardingScreen(
    context: Context,
    onDone: () -> Unit,
) {
...
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF9F9F9))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
```

**What NOT to copy / Phase 1 delta (D-25):** Do NOT accept `Context`, touch `SharedPreferences`, or hardcode `Color(0xFF8A3819)` / `Color(0xFFF9F9F9)`. Use `Scaffold(contentWindowInsets = WindowInsets.safeDrawing)` (or `ScaffoldDefaults.contentWindowInsets`), `MaterialTheme.colorScheme`/`typography` from `TeldriveTheme`, display app name (`stringResource(R.string.app_name)` or `"Teldrive"`), `BuildConfig.VERSION_NAME`, `"Target: Teldrive v2.0.14+"`, and a Phase 2 server setup placeholder notice, plus `@Preview` / `@PreviewLightDark` functions wrapped in `TeldriveTheme`. Must never import anything from `data.remote.generated` (`ARCH-01`).

---

## Shared Patterns

### 1. Formatting & Build Script Hygiene (`ktfmtCheck` + `ktfmtCheckScripts`)
**Source:** `gradle.properties:4`, `01-RESEARCH.md:290,420-423,627-629`
**Apply to:** All `.kt` files under `app/src/main/` and `app/src/test/`, AND all `.kts` files (`build.gradle.kts`, `settings.gradle.kts`, `app/build.gradle.kts`)
```kotlin
// gradle.properties:4 already declares:
// kotlin.code.style=official

// app/build.gradle.kts:
ktfmt {
    kotlinLangStyle() // 4-space indentation, 100-col width, trailing commas
}
```
*Critical constraint:* `ktfmt-gradle:0.28.0` scans root and module `*.kts` files via `ktfmtCheckScripts`. OpenAPI outputs must stay under `app/build/generated/openapi` (covered by `ktfmt`'s default `build/` exclusion regex) and registered via `variant.sources.kotlin?.addGeneratedSourceDirectory(...)`.

### 2. App Identity, Package Isolation & Reproducible FOSS Build Rules
**Source:** `app/build.gradle.kts:15-16`, `settings.gradle.kts:9-15`, `app/src/main/AndroidManifest.xml:9`, `01-CONTEXT.md` (D-01, D-02, D-06, D-11, D-12, D-19), `01-RESEARCH.md:606-609,695-711`
**Apply to:** `settings.gradle.kts`, `app/build.gradle.kts`, `AndroidManifest.xml`, and all Kotlin packages
- **Identity:** `namespace = "io.github.mndl27.teldrive"`, `applicationId = "io.github.mndl27.teldrive"`, debug `applicationIdSuffix = ".debug"`.
- **Reproducible / FOSS flags:** `dependenciesInfo { includeInApk = false; includeInBundle = false }`, `allowBackup="false"`, `FAIL_ON_PROJECT_REPOS` with `google()` + `mavenCentral()` only, and `verifyFossDependencies` failing if `com.google.android.gms`, `com.google.firebase`, or `com.google.android.play` enter `debugRuntimeClasspath`.
- **AGP 9.5.3 Built-in Kotlin:** Never apply `org.jetbrains.kotlin.android` or `composeOptions`; declare `kotlin.compose` + `kotlin.serialization` (`2.4.21`) in root `build.gradle.kts` (`apply false`) and apply in `app/build.gradle.kts`.

### 3. Serialization, OkHttp & OpenAPI Isolation Boundary (`ARCH-01`, `ARCH-02`, D-16–D-22)
**Source:** `01-RESEARCH.md:292-308,389-400,631-680,759-806` (supersedes deleted prototype `Models.kt`, `TeldriveClient.kt`, `TokenStore.kt`)
**Apply to:** `app/build.gradle.kts` (`openApiGenerate`), `DefaultAppContainer.kt`, `DefaultAppContainerTest.kt`, `ArchitectureImportGuardTest.kt`
- **Generated package boundary:** `io.github.mndl27.teldrive.data.remote.generated` (under `app/build/generated/openapi`), omitting `**/infrastructure/ApiClient.kt` and `**/auth/**`, mapping `object`/`AnyType` -> `kotlinx.serialization.json.JsonElement` and `UUID`/`uuid`/`URI`/`uri` -> `kotlin.String`.
- **Boundary enforcement:** `feature/` and `navigation/` MUST never import `io.github.mndl27.teldrive.data.remote.generated`; no source file may import `androidx.security.crypto`.
- **Network defaults:** `Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true }`; `OkHttpClient` uses `CookieJar.NO_COOKIES`, `followRedirects(true)`, `followSslRedirects(true)`, `15s` connect / `30s` read & write timeouts, `TeldriveAndroid/<versionName>` `User-Agent`, and `BuildConfig.DEBUG`-only `HttpLoggingInterceptor` at `Level.HEADERS` redacting `Authorization`, `X-Api-Key`, `Cookie`, and `Set-Cookie`.

### 4. Retained Manifest & Android Resources
**Source:** `app/src/main/AndroidManifest.xml:5-14,22`, `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml`, `app/src/main/res/xml/network_security_config.xml`, `app/src/main/res/drawable/ic_launcher_foreground.xml`
**Apply to:** `AndroidManifest.xml`, `MainActivity.kt`, `ServerSetupScreen.kt`
```xml
<!-- app/src/main/res/xml/network_security_config.xml:1-5 -->
<?xml version="1.0" encoding="utf-8"?>
<network-security-config>
    <!-- Allow plain HTTP to the teldrive API (LAN IP or your cloudflared tunnel). -->
    <base-config cleartextTrafficPermitted="true" />
</network-security-config>
```
```xml
<!-- app/src/main/res/values/themes.xml:1-4 -->
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="Theme.Teldrive" parent="android:Theme.Material.Light.NoActionBar" />
</resources>
```
*(Keep `network_security_config.xml`, `themes.xml`, `ic_launcher_foreground.xml`, and `src/main/res/values/strings.xml` intact; Compose `TeldriveTheme` applies Material 3 Dynamic Color + light/dark fallback atop `Theme.Teldrive`.)*

## No Analog Found

Files with no close analog in the existing codebase (planner should use `01-RESEARCH.md` and `01-CONTEXT.md` patterns directly):

| File | Role | Data Flow | Reason & Research Reference |
|------|------|-----------|-----------------------------|
| `gradle/libs.versions.toml` | config | file-I/O | No Gradle version catalog exists yet (`app/build.gradle.kts` & `build.gradle.kts` inline dependency strings). Use verified MVP-0 catalog in `01-RESEARCH.md:474-544` (D-09, D-10). |
| `api/teldrive.openapi.yaml` | config | transform | No `api/` directory or OpenAPI spec exists. Vendor verbatim from `tgdrive/teldrive` tag `2.0.14` (`01-RESEARCH.md:359-365`, D-14). |
| `api/TELDRIVE_VERSION` | config | file-I/O | Greenfield provenance file (`VERSION=`, `COMMIT=`, `SOURCE_URL=`, `SHA256=`) per D-14 & `01-RESEARCH.md:359-365`. |
| `app/src/main/kotlin/io/github/mndl27/teldrive/TeldriveApp.kt` | provider | event-driven | No `Application` subclass exists (`AndroidManifest.xml` had no `android:name`). Owns `container: AppContainer` + debug `StrictMode` (`01-RESEARCH.md:302`, D-21, D-23). |
| `app/src/main/kotlin/io/github/mndl27/teldrive/core/dispatchers/DispatcherProvider.kt` | provider | event-driven | Prototype hardcoded `Dispatchers.IO` (`QrLogin.kt:57`). Define `DispatcherProvider` (`io`/`default`/`main`) + `DefaultDispatcherProvider` per D-21 & `01-RESEARCH.md:257`. |
| `app/src/main/kotlin/io/github/mndl27/teldrive/core/network/NetworkConfig.kt` | config | request-response | Minimal Phase 1 network constants (`PLACEHOLDER_BASE_URL`, timeouts, redacted header names) per D-22 & `01-RESEARCH.md:258` (supersedes inline timeouts in `TeldriveClient.kt:21-24`). |
| `app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Color.kt` | config | transform | Prototype `OnboardingScreen.kt:40-43` used 4 legacy rust-hex constants. Define Teldrive cloud-blue/teal Material 3 light/dark palette tokens per D-25 & `01-RESEARCH.md:260`. |
| `app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Type.kt` | config | transform | Prototype used inline `fontSize` calls. Define Material 3 `Typography` object per `01-RESEARCH.md:262`. |
| `app/src/main/kotlin/io/github/mndl27/teldrive/core/ui/theme/Theme.kt` | component | event-driven | Prototype `MainActivity.kt:59` used bare `MaterialTheme {}`. Define `TeldriveTheme` (`isSystemInDarkTheme()`, Android 12+ `dynamicLightColorScheme`/`dynamicDarkColorScheme`, fallback palette) per D-25. |
| `app/src/main/kotlin/io/github/mndl27/teldrive/di/AppContainer.kt` | provider | request-response | Manual DI interface (`json`, `baseOkHttpClient`, `dispatchers`, `createRetrofit(baseUrl)`) per D-21 & `01-RESEARCH.md:300-308`. |
| `app/src/main/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainer.kt` | provider | request-response | Manual DI implementation configuring `Json`, `OkHttpClient` (`NO_COOKIES`, timeouts, `User-Agent`, debug `HttpLoggingInterceptor`), and `Retrofit` + `asConverterFactory` per D-21, D-22 & `01-RESEARCH.md:759-806`. |
| `app/src/main/kotlin/io/github/mndl27/teldrive/navigation/AppRoute.kt` | route | event-driven | No Navigation library in prototype. Define `@Serializable sealed interface AppRoute : NavKey` (`Setup`, `Login`, `Files`) per D-24 & `01-RESEARCH.md:730-735`. |
| `app/src/main/kotlin/io/github/mndl27/teldrive/navigation/TeldriveNavHost.kt` | component | event-driven | Prototype used `when` block in `MainActivity.kt:68-86`. Implement Navigation 3 `1.2.2` `rememberNavBackStack` + `NavDisplay` + `SaveableStateHolder` & `ViewModelStore` decorators per D-24 & `01-RESEARCH.md:310-316,737-756`. |
| `app/src/test/kotlin/io/github/mndl27/teldrive/di/DefaultAppContainerTest.kt` | test | request-response | Zero tests exist under `app/src/test/`. Pure-JVM JUnit 4 + `kotlinx-coroutines-test` + `MockWebServer3` (`mockwebserver3.*`) test covering `Json` config & generated OpenAPI Retrofit/DTO round-trip per D-30 & `01-RESEARCH.md:808-831`. |
| `app/src/test/kotlin/io/github/mndl27/teldrive/architecture/ArchitectureImportGuardTest.kt` | test | file-I/O | Zero tests exist under `app/src/test/`. Pure-JVM source scanner failing if `feature/` or `navigation/` imports `data.remote.generated` (`ARCH-01`) or any `.kt` file imports `androidx.security.crypto` (`ARCH-02`) per D-30 & `01-RESEARCH.md:984`. |

## Deletions & Retained Assets

### Tracked Files to Delete in Phase 1 (8 files, per D-19 & D-31)
- `.github/workflows/android.yml` *(replaced by `.github/workflows/ci.yml`)*
- `app/src/main/kotlin/com/tgdrive/app/MainActivity.kt`
- `app/src/main/kotlin/com/tgdrive/app/OnboardingScreen.kt`
- `app/src/main/kotlin/com/tgdrive/app/api/TeldriveClient.kt`
- `app/src/main/kotlin/com/tgdrive/app/auth/QrLogin.kt`
- `app/src/main/kotlin/com/tgdrive/app/auth/QrLoginScreen.kt`
- `app/src/main/kotlin/com/tgdrive/app/auth/TokenStore.kt` *(removes `EncryptedSharedPreferences` / `androidx.security.crypto`)*
- `app/src/main/kotlin/com/tgdrive/app/data/Models.kt`

### Tracked Files Verified Retained As-Is (5 files)
- `.gitignore` *(lines 3, 4, 7 already ignore `build/` including `app/build/generated/openapi`, preserve `!gradle/wrapper/gradle-wrapper.jar`, and ignore `/local.properties`)*
- `app/src/main/res/values/strings.xml` *(release `app_name = "Teldrive"`)*
- `app/src/main/res/values/themes.xml` *(`Theme.Teldrive` platform style)*
- `app/src/main/res/xml/network_security_config.xml` *(`cleartextTrafficPermitted="true"`)*
- `app/src/main/res/drawable/ic_launcher_foreground.xml` *(launcher vector drawable)*

## Metadata

**Analog search scope:** All 37 git-tracked files in `/home/protik/projects/teldrive-android` (`git ls-files`)
**Files scanned:** 21 source/config/resource/planning files read directly (`build.gradle.kts`, `app/build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradle/wrapper/gradle-wrapper.properties`, `gradlew`, `.gitignore`, `.github/workflows/android.yml`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml`, `app/src/main/res/xml/network_security_config.xml`, `app/src/main/res/drawable/ic_launcher_foreground.xml`, `README.md`, 7 prototype `.kt` files under `app/src/main/kotlin/com/tgdrive/app/`, plus `01-CONTEXT.md`, `01-RESEARCH.md`, `01-VALIDATION.md`, `teldrive_android_implementation_plan.md`)
**Pattern extraction date:** 2026-12-03
