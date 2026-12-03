# Phase 159 - Local Backup, Restore and Retention Experience

**Target release:** `v0.12.0`  
**Expected effort:** 10-14 focused hours  
**Previous:** Phase 158 - Recovery Hardening and Corruption Drills  
**Next:** Phase 160 - Large Evidence Snapshot and Recovery Performance Gate  
**Risk:** User-facing destructive workflow and secret usability  
**Release result:** Android exposes reliable encrypted local Backup/Restore with managed retention and SAF interoperability while all durability/security logic remains in M11 services.

## 1. Outcome
Build the operator experience for M11.

The UI orchestrates certified use cases. It does not know how to checkpoint SQLite, derive Argon2 keys, parse ZIPs or replace DB files.

## 2. Backup surfaces
Under More / Backup & Restore provide:

```text
Backup Now
Local Backups
Restore from File
Backup Passphrase / Remember on this device
Retention
```

Google Drive appears only after M12 and must not be faked in this phase.

## 3. App-managed backup store
Finalized local snapshots live in an app-private managed directory:

```text
files/backups/
    *.pfhhsnapshot
```

Only finalized encrypted files appear in history.

Plaintext staging never lives there.

## 4. Local backup index
Maintain a small device-local index for fast listing, for example:

```text
snapshotId
createdAt
fileName
byteSize
status
lastValidationResult
```

This index is **not recovery authority**. The snapshot header/file is authoritative.

If index is lost, rebuild entries by scanning finalized files and parsing safe headers. Do not require decryption merely to show timestamp/size.

## 5. Header privacy decision
Phase 155 header may expose only minimal non-financial listing metadata:

```text
snapshotId
createdAt
format/KDF/crypto metadata
```

No evidence counts, DB hashes, Account names or amounts.

## 6. Backup passphrase enrollment
First Backup Now without cached backup secret presents:

```text
Create backup passphrase
Confirm passphrase
Explain this is separate from app PIN
Explain recovery consequence if forgotten
Remember securely on this device [optional]
```

Do not impose arbitrary complexity composition rules. Enforce a reasonable minimum length and allow password-manager-friendly long passphrases.

## 7. Existing passphrase flow
If a protected cached secret exists, Backup Now can run without retyping after normal app unlock/fresh-auth policy as product defines.

Provide an action to:

```text
Forget cached backup secret
Change backup passphrase for future snapshots
```

Changing passphrase does **not** re-encrypt old snapshots. Old snapshots remain decryptable with the old passphrase.

The UI must say this clearly.

## 8. Backup Now sequence
ViewModel calls one orchestration use case:

```text
create snapshot acquisition
build/verify manifest + evidence inventory
encrypt portable snapshot
move finalized file into managed store
update local index
apply retention
```

UI observes typed progress.

No Compose code runs file/crypto operations.

## 9. Progress states
Render meaningful phases:

```text
Waiting for current changes
Preparing databases
Verifying snapshot
Encrypting backup
Saving backup
Complete
```

Where byte progress is available, show it. Avoid fake percentages across unknown-duration phases.

## 10. Degraded evidence warning
If Phase 154 reports DEGRADED:

- Backup Now may still finalize after explicit warning/confirmation;
- history badge shows `Evidence needs attention`;
- do not label it Healthy;
- retention must not automatically discard the most recent known-healthy snapshot solely because a degraded newer snapshot exists without product-aware policy.

## 11. Retention policy
Retention applies **only to app-managed local backups**.

Typed B1 options:

```text
Keep latest 3
Keep latest 7   # default
Keep latest 14
Keep latest 30
Keep all
```

Do not delete snapshots the user exported through SAF.

## 12. Healthy-backup safety
Retention chooses candidates oldest-first but must preserve at least one most recent HEALTHY snapshot when the newest backup is DEGRADED, where health metadata is known.

If health metadata is unavailable, err on preservation rather than aggressive deletion.

## 13. Save a copy
Any managed local backup can be exported through Android SAF `CreateDocument` as `.pfhhsnapshot`.

The output is already encrypted; export streams bytes without decrypting/re-encrypting.

On cancel/failure, managed source remains untouched.

## 14. Restore from managed backup
Selecting a managed backup:

1. show header timestamp/size/status;
2. request backup passphrase if not securely available;
3. call Phase-156 prepare;
4. show validated restore summary;
5. warn if migration/degraded evidence;
6. require fresh app auth immediately before commit;
7. call Phase-157 commit;
8. on success clear navigation/security session and restart/recompose cleanly.

## 15. Restore from external file
Use Android SAF/OpenDocument for `.pfhhsnapshot`.

Take persistable permission only when actually useful; otherwise copy source into app-private encrypted staging for the operation.

Do not request broad storage permission.

The external source file is never modified.

## 16. Passphrase UX on restore
Wrong passphrase and damaged ciphertext intentionally share a privacy-safe message where crypto cannot distinguish safely:

```text
Could not decrypt this snapshot. Check the passphrase or choose another backup.
```

Throttle is not the same as app PIN throttle, but avoid unbounded rapid expensive Argon2 attempts on main thread. Serialize derivations and keep UI responsive.

## 17. Restore confirmation
After candidate validation, confirmation shows only safe summary:

