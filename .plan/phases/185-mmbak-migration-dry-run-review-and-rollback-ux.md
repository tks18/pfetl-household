# Phase 185 - MMBAK Migration Dry-Run, Review and Rollback UX

**Target release:** `v0.15.0`  
**Expected effort:** 12-18 focused hours  
**Previous:** Phase 184 - Longitudinal MMBAK Idempotence and Change Detection  
**Next:** Phase 186 - Structural Reconciliation  
**Risk:** Migration orchestration and cutover safety  
**Release result:** Android provides a staged, reviewable, idempotent Money Manager migration flow with mandatory pre-migration recovery point, bounded commit, explicit evidence gaps and rollback through the certified snapshot engine.


## 1. Outcome

Turn M14 mappers into one safe user workflow. No migration writes are allowed before dry-run completes and blocking issues are resolved.

This phase is the `v0.15.0` gate.

## 2. User journey

```text
More / Migration
→ Import from Money Manager backup
→ choose .mmbak
→ Phase-173 structural validation
→ choose/create Money Manager lineage
→ dry-run all mappers
→ review summary + issues
→ optional photo-source selection
→ re-run affected dry-run
→ Create recovery point
→ fresh authentication
→ Commit migration
→ verify post-commit invariants
→ success / rollback option
```

The user never sees a raw SQL migration console.

## 3. Dry-run is pure with respect to canonical state

Dry-run may persist a migration run/snapshot observation/provenance staging record only if those writes cannot make financial/domain state appear migrated. It may not create Accounts, Transactions, Budgets or EvidencePayloads.

Prefer an immutable `MigrationPlan`/candidate model generated from source + current Household + entity maps.

## 4. Summary contract

Show counts by domain:

```text
Currencies
Groups
Accounts
Categories
Income
Income corrections
Expenses
Rebates
Opening balances
TransferPairs
Transfer fees
Cards/debit profiles
Budgets
Tags
Photos retained / unresolved
Empty source features skipped
```

For each:

```text
New
Unchanged
Update proposed
Conflict
Unsupported/needs attention
```

## 5. Issue severity

Typed levels:

```text
INFO
WARNING
REVIEW_REQUIRED
BLOCKING
```

Examples:

- empty repeat table -> INFO;
- source photo bytes unavailable -> WARNING/REVIEW, financial migration may proceed;
- ambiguous Account classification -> BLOCKING for that Account and dependent transactions;
- changed existing transaction financial semantics -> BLOCKING;
- unsupported cross-currency transfer encoding -> BLOCKING for affected aggregate;
- local/source metadata divergence -> REVIEW_REQUIRED.

## 6. Privacy-safe review

Normal summary uses counts. User can expand an issue to see the minimum private label needed to resolve it.

Never copy full transaction descriptions/amount dumps into logs, clipboard diagnostics or crash reports.

## 7. Mandatory pre-migration snapshot

Before first canonical commit of a migration run, create a fresh M11 encrypted `.pfhhsnapshot` recovery point of the current PFETL Household.

Requirements:

- snapshot must be finalized/verified;
- `MigrationRun.preMigrationSnapshotId` stores the recovery reference;
- if snapshot creation fails, migration commit does not start;
- app PIN is not backup passphrase; use configured M11 secret workflow.

This is the authoritative rollback mechanism across both databases.

## 8. Commit ordering

Financial/domain migration inside `household.db` executes as one bounded transaction where practical:

```text
settings/currency roles
Groups/Accounts/profiles
Categories/Tags/Budgets
Transactions
TransferPairs/fees
migration mappings/run state
```

Use the Phase-151 Household Write Gate to prevent concurrent writers during this bounded commit.

Do not hold the gate while waiting for user input or while reading external photo files.

## 9. Evidence/photo commit

After canonical transaction targets exist, migrate resolvable photo bytes through M8's recoverable Evidence protocol.

Because Evidence spans two databases, do not pretend the financial transaction and BLOB import are one SQLite transaction.

Possible post-financial state:

```text
financial migration COMMITTED
photo evidence PARTIAL / NEEDS_ATTENTION
```

That is acceptable when the dry-run told the user source photo bytes were unavailable. It is not financial corruption.

## 10. Durable migration-run state machine

Conceptually:

```text
DRAFT
DRY_RUN_READY
BLOCKED
RECOVERY_POINT_READY
HOUSEHOLD_COMMITTING
HOUSEHOLD_COMMITTED
EVIDENCE_IMPORTING
COMPLETED
COMPLETED_WITH_EVIDENCE_ISSUES
FAILED_RECOVERABLE
ROLLED_BACK
```

Persist enough state to recover after process death without guessing whether canonical commit happened.

## 11. Stale dry-run protection

Record current Household change fingerprint/version when dry-run is created. Before commit:

- verify source snapshot fingerprint unchanged;
- verify relevant Household canonical state still matches the dry-run assumptions;
- verify entity-map version/state unchanged.

If stale, block commit and require re-run.

## 12. Fresh authentication

Migration commit and rollback are sensitive destructive/bulk operations. Require Phase-148 fresh authentication immediately before commit/rollback action.

Background worker cannot start MMBAK migration automatically.

## 13. Post-commit verification

Immediately verify:

- SQL constraints/FKs;
- no duplicate migration keys;
- transaction/transfer aggregate invariants;
- Account balance query runs;
- BudgetProgress query runs for migrated budgets;
- Evidence DB health if photos imported;
- migration counts equal committed candidate counts.

