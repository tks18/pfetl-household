# Phase 165 - Windows Structural Read-Only Enforcement

**Target release:** `v0.14.0`  
**Expected effort:** 10-14 focused hours  
**Previous:** Phase 164 - Drive Backup Status, Retention and Failure UX  
**Next:** Phase 166 - Windows Snapshot Acquisition, Decryption and Staging  
**Risk:** Architectural safety boundary  
**Release result:** Windows can consume Household data only through read/query contracts. No desktop composition path can mutate Household financial or evidence state.

## 1. Outcome
Establish the Windows companion as a structurally read-only product before any desktop feature work begins.

The phase succeeds only when read-only is enforced at all three layers:

```text
desktop composition
→ no mutation use cases/repositories

database connection
→ SQLite opened READONLY
→ PRAGMA query_only = ON

architecture tests
→ desktop cannot depend on mutation surfaces
```

A missing Save button is not a security boundary.

## 2. Why this phase comes first
Phases 167-171 add substantial Windows UI. If read-only is not frozen before those screens exist, feature development can accidentally reuse Android mutation services simply because the shared module already contains them.

This phase therefore creates the seam that every later desktop phase inherits.

## 3. Inherited authority
Preserve without reinterpretation:

- Phase 023 raw Account balance semantics;
- Phase 027 Transaction sign/lifecycle rules;
- Phase 033-039 Transfer identity and aggregate rules;
- Phase 049 Transaction detail identity;
- Phase 085-098 ledger/calendar/search read models;
- Phase 099-108 analytics semantics;
- Phase 109-117 Account workspace read models;
- Phase 118-126 Evidence read/reconstruction contracts;
- Phase 151-160 `.pfhhsnapshot` format and verification;
- README Section 23 Windows read-only contract.

M13 does not create a second financial interpretation for desktop.

## 4. Product invariant
Windows is a companion/viewer:

```text
Android
→ authoritative authoring/mutation platform

Windows
→ read-only exploration of a verified snapshot
```

Windows may:

- open a snapshot;
- browse transactions/accounts/analytics/evidence;
- search/filter;
- copy/export a retained Evidence original;
- manage desktop-local preferences such as window size and cached snapshot passphrase.

Windows may not:

- create/edit/void Transactions;
- create/edit TransferPairs;
- alter Accounts/Categories/Tags/Budgets/Automation;
- attach/delete Evidence;
- alter HouseholdSettings;
- import structured Excel into Household state;
- restore a snapshot into Android/live Household databases;
- modify staged database contents during ordinary viewing.

## 5. Read capability surface
Create dedicated desktop-safe application contracts rather than exposing broad mutable repositories.

Conceptual interfaces:

```kotlin
interface TransactionReadQueries
interface AccountReadQueries
interface AnalyticsReadQueries
interface EvidenceReadQueries
interface HouseholdMetadataReadQueries
```

The exact method inventory should be adapters over already-certified query/read services, not duplicate SQL or financial logic.

Do not create a giant `ReadOnlyRepository` dumping unrelated features together.

## 6. Mutation services remain absent from desktop composition
The `desktopApp` composition root must not construct or receive objects such as:

```text
CreateIncome
CreateExpense
CreateTransfer
EditTransaction
VoidTransaction
SetOpeningBalance
UpdateAccount
UpdateCategory
UpdateBudget
MaterializeAutomation
ImportWorkbookCommitter
ResetHousehold
EvidenceImportService
```

If a shared read service internally depends on a broad repository interface containing writes, split the consumer-facing port so desktop receives a narrow read contract.

Do not solve this with runtime flags such as:

```text
if (platform == WINDOWS) disableSave = true
```

## 7. SQLite physical read-only mode
For the Windows JVM driver, open both staged databases using a true read-only SQLite/JDBC open mode.

Required configuration semantics:

```text
READONLY open flag
CREATE disabled
READWRITE disabled
```

Xerial `sqlite-jdbc` supports read-only configuration via `SQLiteConfig.setReadOnly(true)`. The implementation may wrap that behind the desktop database factory rather than leaking driver types into shared application code.

## 8. `PRAGMA query_only=ON` second guard
Immediately after opening each database:

```sql
PRAGMA query_only = ON;
```

Then verify:

```sql
PRAGMA query_only;
```

returns `1`.

This is a second guard, not a substitute for read-only open mode.

## 9. Write-probe certification
At development/test startup against synthetic staged copies, deliberately attempt representative writes:

```sql
CREATE TABLE should_fail(...);
UPDATE existing_table ...;
DELETE FROM ...;
PRAGMA user_version = ...;
```

All must fail.

Production does not need to run destructive probes on every launch, but the adapter tests permanently certify the connection policy.

## 10. No migration on an active viewer connection
Ordinary desktop sessions never migrate the active staged database connection.

If Phase 166 prepares an older supported snapshot, any schema migration occurs on a private candidate copy **before** the candidate is opened as the active read-only session.

