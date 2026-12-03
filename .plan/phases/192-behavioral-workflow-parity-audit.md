# Phase 192 - Behavioral Workflow Parity Audit

**Target release:** `v1.0.0-beta.1`  
**Expected effort:** 12-18 focused hours  
**Previous:** Phase 191 - Evidence and Snapshot Recovery Reconciliation  
**Next:** Phase 193 - Live-Screenshot UX Flow and Modernization Audit  
**Risk:** High - replacement capability gaps  
**Release result:** A workflow-by-workflow parity matrix proves that PFETL Household can perform every Money Manager behavior required by the user's real operating model, while explicitly classifying intentionally unused or intentionally improved workflows instead of chasing meaningless feature-count parity.

## 1. Outcome

Move from data correctness to **operational replacement capability**.

Phases 186-191 prove that the migrated candidate is structurally, financially and recoverably correct.

Phase 192 asks:

```text
Can the user actually live in PFETL Household day to day
without returning to Money Manager for a required workflow?
```

This is a behavior audit, not a pixel audit. Phase 193 owns detailed interaction/visual modernization.

## 2. Replacement-parity philosophy

Parity does **not** mean every Money Manager setting or implementation detail must exist.

Each observed/reference behavior is classified as one of:

```text
REQUIRED_EQUIVALENT
REQUIRED_BETTER
INTENTIONALLY_DIFFERENT
NOT_USED_BY_PRIMARY_USER
SOURCE_ONLY / NOT_RELEVANT
DEFERRED_BLOCKING
```

Only the first three may be accepted at the replacement gate.

`DEFERRED_BLOCKING` prevents Phase 194 PASS.

`NOT_USED_BY_PRIMARY_USER` is allowed only when the planning authority already froze that scope or the user explicitly confirms it. Do not opportunistically mark hard features unused.

## 3. Evidence sources

The audit consumes:

- `.plan/README.md` product/workflow authority;
- completed canonical phase behavior;
- M15 PASS candidate state;
- the 38-screen Money Manager screenshot corpus;
- private reference MMBAK only where a workflow depends on real migrated state;
- actual PFETL Android build/repository state at implementation time.

The screenshot corpus is evidence of observed workflow and information architecture, not a license to copy proprietary visual assets verbatim.

## 4. Parity matrix contract

Create one durable matrix row per workflow/capability:

```kotlin
data class WorkflowParityRow(
    val capabilityId: String,
    val referenceEvidence: List<ParityEvidenceRef>,
    val requirementClass: RequirementClass,
    val pfetlEntryPoint: String,
    val expectedOutcome: String,
    val testCaseIds: List<String>,
    val result: ParityResult,
    val gapCode: String?,
)
```

Statuses:

```text
PASS_EQUIVALENT
PASS_BETTER
PASS_INTENTIONAL_DIFFERENCE
FAIL_MISSING
FAIL_INCORRECT
BLOCKED
NOT_APPLICABLE
```

## 5. No feature-count scoring

Do not produce:

```text
PFETL has 92% of Money Manager features
```

A missing daily transaction-edit workflow is more important than ten unused settings.

Phase 194 requires **zero blocking required-workflow gaps**, not a percentage threshold.

## 6. Core navigation workflow set

The live corpus shows Money Manager navigation across:

```text
Daily
Calendar
Monthly
Total
Note
Stats
Accounts
More / Settings
```

PFETL does not need the same tab labels/order, but must provide efficient access to the equivalent required jobs.

Audit:

- primary ledger/home entry;
- calendar-based browsing;
- monthly summary/browse;
- total/summary analytics;
- notes if retained in PFETL scope;
- statistics/analytics;
- Accounts workspace;
- configuration/operations.

## 7. Daily ledger behavior

Required user journey:

```text
open app
-> see current period/day ledger
-> identify Income/Expense/Transfer clearly
-> inspect amount/account/category/description as designed
-> navigate adjacent dates/periods
-> open transaction detail
-> create new transaction quickly
```

Audit also:

- running/period totals if PFETL exposes them;
- sign/color semantics do not replace textual accessibility;
- transfer collapses logically where global ledger contract requires;
- opening balance is distinguishable from ordinary Income/Expense.

## 8. Transaction creation triad

