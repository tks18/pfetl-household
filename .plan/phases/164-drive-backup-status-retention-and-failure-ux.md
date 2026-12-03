# Phase 164 - Drive Backup Status, Retention and Failure UX

**Target release:** `v0.13.0`  
**Expected effort:** 14-20 focused hours  
**Previous:** Phase 163 - Automatic Daily Drive Publication  
**Next:** Phase 165 - Windows Structural Read-Only Enforcement  
**Risk:** User trust, destructive remote retention and milestone certification  
**Release result:** `v0.13.0` only after Google Drive provider publication, remediation, conservative retention, privacy and large-file failure behavior pass on a physical Android target.

## 1. Outcome
Finish M12 as a usable off-device backup product surface.

The user must be able to answer, without reading logs:

```text
Where are my encrypted backups published?
Is automatic publication enabled?
When was the last successful local snapshot?
When was a backup last published and verified through the provider?
Is the current destination healthy?
Did the last attempt fail?
What action do I need to take?
How many known PFETL backups will retention keep?
```

Phase 164 also serves as the **M12 release certification gate** because the roadmap has no separate completion-gate phase.

## 2. Product wording contract
The UI must be precise about what PFETL can prove through SAF.

Use wording such as:

```text
Published and verified through Google Drive
```

or generically:

```text
Published and verified through configured provider
```

Do not claim:

```text
Cloud replication confirmed on every Google server
```

PFETL verifies the exact bytes it can re-open through the configured DocumentsProvider.

## 3. Backup status read model
Introduce a read model conceptually containing:

```kotlin
data class BackupPublicationStatus(
    val destination: DestinationSummary?,
    val automaticPolicy: AutomaticBackupPublicationPolicy,
    val prerequisiteState: BackupPublicationPrerequisiteState,
    val lastLocalSnapshot: LocalSnapshotSummary?,
    val lastPublication: PublicationSummary?,
    val activeOperation: ActivePublicationSummary?,
    val retentionPolicy: RemoteBackupRetentionPolicy,
    val attention: BackupPublicationAttention?,
)
```

Compose renders this model. It does not inspect WorkManager, DataStore or provider URIs directly.

## 4. Destination summary
Display only user-meaningful, privacy-safe information:

```text
Destination: Google Drive - PFETL Household/Backups
Status: Ready
```

If provider/path labels expose private account identity, sanitize or omit them according to M10 privacy policy.

Actions:

```text
Recheck
Change folder
Disable publication
```

Changing/clearing uses the Phase-161 fresh-auth contract.

## 5. Automatic backup controls
Expose:

```text
Automatic daily publication [on/off]
Network: Any connected / Unmetered only
```

Explain:

```text
Android chooses the exact run time based on system conditions.
```

Do not show an exact "Next backup at 02:00" unless the scheduler can actually guarantee it.

## 6. Prerequisite cards
Typed attention states:

```text
Choose a publication folder
Re-grant folder access
Backup passphrase required for unattended backup
Provider unavailable
Destination no longer supports safe publication
Local recovery required before backup
```

Each state has one concrete action where possible.

No generic "Something went wrong" for known conditions.

## 7. Last-success semantics
Show separately:

```text
Last local backup
Last published backup
Last verified provider copy
```

They may differ.

Example:

```text
Local backup:      Today 18:21
Published:         Yesterday 23:07
Last attempt:      Today 18:24 - needs folder access
```

Do not collapse them into one misleading "Last backup" timestamp.

## 8. Manual Backup Now and Publish
Provide a deliberate action:

```text
Backup Now & Publish
```

Flow:

```text
fresh app authentication if required by current security policy
validate destination
obtain backup passphrase/cache policy
M11 create local encrypted snapshot
Phase 162 publish
Phase 164 retention
show final result
```

Manual action is allowed even if automatic publication is disabled.

## 9. Retry action
For retryable or repaired failures:

```text
Retry publication
```

If a previous attempt still owns a valid local snapshot, retry that exact source.

Do not create a new backup merely because the user tapped Retry after a network failure.

For stale/terminal attempts, UI may offer:

```text
Create New Backup & Publish
```

as a separate action.

## 10. Remote retention policy
Use a typed policy parallel to M11 local retention:

```text
Keep latest 3
Keep latest 7    <- default
Keep latest 14
Keep latest 30
Keep all
```

This policy applies only to **known PFETL publication records owned by this app install and destination**.

