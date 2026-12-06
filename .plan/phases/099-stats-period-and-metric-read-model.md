# Phase 099 - Stats Period and Metric Read Model

**Target release:** `v0.7.0`
**Expected effort:** 5-6 focused hours
**Previous:** Phase 098 - Ledger, Calendar and Search Completion Gate
**Next:** Phase 100 - Charting Foundation and PFETL Chart Wrappers
**Risk:** High - first analytical semantic layer
**Runtime behavior change:** Yes - household analytics becomes queryable from canonical truth
**Schema/persistence change:** Read queries/indexes only; no analytical fact table

## 1. Outcome

Create the single typed analytical read contract that every M6 statistics surface uses. The phase must answer three questions without introducing a second financial engine:

1. **Which dates belong to the selected statistics period?**
2. **Which canonical financial facts contribute to Income or Expense analytics?**
3. **Which logical identity must be used for drill-through?**

At phase end, later screens can request an `INCOME` or `EXPENSE` metric for Weekly, Monthly, Annually or custom Period ranges and receive exact, currency-separated aggregate rows plus stable drill-through identities.

## 2. Inherited authority

Phase 098 guarantees one canonical ledger/read identity vocabulary. M6 must query canonical financial truth directly; it must not scrape Daily, Monthly or Total UI models.

The following earlier policies are authoritative and are reused rather than reinterpreted:

- Phase 027 transaction kind/sign/lifecycle;
- Phase 031 negative EXPENSE rebate semantics;
- Phase 039 transfer-as-expense reporting policy;
- Phase 055 card expense-recognition policy;
- Phase 069-071 household month/week boundaries;
- Phase 075 budget spend inclusion rules;
- Phase 085 logical ledger identity (`TransactionId` or `TransferPairId`).

## 3. Statistics period contract

Create typed values conceptually equivalent to:

```kotlin
enum class StatsMetric {
    INCOME,
    EXPENSE,
}

sealed interface StatsPeriodSpec {
    data class Weekly(val containing: LocalDate) : StatsPeriodSpec
    data class Monthly(val containing: LocalDate) : StatsPeriodSpec
    data class Annually(val year: Int) : StatsPeriodSpec
    data class Period(
        val startInclusive: LocalDate,
        val endInclusive: LocalDate,
    ) : StatsPeriodSpec
}

data class ResolvedStatsPeriod(
    val kind: StatsPeriodKind,
    val startInclusive: LocalDate,
    val endInclusive: LocalDate,
    val displayLabel: String,
)
```

Resolution rules:

- `Weekly` uses the Phase-071 configured `weekStart` and produces exactly seven dates.
- `Monthly` uses the Phase-069/070 `HouseholdMonth` boundary, including a configured month-start day other than 1.
- `Annually` is **calendar year Jan 1 through Dec 31** in B1. Do not invent fiscal-year semantics.
- `Period` is explicit inclusive start/end and rejects `end < start`.
- Period resolution is pure `LocalDate` logic. It does not read the device clock or time zone internally.

This intentionally differs from M5's `Monthly Ledger`, which remains a calendar-month browsing surface. Statistics monthly semantics honor the configured household month boundary.

## 4. One analytical contribution vocabulary

Introduce an internal/query read model conceptually equivalent to:

```kotlin
sealed interface AnalyticsCategoryKey {
    data class Category(val categoryId: CategoryId) : AnalyticsCategoryKey
    data object TransferAsExpense : AnalyticsCategoryKey
    data class UnresolvedHistorical(val sourceRef: String?) : AnalyticsCategoryKey
}

data class AnalyticsContribution(
    val logicalId: LedgerItemId,
    val detailRef: TransactionDetailRef,
    val metric: StatsMetric,
    val effectiveDate: LocalDate,
    val amountMinor: Long,          // signed analytical amount
    val currencyId: CurrencyId,
    val accountId: AccountId,
    val categoryKey: AnalyticsCategoryKey?,
    val sourceFinancialDate: LocalDate,
    val recognition: RecognitionProvenance,
)
```

This is a **read projection**, not a persisted accounting fact.

The contribution amount is exact integer minor units. No `Double`/`Float` enters financial calculations.

## 5. Income contribution rules

For `POSTED INCOME`:

```text
recognized amount = enteredAmountMinor   // settled in owning account's currency (TransactionRecord.currencyId)
recognition date  = financialDate
```

