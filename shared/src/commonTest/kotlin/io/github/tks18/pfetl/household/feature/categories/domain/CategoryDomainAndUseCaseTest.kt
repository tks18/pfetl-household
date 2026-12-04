package io.github.tks18.pfetl.household.feature.categories.domain

import io.github.tks18.pfetl.household.feature.categories.application.ArchiveCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.CreateIncomeCategoryUseCase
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

class CategoryDomainAndUseCaseTest {
    @Test
    fun income_root_creation_succeeds() {
        runBlocking {
            val env = TestEnv()
            val salary =
                assertIs<AppResult.Success<Category>>(
                    env.createIncome(name = "  Primary   Salary  ", sortOrder = 2),
                ).value

            assertEquals(CategoryKind.INCOME, salary.kind)
            assertEquals("Primary Salary", salary.name)
            assertNull(salary.parentId)
            assertTrue(salary.isRoot)
            assertEquals(2, salary.sortOrder)
            assertEquals(CategoryLifecycle.ACTIVE, salary.lifecycle)
            assertTrue(salary.visibleInSelectors)
            assertEquals(salary, assertIs<AppResult.Success<Category?>>(env.repo.get(salary.id)).value)
        }
    }

    @Test
    fun income_child_creation_succeeds() {
        runBlocking {
            val env = TestEnv()
            val salary = assertIs<AppResult.Success<Category>>(env.createIncome(name = "Salary", sortOrder = 0)).value
            val bonus =
                assertIs<AppResult.Success<Category>>(
                    env.createIncome(name = "Annual Bonus", parentId = salary.id, sortOrder = 1),
                ).value

            assertEquals(CategoryKind.INCOME, bonus.kind)
            assertEquals(salary.id, bonus.parentId)
            assertTrue(bonus.isChild)
            assertEquals(
                listOf(bonus),
                assertIs<AppResult.Success<List<Category>>>(env.repo.listChildren(salary.id)).value,
            )
        }
    }

    @Test
    fun blank_name_and_invalid_bounds_rejected() {
        runBlocking {
            val env = TestEnv()
            val blankResult = env.createIncome(name = "   \t  ")
            val blankError = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(blankResult).error)
            assertEquals("name", blankError.field)
            assertEquals(ValidationReason.REQUIRED, blankError.reason)

            val controlResult = env.createIncome(name = "Bad\u0007Name")
            val controlError = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(controlResult).error)
            assertEquals(ValidationReason.INVALID_FORMAT, controlError.reason)

