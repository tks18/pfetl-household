# Phase 157 - Coordinated Live Replacement and Rollback

**Target release:** `v0.12.0`  
**Expected effort:** 14-18 focused hours  
**Previous:** Phase 156 - Snapshot Restore Staging and Validation  
**Next:** Phase 158 - Recovery Hardening and Corruption Drills  
**Risk:** Highest durability risk in M11  
**Release result:** a validated restore candidate can replace both live databases together with durable crash recovery and full rollback if any step fails.

## 1. Outcome
Implement the commit half of Restore.

The contract is stronger than "copy two files":

> After any synchronous failure or process crash, the next startup must converge to either the complete old database pair or the complete validated new database pair. A mixed pair is never accepted as normal live state.

## 2. Fresh-auth requirement
Before entering maintenance, require the M10 fresh-auth reason `RESTORE`.

If auth is canceled/fails:

```text
candidate remains staged or is safely discarded by caller policy
live state unchanged
```

Do not add a second restore-specific password beyond snapshot passphrase + app fresh auth.

## 3. Durable recovery journal
Because the databases themselves are being replaced, store restore commit journal outside both DBs in app-private filesystem.

Example:

```text
restore-journal/<restore-session-id>.json
```

Journal includes only structural paths/IDs/states, no financial content.

## 4. State machine
Use explicit durable states such as:

```text
PREPARED
LIVE_CLOSED
OLD_MOVED_ASIDE
HOUSEHOLD_INSTALLED
EVIDENCE_INSTALLED
NEW_PAIR_OPENED
VERIFIED
COMMITTED
ROLLING_BACK
ROLLED_BACK
```

Persist and fsync journal transition before the next destructive filesystem step where needed for recovery.

## 5. Replacement filesystem layout
Within the app-private database directory, reserve deterministic rollback names scoped to restore session, for example:

```text
household.db.restore-old-<session>
household_evidence.db.restore-old-<session>
```

Candidate files are moved from staging into the live directory only after validation.

All moves happen on the same filesystem where possible.

## 6. Pre-commit checks
Immediately before maintenance:

- candidate still exists;
- candidate hashes/post-migration descriptor still matches prepared state;
- sufficient free space exists for old pair + new pair simultaneously;
- no other restore journal active;
- security fresh auth valid;
- local backup source remains untouched.

## 7. Maintenance acquisition
Acquire Phase-151 maintenance with reason RESTORE.

New writes stop and current writes drain.

Because live replacement invalidates read connections too, switch the Android shell to a full maintenance overlay before closing drivers.

## 8. Close/checkpoint live pair
Perform final checkpoints then close both live drivers.

No live DB API may remain usable after this point until replacement succeeds or rollback reopens the old pair.

## 9. Stale WAL/SHM handling
After confirmed driver close/checkpoint, inspect/remove stale live `-wal`/`-shm` sidecars according to database-maintenance adapter rules **before** installing candidate main files.

Never let a candidate DB open against WAL pages belonging to the previous live database.

This is a mandatory test scenario.

## 10. Move old pair aside
Rename both live main DBs to restore-session rollback names.

Do not delete them.

After each filesystem mutation, persist journal state.

If moving the second old DB fails, move the first one back and reopen old pair.

## 11. Install candidate pair
Move/copy candidate household DB into canonical live path, then candidate evidence DB.

A crash may occur between those operations, which is why the journal exists.

No code is allowed to interpret `HOUSEHOLD_INSTALLED` as successful restore.

## 12. Open new pair
Open both drivers with normal production configuration.

Run:

```text
schema current
integrity smoke
foreign keys enabled
basic household read
evidence read
cross-database evidence link smoke
```

Only after both open successfully may journal advance to NEW_PAIR_OPENED.

## 13. Post-install verification
Run a bounded verification suite against live new pair:

- snapshot ID/candidate provenance available in operation report;
- DB schemas current;
- no FK violations;
- Evidence inventory matches candidate post-migration expectation;
- account/transaction/evidence smoke queries succeed.

This is not a full Phase-160 certification run on every restore.

## 14. Commit point
Only after VERIFIED:

1. mark journal COMMITTED and fsync;
2. reopen normal app navigation/read state;
3. release maintenance;
4. asynchronously/after safe point remove old rollback DB files and candidate staging;
5. delete completed journal after cleanup is proven.

Do not delete rollback files before durable COMMITTED state.

## 15. Rollback trigger
Any failure after old pair begins moving aside and before COMMITTED triggers coordinated rollback.

Examples:

```text
candidate move failure
second DB install failure
new DB open failure
integrity failure
cross-DB evidence smoke failure
unexpected IO failure
```

## 16. Rollback sequence
Under maintenance:

```text
close any opened new drivers
remove/quarantine partial new live files
move old household back
move old evidence back
remove stale sidecars
open both old drivers
verify old pair smoke/integrity
mark ROLLED_BACK
release maintenance only after old pair healthy
```

If rollback itself cannot restore a valid pair, keep app in fatal recovery mode. Do not expose partially usable finance UI.

## 17. Startup recovery
Before normal database composition on app launch:

1. inspect restore journal directory;
2. if no active journal, proceed normal;
3. if COMMITTED with cleanup pending, verify new pair and finish cleanup;
4. if any pre-commit/mid-install state exists, execute deterministic convergence policy;
5. prefer old pair rollback unless journal proves new pair reached VERIFIED/COMMITTED;
6. never guess based only on which files happen to exist.

