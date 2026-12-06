# Phase 097 - Search and Compound Filter Experience

**Target release:** `v0.6.0`
**Expected effort:** 2-4 focused hours
**Previous:** Phase 096 - Search Query Engine
**Next:** Phase 098 - Ledger, Calendar and Search Completion Gate
**Risk:** High

## 1. Outcome

Build the Android Search experience and a bounded typed compound-filter model that can also support Total drill-through without creating a generic query language.

## 2. Filter contract

Conceptually:
```kotlin
data class LedgerSearchSpec(
    val text: String?,
    val dateRange: ClosedRange<LocalDate>?,
    val kinds: Set<TransactionKind>,
    val accountIds: Set<AccountId>,
    val categoryIds: Set<CategoryId>,
    val tagIds: Set<TagId>,
    val amountRange: MoneyMinorRange?,
)
```

Transfer filtering must define whether source or destination account match qualifies. B1: match when either side matches, while result remains one logical Transfer item.

## 3. Currency/amount filter

Amount range must be currency-qualified. Do not compare raw minor units across currencies as if they shared a scale/value.

## 4. Query execution

Compose text + structured predicates in SQL/FTS query infrastructure. Do not:
- load FTS results and filter thousands of rows in Kotlin;
- build raw SQL strings from UI state;
- treat first loaded page as the full result set.

Use keyset paging for long result sets.

## 5. UX

Search screen contains:
- debounced text field;
- filter chips/count;
- filter sheet with date/kind/account/category/tag/amount sections;
- clear-all;
- paged result list using Daily row vocabulary;
- empty/error/loading states.

Debounce changes text query only; structured Apply is explicit. Canceling a filter sheet leaves active spec unchanged.

## 6. Result interactions

Tap -> canonical Transaction Detail. Filtered result identity must match Daily/Monthly/Total drill-through for the same event.

## 7. Filter semantics

Category filter matches the exact CategoryId unless the user explicitly selects a subtree option. Do not silently include descendants. Tag filters default to ANY vs ALL only if the UI makes that mode explicit; choose one B1 default and test it.

Kind filter operates on canonical `TransactionKind`; presentation badges do not become filter kinds.

## 8. Files/symbols in scope

Create Search route/screen/ViewModel, filter spec/builder, filter sheet, result rows, debounce helper, and UI/benchmark tests. Reuse query-layer types from 096 and selector data from earlier batches.

## 9. Implementation sequence

1. Wire text-only paged search.
2. Add filter draft vs active spec.
3. Add typed predicates one family at a time.
4. Add Total drill-through seed conversion.
5. Add stale-query cancellation and keyset paging.
6. Benchmark compound queries and inspect plans.

## 10. Non-goals

No bulk edit/delete, saved searches, recommendation ranking, or arbitrary user-authored SQL/filter expressions.

## Debug demo acceptance

Include recognizable synthetic descriptions and payees, tags and entries in distinct periods. From PFETL Demo, verify matching results, compound filters, and a no-results query.

## 11. Required tests

- text only;
- each structured filter independently;
- text + 3+ filters;
- account filter matches either transfer side once;
- category subtree policy explicit;
- amount filter currency-qualified;
- changing query cancels stale page chain;
- empty query + no filters yields explicit recent/all policy rather than accidental unbounded load;
- clear-all restores default state;
- Total category/account drill-through produces equivalent result set.

## 12. Performance

Retain the old Batch-10 large-history fixture. Benchmark common search, rare search, compound search, next-page fetch, and rapid query replacement. Add indexes only from measured plans.

## 13. Completion checklist

- [ ] Search UI uses typed spec.
- [ ] Compound predicates execute in query layer.
- [ ] Paging is keyset-based.
- [ ] Transfer/account semantics are explicit.
- [ ] Total drill-through can reuse the same filter vocabulary.

## 14. Handoff

Phase 098 certifies the entire M5 read/navigation subsystem. No new capability should be introduced there except repairs required to pass the gate.
