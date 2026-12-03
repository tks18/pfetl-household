# Phase 078 - Automation Occurrence Identity and Retry Safety

**Target release:** `v0.5.0`  
**Expected effort:** 5-6 focused hours  
**Previous:** Phase 077  
**Next:** Phase 079 - Recurring Income and Expense Materialization  
**Risk:** Very High  
**Runtime behavior change:** Due automation instances become durable state with exactly-once identity  
**Schema/persistence change:** Adds occurrence table, state machine and uniqueness constraints

## 1. Outcome

Create durable `AutomationOccurrence` records so repeated reconciliation, process death and worker retries cannot create duplicate financial transactions.

This is the core safety phase of automation.

## 2. Identity

Use stable identity derived from the logical schedule occurrence, not worker-run identity.

Recommended canonical key:

```text
(ruleId, dueDate, ordinal)
```

Persist an `AutomationOccurrenceId` if useful, but enforce a UNIQUE constraint over the logical key.

`ordinal` is the zero/one-based sequence produced deterministically by the recurrence calculator. It disambiguates any future schedule type that could legitimately yield more than one occurrence on a date, while still keeping date visible.

Do not derive identity from `Instant.now()` or random UUID alone.

## 3. State machine

Freeze legal states:

```text
DUE
PENDING_CONFIRMATION
MATERIALIZING
MATERIALIZED
SKIPPED
FAILED_RETRYABLE
FAILED_TERMINAL
CANCELLED
```

Legal transitions:

```text
DUE -> PENDING_CONFIRMATION | MATERIALIZING | CANCELLED
PENDING_CONFIRMATION -> MATERIALIZING | SKIPPED | CANCELLED
MATERIALIZING -> MATERIALIZED | FAILED_RETRYABLE | FAILED_TERMINAL
FAILED_RETRYABLE -> MATERIALIZING | FAILED_TERMINAL | CANCELLED
```

`MATERIALIZED`, `SKIPPED`, `FAILED_TERMINAL`, `CANCELLED` are terminal for B1.

Illegal transitions fail explicitly. Do not “best effort” state mutation.

## 4. Persistence

Conceptual SQLDelight table:

```sql
automation_occurrence(
    occurrence_id TEXT PRIMARY KEY,
    rule_id TEXT NOT NULL,
    due_date TEXT NOT NULL,
    ordinal INTEGER NOT NULL,
    state TEXT NOT NULL,
    attempt_count INTEGER NOT NULL DEFAULT 0,
    materialized_transaction_id TEXT NULL,
    materialized_transfer_pair_id TEXT NULL,
    last_error_code TEXT NULL,
    last_error_message TEXT NULL,
    created_at_epoch_ms INTEGER NOT NULL,
    updated_at_epoch_ms INTEGER NOT NULL,
    UNIQUE(rule_id, due_date, ordinal)
)
```

Only one of transaction ID / transfer pair ID may be set according to intent kind.

FK to rule uses `ON DELETE RESTRICT`; rules are archived, not hard-deleted while occurrences exist.

## 5. Reconciliation algorithm

Create a shared application use case:

```text
ReconcileAutomationOccurrences(asOfDate)
```

Responsibilities:
1. load active rules;
2. ask Phase-077 calculator for scheduled occurrences between each rule's reconciliation watermark/start and `asOfDate`;
3. `INSERT OR IGNORE`/equivalent each logical occurrence using the unique key;
4. initialize state based on approval mode:
   - AUTOMATIC -> DUE;
   - REQUIRE_CONFIRMATION -> PENDING_CONFIRMATION;
5. return created/existing due occurrences for subsequent processing.

Do not materialize financial transactions in this use case yet.

## 6. Watermark strategy

Avoid a fragile single global “last worker run” timestamp as truth. Missed occurrences must be reconstructible from rule schedule + durable occurrence table.

If a per-rule reconciliation watermark is stored for performance, it is an optimization and must be safely rewindable/rebuildable. The unique logical key remains the correctness boundary.

## 7. Claiming for materialization

Provide an atomic repository operation conceptually:

```text
claimForMaterialization(occurrenceId)
```

It transitions only eligible state to `MATERIALIZING` and increments `attempt_count` in one DB transaction. Concurrent claim attempts return one winner.

Even though Android is single authoritative writer, this protects duplicate WorkManager runs/process overlap.

## 8. Crash-window design

This phase must document the unsolved boundary that Phase 079/080 will close:

```text
occurrence claimed
-> financial service writes transaction
-> process dies before occurrence marked MATERIALIZED
```

Therefore materialization phases must create a durable link/idempotency token that can reconcile after crash. Do not pretend state alone solves exactly-once.

## 9. Error taxonomy

Store bounded error metadata, not full stack traces in occurrence rows:

```text
REFERENCE_ARCHIVED
VALIDATION_FAILED
TEMPORARY_DB_BUSY
UNKNOWN_RETRYABLE
UNKNOWN_TERMINAL
```

Detailed diagnostics can use existing logging/observability later. No new logger.

## 10. Required tests

```text
same_rule_due_date_ordinal_inserts_once
reconcile_twice_creates_no_duplicates
missed_three_dates_created_in_order
confirmation_rule_initializes_pending
claim_is_atomic_single_winner
illegal_state_transition_rejected
retry_increments_attempt_count
materialized_is_terminal
skipped_is_terminal
archiving_rule_does_not_delete_occurrences
rebuild_from_start_plus_unique_key_is_idempotent
```

Add concurrency test if supported by JVM SQLite test harness.

## 11. Files in scope

Shared automation domain/application/data only. No Android worker, notifications or transaction writes.

## 12. Completion checklist

- [ ] Logical occurrence uniqueness is DB-enforced.
- [ ] State transitions are explicit and tested.
- [ ] Reconciliation is reconstructible after missed runs.
- [ ] Claiming is atomic.
- [ ] Crash window is documented for next phases, not hand-waved.
- [ ] No financial transaction is created yet.

## 13. Commit

`feat(automation): add durable occurrence identity and retry state`

## 14. Handoff to Phase 079

Phase 079 may materialize INCOME and EXPENSE occurrences through existing services and must close the write/ack crash window using durable idempotency linkage.
