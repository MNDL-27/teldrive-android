// app/build.gradle.kts — permanent application identity, provenance-gated OpenAPI
// generation and the Wave 2 verification gates.
//
// AGP 9.5.3 ships built-in Kotlin, so the legacy standalone Android-Kotlin
// plugin is never applied and the Compose compiler extension is configured
// through the Compose Gradle plugin (D-10). The generated Retrofit client lives
// under `app/build/generated/openapi` and is registered with the Variant API so
// it is compiled before Kotlin compilation and lint (D-16, D-18).

import java.security.MessageDigest
import org.openapitools.generator.gradle.plugin.tasks.GenerateTask

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.openapi.generator)
    alias(libs.plugins.ktfmt)
}

// --- Pinned upstream Teldrive contract (D-14, D-17) -------------------------------
val teldriveSpec = rootProject.layout.projectDirectory.file("api/teldrive.openapi.yaml")
val teldriveProvenance = rootProject.layout.projectDirectory.file("api/TELDRIVE_VERSION")

val teldriveSpecSha256 = "bdfcb3cac77bef311ac143a25b4c01bc2f93bdeceaad72b9cbdf337f6e392060"
val teldriveVersion = "2.0.14"
val teldriveCommit = "a7c3e59f979e20a1d01bb3be77f5a7e96a9b7dc7"
val teldriveSourceUrl =
    "https://raw.githubusercontent.com/tgdrive/teldrive/a7c3e59f979e20a1d01bb3be77f5a7e96a9b7dc7/openapi/teldrive.openapi.yaml"

// --- Generated source layout (D-16) ------------------------------------------------
val openApiGeneratedRoot = layout.buildDirectory.dir("generated/openapi")
val generatedPackage = "io.github.mndl27.teldrive.data.remote.generated"
val prereleaseBuildNumber =
    providers.gradleProperty("prereleaseBuildNumber").map(String::toInt).orNull

android {
    namespace = "io.github.mndl27.teldrive"

    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "io.github.mndl27.teldrive"
        minSdk = 26
        targetSdk = 36
        buildConfigField("String", "MIN_TELDRIVE_VERSION", "\"$teldriveVersion\"")
        versionCode =
            prereleaseBuildNumber
                ?: (project.findProperty("versionCode") as? String)?.toIntOrNull()
                ?: 1
        versionName = project.findProperty("versionName") as? String ?: "0.2.0"
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = prereleaseBuildNumber?.let { ".$it-debug" } ?: "-debug"
            enableUnitTestCoverage = true
        }
        release { isMinifyEnabled = false }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        disable += setOf("GradleDependency", "NewerVersionAvailable")
    }
}

kotlin { jvmToolchain(17) }

ktfmt { kotlinLangStyle() }

// --- OpenAPI generation (D-14, D-16, D-17, D-18) ---------------------------------
openApiGenerate {
    generatorName.set("kotlin")
    library.set("jvm-retrofit2")
    inputSpec.set(teldriveSpec)
    outputDir.set(layout.buildDirectory.dir("generated/openapi"))
    packageName.set(generatedPackage)
    apiPackage.set("$generatedPackage.api")
    modelPackage.set("$generatedPackage.model")
    invokerPackage.set("$generatedPackage.infrastructure")
    // D-17: OpenAPI Generator 7.28.0 rejects `info.summary` in the verbatim
    // upstream document. The exception is only valid for the pinned digest that
    // `verifyTeldriveOpenApi` enforces before this task runs.
    // `skipValidateSpec` is the effective switch: the plugin applies
    // `setValidateSpec(!skipValidateSpec)` after `setValidateSpec(validateSpec)`,
    // so both flags have to agree.
    validateSpec.set(false)
    skipValidateSpec.set(true)
    strictSpec.set(false)
    generateApiTests.set(false)
    generateModelTests.set(false)
    generateApiDocumentation.set(false)
    generateModelDocumentation.set(false)
    cleanupOutput.set(true)
    configOptions.set(
        mapOf(
            "serializationLibrary" to "kotlinx_serialization",
            "useCoroutines" to "true",
            "dateLibrary" to "string",
            "enumPropertyNaming" to "UPPERCASE",
            "omitGradleWrapper" to "true",
        ),
    )
    typeMappings.set(
        mapOf(
            "object" to "kotlinx.serialization.json.JsonElement",
            "AnyType" to "kotlinx.serialization.json.JsonElement",
            "UUID" to "kotlin.String",
            "uuid" to "kotlin.String",
            "URI" to "kotlin.String",
            "uri" to "kotlin.String",
        ),
    )
    importMappings.set(
        mapOf("kotlinx.serialization.json.JsonElement" to "kotlinx.serialization.json.JsonElement"),
    )
    openapiGeneratorIgnoreList.set(
        listOf(
            "**/infrastructure/ApiClient.kt",
            "**/auth/**",
            "**/api/PublicSharesApi.kt",
            "README.md",
            "build.gradle",
            "settings.gradle",
            "proguard-rules.pro",
        ),
    )
}