Once active:

```text
schema is frozen for the session
```

## 11. Connection ownership
Create one desktop snapshot-session object conceptually owning:

```kotlin
DesktopSnapshotSession(
    snapshotId,
    householdDbPath,
    evidenceDbPath,
    householdDriver,
    evidenceDriver,
    manifest,
)
```

Responsibilities:

- hold read-only driver lifetime;
- expose read/query services;
- close deterministically;
- never expose raw writable connections to UI code.

## 12. Shared-code boundary
Do not move Compose Desktop UI into `shared`.

Allowed reuse:

- domain value types;
- query/read models;
- pure formatting/domain policies where already shared;
- snapshot format/decryption contracts;
- Evidence reconstruction/hash verification logic.

Desktop-specific UI remains in `desktopApp`.

## 13. Desktop source/package boundary
Expected blast radius:

```text
desktopApp/src/jvmMain/.../di/
desktopApp/src/jvmMain/.../snapshot/
desktopApp/src/jvmMain/.../data/
desktopApp/src/jvmMain/.../security/
shared/src/commonMain/.../application/port/   # only where narrow read ports are required
shared/src/jvmMain/.../                      # JVM adapters where appropriate
```

Do not modify Android mutation flows merely to make Windows easier.

## 14. Static architecture guard
Add tests or source-level dependency checks asserting `desktopApp` does not reference mutation symbols/packages.

At minimum forbid desktop dependencies on the known write/application packages created through M12.

The guard should fail loudly when a future developer imports a mutation service into desktop composition.

## 15. Runtime composition guard
Desktop DI exposes only:

```text
snapshot acquisition/preparation
read/query services
evidence reconstruction/save-copy
desktop-local preferences/security
```

No mutation registry is created and then “not used”.

## 16. Household/evidence DB independence
Both databases are opened separately read-only.

Failure to open either database means the snapshot session is not considered fully usable.

Do not silently open only `household.db` and present partial Household state while Evidence is missing; Phase 166 may define a diagnosed degraded evidence condition only when the snapshot itself explicitly certifies that state.

## 17. Query behavior
Read-only mode must not change financial semantics.

Queries use the same canonical ordering, identity and currency rules already frozen in Android/shared phases.

For example:

```text
TransferPairId remains one logical transfer
Expense rebate remains signed EXPENSE
LIABILITY raw balance remains signed raw balance
```

## 18. Desktop-local writes are different
The read-only Household rule does not prohibit legitimate desktop-local state such as:

- window size/position;
- selected theme;
- recent snapshot paths if privacy policy permits;
- DPAPI-protected cached backup secret;
- temporary preview files.

These must live outside both Household databases.

## 19. Failure taxonomy
Introduce typed failures such as:

```text
DesktopDatabaseOpenFailure
ReadOnlyAssertionFailure
UnsupportedSnapshotSchema
SessionClosed
SnapshotPairIncomplete
```

Do not leak raw JDBC messages containing private paths directly into UI.

## 20. Tests
Required automated tests include:

1. household DB opens with read-only open flag;
2. evidence DB opens with read-only open flag;
3. `PRAGMA query_only` equals `1` on both;
4. `INSERT` fails;
5. `UPDATE` fails;
6. `DELETE` fails;
7. schema DDL fails;
8. read queries still work;
9. Transfer logical projection matches shared oracle;
10. Account balance query matches Phase 023 oracle;
11. desktop DI graph contains no mutation services;
12. architecture guard rejects a deliberate forbidden mutation dependency;
13. closing session closes both drivers;
14. desktop-local preferences remain writable without touching Household DBs.

## 21. Manual QA
On Windows 10+ x64 with a synthetic staged snapshot:

- browse several read models;
- verify no lock/WAL files are written next to staged DBs beyond driver-required harmless read behavior;
- attempt a developer-only write probe and observe failure;
- close/reopen repeatedly;
- inspect file hashes before/after session and prove DB bytes unchanged.

## 22. Non-goals
Do not implement yet:

- snapshot file chooser/decryption UX;
- Transactions UI;
- Accounts UI;
- Analytics UI;
- Evidence preview;
- Windows Hello;
- auto-update;
- Android/Desktop synchronization.

## 23. Completion checklist
- [ ] Narrow read contracts exist where needed.
- [ ] Desktop composition constructs no Household mutation service.
- [ ] Both SQLite DBs open in physical read-only mode.
- [ ] `PRAGMA query_only=ON` is asserted.
- [ ] Representative writes fail in tests.
- [ ] Read queries preserve canonical financial semantics.
- [ ] DB hashes remain unchanged after a desktop session.
- [ ] Static architecture guard protects the boundary.
- [ ] Desktop-local preferences remain separate.
- [ ] Repository is green and committable.

## 24. Handoff to Phase 166
Phase 166 may now acquire/decrypt/prepare `.pfhhsnapshot` files and hand only validated staged database pairs into this certified read-only session boundary.
