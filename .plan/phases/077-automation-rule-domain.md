# Phase 077 - Automation Rule Domain

**Target release:** `v0.5.0`  
**Expected effort:** 5-6 focused hours  
**Previous:** Phase 076  
**Next:** Phase 078 - Automation Occurrence Identity and Retry Safety  
**Risk:** High  
**Runtime behavior change:** Introduces persistent recurring transaction intent and pure schedule generation  
**Schema/persistence change:** Adds automation rule table; no occurrence/materialized transactions yet

## 1. Outcome

Define a first-class automation rule that represents recurring **intent**, not a future transaction and not Android WorkManager state.

At phase end the shared layer can persist a rule and deterministically answer which due dates it intends over a bounded date range.

## 2. Source evidence and correction

The screenshot corpus shows repeat-transaction capability in Money Manager workflows/settings, which establishes parity intent.

The currently supplied `.mmbak` does **not** contain the previously assumed `REPEAT`, `REPEAT_INOUTCOME`, or `REPEAT_INOUTCOME_RELATION` tables. Therefore this phase must not claim any source-table schema as authoritative automation evidence. Household's recurrence architecture is designed from product requirements and existing canonical transaction services.

## 3. Rule identity and lifecycle

```kotlin
@JvmInline
value class AutomationRuleId(val value: Uuid)

enum class AutomationRuleLifecycle { ACTIVE, PAUSED, ARCHIVED }

enum class AutomationApprovalMode { AUTOMATIC, REQUIRE_CONFIRMATION }
```

Archiving is non-destructive. Pausing stops generation/materialization of new due occurrences after the effective pause instant/date but preserves history.

## 4. Transaction intent

Use a sealed intent that references canonical typed IDs and mirrors existing create commands without carrying generated transaction IDs:

```kotlin
sealed interface AutomationIntent {
    data class Income(...): AutomationIntent
    data class Expense(...): AutomationIntent
    data class Transfer(...): AutomationIntent
}
```

Intent stores values required to call the existing services later:
- account(s);
- category where applicable;
- amount / cross-currency transfer facts only if deterministic and supported;
- tags/description fields that are valid canonical input;
- no `TransactionId`;
- no `TransferPairId`;
- no persisted account delta.

Do not serialize arbitrary editor UI state.

## 5. Schedule contract

Start with bounded, useful recurrence vocabulary rather than RRULE-generalization:

```kotlin
sealed interface RecurrenceSchedule {
    data class Daily(val intervalDays: Int = 1)
    data class Weekly(val intervalWeeks: Int = 1, val dayOfWeek: DayOfWeek)
    data class Monthly(val intervalMonths: Int = 1, val desiredDayOfMonth: Int)
    data class Yearly(val intervalYears: Int = 1, val month: Month, val desiredDayOfMonth: Int)
}
```

Rule also contains:

```text
startDate
optional endDate
optional maxOccurrences
approvalMode
```

Do not add cron strings or arbitrary RRULE text.

## 6. Month/year anchor algorithm

Use the same “preserve desired anchor, clamp each occurrence independently” rule established for month-start/installments:

```text
monthly day 31:
Jan 31, Feb 28/29, Mar 31, Apr 30, May 31
```

The desired day remains 31.

Yearly Feb 29 behavior must be explicit. For B1, clamp to Feb 28 in non-leap years while retaining desired Feb 29 for future leap years.

## 7. Pure schedule generator

```kotlin
interface RecurrenceCalculator {
    fun occurrencesBetween(
        rule: AutomationRule,
        fromInclusive: LocalDate,
        toInclusive: LocalDate,
    ): List<ScheduledOccurrence>
}
```

The calculator is pure and platform-neutral. It does not query DB, clock, WorkManager or repositories.

Returned `ScheduledOccurrence` at this phase contains rule ID + due date + ordinal, not persistence identity yet.

## 8. SQLDelight rule schema

Conceptual columns:

```text
rule_id PK
lifecycle
approval_mode
intent_kind
intent payload columns or normalized child tables
schedule_kind
interval
weekday/month/day anchors
start_date
end_date nullable
max_occurrences nullable
created_at
updated_at
```

Prefer explicit typed columns over opaque JSON if the data is stable and queryable. If an existing serialization architecture strongly favors a versioned payload, document why and add migration/version tests. Do not use `Any` blobs.

## 9. Validation

Reject:
- interval <= 0;
- day of month outside 1..31;
- end before start;
- max occurrences <= 0;
- invalid account/category references;
- transfer source == destination;
- transfer intent that lacks deterministic amount/rate facts required by existing TransferService;
- archived entities that cannot be selected for new transactions.

## 10. Files in scope

Shared create:
- automation domain IDs/lifecycle/approval mode;
- sealed intent models;
- recurrence models/calculator;
- repository port;
- SQLDelight rule table/queries;
- create/update/archive/pause use cases only as needed for rule persistence;
- tests.

Do not modify Android worker code, occurrence tables or transaction services.

## 11. Required tests

Schedule matrix:

```text
daily_interval_1
daily_interval_3
weekly_anchor_crosses_year
monthly_31_clamps_and_recovers
monthly_29_handles_leap_and_non_leap
monthly_interval_2_preserves_anchor
yearly_feb29_clamps_non_leap_and_recovers
end_date_is_inclusive
max_occurrences_caps_generation
paused_archived_rule_not_treated_as_active_by_repository
invalid_transfer_intent_rejected
```

Persistence round-trip tests for every intent/schedule kind.

## 12. Non-goals

No occurrence persistence, materialization, WorkManager, notification, skip/approve state, or future preview UI yet.

## 13. Completion checklist

- [ ] Rule represents intent, not future ledger truth.
- [ ] Recurrence calculator is pure/shared.
- [ ] Month/year anchor behavior is deterministic.
- [ ] Rule persistence is typed/versionable.
- [ ] No generated transaction IDs are stored in intent.
- [ ] No Android scheduling code exists yet.

## 14. Commit

`feat(automation): add recurring rule domain and schedule engine`

## 15. Handoff to Phase 078

Phase 078 may persist one identity per logical due occurrence and define retry/idempotence state. It must consume the Phase-077 calculator rather than recompute recurrence dates.
