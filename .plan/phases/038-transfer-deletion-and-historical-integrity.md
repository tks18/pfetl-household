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

Phase 027 and Batch 04 v2 already established the canonical transaction lifecycle: financial rows are retained and normal user deletion is represented by `POSTED -> VOIDED`. Transfer deletion must therefore be a **logical aggregate void**, not physical removal of ledger history. Do not create a transfer-only lifecycle and do not hard-delete pair legs in normal product behavior.

The aggregate invariant is:

```text
void TransferPair
  -> OUT leg POSTED -> VOIDED
  -> IN leg  POSTED -> VOIDED
  -> pair identity retained
  -> all status changes committed atomically
```

The `transfer_pair` row remains as historical grouping identity. Its two leg references remain valid and both legs remain queryable for audit/detail views, while all financial balance and analytics queries exclude them through the canonical `POSTED` predicate.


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

Do not add fee cascade yet; Phase 039 will define fee ownership/linkage and then extend this same atomic void operation to the linked fee expense.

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

### PFETL Demo acceptance

Open **PFETL Demo** and choose **Open demo ledger**. In **Add transfer**, record the starting balances from the account selector. Save a ₹17.25 transfer from Main Checking to Emergency Savings, then choose **Edit** from the saved-transfer banner. Open **Delete transfer**, check the account direction, and select **Cancel**. Reopen the confirmation and select **Delete**. Transactions shows the deletion banner. Open the source account selector in a fresh transfer to verify the restored balances.

Verified on Pixel 9 Pro with the debug app on 6 December 2026.

| Demo account | Before | After saving and canceling | After confirming deletion |
|---|---:|---:|---:|
| Main Checking | ₹65,800.00 | ₹65,782.75 | ₹65,800.00 |
| Emergency Savings | ₹52,505.00 | ₹52,522.25 | ₹52,505.00 |

The automated SQLite checks verify that no leg remains active, both legs and the pair remain queryable, and the exchange fact is retained for cross-currency transfers. The Android UI suite also covers an empty ledger with no transfer prerequisites.

## 7. Non-goals

No recycle-bin UI, undo stack, fee lifecycle, evidence lifecycle or migration-source deletion policy yet. The persisted pair and both VOIDED legs remain queryable as historical truth.

## 8. Completion checklist

- [x] Transfer deletion is implemented as aggregate-only logical voiding.
- [x] No public leg-delete path exists.
- [x] Balances fully reverse.
- [x] Referential safeguards are database-backed where possible.
- [x] Destructive UX is explicit and accessible.

## 9. Commit

`feat(transfers): add safe aggregate deletion`

## 10. Handoff to Phase 039

Phase 039 may assume the pair lifecycle is create/edit/void safe. It must add the separately persisted fee expense and the reporting-only transfer-as-expense policy, then extend the same aggregate void/edit behavior only where that new linkage requires it.