This startup recovery runs before repositories are exposed.

## 18. Recovery decision examples
### Crash at `OLD_MOVED_ASIDE`
Old pair exists in rollback names; candidates not fully installed -> restore old pair.

### Crash at `HOUSEHOLD_INSTALLED`
Mixed candidate/live state -> remove candidate household live file, restore both old DBs.

### Crash at `EVIDENCE_INSTALLED`
Both candidate main files may exist but no verified open -> conservative rollback to old pair.

### Crash after `VERIFIED` before `COMMITTED`
Policy may either complete commit if journal and candidate proof are durable, or conservatively rollback. B1 chooses **rollback unless COMMITTED is durable**, keeping one simple rule.

### Crash after COMMITTED before old cleanup
Keep verified new pair, delete old rollback files after startup verification.

## 19. Candidate/old pair file permissions
Preserve app-private ownership and required file permissions.

Do not accidentally make restored DBs world-readable through generic copy defaults.

## 20. Database identity and sidecars
The replacement service owns all canonical DB path/sidecar manipulation.

Feature repositories must never rename SQLite files themselves.

## 21. UI behavior
During commit:

```text
Restoring household...
Do not close the app.
```

But correctness must **not** depend on the user obeying that message. Process kill/power loss is explicitly recoverable.

On successful restore, clear navigation stacks/cached read models so no old in-memory transaction/detail data remains displayed.

## 22. Security session after restore
Conservative B1 behavior:

```text
successful restore
-> clear authenticated session
-> return to lock/start gate
```

This prevents stale UI/session assumptions after wholesale data replacement.

Do not alter PIN/biometric configuration from snapshot because M10 device security is device-local, not part of household DB restore.

## 23. Device preferences
Restore of household snapshot does not overwrite Android DataStore device preferences unless a later explicit product contract says otherwise.

Household/domain settings inside `household.db` are restored because they are part of Household truth.

## 24. Backup secret
Restoring a snapshot does not automatically replace the device-cached backup passphrase with the passphrase used to decrypt it.

The user may separately choose to remember that secret after success.

## 25. Observability
Emit structural recovery journal transitions and results. Never log candidate DB bytes, secret/passphrase or private rows.

## 26. Target files
Create approximately:

```text
shared/.../feature/backup/application/CommitSnapshotRestore.kt
shared/.../feature/backup/application/RestoreRecoveryCoordinator.kt
shared/.../feature/backup/domain/RestoreJournal.kt
shared/.../feature/backup/domain/RestoreJournalState.kt
androidApp/.../backup/AndroidRestoreJournalStore.kt
androidApp/.../backup/AndroidDatabaseReplacementFilesystem.kt
```

Startup composition must invoke recovery coordinator before normal DB repository graph is published.

## 27. Explicitly do not modify
Do not:

- restore device PIN/biometric state;
- alter external/local snapshot source file;
- upload to Drive;
- keep mixed DB pair because one side opened successfully;
- delete old pair before COMMITTED.

## 28. Fault-injection tests
Inject crash/failure at every state transition:

1. before LIVE_CLOSED;
2. after LIVE_CLOSED;
3. after first old DB move;
4. after OLD_MOVED_ASIDE;
5. after HOUSEHOLD_INSTALLED;
6. after EVIDENCE_INSTALLED;
7. during first new driver open;
8. during second new driver open;
9. after NEW_PAIR_OPENED;
10. during verification;
11. after VERIFIED before COMMITTED;
12. after COMMITTED before rollback cleanup;
13. during rollback first file move;
14. during rollback second file move.

Each test restarts through the real startup recovery coordinator and proves convergence.

## 29. Mixed-WAL test
Create old live DBs with WAL sidecars, checkpoint/close, simulate stale sidecar residue, install candidate DBs and prove old sidecar pages cannot contaminate candidate state.

## 30. Financial/evidence oracle test
Fingerprint old and candidate fixtures independently.

After successful restore, all live fingerprints must equal candidate.

After any rollback scenario, all live fingerprints must equal old.

No test may accept a hybrid.

## 31. Manual Android QA
Using synthetic data:

- restore a valid snapshot;
- force-stop the app at debug-injected commit states;
- relaunch;
- verify old or new pair according to journal rule;
- verify no partial UI loads before recovery finishes;
- verify lock screen returns after successful restore.

## 32. Completion checklist
- [ ] durable journal exists outside both DBs;
- [ ] exact replacement states are persisted;
- [ ] old pair retained until COMMITTED;
- [ ] candidate pair verified after install;
- [ ] any pre-commit failure rolls back both DBs;
- [ ] startup recovery handles every crash state;
- [ ] stale WAL/SHM cannot contaminate replacement;
- [ ] UI/session caches clear after success;
- [ ] restore never changes device security/preferences unexpectedly;
- [ ] mixed-pair oracle tests all fail.

## 33. Handoff to Phase 158
Phase 158 must now attack the complete acquisition/encryption/prepare/commit/recovery chain with corruption and crash drills, add startup reconciliation for abandoned snapshot/restore artifacts and prove the app fails closed when neither old nor candidate pair can be trusted.