```text
Snapshot date
Created by app version
Migration required
Evidence health
This will replace current household data
```

Require explicit destructive confirmation plus M10 fresh auth.

## 18. Current-state safety copy
Do **not** silently create an extra backup immediately before every restore unless the user/product explicitly chooses it, because that can fail for storage/passphrase reasons and complicate semantics.

Instead Phase 157 already retains the old database pair during commit rollback. The user may optionally tap `Backup current household first` before restore as a separate visible operation.

## 19. Backup deletion
Deleting a managed backup is explicit and only deletes the encrypted snapshot + index entry.

It never touches live databases or external copies.

Require normal confirmation; fresh auth is optional product policy, not required by M10 unless classified sensitive later.

## 20. History row model
Each row displays:

```text
created date/time
file size
health/status if known
format/app version if available
```

No Account/transaction summaries.

Actions:

```text
Restore
Save copy
Delete
Validate (optional if useful)
```

## 21. Manual validation action
A `Validate` action may parse header, decrypt with passphrase, verify manifest/hash/inventory without committing restore.

If implemented, reuse Phase-156 preparation and discard candidate afterward. Do not build a separate validator.

## 22. Backgrounding
Backup creation may continue in foreground service/WorkManager only if the current Android product architecture and OS rules require it for long files. Do not introduce a foreground service unless profiling shows operations can outlive normal Activity scope materially.

At minimum, ViewModel recreation must reconnect to application-scope backup job state rather than start duplicate backups.

## 23. Single active operation
Only one maintenance-class backup/restore operation may be active at a time.

Attempting another gives a typed busy state.

Do not queue two restores.

## 24. Notification privacy
If long backup operation uses notification:

```text
Creating PFETL Household backup
```

is sufficient.

Do not show snapshot passphrase, Account names, amounts or evidence filenames.

## 25. Accessibility
Backup/restore experience must support:

- TalkBack labels for destructive buttons;
- large font without hiding warnings;
- non-color-only HEALTHY/DEGRADED distinction;
- clear progress announcements without spamming each byte update;
- confirmation buttons with explicit action names.

## 26. Error mapping
Present actionable messages for:

```text
not enough storage
backup busy with current write
snapshot creation failed
backup file damaged
unsupported newer snapshot
wrong passphrase/damaged encryption
restore validation failed
previous household restored after commit failure
recovery required
```

Do not surface raw SQLite/crypto exception text.

## 27. Target files
Create approximately:

```text
androidApp/.../backup/BackupRestoreRoute.kt
androidApp/.../backup/BackupRestoreViewModel.kt
androidApp/.../backup/LocalBackupHistoryScreen.kt
androidApp/.../backup/BackupPassphraseSheet.kt
androidApp/.../backup/RestoreConfirmationSheet.kt
androidApp/.../backup/AndroidLocalBackupStore.kt
shared/.../feature/backup/application/CreateLocalBackup.kt
shared/.../feature/backup/application/PrepareAndCommitRestore.kt
shared/.../feature/backup/domain/LocalBackupRetentionPolicy.kt
```

## 28. Explicitly do not modify
Do not add:

- Google OAuth/Drive;
- scheduled daily backup;
- Windows UI;
- Money Manager import;
- cloud sync language.

## 29. UI tests
Test:

1. first backup passphrase enrollment;
2. confirm mismatch;
3. cached-secret backup;
4. forget cached secret;
5. progress states survive recreation;
6. second Backup Now blocked while active;
7. degraded evidence warning;
8. retention options;
9. Save Copy SAF cancel/success;
10. Restore external wrong passphrase;
11. Restore newer unsupported snapshot;
12. candidate validation summary;
13. fresh-auth canceled before commit;
14. successful restore returns to lock/start state;
15. restore failure reports old household recovered;
16. TalkBack/200% font.

## 30. Retention tests
Create synthetic finalized backup files with timestamps/health states and prove:

- Keep latest N deletes only managed files beyond policy;
- external SAF copies untouched;
- `.part` ignored/cleaned by recovery logic, not retention;
- known healthy fallback is preserved when newest is degraded according to policy;
- index/file mismatch is reconciled safely.

## 31. Manual QA
On physical Android:

- create backup with large evidence;
- background/foreground during operation;
- rotate/recreate Activity;
- save copy to Downloads via SAF;
- delete app-managed original and restore from exported copy;
- wrong passphrase first, correct second;
- confirm all transactions/evidence reconstructed;
- verify old external file remains after restore.

## 32. Completion checklist
- [ ] Backup Now is a single application operation;
- [ ] backup passphrase UX is distinct from PIN;
- [ ] optional secret cache is Keystore-protected;
- [ ] app-managed history lists only finalized snapshots;
- [ ] retention never touches external copies;
- [ ] degraded evidence is visible;
- [ ] Restore always prepares/validates before commit;
- [ ] fresh auth is required at destructive commit;
- [ ] Activity recreation cannot duplicate operation;
- [ ] accessibility/privacy/error states pass.

## 33. Handoff to Phase 160
Phase 160 must certify the entire M11 system under large evidence volumes, bounded-memory constraints, long snapshot/restore operations, crash/low-disk faults and exact byte-for-byte evidence recovery before `v0.12.0` can ship.
