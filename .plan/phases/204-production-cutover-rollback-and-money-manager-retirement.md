# Phase 204 - Production Cutover, Rollback and Money Manager Retirement

**Target release:** `v1.0.0`  
**Expected effort:** 16-28 focused hours plus Shan acceptance window  
**Previous:** Phase 203 - Analytics Studio End-to-End Validation via Fresh Studio Archaeology  
**Next:** None - final planned phase of the v1.0.0 program  
**Risk:** Critical irreversible operational gate - writer-authority cutover and Money Manager retirement can lose or fork financial truth if rushed  
**Release result:** Stable v1.0.0 is authorized only after final migration/reconciliation, backup/restore, Core/Studio/Windows production validation, rollback proof and Shan acceptance.  
**Schema/persistence change:** No planned financial schema redesign; only final defect fixes/migrations already governed by prior phases

---

## 1. Outcome

Phase 204 converts PFETL Household from a certified replacement candidate into **Shan's authoritative production household-finance application**.

This is the only phase in the program authorized to make the operational decision:

```text
Money Manager is no longer the daily financial authority.
PFETL Household is.
```

The phase ends only when:

- final source state is migrated/reconciled;
- production Household state is backed up and recoverable;
- PFETL Core consumes Household successfully;
- Analytics Studio validates the integrated production chain;
- rollback is proven;
- Shan completes an explicit acceptance drill;
- the old Money Manager installation/data is archived rather than used as a parallel writer;
- stable `v1.0.0` is cut from the exact accepted candidate.

---

## 2. Preconditions

Phase 204 may not start unless all of the following exist for the same compatible program state:

```text
M15 ReplacementCertification = GO_BETA
M16 Android Production Quality Certification = GO_RC
Phase 200 first-party contract PASS
Phase 202 CoreRegressionCertification = GO_CORE
Phase 203 StudioIntegrationCertification = GO_STUDIO
```

Any invalidated upstream certification is rerun before cutover.

---

## 3. Cutover principle

There must be **one financial writer authority at a time**.

During the final migration/cutover window:

```text
Money Manager writer
→ freeze
→ final backup/export
→ PFETL migration/reconciliation
→ PFETL writer enabled as production authority
```

Do not run both applications as independent writers and hope later reconciliation can merge them.

PFETL v1.0.0 does not include a bidirectional merge engine.

---

## 4. Cutover state machine

Model the operation explicitly:

```text
PREPARE
→ SOURCE_FREEZE
→ FINAL_SOURCE_CAPTURE
→ FINAL_MIGRATION_DRY_RUN
→ PRE_CUTOVER_RECOVERY_POINT
→ FINAL_MIGRATION_COMMIT
→ RECONCILE
→ HOUSEHOLD_PRODUCTION_ENABLE
→ CORE_VALIDATE
→ STUDIO_VALIDATE
→ ACCEPTANCE_DRILL
→ CUTOVER_COMMITTED
→ MM_RETIRED
→ STABLE_RELEASED
```

Failure before `CUTOVER_COMMITTED` must preserve a clear rollback path.

---

## 5. Cutover journal

Create a durable local cutover journal independent enough to diagnose interrupted transitions.

Conceptual fields:

```text
cutover_id
state
started_at
last_transition_at
source_backup_hash
source_lineage_id
pre_cutover_snapshot_id
post_migration_snapshot_id
household_candidate
core_candidate
studio_candidate
acceptance_decision
```

The journal contains metadata, not secrets or Evidence bytes.

---

## 6. Source freeze

Before final Money Manager capture:

1. stop entering/editing transactions in Money Manager;
2. record the freeze timestamp;
3. complete its native backup/export procedure;
4. hash the exact final `.mmbak` file;
5. retain the file read-only as historical source evidence.

Any Money Manager write after this point invalidates the final capture and requires a new final backup/migration cycle.

---

## 7. Final source inventory

Record enough source facts to prove which Money Manager state was retired:

```text
file name
size
SHA-256
capture time
source lineage
Accounts count
Categories count
Transactions count
transfer-group count
photo metadata count
other mapped record families
```

The counts are diagnostics; the hash is source-file identity.

---

## 8. Final migration dry-run

Run the already-certified M14 workflow against the frozen final source.

Dry-run must show:

