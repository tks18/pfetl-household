# Phase 166 - Windows Snapshot Acquisition, Decryption and Staging

**Target release:** `v0.14.0`  
**Expected effort:** 12-16 focused hours  
**Previous:** Phase 165 - Windows Structural Read-Only Enforcement  
**Next:** Phase 167 - Premium Windows Navigation and Layout Shell  
**Risk:** Secret handling + untrusted snapshot preparation  
**Release result:** Windows can safely open a valid `.pfhhsnapshot` into private staged read-only databases without mutating the source snapshot or exposing plaintext databases outside controlled local staging.

## 1. Outcome
Build the only Windows entry path for Household data:

```text
user selects finalized .pfhhsnapshot
→ parse/authenticate encrypted container
→ obtain backup passphrase
→ decrypt into user-private staging
→ validate manifest + database hashes + SQLite integrity
→ optionally prepare supported older schema on private candidate copies
→ open Phase-165 read-only session
```

Windows never opens Android live databases directly.

## 2. Source authority
Reuse M11 contracts rather than creating a desktop backup format:

- Phase 153 snapshot manifest;
- Phase 154 Evidence inventory;
- Phase 155 encrypted container/header/KDF/AES-GCM;
- Phase 156 restore preparation safety rules where applicable;
- Phase 158 hostile/corrupt snapshot taxonomy.

Desktop is a **consumer** of M11 snapshots, not a second snapshot implementation.

## 3. Acquisition sources
B1 accepts local filesystem paths selected by the user.

That naturally includes files available through:

- local disk;
- Downloads/Documents;
- a user-managed Google Drive for Desktop synchronized folder;
- other normal Windows filesystem providers.

Do not integrate Google Drive REST/OAuth into Windows M13.

## 4. File chooser contract
Use a Windows/JVM file-picker adapter behind a desktop platform contract.

Filter for:

```text
*.pfhhsnapshot
```

but still validate magic/container structure after selection. File extension alone proves nothing.

The picker returns a path handle to application logic; Compose does not decrypt files directly.

## 5. Source file immutability
The selected `.pfhhsnapshot` is read-only input.

Before and after preparation record:

```text
source byte size
source SHA-256
```

They must remain identical.

No in-place migration, re-encryption or metadata modification is permitted.

## 6. Staging root
Use a user-private application directory, conceptually:

```text
%LOCALAPPDATA%/PFETL Household/snapshot-staging/
```

Each preparation attempt receives an unpredictable/session-scoped child directory.

Do not stage under:

- current working directory;
- Desktop;
- Downloads;
- repository checkout;
- globally shared `%TEMP%` without an app-owned private subdirectory.

## 7. Staging permissions
On Windows/NTFS, best-effort restrict the staging directory to the current user.

At minimum:

- inherit from user-private LocalAppData;
- do not intentionally broaden ACLs;
- never use world-writable/shared paths;
- fail safely if directory creation or permission assumptions cannot be satisfied.

Phase 172 performs the security certification.

## 8. Passphrase input
Backup passphrase is distinct from any Windows login/PIN concept.

UI rules:

- masked by default;
- paste allowed;
- reveal only by deliberate press-and-hold/toggle;
- never logged;
- never stored in Compose state longer than required;
- char/byte buffers cleared on best effort after use.

## 9. Optional passphrase cache
B1 may offer:

```text
Remember backup passphrase on this Windows account
```

Implementation candidate:

```text
Windows DPAPI current-user protection
```

JNA exposes `CryptProtectData` / `CryptUnprotectData`; use user-scoped protection, not machine-wide protection.

Do not use `CRYPTPROTECT_LOCAL_MACHINE` for this secret.

## 10. DPAPI storage contract
Persist only:

```text
protected ciphertext blob
format/version metadata
optional snapshot-family identity metadata
```

outside Household databases.

Never persist plaintext passphrase.

If DPAPI unprotect fails:

```text
clear cached-secret record
→ ask user for passphrase
```

Do not lock the user out of opening snapshots.

## 11. Windows Hello is conditional
Do not make `UserConsentVerifier`/Windows Hello a release dependency in this phase.

Only add it later if a dedicated JVM-native spike proves:

- stable invocation;
- correct cancellation/background behavior;
- supported Windows 10+ behavior;
- packaging compatibility;
- no secret exposure.

B1 security remains DPAPI + explicit passphrase input.

## 12. Container parsing
Reuse the Phase-155 versioned container parser.

Before expensive KDF work validate bounded public header fields:

```text
magic
container version
algorithm IDs
KDF parameter ranges
salt length
nonce length
tag length
```

Reject hostile absurd Argon2 parameters before allocation.

## 13. Streaming decryption
Decrypt with bounded memory directly into an app-private package/staging stream.

Forbidden:

```text
Files.readAllBytes(snapshot)
ByteArray(snapshotSize)
whole decrypted ZIP in memory
```

AES-GCM authentication must complete successfully before staged contents are considered valid.

## 14. Safe archive extraction
Apply the Phase-156 archive rules:

- no path traversal;
- no absolute paths;
- no duplicate required entries;
- bounded entry count;
- bounded expanded size;
- required manifest + two DBs only according to format contract;
- no executable side effects.

## 15. Manifest/hash verification
After authenticated extraction verify:

```text
manifest format/schema support
household.db exact size/hash
evidence.db exact size/hash
SnapshotId/header consistency
```

Hash mismatch means failure before any viewer session opens.

## 16. SQLite integrity verification
Run the same integrity checks on both staged DBs:

```sql
PRAGMA quick_check;
PRAGMA integrity_check;
PRAGMA foreign_key_check;
PRAGMA user_version;
```

