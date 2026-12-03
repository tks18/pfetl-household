# Phase 088 - Calendar Aggregate Query

**Target release:** `v0.6.0`  
**Expected effort:** 2-4 focused hours  
**Previous:** Phase 087 - Daily Date Navigation and Swipe Behavior  
**Next:** Phase 089 - Calendar Experience  
**Risk:** Medium  

## 1. Outcome

Create one bounded SQL/query operation that returns all visible-day financial summaries for a requested calendar month. Calendar must not execute one query per cell.

## 2. Read models

```kotlin
data class CalendarDaySummary(
    val date: LocalDate,
    val incomeByCurrency: Map<CurrencyId, Long>,
    val expenseByCurrency: Map<CurrencyId, Long>,
    val netCashflowByCurrency: Map<CurrencyId, Long>,
    val logicalItemCount: Int,
)
```

Month summary contains all days plus month totals using the same currency-safe representation.

## 3. Financial inclusion

Only `POSTED` facts participate. Rules:
- income contributes to income;
- positive EXPENSE contributes positive expense;
- negative EXPENSE rebate reduces expense;
- ordinary transfer is excluded from income/expense totals;
- transfer fee EXPENSE contributes expense;
- opening balance excluded from income/expense;
- card purchase is ordinary expense;
- card settlement is transfer and excluded;
- installment/automation-generated transactions contribute according to their canonical kind only.

## 4. Currency safety

Do not add unlike currencies. Until an explicit display/base-currency conversion policy is supplied, aggregate per currency and surface mixed-currency state. Calendar query does not fetch current FX rates to make totals look simpler.

## 5. Logical count

Transfer pair counts as one logical ledger item. Do not double-count physical legs in a day badge/count.

## 6. Query shape

One month request -> one bounded aggregate query (or one carefully justified small fixed set), not 28-42 day queries. Use range `[monthStart, nextMonthStart)` over `financial_date`.

## 7. Query contract

```kotlin
interface CalendarQueryRepository {
    suspend fun month(month: YearMonth): CalendarMonthSummary
}
```

If note-presence is later joined by Phase 091, extend this read projection deliberately rather than performing a second query per calendar day.

## 8. SQL shape

Aggregate by `financial_date` over one range. Transfer exclusion/inclusion must be expressed from canonical kind/pair facts, not inferred from description text. If logical event count is needed, use distinct logical transfer identity rather than physical-row count.

## 9. Files/symbols in scope

Create calendar read models, repository port, SQLDelight aggregate query, mapper, and query-plan tests. Modify only composition wiring and measured indexes.

## 10. Implementation sequence

1. Define per-currency aggregate result.
2. Write trusted in-memory/reference oracle for a small fixture.
3. Implement SQL aggregate.
4. Compare SQL vs oracle for every day.
5. Add transfer logical count.
6. Inspect query plan and only then add indexes.

## 11. Non-goals

No Compose grid, no month navigation UI, no Household custom-period substitution, no charts.

## 12. Required tests

- month boundary inclusion/exclusion;
- leap February;
- rebate reduces expense;
- transfer excluded but counted logically once if count includes ledger events;
- transfer fee included as expense;
- statement/card settlement not misclassified;
- mixed currencies remain separated;
- results reconcile to reference Daily ledger fixture;
- query plan avoids 42 repeated scans.

## 13. Completion checklist

- [ ] Calendar month query is bounded.
- [ ] Financial inclusion matches canonical rules.
- [ ] Mixed currencies are honest.
- [ ] Transfer physical legs are not double-counted.

## 14. Handoff

Phase 089 may render month cells and drill into Daily. It cannot calculate financial totals in Compose.
