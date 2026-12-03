# Phase 160 - Large Evidence Snapshot and Recovery Performance Gate

**Target release:** `v0.12.0`  
**Expected effort:** 14-20 focused hours  
**Previous:** Phase 159 - Local Backup, Restore and Retention Experience  
**Next:** Phase 161 - Google Drive Authorization and Backup Folder Contract  
**Risk:** Milestone durability/performance certification gate  
**Release result:** `v0.12.0` only after coordinated snapshot, encryption, restore, evidence recovery and failure behavior pass at realistic large-data scale.

## 1. Outcome
Certify M11 as a recovery system, not merely a backup button.

No mandatory durability assertion may be waived for release.

The gate must prove:

```text
one logical recovery unit
bounded memory
exact database/evidence integrity
encrypted portable snapshots
safe restore migration
crash-safe two-file replacement
usable Android operator flow
```

## 2. Synthetic certification corpus
Never use the user's private databases.

Build deterministic synthetic data containing at minimum:

- 100 Accounts across groups/currencies;
- 100k+ TransactionRecords;
- transfers/cards/installments/automation/budgets/notes/settings;
- 10k+ EvidenceItems;
- thousands of EvidencePayloads;
- duplicate/shared payloads;
- unlinked items;
- multiple MIME types;
- large payloads crossing 1 MiB evidence chunk boundaries;
- known DEGRADED evidence fixture separately from HEALTHY corpus.

## 3. Large evidence tiers
Run at least:

```text
small:    ~100 MB evidence DB
medium:   ~1 GB evidence DB where target/emulator storage permits
stress:   largest practical generated corpus for CI/device lab without private data
```

If CI cannot host 1GB on every run, keep a nightly/manual performance profile plus smaller mandatory PR gate.

## 4. Exact pre-snapshot oracle
Before backup record independent oracle values:

```text
household DB SHA-256 at staged acquisition point
evidence DB SHA-256 at staged acquisition point
canonical evidence inventory digest
payload count/bytes
item count
link count
selected financial fingerprints
selected Account balances
selected transaction/transfer identities
```

The oracle is generated independently from snapshot manifest code where practical.

## 5. Acquisition correctness gate
During snapshot acquisition, create a transaction immediately **after live drivers reopen**.

Prove:

```text
new post-acquisition transaction exists live
new transaction absent from staged snapshot
```

This certifies a crisp snapshot point rather than an accidentally moving copy.

## 6. Write-quiescence gate
With deliberately slowed writers:

- active transaction write;
- active evidence import;
- automation materialization;

request backup and prove:

```text
new writes do not slip through drain
existing write finishes safely
backup waits/timeout according to policy
writes resume after maintenance
```

## 7. Live downtime measurement
Measure from driver-close start through successful live reopen.

Record median/p95 for data tiers and target device.

There is no vanity single-number SLA, but regressions must be tracked and user-visible maintenance must remain responsive. If large evidence copy makes downtime operationally unacceptable, M11 must be redesigned before release rather than hiding the delay.

## 8. Memory gate
Measure peak heap during:

```text
DB copy
DB hashing
Evidence inventory
ZIP packaging
Argon2 derivation
AES-GCM encryption
decryption
ZIP extraction
candidate migration
Save Copy
```

Heap growth must remain bounded by buffers/crypto/KDF policy, not snapshot size.

Forbidden evidence:

```text
1GB snapshot -> near-1GB heap growth
```

## 9. Argon2 gate
On supported physical Android target:

- record chosen parameters;
- record median/p95 derivation latency;
- record peak memory;
- ensure derivation off main thread;
- verify same header parameters decrypt deterministically across process restart;
- verify unsafe hostile KDF parameters are rejected before allocation.

## 10. Encryption throughput gate
For 100MB and large tier, record:

```text
plaintext bytes
ciphertext bytes
encrypt duration
decrypt duration
throughput
```

Do not lower security parameters merely to win throughput numbers without amending Phase 155.

## 11. Ciphertext confidentiality smoke
Search finalized `.pfhhsnapshot` bytes for distinctive fixture strings from:

```text
Account names
payees
Daily Notes
evidence filenames
manifest JSON field values that should be encrypted
```

They must not appear as plaintext beyond intentionally public header fields.

## 12. Full healthy restore oracle
On a clean application data location:

```text
restore snapshot
```

Then prove:

- current schemas;
- all protected identities preserved;
- selected balances match oracle;
- transfer/card/budget semantics match;
- evidence payload/item/link counts match;
- Evidence inventory digest matches;
- every sampled EvidencePayload reconstructs exact SHA-256;
- large payload reconstructs byte-for-byte after original source is absent.

## 13. Byte-for-byte evidence proof
This is mandatory:

```text
import synthetic document
record original SHA-256
delete original source
snapshot
wipe/clean app data
restore
reconstruct evidence
SHA-256 == original
```

Run for image, PDF/text-like bytes and large binary payload.

## 14. Supported older-schema restore
Keep a synthetic snapshot fixture from the immediately supported older schema boundary.

