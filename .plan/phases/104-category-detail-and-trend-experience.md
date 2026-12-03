# Phase 104 - Category Detail and Trend Experience

**Target release:** `v0.7.0`  
**Expected effort:** 4-5 focused hours  
**Previous:** Phase 103 - Category Drill-Down Query and Trend  
**Next:** Phase 105 - Budget Analytics Summary  
**Risk:** Medium  
**Runtime behavior change:** Yes - category analytics becomes explorable end to end  
**Schema/persistence change:** None

## 1. Outcome

Build the Category Detail experience demonstrated conceptually by the supplied Money Manager Statistics flow: selected category total, subcategory composition, trend, then the underlying financial events.

Household modernizes the UI but preserves that explanatory sequence.

## 2. Route contract

Route arguments contain only the typed Phase-103 request identity:

```text
metric
AnalyticsCategoryKey
StatsPeriodSpec
CurrencyId
```

Do not pass precomputed totals or event lists through navigation.

## 3. Screen hierarchy

For a real category:

```text
< Food >                 < Nov 2026 >
Net recognized expense
₹7,111.25

Subcategory breakdown
All/direct + children

[trend chart]

Underlying events
Nov 30 ...
Nov 29 ...
```

For special buckets, omit hierarchy sections that have no meaning and state what the bucket represents.

## 4. Child breakdown interaction

Root category rows:

- “All” means current category scope, not a persisted Category;
- child rows show signed amount/share;
- tapping a child changes/navigates to the typed child CategoryId query;
- direct-root amount is shown explicitly when nonzero.

Do not mutate the global category selector hierarchy.

## 5. Trend interaction

Use `PfTrendLineChart`.

Selecting a point:

- announces bucket label + exact amount;
- may filter/highlight the underlying event list to that bucket only if this can be done through a typed query/state without loading everything client-side;
- does not change the canonical selected Stats period unless the user explicitly navigates.

## 6. Underlying event rows

Each row shows enough context to explain the analytical fact:

```text
recognized/effective date
source financial date when different
description/payee
account
recognized signed amount
recognition badge only when useful
```

For a settlement-time card event where dates differ, render explanatory copy such as “Purchased Nov 24 · recognized Dec 10”.

For transfer-as-expense, identify it as reporting classification and route to the TransferPair detail.

## 7. Paging and stale requests

Event list uses Phase-103 keyset paging. Category/period/currency changes reset the cursor.

Late result from a previously selected category cannot append to the new category's list.

## 8. Editing/history behavior

Tapping event opens Phase-050 transaction/transfer detail. If the user edits/voids the transaction and returns:

- refresh category analytics from canonical truth;
- do not patch chart totals optimistically with hand-written arithmetic;
- preserve period/category selection if still valid.

## 9. Accessibility

- heading states metric/category/period;
- trend chart has textual point companion;
- child rows announce signed amount and percentage where meaningful;
- special bucket explanation is text, not icon-only;
- 200% font allows event rows to grow vertically;
- reduced motion disables decorative trend transitions.

## 10. Empty/special states

Support:

```text
archived category with historical data
category has zero events in selected period
unresolved historical bucket
transfer-as-expense bucket
all rebates / net negative category
query error
```

A net-negative expense category is valid and must not be shown as “data error”.

## 11. Required tests

```text
route_rehydrates_from_typed_request
root_child_selection_uses_category_id
trend_point_uses_query_bucket_key
settlement_time_event_displays_both_dates
transfer_reporting_event_opens_transfer_detail
late_page_from_old_category_is_ignored
return_from_edit_refreshes_from_repository
archived_category_is_readable
negative_category_is_valid_state
```

Goldens:

- root with children;
- child category;
- archived category;
- settlement-time event;
- transfer bucket;
- negative net expense;
- empty/error;
- light/dark/200%.

## 12. Manual acceptance

Reproduce the user flow visible in the supplied screenshots:

1. open Expense Statistics;
2. select a category;
3. inspect child breakdown and trend;
4. scroll to underlying events;
5. open one canonical transaction;
6. return and prove analytical state remains coherent.

## 13. Files in scope

Android route/screen/ViewModel/state/actions/components/goldens. Shared/data changes only for proven defects in Phase 103.

## 14. Non-goals

No category editing, arbitrary chart switching, export, custom trend smoothing, merchant analysis or account workspace.

## 15. Completion checklist

- [ ] Category detail uses only Phase-103 read model.
- [ ] Hierarchy, trend and events reconcile visually and numerically.
- [ ] Special buckets render honestly.
- [ ] Canonical detail drill-through works.
- [ ] Paging/stale-result safety passes.
- [ ] Accessibility/goldens pass.

## 16. Commit

`feat(analytics): add category detail and trend experience`

## 17. Handoff to Phase 105

Phase 105 may summarize budget performance, but it must reuse Phase-075 budget progress/carry/override methodology rather than substituting Stats expense totals for budget truth.
