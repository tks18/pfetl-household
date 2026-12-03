# Phase 174 - Migration Provenance and Idempotent Entity Map

**Target release:** `v0.15.0`  
**Expected effort:** 8-12 focused hours  
**Previous:** Phase 173 - MMBAK Reader, Fingerprint and Safety Boundary  
**Next:** Phase 175 - MMBAK Accounts, Groups and Currency Migration  
**Risk:** Identity/idempotence foundation  
**Release result:** Household can remember one Money Manager lineage across many backup snapshots, map source identities to canonical PFETL IDs exactly once, and detect source/local divergence without content matching.


## 1. Outcome

Create the durable migration identity model before any source entity is inserted into Household.

A file SHA-256 identifies one snapshot. It does **not** identify the household lineage because every later backup has different bytes.

## 2. Three identity levels

```text
MigrationSourceId
→ one explicit Money Manager lineage/history

MigrationSnapshotId
→ one immutable MMBAK file observation

MigrationEntityMap
→ stable source key → stable canonical PFETL ID
```

The user explicitly creates/selects the lineage during first/subsequent migration. Filename similarity never auto-merges lineages.

## 3. Schema

Add migration metadata to `household.db`, conceptually:

```text
migration_source
  source_id PK
  source_kind = MONEY_MANAGER_MMBAK
  created_at
  label?              -- user-facing, optional; avoid private defaults

migration_snapshot
  snapshot_id PK
  source_id FK
  source_sha256 UNIQUE per source lineage
  byte_size
  sqlite_user_version
  schema_digest
  observed_at
  status

migration_entity_map
  source_id
  entity_kind
  source_key
  canonical_kind
  canonical_id
  first_snapshot_id
  last_snapshot_id
  last_source_semantic_hash
  last_canonical_import_hash
  state
  PRIMARY KEY(source_id, entity_kind, source_key)

migration_run
  run_id
  source_id
  snapshot_id
  state
  started_at
  completed_at?
  pre_migration_snapshot_id?

migration_issue
  run_id
  severity
  code
  entity_kind?
  source_key?
  details_json?        -- bounded + sanitized
```

Names may adapt to SQLDelight conventions; semantics may not collapse into one JSON blob.

## 4. Source keys

Source keys are exact stable IDs:

- row entities: source `uid`;
- transfer aggregate: `txUidTrans`;
- fee aggregate: `txUidFee`;
- table-specific composite only when no stable UID exists and the phase explicitly defines it.

Never use name/date/amount fuzzy matching as an identity key.

## 5. Canonical IDs

On first mapping, create a normal canonical typed UUID through injected `IdGenerator` and persist it in `migration_entity_map`. Re-import reuses that exact ID.

Do not derive canonical UUID by hashing private source values. Do not expose source UID as the canonical domain ID.

## 6. Snapshot observation hashes

Maintain two distinct hashes per mapped entity concept:

```text
rawSourceHash
→ forensic row observation including source fields relevant to change audit

sourceSemanticHash
→ only fields this mapper claims to interpret
```

Volatile sync metadata such as `isSynced`, `syncTime`, source update timestamps may change without a canonical semantic change.

`lastCanonicalImportHash` fingerprints the canonical fields last written by migration. It is used to detect PFETL-local edits before applying a later source metadata update.

## 7. Update/conflict policy

For mutable metadata entities (Accounts, Groups, Categories, settings-like state):

```text
source unchanged
→ no-op

source changed + canonical still equals last imported canonical hash
→ mapper may propose source update

source changed + canonical diverged locally
→ CONFLICT_REVIEW
```

For financial transactions/TransferPairs:

```text
same source key + same financial semantic hash
→ idempotent no-op

same source key + changed financial semantic hash
→ HARD_CONFLICT
```

Do not silently rewrite already migrated financial history.

## 8. Missing-from-later-snapshot policy

A source UID that existed in an earlier snapshot but is absent later is **not** automatically deleted/voided in PFETL. Absence can mean source cleanup, partial export, or unsupported source behavior.

Record `MISSING_FROM_SNAPSHOT` for review. Canonical state remains until an explicit mapped source lifecycle rule proves deletion/archive semantics.

## 9. Lineage association

When adding a later backup to an existing `MigrationSourceId`, validate compatibility:

- supported schema family;
- no source UID maps to a contradictory canonical entity kind;
- meaningful overlap with previously observed stable UIDs when the lineage is non-empty;
- no previously mapped transaction UID has a changed financial semantic fingerprint.

The UI may recommend the existing lineage but user intent + compatibility proof decides. Never auto-merge unrelated MMBAKs solely because both are Money Manager v19.

## 10. Observed longitudinal oracle

Private certification uses the supplied pair:

```text
Accounts        72 → 75  (+3)
Categories     209 → 212 (+3)
Transactions  1183 → 1355 (+172)
```

All 1,183 original transaction UIDs remain and full rows are unchanged. All old Account/Group/Currency/Budget/Photo/Tag UIDs remain. Existing Category changes are limited to source update/sync fields plus order changes; no existing Category name/kind/parent/lifecycle change occurs in the supplied pair.

This becomes the idempotence oracle in Phase 184.

## 11. Repository/service contracts

Conceptually:

```kotlin
interface MigrationProvenanceRepository {
    suspend fun source(id: MigrationSourceId): MigrationSource?
    suspend fun createSource(...): MigrationSourceId
    suspend fun registerSnapshot(...): MigrationSnapshotId
    suspend fun mapping(sourceId, kind, sourceKey): MigrationEntityMapping?
    suspend fun reserveMapping(...): CanonicalEntityId
    suspend fun updateObservation(...)
}
```

Mapping reservation and corresponding canonical insert must participate in the owning `household.db` transaction to avoid a canonical row with no provenance or provenance pointing to nothing.

## 12. Privacy

Source UIDs and file SHA-256 may be persisted as operational provenance but are not emitted to ordinary logs. UI review uses short opaque suffixes only when needed to disambiguate issues.

Do not persist Account names/transaction descriptions inside migration issue JSON when a typed code + source key is sufficient.

## 13. Indexes

At minimum index:

```text
(source_id, entity_kind, source_key) UNIQUE
snapshot.source_sha256
mapping.canonical_id
issue.run_id
```

Query plans for 100k+ mappings must remain bounded.

## 14. Tests

- first observation allocates one canonical ID;
- same snapshot rerun reuses mapping;
- later snapshot same source UID reuses mapping;
- same UID under different source lineage does not collide;
- changed transaction semantic hash hard-conflicts;
- mutable metadata source change + untouched canonical proposes update;
- mutable metadata source change + locally edited canonical conflicts;
- missing later UID does not delete canonical state;
- mapping + canonical insert rollback atomically on SQL failure;
- duplicate snapshot SHA under same lineage is idempotent.

## 15. Non-goals

No entity-specific mapping logic. No fuzzy duplicate matching. No automatic lineage merge. No cross-device sync of source files.

## 16. Completion checklist

- [ ] File fingerprint and lineage identity are separate.
- [ ] Stable source keys map to canonical IDs once.
- [ ] Transaction semantic mutation is a hard conflict.
- [ ] Local PFETL edits cannot be overwritten silently.
- [ ] Missing source rows do not imply deletion.
- [ ] Migration metadata snapshots with Household truth.

## 17. Handoff

Phase 175 may map source Groups/Accounts/Currencies only through this provenance service; it must never create a canonical row without a durable source mapping.
