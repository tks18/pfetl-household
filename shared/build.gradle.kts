import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.sqldelight)
    alias(libs.plugins.ktlint)
}

kotlin {
    jvm {
        compilerOptions {
            jvmTarget = JvmTarget.JVM_17
        }
    }
    android {
        namespace = "io.github.tks18.pfetl.household.shared"
        compileSdk =
            libs.versions.android.compileSdk
                .get()
                .toInt()
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_17
        }
        withHostTest {}
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }
    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.sqldelight.runtime)
            implementation(libs.sqldelight.coroutines.extensions)
        }
        androidMain.dependencies {
            implementation(libs.sqldelight.android.driver)
        }
        jvmMain.dependencies {
            implementation(libs.sqldelight.sqlite.driver)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        jvmTest.dependencies {
            implementation(libs.junit)
            implementation(libs.sqldelight.sqlite.driver)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
            implementation(libs.sqldelight.sqlite.driver)
        }
        getByName("androidDeviceTest").dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.androidx.testExt.junit)
            implementation(libs.androidx.testRunner)
        }
    }
}

sqldelight {
    databases {
        create("HouseholdDatabase") {
            packageName.set("io.github.tks18.pfetl.household.infrastructure.database.household.generated")
            srcDirs.setFrom("src/commonMain/sqldelight/household")
            schemaOutputDirectory.set(file("src/commonMain/sqldelight/household/schemas"))
            verifyMigrations.set(true)
        }
        create("EvidenceDatabase") {
            packageName.set("io.github.tks18.pfetl.household.infrastructure.database.evidence.generated")
            srcDirs.setFrom("src/commonMain/sqldelight/evidence")
            schemaOutputDirectory.set(file("src/commonMain/sqldelight/evidence/schemas"))
            verifyMigrations.set(true)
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
