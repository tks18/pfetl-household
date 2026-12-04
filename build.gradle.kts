plugins {
    // Loaded once in root classloader for subprojects
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidMultiplatformLibrary) apply false
    alias(libs.plugins.androidTest) apply false
    alias(libs.plugins.androidx.baselineprofile) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.sqldelight) apply false
}

tasks.register("verifyFast") {
    group = "verification"
    description = "Fast verification gate: static checks, shared unit tests, and compilation of all modules."
    dependsOn(
        ":shared:ktlintCheck",
        ":shared:verifyCommonMainHouseholdDatabaseMigration",
        ":shared:verifyCommonMainEvidenceDatabaseMigration",
        ":androidApp:ktlintCheck",
        ":desktopApp:ktlintCheck",
        ":benchmark:ktlintCheck",
        ":shared:jvmTest",
        ":shared:testAndroidHostTest",
        ":desktopApp:jvmTest",
        ":androidApp:testDebugUnitTest",
        ":androidApp:compileDebugKotlin",
        ":androidApp:compileDebugScreenshotTestKotlin",
        ":desktopApp:compileKotlinJvm",
        ":benchmark:compileBenchmarkReleaseKotlin",
        ":benchmark:compileNonMinifiedReleaseKotlin",
    )
}

tasks.register("verifyFull") {
    group = "verification"
    description = "Full verification gate: verifyFast plus debug/desktop/benchmark artifact assembly and migration verification."
    dependsOn(
        "verifyFast",
        ":shared:verifyCommonMainHouseholdDatabaseMigration",
        ":shared:verifyCommonMainEvidenceDatabaseMigration",
        ":androidApp:assembleDebug",
        ":desktopApp:jvmJar",
        ":benchmark:assemble",
    )
    doLast {
        logger.lifecycle("verifyFull: core build, unit verification, and SQLDelight migration checks passed.")
    }
}

tasks.register("verifyVisual") {
    group = "verification"
    description = "Visual verification gate: compiles UI entry points and verifies screenshot regressions without modifying references."
    dependsOn(
        ":androidApp:compileDebugKotlin",
        ":desktopApp:compileKotlinJvm",
        ":androidApp:testDebugScreenshotTestDefaultTestSuite",
    )
}

tasks.register("updateVisualReferences") {
    group = "verification"
    description = "Explicit developer-only command to intentionally record or update reviewed screenshot golden references."
    dependsOn(":androidApp:updateDebugScreenshotTestDefaultTestSuite")
}

tasks.register("generateBaselineProfiles") {
    group = "verification"
    description = "Generates Baseline Profiles on a connected Android device/emulator into androidApp/src/release/generated/baselineProfiles."
    dependsOn(":androidApp:generateReleaseBaselineProfile")
}

tasks.register("verifyPerformance") {
    group = "verification"
    description =
        "Performance verification gate: compiles and assembles the benchmark harness and compiles the app Baseline Profile (live device Macrobenchmarks run manually via :benchmark:connectedBenchmarkReleaseAndroidTest)."
    dependsOn(
        ":benchmark:ktlintCheck",
        ":benchmark:compileBenchmarkReleaseKotlin",
        ":benchmark:compileNonMinifiedReleaseKotlin",
        ":benchmark:assemble",
        ":androidApp:compileBenchmarkReleaseArtProfile",
    )
    doLast {
        logger.lifecycle(
            "verifyPerformance: benchmark compilation, APK assembly, and Baseline Profile compilation passed. " +
                "Run :benchmark:connectedBenchmarkReleaseAndroidTest manually on a connected device/emulator for live Macrobenchmark execution.",
        )
    }
}
