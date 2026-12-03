# Phase 001 - Development Environment and Three-Module Repository Bootstrap

**Target release:** v0.1.0  
**Expected effort:** 2-3 hours  
**Previous:** none - greenfield repository  
**Next:** Phase 002 - Kotlin Foundations Through Canonical Value Types  
**Risk:** Medium  
**Runtime behavior change:** First executable Android and Windows shells  
**Schema/persistence change:** None

## 1. Outcome

Create the real `pfetl-household` build, with one UI-free KMP shared library, one authoritative Android application, one read-only-oriented Windows desktop application, and one Android benchmark module. Prove the repository builds from the command line and that both product entry points launch.

This phase establishes build topology only. It must not invent financial domain objects, persistence schemas, navigation architecture, settings, evidence, security, or feature packages.

## 2. Why this is Phase 001

Every later phase assumes stable Gradle/module/source-set boundaries. Those boundaries must exist before Kotlin contracts, Compose design foundations, SQLDelight, or platform adapters are introduced.

The bootstrap is intentionally small so a Kotlin/Android newcomer can understand what Gradle, a module, a source set, an Android application and a JVM desktop entry point are before feature code appears.

## 3. Starting state

Expected repository state:

```text
pfetl-household/
└── .plan/
    ├── README.md
    └── phases/
```

The repository may also contain Git metadata and a minimal root `.gitignore`. There must be no pre-existing application scaffold whose architecture conflicts with `.plan/README.md`.

Before editing:

1. confirm Android Studio stable, Android SDK, emulator and JDK 17+ are available;
2. inspect `java -version`, `git status` and Android SDK configuration;
3. confirm the repository has no unrelated generated project files;
4. read the current stable version guidance in `.plan/README.md` and pin mutually compatible patch versions rather than copying stale examples.

## 4. Target repository state

```text
pfetl-household/
├── .plan/
├── README.md
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
├── shared/
│   ├── build.gradle.kts
│   └── src/
│       ├── commonMain/kotlin/
│       ├── commonTest/kotlin/
│       ├── androidMain/kotlin/
│       └── jvmMain/kotlin/
├── androidApp/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       └── kotlin/io/github/tks18/pfetl/household/android/
│           ├── HouseholdApplication.kt
│           └── MainActivity.kt
├── desktopApp/
│   ├── build.gradle.kts
│   └── src/jvmMain/kotlin/io/github/tks18/pfetl/household/desktop/Main.kt
└── benchmark/
    ├── build.gradle.kts
    └── src/main/
```

The package namespace is `io.github.tks18.pfetl.household`; Android-specific code adds `.android`, desktop adds `.desktop`.

## 5. Files and symbols in scope

### Create

- root Gradle wrapper/build/settings/property files;
- `gradle/libs.versions.toml`;
- module build files for `shared`, `androidApp`, `desktopApp`, `benchmark`;
- minimal Android `HouseholdApplication` and `MainActivity`;
- minimal desktop `Main.kt`;
- root product `README.md` containing only build/run prerequisites and commands;
- minimal static-analysis configuration if the chosen tool requires a config file.

### Modify

- `.gitignore` for Gradle, Android Studio, build outputs and local SDK files.

### Explicitly do not create or modify

- SQLDelight configuration or `.sq` files;
- domain feature packages such as accounts/transactions/cards;
- navigation graph/routes beyond a single bootstrap screen;
- Material design system beyond the minimum theme needed to launch;
- DataStore/settings;
- security, Drive, backup or evidence code;
- dependency-injection framework;
- CI/CD workflow unless required to prove local build.

## 6. Gradle/module design

### `shared`

A Kotlin Multiplatform library with Android and JVM targets. It is the future home of domain/application/data contracts and must not depend on Compose UI.

At Phase 001 it may contain only a tiny `BuildMarker`/version-neutral smoke symbol and a common test proving common tests execute. Do not create fake finance types.

### `androidApp`

Android application module depending on `shared`. Use current stable AndroidX Compose/Material dependencies only to render a minimal launch surface. Do not introduce product navigation yet.

### `desktopApp`

JVM/Compose Desktop application depending on `shared`. It proves Windows/JVM consumption of the shared module. No financial repositories or read-only database behavior yet.

### `benchmark`

Create the module seam and dependency/version configuration expected for future Macrobenchmark/Baseline Profile work. Do not implement benchmarks until Phase 013.

## 7. Version catalog and toolchain rules

Pin the exact versions verified during implementation in `libs.versions.toml`. Do not scatter version literals across module build files.

At minimum centralize:

- Kotlin;
- AGP;
- Compose Android artifacts;
- Compose Multiplatform desktop plugin/artifacts;
- AndroidX activity/lifecycle test dependencies required by the shell;
- static-analysis tools;
- test libraries.

SQLDelight may be recorded in the catalog if the README freeze already requires it, but do not apply/configure its plugin until the persistence gate owns it.

