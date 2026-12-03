# Phase 038 - Transfer Deletion and Historical Integrity

**Expected effort:** 2-3 hours  
**Previous:** Phase 037  
**Next:** Phase 039 - Transfer Fee Semantics and Transfer-as-Expense Policy  
**Risk:** High - destructive financial operation  
**Runtime behavior change:** transfers can be deleted through controlled aggregate operation  
**Schema/persistence change:** none expected

## 1. Outcome

Define and implement deletion of a transfer as one aggregate operation so pair, both legs and owned exchange fact cannot diverge. Establish the referential rule that future linked objects must block or participate explicitly rather than being silently orphaned.

## 2. Deletion policy

At this stage a transfer with no external dependents may be physically deleted as an aggregate if that matches the existing transaction lifecycle policy established for income/expense. If the repository already uses archival/tombstone semantics, follow that policy instead. Do not create a transfer-only lifecycle.

The invariant is more important than physical-vs-soft implementation:

```text
pair + out leg + in leg + exchange fact
are removed/archived together
or not at all
```

## 3. Files in scope

- transfer delete command/service;
- aggregate repository delete operation;
- transaction detail/editor delete affordance and confirmation;
- focused DB/UI tests.

Do not add fee cascade yet; Phase 039 will define fee ownership/linkage and then deletion must be extended accordingly.

## 4. Referential integrity

Use database FKs/restrict behavior to prevent accidental orphaning. Do not rely only on application code. The service should preflight known dependents and return a typed failure when deletion is not currently legal.

Future evidence, automation provenance and migration maps must not be silently cascaded by a broad `ON DELETE CASCADE`. Prefer explicit ownership decisions.

## 5. UI behavior

Delete is a destructive secondary action from transfer detail/edit, not a primary entry-screen control. Confirmation must identify the transfer direction/accounts and explain that both legs are removed. Do not expose two separate delete actions for the legs.

On success, navigate back to a stable ledger/account destination and emit one confirmation haptic. On failure, remain on the detail/edit surface and explain why.

## 6. Tests

Required:
- delete removes/archives pair and exactly both legs;
- exchange fact follows aggregate lifecycle;
- balances revert exactly to pre-transfer state;
- injected failure rolls back deletion;
- deleting one leg directly through public repository API is impossible;
- FK/restrict behavior blocks orphan-producing direct SQL paths where applicable;
- UI confirmation/cancel paths;
- cancel performs zero writes.

Manual proof: record balances, create transfer, delete it, prove both accounts return exactly to original balances and no pair/leg remains active.

## 7. Non-goals

No recycle bin, undo history, fee deletion, evidence lifecycle or migration-source deletion policy yet.

## 8. Completion checklist

- [ ] Transfer deletion is aggregate-only.
- [ ] No public leg-delete path exists.
- [ ] Balances fully reverse.
- [ ] Referential safeguards are database-backed where possible.
- [ ] Destructive UX is explicit and accessible.

## 9. Commit

`feat(transfers): add safe aggregate deletion`

## 10. Handoff to Phase 039

Phase 039 may assume the pair lifecycle is create/edit/delete safe. It must add the separately persisted fee expense and the reporting-only transfer-as-expense policy, then extend deletion/edit behavior only where that new linkage requires it.