The validation connection used here may be infrastructure-owned, but after preparation the active viewer connections are Phase-165 read-only connections.

## 17. Evidence inventory verification
Recompute/validate the Phase-154 evidence inventory digest and declared health state.

A manifest-declared `DEGRADED` Evidence universe may still be opened with a prominent diagnosed state if the SQLite DB itself is healthy.

Unexpected inventory mismatch is corruption and blocks opening.

## 18. Schema compatibility
Classify each DB pair:

```text
CURRENT
SUPPORTED_OLDER
TOO_OLD
NEWER_THAN_DESKTOP
UNKNOWN
```

`NEWER_THAN_DESKTOP` fails safely and tells the user to update the Windows companion.

## 19. Supported older schema preparation
If the roadmap/current release explicitly supports an older schema:

```text
raw verified extraction
→ copy to private candidate/
→ migrate candidate only
→ integrity-check candidate
→ open candidate read-only
```

Never migrate the source `.pfhhsnapshot` or the raw verified extraction.

Migration here is snapshot preparation infrastructure, not Household user mutation.

## 20. Session directory lifecycle
Conceptually:

```text
staging/<session>/
  raw/
  candidate/   # only if needed
  preview/     # later phases, bounded temp
  state.json   # non-sensitive cleanup/session metadata if useful
```

On normal session close, delete plaintext database staging.

On process crash, startup reconciliation deletes abandoned plaintext staging before opening another snapshot, subject to any debug/test override that never ships enabled.

## 21. No plaintext retention by default
The companion does not maintain an unencrypted long-term local database cache in B1.

Every normal launch reopens a chosen snapshot or optionally a recent snapshot path and decrypts it again.

This avoids inventing a second at-rest database security problem.

## 22. Recent snapshot path privacy
If the desktop stores a recent snapshot path for convenience:

- treat it as private device metadata;
- never include it in logs/diagnostics unnecessarily;
- clear if the path no longer resolves;
- allow user to disable/clear recent-file history.

Do not store decrypted staging paths as durable recent items.

## 23. Stale-source behavior
Once a snapshot has been fully staged and opened read-only, deletion/movement of the encrypted source file does not invalidate the active session.

The session owns its staged copy until close.

## 24. Concurrent open behavior
Only one active snapshot session is required in B1.

Opening a second snapshot:

```text
prompt/close current session
→ wipe staging
→ prepare new snapshot
```

Do not keep multiple decrypted Household snapshots open simultaneously unless the plan is amended.

## 25. Failure taxonomy
Typed failures include:

```text
SnapshotNotFound
UnsupportedContainerVersion
UnsafeKdfParameters
WrongPassphraseOrAuthenticationFailed
UnsafeArchive
ManifestMismatch
DatabaseHashMismatch
DatabaseIntegrityFailure
EvidenceInventoryMismatch
UnsupportedSchema
DpapiUnavailable
StagingIoFailure
```

UI copy must not reveal sensitive raw paths unless the user explicitly requests diagnostic detail.

## 26. Expected blast radius

```text
desktopApp/.../snapshot/
desktopApp/.../security/
desktopApp/.../di/
desktopApp/.../platform/filepicker/
shared/.../backup/   # reuse/adapters only where necessary
```

Do not alter M11 encrypted format merely for desktop convenience.

## 27. Automated tests
At minimum:

1. valid current snapshot opens;
2. wrong passphrase fails without plaintext DB exposure;
3. tampered header fails;
4. tampered ciphertext/tag fails;
5. path-traversal archive rejected;
6. hash mismatch rejected;
7. SQLite corruption rejected;
8. Evidence inventory mismatch rejected;
9. `DEGRADED` evidence opens with diagnosed state when expected;
10. newer schema rejected;
11. supported older schema migrates candidate copy only;
12. source snapshot SHA-256 unchanged;
13. no whole-snapshot memory buffering;
14. plaintext staging removed on close;
15. abandoned staging removed on next start;
16. DPAPI round-trip works for current user on Windows;
17. DPAPI failure falls back to passphrase prompt;
18. active session uses Phase-165 read-only connections.

## 28. Manual QA
On Windows 10+ x64:

- open a healthy synthetic snapshot;
- open a large-evidence snapshot;
- type wrong passphrase then correct passphrase;
- enable/disable remembered secret;
- restart app and verify DPAPI cache behavior;
- move source snapshot after session opens;
- kill process during preparation and relaunch;
- inspect LocalAppData for abandoned plaintext files;
- verify source `.pfhhsnapshot` bytes unchanged.

## 29. Non-goals
Do not implement:

- Google Drive API;
- auto-sync/watch folder;
- live Android DB mounting;
- snapshot restore into Android;
- Windows mutation;
- Windows Hello unless separate spike passes;
- permanent decrypted cache.

## 30. Completion checklist
- [ ] Snapshot chooser is platform-isolated.
- [ ] Valid encrypted snapshot stages with bounded memory.
- [ ] Source snapshot remains byte-identical.
- [ ] Manifest/hash/SQLite/evidence checks pass before open.
- [ ] Unsupported/corrupt snapshots fail before active session.
- [ ] Optional DPAPI cache stores no plaintext secret.
- [ ] Plaintext staging is private and cleaned after close/crash.
- [ ] Active DBs open through Phase-165 read-only session.
- [ ] Windows 10+ x64 manual QA passes.
- [ ] Repository is green and committable.

## 31. Handoff to Phase 167
Phase 167 may now build a premium desktop shell around one validated, structurally read-only active snapshot session.
