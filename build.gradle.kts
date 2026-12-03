plugins {
    // Loaded once in root classloader for subprojects
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidMultiplatformLibrary) apply false
    alias(libs.plugins.androidTest) apply false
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
        ":benchmark:compileBenchmarkKotlin",
    )
}

tasks.register("verifyFull") {
    group = "verification"
    description = "Full verification gate: verifyFast plus debug/desktop/benchmark artifact assembly."
    dependsOn(
        "verifyFast",
        ":androidApp:assembleDebug",
        ":desktopApp:jvmJar",
        ":benchmark:assemble",
    )
    doLast {
        logger.lifecycle("verifyFull: core build and unit verification passed. Instrumented/migration suites activate in their owning phases.")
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

tasks.register("verifyPerformance") {
    group = "verification"
    description = "Performance verification gate: builds benchmark APK and runs Macrobenchmark when harness is active."
    dependsOn(
        ":benchmark:assemble",
    )
    doLast {
        logger.lifecycle("verifyPerformance: Macrobenchmark execution activates in Phase 013 on a connected target device.")
    }
}
