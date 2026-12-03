# Phase 153 - Snapshot Manifest and Database Integrity Contract

**Target release:** `v0.12.0`  
**Expected effort:** 8-12 focused hours  
**Previous:** Phase 152 - Safe Two-Database Snapshot Creation  
**Next:** Phase 154 - Evidence Inventory in Snapshot Manifest  
**Risk:** Recovery metadata and compatibility authority  
**Release result:** every staged database pair can be described and independently verified by one versioned canonical snapshot manifest.

## 1. Outcome
Create the canonical manifest and database verification contract for M11.

The manifest is recovery metadata, not a dump of Household content. It must contain enough information to prove the two staged DB files are exactly the pair that was captured and to decide whether a future app can attempt restore.

## 2. Manifest location
The final manifest lives **inside the encrypted portable payload**.

A small container header needed for decryption is defined in Phase 155. Do not leak the full manifest outside encryption.

## 3. Canonical manifest model
Define a versioned model similar to:

```kotlin
SnapshotManifest(
    snapshotId: SnapshotId,
    snapshotFormatVersion: Int,
    createdAt: Instant,
    appVersion: String,
    householdSchemaVersion: Long,
    evidenceSchemaVersion: Long,
    databases: List<SnapshotDatabaseEntry>,
    compatibility: SnapshotCompatibility,
    evidence: EvidenceSnapshotInventory,
)
```

Phase 154 fills the evidence field. Phase 153 owns the rest.

## 4. Database entry
Each database entry contains only structural metadata:

```text
logicalName
fileName
byteSize
sha256
schemaVersion
sqliteApplicationId if used
sqliteUserVersion
integrityStatus
foreignKeyViolationCount
```

No transaction/account/category counts are required for restore correctness in this phase.

## 5. Logical names are closed
Use a closed enum/token:

```text
HOUSEHOLD
EVIDENCE
```

A valid B1 snapshot contains exactly one of each.

No arbitrary extra DB file may be silently ignored during restore.

## 6. SHA-256 contract
Hash the exact staged database bytes with streaming SHA-256.

The manifest hash is over bytes **after** safe staged acquisition and before encryption/package transformation.

Restore later compares exact file bytes to the manifest value before opening a candidate for migration/replacement.

## 7. SQLite verification
Run against each staged copy, not the live DB:

```sql
PRAGMA quick_check;
PRAGMA integrity_check;
PRAGMA foreign_key_check;
PRAGMA user_version;
```

`integrity_check` must return exactly `ok` for a database to be structurally healthy.

`foreign_key_check` must return zero rows unless a known schema-specific exception is explicitly documented in the phase plan. B1 expects zero.

## 8. Read-only validation opening
Open staged validation connections read-only where platform support allows.

Validation must not create WAL state or migrate the staged original.

The captured files are immutable snapshot evidence at this point.

## 9. Schema versions
The manifest records the schema versions that actually exist in the staged DBs.

Do not infer them from the current app version.

Phase 156 uses these values to decide whether restore can:

```text
restore directly
restore after supported migration
reject as too old/too new/unknown
```

## 10. Snapshot format version
Start B1 at one explicit integer format version:

```text
snapshotFormatVersion = 1
```

This version covers the logical plaintext package and manifest contract. Encryption-container version is separately encoded in Phase 155 but initially aligned to version 1.

Never infer format from filename extension alone.

## 11. Compatibility model
Define fields such as:

```text
minimumReaderFormatVersion
minimumSupportedHouseholdSchema
minimumSupportedEvidenceSchema
```

The current writer should declare what future restore logic needs, but restore remains the authority for whether a specific candidate is supported.

Do not put semantic version range strings into business logic.

## 12. Manifest serialization
Use one deterministic UTF-8 JSON serialization adapter owned by `shared/infrastructure/serialization` or backup infrastructure.

Requirements:

- explicit field names;
- no polymorphic class-name leakage;
- stable enum tokens;
- ISO-8601 UTC timestamps;
- lowercase hex SHA-256 or one documented encoding;
- unknown-field tolerance for forward-compatible readers only where safe;
- required fields fail closed.

Canonical byte-for-byte JSON ordering is useful for test reproducibility but is not a cryptographic identity requirement because the full encrypted payload is authenticated later.

