# Phase 070 - Month-Start Semantics

**Target release:** `v0.5.0`  
**Expected effort:** 3-4 focused hours  
**Previous:** Phase 069  
**Next:** Phase 071 - Week-Start Semantics  
**Risk:** Medium  
**Runtime behavior change:** Household month membership becomes configurable  
**Schema/persistence change:** Persist one validated month-start setting through the existing settings mechanism

## 1. Outcome

Extend the Phase-069 resolver so a household month can begin on a configured day-of-month instead of always on calendar day 1.

Example for `monthStartDay = 15`:

```text
Household February 2026
start = 2026-02-15
end   = 2026-03-14
```

A transaction on March 4 belongs to that household February period. Every later budget and analytics consumer inherits this exact mapping.

## 2. Product contract

Introduce one setting:

```kotlin
@JvmInline
value class MonthStartDay(val value: Int) // 1..31
```

The value expresses the intended ordinal day. It is **not mutated** when a particular month is shorter.

For an anchor larger than the month's last day, use the month's last valid date for that occurrence while preserving the original anchor for the next month.

Thus with start day 31:

```text
2026-01-31
2026-02-28
2026-03-31
2026-04-30
2026-05-31
```

February does not permanently turn `31` into `28`.

## 3. Label semantics

The household month label belongs to the calendar month containing the **period start**.

For start day 15:

```text
2026-02-15 .. 2026-03-14 => label 2026-02
2026-03-15 .. 2026-04-14 => label 2026-03
```

Do not label by period end because that causes unintuitive budget references and migration ambiguity.

## 4. Algorithm

Implement a pure helper conceptually equivalent to:

```text
anchorDate(year, month, desiredDay)
  = LocalDate(year, month, min(desiredDay, lengthOfMonth))
```

To resolve the containing period for `date`:
1. compute the anchor in `date.year/date.month`;
2. if `date >= anchor`, that anchor is the period start;
3. otherwise use the previous calendar month's anchor;
4. compute next anchor from the **configured desired day**, not from the clamped start date;
5. `endInclusive = nextAnchor - 1 day`.

Do not implement this as a fixed duration.

## 5. Persistence and configuration

Store the setting through the existing Household settings repository/DataStore seam established by earlier phases. Do not create a new SQLite table merely for one preference unless the existing settings architecture requires SQLite.

Requirements:
- default = 1;
- valid range 1..31;
- invalid persisted value fails validation and surfaces a diagnosable configuration error;
- changing the preference changes **read-time period mapping** only; it does not rewrite transaction dates or duplicate budget records.

## 6. Files in scope

### Create/modify shared
- `MonthStartDay.kt`
- configured resolver/policy implementation
- settings model/repository key
- common tests

### Modify Android only if required for settings plumbing
No visible settings screen in this phase. UI belongs to Phase 076 or the existing general Settings surface as defined by roadmap.

### Do not modify
- transaction rows;
- budget definitions;
- automation recurrence;
- calendar UI.

## 7. Query-consumer rule

Any query wanting a household month must receive explicit `startInclusive/endInclusive` from the resolver and filter on `financial_date BETWEEN ? AND ?` or the SQLDelight equivalent.

Never encode `strftime('%m', financial_date)` as household-month semantics.

## 8. Required tests

Cover all anchors 1..31 across at least 2024-2028.

Mandatory named cases:

```text
start_15_places_march_4_in_february_household_month
start_31_clamps_february_but_recovers_march_31
start_30_clamps_february_and_uses_march_30
leap_february_uses_29_when_anchor_exceeds_length
periods_are_contiguous_for_every_anchor
changing_setting_does_not_mutate_financial_date
invalid_zero_rejected
invalid_32_rejected
```

## 9. Manual proof

Using a small seeded dataset with transactions on the 14th, 15th and 16th:
- set month start to 15;
- inspect a temporary developer/debug period projection or test harness;
- prove the 14th belongs to the prior household month while 15th begins the new one;
- restore setting and prove no transaction row changed.

No production budget UI is needed yet.

## 10. Non-goals

Do not implement:
- week-start configuration;
- carry-over;
- budget UI;
- month-end business-day shifting;
- locale-dependent month starts.

## 11. Completion checklist

- [ ] `MonthStartDay` is typed and validated 1..31.
- [ ] Short-month clamping preserves original anchor intent.
- [ ] Period label follows start month.
- [ ] Settings persistence round-trips.
- [ ] Queries consume resolved bounds rather than calendar SQL shortcuts.
- [ ] All anchor/leap-year tests pass.

## 12. Commit

`feat(periods): support configurable household month start`

## 13. Handoff to Phase 071

Phase 071 inherits month semantics as frozen. It may add week-start configuration through the same resolver/settings architecture but must not alter month labeling or anchor behavior.
