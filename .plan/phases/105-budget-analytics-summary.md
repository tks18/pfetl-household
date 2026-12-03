# Phase 105 - Budget Analytics Summary

**Target release:** `v0.7.0`  
**Expected effort:** 4-5 focused hours  
**Previous:** Phase 104 - Category Detail and Trend Experience  
**Next:** Phase 106 - Account Summary Analytics  
**Risk:** High - budget overlap/carry semantics can mislead  
**Runtime behavior change:** Yes - budget performance becomes part of Statistics  
**Schema/persistence change:** Read queries only; no budget progress persistence

## 1. Outcome

Add an analytical Budget summary that answers:

```text
What was planned?
What was actually consumed under budget methodology?
Which budgets are over/under?
How has performance changed across recent household periods?
```

This is a read-only analytical view over the already-certified Budget engine.

## 2. Absolute authority: Phase 075

`BudgetProgress` is the source of truth for:

- configured amount;
- override;
- carry-in;
- effective budget;
- actual spend;
- remaining/overrun;
- utilization state.

Phase 105 does **not** recompute budget spend from Phase-099 Statistics contributions because budget methodology already owns its own reporting contract.

## 3. Selected period

Budget analytics uses `HouseholdMonth`/budget period semantics from M4, not calendar-month M5 semantics.

Initial screen opens the current household budget period according to injected clock at application edge. Query/domain functions receive explicit period keys.

## 4. Read model

Conceptually:

```kotlin
data class BudgetAnalyticsSummary(
    val period: HouseholdPeriod,
    val rows: List<BudgetAnalyticsRow>,
    val aggregate: SafeBudgetAggregate?,
    val overlapState: BudgetOverlapState,
    val recentPeriods: List<BudgetPeriodTrend>,
)
```

Each row carries effective budget, actual, remaining, utilization and carry/override indicators from the budget engine.

## 5. Parent/child overlap safety

M4 intentionally permits a parent category budget and a child category budget to coexist.

Therefore a global budget total is only valid if active budget scopes do not overlap.

Implement an explicit overlap check:

```text
SAFE_NON_OVERLAPPING
OVERLAPPING_SCOPES
```

When overlapping:

- do not sum budgets into a fake “overall budget”;
- do not sum actual spend across rows because the same transaction may belong to parent and child scopes;
- show per-budget rows and explanatory text;
- trend aggregate is omitted unless computed from a provably non-overlapping set.

This rule is mandatory, not optional UI polish.

## 6. Trend

Show a bounded history, B1 default **last 6 completed/selected household periods including selected period where appropriate**.

For each period/budget scope, use the Budget engine to derive effective/actual values. Do not persist snapshots.

Trend may show:

```text
utilization % by period
actual vs effective budget
```

using exact values from `BudgetProgress`.

No forecast line.

## 7. Drill-through

Tapping a Budget row opens the existing Phase-075 budget detail/progress experience or a typed filtered transaction drill-through if that route already exists without new methodology.

Do not duplicate budget settings/editing inside Analytics.

## 8. Currency

A BudgetDefinition owns a currency. Rows keep their own currency.

Never create one aggregate across different currencies. `SafeBudgetAggregate` exists only for a homogeneous currency and non-overlapping scope set.

## 9. UI composition

Minimum:

```text
Budgets                  < Household Nov >

[overall card only if mathematically safe]

Food          8,250 / 12,000   UNDER
Transport     6,500 / 6,000    OVER
...

[recent-period utilization trend]
```

Carry/override badges are explanatory, not decorative.

## 10. Accessibility

Progress/overrun meaning has text and TalkBack semantics independent of color. Trend has a textual companion. Overlap warning is announced.

## 11. Performance

Avoid `period_count × budget_count × full_ledger_scan` application-side behavior.

Reuse/batch the M4 budget query engine across the bounded period set. Record query plans/benchmark on 24+ months and many categories.

## 12. Required tests

```text
selected_period_matches_household_period_engine
row_matches_phase075_budget_progress
carry_and_override_are_not_recomputed_differently
nonoverlapping_same_currency_allows_aggregate
overlapping_parent_child_omits_aggregate
mixed_currency_omits_combined_aggregate
six_period_trend_matches_reference_budget_progress
no_persisted_budget_snapshot_created
```

## 13. Failure/stale state

Period switching is stale-result safe. If one historical period cannot be calculated because of corrupted required data, surface explicit error rather than silently zero-filling that trend point.

## 14. Files in scope

Shared analytics composition read model/use case; Android Budget analytics section/screen; focused batch query adapter if M4 repository requires an extension; tests/goldens.

## 15. Non-goals

No budget creation/editing, envelopes, forecasting, recommended budgets, AI advice, spending alerts or reallocation between budgets.

## 16. Completion checklist

- [ ] Budget analytics delegates all spend/carry/override math to M4 authority.
- [ ] Overlap safety prevents misleading totals.
- [ ] Multi-currency totals are never merged.
- [ ] Recent-period trend is derived, not persisted.
- [ ] Drill-through reuses existing budget/transaction routes.
- [ ] Accessibility/performance tests pass.

## 17. Commit

`feat(analytics): add budget analytics summary`

## 18. Handoff to Phase 106

Phase 106 may rank account activity for the selected Statistics period. It must not become the M7 account balance/workspace implementation.
