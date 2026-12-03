# Phase 154 - Evidence Inventory in Snapshot Manifest

**Target release:** `v0.12.0`  
**Expected effort:** 8-12 focused hours  
**Previous:** Phase 153 - Snapshot Manifest and Database Integrity Contract  
**Next:** Phase 155 - Portable Snapshot Encryption Format  
**Risk:** Evidence durability proof  
**Release result:** every snapshot describes and fingerprints the retained evidence universe without reading all BLOB bytes into memory or hiding degraded evidence state.

## 1. Outcome
Add a deterministic evidence-domain inventory to the snapshot manifest.

Database SHA-256 proves the evidence DB file survived. The evidence inventory explains **what durability state was captured** and provides a domain-level reconciliation oracle after restore.

It is not a second copy of evidence metadata.

## 2. Inherited evidence authority
M8 already owns:

```text
EvidencePayload
EvidencePayloadChunk
EvidenceItem
EvidenceLink
```

and payload states including:

```text
STAGING
READY
CORRUPT
```

Phase 154 must consume those contracts exactly. Do not invent a snapshot-specific evidence schema.

## 3. Inventory model
Define a model similar to:

```text
EvidenceSnapshotInventory
  payloadCount
  readyPayloadCount
  stagingPayloadCount
  corruptPayloadCount
  totalCanonicalBytes
  totalChunkCount
  evidenceItemCount
  evidenceLinkCount
  unlinkedItemCount
  inventoryDigestSha256
  health
```

No filenames or subject names are required.

## 4. Health classification
Use explicit health:

```text
HEALTHY
DEGRADED
```

`DEGRADED` includes at minimum:

- known CORRUPT payloads;
- abandoned STAGING payloads that survived maintenance reconciliation;
- missing-target/broken evidence links identified by the certified integrity scanner;
- duplicate-ready invariant breach.

A healthy snapshot must not silently contain known evidence corruption.

## 5. Snapshot behavior for degraded evidence
Do not make backup impossible merely because one attachment is already known corrupt.

B1 rule:

- snapshot creation may preserve a structurally valid but `DEGRADED` evidence database;
- manifest must state DEGRADED and exact counts;
- manual local backup UI warns before final publish;
- later unattended Drive publication may choose a stricter policy in M12;
- restore reproduces the degraded state honestly rather than pretending repair occurred.

This keeps backup available for the rest of the Household while making evidence damage visible.

## 6. STAGING reconciliation before inventory
Because Phase 151 drains authoritative writers, there should be no active evidence import when snapshot inventory runs.

Therefore every remaining STAGING payload is classified by the M8 integrity rules:

```text
recent/recoverable staging
abandoned staging
```

Run the existing reconciliation first. Do not count an active in-progress import that cannot exist under quiescence.

## 7. Inventory digest
Build a deterministic digest over sorted structural payload rows, for example logical records:

```text
payloadId | sha256 | byteSize | status | chunkCount
```

Sort by `payloadId` canonical text representation, serialize with an explicit delimiter/length encoding, and stream into SHA-256.

Do not rely on SQLite row-return order without `ORDER BY`.

## 8. Why digest is useful
The database file hash remains primary byte integrity.

The inventory digest provides a domain-level oracle after:

- supported schema migration during restore;
- Windows staging in M13;
- migration/recovery diagnostics.

A migrated DB will have a different file hash but can still preserve the same canonical evidence payload universe.

## 9. Do not hash payload BLOBs again by default
Each READY payload already owns a canonical SHA-256 from M8.

Inventory generation should use stored, previously verified payload hashes and structural metadata.

Do not reread multi-gigabyte evidence bytes for every routine backup. Full-byte integrity scanning remains an explicit M8 integrity operation and a Phase 160 certification scenario.

## 10. Total canonical bytes
Compute:

```text
totalCanonicalBytes = SUM(byte_size) over canonical READY/CORRUPT payload rows
```

Do not multiply by EvidenceItem references. Deduplicated bytes count once.

Record staging bytes separately only if useful diagnostically; do not call them canonical retained bytes.

## 11. Link/item counts
Inventory includes:

```text
EvidenceItem count
EvidenceLink count
unlinked EvidenceItem count
```

This helps prove that deduplication did not accidentally collapse provenance or links during restore.

## 12. Broken-target handling
Cross-database target validity cannot be proven from evidence DB alone.

During inventory, use the existing evidence integrity service with access to the staged household DB to compute broken-link count structurally.

Never delete a broken link as part of snapshot creation.

## 13. Database-pair consistency
Evidence inventory must be generated from the **staged copies**, not from reopened live databases.

Otherwise transactions/evidence created after acquisition could contaminate manifest metadata for an earlier snapshot point.

This is a hard invariant.

## 14. Read adapters for staged pair
Create dedicated read-only staged repositories/adapters or parameterized database factories that can open the copied DBs without mutating them.

Do not temporarily repoint the production singleton repositories at staging paths.

## 15. Manifest integration
Phase 153's manifest builder receives the complete inventory value and serializes it inside `manifest.json`.

Manifest build fails if inventory calculation itself fails unexpectedly.

Known evidence degradation is data, not a calculation failure.

## 16. Evidence inventory versioning
Include an inventory schema/version integer if the digest composition may evolve independently of the outer snapshot format.

Start at:

```text
inventoryVersion = 1
```

A future reader must know which fields participated in `inventoryDigestSha256`.

## 17. Privacy
The evidence inventory must not contain:

- original filenames;
- MIME-specific private metadata beyond aggregate categories if ever added;
- linked transaction/account IDs;
- source URIs;
- document paths.

It is safe structural recovery metadata.

## 18. Validation after restore
Define the future comparison contract now:

```text
expected inventory from manifest
vs
actual inventory from restored candidate
```

For same-schema restore, every V1 field and digest must match exactly.

For a supported migration that legitimately changes storage representation, canonical payload/item/link counts and payload-universe digest must still reconcile under the documented migration adapter.

## 19. Performance
Inventory SQL must aggregate/count in SQLite where possible.

The digest query streams rows ordered by `payload_id`.

Do not load 100k EvidencePayload rows into one Kotlin list solely to sort/hash them.

## 20. Target files
Create/modify approximately:

```text
shared/.../feature/backup/domain/EvidenceSnapshotInventory.kt
shared/.../feature/backup/application/BuildEvidenceSnapshotInventory.kt
shared/.../feature/backup/application/BuildSnapshotManifest.kt
shared/.../feature/evidence/data/* staged read adapters if required
```

## 21. Explicitly do not modify
Do not:

- recompute every EvidencePayload byte hash during routine snapshot;
- repair/delete evidence;
- embed evidence metadata rows into manifest;
- add encryption;
- add Drive policy.

## 22. Tests
Cover:

1. no evidence;
2. one payload/item/link;
3. one payload shared by many items;
4. unlinked item count;
5. known CORRUPT payload -> DEGRADED;
6. abandoned STAGING -> DEGRADED;
7. broken target link -> DEGRADED;
8. deterministic digest regardless insertion order;
9. payload byte total counts deduplicated payload once;
10. inventory generated from staged pair, not reopened live DB;
11. 100k structural payload rows stream without large heap spike;
12. filenames/private markers absent from serialized manifest.

## 23. Manual QA
Create synthetic evidence with:

- duplicate content attached twice;
- one unlinked item;
- one intentionally marked corrupt payload.

Acquire snapshot and inspect debug-decoded manifest. Verify counts, DEGRADED state and absence of filenames.

## 24. Completion checklist
- [ ] evidence inventory model is versioned;
- [ ] manifest includes deterministic payload-universe digest;
- [ ] deduplicated bytes count once;
- [ ] item/link provenance counts remain independent;
- [ ] known degradation is explicit;
- [ ] routine snapshot does not reread every BLOB;
- [ ] inventory is computed from staged DB pair;
- [ ] large inventory remains bounded-memory.

## 25. Handoff to Phase 155
Phase 155 receives a complete app-private staging directory containing two verified DB files plus a privacy-safe manifest. It must package and encrypt that directory into the portable `.pfhhsnapshot` format using a versioned authenticated container and a backup passphrase distinct from the app PIN.
