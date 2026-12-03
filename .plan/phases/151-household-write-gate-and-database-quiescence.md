# Phase 151 - Household Write Gate and Database Quiescence

**Target release:** `v0.12.0`  
**Expected effort:** 8-12 focused hours  
**Previous:** Phase 150 - Android Security Threat and UX Gate  
**Next:** Phase 152 - Safe Two-Database Snapshot Creation  
**Risk:** Cross-cutting concurrency boundary  
**Release result:** Household has one explicit authority that can stop new writes, drain in-flight writes and prove both databases are safe to snapshot or replace.

## 1. Outcome
Introduce the write/maintenance coordination boundary required by every later backup and restore phase.

The goal is not a generic lock service. The goal is one Household-owned protocol that can answer, deterministically:

```text
May a new authoritative mutation start now?
Are any authoritative mutations already in flight?
Have all writers reached a safe boundary?
May database drivers now be checkpointed/closed?
```

Snapshot and restore must never infer this from UI idleness, WorkManager state, or a best-effort delay.

## 2. Inherited authority
Phase 151 inherits these facts unchanged:

- Android is the sole authoritative writer.
- `household.db` and `household_evidence.db` are physically separate but one recovery unit.
- financial writes, evidence imports, automation, installment materialization and card settlement already have application-service boundaries;
- Phase 121 explicitly rejected pretending two-database writes are atomic;
- M10 has one process-local security session and fresh-auth support for future Restore;
- device/background work may continue when no screen is visible.

Do not replace those contracts with a new transaction framework.

## 3. Core invariant
Every authoritative mutation must execute inside a registered write permit:

```text
acquireWritePermit(operation)
        -> execute owned mutation
        -> release permit in finally
```

Snapshot/restore acquires the maintenance side:

```text
OPEN
 -> DRAINING
 -> QUIESCED
 -> MAINTENANCE
 -> OPEN
```

No new write permit may start after transition to `DRAINING`.

## 4. Canonical state model
Create a closed state model similar to:

```kotlin
sealed interface HouseholdWriteGateState {
    data object Open : HouseholdWriteGateState
    data class Draining(val reason: MaintenanceReason) : HouseholdWriteGateState
    data class Quiesced(val reason: MaintenanceReason) : HouseholdWriteGateState
    data class Maintenance(val reason: MaintenanceReason) : HouseholdWriteGateState
}
```

Allowed `MaintenanceReason` values in B1:

```text
SNAPSHOT
RESTORE
RECOVERY
```

Do not use free-form strings to decide behavior.

## 5. Write permit contract
Create a common application contract such as:

```kotlin
interface HouseholdWriteGate {
    suspend fun <T> withWritePermit(
        operation: HouseholdWriteOperation,
        block: suspend () -> T,
    ): T

    suspend fun acquireMaintenance(
        reason: MaintenanceReason,
    ): MaintenanceLease

    val state: StateFlow<HouseholdWriteGateState>
}
```

`MaintenanceLease` is explicit and `AutoCloseable`-like. Releasing it returns the gate to `OPEN` only after the caller has completed the maintenance sequence.

## 6. Write operation vocabulary
Use bounded typed operation categories for diagnostics, for example:

```text
TRANSACTION_MUTATION
TRANSFER_MUTATION
ACCOUNT_CONFIGURATION
BUDGET_MUTATION
AUTOMATION_MATERIALIZATION
INSTALLMENT_MATERIALIZATION
CARD_SETTLEMENT
EVIDENCE_IMPORT
EVIDENCE_LINK_MUTATION
SETTINGS_MUTATION
IMPORT_COMMIT
RESET
```

This vocabulary is diagnostic only. It must not branch financial logic.

## 7. In-flight accounting
The gate owns an in-memory count/set of active permits.

Maintenance acquisition:

1. atomically changes `OPEN -> DRAINING`;
2. rejects or defers all new write permits;
3. waits for existing permits to leave;
4. transitions to `QUIESCED`;
5. returns a maintenance lease;
6. caller enters `MAINTENANCE` before touching drivers/files.

There must be no race in which a writer observes OPEN after the maintenance request has logically won.

## 8. New-write behavior while draining
B1 behavior is fail-fast for interactive writes and retry-later for background reconciliation.

Typed result examples:

```text
HouseholdTemporarilyReadOnly(SNAPSHOT)
HouseholdTemporarilyReadOnly(RESTORE)
```

Do not leave UI saves spinning indefinitely behind a hidden mutex.

Background workers may translate the same result into retry/backoff through their existing orchestrator.

## 9. Existing write behavior
A write that already holds a permit is allowed to finish its own atomic boundary.

Maintenance must not cancel it halfway through a transaction merely to speed up backup.

Examples:

- an Expense insert + tag relations completes or rolls back;
- a Transfer aggregate edit completes or rolls back;
- an Evidence chunk import finishes its current owned operation or reaches its existing recoverable STAGING boundary;
- a card settlement completes its TransferPair + provenance protocol.

## 10. Timeouts
Maintenance waiting is bounded and observable.

Introduce a typed failure such as:

```text
WriteDrainTimedOut(activeOperations)
```

The timeout is configuration/internal policy, not a user-facing financial setting.

A timeout aborts maintenance and reopens the gate. It does not kill active writers.

## 11. Cancellation
If snapshot acquisition is cancelled while still draining:

```text
DRAINING -> OPEN
```

If cancellation occurs after the maintenance lease is granted, the owner must execute cleanup/reopen logic before releasing the lease.

Never release the gate first and clean files/drivers afterward.

## 12. Reentrancy rule
Write permits are not recursively acquired by nested application services.

