# Phase 172 - Windows Security, Packaging, Performance and Accessibility Gate

**Target release:** `v0.14.0`
**Expected effort:** 16-22 focused hours
**Previous:** Phase 171 - Windows Evidence Browser
**Next:** Phase 173 - MMBAK Reader, Fingerprint and Safety Boundary
**Risk:** Milestone release/security certification gate
**Release result:** `v0.14.0` ships only after Windows proves structural read-only behavior, snapshot confidentiality, desktop usability, evidence safety, packaging correctness and representative-scale performance.

## 1. Outcome
Certify M13 as a safe read-only companion, not merely a desktop demo.

No mandatory read-only, secret-handling or plaintext-cleanup assertion may be waived for release.

## 2. Certification matrix
The gate covers:

```text
structural read-only architecture
snapshot decrypt/verify/staging
DPAPI cached-secret boundary
desktop navigation/focus/layout
Transactions/Search/Calendar
Accounts
Analytics
Evidence preview/Save Original
plaintext temp cleanup
Windows packaging
performance
accessibility
privacy
```

## 3. Synthetic release corpus
Use only generated data.

At minimum:

- 100 Accounts across groups/currencies;
- Asset/standard Liability/Credit Card/Debit Card;
- 100k+ TransactionRecords;
- multi-year Daily/Monthly/Annual data;
- transfers, fees, rebates, card purchases/settlements;
- both card recognition policies;
- budgets/automation/installments;
- 10k+ EvidenceItems;
- thousands of Payloads;
- duplicate/shared Evidence;
- 100MB+ payload and large-evidence snapshot tier;
- HEALTHY and known DEGRADED snapshots.

## 4. Structural read-only static gate
Scan `desktopApp` production source/dependencies for forbidden mutation references.

At minimum fail on imports/references to known mutation services created through M12.

The exact deny list should be maintained with architecture tests, not a one-off grep in documentation.

## 5. Desktop composition graph gate
Instantiate the production desktop graph against a synthetic snapshot and assert:

```text
0 Household mutation use cases
0 writable Household repositories
0 evidence mutation services
```

Read/query services are expected.

## 6. Physical DB read-only gate
For both staged DBs assert:

```text
SQLite open mode = READONLY
PRAGMA query_only = 1
```

Then attempt:

```text
INSERT
UPDATE
DELETE
CREATE TABLE
PRAGMA user_version write
```

All fail.

## 7. Byte-identity gate
Hash staged active DB files:

```text
before desktop browsing
```

Exercise every M13 workspace, then hash again.

Required:

```text
household.db before == after
evidence.db before == after
```

Save Original is allowed to write only to the user-selected external destination and private temp files.

## 8. Source snapshot immutability
Hash the selected encrypted `.pfhhsnapshot` before and after:

- preparation;
- hours of browsing;
- Evidence preview;
- app shutdown.

It must remain byte-identical.

## 9. Snapshot crypto parity
Use M11 fixtures to prove Windows can decrypt/verify:

- current valid snapshot;
- wrong passphrase rejection;
- header tamper rejection;
- ciphertext/tag tamper rejection;
- hostile KDF parameter rejection;
- truncated file rejection.

No separate Windows crypto interpretation is allowed.

## 10. Plaintext-at-rest audit
While a snapshot session is open, enumerate PFETL private desktop staging/temp directories.

Prove plaintext exists only in documented app-private staging/temp locations.

After normal close:

```text
0 staged plaintext DBs
0 preview plaintext temp files
```

unless an explicitly documented in-progress recovery artifact exists, which B1 should normally avoid.

## 11. Crash cleanup matrix
Kill the process during:

```text
decryption
archive extraction
SQLite validation
active browsing
PDF preview
large Evidence reconstruction
Save Original
snapshot switch
```

Cold start must remove abandoned private plaintext staging/temp before opening a new snapshot.

User-saved completed originals are never deleted by cleanup.

## 12. DPAPI gate
If cached backup secret is enabled:

- protected blob exists;
- plaintext passphrase does not exist in preferences/files/logs;
- current Windows user can unprotect;
- corrupt/invalid DPAPI blob falls back to passphrase prompt;
- cache clear removes protected blob;
- app remains usable without cache.

Use current-user protection, never machine-wide protection.

