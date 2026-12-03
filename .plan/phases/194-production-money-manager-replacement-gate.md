# Phase 194 - Production Money Manager Replacement Gate

**Target release:** `v1.0.0-beta.1`  
**Expected effort:** 12-18 focused hours  
**Previous:** Phase 193 - Live-Screenshot UX Flow and Modernization Audit  
**Next:** Phase 195 - Critical-Journey Macrobenchmark Suite  
**Risk:** Critical - prerelease cut decision  
**Release result:** PFETL Household becomes a certified Money Manager replacement candidate only when one unchanged candidate build/state passes structural, financial, recovery, workflow and UX gates with zero unexplained financial delta and zero open blocking replacement gaps; only then may `v1.0.0-beta.1` be tagged.

## 1. Outcome

Close M15 with an explicit **GO / NO-GO** replacement decision.

This phase does not add a new finance feature.

It proves that all prior work composes into one trustworthy candidate.

The release meaning is deliberately strong:

```text
v1.0.0-beta.1
= Money Manager replacement/parity candidate certified
+ still awaiting M16 production performance/accessibility/visual certification
+ still awaiting M17 PFETL ecosystem cutover and final retirement
```

## 2. Gate principle

A replacement certificate is valid only if all required evidence refers to:

```text
same application build
same schema versions
same migrated Household candidate lineage
same canonical state generation/fingerprint
same Evidence database state
```

Do not combine a PASS balance report from one database state with a PASS UX run from another materially changed build and call the result certified.

## 3. Required M15 evidence pack

Phase 194 consumes:

```text
Phase 186 StructuralReconciliationReport
Phase 187 AccountBalance reconciliation results
Phase 188 Income/Expense reconciliation results
Phase 189 Transfer/Fee/Opening reconciliation results
Phase 190 Specialized finance reconciliation results
Phase 191 Evidence/Recovery reconciliation results
Phase 192 WorkflowParityMatrix
Phase 193 UxParityAudit
```

Plus:

- Phase-185 migration run/commit report;
- migration source/snapshot IDs;
- candidate build/version/commit identity;
- current schema versions;
- verification command results;
- private fixture execution summary.

## 4. No stale evidence

Before evaluating the gate, verify every report's Household/build state reference.

If any report is stale:

```text
NO-GO
-> rerun affected certification
```

Do not manually waive staleness because "nothing important changed".

## 5. Financial zero-delta gate

Absolute release requirement:

```text
unexplained financial delta = 0
```

Across:

- every migrated Account;
- Income;
- Expense;
- Category/period analytics;
- transfers;
- transfer fees;
- opening balances;
- Budgets where mapped;
- currency conversion facts where mapped;
- card statement/remaining-due calculations where applicable.

No epsilon.
No percentage tolerance.
No "close enough".

## 6. Structural gate

Require PASS for:

- migration entity-map uniqueness;
- target existence;
- referential integrity;
- Category resolution for reference fixture;
- TransactionKind populations;
- transfer aggregate shape;
- Evidence provenance outcomes;
- stable longitudinal identity.

Any unresolved structural defect that could alter financial interpretation is NO-GO.

## 7. Signed correction gate

Explicit release assertions:

```text
23 later reference negative Income rows
-> remain canonical INCOME with negative signed amount

1 later reference negative Expense row
-> remains canonical EXPENSE rebate/correction
```

These are permanent regression anchors for the private certification pair.

Any normalization/misclassification is NO-GO even if totals happen to cancel elsewhere.

## 8. Transfer gate

Require:

```text
161 later reference txUidTrans groups
-> 161 TransferPairs
-> each exactly one OUT + one IN
```

and longitudinal:

```text
146 earlier pairs retain identity
+ 15 new later pairs
```

Any heuristic pairing evidence is NO-GO.

## 9. Opening-balance gate

Require:

```text
49 later reference opening rows
-> 49 canonical OPENING_BALANCE transactions
```

