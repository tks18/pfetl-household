# Phase 191 - Evidence and Snapshot Recovery Reconciliation

**Target release:** `v1.0.0-beta.1`  
**Expected effort:** 12-18 focused hours  
**Previous:** Phase 190 - Cards, Debit Cards, Installments, Budgets and Currency Reconciliation  
**Next:** Phase 192 - Behavioral Workflow Parity Audit  
**Risk:** Critical - durability and recoverability  
**Release result:** The migrated PFETL Household is proven recoverable as one two-database unit: retained Evidence is byte-verifiable, unresolved source PHOTO metadata is represented honestly, and a full encrypted snapshot/restore round trip reproduces the same certified financial and Evidence state.

## 1. Outcome

Prove that parity survives **durability operations**.

A finance app that reconciles only until the first restore is not a replacement candidate.

Phase 191 certifies:

```text
Evidence truth
+ snapshot completeness
+ encrypted artifact verification
+ restore correctness
+ post-restore M15 reconciliation identity
```

## 2. Inherited architecture

Two physical SQLite stores remain:

```text
household.db
household_evidence.db
```

They are one recovery unit but not one distributed SQL transaction.

M8 owns Evidence retention/reconstruction.
M11 owns coordinated snapshot/restore.
M14 owns source PHOTO migration/provenance.
M15 certifies the integrated result.

## 3. Evidence identity layers

Retain the canonical distinction:

```text
EvidencePayload
= exact retained bytes / deduplicated content

EvidenceItem
= provenance/import event

EvidenceLink
= relationship to a Household subject
```

Reconciliation must not collapse these into "one attachment row".

## 4. Source PHOTO reality

The approved MMBAK fixtures contain:

```text
PHOTO = 2 rows
```

The source rows contain metadata/path information but not the attachment bytes themselves.

Therefore:

```text
PHOTO row != EvidencePayload
```

This remains a hard rule.

## 5. Evidence reconciliation outcomes

For every migrated source PHOTO provenance row, exactly one supported outcome exists.

### Bytes supplied separately and retained

```text
source PHOTO provenance
-> actual external file bytes read
-> SHA-256 actual bytes
-> EvidencePayload retained
-> EvidenceItem provenance
-> EvidenceLink to canonical target
```

### Bytes unavailable

```text
source PHOTO provenance retained
+ explicit missing-byte/unresolved issue
+ no EvidencePayload fabricated
```

Both may be legitimate migration outcomes depending on supplied artifacts.

## 6. Payload byte certification

For every retained EvidencePayload:

1. stream/reconstruct payload from chunks;
2. compute SHA-256;
3. compare to stored canonical payload digest;
4. compare exact byte length;
5. if source bytes were supplied for migration, compare to original imported-file digest from M14 evidence.

Required result:

```text
reconstructed bytes == retained bytes
```

byte-for-byte.

## 7. Unknown type is not corruption

A payload with unknown/unsupported preview MIME/type may still be perfectly valid Evidence.

Certification distinguishes:

```text
byte integrity
preview support
file-type recognition
```

Only byte/inventory corruption blocks durability certification. Lack of preview support is a capability issue, not automatic data corruption.

## 8. Evidence link certification

For each migrated/relevant EvidenceLink:

- target Household entity exists;
- expected EvidenceItem exists;
- EvidencePayload exists only if bytes are retained;
- no duplicate logical link from rerun unless multiple imports are intentionally distinct provenance events;
- orphan scans report no unexplained orphaned payload/item/link.

## 9. Deduplication integrity

If two EvidenceItems share identical bytes, deduplication may point them at one EvidencePayload.

Certify:

```text
same bytes -> one payload allowed
multiple provenance items/links preserved
```

Do not deduplicate away import provenance.

Different bytes must never collide under identity except an impossible/handled digest-collision policy already owned by M8.

## 10. Snapshot source candidate

Take the same candidate Household that passed Phases 186-190.

Before snapshot, record:

- M15 run ID;
- Household state ref;
- both DB schema versions;
- DB file/inventory hashes as defined by M11;
- Evidence inventory digest/counts;
- current reconciliation result summary.

Then create a fresh M11 `.pfhhsnapshot` through production APIs.

## 11. Quiescence contract

Snapshot creation must use the Phase-151 Household Write Gate and the certified close/checkpoint/copy/reopen flow.

Do not directly copy live SQLite files while writers remain active.

The intended sequence remains conceptually:

```text
quiesce authoritative writers
-> checkpoint + close household.db
-> checkpoint + close household_evidence.db
-> copy stable files
-> reopen live DBs promptly
-> verify copied DBs/inventory
-> build manifest
-> encrypt portable snapshot
```

## 12. Snapshot manifest reconciliation

Validate that manifest/inventory facts correspond to the candidate state:

- both required DB members exist;
- schema/version compatibility recorded;
- exact DB hashes match copied bytes;
- Evidence inventory matches retained payload/chunk expectations;
- snapshot format/version is supported;
- no unexpected member replaces a required DB;
- manifest authentication/integrity is valid after decryption.

## 13. Encryption boundary

Portable snapshot uses the M11 encryption format:

```text
Argon2id-derived key
AES-256-GCM authenticated encryption
```

Phase 191 does not implement new crypto.

Certification verifies the production format rejects:

- wrong passphrase;
- modified ciphertext;
- modified authenticated header/metadata where protected by format;
- truncation;
- unsupported version.

Never downgrade failures to "try restore anyway".

## 14. Restore PREPARE

Use production restore staging:

```text
decrypt
authenticate
validate manifest
verify DB hashes
SQLite integrity checks
Evidence inventory checks
migrate private candidate copies if supported
```

PREPARE must not alter live canonical state.

A candidate that fails any required check never reaches COMMIT.

## 15. Restore COMMIT

Exercise coordinated replacement:

```text
close current DBs
move old pair aside
install candidate pair
open + verify
persist COMMITTED journal state
```

The durable journal determines which pair is authoritative across process death.

Before durable `COMMITTED`, recovery prefers old pair.
After `COMMITTED`, new pair is authoritative.

## 16. Post-restore financial certification

After successful restore, rerun or validate the M15 checks against the restored state.

Required result:

```text
all structural + financial checks from 186-190
remain PASS
```

The restore creates a new live state instance, so old report staleness semantics may require a new ReconciliationRun bound to the restored state even when content is identical.

Do not merely compare UI screenshots after restore.

## 17. Post-restore identity expectations

Canonical IDs inside the restored snapshot must be identical to those captured before snapshot.

Examples:

```text
AccountId stable
CategoryId stable
TransactionId stable
TransferPairId stable
MigrationSource/EntityMap identity stable
Evidence payload/item/link identity stable
```

Restore is not re-import.

## 18. Evidence post-restore byte equality

For every retained EvidencePayload:

```text
SHA256(before snapshot reconstruction)
=
SHA256(after restore reconstruction)
```

and lengths equal.

For selected test payloads, compare exact bytes directly.

## 19. Save Original certification

For retained Evidence:

- Android Save Original/Export path writes an exact copy where that capability exists;
- Windows Save Original writes an exact copy to user-selected destination;
- neither operation mutates Household/Evidence DBs;
- output SHA-256 equals EvidencePayload digest.

This is a copy/export action, not a move.

## 20. Windows read-only snapshot smoke

Open the newly created/restored-equivalent `.pfhhsnapshot` in the M13 Windows companion.

Verify:

```text
household.db READONLY + query_only
household_evidence.db READONLY + query_only
```

and representative browse/Evidence flows work.

Staged DB SHA-256 before/after Windows session must remain identical.

Phase 191 does not re-certify all Windows UI; it proves the recovery artifact remains consumable without mutation.

## 21. Corruption drills

Required fault/corruption cases include:

- household DB member modified;
- Evidence DB member modified;
- Evidence payload chunk modified;
- manifest hash modified;
- encrypted artifact truncated;
- wrong passphrase;
- one DB member missing;
- schema too new;
- SQLite integrity failure;
- Evidence inventory mismatch.

All must fail safely before live replacement or enter the already-defined recoverable state machine.

## 22. Process-death drills

Inject process death at least:

```text
before old pair moved
old pair moved / candidate not fully installed
candidate pair installed / COMMITTED not durable
COMMITTED durable / cleanup pending
```

On restart, M11 recovery must select the correct authoritative pair.

M15 financial truth must not end in mixed old/new databases.

## 23. Mixed-pair prohibition

Explicitly prove there is no normal state where:

```text
new household.db
+ old household_evidence.db
```

or the reverse becomes silently authoritative.

If no trustworthy whole pair exists:

```text
RECOVERY_REQUIRED
```

and financial writes remain disabled.

## 24. Backup passphrase versus app PIN

Restore/snapshot tests must retain the security distinction:

```text
App PIN != backup passphrase
```

Do not use app PIN as the portable encryption key.

