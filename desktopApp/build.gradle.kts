import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.ktlint)
}

abstract class GenerateDesktopBuildConfigTask : DefaultTask() {
    @get:Input
    abstract val versionName: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val packageDir = outputDir.get().asFile.resolve("io/github/tks18/pfetl/household/desktop")
        packageDir.mkdirs()
        val escapedVersion = versionName.get().replace("\"", "\\\"")
        packageDir.resolve("DesktopBuildConfig.kt").writeText(
            """
            package io.github.tks18.pfetl.household.desktop

            internal object DesktopBuildConfig {
                const val VERSION_NAME: String = "$escapedVersion"
            }
            """.trimIndent() + "\n",
        )
    }
}

val centralVersionName: String = providers.gradleProperty("VERSION_NAME").get()
val desktopPackageVersion: String = centralVersionName.substringBefore("-").ifBlank { "0.1.0" }
val generatedBuildConfigDir = layout.buildDirectory.dir("generated/pfetl/desktop/kotlin")

val generateDesktopBuildConfig =
    tasks.register<GenerateDesktopBuildConfigTask>("generateDesktopBuildConfig") {
        versionName.set(centralVersionName)
        outputDir.set(generatedBuildConfigDir)
    }

kotlin {
    jvm {
        compilerOptions {
            jvmTarget = JvmTarget.JVM_17
        }
    }
    sourceSets {
        jvmMain {
            kotlin.srcDir(generateDesktopBuildConfig.map { it.outputDir })
            dependencies {
                implementation(project(":shared"))
                implementation(libs.compose.runtime)
                implementation(libs.compose.foundation)
                implementation(libs.compose.material3)
                implementation(libs.compose.materialIconsExtended)
                implementation(libs.compose.ui)
                implementation(libs.compose.uiToolingPreview)
                implementation(libs.kotlinx.coroutinesSwing)
            }
        }
        jvmTest {
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.junit)
                implementation(libs.compose.uiTestJunit4)
            }
        }
    }
}

ktlint {
    filter {
        exclude { element ->
            element.file.path
                .replace('\\', '/')
                .contains("/build/generated/")
        }
    }
}

compose.desktop {
    application {
        mainClass = "io.github.tks18.pfetl.household.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Deb, TargetFormat.Dmg)
            packageName = "PFETL Household"
            packageVersion = desktopPackageVersion
            windows {
                iconFile.set(project.file("icons/pfetl-household.ico"))
            }
            linux {
                iconFile.set(project.file("icons/pfetl-household.png"))
            }
        }
    }
}
