# Phase 120 - Evidence Reconstruction and Verification Service

**Target release:** `v0.9.0`  
**Expected effort:** 5-7 focused hours  
**Previous:** Phase 119 - Streaming SHA-256 and Chunked BLOB Retention  
**Next:** Phase 121 - Recoverable Cross-Database Evidence Link Protocol  
**Risk:** High integrity/read path  
**Runtime behavior change:** READY evidence can be verified and reconstructed safely  
**Schema/persistence change:** No new canonical tables expected

## 1. Outcome

Implement the only canonical read/reconstruction path for retained evidence.

The service must reproduce exact original bytes, verify them against finalized payload identity, and support both direct streaming to an output sink and controlled app-private temporary reconstruction for preview APIs that require a file descriptor/path.

## 2. Reconstruction invariant

For every `READY` payload:

```text
chunks ordered by index
 -> exact reconstructed bytes
 -> exact reconstructed byte count
 -> SHA-256
```

Success requires:

```text
reconstructed byte count == evidence_payload.byte_size
reconstructed SHA-256 == evidence_payload.sha256_hex
```

If either fails, return corruption. Never return a successful unverified file.

## 3. Read contract

Introduce use cases such as:

```kotlin
suspend fun verifyPayload(payloadId): EvidenceVerificationResult

suspend fun copyVerifiedPayload(
    payloadId,
    sink: EvidenceByteSink
): EvidenceCopyResult
```

A convenience `withVerifiedTempFile` may be provided for Android preview, but ownership/cleanup must be explicit.

## 4. No giant byte arrays

Reconstruction uses the same bounded-memory discipline as ingest.

Forbidden production patterns:

```text
SELECT all chunks -> concatenate ByteArray
read payload into memory -> write file
return ByteArray evidence contents from repository
```

Chunk iteration is ordered and streaming.

## 5. Chunk validation before/during copy

For a READY payload verify:

- payload row exists;
- state is READY;
- hash and byte size are finalized;
- chunk count matches metadata;
- chunk indexes begin at 0;
- no gaps;
- no duplicates;
- each stored `byte_count` matches BLOB length;
- non-final chunk length matches Phase-119 chunk size;
- final chunk is valid;
- sum lengths equals payload byte size.

Fail visibly on first structural inconsistency.

## 6. Verification result model

Use typed outcomes, for example:

```text
Verified(payloadId, sha256, byteSize, verifiedAt)
MissingPayload
NotReady(state)
ChunkInventoryCorrupt(reason)
HashMismatch(expected, actual)
SizeMismatch(expected, actual)
ReadFailure(cause)
Cancelled
```

Do not collapse all failures into `false`.

`CancellationException` still propagates according to project coroutine conventions.

## 7. CORRUPT state transition

When deterministic verification proves retained canonical bytes are corrupt, update payload state to `CORRUPT` in a short evidence-DB transaction and record `verified_at`/diagnostic classification as supported by the schema.

Do not mark CORRUPT for transient read/IO cancellation.

Once CORRUPT, user surfaces must not pretend preview/save-original can succeed normally.

Repair policy belongs to Phase 125.

## 8. Successful verification metadata

On successful full verification, update `verified_at_epoch_ms`.

This timestamp is operational evidence only. It does not alter hash, Item provenance or link history.

Do not rewrite `created_at`/`imported_at`.

## 9. `EvidenceByteSink`

Define a narrow platform contract supporting bounded writes and close semantics.

Examples later:

- Android `content://` output from CreateDocument;
- app-private temp file;
- test hashing/counting sink;
- Windows Save Original in M13.

Do not introduce a generic virtual filesystem abstraction.

## 10. Temp-file reconstruction

Some Android preview APIs require seekable file descriptors.

Provide a controlled helper that:

1. creates a random-named file under app-private cache;
2. reconstructs and verifies payload into it;
3. exposes it only inside a scoped callback/handle;
4. deletes it on close/finally;
5. leaves no source filename embedded in the temp path unless required;
6. reports cleanup failure for diagnostics without converting successful verification into data corruption.

