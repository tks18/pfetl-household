# Phase 094 - Total Summary Query Foundation

**Target release:** `v0.6.0`  
**Expected effort:** 2-4 focused hours  
**Previous:** Phase 093 - Monthly Ledger Experience  
**Next:** Phase 095 - Total Summary Experience  
**Risk:** High  

## 1. Outcome

Create bounded all-history summary queries for the Money Manager-style Total surface: income, expense, net cashflow, and basic category/account breakdowns over a selected date range.

## 2. Scope boundary

Total is descriptive aggregation, not analytical storytelling. Allowed:
- total income;
- net expense after rebates;
- net cashflow;
- simple category totals;
- simple account totals/counts;
- selected date range/all time.

Not allowed here:
- trend charts;
- contribution analysis;
- period-over-period growth;
- advanced category drill-down;
- statistical metrics reserved for M6.

## 3. Query spec

```kotlin
data class TotalSummarySpec(
    val startDate: LocalDate?,
    val endDateInclusive: LocalDate?,
)
```

Return per-currency summaries. Do not sum unlike currencies.

## 4. Financial rules

Use the exact Calendar inclusion semantics:
- income included;
- expense entered amount summed signed so rebates reduce expense;
- opening balance excluded;
- ordinary transfer/card settlement excluded;
- transfer fee expense included;
- card/installment/automation transactions follow canonical kind only.

## 5. Category breakdown

Category totals use historical category identity. Archived categories remain groupable. Unresolved imported category references go to an explicit unresolved bucket without mutating source history.

Parent/child rollup must be defined once. B1 may return both direct category total and subtree total as distinct fields; never double-count them into one grand total.

## 6. Account breakdown

Account totals in this surface represent flow through transactions over the range, not current balance/net worth. Name the fields accordingly. Current balances belong to Account/Wealth surfaces.

## 7. SQL/query strategy

Use aggregate SQL, not full-history Kotlin scans. A fixed small set of aggregate queries is acceptable. Inspect query plans on the large-history fixture introduced by the old Batch-10 performance work and retained for Phase 098.

## 8. Result contracts

Define explicit types such as `CurrencyTotalSummary`, `CategoryFlowSummary`, and `AccountFlowSummary`. Each carries currency identity and signed/unsigned semantics in its field names. Avoid generic `amount: Long` bags.

## 9. Drill-through contract

Aggregate rows expose typed filter seeds, for example category/account/date range, not materialized TransactionId lists. Phase 097 may execute those seeds through the shared query vocabulary.

## 10. Files/symbols in scope

Create Total summary spec/models/repository, SQLDelight aggregate queries, mappers, oracle tests, and query-plan tests. No Android UI until Phase 095.

## 11. Implementation sequence

1. Freeze inclusion equations in reference oracle.
2. Implement currency totals.
3. Add category direct/subtree totals with no double count.
4. Add account flow totals.
5. Add drill-through seeds.
6. Reconcile against ledger fixture and inspect plans.

## 12. Non-goals

No current account balance, net worth, XIRR, chart/trend, forecast, or period-over-period comparison.

## 13. Required tests

- all-history totals reconcile to reference ledger fixture;
- rebate reduces expense;
- transfer excluded, fee included;
- category direct/subtree math has no double-count;
- archived/unresolved category behavior;
- account flow totals not mislabeled as balances;
- mixed currencies separate;
- date-range inclusivity exact.

## 14. Completion checklist

- [ ] Total Summary is SQL aggregate-driven.
- [ ] Financial inclusion rules match Calendar/Monthly.
- [ ] Currency safety is explicit.
- [ ] M6 analytics are not pulled forward.

## 15. Handoff

Phase 095 may render these descriptive summaries and offer drill-through using query specs, but it cannot create independent formulas in UI code.
