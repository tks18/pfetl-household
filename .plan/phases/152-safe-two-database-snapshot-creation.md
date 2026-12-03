# Phase 152 - Safe Two-Database Snapshot Creation

**Target release:** `v0.12.0`  
**Expected effort:** 10-14 focused hours  
**Previous:** Phase 151 - Household Write Gate and Database Quiescence  
**Next:** Phase 153 - Snapshot Manifest and Database Integrity Contract  
**Risk:** Database durability and file-copy correctness  
**Release result:** Android can acquire stable copies of both live databases without naively copying active WAL state.

## 1. Outcome
Build the snapshot acquisition engine that transforms the two live databases into one app-private staged database pair while keeping live unavailability bounded and explicit.

Phase 152 does **not** define the portable `.pfhhsnapshot` format or encryption. It produces a verified staging input for later phases.

## 2. Non-negotiable sequence
The canonical sequence is:

```text
acquire maintenance lease
-> stop new writes / drain writers
-> checkpoint household.db
-> checkpoint household_evidence.db
-> close both SQLDelight drivers
-> copy both main DB files into unique staging directory
-> fsync staged files + staging directory where supported
-> reopen live drivers
-> perform live smoke check
-> release write maintenance as soon as safe
-> continue expensive validation on staged copies
```

Never copy active `.db`, `-wal`, `-shm` files as an ad hoc bundle.

## 3. Why drivers close
The implementation must not rely on SQLite file-copy folklore.

Closing after a successful checkpoint gives one simple B1 invariant:

```text
staged household.db
staged household_evidence.db
```

are standalone database files whose required committed state is not hiding only in a live WAL.

## 4. Checkpoint contract
Before driver close, issue a bounded WAL checkpoint for each database through the data infrastructure layer.

Required result captures:

```text
database
checkpoint mode
busy pages
log pages
checkpointed pages
success/failure
```

A busy/failed checkpoint aborts snapshot acquisition before file copy.

Do not delete WAL/SHM files to force success.

## 5. Database pair identity
Generate a new typed `SnapshotId` before acquisition.

Create app-private staging layout:

```text
cache-or-files/snapshot-staging/<snapshot-id>/
    household.db
    household_evidence.db
    acquisition.json   # internal transient metadata only
```

The staging directory is not yet a publishable backup.

## 6. Staging location
Use app-private storage on the same device filesystem.

Do not stage directly into:

- SAF destination;
- Google Drive;
- Downloads;
- external public storage.

Publishing comes after validation/encryption.

## 7. Free-space preflight
Before maintenance acquisition, estimate required staging space using current DB sizes plus bounded overhead.

If clearly insufficient:

```text
SnapshotInsufficientSpace(requiredBytes, availableBytes)
```

fail before quiescing writers.

Because filesystem free-space reporting may race, copy code must still handle ENOSPC/short-write failures safely.

## 8. File copy implementation
Copy in bounded streaming chunks using file channels/streams.

Forbidden:

```text
Files.readAllBytes(database)
ByteArray(databaseSize)
```

A multi-gigabyte evidence DB must not become a multi-gigabyte heap allocation.

## 9. Copy completeness
For each file capture:

```text
source size before copy
bytes copied
staged size after close
```

The live file is closed and immutable to Household writers during the copy window, so any mismatch is a hard failure.

## 10. Reopen-live-first principle
Once both database files have been copied successfully:

1. reopen the live household driver;
2. reopen the live evidence driver;
3. enable foreign keys/normal driver configuration;
4. run a lightweight smoke read;
5. only then release maintenance.

Full staged `integrity_check` and hashing can continue after live operation resumes.

This keeps user write downtime bounded to acquisition, not packaging/encryption time.

## 11. Reopen failure
If either live driver fails to reopen, keep the maintenance lease held and surface a fatal maintenance failure.

Do **not** reopen the write gate with only one database available.

Phase 158 will add broader recovery drills; Phase 152 must already fail closed.

## 12. Staged copy descriptors
Return a typed result:

```kotlin
SnapshotAcquisition(
    snapshotId,
    stagingDirectory,
    householdDbFile,
    evidenceDbFile,
    acquiredAt,
    liveDowntime,
)
```

Do not expose raw mutable file paths throughout the app.

## 13. Stage ownership
The snapshot service owns the staging directory until one of these occurs:

```text
promoted into encrypted snapshot pipeline
explicit failure cleanup
startup stale-stage reconciliation
```

No UI code deletes individual staged files.

## 14. Startup reconciliation
At app startup, scan only the dedicated snapshot-staging root.

Directories not referenced by an active in-process job and older than a conservative threshold are classified:

```text
ABANDONED_ACQUISITION
```

and may be safely removed after verifying they are not a finalized local backup.

## 15. WAL/SHM hygiene
After clean close/checkpoint, staged output contains only the two main DB files.

