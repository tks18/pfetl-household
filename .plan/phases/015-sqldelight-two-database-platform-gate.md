# Phase 015 - SQLDelight Two-Database Platform Gate

**Target release:** v0.1.0
**Expected effort:** 2-3 hours; may exceed only to resolve a genuine platform/tooling gate safely
**Previous:** Phase 014
**Next:** Phase 016 - Currency Model and Exact Money Representation
**Risk:** High
**Runtime behavior change:** Android and Windows gain technology-proof database access behind platform contracts
**Schema/persistence change:** Yes - proof schemas only, establishing the two physical database surfaces and migration mechanism

## 1. Outcome

Prove, on the real Android and Windows/JVM targets, that PFETL Household's persistence architecture is viable before financial schema work begins.

The phase must establish and test:

```text
household.db
household_evidence.db

shared SQLDelight schema/query generation
Android driver: read/write
JVM/Windows driver: structurally read-only consumption proof
migrations verified
foreign keys enabled
transactions work
BLOB round-trip works
large-ish BLOB streaming/memory behavior is understood
both databases remain physically independent
```

This is a **go/no-go gate**. Phase 016 may not begin if the chosen SQLDelight/driver architecture cannot satisfy these requirements cleanly.

## 2. Why this phase is last in M0

Phases 001-014 established build architecture and product shells without coupling them to persistence. We can now test SQLDelight in the intended module/platform boundaries.

Doing this before currency/accounts/transactions prevents weeks of domain code from being built on an unproven cross-platform database stack.

SQLDelight 2.3.2 is the current stable line, supports SQLite on Android and JVM/Multiplatform, and its release notes include AGP 9 compatibility plus Windows-oriented Gradle improvements. citeturn169164search1turn169164search4turn169164search6

## 3. Inherited state

Phase 014 guarantees:

- `shared`, `androidApp`, `desktopApp`, `benchmark` modules build;
- dependency/composition boundaries exist;
- Android and Windows shells launch;
- no financial schema/domain exists;
- no SQLDelight dependency/schema exists yet unless an approved bootstrap amendment was recorded.

If Phase 001 had to add a compile-only SQLDelight plugin seam, inspect it and normalize it here rather than creating a second configuration.

## 4. Database ownership contract

Create two independent SQLDelight databases/configurations.

### Household database

Physical filename:

```text
household.db
```

Future ownership: financial/domain state only.

### Evidence database

Physical filename:

```text
household_evidence.db
```

Future ownership: retained evidence bytes, evidence metadata/provenance and links only.

They are separate SQLite files from day one. Do not create one mega database with an `evidence_*` namespace and promise to split later.

## 5. Proof schema design

The proof schema must be deliberately disposable/minimal and must not pre-invent future financial tables.

Use one small table in each database, clearly named as platform/probe state and either removed/replaced by the first real migration or retained only if it has a legitimate operational purpose.

Example conceptual shape:

```text
household_platform_probe
  probe_id TEXT PRIMARY KEY
  text_value TEXT NOT NULL

 evidence_platform_probe
  probe_id TEXT PRIMARY KEY
  payload BLOB NOT NULL
```

Do **not** name these `account`, `transaction`, `evidence_payload`, etc. Those real schemas belong to later phases.

If SQLDelight migration verification is simpler when version 1 contains these probes, document exactly how Phase 016+ will retire them without rewriting migration history.

## 6. SQLDelight project configuration

Configure two generated database APIs in `shared` with distinct packages/names so accidental cross-use is obvious.

Conceptually:

```text
HouseholdDatabase
EvidenceDatabase
```

Source SQL directories remain clearly separated under the authoritative topology:

```text
shared/src/commonMain/sqldelight/household/
shared/src/commonMain/sqldelight/evidence/
```

Enable migration verification. Schema versioning starts at 1 and later `.sqm` files advance monotonically.

Generated SQLDelight row types must not become domain types. Even for probes, keep generated APIs behind infrastructure/data ownership.

## 7. Driver factory contract

Define shared platform contracts for creating/opening each database driver; platform implementations live in `androidMain` and `jvmMain`.

Do not use a global singleton driver.

Android:

- app-private files;
- read/write for both DBs;
- enable foreign keys for every connection/open path;
- driver lifecycle owned by Android composition root/application graph.

JVM/Windows:

- prove SQLite file can be opened in read-only mode for the companion use case;
- assert `PRAGMA query_only=ON` after open as defense in depth where supported;
- do not expose mutation repository APIs to `desktopApp` merely because the underlying generated database technically contains INSERT statements.

This phase proves low-level read-only mechanics; Phase 165 later enforces the complete desktop architecture.

## 8. Transaction proof

