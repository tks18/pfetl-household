# Phase 186 - Structural Reconciliation

**Target release:** `v1.0.0-beta.1`  
**Expected effort:** 10-14 focused hours  
**Previous:** Phase 185 - MMBAK Migration Dry-Run, Review and Rollback UX  
**Next:** Phase 187 - Account Balance Reconciliation  
**Risk:** High - certification architecture and false-parity risk  
**Release result:** PFETL can produce a deterministic, provenance-backed structural reconciliation report proving that the migrated canonical Household has the expected entity universe and referential structure without re-running Money Manager mapping logic.

## 1. Outcome

Start M15 by building the reconciliation framework and proving **structural parity** for the migrated Household.

This phase does not prove financial amount parity yet. It proves that the canonical structure produced by M14 is complete, internally coherent and traceable to the source observations that M14 already mapped.

The phase ends with a durable `StructuralReconciliationReport` that later M15 phases can cite as an input rather than re-querying ad hoc.

## 2. M15 authority boundary

M14 owns source interpretation and mapping.

M15 owns certification of the result.

The dependency is:

```text
MMBAK source
   |
   v
M14 reader/mappers
   |
   +--> MigrationSource
   +--> MigrationSnapshot
   +--> MigrationEntityMap
   +--> MigrationRun / dry-run / commit report
   |
   v
canonical PFETL Household
   |
   v
M15 reconciliation
```

Phase 186 MUST NOT:

- reinterpret raw source columns to create a second mapping engine;
- allocate new canonical IDs;
- repair missing migrated entities automatically;
- infer identity by names, dates, amounts or fuzzy matching;
- mutate canonical financial state;
- change migration provenance to make reconciliation pass.

If reconciliation discovers a mapping defect, report it as a blocking M14/M15 defect. Fix the owning migration contract deliberately, then rerun migration and reconciliation.

## 3. Evidence inputs

The reconciliation service consumes only explicit evidence:

```text
MigrationSourceId
MigrationSnapshotId
MigrationRunId
MigrationEntityMap rows
Migration dry-run/commit summary
canonical Household read repositories
canonical Evidence read repositories where relevant
```

Private certification execution may additionally compare privacy-safe expectations derived from the two approved Money Manager fixtures. Those fixture expectations are test/certification data, not runtime business logic.

## 4. Reference longitudinal fixture facts

The approved private fixture pair establishes the following structural oracle.

Earlier snapshot:

```text
Account Groups  20
Accounts        72
Categories     209
Transactions  1183
Currencies       2
Budgets          2
Budget amounts   2
Photos           2
Tags             2
Transfer groups 146
```

Later snapshot:

```text
Account Groups  20
Accounts        75
Categories     212
Transactions  1355
Currencies       2
Budgets          2
Budget amounts   2
Photos           2
Tags             2
Transfer groups 161
```

The earlier 1,183 transaction UIDs all remain present in the later snapshot. M15 uses that fact to certify identity continuity, not to create identity.

## 5. Reconciliation vocabulary

Introduce one typed result model shared across M15:

```kotlin
enum class ReconciliationStatus {
    PASS,
    EXPLAINED_DIFFERENCE,
    FAIL,
    NOT_APPLICABLE,
}

enum class ReconciliationSeverity {
    INFO,
    WARNING,
    BLOCKING,
}
```

A row/result should contain conceptually:

```kotlin
data class ReconciliationCheck(
    val checkId: String,
    val domain: ReconciliationDomain,
    val status: ReconciliationStatus,
    val severity: ReconciliationSeverity,
    val expected: ReconciliationValue?,
    val actual: ReconciliationValue?,
    val delta: ReconciliationValue?,
    val explanationCode: String?,
    val evidenceRefs: List<ReconciliationEvidenceRef>,
)
```

Do not use free-form strings as the only machine-readable result.

## 6. Zero-unexplained-difference rule

M15 uses a strict distinction:

```text
zero difference
    -> PASS

non-zero difference with an approved semantic reason
    -> EXPLAINED_DIFFERENCE

non-zero difference without an approved reason
    -> FAIL
```

`EXPLAINED_DIFFERENCE` is not a loophole.

Every allowed explanation must be represented by a stable typed code and owned by an earlier phase contract, for example:

- historical/source-deleted Category retained canonically;
- source PHOTO metadata preserved without bytes because bytes are unavailable;
- source table observed empty and intentionally mapped to no canonical state;
- Money Manager implementation metadata intentionally excluded from PFETL domain.

Do not accept "different because PFETL is different".

## 7. Certification run identity

Create a durable reconciliation-run identity conceptually:

```text
ReconciliationRunId
MigrationSourceId
MigrationSnapshotId
MigrationRunId
canonical household fingerprint/version
startedAt
completedAt
result
```

A report must be bound to exactly one migrated canonical state.

If canonical financial state changes after report creation, the report remains historical evidence but is no longer valid as the current replacement certificate.

## 8. Household state fingerprint

Reuse an existing stable database/state generation mechanism where one exists. Do not invent a full database hash on every UI read.

