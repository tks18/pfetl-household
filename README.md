# PFETL Household

PFETL Household is a Kotlin Multiplatform household-finance application with an authoritative Android product (`androidApp`), a read-only Windows desktop companion (`desktopApp`), a UI-free shared business/data core (`shared`), and an Android Macrobenchmark/Baseline Profile suite (`benchmark`).

## Module Topology

- `:shared` — UI-free Kotlin Multiplatform library (`commonMain`, `androidMain`, `jvmMain`) owning domain contracts, financial rules, and persistence boundaries.
- `:androidApp` — Authoritative Android Jetpack Compose (Material 3) application (`io.github.tks18.pfetl.household`).
- `:desktopApp` — Read-only Windows Compose Multiplatform Desktop companion (`io.github.tks18.pfetl.household.desktop`).
- `:benchmark` — Android Macrobenchmark and Baseline Profile module targeting `:androidApp`.

## Local Development Environment (Windows)

- **Gradle Wrapper:** `9.9.3` (always invoke `.\gradlew.bat` on Windows; do not rely on a global Gradle install)
- **JDK:** Java 21 daemon toolchain (`gradle/gradle-daemon-jvm.properties`, Azul Zulu 21 auto-provisioned via Foojay) with `JVM_17` bytecode target
- **Kotlin / AGP:** Kotlin `2.4.21`, Android Gradle Plugin `9.5.3`
- **Android SDK:** `compileSdk = 37.1`, `targetSdk = 37`, `minSdk = 29`
- **Local SDK Config:** Ensure `local.properties` sets `sdk.dir` (for example `C\:\\Users\\<user>\\AppData\\Local\\Android\\Sdk`)

## Verification & Run Commands

```powershell
# Fast verification gate (ktlint + shared/app unit tests + module compilation)
.\gradlew.bat verifyFast

# Full verification gate (verifyFast + debug APK, desktop JAR, benchmark APK assembly)
.\gradlew.bat verifyFull

# Visual regression gate (compares against reviewed goldens; never mutates references)
.\gradlew.bat verifyVisual

# Explicitly record/update reviewed golden reference PNGs (developer-only; never for verification)
.\gradlew.bat updateVisualReferences

# Performance gate (compiles/assembles benchmark harness and app Baseline Profile; no device tests run automatically)
.\gradlew.bat verifyPerformance

# Manual on-device Macrobenchmark execution (requires an unlocked connected Android device/emulator)
.\gradlew.bat :benchmark:connectedBenchmarkReleaseAndroidTest

# Manual on-device Baseline Profile regeneration into androidApp/src/release/generated/baselineProfiles/
.\gradlew.bat generateBaselineProfiles

# Build / launch apps
.\gradlew.bat :androidApp:assembleDebug
.\gradlew.bat :desktopApp:run
```

Screenshot reference PNGs are stored under `androidApp/src/screenshotTestDefaultDebug/reference/` and visual-mismatch HTML diff reports are generated under `androidApp/build/reports/tests/testDebugScreenshotTestDefaultTestSuite/index.html`.
Generated Android Baseline and Startup Profiles are stored under `androidApp/src/release/generated/baselineProfiles/`.

## Central Versioning

Product version metadata is defined centrally in `gradle.properties` (`VERSION_NAME` and `VERSION_CODE`) and synchronized with `package.json` through `standard-version` (`.versionrc.js`). Both `:androidApp` (`BuildConfig.VERSION_NAME` / `versionCode`) and `:desktopApp` (`DesktopBuildConfig.VERSION_NAME` / `packageVersion`) consume that single source of truth.

## Canonical Account Sign & Classification Contract

All account ledger deltas (`account_delta_minor`) represent the signed change in the owner's economic position for that account (positive improves position, negative worsens it). Raw account balance is always `SUM(account_delta_minor)` regardless of `AccountClassification` (`ASSET` vs `LIABILITY`). Read/presentation projections (`AccountLedgerSemantics`) derive `signedOutstandingMinor = -rawBalanceMinor` for liabilities and `netWorthContributionMinor = rawBalanceMinor` for all accounts without flipping stored ledger signs twice.
