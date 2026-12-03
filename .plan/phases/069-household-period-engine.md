# Phase 069 - Household Period Engine

**Target release:** `v0.5.0`  
**Expected effort:** 3-4 focused hours  
**Previous:** Phase 068 - Debit Card and Installment Certification  
**Next:** Phase 070 - Month-Start Semantics  
**Risk:** Medium  
**Runtime behavior change:** Introduces one canonical financial-period vocabulary and resolver; no UI yet  
**Schema/persistence change:** Minimal settings persistence only if the existing settings store needs typed defaults

## 1. Outcome

Create the single shared-domain authority for household financial periods. Every later budget, ledger, calendar, automation-preview and analytics consumer must obtain period boundaries from this engine rather than reconstructing them independently.

At phase end the application can answer, deterministically and without Android dependencies:

```text
Which household month contains 2026-03-04?
Which household week contains this date?
What are the inclusive start/end dates of that period?
What is the stable period identity used by budgets and query filters?
```

This phase establishes vocabulary and resolution mechanics only. Phase 070 supplies the full configurable month-start policy and Phase 071 supplies week-start behavior.

## 2. Why this phase follows Phase 068

Through Phase 068 the ledger semantics are complete for ordinary income, expense, transfer, cards, debit cards and installments. Period logic can therefore be built over stable `financialDate` truth rather than temporary UI dates.

The next milestone introduces budgets and automation. Those systems need a shared time partition before they persist any period-specific state. If budget code invents one definition of a month while automation preview invents another, the discrepancy becomes durable and expensive to repair.

## 3. Evidence anchors

The Money Manager screenshot corpus shows configurable month/week behavior in Settings and month/week-oriented transaction/statistics surfaces. Treat those screenshots as workflow evidence, not an implementation model.

The supplied `.mmbak` contains budget rows with `PERIOD_TYPE`, confirming that budget behavior depends on period semantics, but the source encoding is migration provenance only. Household must not copy the numeric codes into its domain.

## 4. Inherited state

Phase 068 guarantees:
- canonical transactions carry an authoritative `financialDate`;
- account/card/installment semantics are independent of presentation periods;
- shared code has injected time abstractions from the foundation phases;
- Android is authoritative writer, but shared domain/application logic remains platform-neutral.

No budget or automation table exists yet.

## 5. Target contracts

Create shared types under `shared/.../feature/periods/` or the closest repository-conforming seam:

```kotlin
enum class HouseholdPeriodKind {
    MONTH,
    WEEK,
}

@JvmInline
value class HouseholdPeriodId(val value: String)

data class HouseholdPeriod(
    val id: HouseholdPeriodId,
    val kind: HouseholdPeriodKind,
    val startInclusive: LocalDate,
    val endInclusive: LocalDate,
    val labelYear: Int,
    val labelOrdinal: Int,
)

interface HouseholdPeriodResolver {
    fun periodContaining(date: LocalDate, kind: HouseholdPeriodKind): HouseholdPeriod
    fun next(period: HouseholdPeriod): HouseholdPeriod
    fun previous(period: HouseholdPeriod): HouseholdPeriod
}
```

`HouseholdPeriodId` must be stable and derived from period semantics, not locale-formatted text. A suitable conceptual shape is `month:2026-02-15` or equivalent typed serialization. Do not make a UI label the identity.

## 6. Boundary semantics

All period boundaries are **date-based and inclusive**:

```text
startInclusive <= financialDate <= endInclusive
```

No `Instant`, timezone or wall-clock conversion is allowed inside the resolver. The authoritative input is the transaction's financial `LocalDate`.

The resolver must never use system locale to decide calendar arithmetic. Locale may format labels later.

## 7. Default policy for this phase

Use conservative defaults only so the contracts can be exercised before Phases 070-071 add configurability:

```text
MONTH: calendar month, day 1 start
WEEK: Monday start
```

Do not expose those defaults as immutable product policy. Tests must make it obvious that these are pre-configuration defaults.

## 8. Files and symbols in scope

### Create
- `shared/.../feature/periods/domain/HouseholdPeriod.kt`
- `shared/.../feature/periods/domain/HouseholdPeriodId.kt`
- `shared/.../feature/periods/domain/HouseholdPeriodKind.kt`
- `shared/.../feature/periods/domain/HouseholdPeriodResolver.kt`
- `shared/.../feature/periods/domain/DefaultHouseholdPeriodResolver.kt`
- focused common tests

### Modify
- composition root only enough to construct the resolver if the current architecture requires it;
- settings contracts only if a typed placeholder/default is necessary for Phases 070-071 without speculative fields.

### Explicitly do not modify
- transaction persistence;
- account/card/installment tables;
- budget tables;
- automation tables;
- Android screens;
- calendar/ledger query code planned for later phases.

## 9. Implementation sequence

1. Add `HouseholdPeriodKind`, `HouseholdPeriodId` and `HouseholdPeriod`.
2. Add pure resolver interface and default implementation.
3. Define one canonical ID serializer/parser and round-trip tests.
4. Implement `periodContaining`, `next` and `previous` for default month/week policies.
5. Add invariants preventing inverted or overlapping adjacent periods.
6. Wire only the composition seam needed for later phases.
7. Do not create budget/automation state early.

## 10. Required tests

Named tests should cover at minimum:

```text
month_default_contains_first_and_last_day
week_default_monday_through_sunday
period_id_round_trips_stably
next_period_starts_day_after_previous_end
previous_period_ends_day_before_current_start
leap_day_resolves_without_special_ui_logic
resolver_uses_local_date_not_instant
adjacent_periods_do_not_overlap_or_gap
```

Property-style loop tests should iterate several years, including leap years, and assert adjacency for month and week periods.

## 11. Failure behavior

Invalid persisted period IDs fail explicitly during parsing. Do not silently reinterpret malformed IDs as current month/week.

If a future policy configuration is invalid, its owning phase must reject configuration before construction. The resolver itself should not guess a fallback after a validated policy has failed.

## 12. Non-goals

Do not:
- implement custom month-start day yet;
- implement custom week-start day yet;
- add budget carry-over;
- add fiscal-year semantics;
- add time-of-day periods;
- add Android settings UI.

## 13. Completion checklist

- [ ] Shared period vocabulary exists and is UI/platform independent.
- [ ] Period IDs are stable serialization, not labels.
- [ ] Date containment is inclusive and deterministic.
- [ ] Next/previous periods are contiguous.
- [ ] Default month/week behavior is tested across leap years.
- [ ] No budget/automation persistence was pulled forward.
- [ ] Common tests pass.

## 14. Commit

`feat(periods): add canonical household period engine`

## 15. Handoff to Phase 070

Phase 070 may assume one canonical period API exists and may replace only the **month boundary policy** with configurable household month-start semantics. It must not create a second resolver or alter week behavior.