## 11. Conservative remote deletion authority
Automatic retention may delete a remote document only if all are true:

```text
publication ledger says SUCCEEDED
same configured destination ID
final document URI still resolves
filename matches expected snapshot record
document bytes/metadata correspond to that record sufficiently for safe identity
record is outside retention keep-set
record is not pinned/protected
```

If any identity fact is ambiguous:

```text
keep it
```

Remote storage waste is preferable to deleting a user's only backup.

## 12. Unknown files are untouchable
Even if a file name looks like:

```text
PFETL-Household_...pfhhsnapshot
```

PFETL must not automatically delete it unless it is known in the local publication ledger for this destination.

This protects:

- backups copied manually;
- backups from another phone/install;
- files restored after app reinstall;
- coincidentally similar user files.

## 13. Reinstall behavior
After reinstall, old remote backups may be visible in the selected folder but are **not automatically adopted into deletion authority**.

B1 behavior:

```text
list/read may be used for user navigation if implemented
retention deletion applies only to new ledger-known publications
```

A future explicit "adopt backup set" feature would require its own verification design.

## 14. Healthy fallback rule
Mirror the M11 safety principle.

If known publication history contains:

```text
newest snapshot = DEGRADED
older snapshot  = HEALTHY
```

retention must keep at least one known HEALTHY fallback even when a naive count policy would delete it.

If health is unknown for an older remote item, do not infer healthy.

## 15. Remote temp cleanup
Phase 162 temporary documents use a strict app prefix.

Phase 164 may clean stale temp documents only when:

- the document matches an owned attempt record; or
- it is a capability-probe artifact owned by Phase 161;
- the owning attempt is not active;
- age exceeds a conservative threshold.

Never glob-delete arbitrary hidden files.

## 16. Retention ordering
Order known successful publications by authoritative publication/snapshot timestamp from the local ledger, not provider display order.

Provider `modifiedTime` may change for reasons unrelated to snapshot chronology.

## 17. Retention failure behavior
If deletion fails:

```text
backup publication remains SUCCEEDED
retention status = ATTENTION / PARTIAL
```

Do not mark a successfully published backup as failed because cleanup of an older remote file failed.

The UI can say:

```text
Backup published. Old backup cleanup needs attention.
```

## 18. Restore from Google Drive
M12 does not build a second restore engine.

The existing M11 `Restore from File` system picker can already browse installed cloud DocumentsProviders, including Google Drive.

Therefore the documented restore path is:

```text
Settings -> Restore from File
-> system picker
-> Google Drive
-> select `.pfhhsnapshot`
-> M11 restore staging/validation/commit
```

Do not download a Drive file into a new custom restore subsystem.

## 19. Publication history
Show a bounded recent history, for example last 20 attempts:

```text
Today 18:24   Needs folder access
Yesterday     Published + verified
Dec 1         Published + verified
Nov 30        Network/provider retry
```

The history is operational metadata only.

Do not show private financial snapshot contents.

## 20. Failure taxonomy and UX mapping
At minimum map:

```text
DESTINATION_NOT_CONFIGURED -> Choose folder
PERMISSION_REVOKED         -> Re-grant/reselect folder
PROVIDER_UNAVAILABLE       -> Retry later / open provider
BACKUP_SECRET_UNAVAILABLE  -> Enter + optionally remember passphrase
LOCAL_RECOVERY_REQUIRED    -> Open Recovery
SOURCE_MISSING             -> Create new backup
REMOTE_WRITE_FAILED        -> Retry same snapshot
REMOTE_VERIFY_FAILED       -> Retry / inspect destination
RENAME_FAILED              -> Recheck destination
FINAL_CONFLICT             -> Do not overwrite; choose remediation
RETENTION_DELETE_FAILED    -> Backup okay, cleanup attention
TEMP_CLEANUP_FAILED        -> Cleanup attention
```

Provider raw exceptions never become user-facing strings verbatim.

## 21. Connectivity wording
A missing network connection may manifest through the provider as temporary unavailability.

Do not claim PFETL knows Google's exact sync state.

Use:

```text
Waiting for provider/network
```

where appropriate.

## 22. Notifications
For automatic success, default to low-noise behavior consistent with Android notification policy.

Always surface failures that require user action through the in-app status surface; a notification may be used if it improves recoverability.

Notifications must remain non-sensitive:

Allowed:

```text
PFETL backup needs attention
Tap to review backup settings
```

Not allowed:

```text
Backup of HDFC + INR 4,200,000 failed
```

## 23. Diagnostics
Add a sanitized Backup Publication diagnostics section containing:

```text
configured destination state
provider authority/type label where safe
persisted permission present?
required capabilities present?
automatic policy
last run state/failure code
active attempt age
known successful publication count
known stale temp count
```

Never include:

- full sensitive URI path if provider embeds account data;
- OAuth tokens (none should exist);
- backup passphrase;
- financial metadata;
- remote file contents.

## 24. Settings ownership
Remote publication settings remain device-local:

```text
destination tree/persisted config
automatic enabled/network policy
remote retention policy
publication ledger/history
```

They do not enter `.pfhhsnapshot` manifest or `household.db`.

A snapshot restored onto another device does not silently publish to the old phone's Drive folder.

## 25. Complete Reset integration
Complete Reset clears:

- configured publication destination metadata;
- automatic WorkManager schedule;
- remote retention preference;
- publication ledger;
- cached backup secret through M10/M11 ownership.

It does **not** delete already-published Google Drive backup documents.

This mirrors the M9 rule that external exported/backed-up files survive reset.

## 26. Reset Contents Only integration
Reset Contents Only normally preserves device backup configuration because device preferences are preserved by that operation.

After Reset Contents:

- automatic publication remains configured;
- the next daily snapshot reflects the now-empty Household content with preserved setup according to M9 semantics;
- prior remote backups remain available.

## 27. Destination removal
"Disable automatic publication" and "Forget destination" are separate.

```text
Disable automatic
-> keep folder permission/config for manual publish

Forget destination
-> fresh auth
-> cancel worker
-> release persisted URI permission where safe
-> clear local destination config
-> never delete remote backups
```

## 28. Large folder performance
Do not enumerate an unbounded Drive folder on every screen composition.

Use:

- cached/local publication ledger for normal status;
- bounded provider listing only when needed for reconciliation/retention;
- background I/O;
- cancellation when screen leaves.

If the provider has thousands of files, UI remains responsive.

## 29. Provider listing scope
Only operate inside the exact selected document tree.

No global Drive search.
No scanning My Drive root.
No broad account inventory.

This is both a privacy and performance invariant.

## 30. M12 certification corpus
Use synthetic encrypted snapshots at minimum:

```text
1 MB
10 MB
100 MB
large practical evidence-backed snapshot
HEALTHY and DEGRADED variants
```

No private Household backups are required for release certification.

## 31. Destination certification matrix
Test with:

```text
Google Drive DocumentsProvider - mandatory physical-device gate
local DocumentsProvider - deterministic baseline
fake provider - fault injection
```

Where practical also test another cloud provider to prove the adapter is not Google-package-hardcoded, but that is not required for `v0.13.0`.

## 32. Policy/static architecture gate
Search production dependencies/source for prohibited B1 patterns:

```text
Drive REST upload endpoints
Google Drive OAuth scope constants used for M12 backup
refresh-token persistence
GoogleApiClient Drive backup path
Google Drive service client inside backup publisher
live SQLite path published directly
plaintext database upload
```

Any hit requires explicit architectural review before release.

## 33. Publication exactness gate
For every successful certification publication:

```text
local finalized snapshot SHA-256
==
provider re-read final document SHA-256
```

and:

```text
final byte size exact
one final document
no active temp document
```

This is the core off-device integrity gate.

## 34. Process-death matrix
Inject process death:

```text
before snapshot creation
after snapshot creation
mid remote stream
after remote stream close
mid remote verification
after verification before rename
after rename before success record
during retention delete
```

Required convergence:

- no duplicate final for one SnapshotId;
- no final partial document;
- local snapshot stays safe;
- stale temp is recoverable/visible as attention;
- financial databases unchanged.

## 35. Permission/provider matrix
Certify:

- folder permission valid;
- permission revoked;
- folder deleted/moved;
- provider signed out/unavailable;
- provider temporarily offline;
- destination becomes read-only;
- rename/delete capability unexpectedly changes.

Each has a typed status and user remediation path.

## 36. Automatic-worker matrix
Certify:

- enabled -> scheduled;
- disabled -> worker cancelled;
- policy update -> one unique worker;
- reboot -> schedule persists;
- no cached secret -> action required, no retry storm;
- unmetered policy respected;
- delayed WorkManager run still creates a fresh snapshot when it eventually executes;
- same-day duplicate scheduler wake does not create duplicate scheduled publication;
- manual publish remains available independently.

