# Phase 025 — Expense Category Tree

**Target release:** `v0.2.0`  
**Expected effort:** 2–3 focused hours  
**Previous:** Phase 024 — Income Category Tree  
**Next:** Phase 026 — Tags and Transaction Tagging Foundation  
**Risk:** Low–Medium  
**Runtime behavior change:** Enables EXPENSE category configuration through the existing category aggregate  
**Schema/persistence change:** No new table; may add query/index adjustments only

## 1. Outcome

Extend the canonical Category subsystem to fully support `CategoryKind.EXPENSE`, proving that income and expense classification share one identity/lifecycle/hierarchy architecture while remaining impossible to cross-select accidentally.

No `ExpenseCategory`, `expense_category`, or second repository may be introduced.

## 2. Inherited state

Phase 024 guarantees:

- stable `CategoryId`;
- `CategoryKind` storage;
- root + child B1 hierarchy;
- archive vs selector visibility separation;
- history-safe identity;
- one SQLDelight category table/repository;
- deterministic root/child queries.

Phase 025 extends that architecture only.

## 3. Source evidence

Latest backup contains:

```text
160 TYPE=1 category rows
804 resolved DO_TYPE=1 transaction/category references
```

Every resolved observed DO_TYPE=1 category reference joins to TYPE=1.

That supports a strict rule:

> User-created EXPENSE transactions must reference an EXPENSE category, never an income category with a display convention.

The same source also contains deleted/hidden category state and unresolved historical refs, so EXPENSE gets exactly the same archive/history behavior as INCOME.

## 4. Target contract

No new entity types.

The existing use cases become kind-generic where semantics truly match:

```kotlin
CreateCategory(kind = CategoryKind.EXPENSE, ...)
ListCategoryRoots(kind = CategoryKind.EXPENSE)
ListCategoryChildren(parentId)
RenameCategory(id, name)
MoveCategory(id, parentId)
ArchiveCategory(id)
```

If the Phase-024 implementation exposed an income-named creation wrapper for safety, keep it as a thin convenience facade or replace it with a typed kind parameter only if the repository remains easy to read.

Do not create generic `Any`-based metadata or a plugin architecture.

## 5. EXPENSE hierarchy rules

EXPENSE follows the same B1 hierarchy:

```text
Expense root
  └─ Expense child
```

Forbidden:

```text
Expense child -> Income root
Income child  -> Expense root
Expense child -> Expense child -> another child
```

Kind is immutable after a category has been persisted. Changing INCOME to EXPENSE would reinterpret history and is therefore not an ordinary edit.

## 6. Query behavior

Required query/application behavior:

```text
listRoots(INCOME)  -> income only
listRoots(EXPENSE) -> expense only
listChildren(root) -> same-kind children only by invariant
get(id)            -> any kind, including archived historical row
```

Default selector reads exclude:

- archived categories;
- `visibleInSelectors=false` categories.

Direct history reads do not.

## 7. Persistence and migration

Prefer **no schema migration** if Phase 024 already persisted the closed `CategoryKind` vocabulary.

If Phase 024 deliberately restricted a DB CHECK to INCOME only, Phase 025 must widen it through a normal SQLDelight migration and prove fresh/migrated schema equivalence. Do not silently drop constraints.

Indexes from Phase 024 should already satisfy kind-filtered tree queries. Inspect query plans before adding redundant indexes.

## 8. Files and symbols in scope

### Modify

- Category application creation policy;
- category tests/fixtures;
- repository queries only if kind filtering is incomplete;
- migration only if necessary because of actual Phase-024 schema.

### Create only if it improves test clarity

- dedicated expense-category policy test fixture.

### Do not modify

- TransactionRecord;
- transaction repository;
- Account balance engine;
- Android category picker;
- budget semantics;
- tags.

## 9. Implementation sequence

1. Re-read Phase-024 handoff and current schema.
2. Add failing EXPENSE root/child tests.
3. Enable EXPENSE creation using the existing policy/repository.
4. Add cross-kind parent rejection tests from both directions.
5. Prove kind immutability.
6. Inspect SQL query plans for root/child EXPENSE reads.
7. Verify no second table/repository/package was created.
8. Run complete category test suite.

## 10. Required tests

```text
expense_root_creation_succeeds
expense_child_creation_succeeds
expense_child_under_income_parent_rejected
income_child_under_expense_parent_rejected
category_kind_change_rejected
income_query_never_returns_expense
expense_query_never_returns_income
archived_expense_still_gettable_by_id
hidden_expense_omitted_from_selector_query
same_visible_name_allowed_across_income_and_expense
```

If same-parent name uniqueness is implemented, test normalization explicitly for both kinds.

## 11. Manual proof

Create synthetic roots:

```text
Income -> Salary
Expense -> Food -> Dining
```

Then verify:

- income selector query cannot see Food;
- expense selector query cannot see Salary;
- cross-kind re-parent fails;
- archive Dining removes it from default selection but `get(DiningId)` still resolves.

## 12. Compatibility

No existing Phase-024 CategoryId changes.

No transaction rows exist yet besides OPENING_BALANCE, which does not require a category. Therefore this phase can finish without touching transaction persistence.

## 13. Non-goals

- picker UX;
- category colors/icons;
- category import;
- spending analytics;
- category budgets;
- tag behavior.

## 14. Completion checklist

- [ ] EXPENSE is supported through the same Category model.
- [ ] No duplicate category architecture exists.
- [ ] Kind immutability is enforced.
- [ ] Cross-kind hierarchy is impossible.
- [ ] Selector/history lifecycle behavior matches INCOME.
- [ ] Query plans remain bounded and indexed.
- [ ] All category tests are green.

## 15. Handoff to Phase 026

Income/expense classification is now stable. Phase 026 may add orthogonal Tags, but a Tag must never acquire CategoryKind or become a substitute classification tree.
