# Phase 060 - Automatic Card Settlement Rule

**Target release:** `v0.4.0`  
**Expected effort:** 4 focused hours  
**Previous:** Phase 059 - Manual Card Settlement Experience  
**Next:** Phase 061 - Card Settlement Editing and Edge Cases  
**Risk:** High  
**Runtime behavior change:** Eligible closed statements can be settled automatically using the same canonical settlement service  
**Schema/persistence change:** Small rule/execution provenance extension if required for durable idempotency

## 1. Outcome

Implement automatic card settlement as a thin rule/orchestration layer over `CreateCardSettlementUseCase`.

Auto settlement decides **when a settlement is eligible**. It does not own ledger math, transfer construction, statement computation or FX inference.

## 2. Rule configuration

Phase 053 already stores:

```text
defaultPaymentAccountId
autoSettlementEnabled
```

This phase defines executable semantics for those fields.

Initial rule:

```text
if autoSettlementEnabled
and statement is closed
and dueDate <= today
and remainingStatementDue > 0
and default payment Account is eligible
and exact settlement facts are available
and no equivalent auto-settlement execution exists
then create settlement for remaining due
```

## 3. Due date is eligibility, not a precise wall-clock promise

Android background work is not guaranteed to run at an exact minute.

Therefore:

```text
dueDate <= today
```

means the statement is eligible on reconciliation.

Do not promise “payment happens at 00:00 on due date”.

## 4. Payment amount

Default automatic settlement amount is the **positive remaining statement due at execution time**.

Before writing, re-read statement state inside the application use case boundary.

Do not pay a stale amount captured by a notification/worker hours earlier.

If remaining due is now <= 0, no-op successfully.

## 5. Payment account eligibility

Auto settlement stops and reports actionable attention if:

- no default payment Account exists;
- Account is archived/ineligible;
- Account equals the card Account;
- currency/rate requirements cannot be satisfied exactly.

Never silently choose another funding Account.

## 6. Cross-currency policy

Automatic cross-currency settlement is allowed only if the rule has sufficient deterministic exact conversion facts under Phase 035.

If a rate would need to be fetched/guessed at execution time and no approved provider contract exists, do not auto-settle. Mark as requiring manual attention.

## 7. Idempotency and execution provenance

Repeated reconciliation on the same due statement must not duplicate payment.

Use a stable auto-settlement execution key conceptually derived from:

```text
profileId + statementClosingDate + AUTO_SETTLEMENT
```

Persist execution/attempt provenance if required so a crash after financial write can be recovered deterministically.

A simple “check if remaining due > 0” is not enough because crash windows can occur between transfer write and acknowledgement.

## 8. Reuse settlement service

The rule must call the same Phase 058 application service used by manual settlement.

Forbidden:

```text
worker inserts transfer rows directly
worker computes account deltas
worker writes card_settlement directly
worker guesses rate
```

## 9. Background adapter

Use Android WorkManager as a **wake-up mechanism**, with a narrowly scoped worker such as:

```text
CardAutoSettlementWorker
→ ReconcileEligibleCardSettlementsUseCase(today)
→ result mapping
```

The worker must not implement billing-cycle or settlement math.

Schedule/re-enqueue according to Android background limits rather than per-card exact alarms.

## 10. Reconciliation scope

On wake, examine all enabled card profiles and closed statements that may require settlement within a bounded lookback window.

Do not rely solely on “last worker ran yesterday”. Device may be off, force-stopped or background-restricted.

Eligibility should converge after missed runs.

## 11. Result taxonomy

Use typed outcomes:

```text
SETTLED
ALREADY_SATISFIED
NOT_DUE
DISABLED
NEEDS_PAYMENT_ACCOUNT
NEEDS_EXCHANGE_FACT
FAILED_RETRYABLE
FAILED_TERMINAL
```

Do not throw all expected rule states as generic exceptions.

## 12. Retry classification

Retryable examples:

```text
temporary database busy/IO failure
transient platform scheduling failure
```

Attention/terminal examples:

```text
archived payment account
missing exact FX fact
invalid profile invariant
```

Do not infinite-retry configuration errors.

## 13. Notification/attention behavior

On successful auto settlement, a normal informational notification may identify the card/amount if notification permission exists.

On blocked settlement, expose attention in-app even when notification permission is denied.

Notification dismissal must not mutate financial state.

## 14. Files/symbols in scope

### Create/modify

- auto-settlement reconciliation use case;
- execution/idempotency provenance if needed;
- WorkManager adapter;
- typed result model;
- attention/notification adapter;
- tests.

### Explicitly do not modify

- transaction sign policy;
- TransferPair construction;
- statement formulas;
- recognition policy;
- generic automation rules from later Batch 09.

## 15. Interaction with Batch 09 automation

Card auto settlement is a card-domain maintenance rule, not a user-authored recurring transaction rule.

Do not model it as `AutomationRule` prematurely.

Phase 082 later may inspire shared wake-up infrastructure, but this phase must remain independently correct and must not duplicate the generic automation state machine.

## 16. Required tests

```text
due_positive_statement_auto_settles_exact_remaining
future_due_statement_does_not_settle
already_paid_statement_noops
partial_manual_payment_then_auto_pays_only_remaining
archived_default_payment_account_blocks_without_retarget
missing_cross_currency_fact_requires_attention
repeated_worker_run_does_not_duplicate
missed_due_day_reconciles_later
crash_after_financial_write_recovers_without_duplicate
worker_contains_no_ledger_math
```

## 17. Failure-injection proof

Simulate:

```text
worker starts
statement due = 5000
settlement financial write succeeds
process dies before execution acknowledgement
worker runs again
```

Required final truth:

```text
one CardSettlement
one TransferPair
exactly two transfer legs
statement due reduced once
execution converged to SETTLED/already satisfied
```

## 18. Manual Android proof

- enable auto settlement with valid payment Account;
- create due statement;
- invoke worker through test/debug harness;
- verify exact payment;
- invoke again and verify no duplicate;
- archive payment account and verify attention state;
- deny notification permission and verify blocked item remains visible in-app.

## 19. Non-goals

No minimum payment percentage, scheduled partial autopay, bank API, balance sufficiency prediction, overdraft prevention, rewards optimization or generic recurring-rule UI.

## 20. Completion checklist

- [ ] Auto settlement calls the same canonical settlement service as manual payment.
- [ ] Due date is reconciliation eligibility, not exact alarm guarantee.
- [ ] Amount is re-read at execution time.
- [ ] Missing/ineligible payment account never silently retargets.
- [ ] Cross-currency execution never guesses a rate.
- [ ] Repeated/missed WorkManager execution converges safely.
- [ ] Crash after financial write cannot duplicate payment.
- [ ] Attention remains visible without notification permission.

## 21. Handoff to Phase 061

Phase 061 owns corrections after settlement exists: edit, void, reassign, over/under-payment, purchase edits that alter a closed statement, and other history-sensitive edge cases.
