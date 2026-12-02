package io.github.tks18.pfetl.household.architecture

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class SourceBoundaryArchitectureTest {
    @Test
    fun sharedCommonMainHasNoAndroidComposeOrJavaUiDependencies() {
        val repoRoot = findRepositoryRoot()
        val sharedBuildFile = File(repoRoot, "shared/build.gradle.kts")
        val sharedBuildText = sharedBuildFile.readText()

        assertTrue(
            !sharedBuildText.contains("compose") && !sharedBuildText.contains("androidApplication"),
            "shared/build.gradle.kts must remain free of Compose and Android application dependencies.",
        )

        val commonMainDir = File(repoRoot, "shared/src/commonMain/kotlin")
        val forbiddenCommonImports =
            listOf(
                "import androidx.compose.",
                "import android.",
                "import androidx.",
                "import java.",
                "import javax.",
            )
        val forbiddenPatterns =
            listOf(
                "GlobalScope",
                "runBlocking",
                "!!",
                "ServiceLocator",
            )

        val kotlinFiles = commonMainDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue(kotlinFiles.isNotEmpty(), "Expected Kotlin files inside shared/src/commonMain/kotlin.")

        for (file in kotlinFiles) {
            val content = file.readText()
            val normalizedPath = file.relativeTo(repoRoot).path.replace('\\', '/')

            for (forbiddenImport in forbiddenCommonImports) {
                assertTrue(
                    !content.contains(forbiddenImport),
                    "$normalizedPath must not contain platform/UI import '$forbiddenImport'.",
                )
            }
            for (forbiddenPattern in forbiddenPatterns) {
                assertTrue(
                    !content.contains(forbiddenPattern),
                    "$normalizedPath must not contain forbidden pattern '$forbiddenPattern'.",
                )
            }

            if (normalizedPath.contains("/domain/")) {
                val forbiddenDomainImports =
                    listOf(
                        "import app.cash.sqldelight.",
                        "import io.github.tks18.pfetl.household.platform.",
                    )
                for (forbiddenDomainImport in forbiddenDomainImports) {
                    assertTrue(
                        !content.contains(forbiddenDomainImport),
                        "Domain file $normalizedPath must not depend on '$forbiddenDomainImport'.",
                    )
                }
            }
        }
    }

    @Test
    fun desktopAppDoesNotDependOnAndroidWriterOrMutationPackages() {
        val repoRoot = findRepositoryRoot()
        val desktopBuildText = File(repoRoot, "desktopApp/build.gradle.kts").readText()
        assertTrue(
            !desktopBuildText.contains("project(\":androidApp\")") && !desktopBuildText.contains("androidApplication"),
            "desktopApp/build.gradle.kts must never depend on androidApp.",
        )

        val desktopMainDir = File(repoRoot, "desktopApp/src/jvmMain/kotlin")
        val forbiddenDesktopRefs =
            listOf(
                "io.github.tks18.pfetl.household.android",
                "AndroidAppGraph",
                "HouseholdApplication",
                ".automation.",
                ".backup.",
                ".drive.",
                "WriteRepository",
                "MutationUseCase",
            )

        val kotlinFiles = desktopMainDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue(kotlinFiles.isNotEmpty(), "Expected Kotlin files inside desktopApp/src/jvmMain/kotlin.")

        for (file in kotlinFiles) {
            val content = file.readText()
            val normalizedPath = file.relativeTo(repoRoot).path.replace('\\', '/')
            for (forbiddenRef in forbiddenDesktopRefs) {
                assertTrue(
                    !content.contains(forbiddenRef),
                    "Read-only desktop file $normalizedPath must not reference '$forbiddenRef'.",
                )
            }
        }
    }

    private fun findRepositoryRoot(): File {
        var current: File? = File(".").canonicalFile
        while (current != null) {
            val hasSettings = File(current, "settings.gradle.kts").exists()
            val hasShared = File(current, "shared/build.gradle.kts").exists()
            val hasDesktop = File(current, "desktopApp/build.gradle.kts").exists()
            if (hasSettings && hasShared && hasDesktop) {
                return current
            }
            current = current.parentFile
        }
        error("Could not locate PFETL Household repository root from working directory.")
    }
}
