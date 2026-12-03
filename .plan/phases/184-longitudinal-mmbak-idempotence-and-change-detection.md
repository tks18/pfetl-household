# Phase 184 - Longitudinal MMBAK Idempotence and Change Detection

**Target release:** `v0.15.0`  
**Expected effort:** 8-12 focused hours  
**Previous:** Phase 183 - MMBAK Photos into Canonical Evidence  
**Next:** Phase 185 - MMBAK Migration Dry-Run, Review and Rollback UX  
**Risk:** Longitudinal correctness  
**Release result:** Importing the earlier then later supplied MMBAK produces only true additions/approved metadata changes, preserves all canonical IDs, and detects source mutation or local PFETL divergence explicitly.


## 1. Outcome

Turn the two supplied backups into a permanent longitudinal migration oracle.

This phase is not just another mapper test. It proves the entity-map architecture under real snapshot evolution.

## 2. Observed delta oracle

Private reference:

```text
ASSETGROUP       20 -> 20   (+0 / -0)
ASSETS           72 -> 75   (+3 / -0)
ZCATEGORY       209 -> 212  (+3 / -0)
INOUTCOME      1183 -> 1355 (+172 / -0)
CURRENCY          2 -> 2
BUDGET             2 -> 2
BUDGET_AMOUNT      2 -> 2
PHOTO              2 -> 2
TAG                2 -> 2
```

New transaction kinds among the +172:

```text
INCOME       +40
EXPENSE     +102
TRANSFER_OUT +15
TRANSFER_IN  +15
```

No new opening-balance rows.

## 3. Stable financial history oracle

All 1,183 original transaction UIDs exist in the later snapshot and every complete source row is unchanged.

Required result after importing later snapshot into the same migration lineage:

```text
existing canonical TransactionIds unchanged
existing financial fields unchanged
172 new source transaction rows mapped once
15 new TransferPairs
```

No "refresh" rewrite of old financial rows.

## 4. Mutable metadata oracle

All old Account/Group/Currency/Budget/Photo/Tag source UIDs remain. Category has 31 existing rows with raw changes:

- all 31 change source update/sync metadata;
- 26 change `ORDERSEQ`;
- no observed existing Category changes name/kind/parent/lifecycle in the supplied pair.

The change detector must distinguish volatile source metadata from canonical semantic changes.

## 5. Dual fingerprints

For every source entity observation persist:

```text
raw row hash
semantic migration hash
```

This lets diagnostics say:

```text
RAW_CHANGED_BUT_SEMANTICALLY_EQUAL
SOURCE_SEMANTIC_CHANGED
UNCHANGED
NEW
MISSING
```

without reinterpreting sync timestamps as user edits.

## 6. Local PFETL divergence simulation

Test this sequence:

```text
import earlier snapshot
rename/reorder a canonical Category locally
import later snapshot where source ORDERSEQ also changed
```

Result:

```text
CONFLICT_REVIEW
```

not source overwrite and not local overwrite.

For a source change where canonical still equals last imported fingerprint, automatic metadata update may be proposed.

## 7. Transaction mutation simulation

Take earlier synthetic/source-shaped fixture, change amount/date/Account/Category of an existing transaction UID, then import as a later snapshot.

Result must be:

```text
HARD_TRANSACTION_CONFLICT
```

The migration does not mutate the existing PFETL Transaction.

## 8. Source deletion simulation

The supplied snapshots have no removed UIDs. Add synthetic later fixture missing an earlier Account/Category/Transaction.

Required:

- no automatic canonical hard delete;
- transaction absence never voids canonical history automatically;
- Category/Account absence becomes review signal unless a confirmed lifecycle flag proves state transition.

## 9. Snapshot replay matrix

Run at least:

```text
A only
A then A
A then B
A then B then B
B only
B then A (older snapshot after newer)
```

`B then A` must not delete new canonical entities. Older observation is recorded but cannot roll back lineage state silently.

## 10. Source lineage mismatch

Try importing an unrelated synthetic v19 database into the existing lineage. If stable mapped anchors conflict or overlap is insufficient/contradictory, block association and require a new `MigrationSourceId`.

## 11. Performance

Longitudinal diff must use indexed entity-map lookups/batched source scans. Do not load 100k source/canonical rows into giant maps solely for diffing.

Benchmark synthetic 100k transactions and 10k metadata entities; memory should remain bounded by batch/page size rather than total history.

## 12. Reconciliation output

Produce privacy-safe counts:

```text
new
unchanged
metadata changed
volatile-only changed
local/source conflict
hard financial conflict
missing from snapshot
unsupported
```

Explicit review can reveal entity names, but logs/release artifacts use counts and opaque issue IDs.

## 13. Tests

The supplied private pair must certify exact counts above locally. Repository fixtures recreate **synthetic** equivalent counts/patterns without private values.

Add tests for:

- stable ID reuse;
- 172 true additions pattern;
- 15 new pairs pattern;
- metadata order update;
- volatile-only source change;
- local canonical conflict;
- changed existing financial row hard conflict;
- older-after-newer no rollback;
- unrelated lineage rejection.

## 14. Completion checklist

- [ ] Earlier→later import creates only genuine additions/approved metadata changes.
- [ ] All old canonical IDs remain stable.
- [ ] Financial history cannot be rewritten by later source mutation.
- [ ] Local edits cannot be overwritten silently.
- [ ] Raw vs semantic source changes are separated.
- [ ] Older snapshots cannot roll canonical state backward.

## 15. Handoff

Phase 185 can now expose a dry-run/review/commit workflow whose counts and conflict classifications have a proven longitudinal oracle.
