# Phase 001 — Development Environment and Three-Module Repository Bootstrap

**Milestone:** M0 — Toolchain, Architecture and Premium UX Foundations  
**Target:** one complete 2–3 hour implementation/verification slice  
**Authority:** `README.md` + this file + current repository state

---

## 1. Why this phase exists

Create the real greenfield repository and prove Android, shared KMP logic and Windows desktop entry points build on Shan’s Windows workstation.

This phase is intentionally bounded. It must finish with a buildable, tested, manually verified repository state. If current repository archaeology shows the work cannot reasonably fit the daily phase envelope without compromising correctness or UX, STOP and propose a split before broad coding.

---

## 2. Starting-state contract

The repository is an empty/new Git working tree prepared for PFETL Household.

Before editing, the agent must:

1. read the authoritative README completely;
2. inspect Gradle modules, source sets, package tree, SQLDelight schemas/migrations and tests relevant to this phase;
3. run `verifyFast` (or its Windows wrapper) and record the result;
4. inspect `git status` and avoid overwriting unrelated local work;
5. confirm that no already-implemented repository behavior contradicts the phase contract;
6. identify the concrete existing classes/files to extend rather than creating a duplicate seam.

A mismatch is evidence to investigate, not permission to invent architecture.

---

## 3. Objective

Create the real greenfield repository and prove Android, shared KMP logic and Windows desktop entry points build on Shan’s Windows workstation.

### Definition of the vertical slice

The phase is complete only when the owned behavior is represented through the correct domain/application/data/presentation layers that it actually needs, has automated proof, and can be exercised through the intended platform surface when user-facing.

---

## 4. Canonical file ownership

The following are the canonical seams this phase creates or extends. If a file was already created by an earlier phase, extend it in place. Do not create a parallel `<Thing>Manager`, `<Thing>Service2`, second database adapter, duplicate screen, or alternate package simply because it is convenient.

- settings.gradle.kts
- build.gradle.kts
- gradle/libs.versions.toml
- gradle.properties
- shared/build.gradle.kts
- androidApp/build.gradle.kts
- desktopApp/build.gradle.kts
- benchmark/build.gradle.kts

Repository archaeology may reveal that a harmless filename was renamed by an approved earlier implementation. Follow the actual equivalent seam and record that mapping in the phase handoff. Package/layer ownership may not drift without the README amendment protocol.

---

## 5. Required implementation

- Pin mutually compatible stable Kotlin/AGP/Gradle/JDK/Compose/SQLDelight versions after checking official notes
- create shared Android-KMP+JVM library module, Android application module, desktop JVM application module and benchmark module
- create Gradle wrapper and verifyFast/verifyFull/verifyVisual/verifyPerformance task aliases
- launch a minimal Android activity on emulator and a minimal Windows desktop window
- document local SDK/JDK requirements in repository README
- configure ktlint/detekt or equivalent lightweight static checks without broad suppressions

### Implementation discipline

- keep domain policy pure when it can be pure;
- expose persistence/platform capabilities through application-owned ports;
- translate SQLDelight/platform records at data boundaries;
- keep composables declarative and free from financial/storage logic;
- use injected IDs, clock and dispatchers where nondeterminism exists;
- prefer explicit code over reflection/generic frameworks;
- never change an established financial invariant to simplify UI code.

---

## 6. Financial/domain contract

- No finance model exists yet

Any displayed total must be traceable to a tested application/domain query or policy. UI code may format values but must not become an alternate accounting engine.

---

## 7. Persistence and migration contract

If this phase changes persisted shape:

- update canonical `.sq` definitions and add the next monotonic `.sqm` migration;
- preserve already-shipped rows without lossy defaults;
- enable/reassert foreign keys;
- update fresh-schema and previous-schema migration tests;
- add indexes only for a demonstrated query path;
- never use `Double` for canonical money/rates;
- never hard-delete historical entities referenced by finance records.

If no schema change is needed, do not create one merely to make the phase feel substantial.

---

## 8. Android / product-experience contract

- Only a minimal branded launch surface is allowed
- do not spend this phase designing product screens
- ensure edge-to-edge can be enabled from the initial Android activity

Every new/changed Android surface must also satisfy the permanent experience gate:

- Material 3 / PFETL design tokens, not ad-hoc colors/shapes/spacing;
- correct light and dark appearance, plus dynamic color if enabled without corrupting finance semantic colors;
- edge-to-edge/insets and predictive back behavior;
- semantic standard vs expressive motion from `HouseholdMotionScheme`;
- semantic haptics only when meaningful;
- TalkBack semantics, 48dp targets, no color-only meaning and usable 200% font;
- stable loading/empty/error/disabled states;
- responsive behavior for compact and wider Android windows;
- no main-thread database/file/hash/crypto work;
- previews/screenshot tests for significant visual states.

A screen that merely “works” but visibly violates the design system does not pass.

---

## 9. Windows impact

