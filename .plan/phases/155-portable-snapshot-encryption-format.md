# Phase 155 - Portable Snapshot Encryption Format

**Target release:** `v0.12.0`  
**Expected effort:** 12-16 focused hours  
**Previous:** Phase 154 - Evidence Inventory in Snapshot Manifest  
**Next:** Phase 156 - Snapshot Restore Staging and Validation  
**Risk:** Cryptographic format and long-term recoverability  
**Release result:** PFETL can stream a staged snapshot into one authenticated encrypted `.pfhhsnapshot` file without conflating the backup passphrase with the app PIN.

## 1. Outcome
Define and implement portable snapshot format version 1.

The format must be:

- self-describing enough to derive the decryption key;
- authenticated against header tampering;
- streaming and bounded-memory;
- deterministic in logical structure but use fresh random cryptographic salt/nonce every time;
- readable by future Android and Windows implementations;
- independent of Android Keystore once the passphrase is known.

## 2. Threat boundary
The encrypted snapshot protects portable/off-device backup confidentiality and integrity.

It does **not** change the M10 statement that live SQLite files are not SQLCipher-encrypted in B1.

## 3. Backup passphrase is not the PIN
Hard rule:

```text
app PIN != backup passphrase
```

Do not derive backup encryption from the low-entropy app PIN.

UI may explain that forgetting the backup passphrase makes encrypted snapshots unrecoverable unless the same secret is securely cached on an authorized device.

## 4. KDF decision
Use **Argon2id** for passphrase-to-key derivation.

At plan freeze, OWASP recommends Argon2id and gives a minimum mobile-practical baseline including `m=19456 KiB, t=2, p=1`. Do not hard-code that as eternally optimal; Phase 155 owns a target-device benchmark that may increase cost while retaining an explicit documented floor.

Initial policy:

```text
algorithm = ARGON2ID
memoryKiB >= 19456
iterations >= 2
parallelism = 1 unless benchmark justifies otherwise
output = 32 bytes
```

Target derivation should remain interactive on the supported Android device class, normally comfortably below one second.

## 5. Crypto dependency boundary
Use Bouncy Castle's lightweight Argon2 implementation behind a PFETL `BackupKeyDeriver` adapter if the Android compatibility gate passes.

At plan freeze, current stable Bouncy Castle Java is 1.87. Pin the exact dependency used by implementation and do not install/replace the Android platform JCA provider globally merely to access Argon2.

If the pinned artifact fails Android runtime/packaging tests, stop and amend this phase before substituting a different KDF library.

## 6. Encryption primitive
Use:

```text
AES-256-GCM
128-bit authentication tag
12-byte random nonce
```

via the platform JCA cipher implementation behind a small crypto adapter.

Every snapshot uses a cryptographically secure fresh nonce.

Because a fresh Argon2 salt also yields a fresh encryption key for the same passphrase, both salt and nonce are unique per snapshot.

## 7. Container header
Define a small binary/versioned header outside ciphertext containing only what is required to parse/decrypt/list the file:

```text
magic = PFHHSNAP
containerVersion
snapshotId
createdAtEpochMillis
kdfAlgorithm
kdfMemoryKiB
kdfIterations
kdfParallelism
saltLength + salt
cipherAlgorithm
nonceLength + nonce
tagBits
headerLength / reserved fields as required
```

Do not include account names, database hashes, evidence counts or other manifest contents outside encryption.

## 8. Header authentication
The exact encoded header bytes are supplied to AES-GCM as **Additional Authenticated Data (AAD)**.

Therefore changing:

- snapshot ID;
- timestamp;
- KDF parameters;
- salt;
- nonce;
- version;

causes authentication failure rather than being silently accepted.

## 9. Plaintext package
The authenticated ciphertext contains one streaming ZIP payload with an exact entry allowlist:

```text
manifest.json
household.db
household_evidence.db
```

No extra arbitrary files in B1.

The manifest remains encrypted.

## 10. Compression policy
Use ZIP primarily as a streaming package container, not as a promise of compression.

Database/evidence contents may already be poorly compressible. Compression level must be chosen to avoid excessive Android CPU/battery cost. `STORED` or low-cost DEFLATE is acceptable after benchmark.

The logical entry names and safety rules are authoritative; compression ratio is not.

## 11. Snapshot file lifecycle
Write to:

```text
<snapshot-name>.pfhhsnapshot.part
```

inside app-private staging.

Only after:

```text
ZIP finalized
AES-GCM doFinal succeeds
stream flushed
file fsynced where supported
header/file sanity reread succeeds
```

rename atomically within the same directory to:

```text
<snapshot-name>.pfhhsnapshot
```

A `.part` file is never a valid backup.

## 12. File naming
Use privacy-safe names based on timestamp/snapshot ID, for example:

```text
pfetl-household-20261203T073015Z-<short-id>.pfhhsnapshot
```

Do not include Account names, household names or financial amounts.

## 13. Streaming writer
The writer pipeline is:

```text
staged file input streams
-> ZipOutputStream / package writer
-> CipherOutputStream or explicit Cipher.update chunks
-> buffered file output
```

No complete ZIP or database is held in RAM.

Prefer explicit cipher finalization handling so authentication/tag write failures cannot be lost in `close()` ambiguity.

## 14. Wrong-passphrase semantics
AES-GCM authentication failure is the final authority during decrypt.

Do not store a plaintext passphrase verifier alongside the snapshot because that creates a separate offline guessing oracle.