- new source records since previous migration;
- safe mutable updates;
- conflicts;
- unsupported non-empty capabilities;
- Evidence/photo issues;
- projected canonical changes.

No cutover proceeds with unresolved financial hard conflicts.

---

## 9. Pre-cutover recovery point

Immediately before final migration commit, create the mandatory coordinated encrypted M11 snapshot of the current PFETL Household pair.

Verify:

- snapshot hash/inventory;
- decrypt/authentication in private validation path;
- both DB hashes;
- SQLite integrity;
- Evidence inventory.

If this recovery point cannot be created and verified, STOP.

---

## 10. Final migration commit

Use the existing M14 commit path.

Do not create a one-off production cutover importer.

Migration commit must preserve:

- source provenance;
- stable canonical IDs;
- longitudinal idempotence;
- signed Income/Expense semantics;
- transfer pairing;
- historical Categories;
- Evidence provenance.

---

## 11. Post-migration verification

Immediately after commit:

- run required internal DB integrity checks;
- verify migration report;
- verify provenance;
- run the applicable M15 reconciliation suite against the frozen final source;
- confirm no unexplained structural/financial deltas.

If final source differs materially from the earlier private reference fixtures, that is expected; certification methodology still applies.

---

## 12. Post-migration production snapshot

After successful final migration/reconciliation, create a new coordinated encrypted snapshot representing the first production-authoritative PFETL Household state.

This becomes the principal rollback/recovery artifact for the cutover.

Store/publish it using the already-certified local + SAF/Drive backup path.

Verify remote publication by exact read-back hash according to M12.

---

## 13. Production-authority switch

Only after Sections 8–12 pass, set the operational state to:

```text
HOUSEHOLD_PRODUCTION_ENABLE
```

From this moment:

- new daily transactions are entered only in PFETL Household;
- edits happen only in PFETL Household;
- Evidence is attached through PFETL Household;
- backup schedule is PFETL's schedule;
- Money Manager is no longer a writer.

This is an operational rule as important as a code rule.

---

## 14. First production transaction drill

Create a small real or explicitly marked cutover test transaction according to Shan's chosen safe procedure.

Verify:

```text
Android save
→ Daily ledger
→ Account balance
→ Search/Calendar
→ analytics contribution
→ local backup eligibility
```

If using a temporary test transaction, remove it through normal PFETL editing/deletion semantics and verify the resulting truth. Do not edit SQLite manually.

---

## 15. Transfer drill

Perform/verify at least one representative transfer workflow in production-authoritative PFETL state.

Check:

- one logical transfer UX;
- two canonical legs;
- Account-relative movement;
- no false Household Income/Expense;
- fee behavior if applicable.

---

## 16. Evidence drill

Attach a small representative Evidence document/photo to a transaction.

Verify:

- hash/deduplication path;
- retained Payload;
- Item provenance;
- Link;
- preview;
- Save Original where applicable;
- inclusion in coordinated snapshot;
- no dependency on the original external file after retention succeeds.

---

## 17. Security drill

Verify on the exact cutover build:

- cold process starts locked when security enabled;
- PIN works;
- biometric unlock works where enrolled;
- PIN fallback works;
- sensitive operation fresh-auth policy works;
- backup passphrase remains separate;
- no secrets in logs.

Do not disable security for cutover convenience.

---

## 18. Backup drill

Verify:

1. local encrypted snapshot creation;
2. SAF provider selection still valid;
3. remote temporary upload;
4. exact read-back SHA-256;
5. final rename;
6. backup history/status UI;
7. conservative retention behavior.

The first production period must not begin without a proven backup path.

---

## 19. Restore rollback drill

Before declaring cutover committed, execute a controlled restore drill using the production snapshot/recovery process on a safe test copy/device or controlled environment.

Verify:

```text
PREPARE
→ decrypt/authenticate
→ manifest/hash/integrity checks
→ candidate pair
→ COMMIT
→ reopen
→ financial smoke
```

Do not endanger the sole production copy merely to prove restore; use the already-designed safe test procedure.

---

## 20. Cutover rollback policy

Two rollback families exist and must stay distinct.

### Household data rollback

Use M11 restore to return to the pre-cutover PFETL snapshot if the final migration/canonical state is bad.

### Application/source operational rollback

If PFETL itself proves unusable before cutover commit:

- restore/retain last trusted PFETL state;
- explicitly re-enable Money Manager as temporary writer authority;
- record that cutover aborted;
- do not attempt dual-write reconciliation.

If any PFETL-only real transactions occurred after production enable, they must be deliberately accounted for before reverting writer authority. STOP and reconcile manually/through approved migration strategy rather than silently losing them.

---

## 21. Commit point

Define `CUTOVER_COMMITTED` conservatively.

It occurs only after:

- final migrated state reconciled;
- production snapshot verified;
- first production daily-use drills pass;
- backup/restore drill passes;
- Core validates new Household state;
- Studio validates new Core state;
- Shan accepts the replacement experience;
- no blocking defect remains.

Before this state, Money Manager remains rollback-capable.

After it, Money Manager is archival reference only.

---

## 22. PFETL Core production validation

Run Core against the actual cutover Household first-party contract/state.

Verify:

- source recognized;
- contract compatible;
- run succeeds;
- no duplicate lineage;
- expected new/changed records appear;
- representative Account/Income/Expense/transfer totals agree;
- observability lineage is complete.

A test-fixture-only `GO_CORE` is insufficient for retirement.

---

## 23. Analytics Studio production validation

Refresh/open Studio against the production Core result.

Verify representative:

- latest transaction;
- Account balance;
- Income/Expense period;
- Search;
- transfer behavior;
- Evidence/document path if integrated;
- diagnostics candidate identity.

No stale legacy Money Manager data may masquerade as current production truth.

---

## 24. Windows companion production validation

Open the production `.pfhhsnapshot` using the Windows companion.

Verify:

- decrypt/stage;
- READONLY + `query_only` boundary;
- Transactions;
- Search;
- Calendar;
- Accounts;
- Analytics;
- Evidence preview/Save Original;
- before/after staged DB hashes unchanged.

The companion must remain incapable of mutating production truth.

---

## 25. Android daily-use acceptance drill

Shan performs the actual replacement journey on the RC candidate:

- open/unlock;
- review Daily;
- add Income;
- add Expense;
- add Transfer;
- edit one transaction;
- delete/undo according to product semantics;
- use Category and Account pickers;
- Search;
- Calendar;
- Accounts;
- analytics;
- Budget where used;
- Evidence;
- Settings;
- backup status.

The purpose is not to re-test every unit. It answers:

```text
Would I willingly use this instead of Money Manager tomorrow?
```

---

## 26. Shan acceptance decision

Record an explicit user acceptance result:

```text
SHAN_ACCEPTS_REPLACEMENT
SHAN_REJECTS_REPLACEMENT
```

Acceptance requires no known blocker that would make Shan return to Money Manager for ordinary daily finance entry.

A rejection is a legitimate NO-GO. Do not cut stable simply because engineering gates pass.

---

## 27. Replacement completeness review

Before retirement, review the Money Manager parity/capability inventory from M15.

Every required capability must be one of:

```text
PFETL_SUPERSEDES
PFETL_MATCHES
INTENTIONALLY_NOT_USED_NOT_REQUIRED
```

There must be no:

```text
REQUIRED_MISSING
```

for Shan's actual workflow.

This protects against a technically impressive app that forgot one boring daily feature.

---

## 28. PFETL-native superiority check

Confirm the replacement now provides meaningful capabilities beyond the old app, including the program's intentionally added advantages where implemented:

- durable first-class retained Evidence;
- coordinated encrypted two-database recovery;
- verified off-device backup publication;
- deterministic migration provenance;
- modern premium Android UX;
- accessibility/reduced-motion/large-text certification;
- read-only Windows companion;
- PFETL Core first-party integration;
- Analytics Studio integration;
- stronger diagnostics/reconciliation lineage.

This is not marketing language. Each claimed advantage needs implemented evidence.

---

## 29. Money Manager retirement action

After `CUTOVER_COMMITTED` and Shan acceptance:

1. retain final `.mmbak` source backup with SHA-256;
2. retain any required original photo files/source evidence separately according to privacy/backup policy;
3. record the source lineage/final capture metadata;
4. disable routine Money Manager backup automation if still active;
5. remove Money Manager from the daily-entry workflow;
6. optionally uninstall the app only after the archival evidence and rollback decision are satisfactory.

Do **not** delete the final source evidence just because the app is retired.

Retirement means "not an operational authority," not "erase history."

---

## 30. No dual-write period

