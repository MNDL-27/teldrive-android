// Top-level build.gradle.kts — declares plugins & version catalog
//
// AGP 9.5.3 enables built-in Kotlin by default and bundles KGP 2.2.10, so the
// legacy standalone Android-Kotlin plugin must never be applied (D-10). Kotlin
// alignment is achieved through the Compose and Serialization compiler plugins
// at 2.4.21. Root `ktfmt` keeps every `*.kts` script in `kotlinLangStyle()` so
// `:ktfmtCheckScripts` passes (D-28).
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.openapi.generator) apply false
    alias(libs.plugins.ktfmt)
}

ktfmt {
    kotlinLangStyle()
}
