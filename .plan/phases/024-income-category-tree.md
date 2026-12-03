# Phase 024 — Income Category Tree

**Target release:** `v0.2.0`  
**Expected effort:** 3–4 focused hours  
**Previous:** Phase 023 — Account Balance Engine  
**Next:** Phase 025 — Expense Category Tree  
**Risk:** Medium  
**Runtime behavior change:** Adds canonical income classification persistence; no transaction-entry UI yet  
**Schema/persistence change:** Yes — adds `category` persistence and hierarchy indexes

## 1. Outcome

Create the canonical Category aggregate and prove the INCOME branch end to end: stable identity, bounded hierarchy, ordering, lifecycle, selector visibility, persistence, history-safe mutation, and kind-specific reads.

This phase does **not** create an `IncomeCategory` table. It creates the shared Category concept that Phase 025 extends with EXPENSE.

At phase end the repository can answer, deterministically:

```text
Which active income roots exist?
Which active children belong to root X?
How is an archived historical category rendered?
Can a referenced category be hard-deleted?  -> no
Can hierarchy edits rewrite transaction history? -> no
```

## 2. Why this phase follows Phase 023

Phase 023 freezes the financial foundation:

```text
MoneyAmount
ExactExchangeRateFact
AccountGroup
Account
AccountClassification
AccountBehavior
Account policy state
OPENING_BALANCE
raw balance algebra
```

No general income/expense classification exists yet. Category identity must exist before the first user-created INCOME transaction in Phase 028.

Nothing in this phase may redefine Account balance or money semantics.

## 3. Source archaeology and evidence anchors

Latest supplied Money Manager backup:

```text
ZCATEGORY rows                       212
TYPE = 0 observed income categories  52
TYPE = 1 observed expense categories 160
```

Resolved transaction/category evidence shows:

```text
DO_TYPE 0 -> ZCATEGORY.TYPE 0 only
DO_TYPE 1 -> ZCATEGORY.TYPE 1 only
```

Historical evidence also matters:

```text
49 transaction category references no longer resolve
11 category parent references no longer resolve
```

Money Manager uses `pUid = "0"` as a root sentinel. After treating that sentinel and missing historical parents correctly, the currently resolvable tree is root + child. Household therefore freezes **two canonical levels for B1** rather than inventing an arbitrary recursive taxonomy engine.

Source IDs/names are migration evidence, not canonical identity or fixtures.

## 4. Canonical contracts

Create in shared domain:

```kotlin
@JvmInline
value class CategoryId(val value: String)

enum class CategoryKind {
    INCOME,
    EXPENSE,
}

enum class CategoryLifecycle {
    ACTIVE,
    ARCHIVED,
}

data class Category(
    val id: CategoryId,
    val kind: CategoryKind,
    val name: String,
    val parentId: CategoryId?,
    val sortOrder: Int,
    val lifecycle: CategoryLifecycle,
    val visibleInSelectors: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant,
)
```

Phase 024 may persist the full `CategoryKind` enum even though only INCOME creation is exposed until Phase 025. That avoids a schema migration merely to add the second known kind.

### Root

```text
parentId = null
```

### Child

```text
parentId = existing CategoryId
parent.kind = child.kind
parent.parentId = null
```

A child may not become a parent of another child in B1.

## 5. Identity and history invariants

`CategoryId` is financial history identity. It is not derived from:

- name;
- parent;
- sort position;
- source UID;
- current visibility.

Renaming:

```text
Food -> Dining
```

must leave existing transaction references untouched.

Re-parenting changes current navigation only. It does not rewrite old transaction rows.

A category referenced by financial history is archived/hidden, not hard-deleted.

## 6. SQLDelight schema

Add one canonical table, conceptually:

```sql
CREATE TABLE category (
    category_id TEXT NOT NULL PRIMARY KEY,
    kind TEXT NOT NULL,
    name TEXT NOT NULL,
    parent_category_id TEXT NULL,
    sort_order INTEGER NOT NULL,
    lifecycle TEXT NOT NULL,
    visible_in_selectors INTEGER NOT NULL,
    created_at_epoch_ms INTEGER NOT NULL,
    updated_at_epoch_ms INTEGER NOT NULL,
    FOREIGN KEY(parent_category_id)
        REFERENCES category(category_id)
        ON DELETE RESTRICT
);
```

Use CHECK constraints or adapter validation for stored enum values where SQLDelight conventions allow it.

Required indexes:

```text
(kind, lifecycle, parent_category_id, sort_order)
(parent_category_id)
```

Do not add a unique constraint on `(kind, name)` globally. Duplicate visible names can exist under different parents.

If same-parent duplicate names are rejected, make that an application rule with a documented normalization policy, not a case-sensitive SQLite accident.

## 7. Repository/application boundary

Define a focused repository port, for example:

```kotlin
interface CategoryRepository {
    suspend fun get(id: CategoryId): Category?
    suspend fun listRoots(kind: CategoryKind, includeArchived: Boolean = false): List<Category>
    suspend fun listChildren(parentId: CategoryId, includeArchived: Boolean = false): List<Category>
    suspend fun insert(category: Category)
    suspend fun update(category: Category)
    suspend fun isReferenced(id: CategoryId): Boolean
}
```

Application use cases own:

```text
CreateIncomeCategory
RenameCategory
MoveCategory
SetCategoryVisibility
ArchiveCategory
```

The repository does not decide hierarchy policy.

## 8. Validation rules

For Phase 024 creation:

```text
kind = INCOME only
name trimmed and non-blank
sortOrder >= 0
parent absent -> root
parent present -> parent exists
parent.kind = INCOME
parent.parentId = null
parent != self
parent must not be ARCHIVED for new child creation
```

Move rules must reject:

- self-parenting;
- child-under-child;
- cross-kind parent;
- unknown parent;
- moving an archived category back into selectors implicitly.

Archive is explicit. Visibility does not equal lifecycle.

## 9. Historical unresolved source references

Do **not** create synthetic categories such as `Unknown` merely because source archaeology contains unresolved UIDs.

This phase only guarantees that canonical category identities, once created, are not destructively removed.

Later migration may preserve an unresolved source category reference as provenance without a canonical `CategoryId`. Do not make future migration impossible by assuming every historical source row must resolve to this table.

## 10. Files and symbols in scope

### Create

```text
shared/.../categories/domain/Category.kt
shared/.../categories/domain/CategoryId.kt
shared/.../categories/domain/CategoryKind.kt
shared/.../categories/domain/CategoryLifecycle.kt
shared/.../categories/application/CategoryRepository.kt
shared/.../categories/application/<category use cases>
shared/.../categories/data/SqlDelightCategoryRepository.kt
shared/src/commonMain/sqldelight/household/Category.sq
focused domain/repository/migration tests
```

Use the actual package convention established by Phases 001–023 rather than creating a competing package tree if names differ.

### Modify

- Household SQLDelight migration/version;
- shared composition root;
- database test fixture builders.

### Explicitly do not modify

- TransactionRecord schema from Phase 022;
- Account balance queries;
- Android entry screens;
- EXPENSE category creation;
- tags;
- budgets;
- analytics;
- Money Manager migration.

## 11. Implementation sequence

1. Add typed category contracts.
2. Write hierarchy-policy tests before repository wiring.
3. Add schema and migration.
4. Implement SQLDelight adapters and deterministic ordering.
5. Add income-only creation/update/archive application use cases.
6. Add reference-aware hard-delete guard; expose no public destructive delete use case.
7. Add schema migration round-trip test.
8. Wire composition root.
9. Prove historical rendering can request archived category by ID.
10. Stop before Phase 025 behavior.

## 12. Tests

Required named behaviors:

```text
income_root_creation_succeeds
income_child_creation_succeeds
blank_name_rejected
child_of_child_rejected
cross_kind_parent_rejected_once_expense_fixture_is_available
self_parent_rejected
archive_does_not_change_category_id
hidden_category_remains_readable_by_id
archived_category_omitted_from_default_selector_query
referenced_category_has_no_hard_delete_path
roots_are_ordered_by_sort_then_stable_id
children_are_ordered_by_sort_then_stable_id
fresh_schema_matches_migrated_schema
```

Use synthetic fixtures only.

## 13. Manual proof

Using a debug database:

1. create two INCOME roots;
2. create children under one root;
3. rename one child and verify ID unchanged;
4. hide it from selectors and verify direct `get(id)` still works;
5. archive it and verify history read still works;
6. attempt child-under-child and prove rejection;
7. inspect foreign keys and indexes.

## 14. Non-goals

- category picker UI;
- arbitrary-depth hierarchy;
- icons/colors per category;
- budgeting;
- source migration;
- category analytics;
- automatic category inference.

## 15. Completion checklist

- [ ] Category contracts are typed and immutable.
- [ ] INCOME root/child hierarchy is persisted.
- [ ] Two-level bound is enforced intentionally.
- [ ] Category identity survives rename/move/archive.
- [ ] Lifecycle and selector visibility are independent.
- [ ] Hard deletion cannot invalidate history.
- [ ] SQLDelight migration and indexes are verified.
- [ ] No transaction/account semantics changed.
- [ ] All focused tests are green.

## 16. Commit and handoff

Suggested semantic commits:

```text
feat(categories): add canonical category contracts
feat(categories): persist income category hierarchy
```

### Handoff to Phase 025

Phase 025 may enable EXPENSE through the **same** Category aggregate/table/repository. It must not create a parallel ExpenseCategory architecture or weaken the history/lifecycle invariants frozen here.