The screenshot corpus shows one entry surface switching among:

```text
Income
Expense
Transfer
```

PFETL may use separate routes or a unified composer, but must preserve fast access and correct fields.

Audit all three from cold navigation to successful save.

## 9. Income entry workflow

Required behavior:

- financial date selection;
- exact amount entry including signed correction path where allowed;
- Income Category selection;
- Account selection;
- optional description/payee according to PFETL model;
- Tags where used;
- optional time according to settings;
- validation and save;
- resulting ledger/analytics/account state visible immediately.

Negative Income correction need not be the default happy-path UI, but there must be an intentional way to represent the canonical signed model without corruption.

## 10. Expense entry workflow

Audit:

- exact amount;
- Expense Category;
- Account;
- description/autocomplete;
- Tag;
- optional time;
- rebate/correction representation;
- card Account usage;
- installment option where eligible;
- continuation/rapid-entry flow if earlier phase owns it.

## 11. Category selector parity

Reference screenshots show hierarchical Category selection with parent/child navigation.

PFETL requirement:

```text
fast hierarchical selector
not a generic enormous dropdown
```

Audit:

- parent/child browsing;
- search if implemented;
- active vs historical Categories;
- Income and Expense trees separated semantically;
- selection state clear;
- large category sets remain responsive.

## 12. Account selector parity

Reference UI exposes grouped Accounts and many Accounts.

Audit:

- grouping;
- assets/liabilities/cards/instruments readable;
- archived/hidden selector policy;
- current Account context;
- search/recent behavior if implemented;
- no accidental selection of a debit instrument as an independent funding balance when model says otherwise.

## 13. Transfer entry workflow

Required:

```text
select source Account
select destination Account
enter exact amount
handle cross-currency only through supported canonical path
optional fee according to policy
save one logical transfer
```

Post-save:

- global ledger behaves as one logical transfer;
- Account views show relative OUT/IN movement;
- Income/Expense analytics stay semantically correct.

## 14. Installment workflow

Reference corpus shows an installment entry/configuration surface.

Audit PFETL-native installment behavior required by earlier plan:

- eligibility constraints;
- installment count/period input;
- exact deterministic split;
- remainder rule;
- card-cycle participation where applicable;
- edit/cancel behavior defined by canonical phases.

Do not require imported historical source to fabricate active schedules if M14 found none.

## 15. Repeat/automation workflow

The reference corpus shows repeat-frequency choices including daily/weekly/monthly/yearly-style schedules.

The live screenshot corpus proves repeat-rule capability, while the private MMBAK reference has an empty `REPEATTRANSACTION` table. PFETL planning already includes its own automation/recurrence capability.

Audit according to the existing phase authority, not screenshot breadth or empty source schema alone.

Classify any Money Manager-only frequency that PFETL intentionally omits with an explicit reason; do not silently ignore it.

## 16. Bookmarks/templates workflow

Reference corpus contains a Bookmarks surface.

PFETL canonical equivalent is the transaction-template/bookmark domain from M2.

Audit:

```text
create/reuse template
prefill appropriate fields
edit before save
no stale financial identity copied accidentally
```

The result may be a better PFETL interaction than Money Manager while preserving the job.

## 17. Calendar workflow

Reference corpus shows a month calendar with financial values on days.

Audit PFETL:

- navigate month;
- identify days with activity;
- select a day;
- view ledger for selected date;
- add transaction in date context;
- correct Income/Expense summary semantics;
- accessibility of day cells and amounts.

## 18. Monthly workflow

Reference screenshots show month-by-month Income/Expense/Total-style summary rows.

Audit:

- month navigation;
- per-month exact totals;
- drill-through to underlying transactions;
- current period highlighting;
- year transition;
- no transfer/opening-balance pollution of ordinary Income/Expense.

## 19. Total/Budget summary workflow

Reference Total screen includes Budget information and categorized Expense summary.

PFETL equivalent must let the user understand:

- period Income;
- period Expense;
- budget status;
- ranked/category contributions;
- Accounts or other summary cards according to PFETL design;
- drill-down.

Behavioral parity is about answering the same financial questions, not cloning the exact card layout.

## 20. Search workflow

Reference corpus shows a search screen with filters including:

```text
Period
Account
Category
Amount range
Tag
```

and a compound filter UI.

Audit PFETL search engine/UI for equivalent required dimensions from M5.

Required properties:

- filter composition deterministic;
- result counts/content correct;
- clear active filters;
- reset/clear behavior;
- fast enough on representative large history;
- no mutation from search.

## 21. Analytics workflow

Reference statistics screens show:

```text
Weekly / Monthly / Annually / Period
category distribution
ranked categories
category detail
trend chart
underlying transactions
```

Audit PFETL M6 flows end to end:

```text
summary -> category -> trend/detail -> transactions
```

with financial totals already certified by Phase 188.

## 22. Account overview workflow

Reference corpus shows Accounts separated into assets/liabilities and many grouped Accounts with totals.

Audit:

- assets/liabilities distinction;
- grouped sections;
- balance/outstanding presentation;
- total/net position according to PFETL policy;
- archived/hidden behavior;
- open Account detail.

## 23. Account detail workflow

Reference Account detail exposes:

```text
Daily
Monthly
Annually
```

with deposit/withdrawal/total/balance and transactions.

PFETL M7 must support the same decision job:

- understand movement over time;
- inspect deposits/withdrawals;
- see balance evolution;
- drill to transactions;
- card-specific fields where relevant.

Desktop Windows may present a denser version; Android remains authoritative daily product.

## 24. Configuration navigation

Reference Configuration surface includes observed entry points for:

```text
Accounts
Account Groups
Account Settings
Deleted account group/accounts
Transfer-Expense setting
Card expenses display config
Category/Repeat
Income Category Setting
Expense Category Setting
Subcategory
Budget Setting
Tag Settings
Repeat Setting
Main Currency Setting
... general configuration
```

PFETL should not reproduce a giant settings dump if earlier phases provide better grouping.

Audit discoverability of every required setting/job.

## 25. Account Group management

Reference screens show Account Group list, add/edit/reorder/delete affordances and group type choices.

Audit canonical PFETL:

- create/edit group;
- order if supported;
- assign Accounts;
- archive/delete historical policy;
- card-group behavior where relevant;
- no destructive loss of referenced Accounts/history.

## 26. Account management

Reference Add Account flow shows group, name, amount/currency and description-style fields.

PFETL audit:

- create appropriate Account behavior/classification;
- currency;
- opening balance through canonical transaction semantics;
- group;
- settings/visibility/include-in-totals;
- card/debit specialized configuration;
- edit/archive without rewriting history.

## 27. Transfer-expense and card display settings

The screenshot corpus explicitly shows:

- transfer-expense configuration by Account;
- card-expense display configuration choices.

Audit that PFETL's equivalent policy is explicit, understandable and financially consistent.

Do not preserve a Money Manager toggle if PFETL's architecture solves the job more clearly, but document the intentional difference.

## 28. Category settings workflow

Reference shows separate Income/Expense Category management and subcategory setting.

Audit:

- create/rename/reorder/archive Category according to canonical rules;
- parent/child behavior;
- historical transaction retention;
- active selector behavior;
- Income/Expense kind safety.

## 29. Budget settings workflow

Reference corpus shows per-category/total budget values.

Audit PFETL:

- create/edit Budget;
- exact amount;
- target;
- period;
- progress display;
- delete/archive lifecycle;
- analytics linkage.

Migrated reference Budgets from Phase 190 should be browsable and editable according to normal canonical behavior after migration.

## 30. Security workflow

Reference passcode screen shows:

```text
passcode on/off
change passcode
biometrics
request passcode timing
```

PFETL M10 equivalent must audit:

- enable/change/disable app PIN;
- biometric enable/fallback;
- lock on cold process;
- auto-lock timing according to PFETL policy;
- fresh authentication for sensitive operations;
- no confusion with backup passphrase.

PFETL may intentionally use stronger security UX than Money Manager.

## 31. General settings workflow

Reference corpus includes general preferences such as:

- main/sub currency;
- start screen;
- month/week start;
- carry-over;
- swipe/date behavior;
- Income/Expense color settings;
- time input;
- description visibility;
- autocomplete;
- input order;
- note button;
- passcode entry point.

Audit only settings that PFETL authority actually adopted.