For `household.db`, create a focused probe operation that inserts two rows or performs two statements in one SQLDelight transaction, deliberately throws/fails between them in a test, and proves rollback leaves no partial state.

This is not the transfer implementation. It proves transaction semantics the transfer/card phases will rely on later.

## 9. Foreign-key proof

Even though the probe schema should remain small, include a minimal parent/child relationship or a test-only schema path sufficient to prove foreign-key enforcement is actually ON for the Android and JVM drivers.

Do not assume SQLite foreign keys are enabled because the DDL contains `REFERENCES`.

Required proof:

```text
valid child -> accepted
missing parent -> rejected
```

If adding parent/child probe tables would pollute the long-term schema unnecessarily, use a dedicated test database/schema configuration for the FK proof while still proving the production driver setup enables the pragma. Document the chosen approach.

## 10. BLOB proof

Evidence storage later requires raw bytes in SQLite.

Prove in `household_evidence.db`:

- arbitrary binary bytes including zero bytes round-trip exactly;
- SHA-256 before insert equals SHA-256 after read;
- at least representative payload sizes such as 1KB, 1MB and 10MB can be stored/read on Android without pathological behavior;
- the test does not convert binary data through Base64/text.

Do **not** implement final chunked evidence storage yet. Phase 119 owns streaming/chunking. This phase only validates SQLite/driver BLOB viability and observes memory behavior.

If a 10MB whole-BLOB read causes unacceptable memory behavior on the target Android device, record that evidence; it strengthens the later chunking requirement but is not itself a failure if SQLite storage is otherwise sound.

## 11. Migration proof

Create a controlled schema-v1 -> schema-v2 migration in test fixtures or the production probe schema, depending on the chosen cleanest strategy.

Prove:

```text
fresh database at latest schema -> works
v1 database + migration        -> same latest logical shape
existing probe data            -> preserved
migration verification task    -> PASS
```

Do not rewrite/drop migration history after this phase is accepted.

## 12. Files and symbols in scope

### Create/modify

- `shared/build.gradle.kts` SQLDelight plugin/configuration;
- version catalog SQLDelight plugin/runtime/Android/JVM drivers;
- `shared/src/commonMain/sqldelight/household/...` probe schema/query;
- `shared/src/commonMain/sqldelight/evidence/...` probe schema/query;
- first migration verification fixtures/files;
- shared driver-factory/opening contracts under `infrastructure/database` or `platform/contract` according to Phase 003 dependency direction;
- Android driver implementations;
- JVM driver implementations;
- focused common/JVM/Android tests;
- composition-root wiring only enough to run the proof.

### Explicitly do not create/modify

- currency/account/category/transaction real tables;
- final evidence payload/chunk tables;
- repository abstractions for future domain entities;
- Android finance screens;
- Windows finance screens;
- snapshot/backup logic;
- Room/Realm/Exposed or second ORM/database framework alongside SQLDelight.

## 13. Platform proof application flow

The proof should be callable without polluting normal product UI.

Preferred options:

- instrumentation/unit tests directly through platform driver factories;
- debug-only diagnostics hook if needed for Android Database Inspector/manual inspection;
- JVM test/application harness for read-only open.

Do not add a permanent “Database Test” button to the product shell.

## 14. Implementation sequence

1. Pin SQLDelight 2.3.2 or the README-approved stable version in the version catalog after compatibility verification.
2. Configure two SQLDelight database generators with separate SQL source roots/packages.
3. Add minimal probe schemas/queries.
4. Define shared driver factory/open contracts consistent with Phase 003 dependency direction.
5. Implement Android read/write drivers in app-private storage and enable foreign keys.
6. Implement JVM/Windows driver creation and prove read-only/query-only open.
7. Add household transaction rollback proof.
8. Add FK enforcement proof.
9. Add binary BLOB round-trip/size/hash proof.
10. Add migration v1->v2/fresh-equivalence proof and enable SQLDelight migration verification.
11. Run on Android emulator/physical device and actual Windows JVM environment.
12. Inspect database files with appropriate tooling to confirm there are exactly two physical DBs.
13. Remove any debug-only UI hook not required after proof.

## 15. Required automated test matrix

### Household DB

```text
fresh create -> PASS
insert/read probe -> exact
transaction success -> both writes present
transaction forced failure -> neither write present
foreign key valid -> PASS
foreign key invalid -> rejected
migration v1->v2 -> data preserved
fresh latest vs migrated latest -> equivalent expected schema
```

### Evidence DB

```text
fresh create -> PASS
binary payload with 0x00 -> byte-exact round-trip
1KB -> hash exact
1MB -> hash exact
10MB -> hash exact on Android target or documented resource observation
migration proof -> PASS
```

### Windows/JVM

