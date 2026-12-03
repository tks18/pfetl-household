# Phase 061 - Card Settlement Editing and Edge Cases

**Target release:** `v0.4.0`  
**Expected effort:** 5-6 focused hours  
**Previous:** Phase 060 - Automatic Card Settlement Rule  
**Next:** Phase 062 - Debit Card Profile Model  
**Risk:** Very High  
**Runtime behavior change:** Existing settlements can be corrected safely without identity loss or broken statement history  
**Schema/persistence change:** Use existing settlement/transfer lifecycle; add only narrowly required provenance fields

## 1. Outcome

Freeze the correction semantics for card settlements and the difficult interactions between closed statements, edited purchases, partial payments, overpayments and auto settlement.

At phase end, no card-settlement correction requires destructive delete/recreate or heuristic reassignment.

This phase is deliberately not a milestone certification phase. Phase 068 certifies the whole card/debit/installment milestone.

## 2. Core identity rule

Editing an existing settlement preserves:

```text
CardSettlementId
TransferPairId
TRANSFER_OUT TransactionId
TRANSFER_IN  TransactionId
```

Normal editing must not void the old aggregate and create unrelated new IDs merely because amount/date/payment account changed.

## 3. Editable fields

Through an explicit `EditCardSettlementCommand`, allow safe changes to:

- payment Account;
- financial date;
- card-side amount;
- payment-account amount;
- exchange-rate fact where applicable.

The edit must route through the existing atomic TransferPair edit service and settlement validation.

## 4. Statement key editing

Do **not** silently change the linked statement because settlement date or amount changes.

The settlement's `CardStatementKey` is provenance: the user said this payment applies to that statement.

If the user needs to move a payment to a different statement, expose a separate explicit `ReassignCardSettlement` operation.

Reassignment rules:

- target statement belongs to same card profile;
- target statement is a valid closed statement;
- transfer financial date is after target close;
- operation preserves CardSettlementId/TransferPairId;
- both old and new statement projections recompute immediately;
- no money movement is duplicated.

## 5. Atomic edit behavior

An edit that changes transfer values must leave either:

```text
original valid settlement + transfer
```

or:

```text
fully updated settlement + transfer
```

No partial OUT/IN update and no link pointing to stale/broken pair.

## 6. Void semantics

Normal “delete settlement” means atomic void:

```text
CardSettlement.status ACTIVE -> VOIDED
TransferPair status          -> VOIDED
OUT leg                      -> VOIDED
IN leg                       -> VOIDED
```

according to the lifecycle mechanism established in Batch 04/05.

Retain all identities and historical link provenance.

After void, the card Account balance and remaining statement due recompute as if the settlement is no longer financially active.

## 7. Undo/reinstate

Do not add generic unvoid in B1 unless the existing transaction lifecycle already supports safe reinstatement with audit semantics.

Preferred correction after an accidental void is deliberate re-creation with new settlement identity, while old VOIDED history remains visible.

## 8. Partial payment correction

Examples:

```text
statement 10000
settlement entered 3000 by mistake
edit to 3500
```

Expected:

```text
same settlement/pair/leg IDs
card/payment deltas updated atomically
remaining due changes from 7000 -> 6500
```

## 9. Overpayment correction

Overpayment is valid signed state, not corruption.

If statement due is 10000 and active settlements total 12000:

```text
remaining due = -2000
```

Editing payment down to 10000 returns remaining due to zero.

Do not auto-create an income/expense to “fix” overpayment.

## 10. Purchase edited after statement close

Because statement balance is derived from ledger truth, editing a historical purchase amount/date/category can change the computed closed statement.

Required behavior:

- purchase TransactionId remains stable through Phase 051;
- statement balance recomputes;
- existing settlement links remain linked to the same statement key;
- remaining due may become positive or negative;
- system surfaces the changed state honestly rather than rewriting settlement amount automatically.

Example:

```text
closed statement originally 10000
paid 10000
historical purchase corrected -500
new statement balance 9500
existing settlement remains 10000
remaining due becomes -500 credit
```

Do not silently edit the settlement to 9500.

## 11. Purchase moved across statement boundary

If a purchase financial date is edited from one cycle to another:

- it leaves old statement computation;
- it enters new statement computation;
- settlement provenance does not move automatically;
- old statement may become over/under-paid;
- user may explicitly reassign/edit settlements if needed.

This preserves provenance instead of guessing intent.

## 12. Card rebate after settlement

A rebate/correction is still negative EXPENSE.

If posted after close and after full settlement:

- current outstanding may become a card credit;
- closed statement balance at close remains unchanged;
- remaining statement due based on linked settlements remains as mathematically derived;
- pending/current-cycle read model shows the rebate in the correct cycle.

Do not retroactively mutate the paid statement unless the rebate's financial date belongs to that statement.

## 13. Other transfers involving card

A card Account may participate in ordinary transfers unrelated to bill payment. Those rows:

- affect raw/current outstanding according to canonical deltas;
- do not affect `settlementsApplied` unless an explicit active CardSettlement link exists;
- remain visible as other card activity.

