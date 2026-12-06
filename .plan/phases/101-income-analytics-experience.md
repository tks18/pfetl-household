# Phase 101 - Income Analytics Experience

**Target release:** `v0.7.0`
**Expected effort:** 4-5 focused hours
**Previous:** Phase 100 - Charting Foundation and PFETL Chart Wrappers
**Next:** Phase 102 - Expense Analytics Experience
**Risk:** Medium
**Runtime behavior change:** Yes - Income Statistics becomes a production Android destination
**Schema/persistence change:** None beyond read indexes already introduced

## 1. Outcome

Build the production **Income Statistics** experience using the Phase-099 `INCOME` metric and Phase-100 PFETL chart wrappers.

The screen answers:

```text
How much income was recognized in this period?
Where did it come from?
Which categories dominate?
Which transactions explain a category?
```

It does not calculate financial truth in Compose.

## 2. Money Manager parity evidence

The supplied Statistics UI shows:

- Income/Expense mode;
- Weekly / Monthly / Annually / Period selection;
- selected period navigation;
- category distribution;
- ranked category rows with amount/share;
- tap-through to category detail.

Household preserves this question flow while using its own Material 3 design system.

## 3. Route and state

Create a Statistics destination/shell if it does not already exist, with explicit Income/Expense mode ownership shared with Phase 102.

Income state conceptually includes:

```kotlin
data class IncomeAnalyticsUiState(
    val periodSpec: StatsPeriodSpec,
    val resolvedPeriod: ResolvedStatsPeriod?,
    val availableCurrencies: List<CurrencyId>,
    val selectedCurrency: CurrencyId?,
    val totalMinor: Long,
    val categoryRows: List<CategoryMetricRow>,
    val chartSlices: List<PfCategorySlice>,
    val isLoading: Boolean,
    val error: UiError?,
)
```

Actions:

```text
SelectIncome
SelectExpense
PreviousPeriod
NextPeriod
SelectPeriodKind
SetCustomPeriod
SelectCurrency
SelectCategory
Retry
```

## 4. Period navigation

Navigation is typed by selected period kind:

- Weekly: previous/next configured household week;
- Monthly: previous/next `HouseholdMonth`;
- Annually: previous/next calendar year;
- custom Period: user explicitly edits range; do not guess “next custom period” in B1.

Late results from an old period/currency request must never overwrite a newer selection. Use the established generation/cancellation pattern from M5.

## 5. Currency behavior

If only one currency contributes, select it automatically.

If multiple currencies contribute:

- show an explicit currency control;
- totals/category rows/chart all use the selected currency only;
- never display a synthetic combined total.

Selection is presentation state, not a change to financial evidence.

## 6. Main composition

Minimum screen hierarchy:

```text
Statistics
Income | Expense
< Nov 2026 >     Monthly ▾
Currency: INR ▾  (only when needed)

Income
₹ total

[category distribution]

32% Salary       ₹...
18% Interest     ₹...
...
```

Use a calm analytical hierarchy. Do not clone Money Manager colors/spacing.

## 7. Category distribution

Main distribution is root-category roll-up from Phase 099.

Rows are sorted primarily by recognized amount descending, with stable secondary label/key order.

Zero rows may be omitted unless needed to explain an explicit configured category. Signed INCOME corrections/deductions may make a category negative. Pie/donut geometry may use only positive category amounts; zero/negative categories remain visible in the ranked textual list with their signed amount. Never call `abs()` merely to force an income correction into a positive slice.

If net recognized income is zero with offsetting positive/negative categories, show the ranked signed rows rather than an empty state. Use the true empty state only when there are no recognized INCOME contributions in the selected period.

## 8. Percentages

Use the `shareBasisPoints` returned by the query contract. Compose does not recompute percentages using floating point.

Displayed percentages may round for readability but must be derived from the basis-point value.

## 9. Drill-through

Tapping a real Category row navigates with:

```text
StatsMetric.INCOME
AnalyticsCategoryKey.Category(CategoryId)
period spec
selected currency
```

into the Phase-104 Category Detail destination once available.

Until Phase 104 exists, wire a typed route placeholder only; do not create a second ad-hoc detail implementation.

Special unresolved historical buckets also receive a typed key so they can later drill into underlying transactions without pretending they are canonical Categories.

## 10. Transaction identity

Income Statistics never passes raw transaction lists between screens. Drill-through queries canonical contributions/identities again from the typed period/category key.

Opening a transaction eventually routes through the Phase-049/050 detail contract.

## 11. Loading/error/empty states

Required states:

```text
initial loading
period-switch loading without destroying prior context
query error + retry
no income
single category
many categories
historical unresolved category bucket
```

Do not flash `₹0` as if it were a valid result while a new period is still loading.

## 12. Accessibility

- Income/Expense mode is announced as selected state, not only by color.
- Chart has the textual ranked list from Phase 100.
- Category row announces label, amount and share.
- Period control exposes full resolved date range to TalkBack.
- 200% font must keep total and ranked amounts readable.
- reduced motion respects Phase-100 wrapper behavior.

## 13. Performance

The ViewModel requests one Phase-099 metric result per selected period/currency. It must not issue one query per row.

Measure first render and repeated period switching with the Phase-098 large-history fixture extended to multiple years.

## 14. Files in scope

### Android

- Statistics route/shell if needed;
- Income screen/content;
- ViewModel/state/actions;
- period/currency controls;
- goldens/tests.

### Shared/data

Only small query-contract fixes proven necessary by actual integration. Do not add duplicate Income analytics queries beside Phase 099.

## 15. Required tests

```text
weekly_period_navigation_uses_household_week
monthly_period_navigation_uses_household_month
annual_navigation_uses_calendar_year
multi_currency_requires_explicit_selection
income_total_matches_phase099_result
category_rows_use_phase099_root_rollup
late_result_cannot_overwrite_new_period
category_tap_emits_typed_analytics_key
no_income_has_explicit_empty_state
```

UI/goldens:

- light/dark;
- one/many categories;
- unresolved category bucket;
- 200% font;
- TalkBack semantics.

## Debug demo acceptance

Provide income across multiple periods and categories through the canonical posting use case. Include enough history to exercise comparison, drill-down, and empty filters from PFETL Demo. Phase 102 extends this fixture coverage to expenses and rebates.

## 16. Manual acceptance

Compare one synthetic period manually against canonical Income transactions and verify total, ranking, share and category route key. Repeat for weekly, monthly, annual and custom period.

## 17. Non-goals

No income forecasting, source/payee analytics, savings-rate calculation, Sankey, account balances or arbitrary chart selection.

## 18. Completion checklist

- [ ] Income Statistics is driven only by Phase-099 read models.
- [ ] All four period modes work.
- [ ] Multi-currency is explicit.
- [ ] Ranked distribution and totals reconcile exactly.
- [ ] Category selection uses typed drill-through identity.
- [ ] Loading/error/accessibility/goldens pass.

## 19. Commit

`feat(analytics): add income statistics experience`

## 20. Handoff to Phase 102

Phase 102 may reuse the shell and interaction pattern for Expense, but it must preserve rebate, transfer-as-expense and deferred card-recognition semantics rather than copying Income assumptions.
