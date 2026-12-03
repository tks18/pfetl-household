# Phase 162 - Reliable Encrypted Snapshot Publication

**Target release:** `v0.13.0`  
**Expected effort:** 12-18 focused hours  
**Previous:** Phase 161 - Google Drive Destination Authorization and Folder Contract  
**Next:** Phase 163 - Automatic Daily Drive Publication  
**Risk:** Large-file publication, provider interruption and remote-finalization integrity  
**Release result:** a finalized encrypted local M11 snapshot can be published to the configured document-tree destination with bounded memory, idempotent retry behavior and byte-for-byte verification.

## 1. Outcome
Implement one reliable publication service that copies an already-finalized `.pfhhsnapshot` from the M11 local backup store into the user-authorized destination without exposing a partial document under the final backup name.

Canonical flow:

```text
finalized local encrypted snapshot
        |
        v
create provider temp document
        |
        v
bounded stream copy
        |
        v
close provider stream
        |
        v
reopen + SHA-256 verify
        |
        v
rename temp -> final backup name
        |
        v
reopen final + metadata confirmation
        |
        v
PublicationSuccess
```

## 2. Why this is not Drive resumable upload
The original roadmap used the phrase "resumable upload" based on a Drive REST transport assumption.

B1 no longer owns a Drive REST resumable session URI. Publication runs through Android's user-authorized document provider.

Therefore this phase must **not** pretend it can resume at an arbitrary remote byte offset.

B1 reliability is instead:

```text
local source is durable
remote writes use temporary names
interrupted temp is cleaned/replaced
retry restarts the remote copy from byte zero
final document appears only after full verification
```

The underlying Google Drive provider may perform its own network synchronization/resume, but PFETL does not depend on or introspect that private provider implementation.

## 3. Inherited authority
Phase 162 inherits:

- M11 finalized encrypted `.pfhhsnapshot` format;
- M11 local backup catalog and retention;
- M11 backup passphrase/secret handling;
- M11 ciphertext integrity guarantees;
- Phase 161 configured publication destination;
- Phase 161 provider capability proof;
- M10 privacy/logging/temp-file policy.

It must not create a second snapshot or crypto pipeline.

## 4. Publication source contract
Define a typed source model conceptually equivalent to:

```kotlin
data class SnapshotPublicationSource(
    val snapshotId: SnapshotId,
    val localRef: LocalSnapshotRef,
    val finalFileName: String,
    val byteSize: Long,
    val ciphertextSha256: Sha256Digest,
    val evidenceHealth: SnapshotEvidenceHealth,
    val createdAt: Instant,
)
```

`ciphertextSha256` is the digest of the final encrypted `.pfhhsnapshot` bytes, not either inner SQLite database.

If M11 local catalog does not already persist this digest, extend the local snapshot metadata contract in this phase without altering the snapshot file format.

## 5. Publication identity
Use a durable attempt identity:

```kotlin
@JvmInline
value class BackupPublicationAttemptId(val value: String)
```

and an idempotency identity based on:

```text
SnapshotId + ciphertext SHA-256 + destination ID
```

Two retries of the same publication must converge to one final remote document.

## 6. Final filename contract
Use a deterministic, privacy-safe file name such as:

```text
PFETL-Household_2026-12-03T183522Z_<snapshot-id>.pfhhsnapshot
```

Requirements:

- UTC timestamp;
- canonical snapshot ID;
- `.pfhhsnapshot` extension;
- no Account/user/payee/evidence metadata;
- deterministic for a given snapshot;
- provider-safe characters only.

Do not add the backup passphrase state, evidence health or net worth to the file name.

## 7. Temporary remote name
Write first to a publication-only name:

```text
.pfetl-uploading-<attempt-id>.pfhhsnapshot
```

or another prefix guaranteed by the implementation contract.

The temporary name must never match the final-backup filename parser used by retention or restore browsing.

## 8. Stream contract
Copy with a fixed bounded buffer, initially:

```text
1 MiB
```

The precise buffer may be benchmarked, but must remain independent of total snapshot size.

Forbidden:

```text
snapshot.readBytes()
readAllBytes()
ByteArray(snapshotSize)
ByteArrayOutputStream(snapshotSize)
```

The local source is opened as a stream/file descriptor and the destination through the Phase-161 provider adapter.

## 9. Source integrity before publication
Before sending bytes, prove the local snapshot is still the artifact described by its local catalog:

```text
exists
finalized, not `.part`
byte size matches
ciphertext SHA-256 matches stored digest
```

Do not upload a file that changed underneath the catalog.

If local digest verification becomes too expensive for every retry, cache a verified fingerprint using file size + stable local metadata only after a successful full digest; any source mutation invalidates the cache.

## 10. Provider write sequence
Publication transaction at the application level:

```text
create temp document
open output
stream local bytes
flush/close output
close local input
reopen temp for read
stream SHA-256 + byte count
compare to source
rename to final name
verify final document reference/name/size
record success
```