For certification, capture enough state identity to detect stale reports, such as:

```text
household schema version
migration run id
latest financial mutation generation/revision
relevant row counts
optional stable certification digest
```

The exact implementation may follow repository conventions, but Phase 194 must be able to prove that all M15 reports refer to the same unchanged candidate Household.

## 9. Structural domains

At minimum reconcile:

```text
Currencies
Account Groups
Accounts
Account behavior/profile attachments
Categories
Tags
Budgets + budget amount rows
Transactions by canonical kind
TransferPairs
Transfer fee relationships
Opening-balance rows
Migration provenance mappings
Evidence provenance items/links for source PHOTO rows
```

Specialized financial semantics are certified in later phases, but their structural existence belongs here.

## 10. Count reconciliation

Build count checks from the M14 committed candidate report and canonical stores.

Examples:

```text
M14 committed Accounts = canonical Accounts mapped to this lineage
M14 committed Categories = canonical Category mappings
M14 committed source transaction rows = canonical mapped transaction legs
M14 committed transfer groups = canonical TransferPairs mapped from txUidTrans
```

Never compare only global database totals if native PFETL state may coexist. Filter by migration provenance lineage where the contract supports it.

## 11. Identity uniqueness

Prove:

```text
one source identity key -> exactly one canonical target id
one mapping row -> target exists
no canonical target is accidentally claimed by incompatible source identities
```

The permitted cardinality is domain-aware.

For example one Money Manager transfer group maps to one `TransferPairId` plus its two canonical TransactionIds. That is explicit aggregate mapping, not a duplicate identity failure.

## 12. Referential integrity checks

Beyond SQLite FK enforcement, certify semantic references:

- every mapped Account references a valid Group and Currency where required;
- every mapped Category parent is valid or explicitly root;
- every mapped INCOME uses an Income Category;
- every mapped EXPENSE uses an Expense Category;
- mapped TRANSFER legs have no Category;
- every TransferPair references exactly two compatible canonical legs;
- every fee relationship references exactly one canonical Expense fee;
- every Budget target resolves according to the M14 budget mapping contract;
- every migrated Tag association references live canonical targets;
- every EvidenceLink target exists.

## 13. Historical/deleted source entities

Do not equate "not currently active in Money Manager UI" with "should not exist canonically".

Historical/source-deleted Categories and other source metadata retained under M14 must reconcile as preserved history when they are required by source references.

The supplied later fixture is expected to have:

```text
unresolved transaction Category UIDs = 0
missing Category parent UIDs         = 0
```

when historical/deleted Category rows are included.

Any unresolved Category reference in this fixture is therefore a blocking defect, not an expected gap.

## 14. Transaction-kind structural oracle

For the later private fixture the source rows are observed as:

```text
DO_TYPE 0 = 180 Income
DO_TYPE 1 = 804 Expense
DO_TYPE 3 = 161 transfer-out legs
DO_TYPE 4 = 161 transfer-in legs
DO_TYPE 7 = 49 opening balances
```

The structural reconciliation must prove the canonical mapped population preserves the corresponding semantic kinds after M14 mapping.

This phase does not yet compare money totals by type; Phase 188/189 does.

## 15. Signed correction populations

Structural checks must explicitly retain the correction populations discovered during archaeology:

```text
later fixture negative Income rows  = 23
later fixture negative Expense rows = 1
```

Expected canonical semantics:

```text
negative source Income  -> INCOME with negative entered amount
negative source Expense -> EXPENSE with negative entered amount
```

A migration that converted either population to a different canonical kind fails Phase 186 before financial reconciliation begins.

## 16. Transfer structure

For the later fixture:

```text
161 source txUidTrans groups
= 161 canonical TransferPairs
= 161 TRANSFER_OUT legs
+ 161 TRANSFER_IN legs
```

Every reference-fixture group contains exactly one type-3 and one type-4 source row.

Certify:

- no orphan transfer leg;
- no TransferPair with more/fewer than two canonical legs;
- source group identity traceable through provenance;
- no date/amount heuristic pairing evidence exists in the implementation path.

## 17. Transfer-fee structure

Where M14 identifies a source transfer-fee group, structural reconciliation expects:

```text
TransferPair
+ one linked canonical EXPENSE fee
```

The fee MUST NOT appear as a third transfer leg.

If the private fixture has only one observed fee case, preserve it as an explicit regression fixture rather than generalizing cardinality from one observation.

## 18. Evidence structure

For each migrated source PHOTO row:

```text
source PHOTO provenance exists
```

Then exactly one of these must be true:

```text
bytes supplied and retained
    -> EvidencePayload + EvidenceItem + EvidenceLink valid

bytes unavailable
    -> no fabricated EvidencePayload
    + explicit unresolved/missing-byte migration issue/provenance
```

Two source PHOTO rows are present in the approved fixture.

## 19. Source immutability re-check

Certification should record the source file SHA-256/fingerprint captured by Phase 173 and assert it still matches the MigrationSnapshot evidence.

