# Phase 180 - MMBAK Transfer Fee Group Migration

**Target release:** `v0.15.0`  
**Expected effort:** 8-12 focused hours  
**Previous:** Phase 179 - MMBAK Paired Transfer Migration  
**Next:** Phase 181 - MMBAK Credit, Debit and Installment-State Migration  
**Risk:** Three-row aggregate reconstruction  
**Release result:** Observed Money Manager transfer-fee groups become one existing TransferPair plus one separately classified canonical EXPENSE fee linked by stable provenance, with no third transfer leg or double counting.


## 1. Outcome

Interpret `txUidFee` after TransferPairs exist.

Reference evidence contains exactly one non-empty fee group with three rows:

```text
DO_TYPE 3 transfer leg
DO_TYPE 4 transfer leg
DO_TYPE 1 expense
```

The source fee-group ID is a grouping key, not a transaction ID.

## 2. Preclassification ownership

Phase 178 must reserve DO_TYPE 1 rows participating in a fee group. Phase 180 is their sole canonical creator.

A fee row can never be imported once as ordinary Expense and again as transfer fee.

## 3. Fee aggregate validation

For each non-empty `txUidFee`:

- exactly one source fee Expense row;
- fee Expense source UID not shared by another fee group;
- group identifies/contains the same transfer legs already mapped by Phase 179;
- fee Account/Category/Currency resolve;
- amount is a valid canonical EXPENSE signed amount;
- related `TransferPairId` resolves.

Malformed fee group is blocking/review, never silently downgraded to an unrelated Expense.

## 4. Canonical representation

```text
TransferPair
├── TRANSFER_OUT
├── TRANSFER_IN
└── linked fee TransactionId -> EXPENSE
```

Fee keeps its EXPENSE Category. `feeForTransferPairId`/equivalent provenance link points to the Pair.

Fee remains a normal Expense in analytics exactly once.

## 5. Signed fee

Use Phase-027 EXPENSE semantics, including a theoretically negative fee correction if source evidence contains one. Do not clamp fee to positive or invent a `FEE` TransactionKind.

## 6. Identity

Map:

```text
source txUidFee
→ migration fee-group observation / related TransferPairId

source fee INOUTCOME.uid
→ canonical fee TransactionId
```

Do not create a new financial aggregate ID merely to mirror `txUidFee` if the canonical model does not need one.

## 7. Editing/history

Migration establishes initial historical truth only. Later PFETL edits use the canonical Phase-039 aggregate rules. Re-import with changed source fee financial semantics hard-conflicts rather than overwriting a locally edited fee.

## 8. Tests

- reference-shaped 3/4/1 group links one fee;
- fee excluded from Phase-178 ordinary creation;
- fee Category must be EXPENSE or unresolved historical path;
- missing Pair blocks;
- duplicate fee row/group blocks;
- fee counted exactly once in M6 expense analytics;
- transfer-as-expense reporting cannot double-count fee;
- rerun idempotent;
- transaction failure rolls back fee + link + provenance.

## 9. Completion checklist

- [ ] Fee is a separate EXPENSE, never third transfer leg.
- [ ] txUidFee stays provenance/grouping identity.
- [ ] Ordinary Expense mapper cannot duplicate it.
- [ ] Analytics sees fee once.
- [ ] Canonical Pair/fee edit rules remain unchanged.

## 10. Source pre-index

During dry-run, build a bounded/indexed classification of non-empty `txUidFee` group IDs before ordinary Expense mapping commits. The classifier records only source UIDs/group IDs needed to prevent duplicate row ownership; it does not retain entire transaction objects indefinitely.

A source row may belong to at most one canonical financial ownership path:

```text
ordinary income/expense/opening
paired transfer leg
transfer-linked fee expense
```

Any overlap outside the confirmed 3/4/1 pattern is `SOURCE_ROW_OWNERSHIP_CONFLICT`.

## 11. Application-service path

Create/link the fee through the same canonical Expense validation and Transfer aggregate service used by normal PFETL operations. Migration must not insert raw `transaction_record` SQL that bypasses:

- signed Expense delta derivation;
- Category-kind validation;
- Account/currency validation;
- fee→TransferPair referential rules.

The migration layer supplies stable IDs/provenance, not a second financial engine.

## 12. Commit boundary

Fee Transaction + link-to-TransferPair + migration mapping/observation commit in one `household.db` transaction. If the fee validation fails, the pre-existing migrated TransferPair remains valid but the M14 run is blocked/incomplete until the fee issue is resolved; do not mutate the Pair to hide the source fee.

## 13. Change detection

Financial semantic hash for a fee includes:

```text
fee transaction source UID
fee-group source UID
mapped TransferPairId relation
Account
Category
signed amount
currency
financial date
```

Changes hard-conflict on longitudinal import. Sync timestamps do not.

## 14. Diagnostics

Dry-run shows counts such as:

```text
fee groups observed
valid 3/4/1 groups
malformed fee groups
new fees
unchanged fees
hard conflicts
```

Do not print fee amount/description to ordinary logs.

## 15. Manual acceptance

Using the private reference, confirm exactly one non-empty fee group is classified as one existing Pair + one Expense fee, and that M6 expense totals include it once. Inspect the same Pair from Account movement surfaces to prove the fee does not become a third transfer leg.

## 16. Non-goals

No generic banking-fee classifier. No heuristic search for "fee" descriptions. No creation of a Fee domain entity. No transfer-as-expense policy changes.


## 17. Handoff

Phase 181 can now derive card/debit/installment state from fully reconstructed ledger history without needing to reinterpret transfer-fee rows.
