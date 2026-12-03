# Phase 118 - Evidence Database Schema and Provenance Model

**Target release:** `v0.9.0`  
**Expected effort:** 5-7 focused hours  
**Previous:** Phase 117 - Account Workspace Completion Gate  
**Next:** Phase 119 - Streaming SHA-256 and Chunked BLOB Retention  
**Risk:** High persistence foundation  
**Runtime behavior change:** Evidence repository contracts become available; no user-facing import yet  
**Schema/persistence change:** Yes, `household_evidence.db`

## 1. Outcome

Turn the probe-only evidence database from Phase 015 into the first production evidence schema and freeze the identity/provenance boundary used by all later evidence, backup and migration work.

At the end of this phase the repository has durable SQLDelight schema and typed shared contracts for:

```text
EvidencePayload
EvidencePayloadChunk
EvidenceItem
EvidenceLink
```

but no production byte-ingest implementation yet.

The schema must support later streaming without requiring a full file in memory, deduplication without collapsing distinct attachments, and generic linking without pretending SQLite can enforce foreign keys across the two physical databases.

## 2. Inherited authority

Do not reopen these decisions:

- `household.db` owns financial/domain truth;
- `household_evidence.db` owns retained bytes and evidence provenance only;
- the two databases are separate SQLite files and later form one backup/recovery unit;
- business identities are UUID-backed value classes generated through `IdGenerator`;
- SQLDelight owns SQL and migrations;
- Android is authoritative writer; Windows remains read-only later;
- no evidence attachment may depend solely on an external path;
- cross-database atomicity does not exist and must never be claimed.

## 3. Source archaeology that motivates the model

The supplied Money Manager backup contains `PHOTO` rows with:

```text
uid
transaction uid
file size
current device path
current filename
original filename metadata
original library/path metadata
sync metadata
```

The backup does **not** contain the image bytes in the `PHOTO` table. The two inspected rows point to device/library locations outside the SQLite file.

Therefore Money Manager path fields are migration provenance only. They are not a storage architecture to reproduce.

## 4. Canonical identities

Add or confirm the following value classes in `shared`:

```kotlin
@JvmInline value class EvidencePayloadId(val value: UuidString)
@JvmInline value class EvidenceItemId(val value: UuidString)
@JvmInline value class EvidenceLinkId(val value: UuidString)
```

They follow the same validation/serialization conventions as existing canonical IDs.

Database rowids or chunk indexes are never business identities.

## 5. Payload versus item versus link

These concepts are deliberately separate.

### `EvidencePayload`

The canonical retained byte content.

Two imported files with byte-for-byte identical content may share one payload.

### `EvidenceItem`

One user/import occurrence of evidence and its immutable source provenance.

Two receipts with identical bytes but imported independently remain two Items if they represent two attachment occurrences.

### `EvidenceLink`

Association between an Item and a Household entity.

This separation gives:

```text
bytes                       -> EvidencePayload
where/how user imported it  -> EvidenceItem
what it belongs to          -> EvidenceLink
```

Do not collapse those concepts into one attachment table.

## 6. `evidence_payload` schema

Create the next monotonic evidence-database migration required by the actual Phase-015 schema version.

Target columns:

```text
evidence_payload
  payload_id TEXT PRIMARY KEY
  state TEXT NOT NULL
  sha256_hex TEXT NULL
  byte_size INTEGER NULL
  chunk_count INTEGER NOT NULL DEFAULT 0
  detected_media_type TEXT NULL
  created_at_epoch_ms INTEGER NOT NULL
  finalized_at_epoch_ms INTEGER NULL
  verified_at_epoch_ms INTEGER NULL
```

Initial state vocabulary:

```text
STAGING
READY
CORRUPT
```

`STAGING` may have unknown hash/size while streaming.

`READY` requires finalized hash, non-negative byte size and complete chunk inventory.

`CORRUPT` is a durable diagnostic state introduced only when verification proves canonical retained bytes cannot reproduce the finalized identity.

## 7. Content-address uniqueness

For `READY` payloads, enforce uniqueness of:

```text
sha256_hex + byte_size
```

using an index/constraint shape supported by the actual SQLDelight/SQLite target.

Do not make a `STAGING` payload compete on unknown hashes.