// --- Provenance gate for the vendored contract (D-14, D-17) ----------------------
val verifyTeldriveOpenApi =
    tasks.register("verifyTeldriveOpenApi") {
        group = "verification"
        description = "Verifies the pinned Teldrive OpenAPI spec bytes and provenance."
        inputs.file(teldriveSpec).withPropertyName("teldriveOpenApiSpec")
        inputs.file(teldriveProvenance).withPropertyName("teldriveProvenance")
        doLast {
            val digest = MessageDigest.getInstance("SHA-256")
            teldriveSpec.asFile.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            }
            val actualSha256 =
                digest.digest().joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
            check(actualSha256 == teldriveSpecSha256) {
                "Teldrive OpenAPI spec SHA-256 mismatch. Expected $teldriveSpecSha256 but was " +
                    "$actualSha256. Refusing to generate a client from unreviewed bytes."
            }
            val provenance =
                teldriveProvenance.asFile
                    .readLines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && !it.startsWith("#") }
                    .associate { line -> line.substringBefore('=') to line.substringAfter('=') }
            check(provenance["VERSION"] == teldriveVersion) {
                "Teldrive provenance VERSION mismatch. Expected $teldriveVersion but was " +
                    "${provenance["VERSION"]}."
            }
            check(provenance["COMMIT"] == teldriveCommit) {
                "Teldrive provenance COMMIT mismatch. Expected $teldriveCommit but was " +
                    "${provenance["COMMIT"]}."
            }
            check(provenance["SOURCE_URL"] == teldriveSourceUrl) {
                "Teldrive provenance SOURCE_URL mismatch. Expected $teldriveSourceUrl but was " +
                    "${provenance["SOURCE_URL"]}."
            }
            check(provenance["SHA256"] == teldriveSpecSha256) {
                "Teldrive provenance SHA256 mismatch. Expected $teldriveSpecSha256 but was " +
                    "${provenance["SHA256"]}."
            }
            logger.lifecycle(
                "Teldrive OpenAPI spec verified: ${provenance["VERSION"]} ($actualSha256)",
            )
        }
    }

tasks.named("openApiGenerate") { dependsOn(verifyTeldriveOpenApi) }

// --- Register the generated Kotlin with AGP (D-16, D-18) --------------------------
androidComponents {
    onVariants { variant ->
        val openApiTask = tasks.named<GenerateTask>("openApiGenerate")
        variant.sources.kotlin?.addGeneratedSourceDirectory(openApiTask, GenerateTask::outputDir)
    }
}

// --- Compiled generated-client gate (Wave 2 CI proof) -----------------------------
val verifyGeneratedOpenApiDebug =
    tasks.register("verifyGeneratedOpenApiDebug") {
        group = "verification"
        description =
            "Verifies that the generated OpenAPI client was compiled into the debug variant."
        dependsOn("compileDebugKotlin")
        doLast {
            val compileTask = tasks.getByName("compileDebugKotlin")
            val classRoots = compileTask.outputs.files.files.filter { it.isDirectory }
            val expectedClasses =
                listOf(
                    "io/github/mndl27/teldrive/data/remote/generated/api/SystemApi.class",
                    "io/github/mndl27/teldrive/data/remote/generated/api/FilesApi.class",
                    "io/github/mndl27/teldrive/data/remote/generated/model/HealthStatus.class",
                )
            val missing = expectedClasses.filter { relative ->
                classRoots.none { root -> root.resolve(relative).isFile }
            }
            check(missing.isEmpty()) {
                "Generated OpenAPI classes were not found in the compileDebugKotlin outputs. " +
                    "Missing: $missing. Inspected roots: $classRoots"
            }
            val generatedRoot = openApiGeneratedRoot.get().asFile
            val generatedFiles = generatedRoot.walkTopDown().filter { it.isFile }.toList()
            val forbiddenFiles = generatedFiles.filter {
                it.name == "PublicSharesApi.kt" || it.name == "ApiClient.kt"
            }
            check(forbiddenFiles.isEmpty()) {
                "Excluded OpenAPI sources were generated: $forbiddenFiles"
            }
            val forbiddenDirectories =
                generatedRoot.walkTopDown().filter { it.isDirectory && it.name == "auth" }.toList()
            check(forbiddenDirectories.isEmpty()) {
                "The generated auth/ wrapper directory was not excluded: $forbiddenDirectories"
            }
            logger.lifecycle("OPENAPI_KOTLIN_COMPILED")
        }
    }

// --- FOSS runtime dependency gate (D-12) ------------------------------------------
val verifyFossDependencies =
    tasks.register("verifyFossDependencies") {
        group = "verification"
        description =
            "Fails when Google Play Services, Firebase or Play modules enter the runtime classpaths."
        val runtimeClasspaths =
            listOf("debugRuntimeClasspath", "releaseRuntimeClasspath").map {
                configurations.named(it)
            }
        doLast {
            val forbiddenPrefixes =
                listOf("com.google.android.gms", "com.google.firebase", "com.google.android.play")
            val offenders = mutableListOf<String>()
            runtimeClasspaths.forEach { provider ->
                val configuration = provider.get()
                configuration.resolvedConfiguration.resolvedArtifacts.forEach { artifact ->
                    val id = artifact.moduleVersion.id
                    val isForbidden = forbiddenPrefixes.any { prefix ->
                        id.group == prefix || id.group.startsWith("$prefix.")
                    }
                    if (isForbidden) {
                        offenders += "${configuration.name} -> ${id.group}:${id.name}:${id.version}"
                    }
                }
            }
            check(offenders.isEmpty()) {
                "Forbidden non-FOSS runtime dependencies detected: $offenders"
            }
        }
    }

// Local unit tests have no Android AssetManager. Run the matching OkHttp JVM
// artifact so same-domain redirect tests can use its classpath suffix database.
val okHttpJvmForUnitTests =
    configurations.create("okHttpJvmForUnitTests") {
        isCanBeConsumed = false
        isTransitive = false
    }

androidComponents.onVariants { variant ->
    variant.hostTests.values.forEach { hostTest ->
        hostTest.configureTestTask { test ->
            test.classpath = files(okHttpJvmForUnitTests) + test.classpath
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.zxing.core)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.datastore.tink)
    implementation(libs.tink.android)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver3)
    testImplementation(libs.okhttp.tls)
    add(
        okHttpJvmForUnitTests.name,
        "com.squareup.okhttp3:okhttp-jvm:${libs.versions.okhttp.get()}@jar",
    )
}
