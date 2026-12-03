# Phase 113 - Account Monthly Workspace

**Target release:** `v0.8.0`  
**Expected effort:** 3-4 focused hours  
**Previous:** Phase 112 - Account Daily Workspace  
**Next:** Phase 114 - Account Annual Workspace  
**Risk:** Medium - aggregate/balance reconciliation  
**Runtime behavior change:** Yes  
**Schema/persistence change:** Read queries/indexes only unless stated below

## 1. Outcome

Build the Account Monthly workspace: twelve calendar-month buckets for a selected calendar year, each showing exact Account inflow, outflow, net movement and ending position.

## 2. Source/workflow parity

The live corpus shows Account detail `Monthly` as a year selector with month rows containing period dates, positive/negative movement and ending balance. Preserve the question flow, not the legacy styling.

## 3. Bucket semantics

For each month:

```text
inflow        = positive POSTED account deltas excluding OPENING_BALANCE
outflow       = magnitude of negative POSTED account deltas excluding OPENING_BALANCE
netMovement   = inflow - outflow
openingDelta  = opening-balance delta inside month
endingBalance = Phase-023 raw balance as of month end
```

Exact reconciliation:

```text
previousEnding + openingDelta + netMovement = endingBalance
```

for contiguous months after the Account begins.

Empty months remain visible with zero movement and carried ending balance once the Account has historical state, so the trajectory is understandable.

## 4. UI model

```kotlin
data class AccountMonthRowUi(
    val month: YearMonth,
    val inflow: MoneyAmount,
    val outflow: MoneyAmount,
    val netMovement: MoneyAmount,
    val endingPosition: AccountPositionPresentation,
    val eventCount: Int,
    val hasOpeningAdjustment: Boolean,
)
```

For liability Accounts, ending position is presented as outstanding/credit using classification semantics, not raw negative balance.

## 5. Interaction

Tap month -> Account Daily workspace for that month.

Year previous/next or picker changes the selected calendar year. Use stale-request protection.

No transaction IDs are passed in navigation; AccountId + YearMonth is enough.

## 6. Performance

Phase-111 grouped query returns all twelve buckets in bounded work. The UI must not execute one full-history query per month.

A single Account may have 10+ years history; changing year remains bounded by indexed date predicates plus ending-balance anchors.

## 7. Query ownership and failure semantics

Phase 113 owns no new financial methodology. It may add a SQLDelight query optimized for one Account + calendar year only if the Phase-111 repository does not already return the full twelve-bucket contract efficiently.

If a year query fails after a previous year was rendered:

- keep the previous valid state visible where Household's general stale-data policy permits;
- show the failure/retry state explicitly;
- never replace amounts with zero;
- never partially mix buckets from two different selected years.

A successful response is accepted only when its `(accountId, selectedYear, requestGeneration)` still matches current UI state.

## 8. Implementation sequence

1. Lock twelve-bucket ordering and exact reconciliation tests.
2. Implement/verify the grouped repository query.
3. Build presentation mapping for ASSET and LIABILITY ending position.
4. Add year navigation with stale-result rejection.
5. Add month drill-down route carrying only stable AccountId + YearMonth.
6. Add compact/wide Compose layout and preview fixtures.
7. Inspect query plan on dense multi-year Account history.
8. Run accessibility/manual reconciliation against Daily.

## 9. Files and symbols in scope

### Create

- `AccountMonthlyUiState` and actions;
- Monthly ViewModel/presentation mapper;
- Monthly Account screen/section;
- previews, goldens and UI tests;
- grouped year query only if repository coverage is insufficient.

### Modify

- Account detail shell tab content wiring;
- typed route from a month row into Phase-112 Daily.

### Explicitly do not modify

- Account balance formula;
- AccountWorkspace period definitions;
- card/debit specialized behavior;
- M6 statistics periods;
- Account persistence/settings.

## 10. Failure and edge cases

Cover:

- Account created mid-year;
- Account archived mid-year;
- month containing only opening balance;
- month containing only transfer movement;
- liability credit crossing from owed to overpaid and back;
- leap-year February;
- year with no activity but carried balance;
- query response arriving after user changed year or Account.

## 11. Manual acceptance

On an Account with at least 24 months history:

1. compare each month's ending position against trusted as-of balance;
2. tap several months and reconcile Daily event union;
3. switch years quickly to test stale-result protection;
4. verify liability and zero-activity months;
5. verify TalkBack and 200% font;
6. inspect smooth scrolling and no per-row query churn.

## 12. Accessibility/visual rules

Rows announce:

```text
September 2026
Inflow ₹...
Outflow ₹...
Net movement ...
Ending balance/outstanding ...
```

No color-only positive/negative communication.

At compact width, prioritize month + inflow/outflow + ending position; net may be secondary but remains accessible.

## 13. Files in scope

Create Monthly screen/state/ViewModel/presentation mapper/goldens. Reuse repository and shell from Phase 111.

## 14. Required tests

```text
all_12_calendar_months_are_returned_in_order
month_bucket_matches_union_of_scoped_daily_ledger_movements
opening_delta_reconciles_without_inflating_inflow
ending_balance_matches_phase023_as_of_month_end
empty_month_carries_position_without_fake_flow
month_tap_routes_to_daily_same_account_month
liability_row_uses_outstanding_presentation
stale_year_result_is_rejected
```

## 15. Non-goals

No HouseholdMonth substitution, no recognized-income analytics, no charts, no card statement month semantics, no annual implementation.

## 16. Completion checklist

- [ ] Twelve calendar-month buckets are deterministic.
- [ ] Flow and ending balance reconcile exactly.
- [ ] Empty months remain financially truthful.
- [ ] Drill-down uses AccountId + YearMonth.
- [ ] Large-history year switch is bounded.

## 17. Handoff

Phase 114 may aggregate the same account-scoped movement model into calendar-year buckets. It must preserve the opening-adjustment reconciliation equation.