## 13. Windows Hello gate
B1 release does **not** require Windows Hello.

If a spike was implemented, it may ship only if all of these pass:

- reliable Windows 10+ behavior;
- cancellation/background correctness;
- JVM/native packaging stability;
- no secret exposure;
- accessible fallback.

Otherwise exclude it cleanly with no placeholder button.

## 14. Transaction parity gate
Sample events across Daily/Monthly/Calendar/Search and prove:

```text
same logical LedgerItemId
same detail identity
same amounts/currencies
```

Transfers remain one global `TransferPairId`.

## 15. Account parity gate
Prove against M7 oracle:

```text
per-currency asset position
liability outstanding
net position
running balances
Monthly/Annual movement
credit-card due/outstanding distinctions
debit-card no-balance rule
```

## 16. M6/M7 firewall gate
Use a fixture containing:

- ordinary transfer;
- card settlement;
- settlement-time recognized card expense.

Prove Windows Analytics follows M6 recognized Income/Expense while Account workspace follows M7 actual account movement.

They intentionally differ where the shared authority says they should.

## 17. Analytics parity gate
For sampled periods prove:

```text
Income total == M6 oracle
Expense total == M6 signed oracle
Category root == direct + children
Trend sum == Category total
Budget rows == BudgetProgress
Upcoming preview causes zero transaction mutation
```

## 18. Evidence gate
For healthy Evidence:

```text
reconstruct
→ exact size
→ exact SHA-256
```

Save Original must produce a copy with identical hash.

For known CORRUPT Evidence:

- metadata remains visible;
- preview/save fails safely;
- DB remains untouched.

## 19. Large Evidence memory gate
Test 100MB+ and larger practical generated payloads.

Measure peak heap during:

- snapshot decrypt/extraction;
- Evidence reconstruction;
- image/PDF preview;
- Save Original.

Required invariant:

```text
payload/snapshot size grows
!=
heap grows proportionally
```

## 20. Desktop query performance
Record median/p95 or representative measurements for:

```text
snapshot open after passphrase
Daily first page
Daily next page
Calendar month
common search
compound search
Accounts overview
20k-event Account history
Analytics period
Evidence metadata page
```

No vanity universal millisecond SLA, but regressions must be tracked and UI must remain responsive on target hardware.

## 21. UI responsiveness
All DB/hash/decrypt/reconstruction work runs off the Compose UI thread.

During long work, UI remains responsive enough to:

- show progress;
- cancel where cancellation is safe;
- move/resize window;
- render status updates.

Cancellation never leaves an active partial session.

## 22. Windows packaging
Produce self-contained Windows 10+ x64 distributions from Compose Multiplatform Desktop.

At minimum certify the project-selected formats, expected to include:

```text
MSI and/or EXE
```

The packaged app includes the required runtime/native libraries and does not require a separately installed JRE.

## 23. Version alignment
Packaged Windows artifact reports the same central semantic product version as Android/repository release:

```text
v0.14.0
```

No independent desktop version drift.

## 24. Installation/uninstallation
On a clean Windows 10+ x64 test machine/VM:

- install package;
- launch;
- open snapshot;
- close/relaunch;
- uninstall.

Uninstall must not delete user-selected `.pfhhsnapshot` files or user-saved Evidence originals.

Define whether app-private cached secrets/staging are removed by uninstall according to installer capabilities; no sensitive plaintext should remain regardless.

## 25. Code signing and binary posture
If an official Windows signing certificate is available, sign release artifacts and verify signature during gate.

Do not invent or self-provision a production certificate in this phase.

For personal single-user B1 builds without a commercial Authenticode certificate:

- keep the Windows package unsigned and document that limitation honestly rather than pretending unsigned binaries are signed;
- do not add JVM `.jar` obfuscation for B1 (rely on `PRAGMA query_only=ON`, Windows DPAPI, BitLocker full-disk encryption, AES-256-GCM snapshots, and zero secrets/PII in binaries or logs rather than binary secrecy).

## 26. Taskbar/window privacy
Inspect:

- window title;
- taskbar label;
- crash dialogs;
- recent-file metadata where applicable.

No payee, Account name, transaction description, Evidence filename or plaintext path should leak unnecessarily.

## 27. Log/privacy scan
Use distinctive synthetic markers such as:

