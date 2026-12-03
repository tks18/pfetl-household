# Phase 121 - Recoverable Cross-Database Evidence Link Protocol

**Target release:** `v0.9.0`  
**Expected effort:** 5-7 focused hours  
**Previous:** Phase 120 - Evidence Reconstruction and Verification Service  
**Next:** Phase 122 - Android Evidence Picker and Import Experience  
**Risk:** Critical cross-database consistency boundary  
**Runtime behavior change:** Evidence can be linked to Household entities  
**Schema/persistence change:** Evidence-side query/index refinements allowed; no household attachment pointer

## 1. Outcome

Implement the only supported protocol for associating a retained `EvidenceItem` in `household_evidence.db` with an entity owned by `household.db`.

The protocol must be explicitly recoverable because SQLite cannot make writes across the two independent database files atomic.

## 2. Non-negotiable direction of reference

Household financial/domain rows do **not** store `EvidenceItemId` foreign keys.

The durable direction is:

```text
household_evidence.db
EvidenceLink(entityType, entityId)
        ↓ logical reference
household.db
existing canonical entity
```

This preserves the stronger invariant:

> financial truth never depends on evidence metadata being present in order to remain valid.

## 3. Current supported subject types

M8 supports typed references to:

```text
TransactionId
TransferPairId
AccountId
```

These are sufficient for:

- receipt/document attachment to a transaction;
- evidence associated with a transfer aggregate;
- account-level financial evidence such as a statement/document.

Do not accept free-form entity-type strings from UI/application callers.

## 4. Subject existence resolver

Introduce one read-only `EvidenceSubjectResolver` on the Household side.

Contract:

```kotlin
suspend fun resolve(ref: EvidenceSubjectRef): EvidenceSubjectResolution
```

Resolution proves:

- canonical entity exists;
- canonical ID matches requested type;
- entity remains historically addressable even if archived/voided where applicable;
- display metadata needed for confirmation/browse can be returned without exposing SQLDelight rows.

No evidence write occurs during resolution.

## 5. Two-step attach protocol

The canonical attach flow is:

```text
A. retain/finalize payload + create EvidenceItem in evidence DB
B. resolve target entity in household DB
C. create idempotent EvidenceLink in evidence DB
```

Steps A and C are evidence-database writes separated by the Household read in B.

Never call this “atomic across both databases.”

## 6. Item creation boundary

`EvidenceItem` is created only after Payload is READY and verified enough to satisfy Phase-119 finalization.

Item creation includes immutable provenance:

```text
original filename
source kind
source URI/path provenance if available
provider size/mtime hints
import timestamp
```

No link is implied by Item creation itself.

## 7. Recoverable failure states

The protocol deliberately tolerates:

```text
READY Payload + Item + Link
READY Payload + Item + no Link
READY Payload + no Item
STAGING Payload
```

Only the first is a complete attachment.

The other states are detectable maintenance conditions owned by Phase 125.

A failed link operation must never roll back or delete the financial entity.

## 8. Idempotent linking

Generate `EvidenceLinkId` before link persistence, but logical idempotence is enforced by:

```text
(evidence_item_id, entity_type, entity_id, role)
```

If retry discovers that logical link already exists, return the existing link as success-equivalent.

Do not duplicate links after process death/retry.

## 9. Race analysis

Between subject resolution and link commit the Household entity could theoretically change state.

Current financial architecture prevents destructive deletion of historically referenced transaction/account entities during normal product operation:

- transactions become VOIDED rather than deleted;
- transfers remain historically addressable;
- accounts archive rather than disappear.

Therefore the logical subject remains resolvable after successful validation.

If future phases introduce destructive entity replacement, this protocol must be amended before that change ships.

## 10. Write-gate ordering

Do not hold the Household write gate while streaming evidence bytes.

The link phase may take the minimum coordination needed to obtain a stable subject-existence read according to actual repository concurrency primitives.

Preferred sequence:

```text
retain evidence without household lock
short subject resolve
short evidence link transaction
```

This prevents a 100MB import from blocking ordinary financial writes.

## 11. Attach use case

Expose one application orchestration contract such as:

```kotlin
suspend fun attachEvidence(
    source: EvidenceByteSource,
    itemMetadata: EvidenceItemDraft,
    subject: EvidenceSubjectRef,
    role: EvidenceLinkRole = ATTACHMENT
): AttachEvidenceResult
```

The use case composes:

1. retention;
2. Item creation;
3. subject resolution;
4. link persistence.

It returns enough identity to resume/retry safely.

## 12. Result model

Use typed outcomes, for example:

```text
Attached(itemId, payloadId, linkId, deduplicatedPayload)
RetainedButUnlinked(itemId, payloadId, reason)
SubjectNotFound(itemId, payloadId)
RetentionFailed
Cancelled
```