This rule is mandatory because the source backup contains both transfer-in and transfer-out rows involving a card account.

## 14. Auto settlement race with manual payment

Race scenario:

```text
worker reads remaining due 5000
user manually pays 5000
worker resumes
```

Before creating financial movement, auto settlement must re-read current statement due/idempotency state inside the application transaction boundary.

Required outcome:

```text
one payment, not two
```

If manual payment only covered 3000, auto may pay the remaining 2000 if rule is still eligible.

## 15. Auto settlement race with settlement edit/void

Reconciliation must tolerate:

- payment edited while worker pending;
- payment voided before worker executes;
- default payment account changed;
- profile auto settlement disabled.

The worker must evaluate fresh persisted state before committing.

## 16. Settlement date constraints

For a settlement linked to statement close `C`:

```text
financialDate > C
```

Editing date to `<= C` is rejected unless the settlement is explicitly reassigned to an earlier compatible statement through the dedicated operation.

Do not let an impossible link survive.

## 17. Cross-currency edit

Changing either card-side or payment-side amount on cross-currency settlement requires a consistent exact ExchangeRateFact according to Phase 035.

Do not retain a stale rate fact that no longer reconciles the edited amounts.

## 18. Closed payment account

An existing historical settlement remains valid if its payment Account later becomes archived.

Editing the settlement to a new date/amount may still retain that historical Account only if application policy permits editing historical rows against archived references. If not, require explicit new eligible account; never silently remap.

## 19. Settlement detail UX

Settlement detail should show:

```text
status
statement close/due
payment date
payment account
card amount
payment amount
FX provenance if applicable
TransferPair identity in diagnostics
manual vs automatic origin if stored
```

Actions:

```text
Edit
Reassign statement
Void
```

with destructive confirmation for void.

## 20. Error states

If the linked TransferPair is missing/corrupt, surface an integrity error. Do not synthesize or hide the settlement.

Such corruption should be impossible under FKs/transactions and should fail certification later.

## 21. Files/symbols in scope

### Create/modify

- EditCardSettlementUseCase;
- ReassignCardSettlementUseCase;
- VoidCardSettlementUseCase;
- settlement detail/edit UI;
- race/idempotency tests;
- integrity queries as required.

### Explicitly do not modify

- transaction sign formulas;
- statement balance formula;
- recognition policy semantics;
- generic transaction kinds;
- category model.

## 22. Required test matrix

Identity:

```text
edit_preserves_settlement_id
edit_preserves_transfer_pair_id
edit_preserves_both_leg_ids
```

Amounts:

```text
partial_payment_edit_recomputes_remaining_due
overpayment_edit_keeps_signed_math
```

Lifecycle:

```text
void_is_atomic_across_settlement_pair_and_legs
void_reverses_financial_effect_without_hard_delete
```

Statement history:

```text
purchase_edit_changes_statement_without_rewriting_settlement
purchase_date_move_reassigns_purchase_cycle_not_settlement
explicit_reassign_moves_only_settlement_provenance
```

Races:

```text
manual_payment_wins_before_auto_commit_no_duplicate
auto_pays_only_fresh_remaining_after_partial_manual_payment
disabling_autopay_before_commit_blocks_worker
```

Other activity:

```text
ordinary_card_transfer_is_not_statement_settlement
archived_payment_account_does_not_break_historical_settlement
```

## 23. Failure injection

Inject failures during:

- transfer edit after one low-level leg update;
- settlement reassignment write;
- void after settlement status change but before TransferPair void;
- auto/manual race before final commit.

Required durable result is always old-valid or new-valid aggregate, never a mixed state.

## 24. Manual scenario

1. close a 10000 statement;
2. settle 3000 manually;
3. edit settlement to 3500 and verify same identities;
4. add second 6500 settlement;
5. correct a historical purchase down by 500 and observe -500 remaining credit;
6. void the 3500 settlement and verify due recomputes;
7. reassign second settlement to a different compatible statement and inspect both statements;
8. trigger auto settlement concurrently with a manual partial payment and verify no duplicate.

## 25. Non-goals

No statement certification milestone, debit cards, installments, rewards, interest, late fees, bank APIs or dispute workflows.

## 26. Completion checklist

- [ ] Settlement edits preserve all canonical identities.
- [ ] Statement reassignment is explicit, never heuristic.
- [ ] Void is non-destructive and atomic.
- [ ] Historical purchase corrections recompute statements without silently editing payments.
- [ ] Over/under-payment remains signed and visible.
- [ ] Ordinary card transfers are never mistaken for settlement.
- [ ] Manual/automatic payment races converge without duplicates.
- [ ] Cross-currency edits require coherent exact rate provenance.
- [ ] Integrity failures surface rather than zero-fill/fallback.

## 27. Handoff to Phase 062

Credit-card foundations are now complete enough for the debit-card branch to begin. Phase 062 may add `DebitCardProfile` without changing any card liability, statement or settlement semantics frozen in Phases 053-061. Full M3 certification remains Phase 068 after debit-card and installment work.
