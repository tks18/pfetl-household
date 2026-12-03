# Phase 156 - Snapshot Restore Staging and Validation

**Target release:** `v0.12.0`  
**Expected effort:** 12-16 focused hours  
**Previous:** Phase 155 - Portable Snapshot Encryption Format  
**Next:** Phase 157 - Coordinated Live Replacement and Rollback  
**Risk:** Hostile-input parsing, schema compatibility and pre-restore proof  
**Release result:** a portable snapshot can become a fully validated current-schema restore candidate without touching live Household state.

## 1. Outcome
Build the restore **prepare** pipeline only.

At the end of Phase 156:

```text
live household.db unchanged
live household_evidence.db unchanged
```

and either:

```text
ValidatedRestoreCandidate
```

exists in app-private staging, or the operation failed safely.

## 2. Restore is two-stage
Permanent architecture:

```text
PREPARE
  decrypt + validate + migrate candidate
COMMIT
  coordinated live replacement (Phase 157)
```

The UI must never replace live files while still discovering whether the snapshot is valid.

## 3. Input sources
Support a snapshot stream/file obtained from:

- app-managed local backup;
- Android SAF/OpenDocument;
- future M12 Drive download staging.

The restore parser receives an app-private readable source abstraction, not broad storage permissions.

## 4. Fresh authentication
Calling the final restore workflow is a sensitive operation under M10.

Phase 156 may allow header inspection before auth, but decryption/prepare and especially Phase 157 commit must integrate `requireFreshAuth(RESTORE)` according to the security coordinator.

Do not invent a second PIN prompt.

## 5. Header parsing
Use Phase 155 strict parser and enforce:

```text
magic
supported container version
bounded header length
supported KDF
safe KDF parameter bounds
supported cipher
valid salt/nonce lengths
```

Reject before expensive work when structurally invalid.

## 6. Decryption staging
Create unique app-private restore directory:

```text
restore-staging/<restore-session-id>/raw/
```

Decrypt ciphertext into a temporary package file or directly stream through safe ZIP extraction.

Acceptance of plaintext occurs only after AES-GCM final authentication succeeds.

If using streaming extraction before tag verification, all output remains quarantined and must be deleted on authentication failure.

## 7. ZIP/package safety
Enforce exact entry allowlist:

```text
manifest.json
household.db
household_evidence.db
```

Reject:

- path traversal (`../`);
- absolute paths;
- duplicate names;
- symlinks if parser exposes them;
- unexpected entries;
- missing required entries;
- excessive entry count;
- declared/extracted size beyond device policy;
- compression bomb ratios beyond safe policy.

## 8. Raw snapshot immutability
After authenticated extraction, treat `raw/` as immutable captured evidence.

Do not run migrations directly on the raw copies.

This preserves a forensic basis for manifest/hash verification.

## 9. Manifest validation
Parse through Phase 153 production adapter.

Validate:

- snapshot ID matches header;
- created-at agrees where duplicated;
- format version supported;
- exactly two DB entries;
- expected filenames/logical names;
- structural field bounds;
- compatibility metadata understood.

## 10. Exact raw DB hash/size verification
Before opening/migrating:

```text
SHA256(raw household.db) == manifest household hash
size == manifest household size
SHA256(raw evidence.db) == manifest evidence hash
size == manifest evidence size
```

A mismatch is a hard failure.

## 11. Raw SQLite integrity
Run read-only:

```text
integrity_check
foreign_key_check
user_version
```

on both raw DBs and compare schema versions with manifest.

Do not trust manifest schema metadata more than the actual DB.

## 12. Evidence inventory verification
Build Phase 154 inventory from the raw staged pair and compare to manifest.

Same-schema V1 restore expects exact inventory counts/digest/health.

This catches logically inconsistent packaging even if a future format changes DB representation.

## 13. Schema compatibility decision
Classify each DB:

```text
CURRENT
SUPPORTED_OLDER
TOO_OLD
NEWER_THAN_APP
UNKNOWN
```

Restore cannot downgrade a snapshot from a newer unsupported schema.

An unsupported version fails before live maintenance.

## 14. Migration workspace
For supported older schemas:

```text
copy raw household.db -> candidate/household.db
copy raw evidence.db -> candidate/household_evidence.db
```

Run normal monotonic SQLDelight migrations against the candidate copies only.

Never alter the raw captured copies.

## 15. Migration order
If migrations have cross-database assumptions, document and test their order explicitly.

B1 default:

1. migrate household candidate;
2. migrate evidence candidate;
3. run cross-database evidence link/inventory validation;
4. reject candidate if any step fails.

No partial candidate is eligible for commit.

## 16. Post-migration validation
Against candidate copies run:

```text
current schema version check
integrity_check
foreign_key_check
required index/table smoke checks
Evidence integrity/inventory reconciliation
Household semantic smoke queries
```

Use the same production adapters that will open live files after replacement where feasible.

## 17. Canonical evidence preservation across migration
A storage migration may change raw DB bytes.

Therefore compare canonical evidence payload universe using the Phase-154 digest/migration reconciliation contract, not the old database SHA after migration.