Do not claim Money Manager parity here; M15 owns full reconciliation.

## 14. Rollback

User-visible `Rollback migration` restores the mandatory pre-migration M11 snapshot using Phase-156/157 certified restore.

Rollback does not issue bespoke DELETE statements attempting to reverse thousands of rows. Snapshot restoration is the safe whole-system rollback.

After successful rollback:

- canonical Household/evidence returns to pre-migration point;
- device-local security/preferences remain per M11 restore contract;
- migration run may remain only in external diagnostic/history if the restored DB naturally predates it; do not compromise snapshot exactness to preserve run history.

## 15. Rerun after success

Selecting the same snapshot/lineage again should show nearly everything `Unchanged` and commit zero duplicate canonical entities. A later source snapshot shows only true additions/metadata proposals.

The UI should make that idempotence visible rather than presenting every rerun as a full import.

## 16. Migration mode guardrails

Do not allow migration into an arbitrary non-empty PFETL Household without review. Supported modes:

```text
fresh/empty Household migration
continuation of an existing MigrationSource lineage
```

If unrelated native PFETL financial history exists, dry-run must surface collision/merge risk and may block B1 migration rather than invent a general merge engine.

## 17. Android UI state

Conceptually:

```kotlin
data class MmbakMigrationUiState(
    val source: SourceSummary?,
    val lineage: MigrationLineageSummary?,
    val dryRun: MigrationDryRunSummary?,
    val issues: List<MigrationIssueUi>,
    val recoveryPoint: RecoveryPointUi?,
    val commitState: MigrationCommitUi,
)
```

Long operations run off main thread with progress/cancel semantics. Once the household commit transaction begins, cancellation follows safe database transaction boundaries rather than aborting midway through aggregate creation.

## 18. Accessibility

- all issue severity/state communicated by text/icon, not color only;
- 200% font keeps counts/actions readable;
- screen reader announces source validation state and blocking issue counts;
- confirmation dialogs clearly distinguish `Commit migration` from `Rollback migration`;
- private transaction details are not announced unless the user opens that issue.

## 19. Performance fixture

Synthetic gate at minimum:

```text
100 Accounts
500 Categories
100k transactions
10k transfers
hundreds of budgets/tags
thousands of provenance mappings
photo metadata rows
```

Dry-run memory scales with batch/issue caps, not all raw source rows retained as giant objects.

## 20. Fault injection

Inject failure:

- source read midway;
- entity-map reservation;
- Account/category insert;
- transaction batch;
- TransferPair creation;
- provenance write;
- post-commit verification;
- photo payload retention;
- Evidence link;
- process death after household commit;
- process death during photo import.

Acceptable outcomes are old state, fully committed household state with explicit recoverable evidence issue, or restored pre-migration snapshot. No hidden half-ledger.

## 21. Static prohibited-pattern audit

Search production migration code for:

```text
UPDATE source MMBAK
name/date/amount fuzzy identity matching
Double money conversion
source UID used directly as canonical UUID
abs() to fix signs
negative INCOME converted to EXPENSE
pair transfers by date/amount
fake EvidencePayload without bytes
create repeat rules from empty REPEATTRANSACTION
hard-delete canonical entity because absent in later source snapshot
```

Every hit must be removed or explicitly proven safe.

## 22. v0.15.0 gate

Private local verification against both supplied backups must prove privacy-safe counts:

- earlier and later structural counts match forensic authority;
- earlier import then later import reuses every old canonical identity;
- later adds only observed true additions;
- 23 negative source Income rows remain signed INCOME corrections;
- 1 negative source Expense remains EXPENSE rebate;
- 161 later TransferPairs reconstruct from txUidTrans;
- one observed transfer fee links once;
- zero installment plans are invented from empty/default state;
- two PHOTO metadata rows are either canonical Evidence with supplied bytes or explicitly unresolved, never fabricated;
- source files remain byte-identical.

M15 owns balance/category/behavior parity reconciliation; M14 must nevertheless finish with zero unexplained structural migration errors.

## 23. Tests

Automated suite includes:

- empty/fresh migration;
- same snapshot rerun;
- earlier→later continuation;
- stale dry-run;
- local/source conflict;
- unsupported source encoding;
- pre-migration snapshot failure;
- commit rollback on SQL failure;
- process death recovery;
- Evidence partial recovery;
- M11 rollback to exact pre-migration state;
- accessibility semantics;
- large synthetic performance.

## 24. Completion checklist

- [ ] No canonical write occurs before dry-run/review.
- [ ] Blocking issues prevent commit.
- [ ] Mandatory M11 recovery point exists before commit.
- [ ] Household commit uses Write Gate and bounded transaction.
- [ ] Evidence uses recoverable cross-DB protocol.
- [ ] Rerun is visibly idempotent.
- [ ] Rollback uses certified snapshot restore, not reverse SQL.
- [ ] Private reference pair satisfies the M14 structural oracle.
- [ ] Source MMBAKs remain byte-identical.
- [ ] `v0.15.0` can be tagged only after this gate passes.

## 25. Handoff

Phase 186 starts M15 Structural Reconciliation against the now migrated canonical Household. It must treat the M14 provenance map and dry-run/commit report as evidence, not rerun source mapping logic independently.
