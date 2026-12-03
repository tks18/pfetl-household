# Phase 169 - Windows Accounts Workspace

**Target release:** `v0.14.0`  
**Expected effort:** 12-16 focused hours  
**Previous:** Phase 168 - Windows Transactions, Search and Calendar  
**Next:** Phase 170 - Windows Analytics Workspace  
**Risk:** Account-flow vs household-analytics semantic confusion  
**Release result:** Windows provides read-only Accounts overview/detail/Daily/Monthly/Annual workspaces with correct Asset/Liability/Card/Debit semantics.

## 1. Outcome
Bring the complete M7 account-centric read experience to Windows without turning it into household Income/Expense analytics.

## 2. Reuse M7 authority
Preserve:

- Phase 109 Accounts overview math;
- Phase 111 account-scoped movement contract;
- Phase 112 running balance semantics;
- Phase 113 monthly buckets;
- Phase 114 annual buckets;
- Phase 115 credit/debit specializations;
- Phase 116 account analytics/drill-down.

## 3. Overview layout
Desktop overview can exploit width:

```text
Groups/filters | Account rows/cards | selected summary/details
```

but financial formulas remain shared.

## 4. Per-currency totals
For each included currency:

```text
assetPosition
liabilityOutstanding
netPosition
```

with:

```text
netPosition = SUM(rawBalance)
```

Do not `abs()` liability raw balances.

Do not merge currencies without an explicit exact FX conversion context.

## 5. Include-in-totals semantics
Accounts with:

```text
includeInTotals = false
```

still appear and remain individually queryable, but are excluded from overview aggregate totals.

## 6. Grouping and lifecycle
Respect AccountGroup ordering, Account ordering, lifecycle and visibility rules from canonical state.

Archived Accounts may be browsed historically through an explicit filter/section; do not silently hide history forever.

## 7. Balance-bearing roles
Balance-bearing Account rows may show:

```text
raw/economic display position
classification
currency
current balance/outstanding presentation
```

Use classification-aware presentation while preserving one raw-balance truth.

## 8. Debit-card instruments
A debit-card instrument has:

```text
no independent financial balance
linked funding Account
usage provenance
```

Do not show a fake `0.00` balance as if it were meaningful.

## 9. Account detail shell
Selecting an Account opens tabs/workspaces:

```text
Daily
Monthly
Annual
Analytics
```

Credit/debit specialized panels appear only for compatible behavior.

## 10. Account Daily
Account Daily is account movement, not household recognized Income/Expense.

A transfer affects the source as outflow and destination as inflow.

Card settlement affects both payment Account and card liability Account.

Opening balance affects position but is excluded from operating inflow/outflow totals.

## 11. Running position
Use the certified account running-balance read model.

Across pages:

```text
prior anchor balance
+ deterministic deltas
= row running balance
```

No per-row balance SQL query.

## 12. Monthly buckets
For selected year, show 12 calendar-month buckets:

```text
inflow
outflow
net movement
opening adjustment
ending balance
```

Empty months after Account creation carry forward ending balance correctly.

## 13. Annual buckets
Show calendar-year rows with:

```text
inflow
outflow
net
ending position
```

Annual movement must reconcile to grouped Monthly, and year-end position must equal Phase-023 balance as of year-end.

## 14. Credit-card specialization
For CREDIT_CARD LIABILITY Account show separately:

```text
current outstanding
statement balance
remaining statement due
statement close date
due date
```

Never collapse these into one number.

No Pay/Edit/AutoPay mutation actions exist on Windows.

## 15. Card transaction timeline
Card Daily/Monthly/Annual remains ledger-timed:

- purchase on purchase date;
- settlement on settlement date.

M6 `LUMP_SUM_AT_SETTLEMENT` recognition does not move M7 ledger events.

## 16. Debit-card workspace
Show usage filtered by instrument provenance:

```text
spend
rebates
net usage
category breakdown
usage history
```

Financial owner remains the linked funding Account recorded at transaction time.

Historical usage survives later debit-card relinking.

## 17. Account analytics
Reuse M7 account analytics:

```text
position trend
inflow/outflow trend
movement breakdown
counterpart breakdown
underlying events
```

For debit card use usage analytics only, with no position trend.

## 18. Drill-down identity
Every Account event resolves to the canonical logical financial identity.

For transfer in Account context:

```text
TransferPairId
+
account-relative direction/delta
```

Detail still resolves the whole pair.

## 19. Desktop table behavior
Account lists and period tables support:

- sortable presentation columns where sorting does not change financial semantics;
- keyboard row navigation;
- stable currency formatting;
- column resizing only where implemented safely;
- no editable cells.

Do not turn tables into spreadsheet-style editors.

## 20. Stale selection
If Account/filter/year changes rapidly, reject stale query responses.

If selected Account no longer resolves in the snapshot session, return to overview safely rather than retaining a ghost detail pane.

## 21. Performance
Test:

- 100 Accounts;
- 20+ groups;
- 20k+ events on one Account;
- multi-year history;
- credit/debit specialized views.

Measure first load, year change, deep Daily paging and chart/list refresh.

## 22. Accessibility
- classification and movement direction have text labels;
- negative/positive values are not color-only;
- keyboard reaches every tab/list/detail;
- screen-reader semantics describe amount + currency + movement;
- 200% scaling remains usable.

## 23. Expected blast radius

```text
desktopApp/.../feature/accounts/
desktopApp/.../feature/cards/
desktopApp/.../component/
```

No Account mutation service enters desktop DI.

## 24. Tests
At minimum:

1. overview per-currency totals match M7 oracle;
2. includeInTotals false excluded only from aggregate;
3. liability outstanding presentation correct;
4. debit card has no balance;
5. Daily account flow includes transfers;
6. opening balance excluded from flow totals;
7. running balance exact across paging;
8. Monthly grouped Daily equality;
9. Annual grouped Monthly equality;
10. card outstanding/statement/due remain distinct;
11. settlement-time recognition does not move card ledger dates;
12. debit usage survives relink;
13. transfer detail identity stable;
14. no mutation dependencies.

## 25. Manual QA
Compare sampled Windows Account screens with Android/shared oracle for:

- Asset Account;
- loan-like STANDARD LIABILITY;
- credit card with partial settlement;
- debit card relink history;
- Account crossing zero;
- archived Account;
- excluded-from-total Account;
- multiple currencies.

## 26. Non-goals
Do not add Account creation/editing, card settlement, debit relinking, Account reordering or settings mutation.

## 27. Completion checklist
- [ ] Overview math matches M7 exactly.
- [ ] Daily/Monthly/Annual are account-movement views.
- [ ] Cards retain three distinct due/outstanding values.
- [ ] Debit cards remain instruments without balances.
- [ ] Account analytics reuses shared semantics.
- [ ] Keyboard/accessibility/performance gates pass.
- [ ] No mutation path exists.
- [ ] Repository is green and committable.

## 28. Handoff to Phase 170
Phase 170 may now build household-level Statistics/Analytics on Windows while preserving the firewall between M6 recognized Income/Expense and M7 Account movement.