Hash representation is lowercase 64-character hexadecimal SHA-256.

The application validates digest shape before persistence.

## 8. `evidence_payload_chunk` schema

Create:

```text
evidence_payload_chunk
  payload_id TEXT NOT NULL
  chunk_index INTEGER NOT NULL
  byte_count INTEGER NOT NULL
  bytes BLOB NOT NULL
  PRIMARY KEY(payload_id, chunk_index)
  FOREIGN KEY(payload_id) REFERENCES evidence_payload(payload_id) ON DELETE CASCADE
```

Constraints:

- `chunk_index >= 0`;
- `byte_count >= 0`;
- database adapter verifies `byte_count == bytes.size` when mapping/writing;
- chunk order is solely `chunk_index ASC`;
- no row-level generated identity.

Phase 119 owns exact streaming/chunk-size policy.

## 9. `evidence_item` schema

Create:

```text
evidence_item
  evidence_item_id TEXT PRIMARY KEY
  payload_id TEXT NOT NULL
  original_filename TEXT NOT NULL
  declared_media_type TEXT NULL
  source_kind TEXT NOT NULL
  source_display_name TEXT NULL
  source_uri_provenance TEXT NULL
  source_size_hint INTEGER NULL
  source_modified_at_epoch_ms INTEGER NULL
  imported_at_epoch_ms INTEGER NOT NULL
  created_at_epoch_ms INTEGER NOT NULL
  FOREIGN KEY(payload_id) REFERENCES evidence_payload(payload_id) ON DELETE RESTRICT
```

An Item may only reference a `READY` payload through repository/application policy. SQLite cannot express that state predicate as a normal FK.

## 10. Provenance policy

Initial source kinds:

```text
ANDROID_DOCUMENT_PICKER
MIGRATION
INTERNAL_RECONSTRUCTION_TEST
```

`MIGRATION` exists because M14 will import Money Manager photos.

Do not add camera capture before a phase owns camera UX.

Source provenance fields are descriptive evidence only. They are never used to reopen the original file after canonical import.

A `content://` URI or source path may disappear immediately after import without breaking the retained Item.

## 11. Filename rules

`original_filename`:

- is the best user-visible name supplied by the source/provider;
- is normalized for display/storage safety without pretending it is a filesystem path;
- may contain Unicode;
- may not contain embedded NUL;
- is length-bounded by application validation;
- is not used as identity.

If provider returns no useful name, generate a neutral deterministic display fallback from media hint + import timestamp, not from private transaction text.

## 12. Media-type rules

Keep two concepts separate:

```text
declared_media_type
  -> provider/source claim

detected_media_type
  -> optional content-level hint produced by bounded sniffing
```

Neither changes the canonical hash.

Do not rename bytes or transcode evidence to make the MIME type convenient.

## 13. `evidence_link` schema

Create:

```text
evidence_link
  link_id TEXT PRIMARY KEY
  evidence_item_id TEXT NOT NULL
  entity_type TEXT NOT NULL
  entity_id TEXT NOT NULL
  role TEXT NOT NULL
  created_at_epoch_ms INTEGER NOT NULL
  FOREIGN KEY(evidence_item_id) REFERENCES evidence_item(evidence_item_id) ON DELETE CASCADE
```

Add uniqueness on:

```text
(evidence_item_id, entity_type, entity_id, role)
```

so retrying the same logical link is idempotent.

There is intentionally no SQLite foreign key from `entity_id` to `household.db`.

## 14. Typed subject references

Shared/application code must not pass arbitrary entity type strings.

Introduce a bounded type such as:

```kotlin
sealed interface EvidenceSubjectRef {
    data class Transaction(val id: TransactionId) : EvidenceSubjectRef
    data class Transfer(val id: TransferPairId) : EvidenceSubjectRef
    data class Account(val id: AccountId) : EvidenceSubjectRef
}
```

These are the M8 subjects justified by existing product surfaces.

Future entity types require a plan/schema-adapter amendment; they are not smuggled in through free-form strings.

## 15. Link roles

Initial typed role:

```text
ATTACHMENT
```

Do not invent invoice/receipt/statement semantics merely from filename or MIME type.