with exact signed Account contribution and zero ordinary Income/Expense contribution.

No hidden duplicate Account seed balance is allowed.

## 10. Account gate

Every migrated Account must have:

```text
expected raw balance == actual raw balance
```

in native exact currency.

Asset/liability/card display projection cannot substitute for raw reconciliation.

Any single unexplained Account delta is NO-GO.

## 11. Analytics gate

Require exact agreement for representative and aggregate:

- Income totals;
- Expense totals;
- signed correction behavior;
- Category distribution/ranking;
- Category detail/trend;
- summary-to-drill-down membership;
- period boundaries;
- transfer/opening exclusion.

The app must not present contradictory numbers between summary and detail.

## 12. Specialized finance gate

Require PASS for all source-supported/mapped:

- credit-card classification/behavior;
- statement/remaining-due semantics;
- debit-card funding relationships;
- Budget identity/amount/progress;
- Currency identity/main-role/exact rates;
- Tag/remaining used state;
- installment/automation absence where source coverage is `OBSERVED_EMPTY`.

Unsupported nonempty source behavior cannot be silently waived.

## 13. Evidence gate

For source PHOTO provenance:

```text
bytes retained -> byte/hash/link integrity PASS
bytes unavailable -> explicit unresolved provenance, no fake payload
```

For all retained Evidence:

- SHA-256 reconstruction PASS;
- chunk inventory PASS;
- orphan integrity PASS;
- Save Original exact-copy check PASS for sampled payloads.

## 14. Recovery gate

A fresh snapshot from the candidate must:

- include both databases;
- pass manifest/hash/inventory verification;
- authenticate/decrypt correctly;
- restore through PREPARE/COMMIT;
- preserve canonical IDs;
- survive required process-death drills;
- never expose a mixed old/new DB pair as authoritative;
- reproduce zero-delta financial reconciliation after restore.

Any recovery uncertainty is NO-GO.

## 15. Windows companion smoke gate

Using the same certified snapshot:

- Windows opens the artifact;
- key read-only surfaces function;
- Evidence browse/Save Original works for retained payloads;
- staged DBs remain byte-identical before/after session;
- representative write probes fail.

Windows remains a companion, not a mutation authority.

## 16. Behavioral parity gate

Phase 192 must report:

```text
open P0 workflow gaps = 0
open P1 workflow gaps = 0
```

Every required Money Manager job must be:

```text
PASS_EQUIVALENT
PASS_BETTER
PASS_INTENTIONAL_DIFFERENCE
```

with a documented route in PFETL.

## 17. UX replacement gate

Phase 193 must report:

```text
open UX-P0 = 0
open UX-P1 = 0
```

Core Android journeys must be usable in required theme/text/accessibility states.

M16 may still own:

- benchmark optimization;
- Baseline Profile tuning;
- nonblocking recomposition/memory hardening;
- comprehensive accessibility certification;
- final premium visual/motion/haptic polish.

But M15 cannot defer a UX defect severe enough that the user would reasonably keep Money Manager as the operational app.

## 18. Private reference longitudinal gate

Execute the full private certification sequence:

```text
earlier MMBAK
-> migrate into fresh PFETL lineage
-> reconcile

later MMBAK
-> continue same lineage
-> reconcile
```

Required longitudinal facts:

```text
Accounts       72 -> 75
Categories    209 -> 212
Transactions 1183 -> 1355
TransferPairs 146 -> 161
Opening rows    49 -> 49
```

All earlier 1,183 source transaction UIDs must retain their canonical mappings.

## 19. Source immutability gate

Hash both MMBAK fixtures before and after the private certification run.

Required:

```text
SHA256 before == SHA256 after
```

M15 is never allowed to mutate the source backups.

## 20. Candidate build identity

Record at least:

```text
version = 1.0.0-beta.1 candidate
VCS commit
build variant
Android package/version code
shared schema versions
snapshot format version
migration/reconciliation schema versions where applicable
```