No remote file is considered successful at stream close alone.

## 11. Byte-for-byte verification
Compute remote SHA-256 by re-reading the provider document.

Success requires:

```text
remote byte size == source byte size
AND
remote SHA-256 == source ciphertext SHA-256
```

This proves the document PFETL can read back from the provider is the exact encrypted snapshot produced by M11.

It does **not** claim knowledge of Google's server-side replication state.

## 12. Provider-vs-cloud status wording
Because SAF mediates the cloud provider, PFETL can authoritatively state:

```text
Published to configured provider and verified readable
```

It must not claim:

```text
Google cloud replication globally confirmed
```

unless a future platform API actually supplies that guarantee.

The UI wording in Phase 164 must preserve this distinction.

## 13. Safe finalization
After successful verification, rename the temp document to the final deterministic name.

Phase 161 requires rename capability precisely so a partially written file never occupies the final name.

If rename fails:

```text
attempt = FAILED_FINALIZE
verified temp document remains non-final
cleanup is attempted
local snapshot remains intact
```

Never mark the publication successful before rename succeeds.

## 14. Final-name collision
Before creating/finalizing:

```text
list destination
find final name if present
```

If an existing final document has the same expected size/hash:

```text
idempotent success
```

If same final name exists with different bytes:

```text
PublicationConflict
```

Do not overwrite an unknown/different remote document automatically.

## 15. Duplicate attempts
If two workers race on the same snapshot/destination:

- application publication mutex prevents duplicate active attempts on-device;
- deterministic final name provides a second idempotency barrier;
- collision verification converges an already-completed attempt to success;
- one attempt may clean its own temp artifact only.

No worker may delete another active attempt's temp document.

## 16. Publication state machine
Use explicit state:

```text
QUEUED
SOURCE_VERIFYING
REMOTE_TEMP_CREATING
STREAMING
REMOTE_VERIFYING
FINALIZING
SUCCEEDED
RETRYABLE_FAILURE
ACTION_REQUIRED
FAILED_TERMINAL
CANCELLED
```

Persist only the minimal operational fields needed to recover UI/worker behavior. Financial databases remain untouched.

## 17. Device-local publication ledger
Use a bounded device-local operational ledger, preferably behind DataStore or another already-approved small device-state mechanism.

A record may contain:

```text
attempt ID
snapshot ID
destination ID
final name
source size/hash
temp document URI if active
final document URI if succeeded
state
requested/completed timestamps
sanitized failure code
snapshot evidence health
```

Do not put publication history in `household.db` because snapshot restore would rewind device/cloud operational history incorrectly.

## 18. Crash during stream
If process dies while streaming:

```text
local snapshot remains complete
remote temp may remain partial
publication ledger may point at temp
```

On next run:

1. inspect attempt;
2. delete its stale temp if permission still exists;
3. restart remote copy from zero;
4. never expose the temp as final.

## 19. Crash after remote verification before rename
Recovery may safely re-open and re-hash the known temp document.

If exact:

```text
resume at FINALIZING
```

instead of retransmitting the whole snapshot.

If temp is missing/mismatched:

```text
restart attempt from source
```

## 20. Crash after rename before local success record
On recovery:

```text
final deterministic document exists
-> verify size/hash
-> mark SUCCEEDED idempotently
```

This prevents duplicate final backups from "lost success acknowledgment".

## 21. Cancellation
User/manual cancellation:

- stops streaming at a bounded cancellation point;
- closes descriptors;
- attempts deletion of the owned temp document;
- records `CANCELLED`;
- never deletes the local snapshot.

Cancellation after final rename but before success acknowledgement must be resolved by final-document verification rather than deleting a potentially valid backup blindly.

## 22. Failure classification
At minimum:

```text
SourceMissing
SourceChanged
DestinationNotConfigured
PermissionRevoked
ProviderUnavailable
CreateFailed
OpenWriteFailed
WriteFailed
CloseFailed
RemoteReadFailed
RemoteSizeMismatch
RemoteHashMismatch
RenameFailed
FinalCollision
CleanupFailed
Cancelled
UnexpectedProviderFailure
```

Map provider exceptions to sanitized types.

## 23. Retry policy ownership
Phase 162 defines which failures are retryable; Phase 163 decides when automatic worker retries occur.

Retryable examples:

- transient provider unavailable;
- interrupted write;
- transient read verification failure;
- temporary I/O exception.

Action-required examples:

- permission revoked;
- destination missing;
- capability changed;
- final-name conflict with different bytes.

## 24. Local snapshot retention interaction
A snapshot participating in an active publication attempt must be pinned from M11 local-retention deletion until the attempt becomes:

```text
SUCCEEDED
FAILED_TERMINAL
CANCELLED
```

A retryable attempt keeps the source pinned.

This prevents:

```text
worker retry
-> source file already deleted by local retention
```

## 25. Evidence health preservation
Remote publication does not change snapshot health.

