# Phase 003 - Architecture, Ports and Composition Roots

**Target release:** v0.1.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 002  
**Next:** Phase 004 - Android Material 3 Expressive App Shell  
**Risk:** Medium  
**Runtime behavior change:** Internal wiring only  
**Schema/persistence change:** None

## 1. Outcome

Establish the dependency direction and composition seams that every later Household feature must follow, without implementing a finance feature or introducing a DI framework.

At phase end, Android and desktop construct their dependencies through explicit composition roots; shared application code depends on ports/contracts rather than platform implementations; and architecture tests make the most dangerous dependency inversions mechanically visible.

## 2. Why this phase follows Phase 002

Phase 002 created platform-neutral foundation types. Before screens, databases or features proliferate, the repository needs one authoritative rule for where domain policy, application orchestration, data adapters and platform capabilities live.

Phase 004 will create the first real Android product shell. It must plug into a known composition/navigation boundary rather than invent architecture inside `MainActivity`.

## 3. Inherited state

Phase 002 guarantees:

- four-module Gradle topology builds;
- shared foundation contracts exist;
- Android and desktop launch bootstrap surfaces;
- no feature/application/data architecture exists yet.

## 4. Target architecture

Shared feature packages will eventually follow:

```text
feature/<name>/
├── domain/
├── application/
│   └── port/
└── data/
```

But this phase must not create empty directories for all future features.

Create only the architectural seams needed now:

```text
shared/.../platform/contract/
shared/.../foundation/result/
androidApp/.../di/AndroidAppGraph.kt
desktopApp/.../di/DesktopAppGraph.kt
```

Optionally create a tiny neutral `BootstrapStatus` application slice solely to prove the direction if the existing bootstrap marker cannot exercise it cleanly. It must not become a fake feature framework.

## 5. Dependency rules to encode

Allowed:

```text
presentation -> application -> domain/foundation
application -> application-owned ports
adapter/data -> application ports + domain/foundation
composition root -> concrete adapters + application services
```

Forbidden:

- domain/application importing Android, Compose, SQLDelight, filesystem, Google Drive or concrete crypto providers;
- shared code importing `androidx.compose.*`;
- composables calling persistence directly;
- data adapters deciding financial policy;
- desktop constructing mutation services once mutation services exist;
- feature A importing feature B's concrete data adapter;
- platform adapters importing presentation code.

## 6. Ports vs adapters rule

A port exists only when application/shared code needs a capability it should not own.

Examples that will be valid later:

```text
EvidenceInputStreamPort
SecureSecretStore
SnapshotFileStore
DriveBackupPort
```

Do not pre-create them now.

The consumer/application layer owns the interface. The platform/infrastructure layer implements it. Avoid a generic `PlatformService` or service-locator map.

## 7. Composition roots

### AndroidAppGraph

Create an explicit constructor-based graph owned by `androidApp/di`.

At this phase it wires only currently existing dependencies, e.g. clock/dispatchers/bootstrap application service if one exists. Its API should make later additions obvious without becoming a global mutable singleton bag.

`HouseholdApplication` may own the long-lived graph instance. `MainActivity` obtains dependencies from the application and passes them toward presentation. Do not use Hilt/Koin/Dagger.

### DesktopAppGraph

Create an independent graph in `desktopApp/di`. It may share pure/application contracts but must not depend on Android graph classes.

Document in code/tests that the desktop graph is the future read-only composition root. Do not invent write repositories yet merely to forbid them.

## 8. Platform contracts

Only create contracts needed to remove current direct platform access. Likely candidates in this early phase are `AppDispatchers` implementations and system clock adapters.

Android and desktop implementations belong in their respective modules/source sets, not in common domain code.

## 9. Architecture verification

Add focused architecture tests or static import checks using the lightest mechanism already compatible with the build. The tests should catch high-value violations, not attempt to encode every package relationship through a fragile reflection framework.

At minimum prove:

