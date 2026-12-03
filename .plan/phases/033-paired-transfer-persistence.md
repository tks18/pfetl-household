# Phase 033 - Paired Transfer Persistence

**Expected effort:** 2-3 hours  
**Previous:** Phase 032 - Expense Entry Experience  
**Next:** Phase 034 - Transfer Creation Service and Validation  
**Risk:** High - first multi-row financial aggregate  
**Runtime behavior change:** shared persistence only; no transfer UI yet  
**Schema/persistence change:** yes

## 1. Outcome

Introduce the canonical persisted transfer aggregate. One logical transfer is represented by one `TransferPair` plus exactly two `TransactionRecord` rows: one `TRANSFER_OUT` and one `TRANSFER_IN`. Creation of those three records is atomic inside `household.db`.

This phase establishes representation and repository behavior only. It does not expose a user-facing create command or Android transfer editor.

## 2. Why this phase follows Phase 032

Phases 027-032 established one transaction vocabulary, sign policy, account deltas and proven income/expense persistence. Transfer persistence must reuse that vocabulary instead of inventing a parallel ledger.

The supplied Money Manager schema-19 evidence constrains the design: non-empty `txUidTrans` values form transfer groups; in the later backup every observed group contains exactly one `DO_TYPE=3` row and one `DO_TYPE=4` row. The group value is not either row UID. Household therefore preserves two physical ledger rows but gives the logical group its own typed `TransferPairId`.

## 3. Inherited state

Phase 032 guarantees:
- `TransactionRecord` and `TransactionKind` exist;
- `TRANSFER_OUT` and `TRANSFER_IN` are reserved canonical kinds with sign semantics defined by Phase 027;
- account identity/currency/lifecycle and balance queries exist;
- income and expense persistence already use the canonical transaction table;
- no transfer rows are created by production application code yet.

## 4. Target state

Conceptual aggregate:

```text
TransferPair
  transferPairId
  transferOutTransactionId
  transferInTransactionId
  createdAt
  updatedAt

TransactionRecord OUT
  transactionId = independent ID
  kind = TRANSFER_OUT
  accountId = source
  transferPairId = pair ID
  enteredAmountMinor = positive magnitude
  accountDeltaMinor = negative magnitude

TransactionRecord IN
  transactionId = independent ID
  kind = TRANSFER_IN
  accountId = destination
  transferPairId = pair ID
  enteredAmountMinor = positive magnitude
  accountDeltaMinor = positive magnitude
```

`TransferPairId` is the canonical logical identity. Neither transaction ID is the pair identity.

## 5. Files and symbols in scope

### Create
- `shared/.../feature/transactions/domain/TransferPair.kt`
- `shared/.../feature/transactions/application/port/TransferRepository.kt`
- `shared/.../feature/transactions/data/SqlDelightTransferRepository.kt`
- `shared/src/commonMain/sqldelight/household/TransferPair.sq`
- focused common/database tests such as `PairedTransferPersistenceTest.kt`

### Modify
- canonical `TransactionRecord` mapping only as needed to persist/read `transferPairId`;
- household schema and next monotonic migration;
- `AndroidAppGraph` only to make the repository constructible for later phases, without exposing a UI action.

### Explicitly do not modify
- income/expense sign rules;
- transaction entry screens;
- card settlement;
- automation;
- transfer fees;
- transfer-as-expense reporting;
- MMBAK migration;
- evidence database;
- Windows UI.

## 6. Persistence design

Create a `transfer_pair` table whose business key is `transfer_pair_id`. Store the two leg transaction IDs as required references and enforce that they are distinct. Keep transaction rows in the existing `transaction_record` table.

The repository write boundary must be one SQLite transaction:

```text
BEGIN
  validate no IDs already exist
  insert TRANSFER_OUT
  insert TRANSFER_IN
  insert transfer_pair referencing both
COMMIT
```

If ordering constraints make pair-first insertion cleaner, use deferred/appropriate FK design, but never disable FK enforcement to make the insert work.

Required constraints/invariants:
- pair ID unique;
- out/in transaction IDs unique and distinct;
- both referenced rows exist;
- both rows carry the same `transferPairId`;
- source and destination account IDs differ;
- same-currency pair uses equal absolute minor-unit amounts;
- out delta is negative and in delta positive;
- no category is required for either transfer leg.

Do not persist Money Manager's `txUidTrans`; that belongs to migration provenance in the later migration milestone.

## 7. Repository contract

`TransferRepository` should expose aggregate-oriented operations, not generic SQL-shaped methods. At this phase it needs enough to persist and read a complete pair for tests and later services, e.g. conceptual operations:

```text
insertPair(pair, outLeg, inLeg)
getPair(TransferPairId)
```

Do not expose `insertTransferOut()` and `insertTransferIn()` as independent public application operations. That would make partial transfers representable.

The SQLDelight adapter maps generated rows into domain objects before returning them.

## 8. Implementation sequence

1. Extend the canonical transaction persistence shape with nullable `transfer_pair_id` if not already present.
2. Add `TransferPair` domain type and validate distinct leg IDs.
3. Add `transfer_pair` schema, FK/indexes and migration.
4. Add SQL queries to insert/read pair and its legs.
5. Implement `SqlDelightTransferRepository` with one database transaction for the aggregate write.
6. Add failure injection/test seam proving rollback after the first/second write.
7. Add balance/query regression tests proving transfer rows do not enter income/expense/opening-balance queries.
8. Run migration/fresh-schema equivalence and inherited gates.

## 9. Tests

Required:
- one pair persists exactly two transaction rows;
- transaction IDs and pair ID are three distinct identities;
- source == destination rejected;
- same-currency absolute amounts reconcile exactly;
- out/in signs and account deltas match Phase 027;
- pair read reconstructs both legs deterministically;
- injected failure after first leg leaves no leg/pair;
- injected failure after second leg leaves no leg/pair;
- deleting/inserting unrelated income/expense remains unaffected;
- income, expense and opening-balance aggregate queries exclude transfer legs;
- migration from Phase-032 schema succeeds and fresh schema is equivalent.

## 10. Non-goals

Do not implement transfer creation UX, cross-currency conversion, editing, deletion, fees, recurrence, card settlement or reporting classification.

## 11. Completion checklist

- [ ] `TransferPairId` is a first-class logical identity.
- [ ] Exactly two physical transaction legs represent one transfer.
- [ ] Aggregate persistence is atomic.
- [ ] Same-account and malformed pairs cannot persist.
- [ ] Transfer legs do not contaminate income/expense/opening-balance aggregates.
- [ ] Migration and rollback tests pass.
- [ ] No source-specific `txUidTrans` semantics leak into the canonical model.

## 12. Commit

`feat(transfers): add atomic paired transfer persistence`

## 13. Handoff to Phase 034

Phase 034 may assume the repository can atomically persist/read a valid `TransferPair` with two canonical transaction legs. It must add the application-level creation command and validation policy; it must not redesign persistence.
