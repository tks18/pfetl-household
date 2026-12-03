# Phase 103 - Category Drill-Down Query and Trend

**Target release:** `v0.7.0`  
**Expected effort:** 5-6 focused hours  
**Previous:** Phase 102 - Expense Analytics Experience  
**Next:** Phase 104 - Category Detail and Trend Experience  
**Risk:** High - cross-period analytical consistency  
**Runtime behavior change:** Yes - category breakdown/trend/drill data becomes queryable  
**Schema/persistence change:** Read queries/indexes only

## 1. Outcome

Create one category-detail query contract that explains a selected Income/Expense analytical category through:

```text
selected-period total
child/subcategory breakdown
trend buckets
underlying logical financial events
```

Every number must reconcile to Phase 099.

## 2. Query key

Use a typed request:

```kotlin
data class CategoryAnalyticsRequest(
    val metric: StatsMetric,
    val categoryKey: AnalyticsCategoryKey,
    val period: StatsPeriodSpec,
    val currencyId: CurrencyId,
)
```

Do not pass category names as identity.

## 3. Real category scope

For `AnalyticsCategoryKey.Category(id)`:

- resolve CategoryId from canonical history, even if archived;
- if root category: include direct transactions plus all current/historical child CategoryIds that belong to its bounded tree according to canonical category identity/history available to the app;
- if child category: include that child only;
- do not count a child contribution twice when rolling to root.

If historical parent provenance is unresolved, do not invent tree membership.

## 4. Special analytics buckets

`TransferAsExpense` and `UnresolvedHistorical` have no canonical children.

They may still expose:

- total;
- trend;
- underlying transfer/transaction identities.

The UI must not present them as editable Category entities.

## 5. Trend granularity

Derive one deterministic granularity:

```text
Weekly     -> DAY
Monthly    -> DAY
Annually   -> MONTH
Period <= 90 days -> DAY
Period >  90 days -> MONTH
```

B1 does not add weekly trend buckets for arbitrary custom ranges.

Create a complete bucket series for the requested range so zero-value periods are explicit zeros rather than missing points.

## 6. Recognition date owns trend placement

Trend bucket uses `AnalyticsContribution.effectiveDate`, not always source transaction date.

Therefore a settlement-time card purchase may be plotted in the month/day its statement became fully settled. The detail result retains `sourceFinancialDate` so the UI can explain the distinction.

## 7. Result contract

Conceptually:

```kotlin
data class CategoryAnalyticsResult(
    val request: CategoryAnalyticsRequest,
    val resolvedPeriod: ResolvedStatsPeriod,
    val totalMinor: Long,
    val childRows: List<CategoryMetricRow>,
    val trend: List<CategoryTrendPoint>,
    val events: PagedResult<AnalyticsEventRow>,
)
```

`AnalyticsEventRow` carries:

```text
LedgerItemId
TransactionDetailRef
recognized amount
effective date
source financial date
account label
category label / special bucket label
description/payee summary
recognition provenance
```

## 8. Event paging

Underlying events may be large. Use deterministic keyset paging over:

```text
effectiveDate DESC
sourceFinancialDate DESC
logical stable ID DESC
```

Do not load all historical transactions into memory merely to show the first page.

Transfer pair contributes one logical event.

## 9. Child breakdown

For a root Category, child rows sum to the portion attributable to children, while a separately represented “Direct to <root>” row may be required when transactions post directly to the root.

The algebra must be explicit:

```text
root total
=
direct-root contribution
+ SUM(child contributions)
```

Do not force direct-root transactions into a fake child category.

## 10. Trend algebra

```text
SUM(trend bucket amounts)
=
selected category/bucket total
```

for the same request/currency.

This equality is a mandatory test.

## 11. Query strategy

Prefer bounded grouped SQL for child totals and trend buckets. The contribution-policy layer may supply derived recognition context, but do not execute one full-ledger scan per child or per trend point.

Inspect `EXPLAIN QUERY PLAN` for:

- category/period filters;
- date grouping;
- event paging;
- settlement-time card joins.

## 12. Drill-through identity

Each underlying row opens the existing Phase-050 detail surface via `TransactionDetailRef`.

No analytical detail screen is allowed to create a parallel transaction editor/detail model.

## 13. Required tests

```text
root_total_equals_direct_plus_children
child_query_excludes_siblings
archived_category_remains_queryable
special_bucket_has_no_fake_children
trend_sum_equals_category_total
weekly_trend_has_seven_daily_buckets
annual_trend_has_twelve_monthly_buckets
custom_90_days_uses_daily
custom_91_days_uses_monthly
zero_buckets_are_explicit
settlement_time_card_uses_effective_date
transfer_pair_is_one_underlying_event
keyset_paging_no_duplicate_or_skip
```

## 14. Large-history proof

Seed several years, at least 50k physical transactions, a high-volume root category and deferred card contributions. Measure:

- root breakdown;
- annual trend;
- first/next event page.

No N×history behavior is accepted.

## 15. Files in scope

Shared query models/port/use case; SQLDelight aggregate/paged queries; repository adapter/tests. No production category detail Compose yet.

## 16. Non-goals

No category editing, category budgets, merchant/payee trend, statistical forecasting, moving-average smoothing or chart rendering.

## 17. Completion checklist

- [ ] Typed CategoryAnalyticsRequest exists.
- [ ] Root/direct/child algebra is explicit and tested.
- [ ] Trend uses analytical effective date.
- [ ] Trend total reconciles exactly.
- [ ] Event list uses canonical logical identities and keyset paging.
- [ ] Special buckets remain non-Category identities.
- [ ] Query plans are bounded.

## 18. Commit

`feat(analytics): add category drill-down queries`

## 19. Handoff to Phase 104

Phase 104 may render this result with PFETL chart wrappers and navigate to canonical transaction detail. It must not recalculate category totals or trend buckets in Compose.
