# Phase 022 - Opening Balance Persistence and Semantics

**Target release:** v0.2.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 021  
**Next:** Phase 023 - Account Balance Engine  
**Risk:** Critical  
**Runtime behavior change:** Accounts gain first real financial ledger state through opening-balance records  
**Schema/persistence change:** Yes - initial transaction_record subset

## 1. Outcome

Introduce `OPENING_BALANCE` as the first persisted financial ledger record. This establishes the transaction identity/date/amount skeleton that later income/expense/transfer phases extend, while preserving the confirmed Money Manager rule that opening balances are **not income, expense or transfer**.

## 2. Forensic authority

The supplied Money Manager backups contain `INOUTCOME` rows with `DO_TYPE=7`; Shan explicitly confirmed these are the balances brought into the database when recording began. They must affect account balance but be excluded from income/expense/transfer analytics.

The source stores them as transaction-like rows. Household follows that historical model rather than putting a mutable `openingBalance` column on Account.

## 3. Canonical transaction subset

Create the initial `transaction_record` table/domain with only the fields required now but shaped for later extension:

```text
transaction_id       UUID text PK
kind                 OPENING_BALANCE initially
financial_date       LocalDate encoding
account_id           FK
entered_minor_units  Long
account_delta_minor  Long
currency_id          FK
created_at / updated_at
```

For opening balance:

```text
entered amount = signed user-entered opening amount
account delta  = same signed amount
```

Positive opening balance increases an asset account's ledger balance; negative decreases it. Do not reinterpret negative opening balance as expense.

Do not add category, transfer pair, tags, memo/payee or card fields until their owning phases unless the schema architecture requires nullable columns now and the README explicitly prefers one stable transaction table. If added early, document why and leave them inert.

## 4. One-opening-balance policy

B1 policy: at most one active opening-balance record per account. Enforce with application validation and, where SQLite permits cleanly, a partial unique index on account for kind=`OPENING_BALANCE`.

Editing opening balance updates the existing transaction record while preserving `transactionId`; it is not delete-and-recreate.

Archiving an account does not delete its opening balance.

## 5. Currency invariant

Opening-balance currency must equal Account.currencyId. No FX conversion occurs. A mismatch is rejected before persistence and defended by service tests.

## 6. Files in scope

Create transaction domain skeleton, transaction repository port/SQLDelight adapter, `TransactionRecord.sq`, migration, `SetOpeningBalance`/`EditOpeningBalance` service and focused tests.

Modify Account application composition only enough to expose opening-balance operation. No Android transaction-entry UI yet.

## 7. Implementation sequence

1. Define `TransactionKind.OPENING_BALANCE` and minimal immutable `TransactionRecord`.
2. Define sign/date/currency invariants in pure tests.
3. Add SQL table/indexes/FKs/migration.
4. Implement repository insert/get/update opening-balance queries.
5. Implement `SetOpeningBalance` with account existence/currency/uniqueness checks.
6. Implement edit preserving transaction identity.
7. Add query proving opening balances can be selected separately from income/expense sets.
8. Run migration and `verifyFast`.

## 8. Tests

- positive, zero and negative opening balances persist exactly;
- account delta equals entered amount;
- currency mismatch rejected;
- unknown/archived-account creation policy explicitly tested (archived should reject new mutation);
- second opening balance for same account rejected;
- edit preserves TransactionId;
- account archive preserves existing opening row;
- opening rows excluded from placeholder income/expense/transfer query predicates;
- DB FK integrity;
- migration/fresh schema parity.

## 9. Compatibility

No Money Manager import yet. Phase 178 later maps DO_TYPE=7 source rows to this contract and preserves source UID provenance.

## 10. Non-goals

No balance aggregation yet, income/expense, categories, transfers, transaction UI, migration or analytics screen.

## 11. Completion checklist

- [ ] Opening balance is a ledger record, not Account metadata.
- [ ] At most one opening balance per account is enforced.
- [ ] Editing preserves identity.
- [ ] DO_TYPE=7 semantics are representable exactly.
- [ ] Opening balance cannot leak into income/expense/transfer classification.
- [ ] Tests/migration/`verifyFast` pass.

## 12. Handoff to Phase 023

Phase 023 may assume each account can have zero or one opening-balance transaction with exact signed delta. It must derive account balances from ledger deltas and must not add a mutable balance column.
