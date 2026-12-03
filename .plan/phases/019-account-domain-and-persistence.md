# Phase 019 - Account Domain and Persistence

**Target release:** v0.2.0  
**Expected effort:** 2-3 hours  
**Previous:** Phase 018  
**Next:** Phase 020 - Asset/Liability Classification and Account Behavior  
**Risk:** High  
**Runtime behavior change:** Adds canonical accounts and active account reads; no balances yet  
**Schema/persistence change:** Yes - account table

## 1. Outcome

Introduce the base Account aggregate as stable financial identity: name, group, currency and lifecycle, without repeating Money Manager's kitchen-sink `ASSETS` table.

## 2. Forensic anchor

Source `ASSETS` combines generic account identity with card closing/payment days, transfer-as-expense, auto-pay, SMS fields, linked card/bank asset and group/currency IDs. Household deliberately separates those concerns: base Account now; behavior/classification in Phase 020; visibility/totals/lifecycle policy in Phase 021; credit/debit profiles much later.

## 3. Target contract

```text
Account
  accountId
  name
  groupId
  currencyId
  lifecycle
  sortOrder
  createdAt / updatedAt
```

No balance column. Balance is derived from ledger activity in Phase 023.

No opening-balance column. Opening balance is a first-class ledger record in Phase 022.

No credit-card/debit-card columns. Specialized profiles arrive later.

## 4. Persistence

Create `account` with FKs to `account_group` and `currency`, stable UUID PK, lifecycle and ordering. Use `ON DELETE RESTRICT`; groups/currencies referenced by accounts cannot be destructively deleted.

Queries: get by ID, active ordered list, list by group, insert, rename/reorder/archive primitives needed by later application services.

## 5. Application boundary

Create explicit account repository/application service sufficient for create/rename/archive validation. Do not build generic CRUD framework.

Creation validates referenced active group and currency through application-level orchestration; DB FKs remain final integrity defense.

## 6. Files in scope

Create Account domain/repository/data files and `Account.sq`; migration; tests. Modify composition roots to wire repository. Do not add Android Accounts screen yet, balances, opening balances, account type behavior, card profiles or settings.

## 7. Implementation sequence

1. Define Account immutable domain object.
2. Add SQL table with FKs/restrict behavior.
3. Implement repository mapping and deterministic active listing.
4. Add `CreateAccount` application service with group/currency existence validation.
5. Add rename/archive operations without physical deletion.
6. Test FK/lifecycle behavior and migration.

## 8. Tests

- create with valid active group/currency succeeds;
- unknown group/currency rejected;
- DB FK rejects invalid IDs even if service bypassed in test;
- rename preserves AccountId;
- archive preserves row and relationships;
- active list excludes archived;
- archived account remains fetchable;
- no balance/opening-balance/card fields exist;
- deterministic ordering;
- migration/fresh schema parity.

## 9. Non-goals

No UI, balance engine, classification, include-in-total flag, hidden flag, card/debit profiles, transfers or migration.

## 10. Completion checklist

- [ ] Account identity is stable and minimal.
- [ ] Account references Group and Currency by FK.
- [ ] No mutable balance column exists.
- [ ] No specialized card fields contaminate base Account.
- [ ] Lifecycle is non-destructive.
- [ ] Tests + `verifyFast` pass.

## 11. Handoff to Phase 020

Phase 020 may assume minimal Accounts exist. It must add canonical asset/liability classification and behavior profile semantics without changing Account identity or introducing balances.
