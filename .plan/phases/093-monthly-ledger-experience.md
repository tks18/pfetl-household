# Phase 093 - Monthly Ledger Experience

**Target release:** `v0.6.0`  
**Expected effort:** 2-4 focused hours  
**Previous:** Phase 092 - Monthly Ledger Query  
**Next:** Phase 094 - Total Summary Query Foundation  
**Risk:** Medium  

## 1. Outcome

Build the Monthly ledger experience with month navigation, day-grouped chronological rows, month totals, and exact routing to Transaction Detail.

## 2. Layout

Screen contains:
- month selector/header;
- per-currency month income/expense/net summary;
- day headers;
- rows using the same visual vocabulary as Daily;
- paging append state.

Do not add charts here.

## 3. Navigation

Previous/next month and month picker share one state path. Query changes cancel stale page chains exactly as Daily date navigation does.

## 4. Day drill-down

Tapping a day header/secondary action may open Daily for that LocalDate. Tapping an item opens its canonical detailRef.

## 5. State/actions

State owns selected `YearMonth`, loaded items, cursor, complete-month summary, loading/error flags, and request generation. Actions mirror Daily paging plus previous/next/choose month and open day/item.

## 6. Files/symbols in scope

Create Monthly route/screen/ViewModel/day-header composable and screenshot/UI tests. Reuse Daily row component only if it stays context-neutral.

## 7. Implementation sequence

1. Wire first month page + complete summary.
2. Group loaded rows by financialDate without changing order.
3. Add paging.
4. Add month navigation/stale cancellation.
5. Add day and item drill-down.
6. Accessibility/golden/manual reconciliation.

## 8. Non-goals

No monthly chart, budget overlay, trend comparison, or independent transaction detail.

## 9. Required tests

- month transition cancels stale loads;
- day grouping order stable;
- transfer identity same as Daily;
- month totals not computed from only loaded page rows;
- item -> detail identity exact;
- accessibility and 200% font remain usable.

## 10. Manual acceptance

Open a transaction-heavy month, traverse all pages, compare several dates against Daily and the same month against Calendar totals.

## 11. Completion checklist

- [ ] Monthly uses Phase-092 query state.
- [ ] Totals come from complete month aggregate, not visible page subset.
- [ ] Identity matches Daily/Calendar.
- [ ] No chart/analytics scope creep.

## 12. Handoff

Phase 094 creates the Total summary query foundation over bounded all-history aggregation. It must remain descriptive summary, not M6 analytics methodology.