```text
PRIVATE-WIN-PAYEE-9427
PRIVATE-WIN-NOTE-1842
```

Search:

- stdout/stderr;
- application logs;
- diagnostics;
- installer logs where applicable;
- temp/staging metadata.

Private financial text and backup passphrase must not appear unexpectedly.

## 28. Accessibility: keyboard-only gate
Complete all major read workflows without mouse:

- open snapshot;
- enter passphrase;
- navigate top-level workspaces;
- browse transaction detail;
- search/filter;
- browse Account periods;
- Analytics tables;
- Evidence preview;
- Save Original.

No keyboard trap.

## 29. Focus gate
Verify:

- visible focus ring;
- predictable focus after navigation;
- dialog focus containment;
- focus restoration after close;
- list/detail transitions.

## 30. Scaling gate
Certify representative Windows scaling:

```text
100%
125%
150%
200%
```

At minimum on supported test environments.

No clipped financial values or unreachable controls.

## 31. Color/high-contrast semantics
Income/Expense/positive/negative/health states have text/icon/semantic labels independent of color.

Where Windows high-contrast/system theme integration is limited by Compose, ensure the app still meets contrast/readability requirements and document any platform limitation honestly.

## 32. Chart accessibility gate
Every chart has a text/table equivalent with identical financial values.

Keyboard users can reach the equivalent data without hover.

## 33. Snapshot age honesty
Windows is a snapshot viewer.

The UI must not imply real-time synchronization.

Certify visible snapshot timestamp/age in relevant shell status and no wording such as `Synced now` unless an actual future sync feature exists.

## 34. No network dependency
M13 should operate fully offline once the `.pfhhsnapshot` file is locally accessible.

Test with network disabled:

- open snapshot;
- browse all workspaces;
- preview Evidence;
- Save Original.

No hidden analytics/telemetry/cloud requirement may block use.

## 35. Static prohibited-pattern audit
Search production desktop code for patterns such as:

```text
CreateExpense / EditTransaction / ResetHousehold imports
writable SQLite config
PRAGMA query_only = OFF
Files.readAllBytes(large snapshot/evidence)
plaintext backup passphrase persistence
CRYPTPROTECT_LOCAL_MACHINE
Google Drive REST/OAuth
raw DB copy from Android live storage
file title containing private financial text
```

Every hit must be removed or explicitly proven safe.

## 36. Financial non-regression fingerprint
Before and after the entire Windows gate, compare source snapshot and staged DB hashes plus selected read oracles.

Windows usage must alter **zero** Household financial/evidence truth.

## 37. Release artifacts
The phase produces/records:

- Windows package(s);
- version/build metadata;
- packaging smoke-test evidence;
- performance measurements;
- security/read-only test results;
- accessibility checklist;
- known limitations, if any.

Do not embed private Household data in release artifacts.

## 38. Exit criteria
`v0.14.0` ships only when:

```text
read-only architecture PASS
DB write probes PASS
source/staged DB byte identity PASS
snapshot crypto PASS
plaintext cleanup PASS
DPAPI boundary PASS
Transactions PASS
Accounts PASS
Analytics PASS
Evidence PASS
packaging PASS
performance PASS
accessibility PASS
privacy PASS
```

## 39. Completion checklist
- [ ] Desktop graph has zero mutation services.
- [ ] Both DBs are physically read-only + query-only.
- [ ] Source/staged DB hashes stay unchanged.
- [ ] Snapshot crypto/staging hostile cases pass.
- [ ] DPAPI cache is safe or cleanly disabled.
- [ ] Transactions/Accounts/Analytics parity gates pass.
- [ ] Evidence exact reconstruction/Save Original pass.
- [ ] Temp/staging crash cleanup passes.
- [ ] Windows package installs/runs/uninstalls on target.
- [ ] Version equals `v0.14.0`.
- [ ] Keyboard/scaling/accessibility gates pass.
- [ ] Privacy/log scan passes.
- [ ] No mandatory gate is waived.
- [ ] Repository is green, tagged/releasable according to project release workflow.

## 40. Handoff to Phase 173
M13 is complete. Phase 173 may begin Money Manager MMBAK migration, using the already-certified Android-owned Household mutation path and leaving the Windows companion strictly read-only.
