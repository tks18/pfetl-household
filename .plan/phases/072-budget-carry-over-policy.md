# Phase 072 - Budget Carry-Over Policy

**Target release:** `v0.5.0`  
**Expected effort:** 3-4 focused hours  
**Previous:** Phase 071  
**Next:** Phase 073 - Budget Definitions  
**Risk:** Medium  
**Runtime behavior change:** Defines pure budget rollover mathematics; no budget rows yet  
**Schema/persistence change:** None

## 1. Outcome

Define the financial policy for whether unused or overspent budget capacity affects the next household period. This phase is deliberately pure-domain so later persistence and UI cannot invent their own rollover math.

## 2. Policy vocabulary

Start deliberately small:

```kotlin
enum class BudgetCarryOverPolicy {
    NONE,
    POSITIVE_ONLY,
    SIGNED,
}
```

Semantics for prior period:

```text
remaining = effectiveBudget - actualSpend
```

Then:

```text
NONE          -> carry = 0
POSITIVE_ONLY -> carry = max(remaining, 0)
SIGNED        -> carry = remaining
```

The current period effective budget is:

```text
effectiveBudget = configuredBaseOrOverride + carryFromPrevious
```

All arithmetic uses integer minor units and checked `Long` operations from the money foundation.

## 3. Why policy precedes BudgetDefinition persistence

The current roadmap intentionally freezes budget behavior before storing definitions. Without this phase, a `carry_over` boolean in the table would bake in ambiguous semantics such as whether overspend carries negatively.

The policy enum is closed and explicit. Do not create an expression engine.

## 4. Scope and currency

Carry-over is valid only between periods for the same logical budget and same currency.

A future change to a budget's currency is not supported as an in-place mutation. Create a new budget identity instead.

## 5. Rebate behavior

This phase does not calculate actual spend, but it freezes the input contract: `actualSpend` is **net canonical expense consumption** for the period. Negative expense rebates reduce actual spend and can therefore increase remaining budget.

The carry policy never looks at raw transaction kinds itself.

## 6. Missing-period behavior

If there is no previous applicable budget period, carry is zero.

If a budget was paused/archived for one or more periods, do not “bridge” unlimited historical carry by default. Carry applies only from the immediately previous active period once persistence exists. Phase 073 must store enough lifecycle information to make this deterministic.

## 7. Pure contract

Conceptually:

```kotlin
data class BudgetCarryInput(
    val priorEffectiveBudgetMinor: Long,
    val priorActualSpendMinor: Long,
    val policy: BudgetCarryOverPolicy,
)

object BudgetCarryOverCalculator {
    fun carryMinor(input: BudgetCarryInput): Long
}
```

No repositories, clock or Android dependencies.

## 8. Required tests

```text
none_policy_always_returns_zero
positive_only_carries_unspent_amount
positive_only_drops_overspend
signed_carries_positive_remaining
signed_carries_negative_overspend
rebate_reducing_actual_can_create_positive_carry
zero_budget_and_zero_spend_is_zero
checked_overflow_fails_explicitly
```

Add table-driven tests with minor-unit values, not decimal floating-point amounts.

## 9. Non-goals

Do not:
- persist budgets yet;
- decide which categories feed a budget;
- implement yearly carry;
- add percentage or envelope-transfer logic;
- add predictive budgeting.

## 10. Completion checklist

- [ ] Carry-over vocabulary is typed.
- [ ] Signed and positive-only behavior is unambiguous.
- [ ] All math uses checked minor-unit arithmetic.
- [ ] Rebate effect is documented as part of actual-spend input.
- [ ] Missing prior period behavior is explicit.
- [ ] Common tests pass.

## 11. Commit

`feat(budgets): define carry-over policy`

## 12. Handoff to Phase 073

Phase 073 may persist budget definitions referencing this policy. It must not duplicate the carry formula in SQL, UI or repositories.
