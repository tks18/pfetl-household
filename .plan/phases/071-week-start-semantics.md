# Phase 071 - Week-Start Semantics

**Target release:** `v0.5.0`  
**Expected effort:** 2-3 focused hours  
**Previous:** Phase 070  
**Next:** Phase 072 - Budget Carry-Over Policy  
**Risk:** Low-Medium  
**Runtime behavior change:** Household week membership becomes configurable  
**Schema/persistence change:** One validated day-of-week preference

## 1. Outcome

Make weekly period boundaries explicit and configurable without duplicating the month resolver architecture.

Introduce a typed week-start value based on Kotlin `DayOfWeek` or a narrow wrapper:

```kotlin
data class WeekStart(val day: DayOfWeek)
```

The default remains Monday until the user changes it.

## 2. Semantics

A household week is always seven consecutive `LocalDate` values:

```text
startInclusive = most recent configured week-start on/before date
endInclusive   = startInclusive + 6 days
```

Examples:

```text
weekStart = MONDAY
2026-12-03 Thursday -> 2026-11-30 .. 2026-12-06

weekStart = SUNDAY
2026-12-03 Thursday -> 2026-11-29 .. 2026-12-05
```

The week identity must be derived from its start date, not ISO week number. ISO week numbering would be wrong when start day is not Monday and becomes awkward around year boundaries.

## 3. Implementation boundary

Extend the same `HouseholdPeriodResolver` from Phase 069. Do not create `WeekPeriodResolver` as a parallel public service.

The resolver may delegate internally to separate month/week policies if that improves SRP, but callers still see one canonical interface.

## 4. Persistence

Use the existing settings persistence seam. Serialize a stable enum token such as `MONDAY`, not locale-specific text.

Changing week start affects future query boundaries only. It never rewrites transactions, automation occurrences or budget history.

## 5. Files in scope

### Create/modify
- `WeekStart.kt` if a wrapper adds validation/serialization value;
- configured period policy/resolver;
- settings model/repository;
- common tests.

### Explicitly out of scope
- weekly budget definitions beyond period support;
- recurrence day-of-week schedules;
- Android week calendar UI.

## 6. Required tests

```text
monday_start_resolves_cross_month_week
sunday_start_resolves_cross_year_week
all_seven_week_start_values_produce_seven_day_periods
week_id_uses_start_date_not_iso_week_number
next_previous_week_are_exactly_seven_days
changing_week_start_does_not_change_month_periods
```

Include Dec/Jan boundaries and leap day.

## 7. Completion checklist

- [ ] Week start is typed and persisted stably.
- [ ] All seven start days resolve correctly.
- [ ] Week IDs are stable across locale changes.
- [ ] Month behavior from Phase 070 is unchanged.
- [ ] No recurrence scheduling was pulled forward.

## 8. Commit

`feat(periods): add configurable household week start`

## 9. Handoff to Phase 072

The period subsystem is now complete enough for budgeting. Phase 072 may define budget carry-over semantics over resolved household periods but must not alter period identities or boundaries.