Do not certify an untraceable local build.

## 21. Verification command gate

Run the canonical repository commands available by this point:

```text
./gradlew verifyFast
./gradlew verifyFull
./gradlew verifyVisual
```

Run `verifyPerformance` where the existing harness already enforces relevant smoke gates, but M16 remains the dedicated performance-certification milestone.

Any failing required verification command is NO-GO unless the failure is proven unrelated environmental infrastructure and the same coverage is reproduced by an approved equivalent run.

## 22. Static architecture audit

Before release, search production code for prohibited/replacement-threatening patterns including:

```text
Double/Float for canonical money
abs() used to repair transaction/liability sign truth
negative INCOME -> EXPENSE conversion
transfer pairing by date/amount/name/adjacency
source UID used directly as canonical UUID without mapping contract
Windows mutation repository/use case
live DB file copied directly for backup
Google Drive REST/OAuth token architecture reintroduced for B1
app PIN reused as backup passphrase
fake EvidencePayload with no source bytes
reverse-SQL migration rollback
auto-delete of unknown remote backup files
```

Every hit must be removed or proven safe and unrelated.

## 23. Release-blocking defect classes

NO-GO if any open defect is:

```text
FINANCIAL_TRUTH
IDENTITY_OR_PROVENANCE
RECOVERY_OR_CORRUPTION
SECURITY_BOUNDARY
REQUIRED_WORKFLOW
REPLACEMENT_UX_P0_P1
SOURCE_MUTATION
READONLY_BOUNDARY
```

Do not release beta with a known financial correctness defect simply because a workaround exists.

## 24. Allowed nonblocking beta backlog

Items may remain for M16 only when they do not alter required correctness/replacement capability, for example:

- measurable but nonblocking startup/scroll optimization;
- final Baseline Profile tuning;
- broader accessibility edge-case sweep beyond already usable core flows;
- final visual spacing/motion polish;
- large-data optimization beyond current acceptable threshold;
- cosmetic Windows polish not affecting read-only function.

Every deferred item gets an owner phase (195-199), not a vague "later" label.

## 25. Replacement drill

Perform one controlled multi-day-style replacement drill using a certified migrated candidate.

Minimum sequence:

```text
Day/session 1:
open migrated Household
browse ledger/accounts/analytics
create Income
create Expense
create transfer
attach Evidence

Day/session 2 simulation:
reopen after lock/cold process
search prior entries
edit one allowed transaction
inspect card/budget state
create Backup Now snapshot

Recovery drill:
restore certified snapshot in controlled environment
rerun key reconciliation
open Windows companion

Final:
confirm no required operation depended on Money Manager
```

Use test/new transactions that can be safely discarded/restored in the certification environment.

## 26. Certification artifact

Produce one immutable local `ReplacementCertification` summary conceptually:

```kotlin
data class ReplacementCertification(
    val certificationId: CertificationId,
    val candidateBuild: BuildIdentity,
    val householdStateRef: HouseholdStateRef,
    val migrationSourceId: MigrationSourceId,
    val migrationSnapshotId: MigrationSnapshotId,
    val reconciliationRunIds: List<ReconciliationRunId>,
    val structuralResult: GateResult,
    val financialResult: GateResult,
    val recoveryResult: GateResult,
    val workflowResult: GateResult,
    val uxResult: GateResult,
    val openBlockingDefects: Int,
    val decision: ReplacementDecision,
    val decidedAt: Instant,
)
```

Decision:

```text
GO_BETA
NO_GO
```

No ambiguous `PARTIAL_PASS` release decision.

## 27. Certification summary UX

Expose a local developer/operations summary:

```text
Money Manager Replacement Certification
Candidate: v1.0.0-beta.1
Structural: PASS
Financial: PASS
Recovery: PASS
Workflow: PASS
UX: PASS
Blocking defects: 0
Decision: GO
```