`RetainedButUnlinked` is not data loss. It is a repairable evidence-side orphan and must be surfaced honestly.

## 13. Transaction creation + evidence attachment

A brand-new transaction does not have a canonical `TransactionId` target until the financial save succeeds.

Therefore entry UX must follow:

```text
save financial transaction first
then attach selected evidence to persisted TransactionId
```

If evidence attachment fails afterward:

- transaction remains saved;
- UI clearly reports attachment failure;
- retry targets the already-saved TransactionId;
- no financial rollback is attempted solely because evidence failed.

This is a deliberate consequence of two-database truth ownership.

## 14. Edit and void behavior

Evidence links survive normal transaction edit because `TransactionId` is preserved by Phase 051.

Evidence links survive transaction VOID because the historical subject remains present.

Do not automatically delete evidence when a transaction is voided.

## 15. Transfer behavior

When attaching evidence to a logical transfer, link to `TransferPairId`, not arbitrarily to one physical transaction leg.

This preserves the one-operation UI identity frozen in M2/M5.

The same transfer evidence must appear regardless of which account-side transfer row routes to Transfer Detail.

## 16. Account behavior

Account-linked evidence uses `AccountId` and survives:

- rename;
- group movement;
- selector visibility changes;
- archive.

Do not store account name as link identity.

## 17. Unlink semantics

Provide an explicit unlink operation that removes only the `EvidenceLink`.

Unlink does not immediately delete:

- EvidenceItem;
- shared Payload;
- financial subject.

Phase 125 determines whether now-unlinked Items/Payloads are orphans eligible for cleanup.

## 18. Read API

Add application-facing queries:

```text
list evidence for subject
count evidence for subject
resolve subject for link
list links for item
```

Subject evidence order is deterministic by Item import time + ID.

## 19. Cross-database error taxonomy

Distinguish:

- Household subject lookup failure;
- subject genuinely absent;
- evidence Item absent;
- evidence Item references corrupt/non-ready payload;
- link already exists;
- evidence DB write failure;
- cancellation.

Do not flatten all cases into `Attachment failed` at application level.

## 20. Structured observability

Emit bounded operational facts such as:

```text
item ID
payload ID
subject type
subject ID
attach stage
success/failure class
deduped payload yes/no
```

Do not emit evidence bytes, private document content or arbitrary URI query parameters.

## 21. Tests: happy paths

Prove attachment to:

- ordinary Transaction;
- VOIDED Transaction;
- TransferPair;
- active Account;
- archived Account.

All must return stable typed links and survive application restart.

## 22. Tests: retry/recovery

Inject crash/failure:

- after Payload READY before Item;
- after Item before subject resolution;
- after subject resolution before Link;
- after Link commit before caller receives result;
- duplicate retry with same logical Item/link intent.

Required outcomes:

- no financial corruption;
- no duplicate logical link;
- incomplete evidence state remains detectable;
- successful retry converges.

## 23. Tests: invalid target

Prove:

- nonexistent Transaction cannot receive link;
- random UUID with wrong subject type cannot receive link;
- one physical transfer leg ID cannot masquerade as TransferPairId;
- unlinked evidence remains recoverable, not silently discarded.

## 24. Tests: edit/void stability

Attach evidence, then:

- edit transaction description/category/date;
- void transaction;
- edit transfer while preserving pair/leg IDs;
- archive account.

Evidence link must still resolve to the same canonical subject identity.

## 25. Create/modify

Expected areas:

```text
shared/.../feature/evidence/application/link/
shared/.../feature/evidence/domain/
shared/.../feature/evidence/data/
shared/.../feature/transactions/application/read/
shared/.../feature/accounts/application/read/
composition roots
shared/src/commonTest/.../evidence/
```

No Android picker UI yet.

## 26. Explicitly do not modify

Do not:

- add `evidence_item_id` columns to transaction/account tables;
- create distributed-transaction machinery;
- rollback financial writes because evidence link failed;
- hard-delete voided subjects;
- auto-delete unlinked evidence before Phase 125 policy;
- add backup/Drive behavior.

## 27. Completion checklist

- [ ] supported subject refs are typed
- [ ] financial tables contain no evidence pointer
- [ ] attach flow is explicitly two-step/recoverable
- [ ] Item exists only after READY Payload
- [ ] retries cannot duplicate logical links
- [ ] transfer evidence links to TransferPairId
- [ ] transaction edit/void preserves evidence association
- [ ] unlinked evidence is detectable
- [ ] failure taxonomy is typed
- [ ] crash-window tests converge safely
- [ ] repository is green and commit-ready

## 28. Handoff to Phase 122

Phase 122 may finally expose this pipeline to Android users. It must keep the non-atomic transaction/evidence boundary visible and must never let UI hold entire selected documents in memory.