For cross-currency `INCOME` (with an owned `TransactionExchangeFact`), canonical analytics attribution uses the settled account-currency `enteredAmountMinor` (`accountAmount`) partitioned under the account's `CurrencyId`, while drill-down may surface original `foreignAmount` / `exactRate` provenance. Do not convert or substitute current exchange rates.

Income categories must preserve stable CategoryId even when archived. Historically unresolved source category references use the explicit unresolved analytical bucket rather than a fabricated canonical category.

Opening balance, transfer legs, card settlement and EXPENSE rows never contribute to INCOME.

## 6. Expense contribution rules

Base expense rule:

```text
POSTED EXPENSE +100  -> analytical expense +100
POSTED EXPENSE -25   -> analytical expense -25
```

Therefore rebates reduce expense and never become INCOME. Cross-currency `EXPENSE` (including negative rebates) contributes the settled account-currency `enteredAmountMinor` (`accountAmount`) under the account's `CurrencyId`, preserving original `foreignAmount` / `exactRate` in drill-down.

Transfer fee EXPENSE follows normal expense/category rules exactly once.

Installment and automation-created EXPENSE rows are ordinary canonical expense facts and receive no special analytics kind.

## 7. Transfer-as-expense projection

For a transfer whose typed destination behavior/policy says it contributes to this reporting surface:

- ledger rows remain `TRANSFER_OUT` + `TRANSFER_IN`;
- create one derived `EXPENSE` analytical contribution for the qualifying transfer amount;
- `logicalId` is the `TransferPairId`;
- `detailRef` resolves the same pair;
- `categoryKey = TransferAsExpense` unless a future explicit policy supplies a canonical expense category;
- attribute `accountId` to the source account where the economic outflow occurred;
- never include the separately linked fee through this derived contribution because the fee is already an ordinary EXPENSE.

Do not fabricate a Category row called “Transfer”.

## 8. Credit-card recognition policy: transaction time

For `TRANSACTION_TIME`, each card EXPENSE contribution keeps:

```text
effectiveDate = purchase/rebate financialDate
amount        = signed EXPENSE entered amount
category      = original category
```

Nothing special is persisted.

## 9. Credit-card recognition policy: lump sum at settlement

This phase resolves the downstream contract intentionally left open in Phase 055.

For a card using `LUMP_SUM_AT_SETTLEMENT`:

1. group canonical card EXPENSE/rebate transactions by Phase-054 statement membership;
2. preserve each transaction's category and signed amount;
3. determine whether the statement has become fully settled using the Phase-056/058 payable/settlement engine;
4. if not fully settled, those expense contributions are `DEFERRED` and do not enter recognized expense totals yet;
5. on the **first active settlement date on which `remainingStatementDue <= 0`**, emit all eligible net statement expense contributions with that date as `effectiveDate`;
6. do not use `statementBalanceAtClose` itself as expense amount because it may include carried unpaid liability or other balance effects;
7. if later edits/voids reopen the statement, analytics is recomputed from current canonical evidence. This follows Phase 055's B1 “current policy reinterprets history” rule.

This produces a true lump-sum timing policy without creating duplicate settlement EXPENSE rows or losing category attribution.

Expose deferred amount by currency in the result so the UI can explain why ledger-period card purchases may not yet appear in recognized expense analytics.

## 10. Currency rule

M6 B1 never silently converts currencies for aggregate statistics.

All aggregate outputs are partitioned by `CurrencyId`. If more than one currency is present, the UI must select or separate currency scopes explicitly.

Do not use today's FX rate to combine historical amounts.

## 11. Query/read-model result

Create a result contract along these lines:

```kotlin
data class StatsMetricResult(
    val metric: StatsMetric,
    val period: ResolvedStatsPeriod,
    val currencyId: CurrencyId,
    val totalMinor: Long,
    val deferredMinor: Long,
    val rootCategories: List<CategoryMetricRow>,
)

data class CategoryMetricRow(
    val key: AnalyticsCategoryKey,
    val label: String,
    val amountMinor: Long,
    val shareBasisPoints: Int?,
    val transactionCount: Int,
)
```

`shareBasisPoints` must be calculated from exact integer amounts using checked arithmetic and an explicit rounding rule. It is presentation metadata, not stored truth.

