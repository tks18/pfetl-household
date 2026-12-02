# Phase 015 — SQLDelight Two-Database Platform Gate

**Milestone:** M0 — Toolchain, Architecture and Premium UX Foundations  
**Target:** one complete 2–3 hour implementation/verification slice  
**Authority:** `README.md` + this file + current repository state

---

## 1. Why this phase exists

Prove the exact persistence stack on Android and JVM/Windows before financial implementation begins.

This phase is intentionally bounded. It must finish with a buildable, tested, manually verified repository state. If current repository archaeology shows the work cannot reasonably fit the daily phase envelope without compromising correctness or UX, STOP and propose a split before broad coding.

---

## 2. Starting-state contract

Phase 014 is complete, its acceptance gate passed, and the current repository is the implementation truth. Earlier phase documents are not required.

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

Prove the exact persistence stack on Android and JVM/Windows before financial implementation begins.

### Definition of the vertical slice

The phase is complete only when the owned behavior is represented through the correct domain/application/data/presentation layers that it actually needs, has automated proof, and can be exercised through the intended platform surface when user-facing.

---

## 4. Canonical file ownership

The following are the canonical seams this phase creates or extends. If a file was already created by an earlier phase, extend it in place. Do not create a parallel `<Thing>Manager`, `<Thing>Service2`, second database adapter, duplicate screen, or alternate package simply because it is convenient.

- shared/src/commonMain/kotlin/io/github/tks18/pfetl/household/infrastructure/database/HouseholdDatabaseFactory.kt
- shared/src/commonMain/kotlin/io/github/tks18/pfetl/household/infrastructure/database/EvidenceDatabaseFactory.kt
- shared/src/commonMain/sqldelight/household/Schema.sq
- shared/src/commonMain/sqldelight/evidence/Schema.sq
- shared/src/androidMain/kotlin/io/github/tks18/pfetl/household/infrastructure/database/AndroidDatabaseDriverFactory.kt
- shared/src/jvmMain/kotlin/io/github/tks18/pfetl/household/infrastructure/database/JvmDatabaseDriverFactory.kt

Repository archaeology may reveal that a harmless filename was renamed by an approved earlier implementation. Follow the actual equivalent seam and record that mapping in the phase handoff. Package/layer ownership may not drift without the README amendment protocol.

---

## 5. Required implementation

- Configure SQLDelight 2.3.2-compatible drivers for Android/JVM
- create separate HouseholdDatabase and EvidenceDatabase
- enable foreign keys
- prove schema creation and migration verification
- prove Android read/write and JVM explicit read-only open/query_only path
- prove BLOB write/read in evidence DB with synthetic bytes
- wire database factories into app graphs without feature repositories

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

- Two physical databases are one future recovery unit but have independent SQL transactions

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

- No product screen beyond optional diagnostic status
- do not expose raw database tooling to users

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

- Fresh create both DBs
- Android CRUD smoke
- JVM read-only query succeeds and write fails
- foreign_keys asserted
- query_only asserted on desktop path
- BLOB round trip
- verifyMigrations passes

Tests must assert business outcomes/invariants, not merely implementation calls. Use synthetic fixtures. Never copy private MMBAK values into fixtures.

When UI changes are significant, add/update screenshot coverage deliberately and review the diff. When persistence changes, migration tests are mandatory in the same phase.

---

## 12. Performance and responsiveness

For this phase, inspect obvious performance risks: database query count, list key stability, allocation/recomposition, file streaming, dispatcher usage and repeated calculations. Do not prematurely optimize invisible paths, but do not knowingly introduce O(n²) behavior or main-thread I/O into daily-use surfaces.

If the phase touches a critical journey already covered by Macrobenchmark, run the targeted benchmark or at minimum ensure the benchmark still compiles.

---

## 13. Kotlin / platform concepts used

- SQLDelight generated APIs
- SQLite drivers
- foreign_keys/query_only pragmas
- KMP expect/actual/platform factories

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

- Do not continue to finance phases if Android/JVM SQLDelight drivers or migrations are not proven
- do not swap to Room/Realm silently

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

Phase 015 passes only when all of the following are true:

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
Phase: 015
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