No migration may lose READY payload identity, EvidenceItem identity or EvidenceLink identity silently.

## 18. Financial smoke validation
Do not recompute every analytical output during restore preparation, but run bounded high-value checks:

- account balance query opens;
- transaction count/query opens;
- transfer pair referential integrity;
- currency/main setting resolvable;
- card profile references valid;
- budget/automation tables readable;
- no migration introduced FK violations.

Phase 160 performs deeper fixture reconciliation.

## 19. Restore candidate descriptor
Return:

```kotlin
ValidatedRestoreCandidate(
    restoreSessionId,
    snapshotId,
    createdAt,
    sourceSchemaVersions,
    candidateSchemaVersions,
    householdFile,
    evidenceFile,
    evidenceHealth,
    migrationSummary,
)
```

Only this type may enter Phase 157 replacement.

Do not allow arbitrary file paths to call the replacement service.

## 20. User-visible preview
After successful prepare, UI may show safe summary:

```text
Snapshot date
App/format version
Database compatibility
Evidence health
Approximate snapshot size
Migration required: Yes/No
```

Do not expose private financial values before the user confirms restore.

## 21. Degraded evidence restore
A structurally valid snapshot whose evidence health is DEGRADED may still produce a restore candidate, but UI must clearly warn.

Restore must reproduce known degradation honestly.

Do not silently discard corrupt payload rows during migration.

## 22. Failure taxonomy
Use typed failures such as:

```text
SnapshotHeaderInvalid
SnapshotKdfUnsupported
SnapshotAuthenticationFailed
SnapshotPackageUnsafe
SnapshotManifestInvalid
SnapshotDatabaseHashMismatch
SnapshotDatabaseIntegrityFailed
SnapshotEvidenceInventoryMismatch
SnapshotSchemaTooNew
SnapshotSchemaTooOld
SnapshotMigrationFailed
SnapshotCandidateValidationFailed
```

User messages may be simpler, but diagnostics retain structural cause.

## 23. Cancellation
Cancellation at any prepare step deletes candidate/raw plaintext staging after streams are closed.

The encrypted source backup remains untouched.

Never leave decrypted DB copies in long-lived cache after cancel.

## 24. Startup stale-restore cleanup
Dedicated app-private `restore-staging/` is scanned at startup.

Any session not referenced by the durable replacement journal (Phase 157) is safe to remove after confirming no active in-process restore.

Do not delete Phase-157 rollback files through this generic cleanup path.

## 25. Observability
Emit structural stages and failure classes, never passphrase, filenames from evidence, account labels or transaction text.

## 26. Target files
Create approximately:

```text
shared/.../feature/backup/application/PrepareSnapshotRestore.kt
shared/.../feature/backup/domain/ValidatedRestoreCandidate.kt
shared/.../feature/backup/domain/RestoreCompatibility.kt
shared/.../feature/backup/domain/RestorePreparationFailure.kt
shared/.../feature/backup/data/SafeSnapshotPackageReader.kt
shared/.../feature/backup/data/RestoreCandidateMigrator.kt
androidApp/.../backup/AndroidRestoreStagingFilesystem.kt
```

## 27. Explicitly do not modify
Do not:

- replace live DBs;
- delete local backups;
- upload/download Drive backups;
- prompt for Windows credentials;
- change backup passphrase.

## 28. Tests
Cover:

1. correct passphrase valid snapshot -> candidate;
2. wrong passphrase;
3. header bit flip;
4. ciphertext/tag bit flip;
5. ZIP traversal entry;
6. unexpected extra entry;
7. missing DB entry;
8. duplicate manifest entry;
9. compression bomb policy;
10. manifest/header snapshot ID mismatch;
11. household DB hash mismatch;
12. evidence DB hash mismatch;
13. integrity failure;
14. evidence inventory mismatch;
15. newer schema rejection;
16. supported older schema migration success;
17. migration failure leaves raw copy unchanged;
18. post-migration FK failure rejects;
19. cancel removes plaintext staging;
20. degraded evidence warning preserved.

## 29. Manual QA
Using synthetic snapshots:

- prepare current-version backup;
- prepare older supported schema backup;
- try wrong passphrase;
- modify one ciphertext byte;
- modify one raw DB in a debug fixture package;
- confirm **no live Household row changes** in every failed case.

## 30. Completion checklist
- [ ] hostile header/package parser is bounded;
- [ ] AEAD authentication completes before candidate acceptance;
- [ ] raw DB hashes/sizes match manifest;
- [ ] raw DBs pass integrity/FK checks;
- [ ] evidence inventory reconciles;
- [ ] older supported schemas migrate only in candidate copy;
- [ ] newer/unsupported schemas fail before maintenance;
- [ ] plaintext staging is cleaned on cancel/failure;
- [ ] live databases remain byte/semantic unchanged.

## 31. Handoff to Phase 157
Phase 157 may accept only a `ValidatedRestoreCandidate`. It must acquire exclusive maintenance, close both live drivers, install both candidate DBs as one recovery unit, verify the newly opened live pair and roll back both files together if any replacement or reopen step fails.
