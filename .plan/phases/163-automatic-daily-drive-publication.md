# Phase 163 - Automatic Daily Drive Publication

**Target release:** `v0.13.0`  
**Expected effort:** 12-16 focused hours  
**Previous:** Phase 162 - Reliable Encrypted Snapshot Publication  
**Next:** Phase 164 - Drive Backup Status, Retention and Failure UX  
**Risk:** Background scheduling, unattended secret access, retries and duplicate-publication control  
**Release result:** Android can attempt one fresh encrypted Household backup publication per day without exact-alarm assumptions, duplicate snapshots or interactive authentication prompts.

## 1. Outcome
Add automatic daily off-device backup publication using WorkManager as a thin scheduler around already-certified M11 snapshot creation and Phase-162 publication services.

The canonical dependency chain is:

```text
WorkManager wake-up
    |
    v
RunDailyBackupPublication use case
    |
    +-- validate policy/destination/secret
    |
    +-- create one fresh local M11 snapshot
    |
    +-- publish via Phase 162
    |
    +-- record result
    |
    +-- invoke Phase-164 retention after success
```

The Worker contains no financial, snapshot-format, crypto or provider-streaming logic.

## 2. Daily does not mean exact clock time
WorkManager periodic execution is intentionally inexact because Android may delay work for Doze, battery optimization and constraints.

M12 therefore defines **daily freshness**, not exact execution at 02:00:00.

B1 success rule:

```text
when automatic publication is enabled,
PFETL should obtain at most one successful scheduled publication for a local calendar day,
as soon as WorkManager is permitted to run and prerequisites are satisfied.
```

A delayed run is not a correctness failure if Android intentionally deferred it.

## 3. WorkManager authority
Use one unique periodic work identity, conceptually:

```text
pfetl-household-daily-backup-publication
```

Use `ExistingPeriodicWorkPolicy.UPDATE` or the current equivalent that preserves correct unique periodic behavior under settings updates.

Do not enqueue a new independent periodic worker every app launch.

## 4. Default schedule
Initial policy:

```text
repeat interval: 24 hours
flex:            several-hour window, e.g. 6 hours
```

Exact constants should follow current WorkManager constraints at implementation time.

The UI may display:

```text
Automatic daily backup
Android chooses the exact run time based on system conditions.
```

Do not display a fake exact next-run timestamp.

## 5. Network constraints
Default:

```text
NetworkType.CONNECTED
BatteryNotLow = true
StorageNotLow = true
```

Optional user policy may support:

```text
ANY_NETWORK
UNMETERED_ONLY
```

Do not require charging by default unless profiling shows a strong operational reason.

Changing the network policy updates the unique periodic work rather than creating a second worker.

## 6. Background secret prerequisite
Creating a fresh encrypted snapshot without UI interaction requires the M11 backup passphrase to be cached through the M10/M11 Keystore-protected secret path.

Automatic publication state therefore distinguishes:

```text
READY
NEEDS_BACKUP_SECRET
NEEDS_DESTINATION
NEEDS_DESTINATION_PERMISSION
DISABLED
```

The Worker must never show a PIN/passphrase prompt in background.

If no cached backup secret exists:

```text
worker -> ACTION_REQUIRED
```

not endless retry.

## 7. Security boundary
The cached backup secret is used only through the `BackupSecretStore` abstraction.

The Worker must not:

- read raw DataStore ciphertext fields directly;
- log secret length/value;
- keep a passphrase in WorkManager input data;
- serialize a passphrase into worker progress;
- fall back to the app PIN.

## 8. Fresh snapshot rule
Every scheduled daily attempt creates a fresh M11 snapshot at the time the worker actually runs.

Reason:

```text
"latest local backup from earlier today"
may predate financial changes made later that day.
```

Do not infer freshness from filename/day alone.

A retry of the **same worker attempt**, however, must reuse the already-created local snapshot rather than create a new snapshot for every network retry.

## 9. Daily publication journal
Persist one small device-local orchestration record:

```text
DailyPublicationRunId
scheduled local date
state
snapshot ID/local ref once created
publication attempt ID once started
attempt count
createdAt/updatedAt
sanitized failure class
```

This record lets a retry continue from the same snapshot.

Do not store it in `household.db`.

## 10. State machine

```text
SCHEDULED
PRECHECK
CREATING_SNAPSHOT
SNAPSHOT_READY
PUBLISHING
SUCCEEDED
RETRYABLE_FAILURE
ACTION_REQUIRED
FAILED_TERMINAL
```

A retryable worker invocation resumes from the durable state where safe.

## 11. Preflight sequence
Before creating a snapshot:

```text
1. automatic publication enabled?
2. app not in M11 RECOVERY_REQUIRED?
3. configured destination exists?
4. persisted destination permission valid?
5. required destination capabilities remain acceptable?
6. cached backup secret available?
7. device has sufficient local storage to stage a snapshot?
8. today's scheduled publication already succeeded?
```

Only then acquire M11 snapshot creation.

## 12. Already succeeded today
If a scheduled publication has already succeeded for the same device-local calendar date:

```text
return success/no-op
```

Do not create another daily snapshot because WorkManager re-ran or app settings updated.

Manual `Backup Now & Publish` in Phase 164 is separate and may create additional same-day backups intentionally.

## 13. Snapshot creation
Call the existing M11 application use case.

The Worker does **not**:

- acquire the write gate directly;
- copy DB files;
- build a manifest;
- derive Argon2 keys;
- run AES-GCM itself.

M11 remains the only snapshot engine.

## 14. Retry snapshot pinning
Once the daily run owns a local snapshot:

```text
pin snapshot from local retention
```

until publication reaches a terminal state.

A network retry next hour/day must reuse the same source snapshot for that run.

When the run is permanently abandoned by explicit user action, release the pin.

## 15. Publication
Call Phase 162 exactly once per active attempt:

```text
PublishSnapshot(snapshot, destination)
```

If Phase 162 reconciles an already-existing identical final document to success, the daily run also succeeds idempotently.

## 16. Retry taxonomy
Return WorkManager `retry()` only for genuinely transient conditions, such as:

- provider temporarily unavailable;
- transient I/O/network failure;
- remote temp cleanup pending;
- temporary storage/provider service interruption.

Use exponential backoff within sane bounds.

Do not retry indefinitely for:

- permission revoked;
- missing destination;
- missing cached backup secret;
- destination capability incompatibility;
- final-name content conflict;
- M11 `RECOVERY_REQUIRED`.

Those become `ACTION_REQUIRED`.

## 17. Avoid retry storms
Persist the typed failure and last attempt time.

For action-required failures:

```text
worker terminates successfully from scheduler perspective
status UI shows action required
```

This prevents WorkManager from waking repeatedly for something only the user can fix.

After the user fixes the prerequisite, enqueue a one-time catch-up publication or update the periodic work.

## 18. Process death after snapshot creation
On next Worker start:

```text
journal says SNAPSHOT_READY
local snapshot exists + hash valid
-> reuse it
```

If the local source disappeared unexpectedly:

```text
classify source-lost failure
release stale journal safely
create a new scheduled run only through explicit recovery policy
```

Do not silently create multiple files under the same run ID.

## 19. Process death during publication
Phase 162 owns publication recovery.

Phase 163 only:

- reloads the active publication attempt ID;
- calls/reconciles the Phase-162 service;
- records final daily result.

No Worker-specific remote cleanup implementation.

## 20. App lock interaction
Automatic backup may run while the UI is locked.

This is intentional and safe because:

- the task was explicitly enabled by the user;
- the output is encrypted before publication;
- no UI session is required;
- cached backup secret is Keystore protected.

The Worker must not unlock the application or create an `AuthenticatedSession`.

## 21. Household writes during scheduled backup
M11 snapshot creation acquires the write gate for its bounded acquisition window.

Interactive financial writes during that moment follow the already-certified M11 maintenance behavior.

Phase 163 must not add another global mutex around the whole upload. The Household must remain writable while the encrypted snapshot is being published remotely.

## 22. Long-running data transfer
For publication sizes/durations that exceed ordinary Worker execution expectations, use WorkManager's supported long-running/foreground-worker mechanism with an appropriate non-sensitive notification.

The notification may say:

```text
Publishing encrypted PFETL backup
```

It must not include:

- Account names;
- net worth;
- backup passphrase;
- destination account email;
- evidence filenames.

## 23. Manual and scheduled concurrency
Manual `Backup Now & Publish` and scheduled daily work may overlap.

Use one publication orchestration mutex/queue so:

```text
same source/destination
-> idempotent convergence

different manual and scheduled snapshots
-> serialized publication or explicitly bounded concurrency
```

B1 should prefer serialization to simplify provider behavior and bandwidth.

Do not block local financial writes for the duration of the network publication.

## 24. Destination changed during run
Snapshot publication binds to the destination ID captured at run start.

If the user changes the configured destination while an old run is active:

- existing run may finish to its captured destination if permission remains valid;
- new runs use the new destination;
- do not silently redirect an in-flight snapshot mid-stream.

The UI must make this explicit if an active run exists.

## 25. Device reboot
WorkManager persists scheduled work across reboot.

On restart:

- reload device publication settings;
- reconcile any active daily journal;
- validate persisted URI permission;
- resume/retry according to typed state.

