# Phase 087 - Daily Date Navigation and Swipe Behavior

**Target release:** `v0.6.0`  
**Expected effort:** 2-4 focused hours  
**Previous:** Phase 086 - Daily Ledger Experience  
**Next:** Phase 088 - Calendar Aggregate Query  
**Risk:** Medium  

## 1. Outcome

Add deterministic previous/next/date-picker navigation to Daily, including horizontal swipe behavior, without coupling financial-date state to wall-clock timestamps or spawning overlapping paging chains.

## 2. Date authority

Selected date is `LocalDate`. Inject the application clock only for the `Today` action. Never derive historical financial dates from a mutable current time zone.

## 3. Navigation actions

Support:
```text
Previous day
Next day
Today
Choose date
Horizontal swipe previous/next
```

Date-picker and swipe dispatch the same ViewModel action path.

## 4. Paging invalidation

Changing date must:
1. cancel/ignore outstanding page loads for the previous date;
2. clear its cursor chain;
3. request the first page for the new date;
4. reject late results belonging to stale date generation.

Use an explicit request generation/token or structured coroutine cancellation. Do not let a slow previous-day query overwrite the new screen.

## 5. Swipe semantics

One completed swipe changes exactly one calendar day. Velocity/threshold tuning belongs in UI code, while the resulting `LocalDate +/- 1` belongs in ViewModel/application state.

Do not create an infinite pager that retains hundreds of day screens in memory.

## 6. Future dates

Allow navigation to future dates only if the broader product allows viewing scheduled/future intent here. B1 Daily is posted-ledger history, so default to today as the latest navigable posted date unless a later roadmap phase explicitly adds future ledger mode.

## 7. State model

Conceptually:
```kotlin
data class DailyDateState(
    val selectedDate: LocalDate,
    val requestGeneration: Long,
)
```

`requestGeneration` need not be user-visible. Its purpose is to reject stale async results when cancellation cannot prevent completion.

## 8. Navigation persistence

Use saved-state restoration for the selected date. Restoring the app after process death on a historical date returns to that date, not silently to today. A deliberate `Today` action resets it.

## 9. Files/symbols in scope

Modify Daily ViewModel/actions, date header/picker, gesture container, and navigation state tests. Do not create a separate repository or per-date cache.

## 10. Implementation sequence

1. Add explicit previous/next/today actions.
2. Add date picker and saved-state restoration.
3. Centralize `setDate()` generation invalidation.
4. Add swipe gesture as another producer of `setDate()`.
5. Add race tests with delayed fake repository.
6. Tune gesture semantics only after correctness passes.

## 11. Non-goals

No week pager, no month pager, no scheduled-future timeline, no gesture-driven transaction editing.

## 12. Required tests

- Dec 31 -> Jan 1 and Jan 1 -> Dec 31;
- leap-year Feb 28/29 and Mar 1;
- date picker uses exact LocalDate;
- rapid swipes cannot surface stale rows;
- Today uses injected clock;
- process recreation restores selected date;
- back behavior remains route-level, not one-day history undo.

## 13. Manual acceptance

Rapidly swipe across month/year boundaries and use date picker to jump several years. Verify visible rows always belong to the header date.

## 14. Completion checklist

- [ ] One selected LocalDate is authoritative.
- [ ] Stale query results cannot cross dates.
- [ ] Swipe/date-picker share one state path.
- [ ] Boundary-date tests pass.

## 15. Handoff

Phase 088 may aggregate a visible calendar month. It should reuse canonical transaction inclusion rules, not inspect Daily UI state.