The outer use case owns the permit. Lower repositories do not reacquire it.

If an existing service composes another service, expose an internal already-authorized path or move the permit to the true aggregate boundary.

This prevents deadlock and accidental permit-count inflation.

## 13. Driver lifecycle boundary
The gate itself does **not** close SQLDelight drivers.

That belongs to the database maintenance coordinator introduced in Phase 152/157.

Phase 151 only proves no authoritative writer can be inside a DB mutation when the maintenance owner requests driver shutdown.

## 14. Reads during drain/quiescence
Normal reads may continue while the gate is `DRAINING` or `QUIESCED` until the database maintenance coordinator begins driver closure.

When drivers are intentionally unavailable, read repositories return a typed temporary-unavailable failure or their feature state renders a maintenance overlay.

Do not convert closed-driver exceptions into empty lists or zero balances.

## 15. UI contract
Expose one app-level maintenance state that the Android shell can render:

```text
Creating backup...
Preparing restore...
Recovering household...
```

Write actions become disabled with an explanation. Read-only screens may remain visible until driver closure requires a blocking overlay.

## 16. WorkManager integration
Audit every writer invoked by WorkManager:

- automation occurrence reconciliation;
- installment materialization;
- auto card settlement;
- future backup/Drive work.

All financial/evidence writers must ultimately pass the gate.

Do not pause WorkManager globally; the gate is the source of truth.

## 17. Evidence import integration
Evidence import is special because it may stream for a long time.

B1 rule:

- an import holds a write permit for its owned import operation;
- snapshot waits for it to reach completion or a valid recoverable boundary;
- maintenance timeout may fail backup rather than corrupting or killing the import;
- Restore must never start while evidence import owns a permit.

If later profiling shows long evidence imports make backup unusable, amend this phase before redesigning permit granularity.

## 18. Reset/import integration
M9 structured import and reset are themselves authoritative maintenance-style mutations.

They must either:

- execute inside a write permit when only `household.db` is mutated; or
- acquire maintenance ownership when both databases/drivers are deliberately replaced/cleared.

Do not allow snapshot to race Reset Contents or Complete Reset.

## 19. Process death
The gate is process-local coordination, not durable recovery state.

After process death:

```text
state = OPEN
active permit count = 0
```

Any durable cross-file recovery is owned later by restore/snapshot journals, not by serializing the mutex state.

## 20. Observability
Emit privacy-safe structural events only:

```text
write_gate.drain_requested
write_gate.drain_completed
write_gate.drain_timeout
write_gate.maintenance_entered
write_gate.maintenance_released
```

Allowed context:

```text
maintenance reason
active operation categories/count
elapsed duration
result
```

Never emit transaction descriptions, account names or evidence filenames.

## 21. Target package ownership
Create/extend approximately:

```text
shared/.../feature/backup/application/HouseholdWriteGate.kt
shared/.../feature/backup/application/HouseholdWriteOperation.kt
shared/.../feature/backup/application/MaintenanceLease.kt
shared/.../feature/backup/application/MaintenanceReason.kt
shared/.../feature/backup/application/DefaultHouseholdWriteGate.kt
```

Modify composition roots so one gate instance is shared by all authoritative writer use cases.

## 22. Writer migration blast radius
Audit and wire at minimum:

```text
transactions
transfers
accounts/categories/tags
budgets
settings
cards
installments
automation
evidence
M9 import/reset
```

Do not migrate read-only query services.

## 23. Explicitly do not modify
Do not change:

- financial sign rules;
- transaction schema;
- EvidencePayload hashing/chunk rules;
- security credential storage;
- snapshot format, which starts in Phase 153/155;
- Windows behavior.

## 24. Unit tests
Add deterministic coroutine tests for:

1. multiple writes may execute concurrently when OPEN if their own repositories allow it;
2. maintenance request prevents new permits;
3. maintenance waits for existing permit;
4. final permit release transitions to QUIESCED;
5. drain timeout reopens gate;
6. canceled drain reopens gate;
7. interactive write receives typed temporary-read-only failure;
8. background writer can classify retryable result;
9. maintenance lease release returns OPEN;
10. nested/reentrant misuse fails explicitly rather than deadlocking;
11. late writer cannot slip in between drain completion and maintenance ownership;
12. observability emits no private fixture data.

## 25. Integration tests
Use fake transaction/evidence writers to prove:

```text
long write starts
snapshot requests maintenance
second write attempts
second write rejected
first write commits
maintenance granted
```

Then prove writes resume after maintenance release.

## 26. Manual QA
On Android debug build:

- begin a deliberately slowed evidence import;
- request Backup;
- verify backup waits or times out visibly;
- attempt to save a transaction during drain;
- verify no silent loss and clear temporary-read-only feedback;
- cancel backup before maintenance acquisition;
- verify normal writes immediately resume.

## 27. Completion checklist
Phase 151 is complete only when:

- [ ] one composition-root-owned gate exists;
- [ ] every authoritative writer is inventoried;
- [ ] every in-scope writer participates;
- [ ] new writes cannot enter after drain wins;
- [ ] existing writes finish safely;
- [ ] timeout/cancellation reopen the gate;
- [ ] reads never turn maintenance failure into fake data;
- [ ] WorkManager writers use the same gate;
- [ ] no financial/evidence semantics changed;
- [ ] tests and manual race proof pass.

## 28. Handoff to Phase 152
Phase 152 may assume it can acquire a maintenance lease and reach a point where no authoritative mutation is active. It must now use that guarantee to checkpoint/close both SQLite databases, copy stable database files to staging, reopen live operation quickly and prove the staged pair is a coherent snapshot candidate.
