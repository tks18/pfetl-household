# Phase 114 - Account Annual Workspace

**Target release:** `v0.8.0`  
**Expected effort:** 3-4 focused hours  
**Previous:** Phase 113 - Account Monthly Workspace  
**Next:** Phase 115 - Credit and Debit Specialized Account Workspaces  
**Risk:** Medium  
**Runtime behavior change:** Yes  
**Schema/persistence change:** Read queries/indexes only unless stated below

## 1. Outcome

Build the Account Annual workspace across the Account's historical calendar years, with exact inflow, outflow, net movement and year-end position.

## 2. Year range

The read model derives year range from canonical Account ledger evidence, not hard-coded UI limits.

Include years from the earliest relevant financial date through the selected/current year. For archived Accounts, stop naturally at the requested/current horizon without inventing activity.

Do not create thousands of empty future years.

## 3. Annual equations

For each calendar year:

```text
inflow
outflow
netMovement
openingBalanceDelta
yearEndRawBalance
```

use the exact Phase-111 definitions.

Reconciliation across years:

```text
previousYearEnd + openingBalanceDelta + netMovement = yearEndRawBalance
```

No M6 recognition-date logic participates.

## 4. UI

Header shows the visible year span and current Account identity. Each row shows:

```text
2026
Inflow ...
Outflow ...
Net ...
Ending balance / outstanding ...
```

Tap year -> Account Monthly workspace with that year selected.

A chart icon/analytics action may route to Phase 116 once available, but this phase does not author charts.

## 5. Liability/card handling

Generic liability Account uses outstanding/credit presentation for ending position.

Credit-card statement payable is not the annual ending balance. Phase 115 may enrich the specialized card workspace but cannot replace this ledger-based annual history.

## 6. Debit-card instrument

Debit-card instrument has no balance-bearing annual workspace. The shell routes behavior `DEBIT_CARD` to specialized usage history in Phase 115 instead of rendering meaningless zero-balance years.


## 7. Query ownership and deterministic ordering

Phase 114 reuses the Phase-111 annual bucket contract. Add a dedicated grouped SQLDelight query only if the repository still performs per-year loops.

Years are returned ascending or descending according to one documented UI convention, with a stable integer-year key. UI sorting must not depend on localized year labels.

The query/result includes explicit zero-flow years only when they fall between the Account's first and last relevant historical years and carrying the balance helps explain continuity. Years before Account inception and unbounded future years are absent.

## 8. State and stale-result handling

```kotlin
data class AccountAnnualUiState(
    val accountId: AccountId,
    val header: AccountDetailHeader,
    val rows: List<AccountYearRowUi>,
    val loading: Boolean,
    val error: AccountWorkspaceError?,
)
```

If Account navigation changes while an annual request is in flight, the old response cannot populate the new Account. Use the same request-generation/cancellation pattern as Daily/Monthly.

A failed refresh never synthesizes zero-year rows.

## 9. Implementation sequence

1. Lock historical-year range and reconciliation oracle.
2. Verify grouped annual repository query and index plan.
3. Map ASSET/LIABILITY ending position semantics.
4. Implement annual list and typed year drill-down.
5. Add archived/long-history states.
6. Add accessibility/goldens and physical-device QA.
7. Reconcile annual rows against Monthly for several Accounts.

## 10. Files and symbols in scope

### Create

- Annual UiState/actions/ViewModel;
- annual presentation rows;
- Account Annual screen/section;
- grouped annual query only if needed;
- previews/goldens/tests.

### Modify

- Account detail shell tab wiring;
- typed navigation to Monthly with selected year.

### Do not modify

- Account balance engine;
- Household period engine;
- card statement year logic;
- debit usage specialization;
- Account settings.

## 11. Edge cases

Explicitly cover:

- Account opening in late December;
- leap-year histories;
- zero-activity year between active years;
- archived Account with no recent activity;
- liability crossing through zero;
- opening-balance correction inside a historical year;
- 20+ year synthetic history;
- same Account renamed after historical years, preserving stable AccountId.

## 12. Manual acceptance

For representative asset/liability Accounts:

1. compare year rows against sum of Monthly flow rows;
2. compare year-end position against trusted Dec-31/as-of balance;
3. tap year and verify exact Monthly selection;
4. test long-history scroll, TalkBack and 200% font;
5. verify no fiscal/Household-period labels leak into Annual.

## 13. Performance

Use grouped annual SQL/bounded aggregation. No one-query-per-year loop. On 30 years of synthetic history, query time scales with indexed/grouped data rather than number of UI navigations.

## 14. Accessibility/goldens

Cover asset, liability, archived Account, zero-activity intermediary year, and long history. TalkBack reads year and all financial values with labels.

## 15. Required tests

```text
year_rows_cover_exact_historical_range
year_flow_equals_sum_of_month_flows
opening_delta_reconciliation_is_exact
year_end_matches_phase023_as_of_dec31
year_tap_routes_to_monthly_same_account
debit_instrument_never_enters_balance_annual_path
credit_card_year_end_is_ledger_position_not_statement_due
```

## 16. Non-goals

No fiscal year, HouseholdYear, investment return calculation, card statement annual analytics, or chart rendering.

## 17. Completion checklist

- [ ] Calendar-year history is exact.
- [ ] Annual flow reconciles to Monthly.
- [ ] Year-end position reconciles to balance engine.
- [ ] Debit instruments are routed away from fake balance workspace.
- [ ] Year drill-down is stable.

## 18. Handoff

Phase 115 may add behavior-specific Account workspaces while retaining the Daily/Monthly/Annual ledger contracts for every balance-bearing Account.