Do not require opening the app after every reboot for automatic backup to remain configured, unless the provider itself requires user reauthorization.

## 26. Time zone/date change
Daily deduplication uses a captured local date from the worker start under the device's current zone.

A time-zone change must not produce an unbounded duplicate loop.

Use stable run IDs plus last-success metadata.

The goal is roughly one successful daily publication, not cryptographically proving one file per civil date under every travel edge case.

## 27. Work scheduling configuration model
Introduce typed device-local policy:

```kotlin
data class AutomaticBackupPublicationPolicy(
    val enabled: Boolean,
    val networkPolicy: BackupNetworkPolicy,
)

enum class BackupNetworkPolicy {
    ANY_CONNECTED,
    UNMETERED_ONLY,
}
```

Do not store a cron expression or arbitrary WorkManager constraints in user preferences.

## 28. Worker design
The Worker should be intentionally boring:

```text
load run use case
execute
map result to success/retry
publish sanitized progress
```

No SQLDelight query building.
No `ContentResolver` streaming.
No cryptographic primitives.
No retention deletion.

## 29. Progress
Expose bounded, non-sensitive progress:

```text
Preparing encrypted snapshot
Publishing backup
Verifying published copy
Finalizing
```

Byte progress may be shown if Phase 162 exposes it safely.

Do not serialize large progress histories into WorkManager data.

## 30. Observability
Record sanitized operational facts:

```text
automatic run ID
snapshot ID
bytes
attempt count
duration
result class
```

Never log:

- passphrase;
- provider URI path contents beyond what diagnostics policy permits;
- Google account identifier;
- financial data.

## 31. Create/modify ownership
Expected implementation areas:

```text
shared/application/backup/publication/
    RunDailyBackupPublication.kt
    AutomaticBackupPublicationPolicy.kt
    DailyPublicationJournal.kt

androidApp/backup/publication/
    DailyBackupPublicationWorker.kt
    BackupPublicationWorkScheduler.kt
```

Modify:

- device preference codec;
- composition root;
- settings UI state consumed by Phase 164;
- M11 local backup pinning integration.

## 32. Automated tests
At minimum:

1. disabled policy -> no snapshot;
2. missing destination -> action required, no retry storm;
3. revoked permission -> action required;
4. missing cached secret -> action required;
5. recovery-required app state -> no backup;
6. fresh run creates exactly one local snapshot;
7. transient upload failure retries same snapshot;
8. retry does not create a second snapshot;
9. successful publication marks local date complete;
10. second scheduled invocation same date no-ops;
11. manual publication can still create same-day backup;
12. process death after snapshot creation reuses source;
13. death during publication delegates to Phase-162 reconciliation;
14. WorkManager policy update does not create duplicate periodic jobs;
15. unmetered policy maps to correct WorkManager constraint;
16. app lock does not block configured background backup;
17. worker cannot create authenticated UI session;
18. destination change does not retarget active run;
19. active source remains retention-pinned;
20. terminal success releases pin;
21. notification contains no private financial content.

## 33. Device QA
On physical Android:

- enable automatic publication;
- reboot device;
- verify unique periodic work remains;
- run with Wi-Fi/mobile constraints;
- simulate Doze/delayed execution where practical;
- lock app and verify backup can run;
- remove cached backup secret and verify action-required state;
- revoke folder permission and verify no retry storm;
- interrupt network during a large publication and verify same snapshot retries;
- verify local finance remains usable while remote publication proceeds.

## 34. Non-goals
This phase does not:

- guarantee exact daily clock time;
- implement exact alarms;
- directly call Drive REST APIs;
- implement remote retention deletion;
- display final rich status/history UI;
- create a live cross-device synchronization system.

## 35. Completion checklist
- [ ] One unique periodic worker exists.
- [ ] Scheduling is explicitly inexact and documented.
- [ ] Default network/battery/storage constraints are typed.
- [ ] Background run requires cached protected backup secret.
- [ ] Missing secret/permission becomes action required, not retry storm.
- [ ] Every scheduled run creates at most one fresh snapshot.
- [ ] Retry reuses the same local snapshot.
- [ ] Publication is delegated to Phase 162.
- [ ] Local financial writes are blocked only during M11 acquisition, not upload.
- [ ] Worker can run while UI is locked without unlocking the app.
- [ ] Device reboot/process death is recoverable.
- [ ] Source pinning protects active retries.
- [ ] Repository is green and committable.

## 36. Handoff to Phase 164
Phase 164 inherits:

```text
configured destination
+ reliable publication service
+ unique daily WorkManager orchestration
+ durable attempt/run status
```

It owns the user-facing status, retention, remediation and M12 certification behavior. It must not duplicate scheduler/publication logic.
