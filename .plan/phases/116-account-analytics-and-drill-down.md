# Phase 116 - Account Analytics and Drill-Down

**Target release:** `v0.8.0`  
**Expected effort:** 5-6 focused hours  
**Previous:** Phase 115 - Credit and Debit Specialized Account Workspaces  
**Next:** Phase 117 - Account Workspace Completion Gate  
**Risk:** High - charted account metrics must stay ledger-based  
**Runtime behavior change:** Yes  
**Schema/persistence change:** Read queries/indexes only unless stated below

## 1. Outcome

Add account-centric analytics answering:

```text
How has this Account's position changed?
How much money moved in/out over time?
Which categories/counterparts drove movement?
Which underlying ledger events explain a chart point or summary row?
```

This is different from Phase 106, which asks which Accounts contributed to household recognized Income/Expense.

## 2. Analytical source of truth

M7 account analytics derives from:

```text
POSTED account_delta_minor
+ Account position projection
+ Account-scoped canonical identities
```

not Phase-099 recognized Income/Expense contributions.

Therefore ordinary transfers and settlements legitimately appear in account movement analytics because they change the Account.

## 3. Period contract

Support bounded account analytics periods aligned with Account workspaces:

```text
Calendar month
Calendar year
All available years / explicit custom range where useful
```

Do not silently use HouseholdMonth.

## 4. Position trend

For balance-bearing Accounts, provide end-of-bucket position trend.

```kotlin
data class AccountPositionPoint(
    val periodEnd: LocalDate,
    val rawBalance: MoneyAmount,
    val displayPosition: MoneyAmount,
)
```

For ASSET, display position normally equals raw balance.

For LIABILITY, display position is signed outstanding (`-rawBalance`) with credit represented honestly.

Do not smooth/interpolate financial balances. Missing no-activity buckets may carry the previous ending balance because that is the actual as-of balance, but mark/generate them deterministically.

## 5. Movement trend

```kotlin
data class AccountMovementBucket(
    val period: DateRange,
    val inflow: MoneyAmount,
    val outflow: MoneyAmount,
    val netMovement: MoneyAmount,
    val openingBalanceDelta: MoneyAmount,
    val endingRawBalance: MoneyAmount,
)
```

Use the exact Phase-111 equations.

## 6. Movement breakdown

Provide typed breakdown dimensions where meaningful:

```text
Transaction kind / movement type
Category for income/expense
Counterpart Account for transfers
```

Do not force transfers into fake categories.

Opening balance appears as `Opening adjustment`, never income.

For card Account, settlements are a distinct movement type from purchases/rebates.

## 7. Debit-card analytics

Debit instrument has no position trend.

Its analytics are usage-only from payment-instrument provenance:

```text
spend
rebates
net usage
category breakdown
usage trend
```

All rows drill through to the canonical transaction financially owned by the historical funding Account.

Do not label debit usage as Account balance change.

## 8. Credit-card analytics

Credit card may expose:

- outstanding trend from Account position;
- purchases/rebates movement;
- settlement movement;
- optional statement due overlay if Phase-056 read model supports it cleanly.

Do not use recognition-policy expense dates for outstanding trend. Ledger date owns position.

## 9. Chart wrappers

Reuse Phase-100 PFETL chart wrappers. M7 screen code must not import Vico directly.

Chart numeric adapters may convert exact minor units to render coordinates only at the final chart boundary. Textual labels and reconciliation remain exact `Long` money.

Every chart has an equivalent textual/table interpretation for accessibility.

## 10. Drill-down identity

A chart point/breakdown row produces a typed `AccountDrillDownSpec`:

```kotlin
data class AccountDrillDownSpec(
    val accountId: AccountId,
    val startDate: LocalDate,
    val endDateInclusive: LocalDate,
    val movementFilter: AccountMovementFilter?,
    val categoryId: CategoryId?,
    val counterpartAccountId: AccountId?,
)
```

Executing it returns Phase-111 account ledger identities, not a second transaction model.

## 11. Query strategy

Use grouped SQL/bounded account-scoped queries. Do not materialize entire history in Kotlin to chart it.

Position trend may use end-of-bucket balance anchors/window queries. Movement breakdown must not run one query per category/counterpart.

Inspect query plans on:

- one Account with 20k events;
- 20-year history;
- dense transfer counterpart set.

## 12. Reconciliation invariants

For every selected period:

```text
SUM(inflow) - SUM(outflow)
= netMovement
```

and:

```text
startRawBalance
+ openingBalanceDelta
+ netMovement
= endRawBalance
```

When breakdown covers the complete movement domain:

```text
SUM(breakdown signed movement)
= netMovement
```

Position chart final point must equal Phase-023 as-of balance projection.

## 13. UI experience

Account detail gets an analytics action/section rather than replacing Daily/Monthly/Annual.

Recommended hierarchy:

```text
Position trend
Movement summary
Inflow/outflow trend
Breakdown
Underlying events
```

Do not overload the first screen with every possible chart.

## 14. Accessibility

- chart point values available as text/list;
- positive/negative movement not color-only;
- liability outstanding label explicit;
- debit usage labeled as usage;
- chart gestures have keyboard/accessibility alternatives where supported;
- reduced motion disables nonessential chart transitions.

## 15. Required tests

```text
final_position_point_equals_phase023_balance
movement_bucket_reconciles_to_daily_monthly_annual_contract
ordinary_transfer_participates_in_account_movement
card_settlement_participates_in_account_movement_not_expense_methodology
debit_instrument_has_usage_trend_but_no_position_trend
category_breakdown_excludes_transfer_from_fake_category
counterpart_breakdown_preserves_transfer_pair_identity
drilldown_identity_matches_phase111_rows
chart_wrapper_receives_exactly_reconciled_points
```

## 16. Files/symbols in scope

Create account analytics read models/query repository/use cases, chart presentation mappers, account analytics screen/section, drill-down spec/executor, tests/goldens.

Reuse Phase-100 chart package and Phase-111 account detail identity.

## 17. Non-goals

No household net worth, investment return analytics, XIRR, statement recognition analytics, generic BI builder, or Windows charts.

## 18. Completion checklist

- [ ] Account analytics uses ledger movement, not M6 recognition.
- [ ] Position and movement equations reconcile exactly.
- [ ] Debit-card analytics is usage-only.
- [ ] Credit-card analytics stays ledger-based.
- [ ] Charts have textual equivalents and stable drill-down.
- [ ] Query plans are bounded.

## 19. Handoff

Phase 117 must certify overview, Daily/Monthly/Annual, specialized card/debit workspaces, analytics and drill-down as one coherent account-centric system.