Restore through Phase-156 candidate migrations and prove:

```text
canonical financial identities preserved
canonical evidence payload universe preserved
current schema reached
```

## 15. Newer-schema rejection
Construct/header fixture with unsupported newer schema and prove it fails during prepare before maintenance/live replacement.

## 16. Corruption gate
Automate all major Phase-158 corruptions and prove zero live mutation for pre-commit failures.

At minimum:

```text
header tamper
wrong passphrase
ciphertext tamper
truncation
manifest tamper
DB hash mismatch
SQLite corruption
evidence inventory mismatch
unsafe ZIP entry
```

## 17. Replacement crash matrix
For every durable Phase-157 state, simulate process death then cold-start recovery.

Oracle after restart must be exactly:

```text
OLD pair
or
NEW pair only after COMMITTED
```

No hybrid accepted.

## 18. Rollback failure gate
Inject a failure during candidate installation and another during rollback.

If the old pair cannot be safely restored, verify:

```text
RECOVERY_REQUIRED
normal writers disabled
sanitized diagnostics available
valid backup can still be selected for recovery
```

Never limp into normal UI.

## 19. Low-disk gate
Fill test storage to trigger ENOSPC during:

- acquisition copy;
- encryption output;
- restore extraction;
- candidate migration;
- replacement rollback-space requirement.

Verify source backup and canonical live pair remain safe.

## 20. Local retention gate
Create > retention-count managed backups with HEALTHY/DEGRADED mix.

Verify exact policy and confirm at least one recent healthy fallback is retained where specified.

External SAF copies must be untouched.

## 21. Activity/process lifecycle gate
While Backup Now runs:

```text
rotate/recreate Activity
background/foreground
screen off/on
```

Operation must not duplicate.

Then force-stop during non-destructive packaging and prove startup cleanup removes abandoned plaintext/`.part` safely.

## 22. Security gate
Prove:

- snapshot passphrase never equals/derives from app PIN automatically;
- cached secret is Keystore-protected;
- Complete Reset deletes cached secret;
- Recents/screenshots obey M10 policy during restore summary;
- logs/diagnostics contain no passphrase/private fixture strings;
- fresh auth required immediately before restore commit.

## 23. Restore device-preference gate
Fingerprint Android device preferences/security config before restore.

After successful Household restore:

```text
device preferences unchanged
PIN/biometric enrollment unchanged
Household/domain settings restored from snapshot
```

This proves the M9 ownership boundary survives recovery.

## 24. Performance baseline artifact
Persist benchmark results in test/build artifacts, not the runtime app, including:

```text
corpus size
DB sizes
snapshot output size
live downtime
hash/inventory time
KDF time
encrypt/decrypt throughput
prepare time
commit downtime
peak heap
```

Future releases compare regressions against this baseline.

## 25. Static architecture audit
Search production code for prohibited patterns:

```text
copy live DB without write gate
copy -wal as snapshot strategy
readAllBytes(snapshot/db)
ByteArray(snapshotSize)
app PIN used as backup secret
plaintext passphrase in DataStore/SavedState
restore replacing one DB only
old rollback DB deleted before COMMITTED
Compose directly renaming DB files
Drive APIs in M11 package
```

Every hit must be removed or explicitly proven safe.

## 26. Release gate matrix
`v0.12.0` requires PASS for:

| Gate | Required |
|---|---|
| writer drain/quiescence | PASS |
| stable two-DB acquisition | PASS |
| SQLite integrity + hashes | PASS |
| evidence inventory | PASS |
| Argon2/AES-GCM format | PASS |
| hostile restore prepare | PASS |
| current-schema restore | PASS |
| supported-old migration restore | PASS |
| two-DB replacement rollback | PASS |
| crash recovery journal | PASS |
| large evidence memory | PASS |
| exact evidence reconstruction | PASS |
| low disk/corruption drills | PASS |
| Android Backup/Restore UX | PASS |
| security/privacy | PASS |

No mandatory row may be waived.

## 27. Completion checklist
- [ ] synthetic large corpus exists;
- [ ] acquisition point is exact;
- [ ] write quiescence race tests pass;
- [ ] memory remains bounded;
- [ ] crypto performance/security gate passes;
- [ ] healthy restore exactly reconciles;
- [ ] original evidence source deletion proof passes;
- [ ] older supported schema migrates safely;
- [ ] corrupt/newer snapshots fail before live replacement;
- [ ] every replacement crash state converges;
- [ ] recovery-required mode works when rollback cannot recover;
- [ ] low-disk/retention/security tests pass;
- [ ] architecture static audit has no unexplained prohibited patterns;
- [ ] `v0.12.0` release matrix is fully green.

## 28. Handoff to Phase 161
M11 now owns creation, local storage and recovery of finalized encrypted `.pfhhsnapshot` files. Phase 161 may treat those finalized artifacts as the **only** uploadable backup unit and add Google Drive authorization/folder distribution without mounting Drive as a live database or changing snapshot cryptography.
