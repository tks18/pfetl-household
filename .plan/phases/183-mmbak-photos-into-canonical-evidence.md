# Phase 183 - MMBAK Photos into Canonical Evidence

**Target release:** `v0.15.0`  
**Expected effort:** 8-12 focused hours  
**Previous:** Phase 182 - MMBAK Budgets, Tags and Remaining Used State Migration  
**Next:** Phase 184 - Longitudinal MMBAK Idempotence and Change Detection  
**Risk:** External-byte provenance recovery  
**Release result:** Money Manager PHOTO metadata is preserved and, when the original bytes can be supplied and verified, converted into canonical retained Evidence without pretending the MMBAK contains those bytes.


## 1. Outcome

Migrate the PHOTO relationship honestly.

The supplied later backup has 2 PHOTO rows containing:

```text
PHOTO.uid
PHOTO.txUid
FILE_SIZE
FILE_PATH
FILE_NAME
ORG_FILE_NAME
ORG_FILE_PATH
```

The table does **not** contain the actual image bytes.

## 2. Hard invariant

```text
PHOTO metadata row
≠
retained EvidencePayload
```

Never create an `EvidencePayload` with empty/fabricated bytes merely so migration can claim photo parity.

## 3. Photo provenance record

Persist migration observation for every PHOTO row even when bytes are unavailable:

```text
source PHOTO uid
source txUid
source file size
source filename/path metadata (privacy protected)
source original metadata
resolution state
```

The raw path is sensitive and stays in migration provenance, not normal logs.

## 4. Transaction link

Resolve `PHOTO.txUid` through Phase-174 transaction mapping. If source transaction is missing/unmigrated, photo becomes `PHOTO_TARGET_UNRESOLVED` and cannot create canonical EvidenceLink.

## 5. Optional byte-recovery input

Migration UX may allow the user to select a Money Manager Pictures/document tree or individual files through SAF.

Candidate file matching may use:

1. exact source filename when available;
2. exact byte size;
3. source metadata checksum only as a **candidate hint** when its algorithm/meaning is known;
4. final PFETL SHA-256 after reading bytes.

Do not trust external path as storage. Do not trust filename alone as proof.

## 6. Ambiguous matches

If multiple accessible files satisfy filename/size hints, require user review or stronger verification. Never choose first filesystem result.

If no bytes are found, preserve unresolved photo provenance and continue migration with a visible `Evidence bytes unavailable` issue. Financial migration remains valid.

## 7. Canonical Evidence import

For a verified candidate file:

```text
source file stream
→ Phase-119 streaming SHA-256/chunk retention
→ READY EvidencePayload
→ EvidenceItem with migration provenance
→ EvidenceLink(TransactionId)
```

No external path remains required after successful retention.

## 8. Dedupe

If both PHOTO rows or future source rows point to identical bytes:

```text
one EvidencePayload
multiple EvidenceItems/Links as required by provenance
```

Use M8 content dedupe; do not disable it for migration.

## 9. Source filename and MIME

Preserve source filename as EvidenceItem metadata after bounded normalization. MIME is detected/provided conservatively; unsupported preview format is still valid Evidence.

Do not infer JPEG merely from `.jpg` without checking the bytes enough for safe preview classification.

## 10. Idempotence

Source key = PHOTO.uid.

Rerunning with unresolved bytes keeps the same migration observation and does not create duplicate placeholders.

Rerunning after bytes become available upgrades the source photo resolution state and creates/links canonical Evidence exactly once.

Rerunning after successful retention is a no-op if payload/link hashes/IDs still match.

## 11. Cross-database failure model

Use Phase-121 recoverable evidence-link protocol. Do not fake one transaction across Household + Evidence DB.

If payload retention succeeds but link creation fails:

```text
retained unlinked EvidenceItem
→ detectable/relinkable
```

Migration run records the issue.

## 12. Source path independence proof

For every successfully migrated photo:

```text
retain bytes
→ revoke/remove original source access
→ reconstruct Evidence
→ SHA-256 matches imported bytes
```

This is the M8 durability standard applied to migration.

## 13. Tests

- PHOTO metadata without bytes does not create fake Payload;
- target transaction mapping required;
- exact filename+size candidate still goes through SHA-256;
- ambiguous candidates require review;
- verified file retained chunked/streaming;
- duplicate bytes dedupe payload;
- link failure leaves recoverable unlinked Item;
- rerun after successful import is idempotent;
- source deletion after retention does not break Evidence.

## 14. Completion checklist

- [ ] MMBAK path is provenance only.
- [ ] Missing photo bytes are represented honestly.
- [ ] Verified bytes enter canonical M8 Evidence pipeline.
- [ ] Transaction link uses mapped canonical ID.
- [ ] Dedupe and cross-DB recovery remain intact.
- [ ] No successful Evidence depends on original path.

## 15. Handoff

Phase 184 can now compare whole longitudinal snapshots across every migrated entity kind, including photos whose metadata is unchanged and transactions added later.