## 37. Remote retention matrix
Create known publications beyond every retention threshold.

Prove:

```text
keep N known backups
keep at least one known HEALTHY fallback
never delete unknown/unowned file
never delete active temp
never delete external manually copied file
retention failure does not invalidate latest successful publication
```

After simulated reinstall/new ledger:

```text
historical remote backups remain untouched
```

## 38. Security/privacy gate
Verify:

- only encrypted `.pfhhsnapshot` bytes are published;
- no raw DB/evidence file appears in provider folder;
- no account/payee metadata appears in filename;
- logs/diagnostics contain no secret/provider account identifier unnecessarily;
- complete reset does not delete remote snapshots;
- snapshot restore does not overwrite publication destination settings.

## 39. Performance/memory gate
For large synthetic snapshot:

measure:

```text
publication duration
source validation time
provider write time
remote verification time
peak heap
WorkManager foreground duration
retention listing/deletion duration
```

Invariant:

```text
snapshot size grows
!=
heap grows proportionally
```

No main-thread file/provider I/O.

## 40. Financial non-regression
Fingerprint before M12 operations:

```text
Transaction IDs/amounts/kinds/dates
TransferPair IDs
Account balances
Budget progress
analytics totals
Evidence payload hashes/links
```

Run:

- manual publication;
- automatic publication;
- retries;
- retention;
- destination change;
- permission failure.

All financial fingerprints remain unchanged.

M12 distributes encrypted snapshots. It never changes financial truth.

## 41. UX/accessibility gate
Verify:

- TalkBack reads destination/status/action-required state clearly;
- status is not communicated by color alone;
- 200% font remains usable;
- progress/cancel controls have semantic labels;
- failure messages are actionable and concise;
- light/dark/dynamic themes remain legible;
- long provider/folder labels truncate without hiding status/actions.

## 42. Create/modify ownership
Expected UI/application areas:

```text
androidApp/ui/settings/backup/
    BackupPublicationStatusScreen.kt
    BackupPublicationHistory.kt
    BackupPublicationRetentionControls.kt

shared/application/backup/publication/
    GetBackupPublicationStatus.kt
    ApplyRemoteRetention.kt
    BackupPublicationAttention.kt
```

Modify:

- More/Backup settings navigation;
- diagnostics projection;
- Complete Reset device-state cleanup;
- automatic worker scheduler integration;
- release gate tests.

## 43. Explicitly do not modify
Do not alter:

- snapshot crypto/container format;
- household/evidence database financial schema;
- M11 restore commit logic;
- account/transaction/evidence financial meaning;
- Windows M13 scope;
- Drive REST/OAuth architecture.

## 44. Completion checklist
- [ ] Status distinguishes local backup vs published backup.
- [ ] UI wording matches provider-verification guarantee exactly.
- [ ] Automatic daily configuration is clear about inexact timing.
- [ ] Manual Backup Now & Publish works independently.
- [ ] Retry reuses valid source snapshot where appropriate.
- [ ] Remote retention is ledger-known and conservative.
- [ ] Unknown remote files are never auto-deleted.
- [ ] Last known HEALTHY fallback is protected.
- [ ] Restore from Google Drive reuses M11 system-picker restore.
- [ ] Complete Reset never deletes remote backups.
- [ ] Static audit finds no Drive REST/OAuth backup path.
- [ ] Physical Google Drive provider gate passes.
- [ ] 100MB+ exact-hash publication gate passes.
- [ ] Process-death matrix converges without duplicate final files.
- [ ] Permission/provider failure matrix is actionable.
- [ ] Financial non-regression fingerprint passes.
- [ ] Accessibility/privacy/performance gates pass.
- [ ] `v0.13.0` is releasable.

## 45. Commit shape
Prefer semantic commits such as:

```text
feat(backup): add publication status and remediation
feat(backup): add conservative remote retention
feat(android): complete drive publication UX
chore(release): certify v0.13.0 drive publication milestone
```

## 46. Handoff to Phase 165
After this phase, M12 is frozen as:

```text
local financial truth
-> M11 encrypted snapshot
-> user-authorized provider destination
-> exact verified publication
-> optional inexact daily WorkManager orchestration
-> conservative remote retention
```

Phase 165 begins the Windows companion. Windows may consume portable `.pfhhsnapshot` files but must not inherit Android provider permissions, publication workers or any write capability.
