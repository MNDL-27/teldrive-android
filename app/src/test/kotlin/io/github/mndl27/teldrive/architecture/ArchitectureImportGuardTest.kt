package io.github.mndl27.teldrive.architecture

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Mechanical boundary guard for the handwritten application sources (`ARCH-01`, `ARCH-02`).
 *
 * The guard is fail-closed: it resolves the real application source tree, fails when that tree
 * cannot be found, and only tolerates a generated-type reference inside the `data/` package where
 * the generated DTOs are mapped onto the immutable domain models.
 */
class ArchitectureImportGuardTest {

    @Test
    fun theScanCoversTheMandatoryApplicationSources() {
        val sourceRoot = resolveAppSourceRoot()
        val sources = productionSources(sourceRoot)

        assertTrue(
            "MainActivity.kt was not scanned",
            sources.any { it.name == "MainActivity.kt" },
        )
        assertTrue(
            "TeldriveApp.kt was not scanned",
            sources.any { it.name == "TeldriveApp.kt" },
        )
        assertTrue(
            "The core/ui tree was not scanned",
            sources.any { it.relativeTo(sourceRoot).invariantSeparatorsPath.contains("/core/ui/") },
        )
        assertTrue(
            "The feature tree was not scanned",
            sources.any { it.relativeTo(sourceRoot).invariantSeparatorsPath.contains("/feature/") },
        )
        assertTrue(
            "The navigation tree was not scanned",
            sources.any {
                it.relativeTo(sourceRoot).invariantSeparatorsPath.contains("/navigation/")
            },
        )
    }

    @Test
    fun handwrittenSourcesOutsideDataNeverReferenceGeneratedTypes() {
        val sourceRoot = resolveAppSourceRoot()
        val offenders =
            productionSources(sourceRoot)
                .filterNot { isInsideDataPackage(it, sourceRoot) }
                .filter { it.readText().contains(GENERATED_PACKAGE_MARKER) }

        assertEquals(
            "Generated OpenAPI types must not be referenced outside the data/ package:\n" +
                offenders.joinToString(separator = "\n") { it.relativeTo(sourceRoot).path },
            emptyList<File>(),
            offenders,
        )
    }

    @Test
    fun productionSourcesNeverUseDeprecatedEncryptedPreferences() {
        val sourceRoot = resolveAppSourceRoot()
        val offenders =
            productionSources(sourceRoot).filter { file ->
                val text = file.readText()
                text.contains(DEPRECATED_CRYPTO_PACKAGE) || text.contains(DEPRECATED_CRYPTO_CLASS)
            }

        assertEquals(
            "Deprecated androidx.security.crypto usage is not allowed:\n" +
                offenders.joinToString(separator = "\n") { it.relativeTo(sourceRoot).path },
            emptyList<File>(),
            offenders,
        )
    }

    private fun isInsideDataPackage(file: File, sourceRoot: File): Boolean =
        file.relativeTo(sourceRoot).invariantSeparatorsPath.contains(DATA_PACKAGE_PATH)

    private fun productionSources(sourceRoot: File): List<File> =
        PRODUCTION_SOURCE_SETS.flatMap { sourceSet ->
            val sourceSetDirectory = File(sourceRoot, sourceSet)
            if (!sourceSetDirectory.isDirectory) {
                emptyList()
            } else {
                sourceSetDirectory
                    .walkTopDown()
                    .filter { it.isFile && it.extension in HANDWRITTEN_EXTENSIONS }
                    .toList()
            }
        }

    private fun resolveAppSourceRoot(): File {
        val searchRoots = generateSequence(File("").absoluteFile) { it.parentFile }.toList()
        val candidates = searchRoots.flatMap { root ->
            listOf(File(root, "app/src"), File(root, "src"))
        }
        val sourceRoot = candidates.firstOrNull { candidate ->
            File(candidate, "main").isDirectory &&
                (File(candidate, "main/kotlin").isDirectory ||
                    File(candidate, "main/java").isDirectory)
        }
        checkNotNull(sourceRoot) {
            "Unable to resolve the application source root. Expected 'app/src' below the repository " +
                "root or 'src' inside the app module."
        }
        return sourceRoot
    }

    private companion object {
        const val GENERATED_PACKAGE_MARKER = "data.remote.generated"
        const val DATA_PACKAGE_PATH = "/io/github/mndl27/teldrive/data/"
        const val DEPRECATED_CRYPTO_PACKAGE = "androidx.security.crypto"
        const val DEPRECATED_CRYPTO_CLASS = "EncryptedSharedPreferences"

        val PRODUCTION_SOURCE_SETS = listOf("main", "debug", "release")
        val HANDWRITTEN_EXTENSIONS = setOf("kt", "java")
    }
}
