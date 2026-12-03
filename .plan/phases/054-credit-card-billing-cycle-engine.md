# Phase 054 - Credit Card Billing-Cycle Engine

**Target release:** `v0.4.0`  
**Expected effort:** 3-4 focused hours  
**Previous:** Phase 053 - Credit Card Profile Model  
**Next:** Phase 055 - Card Expense Recognition Policies  
**Risk:** High  
**Runtime behavior change:** Card transaction dates map deterministically to statement cycles and due dates  
**Schema/persistence change:** None

## 1. Outcome

Create one pure `CardBillingCycleEngine` that owns every calendar rule used by credit-card statements. Given a `CreditCardProfile` and a financial `LocalDate`, the engine must deterministically produce the statement containing that date, its previous/current close boundaries and its payment due date.

No other layer may reimplement billing-day arithmetic.

## 2. Inherited authority

Phase 045 established that `financialDate: LocalDate` is accounting truth and does not move when device timezone changes.

Phase 053 supplies validated anchors 1..31.

This phase uses those facts only. It must not query transactions or balances.

## 3. Canonical statement key/read model

```kotlin
data class CardStatementKey(
    val profileId: CreditCardProfileId,
    val closingDate: LocalDate,
)

data class CardBillingCycle(
    val key: CardStatementKey,
    val previousClosingDate: LocalDate,
    val closingDate: LocalDate,
    val dueDate: LocalDate,
) {
    val startExclusive: LocalDate get() = previousClosingDate
    val endInclusive: LocalDate get() = closingDate
}
```

Statement identity is deterministic from profile + closing date. Do not allocate random statement IDs for a derived calendar fact.

## 4. Day-anchor normalization

For `(year, month, desiredDay)`:

```text
resolvedDay = min(desiredDay, lastValidDayOfMonth)
```

Examples:

```text
anchor 31, Jan -> Jan 31
anchor 31, Feb 2027 -> Feb 28
anchor 31, Feb 2028 -> Feb 29
anchor 31, Mar -> Mar 31
anchor 30, Feb -> Feb 28/29
```

Retain the desired anchor. Never mutate `31` into `28` after February, otherwise March would drift.

## 5. Statement window convention

Canonical membership is:

```text
(previousClosingDate, closingDate]
```

Therefore:

```text
transaction on previous close     -> previous statement
transaction day after previous    -> current statement
transaction on current close      -> current statement
transaction day after current     -> next statement
```

This convention is global. UI, queries and tests must use the same boundaries.

## 6. Find statement for a financial date

For a transaction date `d`:

1. resolve this calendar month's closing date from the configured closing anchor;
2. if `d <= thisMonthClose`, that close owns the transaction;
3. otherwise resolve next month's close;
4. resolve the previous close from the month immediately before the owning close;
5. return `(previousClose, owningClose]`.

Do not derive membership from transaction timestamp/UTC instant.

## 7. Due-date algorithm

Due day is another desired day-of-month anchor.

For a statement closing on `close`:

1. resolve the due anchor in the **same calendar month** as `close`;
2. if the candidate date is strictly after `close`, use it;
3. otherwise resolve the anchor in the following calendar month;
4. short-month normalization applies independently;
5. resulting due date must be `> close`.

Examples:

```text
close Feb 02 / due anchor 19 -> Feb 19
close Jan 21 / due anchor 10 -> Feb 10
close Jan 31 / due anchor 31 -> Feb 28/29
close Dec 21 / due anchor 10 -> Jan 10 next year
```

This matches the shape present in the real source cards without hard-coding bank-specific grace periods.

## 8. No business-day adjustment

If a due date falls on a weekend/holiday, keep the calendar date. Do not invent banking holiday logic in B1.

A future explicit policy may add a business-day adjustment if real evidence requires it.

## 9. Pure engine API

Conceptual API:

```kotlin
interface CardBillingCycleEngine {
    fun cycleContaining(profile: CreditCardProfile, date: LocalDate): CardBillingCycle
    fun cycleClosingOn(profile: CreditCardProfile, closingDate: LocalDate): CardBillingCycle
    fun previousCycle(profile: CreditCardProfile, key: CardStatementKey): CardBillingCycle
    fun nextCycle(profile: CreditCardProfile, key: CardStatementKey): CardBillingCycle
}
```

`cycleClosingOn` must validate that the supplied closing date is a valid resolved close for that profile rather than accepting arbitrary dates.

## 10. Files/symbols in scope

### Create

- statement key/value types;
- pure billing-cycle engine;
- exhaustive common-domain tests.

### Modify

- profile/domain exports only as required.

### Explicitly do not modify

- SQL schema;
- transaction repository;
- account balance engine;
- settlement tables;
- Compose UI;
- WorkManager.

## 11. Property/invariant tests

For any valid profile/date:

```text
previousClose < closingDate < dueDate
cycle start is exclusive
cycle end is inclusive
cycleContaining(date) contains date
next.previousClose == current.closingDate
previous.closingDate == current.previousClose
```

No generated cycle may overlap or leave a calendar-date gap.

## 12. Required boundary matrix

Test closing anchors:

```text
1, 2, 15, 21, 28, 29, 30, 31
```

across:

```text
28-day February
29-day February
30-day month
31-day month
December -> January
```

Test due anchors both lower and higher than closing anchor.

Named tests include:

```text
closing_31_recovers_after_february_without_drift
purchase_on_close_belongs_to_closing_statement
purchase_day_after_close_belongs_to_next_statement
close_21_due_10_moves_due_to_next_month
close_2_due_19_keeps_due_in_same_month
leap_day_normalization_is_deterministic
financial_date_membership_is_timezone_independent
```

## 13. Manual proof fixture

Use two source-shaped examples:

```text
Card A close 21 / due 10
Card B close 2  / due 19
```

Print/inspect cycles spanning Jan-Apr in both leap and non-leap scenarios. Confirm no drift and due date always follows close.

## 14. Non-goals

No balances, purchase queries, statement persistence, minimum payment, interest, late fees, holidays, payment execution or analytics.

## 15. Completion checklist

- [ ] One engine owns all billing-cycle arithmetic.
- [ ] `(previousClose, close]` is executable and tested.
- [ ] Day 29/30/31 short-month behavior is deterministic and non-drifting.
- [ ] Due date is always strictly after statement close.
- [ ] Year rollover is tested.
- [ ] Financial date, not timezone-converted instant, decides membership.
- [ ] No persistence/UI logic was introduced.

## 16. Handoff to Phase 055

Phase 055 may assume every transaction financial date can be mapped to a stable `CardStatementKey`. It must define analytics recognition policy without changing ledger deltas or statement membership.
