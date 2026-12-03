# Phase 066 - Installment Schedule Materialization and Editing

**Target release:** `v0.4.0`  
**Expected effort:** 2-3 focused hours  
**Previous:** Phase 065 - Installment Plan Financial Model  
**Next:** Phase 067 - Installment Entry and Plan Experience  
**Risk:** Critical: idempotence and historical-edit boundary  
**Schema/persistence change:** Yes - occurrence state/provenance linkage

## Outcome

Materialize due installment occurrences exactly once through the existing Expense application path and define how a plan may be edited or cancelled without rewriting posted financial history.

## Occurrence state

Extend occurrence state to:

```text
SCHEDULED
MATERIALIZING
MATERIALIZED
CANCELLED
FAILED_RETRYABLE
FAILED_TERMINAL
```

Persist:

```text
materializedTransactionId?
lastFailureCode?
materializedAt?
```

A materialized or cancelled occurrence is terminal for ordinary plan editing.

## Materialization flow

```text
due occurrence
   ↓ lock/re-read eligibility
InstallmentMaterializer
   ↓ resolve typed Account target
canonical CreateExpense
   ↓
POSTED EXPENSE TransactionRecord
   + installment provenance
   ↓
occurrence -> MATERIALIZED + TransactionId
```

For a credit-card Account, this ordinary dated EXPENSE automatically participates in the Phase-054 billing cycle and Phase-055 recognition policy. No `if installment then statement...` accounting branch should be necessary.

For debit-card instrument target, reuse Phase-063 routing and post to the funding Account while retaining payment-instrument provenance.

## Exactly-once boundary

The dangerous window is:

```text
financial transaction committed
process dies
occurrence acknowledgement not committed
```

Do not solve this with in-memory state. Persist a unique installment provenance relation such that retry can find the already-created transaction:

```text
InstallmentOccurrenceId <-> TransactionId
```

Uniqueness must prevent two transactions from claiming the same occurrence. Recovery converges the occurrence to `MATERIALIZED` rather than posting again.

Prefer one DB transaction when repository boundaries allow it. If application/service layering makes the write two-stage, the provenance uniqueness/recovery path is mandatory.

## Eligibility

Before materialization revalidate:

- plan ACTIVE;
- occurrence due and SCHEDULED/FAILED_RETRYABLE;
- referenced account/instrument still exists;
- category still financially valid for EXPENSE creation;
- exact currency compatibility remains valid;
- no existing provenance link exists.

Do not redirect broken references to a replacement account/category.

## Editing policy

### Posted occurrences

`MATERIALIZED` history is immutable through plan editing. To correct it, use normal Transaction Edit/Void workflows with explicit plan-aware consequences.

### Future occurrences

Editing total/count/first date/account/category may regenerate only **future SCHEDULED** occurrences under explicit rules:

1. preserve all MATERIALIZED/CANCELLED occurrence rows and IDs;
2. compute committed amount from materialized transactions;
3. determine remaining intended amount from user-edited plan;
4. reject edits whose new total is less than already committed amount unless a separate correction workflow first voids/edits posted transactions;
5. regenerate remaining schedule with new stable occurrence IDs/ordinals in a new plan revision or explicit revision counter;
6. never reuse an occurrence ID for changed financial intent.

For V1, prefer a plan `revision` and occurrence `(planId, revision, ordinal)` uniqueness if this avoids ambiguous identity.

### Cancellation

Cancel plan:

```text
ACTIVE -> CANCELLED
```

and mark only future SCHEDULED occurrences `CANCELLED`. Materialized transactions remain posted and linked historically.

## Editing a materialized transaction

If a linked EXPENSE amount/date/account is edited through Phase 051:

- transaction identity remains stable;
- provenance remains linked;
- plan history must display the corrected posted transaction;
- do not automatically rewrite other future occurrence amounts unless the user separately edits the plan;
- if date moves across a credit-card statement boundary, Phase-054 derived statement truth recomputes naturally.

Voiding a linked transaction does not silently rematerialize it. Mark the occurrence as historically materialized/voided or introduce an explicit attention state according to repository conventions. A future retry must never resurrect it automatically.

## Tests

Mandatory failure/retry tests:

- same occurrence reconciled repeatedly -> one transaction;
- crash/failure after transaction write but before occurrence acknowledgement -> recovery finds existing provenance, no duplicate;
- two concurrent attempts -> unique provenance yields one winner;
- cancelled occurrence never materializes;
- archived target fails explicitly;
- card occurrence on closing date belongs to correct statement;
- debit-card occurrence posts to funding Account;
- edit future schedule preserves posted IDs/history;
- plan total below committed amount is rejected;
- cancel preserves materialized transactions;
- voided materialized transaction is not silently recreated.


## Completion checklist

- [ ] Stable occurrence-to-transaction provenance enforces exactly-once materialization.
- [ ] Credit/debit/normal account targets reuse existing financial services.
- [ ] Crash-after-write recovery cannot duplicate expense.
- [ ] Posted occurrences are protected from plan regeneration.
- [ ] Future-plan edits use explicit revision/identity rules.
- [ ] Cancellation affects only future intent.
- [ ] Transaction correction does not silently rewrite remaining schedule.

## Handoff to the next phase

Phase 067 can now expose creation/edit/cancel UX over a deterministic plan and materialization protocol without owning accounting or retry semantics.