Do not create hundreds of preferences solely for superficial parity.

## 32. Backup/restore workflow

Reference settings show:

```text
Google Drive automated backup
Backup/restore on device
export backup to e-mail
export data to Excel
import Excel file
import Photo files
Help (backup/restore)
reset actions
```

PFETL intentionally differs:

- certified `.pfhhsnapshot` recovery unit;
- SAF provider publication instead of app-owned Drive OAuth;
- controlled restore staging/commit;
- Evidence included in recovery unit;
- import/export capabilities follow M9/M11/M12 authority.

Audit **job parity**, not exact menu-item parity.

## 33. Theme/style workflow

Reference corpus shows System/Dark/Light modes.

PFETL must support its planned theme behavior and preserve readability/financial semantics across modes.

Detailed visual quality belongs to Phase 193/199.

## 34. Windows companion behavior

Although Money Manager reference is Android-centric, PFETL adds a Windows read-only companion.

Audit required Windows jobs:

```text
open snapshot
Transactions
Search
Calendar
Accounts
Analytics
Evidence
Snapshot info/diagnostics
Save Original
```

This is a PFETL improvement, not a Money Manager parity requirement.

Structural read-only enforcement remains M13/M191 authority.

## 35. Explicitly non-required reference behaviors

Do not turn incidental source schema/UI into replacement blockers unless the user actually requires them.

Examples already constrained by authority include unused/empty features such as certain repeat/SMS/macro/internal source behaviors.

Every exclusion must cite the existing planning decision or be confirmed by the user before implementation certification.

## 36. End-to-end migration-to-daily-use scenario

Mandatory manual scenario:

```text
fresh PFETL installation
-> configure security/backup secret
-> import later MMBAK via M14
-> M15 financial reconciliation PASS
-> browse Daily ledger
-> inspect migrated Accounts/categories/budgets
-> create new Income
-> create new Expense
-> create transfer
-> search for them
-> inspect analytics
-> inspect Account detail
-> attach Evidence
-> create snapshot
-> restore controlled copy
-> continue daily usage
```

The scenario must not require returning to Money Manager to complete a required step.

## 37. Workflow gap severity

Classify gaps:

```text
P0 BLOCKING
financially unsafe / cannot perform core daily job / recovery broken

P1 BLOCKING FOR BETA
required workflow missing or materially unusable

P2 NONBLOCKING POLISH
workflow works but interaction quality needs M16 refinement

P3 INTENTIONAL DIFFERENCE
PFETL deliberately solves job differently and satisfactorily
```

Phase 194 allows no open P0/P1.

## 38. Automated tests

Automate stable behavior wherever practical:

- navigation deep links/routes;
- Income/Expense/Transfer creation;
- selectors;
- template/bookmark reuse;
- Calendar->ledger;
- search/filter composition;
- analytics->drill-down;
- Account overview->detail;
- settings persistence;
- PIN/biometric state reducers where platform automation permits;
- snapshot creation/restore adapters;
- accessibility semantics for required actions.

Not every parity row must become a brittle screenshot test.

## 39. Manual QA matrix

Produce a checked local audit artifact with:

```text
Capability ID
Reference evidence
PFETL path
Expected behavior
Observed behavior
Result
Gap ID
Notes
```

The matrix is a certification artifact, not permanent user documentation.

## 40. Completion checklist

- [ ] Every reference-required workflow has a parity classification.
- [ ] Core daily ledger and transaction-entry jobs PASS.
- [ ] Calendar/monthly/search/analytics/account workflows PASS.
- [ ] Configuration jobs are discoverable without reproducing a settings jungle.
- [ ] Security/backup/restore jobs PASS under PFETL's stronger architecture.
- [ ] No open P0/P1 workflow gap remains.
- [ ] Intentional differences are explicit and justified.
- [ ] Windows read-only improvements remain intact.
- [ ] End-to-end migration-to-daily-use scenario completes without Money Manager.

## 41. Handoff

Phase 193 takes the behaviorally complete candidate and evaluates the **actual live PFETL Android experience** against the 38-screen Money Manager corpus. It must preserve every PASS workflow from Phase 192 while proving PFETL is not merely functionally equivalent but modern, coherent and pleasant enough to become the primary daily app.
