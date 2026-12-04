package io.github.tks18.pfetl.household.feature.categories.domain

import io.github.tks18.pfetl.household.feature.categories.application.ArchiveCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.CreateCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.MoveCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.RenameCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.ReorderCategoriesUseCase
import io.github.tks18.pfetl.household.feature.categories.application.SetCategoryVisibilityUseCase
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryOrderUpdate
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryRepository
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExpenseCategoryPolicyTest {
    @Test
    fun expense_root_creation_succeeds() {
        runBlocking {
            val env = ExpenseTestEnv()
            val food =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.EXPENSE, name = "  Food   &   Dining ", sortOrder = 3),
                ).value

            assertEquals(CategoryKind.EXPENSE, food.kind)
            assertEquals("Food & Dining", food.name)
            assertNull(food.parentId)
            assertTrue(food.isRoot)
            assertEquals(3, food.sortOrder)
            assertEquals(CategoryLifecycle.ACTIVE, food.lifecycle)
            assertTrue(food.visibleInSelectors)
            assertEquals(food, assertIs<AppResult.Success<Category?>>(env.repo.get(food.id)).value)
        }
    }

    @Test
    fun expense_child_creation_succeeds() {
        runBlocking {
            val env = ExpenseTestEnv()
            val food =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.EXPENSE, name = "Food", sortOrder = 0),
                ).value
            val dining =
                assertIs<AppResult.Success<Category>>(
                    env.create(
                        kind = CategoryKind.EXPENSE,
                        name = "Dining",
                        parentId = food.id,
                        sortOrder = 1,
                    ),
                ).value

            assertEquals(CategoryKind.EXPENSE, dining.kind)
            assertEquals(food.id, dining.parentId)
            assertTrue(dining.isChild)
            assertEquals(
                listOf(dining),
                assertIs<AppResult.Success<List<Category>>>(env.repo.listChildren(food.id)).value,
            )

            // Depth 3 under expense child remains forbidden
            val grandchild =
                env.create(
                    kind = CategoryKind.EXPENSE,
                    name = "Coffee",
                    parentId = dining.id,
                )
            val err = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(grandchild).error)
            assertEquals("parentId", err.field)
            assertEquals(ValidationReason.INVALID_STATE, err.reason)
        }
    }

    @Test
    fun expense_child_under_income_parent_rejected() {
        runBlocking {
            val env = ExpenseTestEnv()
            val salary =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.INCOME, name = "Salary"),
                ).value
            val dining =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.EXPENSE, name = "Dining"),
                ).value

            val createAttempt =
                env.create(kind = CategoryKind.EXPENSE, name = "Withholding", parentId = salary.id)
            val createErr = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(createAttempt).error)
            assertEquals("parentId", createErr.field)
            assertEquals(ValidationReason.INVALID_STATE, createErr.reason)

            val moveAttempt = env.move(dining.id, targetParentId = salary.id)
            val moveErr = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(moveAttempt).error)
            assertEquals("parentId", moveErr.field)
            assertEquals(ValidationReason.INVALID_STATE, moveErr.reason)
        }
    }

    @Test
    fun income_child_under_expense_parent_rejected() {
        runBlocking {
            val env = ExpenseTestEnv()
            val food =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.EXPENSE, name = "Food"),
                ).value
            val bonus =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.INCOME, name = "Bonus"),
                ).value

            val createAttempt =
                env.create(kind = CategoryKind.INCOME, name = "Cashback", parentId = food.id)
            val createErr = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(createAttempt).error)
            assertEquals("parentId", createErr.field)
            assertEquals(ValidationReason.INVALID_STATE, createErr.reason)

            val moveAttempt = env.move(bonus.id, targetParentId = food.id)
            val moveErr = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(moveAttempt).error)
            assertEquals("parentId", moveErr.field)
            assertEquals(ValidationReason.INVALID_STATE, moveErr.reason)
        }
    }

    @Test
    fun category_kind_change_rejected() {
        runBlocking {
            val env = ExpenseTestEnv()
            val expense =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.EXPENSE, name = "Food"),
                ).value
            val income =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.INCOME, name = "Salary"),
                ).value

            // Activity guard rejects cross-kind usage in both directions
            val expenseUsedAsIncome = expense.requireActiveForNewActivity(CategoryKind.INCOME)
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(expenseUsedAsIncome).error)
            val incomeUsedAsExpense = income.requireActiveForNewActivity(CategoryKind.EXPENSE)
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(incomeUsedAsExpense).error)
            assertIs<AppResult.Success<Category>>(expense.requireActiveForNewActivity(CategoryKind.EXPENSE))

            // Re-inserting an existing persisted CategoryId with a flipped kind fails cleanly
            val flippedCopy = expense.copy(kind = CategoryKind.INCOME)
            val reinsertResult = env.repo.insert(flippedCopy)
            val conflictErr = assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(reinsertResult).error)
            assertEquals("duplicate_category_id", conflictErr.reason)

            // Routine mutations preserve immutable kind
            val utilities =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.EXPENSE, name = "Utilities"),
                ).value
            env.clock.nowMillis = EpochMillis(2_000L)
            val renamed = assertIs<AppResult.Success<Category>>(env.rename(utilities.id, "Home Utilities")).value
            assertEquals(CategoryKind.EXPENSE, renamed.kind)
            env.clock.nowMillis = EpochMillis(3_000L)
            val moved = assertIs<AppResult.Success<Category>>(env.move(renamed.id, expense.id)).value
            assertEquals(CategoryKind.EXPENSE, moved.kind)
            env.clock.nowMillis = EpochMillis(3_500L)
            assertIs<AppResult.Success<Unit>>(env.reorder(listOf(moved.id)))
            assertEquals(
                CategoryKind.EXPENSE,
                assertIs<AppResult.Success<Category?>>(env.repo.get(moved.id)).value?.kind,
            )
            env.clock.nowMillis = EpochMillis(4_000L)
            val hidden = assertIs<AppResult.Success<Category>>(env.setVisibility(moved.id, false)).value
            assertEquals(CategoryKind.EXPENSE, hidden.kind)
            env.clock.nowMillis = EpochMillis(5_000L)
            val archived = assertIs<AppResult.Success<Category>>(env.archive(hidden.id)).value
            assertEquals(CategoryKind.EXPENSE, archived.kind)

            // Persisted row remains EXPENSE throughout
            assertEquals(
                CategoryKind.EXPENSE,
                assertIs<AppResult.Success<Category?>>(env.repo.get(expense.id)).value?.kind,
            )
            assertEquals(
                CategoryKind.EXPENSE,
                assertIs<AppResult.Success<Category?>>(env.repo.get(utilities.id)).value?.kind,
            )
        }
    }

    @Test
    fun income_query_never_returns_expense() {
        runBlocking {
            val env = ExpenseTestEnv()
            val salary =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.INCOME, name = "Salary"),
                ).value
            val food =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.EXPENSE, name = "Food"),
                ).value
            val dining =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.EXPENSE, name = "Dining", parentId = food.id),
                ).value

            val activeIncome =
                assertIs<AppResult.Success<List<Category>>>(env.repo.listRoots(CategoryKind.INCOME)).value
            val allIncome =
                assertIs<AppResult.Success<List<Category>>>(
                    env.repo.listRoots(CategoryKind.INCOME, includeArchived = true),
                ).value
            val selectableIncome =
                assertIs<AppResult.Success<List<Category>>>(
                    env.repo.listSelectableRoots(CategoryKind.INCOME),
                ).value

            assertEquals(listOf(salary.id), activeIncome.map { it.id })
            assertEquals(listOf(salary.id), allIncome.map { it.id })
            assertEquals(listOf(salary.id), selectableIncome.map { it.id })
            assertTrue(activeIncome.none { it.kind == CategoryKind.EXPENSE })
            assertFalse(dining.id in activeIncome.map { it.id })
        }
    }

    @Test
    fun expense_query_never_returns_income() {
        runBlocking {
            val env = ExpenseTestEnv()
            val salary =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.INCOME, name = "Salary"),
                ).value
            val bonus =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.INCOME, name = "Bonus", parentId = salary.id),
                ).value
            val food =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.EXPENSE, name = "Food"),
                ).value

            val activeExpense =
                assertIs<AppResult.Success<List<Category>>>(env.repo.listRoots(CategoryKind.EXPENSE)).value
            val allExpense =
                assertIs<AppResult.Success<List<Category>>>(
                    env.repo.listRoots(CategoryKind.EXPENSE, includeArchived = true),
                ).value
            val selectableExpense =
                assertIs<AppResult.Success<List<Category>>>(
                    env.repo.listSelectableRoots(CategoryKind.EXPENSE),
                ).value

            assertEquals(listOf(food.id), activeExpense.map { it.id })
            assertEquals(listOf(food.id), allExpense.map { it.id })
            assertEquals(listOf(food.id), selectableExpense.map { it.id })
            assertTrue(activeExpense.none { it.kind == CategoryKind.INCOME })
            assertFalse(bonus.id in activeExpense.map { it.id })
        }
    }

    @Test
    fun archived_expense_still_gettable_by_id() {
        runBlocking {
            val env = ExpenseTestEnv()
            val food =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.EXPENSE, name = "Food"),
                ).value
            val dining =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.EXPENSE, name = "Dining", parentId = food.id),
                ).value

            env.clock.nowMillis = EpochMillis(2_000L)
            val archivedDining = assertIs<AppResult.Success<Category>>(env.archive(dining.id)).value
            assertEquals(dining.id, archivedDining.id)
            assertEquals(CategoryLifecycle.ARCHIVED, archivedDining.lifecycle)

            // Omitted from default active & selector queries, preserved for direct historical lookup
            assertEquals(
                emptyList(),
                assertIs<AppResult.Success<List<Category>>>(env.repo.listChildren(food.id)).value,
            )
            assertEquals(
                emptyList(),
                assertIs<AppResult.Success<List<Category>>>(env.repo.listSelectableChildren(food.id)).value,
            )
            assertEquals(
                archivedDining,
                assertIs<AppResult.Success<Category?>>(env.repo.get(dining.id)).value,
            )
            assertEquals(
                listOf(archivedDining),
                assertIs<AppResult.Success<List<Category>>>(
                    env.repo.listChildren(food.id, includeArchived = true),
                ).value,
            )

            // Archived expense category cannot accept new children or be moved
            env.clock.nowMillis = EpochMillis(3_000L)
            val archivedFood = assertIs<AppResult.Success<Category>>(env.archive(food.id)).value
            assertEquals(archivedFood, assertIs<AppResult.Success<Category?>>(env.repo.get(food.id)).value)
            assertIs<AppError.Validation>(
                assertIs<AppResult.Failure>(
                    env.create(kind = CategoryKind.EXPENSE, name = "Groceries", parentId = food.id),
                ).error,
            )
            assertIs<AppError.Validation>(
                assertIs<AppResult.Failure>(env.move(dining.id, targetParentId = null)).error,
            )
        }
    }

    @Test
    fun hidden_expense_omitted_from_selector_query() {
        runBlocking {
            val env = ExpenseTestEnv()
            val food =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.EXPENSE, name = "Food"),
                ).value
            val dining =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.EXPENSE, name = "Dining", parentId = food.id),
                ).value
            val hiddenRoot =
                assertIs<AppResult.Success<Category>>(
                    env.create(
                        kind = CategoryKind.EXPENSE,
                        name = "Legacy Fees",
                        visibleInSelectors = false,
                    ),
                ).value

            env.clock.nowMillis = EpochMillis(2_000L)
            val hiddenDining =
                assertIs<AppResult.Success<Category>>(env.setVisibility(dining.id, false)).value
            assertFalse(hiddenDining.visibleInSelectors)
            assertTrue(hiddenDining.isActive)

            assertEquals(
                listOf(food.id),
                assertIs<AppResult.Success<List<Category>>>(
                    env.repo.listSelectableRoots(CategoryKind.EXPENSE),
                ).value.map { it.id },
            )
            assertEquals(
                listOf(food.id, hiddenRoot.id),
                assertIs<AppResult.Success<List<Category>>>(env.repo.listRoots(CategoryKind.EXPENSE))
                    .value
                    .map { it.id },
            )
            assertEquals(
                emptyList(),
                assertIs<AppResult.Success<List<Category>>>(env.repo.listSelectableChildren(food.id)).value,
            )
            assertEquals(
                listOf(hiddenDining),
                assertIs<AppResult.Success<List<Category>>>(env.repo.listChildren(food.id)).value,
            )
            assertEquals(hiddenDining, assertIs<AppResult.Success<Category?>>(env.repo.get(dining.id)).value)
        }
    }

    @Test
    fun same_visible_name_allowed_across_income_and_expense() {
        runBlocking {
            val env = ExpenseTestEnv()
            val incomeOther =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.INCOME, name = "Adjustment"),
                ).value
            val expenseOther =
                assertIs<AppResult.Success<Category>>(
                    env.create(kind = CategoryKind.EXPENSE, name = "Adjustment"),
                ).value

            assertEquals(CategoryKind.INCOME, incomeOther.kind)
            assertEquals(CategoryKind.EXPENSE, expenseOther.kind)
            assertEquals(incomeOther.normalizedName, expenseOther.normalizedName)
        }
    }

    @Test
    fun same_parent_duplicate_normalization_enforced_for_both_kinds() {
        runBlocking {
            val env = ExpenseTestEnv()
            for (kind in listOf(CategoryKind.INCOME, CategoryKind.EXPENSE)) {
                val rootA =
                    assertIs<AppResult.Success<Category>>(
                        env.create(kind = kind, name = "Root A"),
                    ).value
                val rootB =
                    assertIs<AppResult.Success<Category>>(
                        env.create(kind = kind, name = "Root B"),
                    ).value

                // Duplicate normalized root rejected
                val dupRoot = env.create(kind = kind, name = "  root   a ")
                assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(dupRoot).error)

                val childA =
                    assertIs<AppResult.Success<Category>>(
                        env.create(kind = kind, name = "Coffee Shop", parentId = rootA.id),
                    ).value

                // Normalized child duplicate under same parent rejected on create
                val dupChild = env.create(kind = kind, name = "  coffee   SHOP ", parentId = rootA.id)
                assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(dupChild).error)

                // Allowed under different parent of same kind
                val childB =
                    assertIs<AppResult.Success<Category>>(
                        env.create(kind = kind, name = "Coffee Shop", parentId = rootB.id),
                    ).value

                // Rename into normalized sibling conflict rejected
                val childA2 =
                    assertIs<AppResult.Success<Category>>(
                        env.create(kind = kind, name = "Tea", parentId = rootA.id),
                    ).value
                val dupRename = env.rename(childA2.id, "  COFFEE   shop ")
                assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(dupRename).error)

                // Move into conflicting sibling under rootA rejected
                val dupMove = env.move(childB.id, targetParentId = rootA.id)
                assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(dupMove).error)

                // Archiving active child frees its normalized name for a replacement sibling
                assertIs<AppResult.Success<Category>>(env.archive(childA.id))
                val replacement =
                    assertIs<AppResult.Success<Category>>(
                        env.create(kind = kind, name = "Coffee Shop", parentId = rootA.id),
                    ).value
                assertEquals(CategoryLifecycle.ACTIVE, replacement.lifecycle)
            }
        }
    }

    private class ExpenseTestEnv {
        private var seq = 1
        val clock = MutableFakeClock(EpochMillis(1_000L))
        private val idGen =
            IdGenerator {
                "51000000-0000-0000-0000-${(seq++).toString().padStart(12, '0')}"
            }
        val repo = InMemoryCategoryRepository()
        val create = CreateCategoryUseCase(repo, idGen, clock)
        val rename = RenameCategoryUseCase(repo, clock)
        val move = MoveCategoryUseCase(repo, clock)
        val reorder = ReorderCategoriesUseCase(repo, clock)
        val setVisibility = SetCategoryVisibilityUseCase(repo, clock)
        val archive = ArchiveCategoryUseCase(repo, clock)
    }

    private class InMemoryCategoryRepository : CategoryRepository {
        private val items = linkedMapOf<CategoryId, Category>()
        private val ordering = compareBy<Category>({ it.sortOrder }, { it.id.value })

        override suspend fun get(id: CategoryId): AppResult<Category?> = AppResult.Success(items[id])

        override suspend fun listRoots(
            kind: CategoryKind,
            includeArchived: Boolean,
        ): AppResult<List<Category>> =
            AppResult.Success(
                items.values
                    .filter { it.kind == kind && it.parentId == null && (includeArchived || it.isActive) }
                    .sortedWith(ordering),
            )

        override suspend fun listSelectableRoots(kind: CategoryKind): AppResult<List<Category>> =
            AppResult.Success(
                items.values
                    .filter { it.kind == kind && it.parentId == null && it.isSelectableForNewActivity }
                    .sortedWith(ordering),
            )

        override suspend fun listChildren(
            parentId: CategoryId,
            includeArchived: Boolean,
        ): AppResult<List<Category>> =
            AppResult.Success(
                items.values
                    .filter { it.parentId == parentId && (includeArchived || it.isActive) }
                    .sortedWith(ordering),
            )

        override suspend fun listSelectableChildren(parentId: CategoryId): AppResult<List<Category>> =
            AppResult.Success(
                items.values
                    .filter { it.parentId == parentId && it.isSelectableForNewActivity }
                    .sortedWith(ordering),
            )

        override suspend fun isReferenced(id: CategoryId): AppResult<Boolean> =
            AppResult.Success(items.values.any { it.parentId == id })

        override suspend fun insert(category: Category): AppResult<Unit> {
            if (items.containsKey(category.id)) {
                return AppResult.Failure(
                    AppError.Conflict(
                        reason = "duplicate_category_id",
                        message = "Category id '${category.id.value}' already exists.",
                    ),
                )
            }
            val conflict =
                category.isActive &&
                    items.values.any { other ->
                        other.isActive &&
                            other.kind == category.kind &&
                            other.parentId == category.parentId &&
                            other.normalizedName == category.normalizedName
                    }
            if (conflict) {
                return AppResult.Failure(
                    AppError.Conflict(
                        reason = "duplicate_category_name",
                        message = "Active sibling '${category.name}' already exists.",
                    ),
                )
            }
            items[category.id] = category
            return AppResult.Success(Unit)
        }

        override suspend fun rename(
            id: CategoryId,
            newName: String,
            updatedAt: EpochMillis,
        ): AppResult<Category> {
            val existing =
                items[id]
                    ?: return AppResult.Failure(
                        AppError.NotFound("Category", id.value, "Category '${id.value}' not found."),
                    )
            val normalizedKey = Category.normalizeComparisonKey(newName)
            val conflict =
                existing.isActive &&
                    items.values.any { other ->
                        other.id != id &&
                            other.isActive &&
                            other.kind == existing.kind &&
                            other.parentId == existing.parentId &&
                            other.normalizedName == normalizedKey
                    }
            if (conflict) {
                return AppResult.Failure(
                    AppError.Conflict("duplicate_category_name", "Duplicate active sibling '$newName'."),
                )
            }
            val updated = existing.copy(name = newName, updatedAt = updatedAt)
            items[id] = updated
            return AppResult.Success(updated)
        }

        override suspend fun move(
            id: CategoryId,
            targetParentId: CategoryId?,
            updatedAt: EpochMillis,
        ): AppResult<Category> {
            val existing =
                items[id]
                    ?: return AppResult.Failure(
                        AppError.NotFound("Category", id.value, "Category '${id.value}' not found."),
                    )
            if (!existing.isActive) {
                return AppResult.Failure(
                    AppError.Validation("lifecycle", ValidationReason.INVALID_STATE, "Archived category cannot move."),
                )
            }
            if (targetParentId != null) {
                if (items.values.any { it.parentId == id }) {
                    return AppResult.Failure(
                        AppError.Validation(
                            field = "parentId",
                            reason = ValidationReason.INVALID_STATE,
                            message = "Root category with children cannot move under another parent.",
                        ),
                    )
                }
                val parent =
                    items[targetParentId]
                        ?: return AppResult.Failure(
                            AppError.NotFound("Category", targetParentId.value, "Parent not found."),
                        )
                if (parent.kind != existing.kind || parent.parentId != null || !parent.isActive) {
                    return AppResult.Failure(
                        AppError.Validation("parentId", ValidationReason.INVALID_STATE, "Invalid target parent."),
                    )
                }
            }
            val siblingConflict =
                items.values.any { other ->
                    other.id != id &&
                        other.isActive &&
                        other.kind == existing.kind &&
                        other.parentId == targetParentId &&
                        other.normalizedName == existing.normalizedName
                }
            if (siblingConflict) {
                return AppResult.Failure(
                    AppError.Conflict("duplicate_category_name", "Duplicate active sibling under target parent."),
                )
            }
            val updated = existing.copy(parentId = targetParentId, updatedAt = updatedAt)
            items[id] = updated
            return AppResult.Success(updated)
        }

        override suspend fun reorder(
            updates: List<CategoryOrderUpdate>,
            updatedAt: EpochMillis,
        ): AppResult<Unit> {
            for (update in updates) {
                val existing =
                    items[update.id]
                        ?: return AppResult.Failure(
                            AppError.NotFound("Category", update.id.value, "Not found."),
                        )
                items[update.id] = existing.copy(sortOrder = update.sortOrder, updatedAt = updatedAt)
            }
            return AppResult.Success(Unit)
        }

        override suspend fun setSelectorVisibility(
            id: CategoryId,
            visibleInSelectors: Boolean,
            updatedAt: EpochMillis,
        ): AppResult<Category> {
            val existing =
                items[id] ?: return AppResult.Failure(AppError.NotFound("Category", id.value, "Not found."))
            val updated = existing.copy(visibleInSelectors = visibleInSelectors, updatedAt = updatedAt)
            items[id] = updated
            return AppResult.Success(updated)
        }

        override suspend fun archive(
            id: CategoryId,
            updatedAt: EpochMillis,
        ): AppResult<Category> {
            val existing =
                items[id] ?: return AppResult.Failure(AppError.NotFound("Category", id.value, "Not found."))
            val updated = existing.copy(lifecycle = CategoryLifecycle.ARCHIVED, updatedAt = updatedAt)
            items[id] = updated
            return AppResult.Success(updated)
        }
    }

    private class MutableFakeClock(
        var nowMillis: EpochMillis,
    ) : HouseholdClock {
        override fun now(): EpochMillis = nowMillis

        override fun today(): HouseholdDate = HouseholdDate(2025, 1, 1)

        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
    }
}