- `shared/commonMain` does not import Android/Compose UI packages;
- foundation does not depend on feature/data/platform implementation packages;
- Android composition root may depend on shared contracts but shared cannot depend on Android graph;
- desktop module does not depend on `androidApp`.

If a dedicated architecture-test library would add more complexity than value, implement a small source/import boundary test instead.

## 10. Files and symbols in scope

### Create

- `androidApp/.../di/AndroidAppGraph.kt`;
- `desktopApp/.../di/DesktopAppGraph.kt`;
- concrete platform implementations for Phase-002 clock/dispatcher contracts where required;
- focused architecture-boundary tests;
- at most one tiny application/bootstrap service if needed to prove the wiring.

### Modify

- `HouseholdApplication.kt`, `MainActivity.kt`, desktop `Main.kt` to obtain dependencies through their composition roots;
- module build files only for test/runtime dependencies genuinely needed by this phase.

### Explicitly do not modify/create

- SQLDelight/database schemas;
- accounts/transactions/categories/cards;
- navigation destinations/product shell;
- settings/security/backup/evidence;
- Hilt/Koin/Dagger/service locator;
- generic repository base classes.

## 11. Implementation sequence

1. Draw the actual current dependency graph from Phase 002 code.
2. Introduce Android and desktop composition roots with only existing dependencies.
3. Move any direct system clock/dispatcher construction out of shared/application code into platform composition.
4. If needed, create one minimal application service to prove port/adapter direction.
5. Update Android and desktop bootstrap entry points to consume the graph.
6. Add architecture-boundary tests.
7. Delete any now-redundant bootstrap global/singleton access.
8. Run shared tests, Android compile, desktop compile and `verifyFast`.

## 12. Tests

Required:

- Android graph can be constructed with production adapters;
- desktop graph can be constructed independently;
- a test graph can substitute fake clock/dispatchers without platform APIs;
- architecture test fails on a deliberately simulated/fixture Android import from shared common code, or equivalent proof that the guard is meaningful;
- no `androidApp` dependency exists in desktop/shared Gradle graphs;
- bootstrap apps still launch after wiring changes.

## 13. Design constraints

Prefer explicit constructor parameters. A graph may group related dependencies for composition, but application/domain code must not accept the whole graph as a parameter.

Do not create interfaces merely because "enterprise architecture" sounds better. Interfaces are justified at volatility/ownership boundaries.

Do not introduce generic `BaseUseCase`, `BaseRepository`, `BaseViewModel` or reflection-driven registries.

## 14. Kotlin concepts Shan should understand

- constructor injection without a DI framework;
- interface/implementation boundary;
- dependency inversion in Kotlin packages;
- `internal` visibility and module boundaries;
- object lifetime: application-long graph vs screen/ViewModel lifetime;
- why passing a service locator everywhere is different from explicit dependency injection.

## 15. Non-goals

Do not:

- build navigation;
- design UI state architecture beyond what Phase 004 needs to inherit;
- create persistence repositories;
- create future platform ports speculatively;
- add a DI framework;
- split `shared` into more Gradle modules.

## 16. Completion checklist

- [ ] Android and desktop have independent explicit composition roots.
- [ ] Shared/application code has no direct platform construction that belongs in composition.
- [ ] High-value dependency boundaries are mechanically guarded.
- [ ] No DI/service-locator framework was added.
- [ ] No future feature packages were created speculatively.
- [ ] Android and desktop bootstrap surfaces still launch.
- [ ] `verifyFast` passes.

## 17. Commit

```text
refactor(architecture): establish household composition roots
```

## 18. Handoff to Phase 004

Phase 004 may assume:

- Android and desktop entry points are wired through explicit composition roots;
- shared foundation/application code is platform-neutral and guarded;
- no product navigation, real design system, finance feature or persistence layer exists;
- Android can now build its first real product shell without embedding architecture decisions in `MainActivity`.
