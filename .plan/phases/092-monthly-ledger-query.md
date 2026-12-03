# Phase 092 - Monthly Ledger Query

**Target release:** `v0.6.0`  
**Expected effort:** 2-4 focused hours  
**Previous:** Phase 091 - Daily Notes Experience  
**Next:** Phase 093 - Monthly Ledger Experience  
**Risk:** Medium  

## 1. Outcome

Create the read-side contract for chronological transaction browsing across one calendar month. Monthly is a ledger surface, not analytics.

## 2. Model reuse

Reuse the logical ledger identity and row vocabulary from Phase 085. Do not create a second transfer projection.

Monthly page adds day grouping metadata but each item retains the same `LedgerItemId` and `TransactionDetailRef` seen in Daily.

## 3. Query contract

```kotlin
interface MonthlyLedgerQueryRepository {
    suspend fun page(
        month: YearMonth,
        after: MonthlyLedgerCursor?,
        limit: Int,
    ): MonthlyLedgerPage
}
```

Use keyset ordering consistent with Daily. Cursor remains stable under equal timestamps and new rows above current page.

## 4. Range

Use exact calendar month `[firstDay, firstDayOfNextMonth)`. Household custom month-start policy from Batch 09 does not redefine this Money Manager-style Monthly tab unless the UI explicitly labels a Household Period surface. M5 Monthly means calendar month.

## 5. Month totals

The query may return month header totals using the same inclusion rules as Calendar. Keep totals per currency unless explicit conversion is available. Do not introduce trend/category analytics reserved for M6.

## 6. Performance

No full-history load then month filter in Kotlin. No OFFSET paging. Reuse indexes from Daily when appropriate and prove query plan.

## 7. Read model contract

`MonthlyLedgerPage` contains immutable logical ledger items plus cursor and a complete-month summary object computed independently of the currently loaded page subset.

## 8. SQL/query ownership

Prefer reuse/extraction of Phase-085 projection SQL rather than copy-pasting a second transfer-collapse implementation. The date predicate changes from one day to month range; logical identity semantics do not.

## 9. Files/symbols in scope

Create Monthly query spec/cursor/page/repository and SQLDelight query or shared projection extension. Modify query indexes only with plan evidence.

## 10. Implementation sequence

1. Reuse logical projection contract.
2. Implement month-range keyset query.
3. Add complete-month totals query/reuse Calendar aggregate.
4. Test Daily-union equivalence.
5. Inspect large-month query plan.

## 11. Non-goals

No charts, category ranking UI, custom Household period substitution, or full-history preload.

## 12. Required tests

- Jan/Feb/leap/year boundaries;
- Daily union for every date in month equals Monthly logical identity set;
- transfers appear once;
- month totals reconcile to Calendar month summary;
- cursor traversal has no duplicate/skip;
- mixed currencies remain separated.

## 13. Completion checklist

- [ ] Monthly reuses Daily logical identity.
- [ ] Calendar-month boundary is explicit.
- [ ] Paging is keyset-based.
- [ ] Totals reconcile with Calendar.

## 14. Handoff

Phase 093 may render month groups. It cannot derive a second set of financial totals from visible rows only.