Until the Windows milestone, shared code must remain JVM-consumable and free of Android UI dependencies. After Windows composition exists, any shared read-model change must be checked against the read-only desktop consumer. Never add mutation dependencies to `desktopApp`.

---

## 10. Security and privacy

- do not log account names, private transaction text, evidence bytes, PINs, tokens or backup secrets by default;
- keep temporary private files scoped and cleaned;
- make validation errors actionable without dumping private payloads;
- use platform-backed security adapters instead of home-grown crypto/security shortcuts;
- test denial/cancellation paths for pickers/authentication where this phase touches them.

---

## 11. Automated tests required

- Gradle sync succeeds
- shared common tests execute
- android debug APK builds and launches
- desktop run task opens
- verifyFast passes on clean checkout

Tests must assert business outcomes/invariants, not merely implementation calls. Use synthetic fixtures. Never copy private MMBAK values into fixtures.

When UI changes are significant, add/update screenshot coverage deliberately and review the diff. When persistence changes, migration tests are mandatory in the same phase.

---

## 12. Performance and responsiveness

For this phase, inspect obvious performance risks: database query count, list key stability, allocation/recomposition, file streaming, dispatcher usage and repeated calculations. Do not prematurely optimize invisible paths, but do not knowingly introduce O(n²) behavior or main-thread I/O into daily-use surfaces.

If the phase touches a critical journey already covered by Macrobenchmark, run the targeted benchmark or at minimum ensure the benchmark still compiles.

---

## 13. Kotlin / platform concepts used

- Gradle wrapper/version catalog
- KMP source sets
- AGP 9 Android-KMP separation
- Android application vs shared library
- JVM desktop entry point

The handoff must explain any newly introduced concept in terms useful to a strong Python engineer learning Kotlin, using the actual code created in this phase rather than generic tutorial examples.

---

## 14. Recommended implementation sequence

1. Verify inherited gates and inspect the exact seams above.
2. Write/adjust domain contract and tests first for correctness-sensitive behavior.
3. Add/modify SQLDelight schema/query + migration tests if persistence changes.
4. Implement application use case/service/port behavior.
5. Implement data/platform adapters.
6. Implement Android presentation and interaction states if user-facing.
7. Add screenshot/accessibility checks for changed visual surfaces.
8. Run targeted tests and fix failures.
9. Run `verifyFast`.
10. Run phase-relevant `verifyFull`, `verifyVisual` and/or `verifyPerformance` gates.
11. Perform manual QA on emulator/device as specified below.
12. Review diff for scope leakage, privacy and architecture drift.

---

## 15. Manual QA

For user-facing work, manually exercise the happy path plus one validation/error path on the current stable emulator or physical Android device. Check both light and dark theme unless the surface is platform-invisible. Verify back gesture, keyboard/IME, scrolling, focus and accessibility labels where applicable.

For non-UI work, manually inspect the persisted/query/recovery result with synthetic data and prove the key invariant rather than relying only on test green lights.

---

## 16. Explicit exclusions

- Do not add feature packages beyond minimal compile seams
- do not choose experimental runtime libraries when stable equivalents exist

Do not “helpfully” pull future phases forward unless the minimum compile seam is unavoidable. If such a seam is unavoidable, keep it inert and document it.

---

## 17. STOP conditions

STOP and report evidence before continuing if any of these occurs:

- inherited tests are red before the phase and the failure is unrelated;
- the canonical file/package ownership cannot be followed without architecture duplication;
- required financial behavior is ambiguous or conflicts with the forensic authority;
- a planned persisted change would lose existing information;
- the only apparent solution needs unstable runtime dependencies or custom cryptography not authorized by README;
- Android/Windows platform behavior cannot be verified in the available environment;
- the phase expands materially beyond the 2–3 hour scope;
- a UX shortcut would knowingly violate accessibility, motion, navigation or the design system.

---

## 18. Acceptance gate

Phase 001 passes only when all of the following are true:

- the objective and every Required implementation bullet are complete;
- the canonical architecture remains intact;
- phase-specific tests pass;
- `verifyFast` passes;
- applicable migration/full/visual/performance gates pass;
- manual QA is recorded;
- no real private financial values entered fixtures/logs/docs;
- no correctness TODO or disabled failing test remains;
- the app/repository is buildable and commit-ready;
- the next phase can start using only README + its phase file + repository.

---

## 19. Required handoff

Record concisely:

```text
Phase: 001
Status: PASS / BLOCKED
Files created/changed:
Schema/migrations changed:
Key contracts implemented:
Tests added/changed:
Commands run + result:
Manual QA performed:
Visual/accessibility checks:
Architecture deviations/amendments: none OR approved reference
Known non-blocking limitations:
Repository state for next phase:
Kotlin/platform concepts explained:
```

Do not claim PASS while any acceptance item is unverified.

---

## 20. Suggested commit shape

Prefer one or two semantic commits: one for the core/domain/persistence slice and one for substantial presentation/test polish when that separation makes review clearer. Keep conventional commit subjects concise. The phase number belongs in the body/notes if useful, not as a substitute for describing behavior.