Use the Gradle wrapper. A globally installed Gradle must not be required.

## 8. Verification task contract

Create stable root task names now because every later phase refers to them:

```text
verifyFast
verifyFull
verifyVisual
verifyPerformance
```

At Phase 001:

- `verifyFast` must compile all currently meaningful modules, run common/unit tests and static checks;
- `verifyFull` may delegate to `verifyFast` plus available Android/desktop checks;
- `verifyVisual` must exist but may clearly report that screenshot infrastructure is not installed until Phase 012;
- `verifyPerformance` must exist but may clearly report that benchmark enforcement begins in Phase 013.

A placeholder task must not silently claim success for work that should already exist.

## 9. Minimal launch surfaces

### Android

`MainActivity` renders a single branded bootstrap surface containing the product name and a small non-financial status such as "Bootstrap ready". Use edge-to-edge-compatible setup so Phase 004 does not have to undo a legacy decor-fitting decision.

Do not add tabs, fake balances, fake transactions, account cards or settings.

### Windows

`Main.kt` opens one Compose Desktop window with the same product name and a bootstrap-ready message. No Android UI code may be imported into desktop.

## 10. Implementation sequence

1. Verify JDK/Android SDK/emulator prerequisites.
2. Create Gradle wrapper and root settings/build/version catalog.
3. Register the four modules and establish dependency direction: `androidApp -> shared`, `desktopApp -> shared`; benchmark targets Android app only.
4. Configure KMP Android/JVM targets in `shared`.
5. Add minimal shared smoke symbol/test.
6. Add Android application manifest/application/activity and minimal Compose launch surface.
7. Add desktop JVM/Compose entry point and native run configuration.
8. Add static checks and stable verification tasks.
9. Run command-line build before relying on IDE run configurations.
10. Launch Android emulator build and Windows desktop app manually.
11. Write root product README with exact commands proven on the machine.

## 11. Required tests and proofs

Automated/command-line proof:

- Gradle wrapper reports the pinned Gradle/JDK environment;
- `:shared:allTests` or the actual equivalent common/JVM test task succeeds;
- Android debug APK assembles;
- desktop application compiles and run task resolves;
- static analysis runs without broad suppressions;
- `verifyFast` succeeds from repository root.

Manual proof:

- install/launch Android app on emulator and confirm no crash;
- launch desktop app on Windows/JVM and confirm no crash;
- make one harmless change in `shared` bootstrap marker and prove both apps still compile against shared;
- restart Android Studio/Gradle sync once to prove the scaffold is not dependent on transient IDE state.

## 12. Failure handling

Stop rather than improvising if:

- current stable Kotlin/AGP/Compose versions cannot be made mutually compatible within the README architecture;
- Android application and KMP library cannot remain separate without violating the selected AGP model;
- desktop Compose cannot consume the shared JVM target;
- the environment requires a different JDK than the pinned toolchain and Gradle toolchains cannot resolve it cleanly.

Document the exact tool output before proposing an amendment.

## 13. Kotlin/Android concepts Shan should understand before checking the phase

- Gradle wrapper vs globally installed Gradle;
- root build vs module build;
- version catalog aliases;
- KMP source sets (`commonMain`, `androidMain`, `jvmMain`);
- Android application module vs KMP library module;
- package namespace vs Android application ID;
- Compose function as UI declaration, without yet teaching state architecture.

The phase is complete only when Shan can identify where shared Kotlin, Android-only code and Windows-only code belong.

## 14. Non-goals

Do not:

- design the final app shell;
- add navigation;
- add finance models;
- add databases;
- add dependency injection frameworks;
- add settings/security/backup;
- create abstractions solely for future platforms.

## 15. Completion checklist

- [ ] Gradle wrapper and version catalog are committed.
- [ ] `shared`, `androidApp`, `desktopApp`, `benchmark` exist with the intended dependency direction.
- [ ] Shared module has Android + JVM targets and no Compose UI dependency.
- [ ] Android debug app builds and launches on emulator.
- [ ] Windows desktop app builds and launches.
- [ ] `verifyFast`, `verifyFull`, `verifyVisual`, `verifyPerformance` task names exist with honest current behavior.
- [ ] Static checks execute.
- [ ] Root README contains only proven environment/build/run instructions.
- [ ] No future feature/database architecture was pulled forward.
- [ ] Repository is green and commit-ready.

## 16. Commit

Suggested semantic commits:

```text
build: bootstrap household multiplatform workspace
chore: add household verification tasks
```

## 17. Handoff to Phase 002

Phase 002 may assume:

- the four-module Gradle topology exists and builds;
- `shared` common code is consumed by Android and desktop;
- Android and desktop launch minimal non-financial surfaces;
- stable verification task names exist;
- no financial domain model, persistence schema, product navigation or design system exists yet.
