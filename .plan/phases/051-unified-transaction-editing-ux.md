# Phase 051 - Unified Transaction Editing UX

**Target release:** `v0.3.0`
**Expected effort:** 3-4 focused hours
**Previous:** Phase 050 - Transaction Detail Screen
**Next:** Phase 052 - Transaction Entry Experience Completion Gate
**Risk:** High
**Runtime behavior change:** Yes
**Schema/persistence change:** No new schema; uses existing transaction/transfer contracts

## 1. Outcome

Make the same unified editor architecture used for creation safely edit existing Income, Expense and Transfer aggregates while preserving canonical identities, atomicity and dirty-back safety.

At phase end there is no parallel “edit transaction form”. Create and edit share field components/draft validation, while their application commands remain explicitly different.

Reuse the shared transaction entry app bar, picker rows, and adaptive Save actions for create and edit. Verify the same field rhythm and action order across Income, Expense, and Transfer on a compact phone, with large text and in an expanded window.

## 2. Identity invariants

### Single transaction

Editing preserves:

```text
TransactionId
```

unless the product later introduces an explicit replacement/migration operation.

### Transfer

Editing preserves:

```text
TransferPairId
OUT TransactionId
IN TransactionId
```

and updates the aggregate atomically using Phase 037's transfer editing service.

Do not delete/recreate IDs merely because implementation is easier.

## 3. Editor modes

Use explicit mode:

```kotlin
sealed interface EditorMode {
    data object Create : EditorMode
    data class Edit(val ref: TransactionDetailRef) : EditorMode
}
```

or equivalent.

`Edit` loads canonical editable data through application services/read model mapping, not from a stale UI card payload.

## 4. Typed drafts

Do not introduce one giant bag of nullable fields.

Retain distinct typed draft state for:

```text
IncomeDraft
ExpenseDraft
TransferDraft
```

Shared UI components may be reused, but kind-specific invariants remain explicit.

## 5. Kind changes during edit

Initial authority rule:

> Editing an existing transaction does not change its canonical TransactionKind.

An income cannot be toggled into expense inside generic edit. A transfer cannot be converted into a single transaction.

If future product needs conversion, it requires an explicit replacement workflow because identity/category/pair semantics change.

## 6. Application routing

### Income/Expense

Use explicit update commands that:

- reload current persisted aggregate (`PersistedCategorizedTransaction`) inside transaction boundary when necessary;
- validate account/category/text/date/tags and optional `CategorizedAmountSpec` / FX inputs using current rules;
- preserve TransactionId and created provenance;
- update `updatedAt`;
- write `TransactionRecord`, owned `TransactionExchangeFact` (upsert or remove when returning to account currency via `updateWithExchangeFact`), and tags atomically;
- never trust account delta supplied by UI.

### Transfer

Route to Phase-037 aggregate edit service. UI never updates the two legs independently.

## 7. Text and note boundary

Editable short text:

```text
description
payee
```

There is no long-form Memo field in this milestone.

Future Daily Notes are separate and must not be smuggled into the editor as a hidden generic transaction column.

## 8. Temporal editing

Changing financial date is explicit and uses Phase-045 semantics.

Changing time only cannot move financial date.

Both transfer legs remain temporally aligned.

## 9. Archived/reference behavior

Historical edit may encounter an archived account/category/tag.

Rules:

- existing historical value remains renderable;
- unchanged archived reference may remain on the historical row where domain policy permits;
- selecting a *new* value uses current selectable-entity policy;
- never silently substitute another category/account;
- unresolved imported historical category cannot be “edited” into a fabricated category without explicit user choice.

## 10. Dirty-back contract

Dirty means current draft differs semantically from the loaded persisted edit baseline.

Predictive/system back:

```text
clean -> leave

dirty -> confirmation sheet/dialog
          Discard changes
          Keep editing
```

Saving successfully resets baseline before navigation.

Do not persist an edit draft as a fake financial transaction.

## 11. Process recreation

Saved state may preserve serializable draft fields and detail ref. On recreation, reconcile with persisted identity carefully:

- if record still exists, restore draft;
- if it was voided/changed externally, show conflict/reload state rather than blindly overwrite;
- do not invent complex multi-user conflict resolution for this single-user app.

## 12. Void/delete route

Detail screen Void action routes to existing lifecycle/aggregate services:

- single transaction: `POSTED -> VOIDED` through canonical service;
- transfer: atomic pair/legs/fee void through Phase 038/039 service.

The editor itself does not issue raw delete SQL.

## 13. Submission safety

- one Save intent produces one update;
- disable/serialize repeated submit;
- failure preserves dirty draft;
- transfer edit cannot partially update one leg;
- balance results after successful edit are derived from canonical persisted deltas.

## 14. Tests

### Single transaction

- description-only edit preserves every financial field and any existing `TransactionExchangeFact`;
- amount/currency/FX edit recomputes account delta via domain policy and atomically updates or deletes owned `TransactionExchangeFact`;
- category/account/date edit validates current rules;
- TransactionId preserved;
- changing kind rejected;
- failure rolls back tags + exchange fact + transaction row together.

### Transfer

- PairId and both leg IDs preserved;
- amount/account/date/FX changes remain atomic;
- changing source invalidates destination only through transfer policy;
- failure after first low-level write leaves original aggregate intact.

### UX

- detail Edit opens correct typed draft;
- dirty-back prompt only when semantic changes exist;
- process recreation preserves unsaved edit;
- failed save leaves draft;
- rapid double Save performs one update;
- 200% font/TalkBack/predictive back pass.

## 15. Manual proof

Edit representative income, expense, rebate, same-currency transfer and cross-currency transfer on a physical device. Before/after each edit inspect SQLite identities and account balances.

Prove no edit changes IDs unexpectedly and no failed transfer edit leaves mixed old/new legs.

## 16. Non-goals

No bulk edit, kind conversion, Daily Notes, card-specific edit semantics, installment schedule edit, automation-rule edit or historical merge/conflict engine.

## 17. Completion checklist

- [ ] Create and edit share one editor architecture.
- [ ] Kind-specific typed drafts remain explicit.
- [ ] Transaction/Transfer identities are preserved.
- [ ] Transfer editing is atomic through aggregate service.
- [ ] Dirty-back/process recreation are safe.
- [ ] Void actions route to canonical lifecycle services.
- [ ] No long-form Memo field exists.

## 18. Handoff to Phase 052

Phase 052 may certify the entire ordinary transaction-entry/detail/edit subsystem. No credit-card phase may begin until identity, sign, persistence, detail and edit gates all pass.
