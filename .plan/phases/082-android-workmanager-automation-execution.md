# Phase 082 - Android WorkManager Automation Execution

**Target release:** `v0.5.0`  
**Expected effort:** 5-6 focused hours  
**Previous:** Phase 081  
**Next:** Phase 083 - Automation History and Attention UX  
**Risk:** High  
**Runtime behavior change:** Due automatic rules execute in background when Android provides runtime  
**Schema/persistence change:** No new financial schema; may persist scheduler metadata in existing settings/automation store

## 1. Outcome

Integrate Android WorkManager as an **inexact wake-up mechanism** that invokes shared automation reconciliation and materialization. Financial correctness must not depend on WorkManager running at an exact minute.

## 2. Architectural boundary

Worker responsibility:

```text
wake
-> construct/resolve application use case from composition root
-> call ReconcileAndProcessAutomation(nowDate)
-> map typed result to WorkManager success/retry/failure
-> exit
```

Worker must not:
- calculate recurrence dates;
- construct transaction SQL;
- decide account deltas;
- generate occurrence IDs;
- own retry idempotence;
- bypass confirmation mode.

## 3. Scheduling strategy

Use one durable unique periodic work request for automation reconciliation, not one WorkManager job per rule.

Reasons:
- rules may change frequently;
- WorkManager timing is inexact;
- due dates are date-level financial semantics;
- shared reconciliation already reconstructs missed occurrences safely.

Suggested cadence: daily or suitably frequent bounded cadence. The exact interval must respect WorkManager minimums and battery constraints, but correctness comes from reconciliation on every wake/app-open.

Also invoke reconciliation opportunistically on app foreground/start where cheap so missed background windows catch up quickly.

## 4. Unique work identity

Use stable unique work name, e.g. `household-automation-reconcile`, with an explicit existing-work policy. Updating app settings must not schedule duplicates.

Add boot/update handling only if WorkManager does not already persist/re-enqueue automatically for the chosen request type. Do not add redundant broadcast receivers without need.

## 5. Date and clock

Worker gets current local financial date through injected platform clock/timezone service consistent with app rules. It passes the date to shared application logic.

It must not use `LocalDate.now()` directly in deep worker code if the project already injects Clock/TimeProvider.

## 6. Result mapping

Typed application results:

```text
Completed(created, materialized, pendingConfirmation, skipped)
TemporaryFailure(reason)
PermanentConfigurationFailure(reason)
```

Map:
- temporary DB/platform failure -> `Result.retry()` with WorkManager backoff;
- successful reconciliation, even with some terminal domain failures recorded -> `Result.success()` because retries are occurrence-owned;
- unrecoverable app wiring/database corruption -> `Result.failure()`.

Do not retry forever for a domain validation failure that has already become `FAILED_TERMINAL`.

## 7. Concurrency

WorkManager and foreground reconciliation may overlap. Rely on Phase-078 unique occurrence keys + atomic claims. Add integration test with two concurrent reconciliation calls if feasible.

No global mutex is correctness authority. A process-local mutex may reduce duplicate work but cannot replace DB constraints.

## 8. Observability

Use the app's existing structured logging/telemetry seam if one exists. Do not create a second logger. Emit bounded events such as automation reconcile start/end and counts, avoiding sensitive transaction descriptions in logs.

## 9. Android files in scope

- automation worker;
- scheduler adapter;
- composition-root wiring;
- app-start scheduling hook;
- WorkManager test configuration;
- instrumentation/unit tests.

Shared changes only if a small orchestration use case is needed. Do not move platform APIs into shared.

## 10. Required tests

Android/WorkManager:

```text
unique_periodic_work_scheduled_once
worker_calls_shared_reconcile_use_case
worker_retry_maps_temporary_failure
worker_success_when_domain_terminal_failure_recorded
repeated_worker_runs_do_not_duplicate_transactions
foreground_and_worker_overlap_safe
clock_is_injected
```

Use WorkManager test driver rather than real waiting.

## 11. Physical-device proof

Create a test rule due today and trigger worker using debug/dev command or WorkManager test path. Verify:
- one occurrence;
- one financial materialization;
- second trigger creates nothing;
- airplane/offline mode does not matter for local automation;
- app reopen reconciliation remains safe.

## 12. Non-goals

No exact alarm, foreground service, server push, cloud scheduler or per-rule Android alarm.

## 13. Completion checklist

- [ ] One unique reconciliation worker exists.
- [ ] WorkManager owns no recurrence/accounting logic.
- [ ] Foreground and background paths call same shared use case.
- [ ] Duplicate/overlap safety proven by DB identities.
- [ ] Temporary vs terminal failure mapping is explicit.
- [ ] Physical-device proof passes.

## 14. Commit

`feat(android): execute automation through workmanager wake-ups`

## 15. Handoff to Phase 083

Phase 083 may expose history, pending confirmation, failures and user attention. It must read persisted occurrence state rather than infer status from WorkManager jobs.
