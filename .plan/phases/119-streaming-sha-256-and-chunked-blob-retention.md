# Phase 119 - Streaming SHA-256 and Chunked BLOB Retention

**Target release:** `v0.9.0`  
**Expected effort:** 6-8 focused hours  
**Previous:** Phase 118 - Evidence Database Schema and Provenance Model  
**Next:** Phase 120 - Evidence Reconstruction and Verification Service  
**Risk:** Critical byte-integrity path  
**Runtime behavior change:** Canonical evidence bytes can be retained  
**Schema/persistence change:** Query/index refinements allowed; no competing storage architecture

## 1. Outcome

Implement the only production byte-ingest path for Household evidence:

```text
source stream
 -> incremental SHA-256
 -> bounded chunks
 -> STAGING payload
 -> dedupe/finalize
 -> READY payload
```

The implementation must retain large evidence without ever requiring the whole file in memory.

## 2. Primary invariant

For every successful import:

```text
stored byte count == streamed source byte count
SHA256(stored canonical bytes) == SHA256(source bytes consumed)
```

No success result is returned before a `READY` payload satisfies both.

## 3. Chunk policy

Freeze B1 chunk size at:

```text
1 MiB = 1,048,576 bytes
```

Reason:

- comfortably bounded Android memory;
- small enough for incremental DB writes;
- large enough to avoid pathological row counts for normal receipts/PDFs;
- deterministic across Android/JVM.

This is an implementation constant, not a user setting.

Every non-final chunk must have exactly 1 MiB. Final chunk may be 1..1 MiB. Empty evidence is rejected by default because a zero-byte attachment is not useful retained evidence.

## 4. Application contract

Introduce a stream-oriented use case such as:

```kotlin
suspend fun retainEvidencePayload(
    source: EvidenceByteSource,
    hints: EvidenceSourceHints
): EvidencePayloadRetentionResult
```

`EvidenceByteSource` exposes bounded reads/stream access through platform contracts. It does not expose `ByteArray` for the entire file.

## 5. Dispatcher rule

All stream, hash and database BLOB work runs on injected IO/database dispatchers.

Never:

- read provider bytes on Android main thread;
- call `readBytes()` on the full document;
- call `InputStream.readAllBytes()`;
- buffer a 100MB file in `ByteArrayOutputStream`;
- hide blocking work inside a Compose/ViewModel call.

## 6. STAGING protocol

At import start:

1. allocate `EvidencePayloadId`;
2. insert `evidence_payload(state=STAGING)`;
3. open source stream;
4. stream each bounded chunk;
5. update incremental SHA-256;
6. persist ordered chunk rows;
7. track total bytes/chunk count locally and durably where needed;
8. finalize only after EOF reached normally.

A cancelled/crashed operation may leave STAGING rows. That is expected and Phase 125 owns deterministic cleanup.

No Item may reference STAGING content.

## 7. Transaction strategy

Do not hold one giant SQLite transaction open for the entire lifetime of a potentially 100MB provider stream.

Use bounded database writes per chunk/batch under the evidence write gate, accepting that an interrupted import may leave STAGING state.

Finalization is a short transaction.

This avoids a huge long-lived WAL transaction while preserving recoverability.

## 8. Finalization transaction

After EOF:

```text
digest = lowercase SHA-256 hex
totalByteSize = exact streamed count
chunkCount = exact persisted chunk count
```

Inside one short finalization transaction:

1. verify STAGING row still exists;
2. verify chunk indices are contiguous `0..chunkCount-1`;
3. verify persisted sum(byte_count) equals totalByteSize;
4. look up existing READY payload by `(sha256, byte_size)`;
5. if none exists, mark current payload READY with final metadata;
6. if one exists, discard the STAGING payload/chunks and return existing READY payload ID.

The caller receives canonical Payload ID, which may differ from the temporary STAGING ID after deduplication.

## 9. Deduplication semantics

Same content does **not** mean same attachment Item.

Example:

```text
receipt A import -> payload P1 -> Item I1
receipt A import again -> payload P1 -> Item I2
```

Phase 119 deduplicates payload bytes only.

Phase 122 creates Items/links after payload retention.

## 10. Concurrency

Two concurrent imports of identical bytes may both stream into separate STAGING payloads.

Finalization uniqueness must converge them to exactly one READY payload.

Handle unique-index races by re-reading the winning READY payload and cleaning the losing STAGING content.

Do not turn a benign dedupe race into user-visible failure.

## 11. Cancellation

`CancellationException` propagates.

On cooperative cancellation:

- close source stream;
- stop writing new chunks;
- attempt bounded cleanup of current STAGING payload when safe;
- if cleanup cannot complete, leave deterministic STAGING state for Phase 125;
- never return success.

Do not swallow cancellation as an ordinary import error.

## 12. I/O failure

On provider/read/database failure:

- return/throw typed actionable failure;
- do not create EvidenceItem;
- do not create EvidenceLink;
- keep or clean STAGING rows according to whether the cleanup transaction succeeds;
- preserve original exception lineage in structured logs without logging private file contents.

## 13. Size hints

Provider size is a hint only.

If known, use it for:

- UI progress denominator;
- free-space preflight;
- gross mismatch diagnostics.

Canonical `byte_size` comes from bytes actually consumed, never provider metadata alone.

## 14. Storage-space preflight

Before large imports, platform adapter may query available app storage.

If known provider size clearly cannot fit with a conservative SQLite/WAL safety margin, fail before streaming with an actionable storage error.

Unknown size proceeds with runtime failure handling.

Do not invent a small arbitrary maximum file size simply to simplify implementation.

## 15. Media sniffing

Perform only bounded header sniffing from the first chunk if needed for `detected_media_type`.

Sniffing:

- never changes bytes;
- never consumes bytes without hashing/persisting them;
- never trusts extension alone;
- may return unknown.

Unknown is valid.

## 16. Hash service

Expose a small shared abstraction so production uses platform/JDK SHA-256 while tests can use deterministic real SHA-256 without mocking away digest behavior.

Do not create a generic crypto framework.

## 17. Database adapter API

Keep chunk insertion internal to data adapters.

Application/domain sees progress/result types such as:

```kotlin
sealed interface EvidenceRetentionProgress
sealed interface EvidencePayloadRetentionResult
```

Possible result fields:

```text
payloadId
sha256
byteSize
chunkCount
wasDeduplicated
```

Never expose SQLDelight chunk rows to ViewModel.

## 18. Progress semantics

Emit monotonic progress based on bytes consumed:

```text
bytesRead
knownTotalBytes?
```

If total unknown, UI displays indeterminate progress plus bytes processed.

Progress events are best-effort presentation signals, not persistence truth.

## 19. Tests: byte fidelity

Generate deterministic streams for sizes:

```text
1 byte
chunkSize - 1
chunkSize
chunkSize + 1
2 * chunkSize
2 * chunkSize + 17
10 MiB + 13
100 MiB + 29
```

For each prove:

- exact digest;
- exact byte size;
- exact chunk count;
- contiguous chunk indexes;
- exact chunk lengths;
- no missing/duplicate bytes.

Do not check 100MB fixtures into Git. Generate them deterministically in test/runtime.

## 20. Tests: dedupe

Prove:

- same bytes imported twice -> one READY payload;
- different bytes same size -> two payloads;
- same prefix different tail -> two payloads;
- concurrent identical finalization -> one READY payload;
- losing STAGING payload removed;
- dedupe result reports canonical winning ID.

## 21. Tests: interruption

Inject failure:

- before first chunk;
- after first chunk;
- after many chunks;
- at EOF before finalize;
- during finalization;
- unique-index race;
- cancellation mid-chunk loop.

No case may create a READY payload with incomplete bytes.

## 22. Memory proof

On representative Android/JVM instrumentation, retain a generated 100MB stream while recording peak heap.

Acceptance is architectural, not a vanity number:

- heap does not scale linearly with file size;
- no 100MB contiguous byte array appears;
- chunk buffer count remains bounded;
- import completes without OOM on target device profile.

## 23. SQL/query-plan proof

Inspect:

- READY hash+size lookup uses intended index;
- chunk insert primary key is efficient;
- chunk count/sum verification does not scan unrelated payloads.

## 24. Create/modify

Expected areas:

```text
shared/.../feature/evidence/application/retain/
shared/.../feature/evidence/data/
shared/.../platform/contract/EvidenceByteSource.kt
shared/.../infrastructure/crypto/
shared/src/commonMain/sqldelight/evidence/
shared/src/commonTest/.../evidence/
shared/src/androidUnitTest or androidTest/.../evidence/
```

Add only platform code needed to open/read a source stream. Picker UX waits for Phase 122.

## 25. Explicitly do not modify

Do not:

- create Items or Links from Android UI yet;
- store external paths as canonical bytes;
- compress/transcode evidence;
- add backup/snapshot logic;
- add desktop evidence writes;
- add OCR, thumbnails, embeddings or search extraction;
- introduce a second hash algorithm as canonical identity.

## 26. Completion checklist

- [ ] 1 MiB chunk policy is implemented once
- [ ] source bytes are hashed incrementally
- [ ] canonical size comes from consumed bytes
- [ ] STAGING cannot be referenced by Item
- [ ] finalization validates contiguous chunks/size
- [ ] identical bytes converge to one READY payload
- [ ] cancellation never returns success
- [ ] failure never leaves a false READY payload
- [ ] 100MB proof uses bounded memory
- [ ] query/index proof passes
- [ ] all new tests pass
- [ ] repository is green and commit-ready

## 27. Handoff to Phase 120

Phase 120 receives trustworthy retained payloads. It must prove the inverse operation:

```text
READY chunks -> reconstructed stream/copy -> exact size/hash verification
```

without weakening bounded-memory behavior.