M14 migration may attach migrated Money Manager photos with the same role while preserving source provenance separately.

## 16. Repository contracts

Add interfaces sufficient for later phases, for example:

```kotlin
interface EvidencePayloadRepository
interface EvidenceItemRepository
interface EvidenceLinkRepository
```

Keep methods domain-shaped rather than exposing generated SQLDelight rows.

Required query capabilities at this phase:

- payload by ID;
- READY payload by hash + size;
- Item by ID;
- Items linked to subject;
- links for Item;
- metadata paging ordered deterministically by import time + Item ID;
- counts needed by integrity work.

Byte streaming implementation belongs to Phase 119/120.

## 17. Deterministic ordering

Global Item browse order:

```text
imported_at_epoch_ms DESC
evidence_item_id DESC
```

Subject-linked order uses the same deterministic tie-breaker unless a later UX phase defines another explicit ordering.

## 18. Lifecycle and deletion boundary

M8 does not hard-delete linked evidence during normal browsing.

Deletion semantics are deferred to Phase 125 where orphan/integrity policy is visible.

`ON DELETE CASCADE` from Item to Link is allowed only because Item deletion itself is guarded by application policy.

`ON DELETE RESTRICT` from Item to Payload prevents accidental destruction of shared content.

## 19. Create/modify

Expected blast radius, adjusted to actual repository naming:

```text
shared/.../foundation/id/
shared/.../feature/evidence/domain/
shared/.../feature/evidence/application/
shared/.../feature/evidence/data/
shared/src/commonMain/sqldelight/evidence/
shared/src/commonMain/sqldelight/evidence/migrations/
shared/src/commonTest/.../evidence/
```

Modify composition only enough to construct evidence repositories. No Android screen yet.

## 20. Explicitly do not modify

Do not change:

- transaction schema;
- transfer schema;
- Account balance logic;
- card/budget/automation methodology;
- `household.db` merely to store attachment IDs;
- snapshot implementation;
- Windows UI;
- Money Manager migration implementation.

## 21. Migration tests

Prove:

1. fresh evidence database creates exact target schema;
2. Phase-015/probe schema migrates through the next monotonic migration;
3. FKs are enabled;
4. duplicate Item/link business IDs fail;
5. duplicate logical link fails/idempotently maps through repository behavior;
6. Item cannot reference absent Payload;
7. Payload cannot be deleted while Item references it;
8. Item deletion cascades only its own links;
9. two Items may reference one Payload;
10. hash/size uniqueness applies only to finalized READY payloads as intended.

## 22. Domain tests

Add pure tests for:

- ID parsing/validation;
- subject serialization round trip;
- role serialization;
- filename validation;
- source-kind adapters;
- hash format validation;
- negative sizes rejected;
- unknown database enum/value fails visibly rather than defaulting.

## 23. Manual DB proof

After tests, create a disposable database and inspect:

- table/index inventory;
- FK definitions;
- migration version;
- query plan for Item browse and subject-linked browse;
- no evidence tables accidentally created in `household.db`.

Record the result in phase handoff notes.

## 24. STOP conditions

Stop and amend this phase if:

- the current Phase-015 evidence database is not compatible with monotonic migration;
- SQLDelight target cannot represent the chosen partial uniqueness safely;
- a current repository boundary would force evidence SQL rows into domain/UI;
- subject linking requires a household write that is not represented here;
- implementation evidence shows source bytes must be transformed to remain readable.

Do not silently redesign around a tool limitation.

## 25. Completion checklist

- [ ] evidence migration is monotonic and verified
- [ ] four canonical tables exist with required indexes/FKs
- [ ] payload/item/link identities are typed
- [ ] payload and Item semantics are demonstrably separate
- [ ] path/URI fields are provenance only
- [ ] generic DB link has typed application boundary
- [ ] two Items can share one Payload
- [ ] no `household.db` attachment pointer was introduced
- [ ] generated SQLDelight rows do not escape adapters
- [ ] fresh + migrated DB tests pass
- [ ] repository is green and commit-ready

## 26. Handoff to Phase 119

Phase 119 inherits a real production evidence schema but **no valid production ingest path yet**.

It must implement streaming hash/chunk retention and finalize `STAGING -> READY` without violating the identity/provenance model established here.
