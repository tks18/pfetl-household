# Phase 158 - Recovery Hardening and Corruption Drills

**Target release:** `v0.12.0`  
**Expected effort:** 10-14 focused hours  
**Previous:** Phase 157 - Coordinated Live Replacement and Rollback  
**Next:** Phase 159 - Local Backup, Restore and Retention Experience  
**Risk:** Failure-path completeness  
**Release result:** M11 recovery artifacts, corrupt snapshots and interrupted operations converge predictably instead of leaving ambiguous files or silent data loss.

## 1. Outcome
Harden the full M11 engine before exposing it as a polished user workflow.

This phase is not another restore implementation. It is the deliberate failure campaign that proves the previous phases are recoverable in combinations that happy-path unit tests do not exercise.

## 2. Recovery artifact inventory
On startup, classify only known PFETL-owned directories/files:

```text
snapshot-staging/
restore-staging/
restore-journal/
managed-backups/*.part
managed-backups/*.pfhhsnapshot
rollback DB names
```

Never recursively delete arbitrary cache/files directories.

## 3. Startup recovery order
Before normal app composition:

```text
1. restore replacement journal recovery
2. database pair open/integrity smoke
3. abandoned restore plaintext cleanup
4. abandoned snapshot plaintext cleanup
5. stale .part encrypted output cleanup
6. normal repositories/workers
```

Restore journal recovery comes first because it may decide which DB files are canonical.

## 4. Fatal recovery mode
If neither a complete old pair nor a verified candidate pair can be opened after an interrupted restore:

```text
app enters RECOVERY_REQUIRED
```

The normal financial UI remains unavailable.

Available actions may include:

```text
Restore another snapshot
Copy sanitized diagnostics
Exit
```

Do not expose half-readable data as if the household were healthy.

## 5. Snapshot corruption matrix
Create fixtures for:

- invalid magic;
- truncated header;
- unsupported version;
- excessive KDF parameters;
- wrong passphrase;
- changed AAD/header byte;
- changed ciphertext byte;
- changed GCM tag;
- truncated ciphertext;
- duplicate ZIP entry;
- ZIP traversal;
- missing manifest;
- missing household DB;
- missing evidence DB;
- manifest hash mismatch;
- corrupt SQLite page;
- FK violation;
- evidence inventory mismatch;
- schema newer than app;
- unsupported old schema.

Every case must fail before live replacement.

## 6. Low-disk drills
Simulate low disk during:

```text
snapshot DB copy
encrypted snapshot write
restore decrypt/extract
restore candidate migration
old-pair rollback retention
candidate install
```

The error must be typed and leave a recoverable canonical pair.

Do not assume free-space preflight prevents runtime ENOSPC.

## 7. Permission/IO drills
Inject:

- unreadable source snapshot;
- read failure mid-ciphertext;
- staging file permission failure;
- fsync failure where surfaced;
- rename/move failure;
- SAF destination write cancellation in Phase 159 integration hooks.

## 8. Process-death drills
Use deterministic fault hooks in debug/test builds to terminate after meaningful durable boundaries.

Do not keep production `if(debugCrashAtX)` branches scattered through business logic. Isolate a test fault-injection interface.

## 9. Fault injection contract
Example:

```kotlin
interface BackupFaultInjector {
    suspend fun hit(point: BackupFaultPoint)
}
```

Production implementation is no-op and can be removed by optimizer. Tests inject exceptions/process-stop simulation.

Typed points cover acquisition, encrypt, prepare, replacement and rollback.

## 10. Stale plaintext cleanup
Any abandoned decrypted/raw restore staging is privacy-sensitive.

Startup cleanup:

- confirms no active journal references it;
- closes handles;
- deletes recursively within dedicated root;
- records only structural cleanup result.

No plaintext restore DB should remain indefinitely after a failed prepare.

## 11. Stale encrypted `.part` cleanup
`.pfhhsnapshot.part` is never valid.

Old `.part` files in PFETL-managed backup directories may be deleted after proving no active writer owns them.

Never delete a user-selected external SAF file merely because its name ends with `.part`.

## 12. Completed snapshot immutability
Once a `.pfhhsnapshot` reaches finalized state, background cleanup/retention must treat it as immutable.

Validation reads it; nobody edits it in place.

A new backup always produces a new SnapshotId/file.

## 13. Database open hardening
After startup/recovery, both DBs must open successfully before the app leaves bootstrap.