Fresh authentication may guard destructive restore UI, but cryptographic decryption still uses the backup secret workflow.

## 25. SAF/Drive publication smoke

Where M12 is available, publish the newly certified encrypted snapshot through the Android Storage Access Framework document tree.

Verify publication path:

```text
temporary remote document
-> stream encrypted bytes
-> read back
-> exact SHA-256 verify
-> rename final
```

Remote publication failure must not invalidate local financial state or local snapshot integrity.

## 26. Reconciliation report families

Add typed checks:

```text
EVIDENCE_PROVENANCE
EVIDENCE_PAYLOAD_HASH
EVIDENCE_LINK_INTEGRITY
EVIDENCE_ORPHAN_SCAN
SNAPSHOT_MEMBER_HASH
SNAPSHOT_EVIDENCE_INVENTORY
SNAPSHOT_CRYPTO_AUTH
RESTORE_SQLITE_INTEGRITY
RESTORE_IDENTITY_PRESERVATION
RESTORE_FINANCIAL_RECONCILIATION
WINDOWS_READONLY_ARTIFACT
```

Phase 194 requires all applicable BLOCKING checks PASS.

## 27. Performance boundary

Use representative large Evidence and transaction fixtures.

Certification should detect regressions such as:

- loading entire large BLOB into memory unnecessarily;
- snapshot retaining duplicate payload bytes outside intended database copy;
- O(n^2) Evidence inventory verification;
- holding the Write Gate during encryption/upload longer than the M11 contract allows.

Financial writes should be quiesced only for the stable-copy window, not the whole encryption/publication duration.

## 28. Privacy and diagnostics

Reports may include:

```text
payload digest prefix/full digest locally
byte length
Evidence IDs
subject IDs
check IDs
```

Do not export private filenames, transaction descriptions or document content into crash telemetry.

Certification artifacts remain local/private unless the user intentionally exports them.

## 29. Automated tests

Required tests:

- retained payload reconstruct/hash exact;
- unknown MIME but valid bytes PASS integrity;
- source PHOTO metadata without bytes has no fake payload;
- dedup retains multiple EvidenceItems;
- orphan payload/link detection;
- valid snapshot round trip;
- wrong passphrase rejection;
- ciphertext tamper rejection;
- DB member tamper rejection;
- Evidence inventory mismatch rejection;
- process death at each restore journal boundary;
- no mixed DB pair becomes authoritative;
- post-restore canonical IDs identical;
- post-restore Phase 186-190 financial checks PASS;
- Windows staged DBs unchanged;
- SAF publication read-back hash equality.

## 30. Private-fixture gate

Using the migrated later reference candidate:

- both source PHOTO metadata rows have explicit supported outcomes;
- no empty/fake EvidencePayload exists for unavailable source bytes;
- any supplied photo bytes reconstruct byte-for-byte;
- fresh encrypted `.pfhhsnapshot` includes both databases and correct Evidence inventory;
- full restore into a controlled test installation succeeds;
- restored Household returns zero unexplained M15 financial delta;
- restored Evidence inventory/hashes match pre-snapshot truth;
- source MMBAK files remain untouched throughout.

## 31. Manual QA

1. create a fresh snapshot from the reconciled candidate;
2. inspect snapshot metadata/status;
3. restore it in a controlled test environment;
4. open Accounts, ledger, analytics and representative Evidence;
5. Save Original and verify file opens/bytes match;
6. open the same snapshot in Windows read-only companion;
7. perform one intentional wrong-passphrase attempt and one corrupt-snapshot test;
8. verify neither damages live state.

## 32. Completion checklist

- [ ] Evidence provenance and byte integrity are certified.
- [ ] Missing source photo bytes are represented honestly.
- [ ] Snapshot contains both DBs as one recovery unit.
- [ ] Crypto/authentication failures reject safely.
- [ ] Restore PREPARE cannot mutate live state.
- [ ] Journaled COMMIT survives process death without mixed pairs.
- [ ] Restored canonical IDs equal pre-snapshot IDs.
- [ ] Restored financial reconciliation returns PASS.
- [ ] Evidence hashes/inventory survive restore exactly.
- [ ] Windows consumes snapshot read-only without mutation.
- [ ] SAF publication preserves exact encrypted bytes when exercised.

## 33. Handoff

Phase 192 now moves from data/recovery correctness to **behavioral replacement parity**. It uses the certified financial/recovery candidate plus the Money Manager screenshot corpus to walk every workflow that matters to the user's daily operation and prove PFETL can accomplish the same job without weakening the architecture.