Before reopening live DBs, do not manually erase active live WAL/SHM unless the database infrastructure contract explicitly proves they are stale and safe.

Before **restore replacement** later, Phase 157 will handle old WAL/SHM cleanup under closed drivers.

## 16. Database infrastructure boundary
Introduce platform/data contracts roughly like:

```text
HouseholdDatabaseMaintenance
EvidenceDatabaseMaintenance
```

with operations for:

```text
checkpoint
close
open
smokeCheck
schemaVersion
```

The backup application service must not reach into generated SQLDelight driver internals from UI code.

## 17. Acquisition service
Create a use case similar to:

```kotlin
class AcquireSnapshotDatabasePair(
    writeGate,
    householdMaintenance,
    evidenceMaintenance,
    filesystem,
    clock,
    idGenerator,
)
```

Its job ends with stable staged copies and live DBs reopened.

## 18. Failure ordering
If failure occurs:

### before driver close
Abort maintenance, no stage published.

### after household close but before evidence close
Reopen any closed driver before gate release.

### during first copy
Delete partial staging after live reopen.

### between DB copies
Delete entire staging pair; never retain a one-DB candidate as snapshot input.

### after both copies before live reopen
Reopen both live DBs first, then classify stage.

## 19. Cancellation behavior
Cancellation is honored only at safe boundaries.

Once drivers begin closing/copying, the service completes the minimal reopen/cleanup sequence before propagating cancellation.

Do not let coroutine cancellation strand a closed database.

## 20. Progress model
Expose structural progress states:

```text
WAITING_FOR_WRITERS
CHECKPOINTING
CLOSING_DATABASES
COPYING_HOUSEHOLD
COPYING_EVIDENCE
REOPENING_LIVE
ACQUIRED
```

Copy progress may report bytes when sizes are known.

## 21. Observability
Emit only structural metadata:

```text
snapshot.acquisition.started
snapshot.acquisition.live_closed
snapshot.acquisition.live_reopened
snapshot.acquisition.failed
```

Allowed metrics:

```text
DB byte sizes
copy duration
live downtime
failure class
```

No Account/transaction/evidence names.

## 22. Target file blast radius
Create/modify approximately:

```text
shared/.../feature/backup/application/AcquireSnapshotDatabasePair.kt
shared/.../feature/backup/domain/SnapshotId.kt
shared/.../feature/backup/domain/SnapshotAcquisition.kt
shared/.../platform/contract/DatabaseMaintenance.kt
shared/.../infrastructure/database/*MaintenanceAdapter.kt
androidApp/.../backup/AndroidSnapshotFilesystem.kt
```

Composition root wires one maintenance adapter per DB.

## 23. Explicitly do not modify
Do not yet add:

- manifest schema;
- encryption;
- `.pfhhsnapshot` writer;
- retention policy;
- Drive upload;
- Windows snapshot reader.

## 24. Automated tests
Cover at minimum:

1. both checkpoints succeed;
2. household checkpoint fails before close;
3. evidence checkpoint fails before copy;
4. household copy short-write;
5. evidence copy short-write after household copy;
6. insufficient free space preflight;
7. ENOSPC despite preflight;
8. cancellation while waiting for writers;
9. cancellation during copy still reopens drivers;
10. live reopen failure keeps gate closed;
11. copied files equal closed-source byte counts;
12. abandoned staging cleanup never deletes finalized backup paths.

## 25. Integration test with real SQLite
Create WAL-mode household/evidence fixtures, perform committed writes, acquire snapshot, reopen staged DBs independently and prove the committed rows exist without the original WAL/SHM files.

Also prove uncommitted/rolled-back rows are absent.

## 26. Manual Android QA
With synthetic evidence making `household_evidence.db` materially large:

- begin Backup;
- observe maintenance UI;
- measure visible write downtime;
- after live reopen, create a new transaction while staged validation continues;
- verify the new transaction is **not** in the already acquired staged pair;
- verify it is safe in the live DB.

That proves the snapshot point is explicit and live operation resumes before packaging.

## 27. Completion checklist
- [ ] stable two-DB staging pair is produced only after drain/checkpoint/close;
- [ ] no naive live WAL copy exists;
- [ ] file copy is bounded-memory;
- [ ] live drivers reopen before expensive post-copy work;
- [ ] one-DB partial stages are never promoted;
- [ ] cancellation/failure cannot strand drivers closed;
- [ ] stale acquisition directories are recoverable;
- [ ] real-WAL integration proof passes;
- [ ] no later snapshot/encryption concern is pulled forward.

## 28. Handoff to Phase 153
Phase 153 receives a stable staged database pair. It must define the canonical manifest, verify both SQLite databases structurally, compute their exact byte hashes/sizes and establish snapshot format compatibility metadata before any portable package is encrypted.
