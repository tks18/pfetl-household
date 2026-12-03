# Phase 170 - Windows Analytics Workspace

**Target release:** `v0.14.0`  
**Expected effort:** 11-15 focused hours  
**Previous:** Phase 169 - Windows Accounts Workspace  
**Next:** Phase 171 - Windows Evidence Browser  
**Risk:** Analytics parity and chart accessibility  
**Release result:** Windows provides a large-canvas read-only household Analytics workspace using the exact M6 contribution methodology, budget truth and drill-down identities.

## 1. Outcome
Bring M6 household analytics to desktop without creating a new BI engine.

Required areas:

```text
Income
Expense
Category detail/trend
Budget summary
Account contribution summary
Upcoming obligations
```

## 2. Methodology authority
All values originate from the Phase-099 `AnalyticsContribution` layer and downstream certified read models.

Windows must not calculate inclusion/sign/recognition rules in Compose.

## 3. M6 vs M7 firewall
Preserve permanently:

```text
M6 AnalyticsContribution
≠
M7 account_delta movement
```

Ordinary transfer is not household expense unless transfer-as-expense reporting policy projects it.

Card settlement is account movement, not household expense.

Card expense recognition may move analytical recognition date without moving ledger date.

## 4. Analytics layout
Use desktop width for a dashboard-like but explainable workspace:

```text
period controls
metric/section tabs
summary cards
large chart
ranked table
optional detail/drill-down pane
```

Avoid chart mosaics with no reading order.

## 5. Period selector
Reuse typed periods:

```text
Weekly
Monthly (Household month policy)
Annually
Custom Period
```

Do not accidentally reuse M5 calendar-month ledger semantics for M6 Monthly Statistics.

## 6. Income
Show:

- total recognized Income by currency;
- category distribution;
- ranked categories;
- trend;
- drill-down to underlying logical events.

Multi-currency remains separated unless an explicit exact conversion view is provided by certified read contracts.

## 7. Expense
Expense remains signed:

```text
ordinary expense positive contribution
rebate negative contribution
```

Category totals may be negative.

Never convert negative categories to `abs()` simply to draw a chart.

## 8. Chartability rule
For pie/donut-like composition:

- positive categories may be slices;
- zero/negative categories remain in ranked textual/table representation;
- credit-dominant periods may show a non-chartable state.

Financial truth wins over pretty geometry.

## 9. Card recognition
For `TRANSACTION_TIME`, recognize on purchase/rebate date.

For `LUMP_SUM_AT_SETTLEMENT`, reuse M6 effective analytical date and original category/amount provenance.

Desktop drill-down may show:

```text
Purchased: <date>
Recognized: <date>
```

when they differ.

## 10. Transfer-as-expense
Reuse the typed analytical pseudo-category/bucket.

Do not fabricate or persist a real Category named `Transfer`.

Linked transfer fee remains its own Expense and is not double-counted.

## 11. Category drill-down
Root-category equation remains:

```text
root total
=
direct-root contributions
+
child contributions
```

Trend buckets must sum exactly to category total.

## 12. Trend granularity
Reuse M6 deterministic granularity rules rather than desktop deciding based on pixel width.

The chart may render more comfortably on a larger canvas, but bucket semantics stay fixed.

## 13. Budget analytics
Consume the certified `BudgetProgress` output from M4/M6.

Do not recompute:

- carry-over;
- overrides;
- actual spend;
- remaining.

Overlapping budget scopes must not be summed into fake aggregate totals.

## 14. Account contribution summary
This M6 surface answers which Accounts carried recognized Income/Expense activity.

It is not Account balance/flow analytics from Phase 169.

Label clearly to avoid confusion.

## 15. Upcoming obligations
Reuse the M6 derived preview over:

- credit-card dues;
- future installment occurrences;
- automation schedules/pending confirmations.

Opening the preview must not materialize future financial transactions.

## 16. Chart rendering
Reuse the PFETL chart-presentation model and desktop-compatible chart wrapper.

If Vico/Compose Multiplatform remains the pinned renderer, keep its types behind the chart package.

No `Double` chart values may flow back into financial calculations.

## 17. Large desktop charts
Use desktop width for:

- clearer axis labeling;
- hover/tooltips;
- selected-point detail;
- scroll/zoom only where it improves comprehension and remains accessible.

Do not create chart interactions that have no keyboard/text equivalent.

## 18. Textual equivalents
Every chart has an equivalent accessible table/list conveying:

```text
label
amount + currency
share where meaningful
period/bucket
```

Screen-reader users never depend on chart geometry.

## 19. Drill-through
Clicking a category/budget/account analytical row routes through typed search/filter/detail contracts, not a hand-built list of IDs.

Logical identities must match M5/M6 oracle.

## 20. Export scope
M13 does not add analytical file export. Windows is a viewer.

If copy-to-clipboard is later added for a displayed number, it must be an explicit presentation action and not a data-export subsystem.

## 21. Stale requests
Rapid period/category changes cancel/reject old results.

A slow Annual query cannot overwrite a newly selected Monthly view.

## 22. Performance corpus
Use M6 certification-scale data:

- 50k+ transactions;
- 36+ months;
- multiple currencies;
- rebates;
- transfer-as-expense;
- both card recognition modes;
- budgets;
- future obligations.

Measure query + chart model + render latency separately where possible.

## 23. Accessibility
Certify:

- keyboard access to period controls and ranked tables;
- visible focus;
- high-DPI scaling;
- no color-only meaning;
- chart textual alternatives;
- tooltip information available without mouse-only hover.

## 24. Tests
At minimum:

1. Income totals equal M6 oracle;
2. Expense totals equal M6 signed oracle;
3. rebates remain negative contributions;
4. transfer-as-expense counted once;
5. card recognition date matches policy;
6. root category equals direct + children;
7. trend buckets equal category total;
8. Budget rows equal Phase-075 progress;
9. overlapping budgets do not fake aggregate total;
10. Account contribution differs intentionally from M7 movement where required;
11. Upcoming preview causes zero ledger mutation;
12. drill-down IDs match shared identity;
13. chart and textual model values match exactly;
14. no mutation dependencies.

## 25. Manual QA
Sample against Android/shared oracle for:

- Income period;
- rebate-heavy Expense period;
- negative Category;
- settlement-time card expense;
- transfer-as-expense;
- overlapping budgets;
- multi-currency period;
- Upcoming obligations.

## 26. Non-goals
Do not implement new financial metrics, forecasting, data export, chart editing, budget editing or Account mutation.

## 27. Completion checklist
- [ ] Windows M6 Analytics surfaces exist.
- [ ] All methodology comes from shared certified read models.
- [ ] M6/M7 semantic firewall is preserved.
- [ ] Charts have exact textual equivalents.
- [ ] Drill-down identities reconcile.
- [ ] Performance/accessibility pass.
- [ ] No mutation path exists.
- [ ] Repository is green and committable.

## 28. Handoff to Phase 171
Phase 171 may now add read-only retained Evidence browsing/preview/save-copy using the M8 evidence database and Phase-165 read-only boundary.
