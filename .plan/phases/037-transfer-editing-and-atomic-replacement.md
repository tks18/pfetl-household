# Phase 037 - Transfer Editing and Atomic Replacement

**Expected effort:** 2-3 hours  
**Previous:** Phase 036  
**Next:** Phase 038 - Transfer Deletion and Historical Integrity  
**Risk:** High  
**Runtime behavior change:** existing transfers become editable  
**Schema/persistence change:** none expected

## 1. Outcome

Allow an existing logical transfer to be edited without breaking pair identity, leaving orphan legs or temporarily exposing an inconsistent ledger state.

## 2. Identity rule

Editing preserves:
- `TransferPairId`;
- both existing leg `TransactionId` values unless a proven schema constraint makes that impossible.

Editing changes the content of the aggregate, not its identity. Do not implement edit as delete + create with new IDs because that destroys historical references and future evidence/provenance links.

## 3. Files in scope

### Create/modify
- update command/service path in transfer application layer;
- repository aggregate update transaction;
- Android editor loading/edit mode;
- focused tests.

### Do not modify
- migration provenance;
- fee editing (Phase 039);
- generic transaction edit semantics for income/expense unless a shared seam already exists;
- automation.

## 4. Update contract

Conceptual command:

```text
UpdateTransferCommand
  transferPairId
  sourceAccountId
  destinationAccountId
  amount specification
  date/time/text fields
```

Load the current aggregate, validate the proposed replacement with the same rules as creation, then update both legs + exchange fact inside one SQLite transaction.

Account/currency changes are allowed only when the resulting aggregate is valid. Switching same-currency <-> cross-currency must add/remove the exchange fact atomically.

## 5. Concurrency/staleness

This is a single-writer Android app, so do not invent distributed optimistic concurrency. However, if the existing repository has `updatedAt`/version semantics, use them to prevent overwriting a transfer that changed while an edit screen was open. Otherwise keep the design simple and reload on edit entry.

## 6. Failure behavior

Any validation or database failure leaves the original aggregate unchanged. A failed edit must never leave one leg updated and the other old.

UI must retain the user's proposed values after a recoverable error.

## 7. Implementation sequence

1. Add aggregate update query/repository operation in one transaction.
2. Add service update command reusing creation validation/construction policy rather than duplicating rules.
3. Preserve IDs while recalculating deltas/exchange fact.
4. Add read-model mapping needed to seed editor state.
5. Extend Transfer screen/route with explicit edit mode.
6. Add regression tests for balances before/after edits.

## 8. Tests

Required:
- amount edit updates both legs and balances exactly;
- source/destination change updates both accounts atomically;
- date/text edit preserves IDs;
- same -> cross currency creates exchange fact;
- cross -> same removes exchange fact;
- invalid edit leaves original rows unchanged;
- injected failure between leg updates rolls back entire aggregate;
- pair/leg IDs unchanged after successful edit;
- opening/income/expense analytics remain unaffected.

Manual proof: create transfer, capture IDs, edit amount/accounts/date, inspect DB and confirm IDs stable plus balances correct.

## 9. Non-goals

No fee edit, delete, audit-event history table, undo stack or multi-device conflict handling.

## 10. Completion checklist

- [ ] Transfer edit preserves logical and physical identities.
- [ ] Replacement is atomic.
- [ ] Creation and edit share one validation policy.
- [ ] Currency-mode transitions are deterministic.
- [ ] UI error recovery does not destroy user input.

## 11. Commit

`feat(transfers): add atomic transfer editing`

## 12. Handoff to Phase 038

Phase 038 may assume transfer aggregates can be created, loaded and edited while preserving identity. It must define deletion as an aggregate operation with historical/referential safeguards.
