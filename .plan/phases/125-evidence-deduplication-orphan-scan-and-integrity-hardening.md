# Phase 125 - Evidence Deduplication, Orphan Scan and Integrity Hardening

**Target release:** `v0.9.0`  
**Expected effort:** 6-8 focused hours  
**Previous:** Phase 124 - Evidence Preview and Save-Original  
**Next:** Phase 126 - Evidence Experience, Accessibility and Performance Gate  
**Risk:** Critical durability/repair boundary  
**Runtime behavior change:** Evidence maintenance and integrity diagnostics become production-capable  
**Schema/persistence change:** Operational/index refinements allowed; no new competing evidence model

## 1. Outcome

Make the evidence store self-auditing and safely recoverable from expected partial states without deleting ambiguous user evidence.

Phase 125 owns:

```text
payload dedupe audit
STAGING cleanup
orphan Item detection
orphan Payload detection
broken subject-link detection
chunk/hash integrity scan
safe repair/cleanup actions
```

## 2. Integrity categories

The scanner must classify, not merely return `healthy=false`.

Initial categories:

```text
HEALTHY
STAGING_ACTIVE_OR_RECENT
STAGING_ABANDONED
READY_PAYLOAD_UNREFERENCED
ITEM_UNLINKED
LINK_TARGET_MISSING
PAYLOAD_CORRUPT
DUPLICATE_READY_PAYLOAD_INVARIANT_BREACH
METADATA_INCONSISTENT
```

Transient DB/read failures are scan failures, not evidence corruption categories.

## 3. Scan layers

Run in increasing cost tiers.

### Tier 1 - metadata/relational scan

No BLOB reads:

- payload states;
- chunk counts/sums;
- Item -> Payload references;
- Item link counts;
- READY payload reference counts;
- duplicate finalized hash+size keys;
- obvious chunk-index inventory gaps if queryable cheaply;
- broken subject references via bounded Household lookup.

### Tier 2 - full byte verification

Streams READY payload bytes and verifies SHA-256/size using Phase 120.

Never run full byte verification merely to open Evidence list.

## 4. STAGING abandonment policy

A STAGING payload is abandoned only when:

- no active in-process import owns it; and
- created/last-write time exceeds a conservative internal grace period; and
- no EvidenceItem references it, which should already be impossible by policy.

Do not classify a long 500MB import as abandoned solely because it has existed for minutes.

Active-import registry/token is process-local; age is fallback after restart.

## 5. Safe STAGING cleanup

Abandoned STAGING payload may be deleted with its chunks because it was never canonical READY evidence.

Deletion is one evidence-DB transaction using FK cascade.

Record cleanup result and bytes reclaimed.

No user confirmation required for provably abandoned, unreferenced STAGING content once policy conditions pass.

## 6. Unreferenced READY payload

A READY Payload with zero Items contains canonical bytes that no user-visible Item references.

This can result from crash after Phase-119 finalization before Item creation.

Policy:

- classify as orphan;
- safe automatic cleanup only when no Item reference exists and the payload is older than the same conservative recovery window;
- if recent, leave available for attach retry/recovery;
- never delete if any Item references it.

## 7. Unlinked Item

An Item with zero links is potentially valuable user evidence.

It must **not** be auto-deleted.

Expose actions:

```text
Relink
Keep unlinked
Delete retained Item
```

`Keep unlinked` may mark/record user acknowledgement if the schema already has or can justify minimal status metadata; otherwise simply leave it visible without inventing hidden state.

## 8. Delete Item semantics

Explicit user delete of an unlinked Item:

1. verify Item has zero links at commit time;
2. delete Item;
3. check Payload reference count;
4. if Payload now has zero Items, delete Payload + chunks in same/bounded follow-up evidence transaction;
5. if Payload shared, retain it.

Never delete a linked Item through the unlinked-cleanup path.

## 9. Broken subject link

`EvidenceLink` whose Household subject cannot be resolved is suspicious because normal domain entities are not destructively deleted.

Policy:

- classify `LINK_TARGET_MISSING`;
- do not silently delete link or Item;
- surface canonical entity type/ID;
- allow retry/rescan;
- defer destructive repair to explicit user/admin action unless future migration phase provides authoritative mapping.

This may indicate DB mismatch, unsupported manual manipulation or incomplete restore and deserves visibility.

## 10. Corrupt Payload

If Phase-120 full verification proves `PAYLOAD_CORRUPT`:

- persist/retain CORRUPT state;
- list all Items/links affected;
- preview/export remain blocked;
- do not auto-delete bytes;
- show re-import/recovery guidance where source may still exist;
- snapshot gate later must report corruption rather than silently backing it up as healthy.

M8 does not implement remote recovery.

## 11. Dedupe audit

Database uniqueness should make two READY payloads with identical `(sha256, size)` impossible.

Integrity scanner still checks the invariant because migrations/manual damage can violate assumptions.

If breach detected:

- report both Payload IDs and reference counts;
- do not auto-merge unless byte verification proves equality and repair path can retarget Items safely;
- M8 may provide a tested deterministic merge repair only if implementation remains bounded and transactionally safe inside evidence DB;
- otherwise stop at diagnostic classification.

