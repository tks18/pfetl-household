# Phase 074 - Budget Period Overrides

**Target release:** `v0.5.0`  
**Expected effort:** 3-4 focused hours  
**Previous:** Phase 073  
**Next:** Phase 075 - Budget Progress Query and Experience  
**Risk:** Medium  
**Runtime behavior change:** A budget may use a different configured amount for one exact household period  
**Schema/persistence change:** Adds override table keyed by budget + period identity

## 1. Outcome

Allow one household period to override a budget's base amount without mutating the definition or rewriting other periods.

Example:

```text
Food base monthly budget = 12,000
December household month override = 18,000
January returns to 12,000
```

## 2. Canonical contract

```kotlin
data class BudgetPeriodOverride(
    val budgetId: BudgetId,
    val periodId: HouseholdPeriodId,
    val amountMinor: Long,
    val createdAt: Instant,
    val updatedAt: Instant,
)
```

Primary identity is `(budgetId, periodId)`. Do not generate a meaningless separate UUID unless repository conventions strongly require one.

## 3. Effective configured amount

Before carry-over:

```text
configuredAmount(period)
    = override.amount if override exists
    else definition.baseAmount
```

Carry-over from Phase 072 is applied after choosing base/override:

```text
effectiveBudget = configuredAmount + carryFromPrevious
```

This ordering must be unit-tested and used by Phase 075.

## 4. Validation

An override is valid only if:
- referenced budget exists and is active for that period;
- `periodId.kind == budget.periodKind`;
- amount > 0;
- period ID parses/resolves under the period engine;
- currency is inherited from budget and therefore cannot diverge.

Deleting an override means “return to base amount”; it does not delete historical transactions or budget definition.

## 5. SQLDelight schema

```sql
budget_period_override(
    budget_id TEXT NOT NULL,
    period_id TEXT NOT NULL,
    amount_minor INTEGER NOT NULL CHECK(amount_minor > 0),
    created_at_epoch_ms INTEGER NOT NULL,
    updated_at_epoch_ms INTEGER NOT NULL,
    PRIMARY KEY (budget_id, period_id),
    FOREIGN KEY (budget_id) REFERENCES budget_definition(budget_id) ON DELETE RESTRICT
)
```

Queries:
- select override for budget+period;
- batch select overrides for a period across active budgets;
- upsert override;
- delete override;
- select override history count for validation if needed.

## 6. Application API

Prefer explicit use cases:

```text
SetBudgetPeriodOverride
RemoveBudgetPeriodOverride
ResolveConfiguredBudgetAmount
```

`ResolveConfiguredBudgetAmount` is pure/read-side and returns the selected configured amount before carry.

## 7. Required tests

```text
override_replaces_base_only_for_target_period
next_period_returns_to_base
override_kind_mismatch_rejected
zero_override_rejected
remove_override_restores_base
configured_amount_selected_before_carry
archive_budget_does_not_delete_override_history
period_id_round_trip_uses_phase_069_contract
```

## 8. Manual proof

Seed one monthly budget with base 10,000 and one period override 15,000. Query previous/current/next household periods and prove only target period resolves to 15,000.

## 9. Non-goals

No UI yet. Do not add:
- percentage overrides;
- notes per override;
- recurring override schedules;
- copy-last-month automation.

## 10. Completion checklist

- [ ] One override per budget+period is enforced.
- [ ] Override selection order relative to carry is frozen.
- [ ] Override removal restores base deterministically.
- [ ] Period-kind mismatch cannot persist.
- [ ] Migration/repository tests pass.

## 11. Commit

`feat(budgets): add period-specific budget overrides`

## 12. Handoff to Phase 075

Phase 075 may now compute progress from definition + override + carry + canonical transactions. It must not persist derived progress rows.