```text
open staged household DB read-only -> SELECT works
attempt direct write through raw driver/connection -> rejected by read-only/query-only configuration
open evidence DB read-only -> BLOB SELECT works
Android-only driver dependency -> absent
```

### Architecture

```text
shared commonMain -> no Android classes
desktop shell -> no write repository/use case introduced
SQLDelight generated rows -> do not escape probe infrastructure boundary
```

## 16. Manual QA / inspection

On Android:

- run proof tests on emulator and, if available, physical device;
- inspect app-private database names via Android Studio Database Inspector/debug tooling where feasible;
- verify both DB files exist separately;
- verify BLOB test does not freeze UI/main thread because tests/platform I/O use correct dispatcher/thread.

On Windows:

- materialize/copy a test DB to a normal local path;
- launch JVM read-only proof;
- query probe row;
- attempt write and confirm rejection;
- close/reopen to prove driver lifecycle releases file handles.

Record observed 10MB BLOB timing/memory qualitatively; no final performance SLA yet.

## 17. Go / no-go decision

### PASS

Proceed to Phase 016 only if:

- SQLDelight code generation/migrations are stable in Android + JVM build;
- two physical DBs work;
- Android read/write works;
- JVM read-only works;
- FK enforcement is proven;
- transactions rollback correctly;
- BLOB storage is viable;
- migration verification is reliable on Shan's Windows development environment;
- explicit B1 persistence-encryption checkpoint is confirmed: proceed with standard OS-sandboxed SQLite (Android app-private storage + M10 Keystore lock + M11 AES-256-GCM snapshots + Windows BitLocker/DPAPI), **or** stop now for an explicit Architecture Amendment if rooted-device or shared-PC threats require SQLCipher live-DB encryption before Phase 016 schemas begin.

### STOP / architecture amendment required

Stop if any of these is true:

- SQLDelight cannot reliably support the pinned AGP/Kotlin setup;
- Windows/JVM SQLite driver cannot meet the read-only/staging requirement without unsafe hacks;
- migration verification is unreliable in the real Windows environment;
- BLOB support is fundamentally unsuitable for the evidence architecture;
- satisfying the gate requires introducing a second persistence framework.

Do not silently replace SQLDelight with Room or redesign the databases inside this phase. Bring evidence back through the README amendment protocol.

## 18. Kotlin/platform concepts Shan should understand

- SQLDelight is SQL-first code generation, not an ORM that invents schema from classes;
- `SqlDriver` is the platform bridge beneath generated typed queries;
- `commonMain` can own SQL/query-facing abstractions while Android/JVM supply drivers;
- SQLite transaction atomicity is what later protects paired transfer/card writes;
- foreign keys require runtime enforcement, not only DDL syntax;
- migration history is part of the product's durable data contract;
- read-only Windows is enforced at multiple layers, not by hiding Edit buttons.

## 19. Non-goals

Do not:

- design the final finance schema;
- implement repositories for accounts/transactions;
- implement evidence chunking/deduplication;
- implement backup/snapshot;
- implement Windows snapshot acquisition;
- optimize database indexes without real queries;
- benchmark final database performance.

## 20. Completion checklist

- [ ] Two separate SQLDelight database configurations and physical SQLite files are proven.
- [ ] Android read/write works for both.
- [ ] Windows/JVM read-only/query-only proof works.
- [ ] Foreign-key enforcement is demonstrated, not assumed.
- [ ] Multi-statement transaction rollback is demonstrated.
- [ ] Binary BLOB round-trip/hash proof passes at representative sizes.
- [ ] Fresh-create and migration-to-latest paths both pass.
- [ ] SQLDelight migration verification is enabled/reliable.
- [ ] Driver/platform dependencies respect Phase-003 boundaries.
- [ ] No real finance/evidence schema was prematurely invented.
- [ ] B1 live-DB security choice confirmed (OS-sandboxed standard SQLite vs. explicit SQLCipher amendment before Phase 016).
- [ ] Phase handoff records the explicit GO decision and any observed platform caveats.

## 21. Commit

A likely semantic split is appropriate here:

```text
build(database): configure sqldelight platforms

test(database): prove two-store persistence gate
```

Use one commit if the changes are too coupled to review separately; do not split per file.

## 22. Handoff to Phase 016

Phase 016 may assume **only if this gate passed**:

- SQLDelight is the accepted persistence technology;
- `household.db` and `household_evidence.db` exist as separate versioned SQLite surfaces;
- Android can write both and Windows/JVM can open them read-only;
- migrations, foreign keys, transactions and BLOBs are proven on the real targets;
- the probe schema contains no canonical finance model;
- Phase 016 can now introduce the first real durable financial contract: currency and exact money representation, without revisiting persistence technology.
