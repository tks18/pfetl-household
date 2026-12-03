# Phase 089 - Calendar Experience

**Target release:** `v0.6.0`  
**Expected effort:** 2-4 focused hours  
**Previous:** Phase 088 - Calendar Aggregate Query  
**Next:** Phase 090 - Daily Notes Domain and Persistence  
**Risk:** Medium  

## 1. Outcome

Build the Android calendar month experience over Phase 088, with month navigation and day drill-down into the exact Daily date surface.

## 2. UX contract

Calendar shows:
- month header and previous/next month;
- standard seven-column grid;
- selected/today affordances;
- compact day indicators/totals that remain readable;
- explicit mixed-currency handling;
- month-level income/expense/net summary where valid.

Do not copy Money Manager styling. Preserve workflow parity using Material 3 design language.

## 3. Drill-down identity

Tap a date -> navigate/open Daily with that exact `LocalDate`. No re-query by converted timestamp, no approximate matching.

## 4. Month navigation

Request only the visible month plus a tightly bounded adjacent prefetch if measured useful. Late results from a previous month must not replace the current month state.

## 5. Accessibility

Calendar cells require semantic date + financial summary. Color cannot be the only income/expense distinction. Support large fonts without making the grid unusable; details may move to selected-day summary below the grid.

## 6. ViewModel state/actions

State includes requested `YearMonth`, summary, selected day, loading/error, and request generation. Actions include previous/next month, choose month, select day, open selected day.

Month change must invalidate the previous request before launching the new one.

## 7. Files/symbols in scope

Create Calendar route/screen/ViewModel, calendar-cell model/formatter, previews, screenshots, and UI tests. Modify navigation only to route selected LocalDate to Daily.

## 8. Implementation sequence

1. Render static month grid from `YearMonth`.
2. Bind one Phase-088 summary.
3. Add month navigation with stale-result protection.
4. Add day selection and Daily drill-down.
5. Add mixed-currency and accessibility states.
6. Verify large-font layout and screenshot matrix.

## 9. Non-goals

No event editing in cells, no 42 independent flows, no financial formulas in Compose, no trend analytics.

## 10. Required tests

- correct grid alignment for months starting each weekday;
- leap February;
- previous/next year transition;
- tap day opens exact Daily date;
- rapid month navigation ignores stale query result;
- mixed-currency state remains explicit;
- TalkBack announces selected date and totals.

## 11. Manual acceptance

Navigate at least 18 months, including February and year boundaries. Drill into several days and confirm Daily rows reconcile with cell summary.

## 12. Completion checklist

- [ ] Calendar is one aggregate-driven screen.
- [ ] Day drill-down routes to Daily by LocalDate.
- [ ] No financial computation lives in Compose.
- [ ] Accessibility and month-race behavior pass.

## 13. Handoff

Phase 090 introduces Daily Notes as a date-keyed non-financial domain. It must not add note columns to `transaction_record`.