## 13. Manifest privacy
Do not include:

- account names;
- transaction descriptions/payees;
- category labels;
- Daily Notes;
- evidence filenames;
- source URIs;
- PIN/security records.

Manifest metadata is structural only.

## 14. Snapshot validation report
Produce a typed report:

```text
VALID
INVALID_DATABASE_HASH_INPUT
SQLITE_INTEGRITY_FAILED
FOREIGN_KEY_VIOLATION
UNSUPPORTED_SCHEMA_METADATA
MANIFEST_BUILD_FAILED
```

Do not collapse every failure into `Backup failed` internally.

## 15. Atomic manifest construction
The manifest is built only if both database verification passes.

A failed evidence DB must prevent generation of a `VALID` manifest even when `household.db` is healthy.

The two files remain one recovery unit.

## 16. Internal staging layout after Phase 153
The staging directory becomes:

```text
<snapshot-id>/
    household.db
    household_evidence.db
    manifest.json
```

`manifest.json` is still app-private plaintext staging and must be deleted after successful encrypted finalization or failure cleanup.

## 17. Staging manifest self-check
After writing manifest.json:

1. close writer;
2. reopen file;
3. parse through the same production manifest reader;
4. compare typed object to expected;
5. only then hand off.

This catches serialization drift before encryption hides the artifact.

## 18. Snapshot builder boundary
Create a use case similar to:

```text
VerifySnapshotDatabasePair
BuildSnapshotManifest
```

Do not merge acquisition, validation, package writing and encryption into one 700-line service.

## 19. Database hashing performance
Hash files streaming in bounded buffers.

Hashing happens after live drivers have reopened, so it must not extend write downtime.

## 20. Corruption handling
If staged DB corruption is detected:

- mark snapshot attempt failed;
- delete or quarantine the invalid staging directory;
- keep live DBs untouched;
- surface diagnostics that identify HOUSEHOLD vs EVIDENCE without leaking private rows.

Do not auto-repair staged copies and pretend the backup represents exact live state.

## 21. Target files
Create approximately:

```text
shared/.../feature/backup/domain/SnapshotManifest.kt
shared/.../feature/backup/domain/SnapshotDatabaseEntry.kt
shared/.../feature/backup/domain/SnapshotCompatibility.kt
shared/.../feature/backup/application/VerifySnapshotDatabasePair.kt
shared/.../feature/backup/application/BuildSnapshotManifest.kt
shared/.../feature/backup/data/SnapshotManifestJsonAdapter.kt
```

Tests use real SQLite files plus byte-level fixtures.

## 22. Explicitly do not modify
Do not yet:

- add evidence inventory internals beyond placeholder contract;
- create encrypted container header;
- publish local backups;
- add restore migrations;
- upload to Drive.

## 23. Automated tests
Test:

1. valid pair produces manifest;
2. one missing DB rejects;
3. duplicated logical DB entry rejects;
4. modified byte after acquisition changes SHA-256;
5. truncated household DB fails integrity;
6. corrupted evidence DB fails integrity;
7. FK violation fixture fails;
8. schema version read comes from staged DB;
9. manifest JSON round-trip;
10. missing required manifest field fails;
11. unknown future optional field is handled according to policy;
12. private fixture markers never appear in manifest;
13. hashing a large synthetic DB remains bounded-memory.

## 24. Manual QA
In debug tooling:

- acquire a snapshot stage;
- inspect the manifest and confirm only structural metadata exists;
- flip one byte in a staged DB;
- rerun verification and observe failure;
- restore the original staged file and verify manifest hash equality.

## 25. Completion checklist
- [ ] exact two-database manifest contract exists;
- [ ] exact DB sizes and SHA-256 are captured;
- [ ] staged DB integrity/FK checks are mandatory;
- [ ] manifest records actual schema versions;
- [ ] manifest is structurally private;
- [ ] serialization round-trip uses production reader;
- [ ] invalid staged pair cannot become valid snapshot input;
- [ ] large-file hashing is bounded-memory.

## 26. Handoff to Phase 154
Phase 154 must enrich the manifest with a deterministic inventory of retained evidence so backup health can distinguish exact database integrity from evidence-domain health and later restore can prove that the evidence payload universe survived the snapshot intact.