Never reconstruct canonical evidence into shared public storage merely for preview.

## 11. Output atomicity

When copying to a caller-owned sink, the destination may receive partial bytes before a late hash failure.

Therefore APIs must distinguish:

```text
streaming copy attempted
from
verified successful copy
```

For app-controlled temp files, delete partial files on failure.

For Android `CreateDocument`, Phase 124 must communicate failure and best-effort clean/truncate where provider capabilities permit. Never claim a partial external copy is valid.

## 12. Item-level convenience query

Application may request reconstruction by `EvidenceItemId`.

Resolution is:

```text
Item -> READY Payload -> verified copy
```

Item metadata never changes reconstruction bytes.

If Item references a non-READY payload due corruption/manual DB tampering, fail visibly.

## 13. Integrity service boundary

Add a reusable `EvidenceIntegrityService` owning:

- verify one payload;
- verify one Item's payload;
- inspect chunk inventory;
- optional verify-all iterator used by Phase 125/backup gates.

Do not make UI repositories compute hashes.

## 14. Tests: round trip

For the exact size matrix from Phase 119:

```text
source bytes
 -> retain
 -> reconstruct
 -> destination bytes
```

Prove byte-for-byte equality and matching SHA-256.

Use sinks that compare incrementally so large tests remain bounded-memory.

## 15. Tests: structural corruption

Directly corrupt disposable test DB to simulate:

- missing chunk 0;
- missing middle chunk;
- duplicate/impossible index;
- wrong byte_count;
- truncated BLOB;
- mutated byte;
- wrong payload byte_size;
- wrong payload hash;
- READY row with zero chunks;
- STAGING requested for reconstruction.

Each must return the correct typed failure and never a successful copy.

## 16. Tests: shared payload

Two Items referencing same Payload must:

- reconstruct identical bytes;
- share verification result;
- not duplicate retained content;
- preserve separate Item metadata.

## 17. Tests: cancellation/failure

Cancel/fail:

- before first chunk;
- during mid-chunk write;
- after final byte before digest comparison;
- while creating temp file;
- while cleaning temp file.

No partial app-private file survives normal failure paths.

## 18. Performance/memory proof

On representative target profile:

- verify/reconstruct 100MB payload;
- record time and peak heap;
- prove heap remains bounded by chunk/buffer strategy rather than payload size;
- prove ordered DB iteration does not materialize every chunk row/BLOB simultaneously.

Record baseline for Phase 126.

## 19. Logging/privacy

Structured diagnostics may include:

```text
payload ID
item ID
byte size
chunk count
failure class
expected/actual hash prefix if safe
```

Do not log:

- full evidence bytes;
- private document text;
- full user-selected path/URI unless explicitly redacted/protected;
- arbitrary provider metadata.

## 20. Create/modify

Expected areas:

```text
shared/.../feature/evidence/application/reconstruct/
shared/.../feature/evidence/application/integrity/
shared/.../feature/evidence/data/
shared/.../platform/contract/EvidenceByteSink.kt
shared/src/commonTest/.../evidence/
shared/src/androidUnitTest or androidTest/.../evidence/
```

## 21. Explicitly do not modify

Do not add:

- Android picker UI;
- preview UI;
- Save Original UI;
- automatic destructive repair;
- backup packaging;
- OCR/content extraction;
- financial-domain writes.

## 22. Completion checklist

- [ ] READY payload reconstructs byte-for-byte
- [ ] every success verifies both size and SHA-256
- [ ] non-ready payload cannot masquerade as valid
- [ ] structural corruption is typed and detectable
- [ ] deterministic corruption marks payload CORRUPT
- [ ] app-private temp reconstruction is scoped/cleaned
- [ ] no full-file ByteArray is introduced
- [ ] 100MB memory proof remains bounded
- [ ] shared-payload Item behavior is tested
- [ ] cancellation/failure cleanup tests pass
- [ ] repository is green and commit-ready

## 23. Handoff to Phase 121

Phase 121 inherits trustworthy bytes and verification. It must now connect EvidenceItems to `household.db` entities without pretending the two SQLite files can participate in one atomic transaction.