If one opens and the other does not:

```text
RECOVERY_REQUIRED
```

not "Evidence unavailable" while allowing financial writes. They are one recovery unit.

## 14. Live pair generation marker
If useful to detect accidental mixed pairs, introduce a small shared `recovery_generation_id`/snapshot lineage metadata written into both databases only through a safe migration/transaction design.

However, do not add this merely because it sounds elegant. The primary authority remains restore journal + pair validation. Add a generation marker only if implementation archaeology proves it materially improves mixed-pair detection without contaminating domain schema.

## 15. Corrupt evidence semantics
A restored snapshot may honestly contain EvidencePayload rows marked CORRUPT.

That is not the same as the **SQLite evidence database being corrupt**.

Recovery logic must distinguish:

```text
DB corruption -> restore candidate invalid/fatal
known evidence payload corruption -> evidence health DEGRADED, snapshot may still be valid
```

## 16. Backup source preservation
A failed restore never modifies/deletes the source `.pfhhsnapshot`, whether app-managed or SAF-provided.

This gives the user another attempt with corrected passphrase/app version/device storage.

## 17. Recovery diagnostics
Provide a sanitized `BackupRecoveryDiagnostics` model containing:

```text
current recovery mode
active/last restore session ID
journal state
which DB paths exist (logical labels only in UI copy)
schema versions if readable
last failure class
staging cleanup status
```

No passphrase, account names, transaction text or evidence filenames.

## 18. User-facing failure hierarchy
Map failures into useful categories:

```text
Snapshot cannot be decrypted
Snapshot is damaged
Snapshot was created by a newer unsupported version
Not enough free storage
Restore could not be completed; previous household was recovered
Household recovery is required
```

Keep technical typed cause available for sanitized diagnostics.

## 19. Recovery test fixtures
Maintain small deterministic fixtures checked into tests:

- valid tiny snapshot;
- one supported older schema snapshot;
- structurally malformed containers generated in test;
- corrupted DB generated from synthetic data.

Do not check in real Money Manager backups or user financial snapshots.

## 20. Property tests
Where practical, mutate random bytes in header/ciphertext/package and assert parser never crashes with uncaught memory/path behavior and never reaches live replacement for unauthenticated content.

## 21. Security integration
Verify recovery mode still obeys:

- M10 lock/fresh auth for Restore;
- Recents privacy;
- log redaction;
- temp-file cleanup;
- no passphrase persistence unless explicit protected cache.

## 22. Worker integration
During RECOVERY_REQUIRED or restore maintenance, automation/installment/card workers must not mutate DBs.

They should return retry/disabled state until normal composition is restored.

## 23. Explicitly do not modify
Do not add:

- Google Drive download/upload;
- Windows recovery UX;
- automatic cloud rollback;
- silent deletion of known corrupt EvidenceItems;
- SQL repair tools that rewrite corrupt SQLite pages.

## 24. Test matrix
Automate every corruption/low-disk/process-death case above and assert:

```text
live pair unchanged
OR
old pair restored
OR
new pair fully committed
OR
RECOVERY_REQUIRED with no normal writes
```

No fifth state is acceptable.

## 25. Manual corruption drill
On a debug install with synthetic data:

- make valid local snapshot;
- copy and corrupt ciphertext;
- attempt restore -> live state unchanged;
- enable debug crash during replacement;
- force-stop;
- restart -> old state recovered;
- simulate rollback failure -> recovery-required shell appears;
- restore valid backup from recovery shell -> normal app resumes.

## 26. Completion checklist
- [ ] startup reconciliation order is explicit;
- [ ] corrupt container matrix fails before replacement;
- [ ] low-disk paths preserve a valid canonical pair;
- [ ] abandoned plaintext staging is cleaned safely;
- [ ] `.part` files never become backups;
- [ ] source snapshots survive failed restore;
- [ ] one-DB-open state fails closed;
- [ ] recovery-required mode exists for unrecoverable pair state;
- [ ] security/worker behavior in recovery is safe;
- [ ] no real private backup fixture is committed.

## 27. Handoff to Phase 159
Phase 159 may now expose these hardened engines to the user. It must design app-managed local backup history, passphrase/cached-secret flows, retention, Backup Now, Restore, SAF save/open interoperability and clear health/failure status without bypassing the certified preparation/commit protocols.