Do not weaken uniqueness to make repair easier.

## 12. Full integrity scan

Expose an application use case:

```text
scanEvidenceIntegrity(mode = MetadataOnly | FullBytes)
```

Result includes:

```text
payload count
item count
link count
canonical bytes
shared/deduped payload stats
issue counts by class
bytes reclaimable from safe orphans
verified bytes/payloads
scan duration
```

No financial balances are involved.

## 13. User-facing maintenance entry

Add `Evidence integrity` under Evidence secondary menu or System/Health surface according to current navigation architecture.

Normal user sees concise:

```text
Healthy
or
3 items need attention
```

Advanced detail lists classified issues and safe actions.

Do not expose raw SQL/database terminology by default.

## 14. Relink flow

For an unlinked Item:

- choose supported subject type;
- pick canonical Transaction/Transfer/Account through existing selectors/search;
- invoke Phase-121 idempotent link service;
- never re-import bytes.

This is the primary recovery path for `RetainedButUnlinked`.

## 15. Manual verification action

Metadata detail may expose:

```text
Verify evidence
```

which runs Phase-120 full verification for that payload and refreshes `verified_at`/health.

If multiple Items share the payload, one verification updates shared health for all.

## 16. Automatic scan timing

Do not run a full hash scan on every app start.

Reasonable M8 behavior:

- cheap metadata scan on explicit Evidence integrity screen and/or bounded startup housekeeping;
- abandoned STAGING cleanup on startup/background housekeeping;
- full byte scan on explicit user action, milestone tests and later snapshot validation.

M11 may integrate deeper snapshot-time verification.

## 17. Concurrency

Integrity cleanup must coordinate with active imports.

Never delete a Payload owned by an active retention operation.

Use evidence write gate / active import registry with deterministic ordering.

A scan may observe new Items during execution; results should be snapshot-consistent where practical or explicitly report scan bounds. Do not hold a giant DB lock while hashing gigabytes.

## 18. Pagination and bounded memory

Full scan iterates payloads in deterministic pages/batches.

Do not load every Item, link or payload into one collection for a large evidence library.

Byte verification remains chunk-streamed.

## 19. Tests: orphan classification

Construct each state deliberately:

- recent STAGING;
- abandoned STAGING;
- READY payload/no Item;
- shared READY payload/two Items;
- Item/no Link;
- Item with good Link;
- Link missing target;
- CORRUPT payload;
- duplicate-ready invariant breach if DB can be manually corrupted in test.

Assert exact classification.

## 20. Tests: cleanup safety

Prove:

- active STAGING never deleted;
- abandoned STAGING deleted;
- recent unreferenced READY retained;
- old unreferenced READY can be reclaimed;
- unlinked Item never auto-deleted;
- linked Item cannot use unlinked-delete path;
- shared Payload survives deletion of one Item;
- final unlinked Item deletion reclaims Payload/chunks;
- broken link not silently removed.

## 21. Tests: full verification

On mixed corpus with shared payloads, corrupt one byte in one payload.

Full scan must:

- flag that Payload once;
- identify all affected Items/links;
- leave unrelated evidence healthy;
- avoid double-hashing identical shared payload merely because multiple Items reference it.

## 22. Performance corpus

Create generated metadata corpus with at least:

```text
10k EvidenceItems
5k Payloads
20k Links
significant duplicate-content sharing
```

Metadata-only scan must avoid chunk-BLOB reads.

Full-byte performance is measured separately with generated large payloads and documented for Phase 126.

## 23. Observability/privacy

Integrity logs include IDs/counts/failure classes/bytes, not document contents.

Broken-link diagnostics may include entity type/ID but no private transaction description unless user-facing screen resolves it intentionally.

## 24. Create/modify

Expected areas:

```text
shared/.../feature/evidence/application/integrity/
shared/.../feature/evidence/application/repair/
shared/.../feature/evidence/data/
androidApp/.../evidence/integrity/
startup/background housekeeping hook if justified
common tests + Android UI tests
```

## 25. Explicitly do not modify

Do not add:

- cloud recovery;
- snapshot restore;
- automatic deletion of ambiguous user evidence;
- OCR/content repair;
- hash algorithm migration;
- cross-database hard deletes;
- Money Manager photo migration.

## 26. Completion checklist

- [ ] integrity issue taxonomy is typed
- [ ] metadata and full-byte scan modes are separate
- [ ] STAGING cleanup cannot race active import
- [ ] unlinked Items are never auto-deleted
- [ ] broken subject links remain visible
- [ ] shared Payload deletion/reference behavior is correct
- [ ] CORRUPT payload blocks normal preview/export
- [ ] relink reuses existing Item/bytes
- [ ] 10k/5k/20k metadata corpus remains bounded
- [ ] full scan avoids duplicate hashing of shared payload
- [ ] cleanup safety tests pass
- [ ] repository is green and commit-ready

## 27. Handoff to Phase 126

Phase 126 must certify the entire M8 chain under real failure, accessibility and large-evidence conditions before `v0.9.0` can be released.