If NO-GO, show failed gate families and typed defect IDs, not a vague red banner.

## 28. Version/tag rule

Only after `GO_BETA`:

1. ensure working tree/release procedure matches repository policy;
2. set/verify central version source for `v1.0.0-beta.1`;
3. run required clean verification;
4. build release artifacts as defined by repository/release process;
5. tag `v1.0.0-beta.1` only after the gate evidence is complete.

Planning completion alone never authorizes the tag.

## 29. README/release ledger update at implementation time

When the release is actually cut:

- check the completed M15 phases in the README ledger;
- record the release in Release history with actual date/tag/commit/artifacts;
- do not pre-fill fictional release metadata during planning.

## 30. Architecture amendment rule

If the gate exposes a contradiction in an earlier plan:

```text
STOP
-> identify owning contract
-> amend authority deliberately
-> propagate consequences
-> implement/fix
-> rerun affected certification
```

Do not weaken a gate just to preserve schedule.

## 31. Security review

Reconfirm:

- app PIN verifier one-way and salted/KDF-backed;
- biometric path Keystore-bound;
- cold protected process starts locked;
- backup passphrase remains separate;
- migration/restore sensitive operations require appropriate fresh auth;
- no secrets/private transaction content in logs;
- Windows remains read-only.

M16 is not an excuse to defer a known security-boundary break.

## 32. Performance sanity before M16

Even though M16 owns final certification, M15 candidate must already be reasonably usable:

- no ANR during normal critical journey;
- no obvious main-thread source migration/reconciliation work;
- no catastrophic ledger/search/account jank on representative data;
- snapshot/recovery operations show bounded progress/state;
- Evidence preview/reconstruction does not exhaust memory for representative files.

If daily use is materially broken, beta gate fails.

## 33. Accessibility sanity before M16

Core flows must already work with:

- TalkBack/basic semantics;
- large text;
- non-color state cues;
- sufficiently sized touch targets;
- reduced motion where required.

Phase 198 deepens certification; it does not rescue an inaccessible beta core journey.

## 34. Final completion checklist

- [ ] All Phase 186-193 artifacts refer to the same valid candidate state/build.
- [ ] Structural gate PASS.
- [ ] Every migrated Account has zero unexplained monetary delta.
- [ ] Income/Expense/category/period analytics gate PASS.
- [ ] Transfer/fee/opening-balance gate PASS.
- [ ] Cards/debit/budget/currency specialized gate PASS.
- [ ] Evidence byte/inventory gate PASS.
- [ ] Snapshot/restore/recovery gate PASS.
- [ ] Windows read-only snapshot smoke PASS.
- [ ] Workflow parity has zero open P0/P1.
- [ ] UX audit has zero open UX-P0/P1.
- [ ] Earlier->later longitudinal identity gate PASS.
- [ ] Both MMBAK source hashes unchanged.
- [ ] Canonical Gradle verification gates PASS.
- [ ] Static prohibited-pattern audit clean.
- [ ] Open blocking defects = 0.
- [ ] Replacement drill completes without Money Manager.
- [ ] `ReplacementCertification.decision == GO_BETA` before tagging.

## 35. M15 release result

When every checklist item passes:

```text
M15 complete
PFETL Household = certified Money Manager replacement candidate
release target   = v1.0.0-beta.1
```

This does **not** retire Money Manager yet.

Retirement is deliberately reserved for Phase 204 after M16 production certification and M17 PFETL Core/Analytics Studio integration/cutover.

## 36. Handoff

Phase 195 starts M16 - Android Production Quality Certification - with a financially reconciled, recoverable and behaviorally replacement-capable beta candidate. M16 may optimize and polish that candidate, but it must not change financial semantics merely to improve benchmark or UI results. Any semantic change invalidates the affected M15 certification and requires rerun before `v1.0.0-rc.1`.
