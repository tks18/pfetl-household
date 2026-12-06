# Phase 079 - Recurring Income and Expense Materialization

**Target release:** `v0.5.0`
**Expected effort:** 5-6 focused hours
**Previous:** Phase 078
**Next:** Phase 080 - Recurring Transfer Materialization
**Risk:** Very High
**Runtime behavior change:** Automatic due income/expense occurrences can create canonical transactions
**Schema/persistence change:** Adds automation provenance/idempotency link to transaction write path

## 1. Outcome

Materialize automatic INCOME and EXPENSE automation occurrences by calling the already-certified transaction creation services. Automation must never insert ledger rows directly.

## 2. Non-negotiable invariant

```text
AutomationOccurrence
      -> existing CreateIncome / CreateExpense application service
      -> canonical TransactionRecord
```

Not:

```text
Automation repository -> INSERT transaction_record
```

Therefore amount sign, category validation, account lifecycle, currency and balance semantics remain identical to manual entry.

## 3. Idempotency linkage

Close the Phase-078 crash window with a durable one-to-one provenance link.

Preferred model:
- transaction row or sidecar provenance table stores nullable `automation_occurrence_id` with UNIQUE constraint;
- only automation-created transactions set it;
- application service accepts an optional typed `CreationProvenance.Automation(occurrenceId)` rather than a raw string.

On retry after crash:
1. query transaction by `automation_occurrence_id`;
2. if found, verify it is compatible with the occurrence/rule intent;
3. mark occurrence MATERIALIZED with that TransactionId;
4. do not create another transaction.

## 4. Atomicity strategy

Ideal implementation uses one SQLite transaction boundary containing:
- claim/verify occurrence state;
- canonical transaction insert through repository/service internals;
- provenance link;
- occurrence MATERIALIZED update.

If current service boundaries cannot share a transaction, implement the durable provenance-first/reconciliation pattern above and prove crash recovery. Do not weaken existing transaction architecture solely for convenience.

Document the chosen repository transaction boundary explicitly in implementation.

## 5. Materialization service

Conceptual API:

```kotlin
class MaterializeIncomeExpenseOccurrence(
    occurrenceRepo,
    ruleRepo,
    transactionLookupByAutomation,
    createIncome,
    createExpense,
    ...
)
```

Flow:
1. load occurrence + rule;
2. require intent kind income/expense;
3. if provenance already exists, reconcile to MATERIALIZED;
4. claim eligible occurrence if not already MATERIALIZING under recovery policy;
5. build normal create command (`CategorizedAmountSpec`) with `financialDate = occurrence.dueDate` (preserving native currency or cross-currency spec if configured on the rule);
6. call existing service;
7. persist provenance/ack;
8. emit typed result.

No `Clock.now().date` substitution for due date.

## 6. Reference changes

If account/category/tag referenced by the rule becomes archived before due date:
- do not silently substitute another entity;
- automatic occurrence becomes `FAILED_TERMINAL` or an attention state supported by Phase 083;
- preserve clear error code like `REFERENCE_ARCHIVED`;
- no transaction is written.

If a tag is optional and archived, decide explicitly whether omission is allowed based on existing tag validation. Prefer failure for semantic fidelity if the rule intentionally references it.

## 7. Expense rebates

If AutomationIntent.Expense supports negative amount because canonical expense rebates do, preserve that semantics and call the same service. Do not automatically forbid it unless the product design intentionally narrows recurring expenses.

## 8. Required tests

```text
automatic_income_creates_one_canonical_transaction
automatic_expense_creates_one_canonical_transaction
financial_date_equals_due_date
retry_after_materialized_returns_existing_transaction
crash_after_transaction_before_ack_reconciles_without_duplicate
archived_account_creates_no_transaction
archived_category_creates_no_transaction
validation_failure_maps_terminal_state
negative_expense_rebate_uses_existing_semantics_if_supported
manual_and_automated_equivalent_commands_produce_same_account_delta
```

Failure-injection test must simulate the critical crash window.

## 9. Database proof

For one test occurrence:
- exactly one transaction carries its automation occurrence ID;
- occurrence points back to same transaction ID;
- UNIQUE constraint blocks second transaction with same occurrence provenance;
- account balance delta equals expected canonical service output.

## 10. Non-goals

No transfers, confirmation-required posting, WorkManager or notification UI.

## 11. Completion checklist

- [ ] Automation uses existing income/expense services.
- [ ] Durable provenance closes retry/crash duplicate risk.
- [ ] Due date becomes financial date exactly.
- [ ] Broken references fail explicitly with no ledger write.
- [ ] Failure injection proves exactly-once financial result.

## 12. Commit

`feat(automation): materialize recurring income and expenses safely`

## 13. Handoff to Phase 080

Phase 080 may extend the same provenance/idempotency pattern to TransferPair creation. It must not model transfer as two independent automation occurrences.