Restore may report a combined safe message:

```text
Unable to decrypt snapshot. Passphrase is incorrect or the file is damaged.
```

Internally keep typed cause where crypto APIs allow it without exposing secret details.

## 15. Passphrase input handling
Use a dedicated secret type and avoid long-lived immutable `String` storage where practical.

- capture into controlled UI state;
- convert to `CharArray`/bytes only at derivation boundary;
- zero mutable buffers best-effort after use;
- never log length/content;
- never put passphrase in SavedState, navigation arguments or diagnostics.

## 16. Optional Android cached backup secret
Establish an optional `BackupSecretStore` using the Phase-147 Keystore-protected secret primitive.

The cache is device-local and exists only to enable future unattended backup publication.

Rules:

- opt-in only;
- never store plaintext passphrase in DataStore;
- Keystore-wrapped/protected secret only;
- Complete Reset removes it;
- changing backup passphrase replaces it only after a successful test derivation/encryption flow;
- M11 does not yet schedule Drive backup.

## 17. Container reader boundary
Implement one strict header reader shared conceptually with future Windows:

```text
PortableSnapshotHeaderReader
```

It validates magic, lengths, supported version, bounded KDF parameters and nonce/salt lengths **before** allocating based on attacker-controlled values.

## 18. KDF abuse bounds
A hostile snapshot may claim absurd Argon2 parameters.

Reader enforces safe upper bounds before derivation, for example a device-policy maximum memory/iterations.

Unsupported/excessive parameters return:

```text
SnapshotKdfParametersUnsupported
```

rather than attempting a multi-gigabyte allocation.

## 19. Format parser safety
Header parsing rejects:

- truncated header;
- duplicate/invalid fields;
- impossible lengths;
- unsupported container version;
- unknown required crypto algorithm;
- all-zero/invalid nonce length;
- salt outside allowed range.

## 20. Final encrypted-file descriptor
Return:

```text
PortableSnapshotArtifact(
    snapshotId,
    createdAt,
    path,
    byteSize,
    containerVersion,
)
```

Do not expose the derived encryption key.

## 21. Cleanup
After successful encrypted finalization:

- delete plaintext staged manifest and DB copies;
- delete package temp files;
- keep only the finalized encrypted snapshot in the managed backup handoff location.

On failure/cancel:

- remove `.part`;
- remove plaintext staging after safe live DB reopen already occurred;
- clear secret buffers best-effort.

## 22. Target package ownership
Create approximately:

```text
shared/.../feature/backup/domain/PortableSnapshotHeader.kt
shared/.../feature/backup/domain/PortableSnapshotArtifact.kt
shared/.../feature/backup/crypto/BackupKeyDeriver.kt
shared/.../feature/backup/crypto/Argon2idBackupKeyDeriver.kt
shared/.../feature/backup/crypto/SnapshotAeadCipher.kt
shared/.../feature/backup/application/EncryptPortableSnapshot.kt
androidApp/.../backup/AndroidBackupSecretStore.kt
```

## 23. Explicitly do not modify
Do not:

- use app PIN as backup key;
- implement Drive upload;
- implement Windows DPAPI cache;
- expose decrypted manifest outside app-private staging;
- add multiple crypto suites to B1 UI;
- make algorithm selectable by user.

## 24. Crypto known-answer tests
Use fixed test vectors for:

- Argon2id derivation adapter;
- header encode/decode;
- AES-GCM encrypt/decrypt with AAD;
- AAD bit flip failure;
- ciphertext bit flip failure;
- tag bit flip failure;
- wrong passphrase failure.

Do not use production random values for deterministic unit vectors.

## 25. Format round-trip tests
Generate a staged pair, encrypt, decrypt to isolated temp and prove exact SHA-256 equality for:

```text
manifest.json
household.db
household_evidence.db
```

Use multiple payload sizes including chunk-boundary cases.

## 26. Android compatibility/performance gate
On target Android device:

- pin and load crypto dependency;
- derive Argon2id key repeatedly;
- record median/p95 latency and peak memory;
- encrypt/decrypt at least 100MB synthetic snapshot;
- verify no main-thread work/ANR;
- verify heap does not scale with snapshot size.

If parameters are too slow/high-memory, adjust **within documented policy** and record the chosen values in code/tests.

## 27. Security tests
Verify:

- two snapshots with same passphrase have different salt/nonce/ciphertext;
- header tamper fails authentication;
- manifest strings are not discoverable by plaintext search in `.pfhhsnapshot`;
- passphrase fixture marker absent from logs/temp/index files;
- `.part` files never appear in valid backup listing.

## 28. Completion checklist
- [ ] Argon2id is the B1 backup KDF;
- [ ] AES-256-GCM with authenticated header is implemented;
- [ ] backup passphrase is distinct from PIN;
- [ ] strict bounded header parser exists;
- [ ] streaming package/encryption is bounded-memory;
- [ ] final rename happens only after authentication tag/finalization;
- [ ] optional cached secret is Keystore-protected;
- [ ] Complete Reset cleanup integrates cached secret;
- [ ] tamper/wrong-passphrase tests fail closed;
- [ ] Android KDF/encryption benchmark passes.

## 29. Handoff to Phase 156
Phase 156 must treat `.pfhhsnapshot` as hostile input: parse the bounded header, derive/decrypt into app-private staging, verify GCM authentication, enforce the exact package allowlist, validate the manifest and original DB hashes, then construct a current-schema restore candidate without changing either live database.