If the M11 manifest classified evidence as `DEGRADED`:

```text
remote publication may still succeed
publication record retains DEGRADED status
```

Do not silently relabel a degraded snapshot as healthy because remote copying succeeded.

## 26. Security properties
The remote provider receives only:

```text
already-encrypted `.pfhhsnapshot` bytes
privacy-safe file name
```

PFETL never publishes:

- raw SQLite databases;
- plaintext manifest;
- backup passphrase;
- decrypted evidence;
- app PIN;
- Keystore secret.

## 27. App-lock behavior
Publication of an already-finalized encrypted snapshot does not require an unlocked UI session.

Manual publication initiation may require normal unlocked-app state, but once started it can finish if the app moves to background.

Do not hold an authentication prompt/session open merely to stream ciphertext.

## 28. Create/modify ownership
Expected implementation areas:

```text
shared/application/backup/publication/
    PublishSnapshot.kt
    PublicationAttempt.kt
    PublicationFailure.kt
    PublicationLedger.kt

androidApp/backup/publication/
    SafSnapshotPublisher.kt
    PublicationLedgerDataStore.kt
```

Modify:

- M11 local snapshot catalog to expose source ciphertext digest if not already available;
- composition root;
- diagnostics projection;
- local retention pinning contract.

Do not modify M11 encrypted container bytes/format.

## 29. Implementation sequence
1. Add publication attempt/state/failure contracts.
2. Add bounded device-local attempt ledger.
3. Add source pin/unpin integration with local retention.
4. Implement deterministic naming.
5. Implement provider temp creation and bounded stream copy.
6. Implement remote size/hash verification.
7. Implement safe rename finalization.
8. Implement idempotent collision handling.
9. Implement crash reconciliation.
10. Add manual application entry point for testing.
11. Add performance/memory instrumentation.

## 30. Automated test matrix
At minimum:

1. 0-byte/small/large snapshot publication;
2. source size mismatch before upload -> fail;
3. source hash mismatch -> fail;
4. provider write failure mid-stream -> temp only, no final;
5. remote truncated bytes -> hash/size fail;
6. rename failure -> no success;
7. identical pre-existing final -> idempotent success;
8. different pre-existing final -> conflict;
9. process death during stream -> restart from zero, no duplicate final;
10. death after verify before rename -> resume finalize;
11. death after rename before acknowledgement -> reconcile to success;
12. cancellation deletes owned temp where possible;
13. retention cannot delete pinned source;
14. retryable failure keeps source pinned;
15. success releases source pin;
16. degraded snapshot health survives publication metadata;
17. provider exception strings are sanitized;
18. memory remains buffer-bounded for a large synthetic snapshot.

## 31. Fake provider fault injection
Build a deterministic fake provider adapter able to fail:

```text
create
Nth write
close
read
Nth read
rename
delete
list
```

and to emulate process recovery from durable temp/final references.

The publication service must be testable without Google Drive installed.

## 32. Physical Google Drive QA
Using a synthetic encrypted snapshot:

- publish 10 MB;
- publish 100 MB;
- publish largest practical target-device test artifact;
- background the app mid-publication;
- force-stop/kill process during temp write and recover;
- interrupt network/provider and retry;
- verify one final file only;
- re-read final bytes and compare SHA-256 to local source;
- inspect Drive folder and verify no private metadata beyond filename;
- verify failed temp names do not appear as valid backup names.

## 33. Performance gate
Measure:

```text
source verification throughput
provider write throughput
remote verification throughput
peak heap
foreground/background duration
```

No hardcoded vanity Mbps target is required, but memory must remain bounded and large-file transfer must not run on the main thread.

## 34. Non-goals
This phase does not:

- schedule daily work;
- choose network constraints;
- implement remote retention policy;
- use Drive REST resumable sessions;
- decrypt snapshots remotely;
- restore databases directly from provider streams;
- remove M11 local backups automatically after success.

## 35. Completion checklist
- [ ] Only finalized encrypted M11 snapshots are accepted.
- [ ] Source bytes are verified before publication.
- [ ] Transfer is bounded-memory streaming.
- [ ] Remote bytes are re-read and SHA-256 verified.
- [ ] Final name is exposed only after successful verification.
- [ ] Same snapshot/destination is idempotent.
- [ ] Conflicting same-name bytes never overwrite silently.
- [ ] Crash windows reconcile deterministically.
- [ ] Active/retryable source remains pinned locally.
- [ ] Provider success wording does not overclaim cloud replication.
- [ ] No Drive REST/OAuth dependency was introduced.
- [ ] Large physical Drive test passes.
- [ ] Repository is green and committable.

## 36. Handoff to Phase 163
Phase 163 inherits one idempotent operation:

```text
PublishSnapshot(source, configuredDestination)
```

It may orchestrate this operation from WorkManager, but it may not duplicate provider streaming, naming, verification or finalization logic inside the Worker.
