# Phase 117 - Account Workspace Completion Gate

**Target release:** `v0.8.0`  
**Expected effort:** 7-9 focused hours  
**Previous:** Phase 116 - Account Analytics and Drill-Down  
**Next:** Phase 118 - Evidence Database Schema and Provenance Model  
**Risk:** Critical milestone gate  
**Runtime behavior change:** Yes  
**Schema/persistence change:** Read queries/indexes only unless stated below

## 1. Outcome

Certify **M7 - Account Workspaces** for `v0.8.0` as one coherent account-centric product surface over the already-frozen financial system.

This is a hard gate. Defects may be repaired, but methodology must not be replaced with ad-hoc UI calculations to make tests pass.

## 2. Scope under certification

```text
109 Accounts Overview Read Model
110 Accounts Overview Experience
111 Account Detail Shell and Scoped Query Contract
112 Account Daily Workspace
113 Account Monthly Workspace
114 Account Annual Workspace
115 Credit and Debit Specialized Account Workspaces
116 Account Analytics and Drill-Down
```

## 3. Core M7 invariant

```text
canonical Accounts + POSTED ledger deltas + certified card/debit provenance
                             ↓
                  account-scoped read models
                             ↓
           overview / detail / analytics UI
```

No balance or account movement is stored/cached as independent truth.

## 4. Certification corpus

Build a deterministic fixture with at least:

- 100 Accounts across 20+ groups;
- ASSET and LIABILITY classifications;
- STANDARD, CREDIT_CARD and DEBIT_CARD behaviors;
- active, selector-hidden, excluded-from-totals and archived Accounts;
- at least 3 currencies;
- 100k+ physical transaction rows overall;
- one Account with 20k+ scoped events;
- opening balances on different dates;
- ordinary income/expense and negative-expense rebates;
- same/cross-currency transfers;
- transfer fees;
- credit-card purchases, rebates, partial/full/over settlements;
- card statement due differing from current outstanding;
- debit-card expenses before and after funding-account relink;
- installments and automation materializations;
- voided history;
- multiple years including leap year;
- equal date/time events for deterministic ordering.

Reference results are computed by an independent test oracle over canonical fixture facts, not by invoking production M7 queries to generate expected answers.

## 5. Accounts overview gate

For each currency prove:

```text
assetPosition
= SUM(included ASSET raw balances)

liabilityOutstanding
= SUM(-included LIABILITY raw balances)

netPosition
= SUM(included raw balances)

netPosition
= assetPosition - liabilityOutstanding
```

Also prove:

- `includeInTotals=false` Account stays visible but is absent from totals;
- selector-hidden active Account stays visible;
- archived Account absent from default overview but history remains accessible;
- debit-card instrument has no balance value;
- multi-currency corpus never yields one unlabelled combined scalar.

## 6. Account-scoped movement oracle

For every balance-bearing Account and period:

```text
inflow
= positive POSTED deltas excluding opening balance

outflow
= magnitude of negative POSTED deltas excluding opening balance

netMovement
= inflow - outflow
```

and:

```text
priorEnding
+ openingBalanceDelta
+ netMovement
= endingRawBalance
```

Final ending balance must equal Phase-023 authoritative as-of balance.

## 7. Daily gate

Prove:

- every affecting POSTED event appears exactly once in the scoped Account Daily ledger;
- transfer appears once for source Account and once for destination Account with the same `TransferPairId` but account-relative direction;
- running balance is exact after every item;
- opening balance appears but does not inflate operating inflow/outflow;
- page boundaries preserve order/running balance;
- same-time rows have stable ordering;
- stale month requests cannot overwrite current state.

## 8. Monthly gate

For all twelve months of representative years:

```text
month inflow/outflow
= union of Account Daily movement in that calendar month
```

and month-end balance equals Phase-023 as-of month end.

Empty months must show zero movement with carried position where applicable.

Tap month must open the exact same Account + calendar month in Daily.

## 9. Annual gate

For each Account:

```text
annual flow
= SUM(month flows)
```

and year-end position equals authoritative Dec-31/as-of balance.

Tap year opens Monthly with same Account/year.

No fiscal/HouseholdYear drift is permitted.

## 10. Credit-card specialized gate

Create cases where:

```text
current outstanding != statement balance != remaining due
```

and verify all three display correctly.

Prove:

- purchase affects card ledger on purchase date;
- settlement affects card ledger on settlement date;
- recognition policy cannot move those M7 ledger events;
- manual payment invokes certified settlement service;
- settlement edit/void uses Phase-061 identity-preserving paths;
- overpayment/credit balance remains signed and explainable.

## 11. Debit-card specialized gate

Prove:

- debit instrument never has an independent raw balance;
- usage query returns only transactions carrying that instrument provenance;
- financial ledger owner remains historical funding Account;
- funding Account relink changes future routing only;
- old usage still drills through to canonical original transactions;
- broken/archived funding link does not erase history;
- debit Daily/Monthly/Annual summaries are labeled usage, not balance.

## 12. Account analytics gate

For representative Accounts prove:

```text
final position chart point
= Phase-023 balance at period end
```

and movement chart/breakdown reconciles exactly to the scoped ledger.

Ordinary transfers and card settlements must appear in account movement analytics even though they are not household expense analytics.

Debit instrument exposes usage analytics but no position chart.

Every chart/breakdown drill-down returns the same canonical AccountLedgerItem identities as Daily.

## 13. M6 versus M7 semantic separation gate

Create a case containing:

- transfer;
- card settlement;
- settlement-time recognized card expense.

Prove simultaneously:

```text
M6 Expense
!= Account outflow by design
```

where appropriate, while each subsystem reconciles to its own certified semantics.

This test exists specifically to prevent a future refactor from reusing the wrong read model across the two products.

## 14. Multi-currency gate

Without Phase-134 main-currency settings:

- overview totals remain per currency;
- individual account workspaces remain native currency;
- cross-currency transfer shows both exact sides where relevant;
- no newest/current FX conversion fabricates one overview total.

## 15. Query/performance gate

Measure on representative target device/emulator:

```text
Accounts overview cold load
Accounts overview refresh
Dense Account Daily first page
Daily next page / sustained fling
Monthly selected year
Annual full history
Credit-card statement list
Debit usage page
Account analytics chart query
Account analytics drill-down
```

Inspect SQL query plans.

Failure conditions include:

- N+1 balance queries by Account count;
- OFFSET degradation deep in history;
- one query per month/year/category where grouped query is appropriate;
- main-thread database work;
- whole-history preload for one month.

Capture regression baselines rather than inventing vanity millisecond thresholds.

## 16. Failure-injection gate

Inject:

- balance query failure after metadata loaded;
- one broken debit profile;
- card statement query failure while generic Account ledger remains healthy;
- paging failure after first Daily page;
- stale month/year query completion;
- archived Account opened from historical route;
- navigation to a transaction that becomes voided before detail read.

UI must show explicit recoverable/degraded states. It must not replace failed balances with zero.

## 17. Identity gate

For sampled financial events:

```text
Account Daily identity
= Account analytics drill-down identity
= canonical TransactionDetailRef
```

For transfers:

```text
source Account row TransferPairId
= destination Account row TransferPairId
= global ledger TransferPairId
```

while source/destination account-relative deltas remain different and correct.

## 18. Accessibility gate

Physical-device/manual verification:

- TalkBack on overview, dense Daily, card specialized, debit specialized and analytics;
- 200% font;
- light/dark/dynamic representative themes;
- no color-only asset/liability/inflow/outflow/due-state communication;
- chart textual equivalents;
- 48dp targets;
- predictable focus/traversal;
- reduced motion;
- wide layout/list-detail where implemented.

## 19. Visual QA

Review goldens for at least:

```text
Accounts single currency
Accounts multiple currencies
excluded-from-totals Account
liability credit
credit card partial due
credit card no due + current outstanding
debit linked funding
debit broken funding
Account Daily asset
Account Daily liability
Monthly
Annual
Account analytics
compact/wide + light/dark representative states
```

Golden updates require explicit review.

## 20. Database integrity gate

Verify:

- no new cached balance columns/tables/triggers;
- no debit-card financial rows on the instrument Account;
- debit provenance FKs/uniqueness valid;
- card settlement provenance remains valid;
- no orphan AccountGroup/Account references introduced by M7;
- lifecycle predicates remain `POSTED` for financial movement.

## 21. Release gate

`v0.8.0` may be cut only when:

- all required automated tests pass;
- full 001-117 regression suite passes;
- M6/M7 semantic separation test passes;
- target-device account journeys pass;
- accessibility/golden review passes;
- query-plan/performance regressions are understood and accepted;
- no mandatory gate is waived.

## 22. Completion checklist

- [ ] Overview totals reconcile for every currency.
- [ ] Daily running balances reconcile event-by-event.
- [ ] Monthly/Annual buckets reconcile to Daily and Phase 023.
- [ ] Credit-card specialized semantics are exact.
- [ ] Debit-card workspace remains instrument/usage based.
- [ ] Account analytics reconciles and drills through canonically.
- [ ] M6 and M7 semantics remain intentionally distinct.
- [ ] Multi-currency behavior is honest.
- [ ] Performance/accessibility/visual gates pass.
- [ ] No balance cache or duplicate financial engine exists.

## 23. Handoff

Phase 118 starts M8 retained financial evidence. It may link evidence to transactions/accounts, but it must not change certified M7 account balance, movement, card, debit or analytics semantics.
