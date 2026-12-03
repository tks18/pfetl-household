# Phase 138 - Android Share and File Export Experience

**Target release:** `v0.10.0`  
**Expected effort:** 4-5 focused hours  
**Previous:** Phase 137 - Canonical Data Export Model  
**Next:** Phase 139 - Excel Export

## 1. Outcome
Provide safe Android file-save/share flows around canonical export artifacts without broad storage permission, leaking temp files, or pretending plaintext exports are encrypted backups.

## 2. Operation split
Support two explicit user intentions:

```text
Save to file
→ user selects destination through SAF CreateDocument

Share
→ app creates scoped temporary artifact
→ FileProvider/content URI
→ Android Sharesheet
```

Do not write arbitrary files to shared storage paths directly.

## 3. Export format abstraction
Phase 138 should consume a format writer interface, initially for any simple structured formats already planned and later XLSX from Phase 139.

UI chooses a supported format; writer consumes `HouseholdExportBundle`/stream contract.

## 4. SAF save lifecycle
Sequence:

```text
user chooses format/name
→ ACTION_CREATE_DOCUMENT
→ destination URI returned
→ build canonical export snapshot
→ stream writer into ContentResolver output
→ flush/close
→ report success/failure
```

Cancellation is not an error.

## 5. Partial-write behavior
If destination provider fails mid-write, surface failure. The app cannot guarantee deletion of provider-owned partial file, so message honestly and never mark export successful before close completes.

## 6. Share temp lifecycle
For Share:

```text
create app-private cache file
→ write export
→ expose scoped content URI
→ launch sharesheet
→ retain long enough for target to read
→ cleanup by bounded cache policy
```

Do not use `file://` URIs.

## 7. Filename policy
Generate safe default names containing product + export date/time + schema/version hint if useful. Sanitize forbidden filesystem characters. User may edit name in SAF.

## 8. Plaintext disclosure
Before first/each sensitive export as appropriate, explain:

> Exported files are plaintext interoperability files unless the selected format explicitly provides encryption.

Do not label them "secure backup".

## 9. Progress and cancellation
Large exports run off the main thread and expose determinate progress where total sections/rows are known. Cancellation stops writing safely and returns a typed cancelled result.

## 10. Re-entry/concurrency
Prevent accidental duplicate export operations from rapid taps. A second export may run only if the operation architecture supports multiple independent destinations safely.

## 11. Process death
If process dies during SAF export, no financial state is affected. On next launch, do not claim success. Share-cache cleanup handles abandoned temp files.

## 12. UI state
Use explicit states:

```text
Idle
WaitingForDestination
Preparing
Writing(progress)
Success(uri/name)
Failed(reason)
Cancelled
```

## 13. Error taxonomy
Distinguish:

- canonical export integrity failure;
- destination open failure;
- permission revoked;
- provider write failure;
- format writer failure;
- cancellation.

## 14. Files/symbols
Likely:

```text
androidApp/.../export/ExportScreen.kt
androidApp/.../export/ExportViewModel.kt
androidApp/.../export/AndroidExportDestination.kt
androidApp/.../export/ShareExportArtifactService.kt
FileProvider/cache-path config if not already present
```

## 15. Tests
Use fake ContentResolver/destination abstractions where practical. Prove success, user cancellation, permission failure, mid-stream failure, cleanup, duplicate tap protection, process recreation state honesty and no household mutation.

## 16. Manual QA
Test local Files destination, Google Drive-like document provider if available, cancel before destination, revoke provider permission, large export, share to another app, and verify temp/private paths are not exposed in metadata/logs.

## 17. Accessibility
Export format/options, progress and errors must be TalkBack-readable. Do not convey success only with transient color/icon.

## 18. Non-goals
No automatic cloud sync, scheduled exports, email sending, encryption framework, Windows export implementation.

## 19. Completion checklist
- [ ] SAF save and Sharesheet paths are separate and safe;
- [ ] no broad storage permission;
- [ ] plaintext disclosure is honest;
- [ ] large operations are off main thread/cancellable;
- [ ] temp artifacts have bounded cleanup;
- [ ] operation errors are typed and financial state untouched.

## 20. Handoff to Phase 139
The Android destination/share plumbing is ready. Phase 139 now adds the XLSX writer behind the format abstraction, without changing the canonical export schema or Android storage rules.
