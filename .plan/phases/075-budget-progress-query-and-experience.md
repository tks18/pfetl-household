# Phase 075 - Budget Progress Query and Experience

**Target release:** `v0.5.0`
**Expected effort:** 5-6 focused hours
**Previous:** Phase 074
**Next:** Phase 076 - Budget Settings Experience
**Risk:** High
**Runtime behavior change:** Budget progress becomes queryable and visible on Android
**Schema/persistence change:** Read queries/indexes only; no progress table

## 1. Outcome

Build the budget consumption engine and the first production budget progress surface. The displayed number must be a read projection over canonical expense truth, never a mutable counter.

## 2. Progress contract

```kotlin
data class BudgetProgress(
    val budgetId: BudgetId,
    val period: HouseholdPeriod,
    val configuredAmountMinor: Long,
    val carryInMinor: Long,
    val effectiveBudgetMinor: Long,
    val actualSpendMinor: Long,
    val remainingMinor: Long,
    val utilizationBasisPoints: Int?,
    val state: BudgetProgressState,
)
```

State vocabulary may include:

```text
UNDER
AT_LIMIT
OVER
NO_SPEND
```

Do not derive semantic state from UI colors.

## 3. Actual-spend rules

Actual spend is the sum of eligible canonical expense contribution inside `period.startInclusive..period.endInclusive`.

Rules:
- positive EXPENSE entry increases spend;
- negative EXPENSE rebate/correction decreases spend;
- INCOME excluded;
- OPENING_BALANCE excluded;
- ordinary transfers excluded;
- transfer fee EXPENSE included according to its expense category;
- transfer-as-expense reporting policy is applied only if the previously defined policy explicitly says that destination behavior contributes to this reporting surface;
- card settlement transfer never counts as expense;
- card purchase expense counts exactly once according to the established recognition policy used for household reporting;
- installment occurrences are ordinary expenses and count on their materialized financial dates.

The phase must reuse existing card/transfer reporting policies. It may not reinterpret them.

## 4. Category scope

For `ExpenseCategory(categoryId)`, resolve the canonical category-ID set once per query using category hierarchy semantics. Do not repeatedly traverse Kotlin objects for every transaction row.

Historical transactions whose category is archived remain included.

## 5. Carry chain algorithm

To compute a target period with carry-over, resolve prior active budget periods in order. Avoid unbounded recursive UI queries.

For B1, provide a repository/query method that can compute a bounded range from the earliest needed carry period to target. Cache only within the use-case call, not persistently.

If the budget was created after the previous period or was inactive, carry starts at zero per Phase 072.

## 6. SQL/query design

Required query responsibilities:
- aggregate total eligible expense for `[start,end]`;
- aggregate eligible expense for category-ID set;
- batch query budget progress for all active budgets in one selected period where practical;
- query prior periods required for carry.

Add indexes justified by `EXPLAIN QUERY PLAN`, likely involving `financial_date`, `kind`, `category_id`, and lifecycle columns already present. Do not add indexes blindly.

Do not execute one transaction query per budget if a grouped query can safely return all category totals for the period.

## 7. Android experience

Create a Budget progress destination integrated with existing navigation.

Minimum screen:

```text
< Household February >

Overall Expense      42,500 / 50,000
Food                  8,250 / 12,000
Transport             5,400 /  6,000
...
```

Each card/row shows:
- budget name;
- effective amount;
- actual spend;
- remaining or overrun;
- accessible progress indicator;
- carry/override indicator when applicable.

Tap a budget -> details sheet/screen showing:
- base amount;
- override amount if present;
- carry-in;
- effective amount;
- actual;
- remaining;
- period bounds.

Do not build transaction drilldown yet unless an existing generic filtered ledger route can be reused without extra scope.

## 8. UI state/action contract

Use explicit ViewModel state:

```text
selectedPeriod
availablePrevious/Next
rows
isLoading
error
```

Actions:

```text
PreviousPeriod
NextPeriod
SelectBudget
Retry
```

Changing period cancels/stales prior async result using the project's existing coroutine/state pattern. A slow February query must not overwrite March after the user navigates.

## 9. Accessibility and visual behavior

- progress meaning must not rely on color alone;
- over-budget state has semantic text;
- 200% font does not clip money;
- amounts use canonical money formatting;
- dark/light goldens required;
- zero-spend and over-budget goldens required.

## Debug demo acceptance

Provide budgets with transactions in the current and previous periods in PFETL Demo. Verify empty, near-limit and exceeded progress, including the effect of a rebate.

## 10. Required tests

Financial/query:

```text
normal_expense_increases_actual
rebate_reduces_actual
income_excluded
opening_balance_excluded
ordinary_transfer_excluded
transfer_fee_expense_included
installment_occurrence_included_once
archived_category_history_still_counts
override_then_carry_order_is_correct
positive_only_carry_drops_prior_overspend
signed_carry_propagates_prior_overspend
batch_progress_matches_individual_reference_calculation
```

Android:
- previous/next period actions;
- stale-result suppression;
- empty budgets state;
- over-budget semantics;
- TalkBack labels;
- screenshot tests.

## 11. Performance proof

Seed at least several thousand transactions across 24 months and dozens of categories. Measure selected-period budget query. It must not scale as `budget_count × transaction_count` application-side work.

Record `EXPLAIN QUERY PLAN` output for the primary aggregates in the phase implementation notes/tests where appropriate.

## 12. Files in scope

Shared:
- `BudgetProgress` models/state;
- query port/repository implementation;
- SQLDelight aggregate queries;
- use case.

Android:
- route/screen/viewmodel/state/action/components for budget progress;
- goldens/tests.

Do not modify budget settings/create-edit UI yet.

## 13. Completion checklist

- [ ] Progress is entirely derived, never persisted.
- [ ] Rebate/transfer/card/installment semantics reuse existing policies.
- [ ] Carry and override math matches Phases 072/074.
- [ ] Query plan is inspected and avoids N×full-ledger scans.
- [ ] Android period navigation is stale-result safe.
- [ ] Accessibility/goldens pass.
- [ ] Large-history benchmark is recorded.

## 14. Commit

`feat(budgets): add budget progress query and experience`

## 15. Handoff to Phase 076

Phase 076 may add create/edit/archive/override settings UX on top of the frozen budget services. It must not recalculate progress in Compose.