After retirement:

```text
PFETL Household = only daily writer
```

If Money Manager is opened for historical inspection, do not enter/edit new data.

Any accidental post-retirement source write is treated as an external divergent source and requires deliberate reconciliation, not automatic merge.

---

## 31. Stable release candidate identity

The exact build accepted during cutover must map to the stable release commit.

Do not perform broad code changes after acceptance and then tag a different build `v1.0.0` without rerunning affected gates.

Allowed post-acceptance changes before tag are limited to release metadata that cannot alter runtime semantics, according to repository policy.

---

## 32. Stable release gate

Conceptually:

```text
StableReleaseCertification
  m15Replacement = PASS
  m16AndroidQuality = PASS
  householdReadContract = PASS
  coreIntegration = GO_CORE
  studioIntegration = GO_STUDIO
  finalMigration = PASS
  finalReconciliation = PASS
  backupRestore = PASS
  windowsCompanion = PASS
  productionCore = PASS
  productionStudio = PASS
  shanAcceptance = ACCEPT
  rollback = PROVEN
  moneyManagerRetirement = COMPLETE
  blockingDefects = 0
  decision
```

Decision:

```text
GO_STABLE
NO_GO_STABLE
```

---

## 33. NO-GO conditions

Any of these blocks stable release:

- unexplained financial delta;
- missing/duplicate transaction;
- unresolved final migration conflict;
- invalid backup/recovery path;
- Core production regression;
- Studio production mismatch;
- Windows write boundary failure;
- Android crash/ANR/security blocker;
- broken daily-entry workflow;
- open P0/P1 from any relevant certification;
- Shan rejects replacement;
- rollback not proven;
- final Money Manager source not safely archived.

Do not downgrade severity to meet the release date.

---

## 34. Rollback rehearsal record

The final cutover evidence must state:

```text
rollback trigger
rollback owner/user action
recovery artifact
expected data-loss window
Money Manager re-enable rule
Core rollback rule
Studio rollback rule
```

For a single-user product, "owner" may simply be Shan, but the sequence still needs to be unambiguous.

---

## 35. Post-cutover monitoring window

After `CUTOVER_COMMITTED` but before final archival cleanup, perform an intentional short stabilization observation across normal use.

Check:

- several transaction entries;
- scheduled backup opportunity;
- app restart/cold unlock;
- Core run;
- Studio refresh;
- one Windows snapshot browse when practical.

This is not background autonomous work. It is an implementation-time acceptance checklist performed by Shan before final retirement confirmation.

---

## 36. Release tag rule

Only after `GO_STABLE`:

1. verify clean release commit;
2. verify central version source = `1.0.0`;
3. increment Android `versionCode` according to policy;
4. run complete release verification;
5. build exact Android and Windows artifacts;
6. verify artifacts report the same semantic product version;
7. archive certification references;
8. create annotated Git tag `v1.0.0`;
9. add the real release-history row with actual date/commit/artifacts.

Planning completion never authorizes the tag.

---

## 37. Release artifact smoke

Install/use the exact stable artifacts.

### Android

- install/upgrade;
- unlock;
- Daily;
- transaction save;
- transfer;
- Search;
- Accounts;
- analytics;
- Evidence;
- backup status;
- restart.

### Windows

- install/package launch;
- open production snapshot;
- browse required surfaces;
- Evidence Save Original;
- prove DB hashes unchanged.

---

## 38. Documentation finalization

Update the repository plan/release ledger at implementation time:

- mark Phases 200–204 complete;
- mark M17 complete;
- append actual `v1.0.0` release record;
- record stable tag/commit/artifacts;
- record Money Manager retirement date/state;
- document the supported Core/Studio integration contract version.

Do not rewrite historical phase authority into release notes.

---

## 39. Operational documentation

Ensure concise user-operational guidance exists for Shan covering:

- daily authority = PFETL Household;
- Android backup/restore;
- Windows snapshot use;
- Core refresh/run path;
- Studio refresh path;
- where final Money Manager source backup is archived;
- what to do if a severe defect appears after cutover.

The product should not require reading 204 phase documents to survive a laptop/phone incident.

---

## 40. Security/privacy cleanup

Before stable release:

- remove test credentials;
- remove private MMBAK/screenshot fixtures from distributable artifacts;
- verify no private absolute paths embedded;
- verify logs/traces redact secrets/private content according to policy;
- verify temporary decrypted snapshot staging cleanup;
- verify signing/release secrets are not in repository.

---

## 41. Private archaeology artifacts

The two historical MMBAKs and Money Manager screenshot corpus remain private certification/archaeology inputs.

They are not packaged into the released application or public test artifacts.

Only derived non-personal fixtures may live in repository tests.

---

## 42. Final architecture invariants

At v1.0.0, reaffirm:

```text
Android = sole Household writer
Windows = read-only companion
Core = read consumer/processor through first-party contract
Studio = read/analytics consumer through supported Core path
household.db + household_evidence.db = one coordinated recovery unit
exact money = no float
Evidence = retained bytes + provenance + links
Money Manager = archived historical source, not authority
```

Any implementation that ends with a different authority graph has not completed this plan.

---

## 43. Full-program acceptance questions

Before `GO_STABLE`, answer YES to all:

1. Can Shan perform every required daily Money Manager job in PFETL Household?
2. Are financial balances and flows reconciled exactly?
3. Are transfers/cards/opening balances/budgets represented correctly?
4. Is Evidence more durable than the old path-based model?
5. Can the Household be recovered from verified backups?
6. Is Android pleasant and production-quality for daily use?
7. Can Windows inspect the Household without mutation risk?
8. Can PFETL Core consume Household without private-schema coupling?
9. Does Analytics Studio show the same reconciled truth?
10. Is there a proven rollback path?
11. Is Money Manager no longer required for any ordinary Shan workflow?
12. Does PFETL provide meaningful capabilities beyond Money Manager?

Any NO is a cutover blocker or requires an explicit intentional-not-required decision backed by the M15 inventory.

---

## 44. Final completion checklist

- [ ] All prerequisites reference the same compatible candidate chain.
- [ ] Money Manager source freeze recorded.
- [ ] Final `.mmbak` captured and SHA-256 archived.
- [ ] Final migration dry-run has no unresolved financial conflict.
- [ ] Verified pre-cutover PFETL snapshot exists.
- [ ] Final migration commit succeeds through M14 path.
- [ ] Final source-to-Household reconciliation passes.
- [ ] Verified post-migration production snapshot exists.
- [ ] Off-device publication verified by read-back hash.
- [ ] PFETL becomes sole daily writer.
- [ ] First production transaction drill passes.
- [ ] Transfer drill passes.
- [ ] Evidence drill passes.
- [ ] Security drill passes.
- [ ] Backup drill passes.
- [ ] Restore/rollback drill passes safely.
- [ ] Core production validation passes.
- [ ] Studio production validation passes.
- [ ] Windows production snapshot validation passes.
- [ ] Shan daily-use acceptance drill passes.
- [ ] `SHAN_ACCEPTS_REPLACEMENT` recorded.
- [ ] Required Money Manager capability inventory has no `REQUIRED_MISSING`.
- [ ] PFETL-native superiority claims are evidence-backed.
- [ ] Final Money Manager source evidence safely archived.
- [ ] Money Manager removed from daily writer workflow.
- [ ] No dual-write period remains.
- [ ] Zero open blocking P0/P1 defects.
- [ ] Stable release artifacts smoke-tested.
- [ ] Security/privacy release cleanup complete.
- [ ] `StableReleaseCertification.decision == GO_STABLE`.
- [ ] `v1.0.0` tagged only from the accepted candidate.
- [ ] README release ledger updated with real metadata.

---

## 45. Program completion statement

When every Phase-204 gate passes:

```text
PFETL Household v1.0.0
= Shan's authoritative household-finance application
= certified Money Manager replacement
= integrated PFETL first-party source
= recoverable production system
```

Money Manager is retired from operational use and retained only as historical source evidence/rollback archaeology.

---

## 46. End of planned program

Phase 204 is the final numbered phase of this v1.0.0 program.

Future work begins from real post-v1.0 needs and production evidence. It must not reopen settled architecture casually or extend the phase count merely because a roadmap feels incomplete.

After this phase authority is authored, the planning program requires one final **001–204 end-to-end QA pass** before implementation is treated as fully planned. That QA should verify milestone progression, phase handoffs, Money Manager capability coverage, PFETL-only advantages, contradictions, missing functionality and whether the complete program genuinely earns the replacement promise made in this phase.
