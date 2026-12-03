# Phase 039 - Transfer Fee Semantics and Transfer-as-Expense Policy

**Expected effort:** 2-3 hours  
**Previous:** Phase 038  
**Next:** Phase 040 - Category Picker UX  
**Risk:** High - ledger truth vs reporting semantics  
**Runtime behavior change:** transfer fees supported; transfer-as-expense policy becomes queryable  
**Schema/persistence change:** yes, bounded linkage/policy changes

## 1. Outcome

Complete the transfer financial subsystem by adding optional transfer fees as ordinary `EXPENSE` transactions linked to a `TransferPair`, and define transfer-as-expense as a reporting policy for eligible destination accounts without mutating transfer ledger rows.

## 2. Forensic evidence and canonical interpretation

The supplied Money Manager source contains an observed non-empty `txUidFee` group with three rows: transfer type 3, transfer type 4 and one type 1 expense sharing the fee grouping relationship. Household preserves the meaning, not the source identifier shape.

Canonical model:

```text
TransferPair
  OUT leg
  IN leg
  optional feeTransactionId -> TransactionRecord(kind=EXPENSE)
```

The fee is **not** a third transfer leg. It is an expense and therefore participates in expense/category/account analytics according to ordinary expense rules.

## 3. Fee contract

Fee requires:
- positive expense magnitude;
- fee-paying account;
- expense category compatible with ordinary expense semantics;
- same financial date unless a later explicit requirement proves otherwise;
- stable link to the pair.

Its account delta is negative under the Phase-027 expense policy. If the fee is charged in a different currency from the transfer source, it is still an ordinary expense in the fee account currency; do not force it into the transfer exchange fact.

## 4. Persistence/files in scope

### Modify/create
- `TransferPair` optional fee identity/link;
- schema/migration/query support for fee link with restrictive FK semantics;
- transfer service create/update/delete orchestration where fee is present;
- focused tests.

### Transfer-as-expense policy
Add the smallest typed account-level policy/eligibility seam required by the authoritative account model. Do not build its Settings UI here if that belongs to later account/settings phases.

### Do not modify
- persisted transfer leg kinds/deltas;
- income/expense category trees except using them for fee validation;
- summary/analytics screens;
- cards/loans;
- MMBAK migration.

## 5. Atomicity and lifecycle

Creating a transfer with fee persists pair + two legs + fee as one application operation. If the repository architecture can keep all four writes in one `household.db` transaction, it must. A failure leaves none of the new records.

Editing fee amount/category/account updates the linked expense without changing its `EXPENSE` kind. Removing a fee must follow the canonical lifecycle: the fee transaction becomes `VOIDED` rather than being hard-deleted, and its transfer provenance must remain historically recoverable. Voiding the transfer must atomically VOID the OUT leg, IN leg and any currently linked POSTED fee expense; never leave a POSTED fee attached to a VOIDED transfer pair.

## 6. Transfer-as-expense policy

This is **classification for reporting**, not ledger mutation.

Persisted truth remains:

```text
source: TRANSFER_OUT
 destination: TRANSFER_IN
```

For an eligible destination account configured with transfer-as-expense, reporting queries may classify the qualifying outbound transfer amount as expense-like for selected summaries. The policy must not:
- change transaction kind to EXPENSE;
- create a duplicate expense row;
- change account balances;
- affect the separately linked transfer fee;
- apply indiscriminately to cash/bank/card/debit-card accounts when the product semantics exclude them.

Keep eligibility typed so later savings/investment/insurance/loan-style behaviors can opt in explicitly.

## 7. Tests

Fee tests:
- transfer without fee unchanged;
- transfer + fee creates exactly pair + 2 legs + 1 EXPENSE;
- fee affects fee account balance exactly once;
- fee appears in expense aggregates exactly once;
- fee failure rolls back entire create operation;
- edit/remove fee preserves pair/leg identities;
- voiding a transfer atomically VOIDEs any linked POSTED fee and cannot orphan it.

Transfer-as-expense tests:
- enabling policy does not change persisted transaction kinds/deltas;
- account balances identical with policy on/off;
- eligible transfer is classified by reporting policy exactly once;
- fee remains a normal expense and is not double-counted;
- ineligible account behavior rejects/ignores configuration according to the typed policy contract.

## 8. Manual proof

With synthetic accounts:
1. create transfer with a fee;
2. inspect DB: 2 transfer legs + 1 expense + pair link;
3. verify balances;
4. toggle transfer-as-expense policy on an eligible destination;
5. prove ledger rows/balances do not change while the reporting classification result does;
6. void the transfer and prove both legs plus the linked fee are `VOIDED`, identities remain queryable, and balances/expense aggregates exclude them.

## 9. Non-goals

No transfer analytics UI, settings editor for every account behavior, recurrence, card settlement, evidence or MMBAK fee migration.

## 10. Completion checklist

- [ ] Fee is a linked ordinary EXPENSE, never a transfer leg.
- [ ] Fee lifecycle uses POSTED/VOIDED semantics and is atomic/referentially safe with the pair.
- [ ] Transfer-as-expense is reporting-only.
- [ ] Policy cannot mutate ledger truth or balances.
- [ ] Fee cannot be double-counted by transfer-as-expense classification.
- [ ] Transfer subsystem create/edit/void invariants remain green.

## 11. Commit

`feat(transfers): add fee linkage and reporting policy`

## 12. Handoff to Phase 040

Phase 040 may assume the complete transfer financial subsystem exists: same/cross-currency creation, Android entry, identity-preserving edit, aggregate logical voiding, optional fee expense and transfer-as-expense policy. It may now build the canonical Category Picker UX without redefining transfer accounting or category financial identity.
