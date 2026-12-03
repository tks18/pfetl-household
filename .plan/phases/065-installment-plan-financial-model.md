# Phase 065 - Installment Plan Financial Model

**Target release:** `v0.4.0`  
**Expected effort:** 2-3 focused hours  
**Previous:** Phase 064 - Debit Card Entry and Usage Experience  
**Next:** Phase 066 - Installment Schedule Materialization and Editing  
**Risk:** High: exact allocation and future financial intent  
**Schema/persistence change:** Yes - installment plan and occurrence schedule

## Outcome

Define an installment as **future financial intent that schedules ordinary EXPENSE occurrences**, not as a new TransactionKind. Persist the plan and exact schedule without posting future expenses prematurely.

## Source evidence

The uploaded Money Manager schema contains installment-related columns including `CARDDIVIDMONTH`, `cardDivideUid` and `CARD_DIVIDE_MONTH_STR`. In the latest supplied household backup, all 1,355 rows have no active installment linkage: `CARDDIVIDMONTH` is effectively `0`, `cardDivideUid` is empty and `CARD_DIVIDE_MONTH_STR` is empty/null.

Therefore these columns prove feature vocabulary only. They do **not** provide live installment instances from which PFETL should infer hidden source rules.

## Domain contracts

```kotlin
@JvmInline value class InstallmentPlanId(val value: String)
@JvmInline value class InstallmentOccurrenceId(val value: String)

data class InstallmentPlan(
    val id: InstallmentPlanId,
    val totalAmount: MoneyAmount,
    val occurrenceCount: Int,
    val firstDate: LocalDate,
    val desiredDayOfMonth: Int,
    val accountSelectionSnapshot: InstallmentAccountTarget,
    val categoryId: CategoryId,
    val description: String?,
    val payee: String?,
    val lifecycle: InstallmentPlanLifecycle,
)
```

Initial lifecycle:

```text
ACTIVE
COMPLETED
CANCELLED
```

Each planned occurrence persists stable identity, ordinal, scheduled date and exact allocated minor units.

## Exact allocation

For positive total minor units `T` and count `N`:

```text
base      = T / N
remainder = T % N
```

For ordinal `i` starting at 0:

```text
amount(i) = base + 1   when i < remainder
            base       otherwise
```

Example:

```text
10,000 / 3
=> 3,334 + 3,333 + 3,333
=> exactly 10,000
```

No floating-point division and no final "whatever is left" calculation based on previously rounded decimals.

## Date schedule

V1 cadence is monthly. Retain the original desired day anchor:

```text
Jan 31 -> Feb 28/29 -> Mar 31 -> Apr 30 -> May 31
```

February clamping must not mutate the desired anchor to 28.

Persist each scheduled date so historical intent is inspectable even if helper algorithms evolve later.

## Account target snapshot

The plan must capture sufficient typed intent to route each future occurrence deterministically:

```text
DirectAccount(AccountId)
DebitCardInstrument(AccountId)
CreditCardAccount(AccountId)
```

Do not snapshot mutable Account names. Resolve eligibility again before materialization, but never silently redirect to another Account when a referenced target becomes invalid.

## Persistence

Use two concepts:

```text
installment_plan
installment_occurrence
```

Occurrence uniqueness:

```text
UNIQUE(plan_id, ordinal)
```

Occurrence state begins as `SCHEDULED`. Phase 066 extends materialization state/linkage.

Plan creation must atomically persist header + all schedule rows. If one row fails, no partial plan survives.

## Non-goals

- no future TransactionRecord rows;
- no card-statement rows for future occurrences;
- no arbitrary recurrence grammar;
- no interest/EMI financing engine;
- no lender amortization schedule;
- no reallocation based on later currency rates.

## Tests

Required property-style tests:

- allocated sum equals total for many `(T,N)` combinations;
- every amount is integer minor units;
- difference between any two allocations <= 1 minor unit;
- stable dates for day 28/29/30/31 across leap/non-leap years;
- stable occurrence IDs/ordinals across reload;
- plan create rolls back atomically on occurrence insert failure;
- invalid count (`<=0`) and amount (`<=0`) rejected.


## Completion checklist

- [ ] Installment is a plan, not TransactionKind.
- [ ] Future schedule persists without future ledger transactions.
- [ ] Allocation sums exactly to plan total.
- [ ] Month-end anchor recovers after short months.
- [ ] Stable occurrence identity and unique ordinals are enforced.
- [ ] Account target is typed and cannot silently redirect.
- [ ] Plan + schedule creation is atomic.

## Handoff to the next phase

Phase 066 inherits exact persisted future intent and owns turning due occurrences into canonical transactions plus safe editing of the remaining future schedule.