If the metric total is zero or negative, percentages that require a positive denominator are `null`; do not manufacture percentages.

## 12. Category roll-up

The top-level Statistics distribution ranks **root categories** by default.

For a child transaction:

```text
child contribution
→ included in child identity
→ rolled once into its root category for root distribution
```

A root transaction plus child transactions must not double count when the root summary is calculated.

Archived categories remain historically resolvable. Missing historical references remain in the unresolved bucket.

## 13. Repository/query boundary

Add an analytics read port/use case. Suggested responsibilities:

```text
resolvePeriod(spec)
queryMetric(metric, period, currency)
queryAvailableCurrencies(metric, period)
```

The SQLDelight/data layer may use CTEs/views inside query files, but do not create an authoritative analytics table or materialized cache.

Policy composition should be testable in shared code. Where SQLite grouping can safely perform work, use it rather than loading the entire ledger into Kotlin.

## 14. SQL/index strategy

Critical query predicates include:

- `status = POSTED`;
- `financial_date` or derived recognition date context;
- `kind`;
- `account_id`;
- `category_id`;
- transfer pair/policy joins;
- card statement/settlement provenance.

Inspect `EXPLAIN QUERY PLAN` using a large seeded history. Add only indexes justified by observed plans.

Avoid:

```text
one SQL query per category
one SQL query per transaction to resolve hierarchy
full-ledger load + Kotlin groupBy for every period switch
```

## 15. Files/symbols in scope

### Shared/domain/application

Create the period/metric/category/contribution read models and analytics query port/use case under the existing `shared` package boundaries.

### Data

Add focused SQLDelight analytics queries/repository adapter and justified indexes.

### Android

No production Statistics screen yet. A tiny developer/debug consumer is allowed only if needed to prove the contract.

### Explicitly do not modify

- transaction kinds/deltas;
- category persistence;
- Account balance engine;
- card statement/settlement ledger behavior;
- budget formulas;
- M5 Daily/Monthly/Total query models.

## 16. Required tests

Period:

```text
weekly_respects_configured_week_start
monthly_respects_household_month_start
monthly_day_31_clamps_without_drift
annual_is_calendar_year
custom_period_rejects_reverse_range
```

Financial:

```text
income_uses_posted_income_only
expense_rebate_reduces_expense
opening_balance_excluded
ordinary_transfer_excluded
transfer_as_expense_contributes_once
transfer_fee_not_double_counted
installment_expense_is_ordinary_expense
automation_expense_is_ordinary_expense
voided_rows_excluded
```

Card policy:

```text
transaction_time_uses_purchase_date
settlement_time_defers_unsettled_statement
settlement_time_recognizes_all_statement_expense_on_full_settlement_date
settlement_time_preserves_original_categories
carried_statement_balance_is_not_misclassified_as_expense
rebate_reduces_deferred_statement_expense
reopened_statement_recomputes_recognition
```

Identity/currency:

```text
transfer_contribution_drills_to_same_transfer_pair
historical_archived_category_keeps_identity
unresolved_category_uses_explicit_bucket
currencies_never_sum_implicitly
```

## 17. Manual/query proof

Using a synthetic fixture with two currencies, a custom month-start day, a transfer-as-expense destination, transaction-time card and settlement-time card:

1. calculate expected contributions by hand;
2. query Weekly/Monthly/Annual/custom periods;
3. inspect category totals and deferred card amounts;
4. switch card recognition policy and prove ledger rows/balances remain unchanged while analytics timing changes;
5. inspect query plans.

## 18. Non-goals

No charts, Compose Statistics screen, saved analytics views, forecasting, anomaly detection, net-worth analytics, investment analytics or generic BI query language.

## 19. Completion checklist

- [ ] One Stats period resolver exists.
- [ ] One Income/Expense analytical contribution contract exists.
- [ ] Card/transfer/rebate policies are reused exactly.
- [ ] Settlement-time card recognition is deterministic and tested.
- [ ] Results are exact minor units and currency-separated.
- [ ] Root category roll-up cannot double count.
- [ ] Query plan is bounded and inspected.
- [ ] No analytical fact table became authoritative.

## 20. Commit

`feat(analytics): add stats period and metric read model`

## 21. Handoff to Phase 100

Phase 100 may render already-computed analytical values. It must not place financial aggregation, percentage methodology or category roll-up logic inside chart components.