The reconciliation engine opens source artifacts only through the approved read-only/private certification path when a source re-check is explicitly requested.

Normal structural reconciliation from M14 evidence does not need to reopen the source.

## 20. Report model

Create a durable, privacy-safe report conceptually:

```kotlin
data class StructuralReconciliationReport(
    val runId: ReconciliationRunId,
    val sourceId: MigrationSourceId,
    val snapshotId: MigrationSnapshotId,
    val migrationRunId: MigrationRunId,
    val householdStateRef: HouseholdStateRef,
    val checks: List<ReconciliationCheck>,
    val blockingFailureCount: Int,
    val explainedDifferenceCount: Int,
    val result: CertificationResult,
)
```

Persist normalized results if that matches repository architecture, or serialize an immutable local certification artifact. Do not persist private transaction descriptions merely for reporting.

## 21. UI / operator surface

Expose a developer/operations-safe reconciliation surface under Migration/Diagnostics, not as a normal daily-finance screen.

Required summary:

```text
Structural reconciliation
Snapshot: <private-safe label>
Result: PASS / FAIL
Checks passed
Explained differences
Blocking failures
Run timestamp
```

Drill-down shows typed check IDs and minimal entity labels only where needed.

Do not dump raw source rows.

## 22. Staleness UX

If Household state changes after certification:

```text
Structural reconciliation: STALE
```

Do not continue displaying a green certified badge from an older candidate state.

Phase 194 consumes only non-stale reports.

## 23. Failure semantics

Failures are read-only and non-destructive.

A failing check:

- does not mutate the canonical entity;
- does not auto-repair provenance;
- does not delete extra state;
- does not continue to later certification as PASS;
- records enough typed evidence for the owning defect to be diagnosed.

Unexpected repository/read failure means certification `INCOMPLETE/FAIL`, never `PASS with warning`.

## 24. Concurrency

Reconciliation reads must observe a stable candidate state.

Preferred strategy:

- use a DB read transaction/snapshot where sufficient;
- or briefly coordinate through the existing Household Write Gate to acquire a stable state reference before long read-only analysis;
- never hold a global write gate while rendering UI or waiting for user interaction.

If canonical state changes during a non-snapshot reconciliation, mark the run stale/incomplete and rerun.

## 25. Performance

Structural reconciliation should be linear or near-linear in mapped entity count.

Do not execute N+1 source/canonical lookups for 100k transactions.

Use batched queries keyed by provenance/source kind and set-based integrity checks.

Synthetic gate should include at least:

```text
100 Accounts
500 Categories
100k transactions
10k TransferPairs
thousands of provenance mappings
```

## 26. Tests

Automated tests must cover:

- exact private-fixture count oracle through sanitized fixture expectations;
- missing mapped Account;
- duplicate source mapping;
- mapping target missing;
- wrong Category kind;
- unresolved Category reference in the reference fixture;
- negative Income incorrectly mapped as Expense;
- negative Expense incorrectly normalized positive;
- orphan transfer leg;
- three-leg TransferPair;
- transfer fee incorrectly treated as transfer leg;
- PHOTO metadata with no bytes and no fabricated payload;
- stale Household state;
- unrelated native PFETL entities not falsely counted against migration lineage;
- report persistence/serialization round trip;
- read failure produces non-pass result.

## 27. Manual QA

Using the later private MMBAK migration candidate:

1. run Phase-185 migration successfully;
2. run Structural Reconciliation;
3. verify the displayed privacy-safe counts match the approved fixture facts;
4. open each failed/explained check drill-down;
5. mutate one harmless native test entity and confirm staleness behavior follows the state-reference contract;
6. restore/recreate the candidate and confirm a clean run returns PASS.

## 28. Static audit

Search M15 production code for prohibited patterns:

```text
source name matching
source amount/date fuzzy matching
canonical ID allocation inside reconciliation
auto-fix / auto-delete on reconciliation failure
abs() sign normalization
negative INCOME -> EXPENSE
raw source rows written to logs
```

Every hit must be removed or explicitly proven unrelated.

## 29. Completion checklist

- [ ] Reconciliation has a durable run/state identity.
- [ ] M15 consumes M14 mappings instead of remapping source rows.
- [ ] Structural domains are reconciled by lineage/provenance.
- [ ] Historical Categories are preserved correctly.
- [ ] Reference fixture expects zero unresolved Category references.
- [ ] Signed Income/Expense correction populations preserve kind.
- [ ] 161 later transfer groups reconcile to 161 valid TransferPairs.
- [ ] PHOTO metadata never fabricates Evidence bytes.
- [ ] Reports become stale after candidate-state mutation.
- [ ] Failures are read-only and cannot auto-repair truth.
- [ ] Private fixture source files remain unchanged.
- [ ] Phase 187 can consume a PASS structural report.

## 30. Handoff

Phase 187 takes the structurally certified candidate and proves **Account balance parity**. It must reuse the Phase-186 reconciliation run/state identity so balance checks are tied to the same candidate Household, and it must reconcile raw Account truth before any liability/card presentation projection.
