# Phase 126 - Evidence Experience, Accessibility and Performance Gate

**Target release:** `v0.9.0`  
**Expected effort:** 7-10 focused hours  
**Previous:** Phase 125 - Evidence Deduplication, Orphan Scan and Integrity Hardening  
**Next:** Phase 127 - Typed Household and Device Settings Architecture  
**Risk:** Critical milestone gate  
**Runtime behavior change:** M8 is certified for `v0.9.0`  
**Schema/persistence change:** Defect fixes only; no new evidence architecture

## 1. Outcome

Certify **M8 - Retained Financial Evidence** as a durable, recoverable and usable subsystem before Settings/Operations, Security, Snapshot and migration milestones build on it.

This gate may repair defects. It may not waive byte-integrity, recoverability or accessibility failures and may not replace the frozen storage/link architecture with a shortcut.

## 2. Scope under certification

```text
118 Evidence Database Schema and Provenance Model
119 Streaming SHA-256 and Chunked BLOB Retention
120 Evidence Reconstruction and Verification Service
121 Recoverable Cross-Database Evidence Link Protocol
122 Android Evidence Picker and Import Experience
123 Evidence Browse and Metadata Experience
124 Evidence Preview and Save-Original
125 Evidence Deduplication, Orphan Scan and Integrity Hardening
```

## 3. Core M8 invariant

```text
source document
   ↓ stream only
incremental SHA-256
   ↓
READY content-addressed Payload
   ↓
EvidenceItem provenance
   ↓
recoverable EvidenceLink
   ↓
subject browse / preview / Save Original
```

and independently:

```text
source path/URI may disappear
canonical retained evidence must still reproduce exact bytes
```

## 4. Certification corpus

Generate deterministic test evidence rather than checking private documents into Git.

Corpus includes at least:

- 10k EvidenceItems;
- 5k canonical Payloads;
- 20k Links;
- duplicate payload sharing across many Items;
- Transaction, TransferPair and Account subjects;
- unlinked Items;
- active/recent and abandoned STAGING payloads;
- shared Payload with multiple Items/links;
- intentionally corrupt payload;
- broken subject link created through test-only DB manipulation;
- Unicode/very long filenames;
- known/unknown MIME types;
- image, PDF, UTF-8 text, invalid text and opaque binary;
- generated 1 byte, boundary-size, 10MB, 100MB and at least one larger stress payload appropriate to target-device storage budget.

No production test depends on actual user financial files.

## 5. Schema/migration gate

Prove:

- fresh `household_evidence.db` creation succeeds;
- upgrade from Phase-015/probe schema succeeds;
- all evidence FKs/indexes/uniqueness constraints exist;
- no evidence tables leaked into `household.db`;
- no financial table contains evidence pointer FK;
- SQLDelight migration verification remains green.

## 6. Streaming retention gate

For boundary sizes around 1 MiB chunking prove:

```text
source hash == finalized payload hash
source size == finalized payload size
chunk indexes contiguous
sum(chunk bytes) == payload size
```

For 100MB+ generated input:

- no whole-file ByteArray;
- no main-thread file/database/hash work;
- peak heap remains bounded by streaming/decode buffers rather than input size;
- cancellation remains responsive.

## 7. Dedupe gate

Import identical bytes through different filenames/providers/subjects.

Expected:

```text
1 READY Payload
N EvidenceItems
N expected Links
```

Prove distinct provenance survives dedupe.

Import same-size different bytes and prove they do not deduplicate.

Race two identical imports and prove final READY payload count remains one.

## 8. Round-trip byte proof

For every representative format/size:

```text
retain source
remove original source access
restart app/process boundary as test permits
reconstruct canonical evidence
SHA256(reconstructed) == original source SHA256
byteSize(reconstructed) == original source byteSize
```

This is the core M8 durability proof.

## 9. Source deletion proof

Specifically simulate provider URI becoming unavailable after successful import.

Then prove:

- metadata browse still works;
- preview works for supported format;
- Save Original works;
- canonical hash/size verification passes.

Any dependency on reopened original URI fails this gate.

## 10. Cross-database failure matrix

Inject failure/crash at:

```text
before Payload creation
after STAGING creation
after several chunks
after READY finalization before Item
after Item before Household subject resolution
after subject resolution before Link
after Link commit before UI receives result
```

Required outcomes:

- no false READY incomplete payload;
- no financial entity rollback/corruption;
- no duplicate logical Link after retry;
- orphan state classified deterministically;
- retry/relink converges when possible.

## 11. Financial independence gate

Attach/remove/relink evidence around:

- Income;
- Expense;
- rebate;
- Transfer;
- credit-card purchase;
- Account.

Prove financial outputs remain unchanged:

```text
Transaction amount/kind/date unchanged
Account balance unchanged
Transfer pair unchanged
Budget/analytics unchanged
Card outstanding/payable unchanged
```

Evidence metadata failure can never alter financial truth.

## 12. Edit/void/archive stability gate

Attach evidence, then:

- edit transaction while preserving ID;
- void transaction;
- edit transfer pair;
- archive account.

Evidence links must still resolve to same canonical subject identities.

No automatic evidence deletion occurs.

## 13. Browse/query gate

On 10k Items:

- global browse uses keyset paging;
- subject count/list does not read chunk BLOBs;
- unlinked query is bounded/indexed;
- health filter is bounded;
- no N+1 subject-resolution explosion;
- list scrolling remains smooth on representative Android target.

Inspect query plans.

## 14. Preview gate

Prove:

- image preview bounded/downsampled;
- PDF pages lazy, not all rasterized at once;
- text preview truncation is explicit;
- unsupported binary shows metadata + Save Original;
- corrupt payload cannot preview as healthy;
- temp files are app-private and cleaned.

## 15. Save Original gate

For each representative type:

```text
Save Original
-> reopen test destination
-> exact byte count
-> exact SHA-256
```

Also test:

- cancel destination picker;
- provider throws mid-write;
- 100MB output;
- long/Unicode filename;
- unknown MIME type.

No false success after partial external write.

## 16. Orphan/repair gate

Construct and certify exact actions for:

```text
abandoned STAGING -> safe cleanup
old READY/no Item -> safe reclaim after policy window
Item/no Link -> visible + relink/delete choice
Link/target missing -> visible, not auto-deleted
CORRUPT Payload -> visible, preview/export blocked
```

Unlinked user evidence must never disappear through automatic cleanup.

## 17. Shared-payload deletion gate

Create:

```text
Payload P
 -> Item A -> Transaction A
 -> Item B -> Transaction B
```

Unlink/delete Item A through allowed path.

Prove Payload P and Item B remain intact.

After Item B is explicitly unlinked/deleted, Payload P may be reclaimed according to policy.

## 18. Accessibility gate

Run TalkBack/manual semantics over:

- Add Evidence;
- import progress;
- multi-import mixed outcome;
- Evidence list;
- unlinked/corrupt attention state;
- metadata detail;
- image/PDF preview chrome;
- Save Original;
- integrity screen.

Required:

- no color-only states;
- progress announced meaningfully;
- long filenames usable at 200% font;
- hash not spam-read automatically;
- touch targets meet baseline;
- focus returns sensibly after system picker;
- reduced motion honored.

## 19. Visual gate

Capture/approve goldens for key M8 surfaces in:

```text
light
dark
200% font
empty
normal
loading
partial failure
unlinked attention
corrupt attention
unsupported preview
```

M8 must fit the existing Material 3 system rather than look like a file-manager bolt-on.

## 20. Performance gate

Measure on representative Android target/emulator:

```text
Evidence destination cold/open with 10k Items
first metadata page
next page / sustained scroll
subject evidence count/list
100MB import
100MB verify/reconstruct
100MB Save Original
metadata-only integrity scan
full verification over representative payload set
```

Acceptance principles:

- no main-thread I/O/hash/database stalls;
- no OOM;
- memory bounded with payload size;
- query plans index expected predicates;
- scrolling/import progress remain responsive;
- record baselines for future regression rather than inventing arbitrary microsecond SLAs.

## 21. Privacy/logging gate

Inspect logs during import/preview/failure.

Must not contain:

- document bytes;
- extracted text;
- arbitrary private URI query strings;
- full sensitive path unless explicitly redacted;
- transaction memo/private content merely because evidence is linked.

IDs, sizes, hashes where appropriate, counts and failure classes are sufficient.

## 22. Process/restart gate

Prove after app restart:

- READY evidence remains browsable;
- Item/link identity stable;
- completed import does not need source URI;
- stale temp preview files cleaned;
- abandoned STAGING classified/cleaned safely;
- retained-but-unlinked Item remains recoverable.

## 23. Scope firewall

Phase 126 must prove M8 has **not** pulled later milestones forward.

Absent by design:

- typed settings UI beyond existing needs;
- PIN/biometric security overhaul;
- snapshot packaging;
- Google Drive publication;
- Windows evidence browser;
- Money Manager PHOTO migration;
- OCR/embeddings/AI search.

Those remain M9-M17 work.

## 24. Required automated gates

Run all currently inherited verification plus M8-specific suites:

```text
verifyFast
verifyFull
verifyVisual
verifyPerformance
SQLDelight migration verification
Android instrumentation evidence journeys
```

Use exact repository task names that exist at implementation time; amend plan if bootstrap names differ.

No waived mandatory gate.

## 25. Manual acceptance journey

On target Android device:

1. create Expense;
2. attach an image/receipt;
3. attach a PDF;
4. confirm evidence count in Transaction Detail;
5. browse global Evidence;
6. open metadata;
7. preview image/PDF;
8. Save Original and compare externally if practical;
9. remove source file/provider access;
10. repeat preview/export successfully;
11. import identical document again to another subject;
12. confirm both Items exist but storage is deduped;
13. simulate/recover an unlinked Item through test/debug path;
14. run Evidence integrity;
15. restart app and re-open evidence.

Record screenshots/notes required by project release process.

## 26. Release readiness

`v0.9.0` may be checked/released only when:

- Phases 118-126 are complete;
- migration gates pass;
- visual/accessibility/performance gates pass;
- large-file round-trip proof passes;
- no unresolved corruption/orphan defect is waived;
- release versioning/tag/artifact rules in root README are satisfied.

## 27. Completion checklist

- [ ] schema/migration proof green
- [ ] streaming retention proof green
- [ ] dedupe/concurrency proof green
- [ ] source-deletion round trip green
- [ ] cross-database crash matrix green
- [ ] financial independence proof green
- [ ] edit/void/archive stability green
- [ ] browse/query plans green
- [ ] preview/Save Original fidelity green
- [ ] orphan/repair safety green
- [ ] shared-payload deletion safety green
- [ ] accessibility/visual gates green
- [ ] performance/memory gates green
- [ ] privacy/logging gate green
- [ ] process/restart gate green
- [ ] repository green and commit-ready

## 28. Handoff to Phase 127

Phase 127 inherits an evidence subsystem that is already durable and recoverable. M9 may add typed settings and product operations around it, but must not reopen canonical evidence storage, hash identity, chunking or cross-database link semantics without an explicit architecture amendment.
