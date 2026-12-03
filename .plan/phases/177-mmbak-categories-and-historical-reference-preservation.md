# Phase 177 - MMBAK Categories and Historical Reference Preservation

**Target release:** `v0.15.0`  
**Expected effort:** 8-12 focused hours  
**Previous:** Phase 176 - MMBAK Account Behavior, Credit and Debit Link Migration  
**Next:** Phase 178 - MMBAK Income, Expense, Rebate and Opening-Balance Migration  
**Risk:** Historical classification integrity  
**Release result:** All source income/expense categories, including archived historical rows, receive stable canonical identity and safe parent/kind semantics; unresolved references are representable without fabricated replacements.


## 1. Outcome

Migrate the complete source Category universe, not only today's visible selector tree.

Later reference facts:

```text
212 Categories
52 TYPE 0 income
160 TYPE 1 expense
38 rows C_IS_DEL = 1
0 physically unresolved transaction category UIDs
0 physically missing category-parent UIDs
```

The importer still needs an unresolved path for other backups.

## 2. Kind mapping

Confirmed:

```text
TYPE 0 -> CategoryKind.INCOME
TYPE 1 -> CategoryKind.EXPENSE
```

Unknown TYPE is blocking. Never choose kind from name or transaction sign.

Category kind is immutable after canonical insertion.

## 3. Parent mapping

Source root sentinel values such as empty/`0` map to `parentId = null`.

Non-root `pUid` resolves through the migration entity map. Validate:

- parent exists;
- parent has same CategoryKind;
- child is not its own ancestor;
- B1 root+child depth remains satisfied.

If a future backup has an unresolved parent UID, preserve that UID in migration provenance and mark the category `PARENT_UNRESOLVED`; do **not** attach it to an invented "Other" parent.

## 4. Historical/deleted Category rows

For `ZCATEGORY`, `C_IS_DEL=1` maps to canonical archived/non-selector lifecycle while keeping the Category historically resolvable.

Do not delete it after transactions migrate.

Source `STATUS`, sync fields and timestamps remain provenance unless a canonical meaning is explicitly defined here.

## 5. Selector visibility

Active source categories map to active/selector-visible canonical state subject to canonical constraints. Archived source categories remain hidden from normal new-entry selectors but available in historical detail and analytics labels.

## 6. Ordering

`ORDERSEQ` maps to canonical sort order. Longitudinal source order updates are mutable metadata and use Phase-174 local-divergence protection.

The supplied snapshots have 31 existing Category rows with raw source changes; 26 include `ORDERSEQ` changes while source update/sync metadata also changes. Migration change detection therefore must not treat sync timestamps as financial/category identity changes.

## 7. Transaction-reference preflight

Before Phase 178 commit, classify every source transaction category reference:

```text
RESOLVED_ACTIVE
RESOLVED_ARCHIVED
UNRESOLVED_SOURCE_UID
NOT_APPLICABLE
```

For the supplied latest reference, all non-empty DO_TYPE 0/1 Category UIDs physically resolve and kind mismatches are zero.

## 8. Unresolved reference representation

If another MMBAK contains a transaction pointing to a missing category source UID:

- do not manufacture CategoryId;
- preserve source UID in migration provenance;
- allow the transaction migration candidate to use the canonical historical-unresolved seam already reserved by Phase 027/099;
- expose the issue in dry-run/reconciliation.

Whether commit is allowed depends on the transaction phase's severity policy; silent reassignment is never allowed.

## 9. Name normalization

Names may be Unicode and duplicate across branches/kinds. Identity is source UID, never name.

Reject/control unsafe extreme strings while preserving original text in source observation. Two categories with the same display name remain separate canonical IDs.

## 10. Source changes vs PFETL changes

Later source rename/reparent/order/archive change may update canonical metadata only if canonical state still matches `lastCanonicalImportHash`. If the user changed PFETL Category locally, dry-run reports the conflict with source and PFETL values side-by-side.

A source kind change for an existing UID is a hard conflict because canonical kind is immutable.

## 11. Tests

- 52/160 type mapping on private reference dry-run;
- all 212 source UIDs map exactly once;
- 38 source-deleted rows remain historical, not hard-deleted;
- root sentinel mapping correct;
- same-kind parent required;
- synthetic missing parent preserved as issue, not guessed;
- synthetic missing transaction category remains unresolved provenance;
- duplicate names do not merge;
- later order-only change updates only when canonical untouched;
- source kind mutation hard-conflicts.

## 12. Completion checklist

- [ ] Every source Category row has stable mapping.
- [ ] Kind comes only from confirmed TYPE mapping.
- [ ] Historical/deleted rows remain resolvable.
- [ ] Parent graph passes bounded-depth/cycle checks.
- [ ] Unresolved IDs have an explicit non-fabricating path.
- [ ] Reference fixture correctly reports zero unresolved UIDs.

## 13. Handoff

Phase 178 may now map signed INCOME/EXPENSE/opening rows with stable Account/Category identities and can distinguish resolved historical categories from genuinely missing source IDs.
