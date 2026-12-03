# Phase 073 - Budget Definitions

**Target release:** `v0.5.0`  
**Expected effort:** 4-5 focused hours  
**Previous:** Phase 072  
**Next:** Phase 074 - Budget Period Overrides  
**Risk:** Medium-High  
**Runtime behavior change:** Budgets become persistent domain objects  
**Schema/persistence change:** Adds canonical budget definition table and SQLDelight repository

## 1. Outcome

Introduce persistent budget definitions that target an expense scope and provide a base amount for household periods. This phase stores planning intent only. It does not store actual spend, remaining amount or progress percentages.

## 2. Source evidence

The supplied Money Manager backup contains:

```text
BUDGET: 2 rows
columns include uid, targetUid, DO_TYPE, PERIOD_TYPE, IS_TOTAL,
TRANSFER_TYPE, ORDER_SEQ, IS_DEL

BUDGET_AMOUNT: 2 rows
columns include budgetUid, AMOUNT, BUDGET_PERIOD, IS_DEL
```

This proves that the source separates budget identity/scope from amount rows. Those exact columns and numeric encodings are migration provenance only. Household uses its own typed model.

## 3. Canonical domain

Introduce:

```kotlin
@JvmInline
value class BudgetId(val value: Uuid)

sealed interface BudgetScope {
    data object TotalExpense : BudgetScope
    data class ExpenseCategory(val categoryId: CategoryId) : BudgetScope
}

data class BudgetDefinition(
    val id: BudgetId,
    val name: String,
    val scope: BudgetScope,
    val periodKind: HouseholdPeriodKind,
    val currency: CurrencyCode,
    val baseAmountMinor: Long,
    val carryOverPolicy: BudgetCarryOverPolicy,
    val lifecycle: BudgetLifecycle,
    val sortOrder: Int,
    val createdAt: Instant,
    val updatedAt: Instant,
)
```

For B1, permit `MONTH` and `WEEK` only if the product roadmap needs both. If the current UX will expose monthly only, keep persistence capable of both but expose monthly first. Do not add arbitrary rolling periods.

## 4. Scope semantics

`TotalExpense` consumes all eligible expense spend in the period.

`ExpenseCategory(categoryId)` consumes that category and, if category hierarchy semantics require it, its descendants according to one explicit rule. Freeze the rule here: for B1 a budget targeting a parent category includes that parent **and its active/historical descendant identities** so category hierarchy edits do not silently erase historical spend.

Do not persist category names as identity.

## 5. Validation

Creation/update must reject:
- zero or negative budget amount;
- non-expense category target;
- unsupported period kind;
- missing currency;
- duplicate active budget for the same exact scope + period kind + currency unless explicitly allowed by product requirements;
- changing currency or scope in-place once historical overrides exist, unless a dedicated migration rule is implemented.

Prefer archive + new BudgetId for semantic identity changes.

## 6. SQLDelight schema

Conceptual table:

```sql
budget_definition(
    budget_id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    scope_kind TEXT NOT NULL,
    category_id TEXT NULL,
    period_kind TEXT NOT NULL,
    currency_code TEXT NOT NULL,
    base_amount_minor INTEGER NOT NULL,
    carry_over_policy TEXT NOT NULL,
    lifecycle TEXT NOT NULL,
    sort_order INTEGER NOT NULL,
    created_at_epoch_ms INTEGER NOT NULL,
    updated_at_epoch_ms INTEGER NOT NULL
)
```

Add CHECK constraints where SQLDelight/SQLite support them cleanly:
- `base_amount_minor > 0`;
- category_id nullability consistent with scope kind.

Foreign-key category with `ON DELETE RESTRICT` if categories are physically deletable; archival remains the normal lifecycle.

## 7. Repository/application API

Use explicit budget operations, not generic CRUD:

```kotlin
interface BudgetRepository {
    suspend fun get(id: BudgetId): BudgetDefinition?
    fun observeActive(): Flow<List<BudgetDefinition>>
    suspend fun insert(definition: BudgetDefinition)
    suspend fun updateEditableFields(...)
    suspend fun archive(id: BudgetId)
}

class CreateBudget(...)
class UpdateBudget(...)
class ArchiveBudget(...)
```

Application services resolve category/currency references before persistence.

## 8. Files in scope

### Shared create
- budget domain models/IDs/lifecycle/scope;
- application ports/use cases;
- SQLDelight schema + queries;
- repository adapter/mappers;
- tests.

### Shared modify
- composition root;
- category repository only if a descendant-ID query is required for validation later.

### Do not modify
- transaction persistence;
- budget progress UI;
- automation;
- Money Manager migration yet.

## 9. SQL queries required

At minimum:

```text
selectBudgetById
selectActiveBudgetsOrdered
insertBudget
updateBudgetEditableFields
archiveBudget
existsActiveBudgetForScope
```

No query stores `actual_spend_minor`.

## 10. Required tests

```text
create_total_expense_budget_round_trip
create_expense_category_budget_round_trip
income_category_target_rejected
zero_amount_rejected
negative_amount_rejected
duplicate_active_scope_rejected
archive_retains_historical_identity
archived_category_reference_remains_readable
currency_change_after_history_rejected_or_requires_new_identity
sql_constraints_match_domain_validation
```

Add migration test from prior schema version to new version.

## 11. Manual database proof

After inserting one total and one category budget in a test build:
- inspect `budget_definition` rows;
- verify no actual/progress columns exist;
- archive one budget and verify row remains;
- run FK/integrity checks.

## 12. Non-goals

Do not add:
- overrides;
- actual spend queries;
- charts;
- predictive budgets;
- envelope transfers;
- automatic budget creation.

## 13. Completion checklist

- [ ] Canonical budget identity/scope/amount/carry policy are persisted.
- [ ] Source numeric budget codes are not copied into domain enums.
- [ ] Planning state contains no cached actual spend.
- [ ] Category/currency references are validated.
- [ ] Archive preserves history.
- [ ] SQLDelight migration and repository tests pass.

## 14. Commit

`feat(budgets): persist canonical budget definitions`

## 15. Handoff to Phase 074

Phase 074 may attach period-specific amount overrides to `BudgetId + HouseholdPeriodId`. Base definitions and identity semantics are frozen.