            val tooLongResult = env.createIncome(name = "A".repeat(Category.MAX_NAME_LENGTH + 1))
            val tooLongError = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(tooLongResult).error)
            assertEquals(ValidationReason.OUT_OF_RANGE, tooLongError.reason)

            val negativeSort = env.createIncome(name = "Salary", sortOrder = -1)
            val sortError = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(negativeSort).error)
            assertEquals("sortOrder", sortError.field)
            assertEquals(ValidationReason.OUT_OF_RANGE, sortError.reason)
        }
    }

    @Test
    fun child_of_child_rejected() {
        runBlocking {
            val env = TestEnv()
            val root = assertIs<AppResult.Success<Category>>(env.createIncome(name = "Salary")).value
            val child =
                assertIs<AppResult.Success<Category>>(
                    env.createIncome(name = "Base", parentId = root.id),
                ).value

            val grandchildAttempt = env.createIncome(name = "Overtime", parentId = child.id)
            val createErr = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(grandchildAttempt).error)
            assertEquals("parentId", createErr.field)
            assertEquals(ValidationReason.INVALID_STATE, createErr.reason)

            val otherRoot = assertIs<AppResult.Success<Category>>(env.createIncome(name = "Dividends")).value
            val moveUnderChildAttempt = env.move(otherRoot.id, targetParentId = child.id)
            val moveErr = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(moveUnderChildAttempt).error)
            assertEquals("parentId", moveErr.field)
            assertEquals(ValidationReason.INVALID_STATE, moveErr.reason)

            // Moving a root that already has children under another root would also create depth 3
            val moveRootWithChildren = env.move(root.id, targetParentId = otherRoot.id)
            val rootMoveErr =
                assertIs<AppError.Validation>(assertIs<AppResult.Failure>(moveRootWithChildren).error)
            assertEquals("parentId", rootMoveErr.field)
        }
    }

    @Test
    fun cross_kind_parent_rejected_once_expense_fixture_is_available() {
        runBlocking {
            val env = TestEnv()
            val expenseRoot =
                Category(
                    id = CategoryId.fromTrusted("50000000-0000-0000-0000-000000009999"),
                    kind = CategoryKind.EXPENSE,
                    name = "Food",
                    parentId = null,
                    sortOrder = 0,
                    lifecycle = CategoryLifecycle.ACTIVE,
                    visibleInSelectors = true,
                    createdAt = EpochMillis(500L),
                    updatedAt = EpochMillis(500L),
                )
            assertIs<AppResult.Success<Unit>>(env.repo.insert(expenseRoot))

            val createAttempt = env.createIncome(name = "Rebate", parentId = expenseRoot.id)
            val createErr = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(createAttempt).error)
            assertEquals("parentId", createErr.field)

            val incomeRoot = assertIs<AppResult.Success<Category>>(env.createIncome(name = "Salary")).value
            val moveAttempt = env.move(incomeRoot.id, targetParentId = expenseRoot.id)
            val moveErr = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(moveAttempt).error)
            assertEquals("parentId", moveErr.field)
        }
    }

    @Test
    fun self_parent_rejected() {
        runBlocking {
            val env = TestEnv()
            val id = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000101")
            val selfDomain =
                Category.create(
                    id = id,
                    kind = CategoryKind.INCOME,
                    name = "Self",
                    parentId = id,
                    createdAt = EpochMillis(1_000L),
                )
            val domainErr = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(selfDomain).error)
            assertEquals("parentId", domainErr.field)

            val root = assertIs<AppResult.Success<Category>>(env.createIncome(name = "Salary")).value
            val selfMove = env.move(root.id, targetParentId = root.id)
            val moveErr = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(selfMove).error)
            assertEquals("parentId", moveErr.field)
        }
    }

    @Test
    fun archive_visibility_rename_and_move_preserve_identity_and_independent_policies() {
        runBlocking {
            val env = TestEnv()
            val salary = assertIs<AppResult.Success<Category>>(env.createIncome(name = "Salary")).value
            val sideIncome = assertIs<AppResult.Success<Category>>(env.createIncome(name = "Consulting")).value

            env.clock.nowMillis = EpochMillis(2_000L)
            val moved = assertIs<AppResult.Success<Category>>(env.move(sideIncome.id, salary.id)).value
            assertEquals(sideIncome.id, moved.id)
            assertEquals(salary.id, moved.parentId)
            assertTrue(moved.visibleInSelectors)

            env.clock.nowMillis = EpochMillis(3_000L)
            val renamed = assertIs<AppResult.Success<Category>>(env.rename(sideIncome.id, "Advisory")).value
            assertEquals(sideIncome.id, renamed.id)
            assertEquals("Advisory", renamed.name)

            env.clock.nowMillis = EpochMillis(4_000L)
            val hidden = assertIs<AppResult.Success<Category>>(env.setVisibility(sideIncome.id, false)).value
            assertFalse(hidden.visibleInSelectors)
            assertTrue(hidden.isActive)
            assertEquals(
                hidden,
                assertIs<AppResult.Success<Category?>>(env.repo.get(sideIncome.id)).value,
            )
            assertEquals(
                listOf(hidden),
                assertIs<AppResult.Success<List<Category>>>(env.repo.listChildren(salary.id)).value,
            )
            assertEquals(
                emptyList(),
                assertIs<AppResult.Success<List<Category>>>(env.repo.listSelectableChildren(salary.id)).value,
            )

            env.clock.nowMillis = EpochMillis(5_000L)
            val archived = assertIs<AppResult.Success<Category>>(env.archive(sideIncome.id)).value
            assertEquals(sideIncome.id, archived.id)
            assertEquals(CategoryLifecycle.ARCHIVED, archived.lifecycle)
            assertFalse(archived.visibleInSelectors)
            assertEquals(
                archived,
                assertIs<AppResult.Success<Category?>>(env.repo.get(sideIncome.id)).value,
            )
            assertEquals(
                emptyList(),
                assertIs<AppResult.Success<List<Category>>>(env.repo.listChildren(salary.id)).value,
            )
            assertEquals(
                listOf(archived),
                assertIs<AppResult.Success<List<Category>>>(
                    env.repo.listChildren(salary.id, includeArchived = true),
                ).value,
            )

            // Archived category cannot be moved or accept new children
            val moveArchived = env.move(sideIncome.id, targetParentId = null)
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(moveArchived).error)

            assertIs<AppResult.Success<Category>>(env.archive(salary.id))
            val childUnderArchived = env.createIncome(name = "Stipend", parentId = salary.id)
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(childUnderArchived).error)
        }
    }

    @Test
    fun same_parent_duplicate_rejected_and_cross_parent_duplicate_allowed() {
        runBlocking {
            val env = TestEnv()
            val rootA = assertIs<AppResult.Success<Category>>(env.createIncome(name = "Employment")).value
            val rootB = assertIs<AppResult.Success<Category>>(env.createIncome(name = "Investments")).value
            assertIs<AppResult.Success<Category>>(env.createIncome(name = "Bonus", parentId = rootA.id))

            val sameParentDuplicate = env.createIncome(name = "  bonus ", parentId = rootA.id)
            assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(sameParentDuplicate).error)

            // Duplicate visible name under a different parent is explicitly allowed
            val otherParentSameName =
                assertIs<AppResult.Success<Category>>(env.createIncome(name = "Bonus", parentId = rootB.id)).value
            assertEquals("Bonus", otherParentSameName.name)
        }
    }

    @Test
    fun referenced_category_has_no_hard_delete_path() {
        runBlocking {
            val env = TestEnv()
            val root = assertIs<AppResult.Success<Category>>(env.createIncome(name = "Salary")).value
            assertFalse(assertIs<AppResult.Success<Boolean>>(env.repo.isReferenced(root.id)).value)
            assertIs<AppResult.Success<Category>>(env.createIncome(name = "Paycheck", parentId = root.id))
            assertTrue(assertIs<AppResult.Success<Boolean>>(env.repo.isReferenced(root.id)).value)
        }
    }

    @Test
    fun roots_and_children_are_ordered_by_sort_then_stable_id() {
        runBlocking {
            val env =
                TestEnv(
                    ids =
                        listOf(
                            "50000000-0000-0000-0000-00000000000b",
                            "50000000-0000-0000-0000-00000000000a",
                            "50000000-0000-0000-0000-000000000001",
                            "50000000-0000-0000-0000-00000000000d",
                            "50000000-0000-0000-0000-00000000000c",
                            "50000000-0000-0000-0000-000000000002",
                        ),
                )
            // Roots with same sortOrder=1 should tie-break by CategoryId ascending regardless of name
            val rootB = assertIs<AppResult.Success<Category>>(env.createIncome(name = "Alpha", sortOrder = 1)).value
            val rootA = assertIs<AppResult.Success<Category>>(env.createIncome(name = "Zebra", sortOrder = 1)).value
            val root1 = assertIs<AppResult.Success<Category>>(env.createIncome(name = "Primary", sortOrder = 0)).value

            val orderedRoots =
                assertIs<AppResult.Success<List<Category>>>(env.repo.listRoots(CategoryKind.INCOME)).value
            assertEquals(listOf(root1.id, rootA.id, rootB.id), orderedRoots.map { it.id })

            val childD =
                assertIs<AppResult.Success<Category>>(
                    env.createIncome(name = "Alpha Child", parentId = root1.id, sortOrder = 2),
                ).value
            val childC =
                assertIs<AppResult.Success<Category>>(
                    env.createIncome(name = "Zebra Child", parentId = root1.id, sortOrder = 2),
                ).value
            val child2 =
                assertIs<AppResult.Success<Category>>(
                    env.createIncome(name = "First Child", parentId = root1.id, sortOrder = 0),
                ).value

            val orderedChildren =
                assertIs<AppResult.Success<List<Category>>>(env.repo.listChildren(root1.id)).value
            assertEquals(listOf(child2.id, childC.id, childD.id), orderedChildren.map { it.id })

            assertIs<AppResult.Success<Unit>>(env.reorder(listOf(childD.id, childC.id, child2.id)))
            val reorderedChildren =
                assertIs<AppResult.Success<List<Category>>>(env.repo.listChildren(root1.id)).value
            assertEquals(listOf(childD.id, childC.id, child2.id), reorderedChildren.map { it.id })
        }
    }

    private class TestEnv(
        ids: List<String>? = null,
    ) {
        private var seq = 1
        val clock = MutableFakeClock(EpochMillis(1_000L))
        private val idGen =
            IdGenerator {
                if (ids != null && seq <= ids.size) {
                    ids[seq++ - 1]
                } else {
                    "50000000-0000-0000-0000-${(seq++).toString().padStart(12, '0')}"
                }
            }
        val repo = InMemoryCategoryRepository()
        val createIncome = CreateIncomeCategoryUseCase(repo, idGen, clock)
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
