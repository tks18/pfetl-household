package io.github.tks18.pfetl.household.feature.categories.application

import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryOrderUpdate
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryRepository
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryLifecycle
import io.github.tks18.pfetl.household.feature.categories.domain.nextCategoryId
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.flatMap
import io.github.tks18.pfetl.household.foundation.result.map
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock

/**
 * Explicit use case to create an active [Category] root or child of the specified [CategoryKind].
 *
 * Enforces the two-level B1 hierarchy (root + child), strict same-kind active parent matching,
 * canonical name normalization, and non-negative sort order.
 */
class CreateCategoryUseCase(
    private val categories: CategoryRepository,
    private val idGenerator: IdGenerator,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(
        kind: CategoryKind,
        name: String,
        parentId: CategoryId? = null,
        sortOrder: Int = 0,
        visibleInSelectors: Boolean = true,
    ): AppResult<Category> {
        if (sortOrder < 0) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "sortOrder",
                    reason = ValidationReason.OUT_OF_RANGE,
                    message = "Category sortOrder must be non-negative.",
                ),
            )
        }
        return Category.normalizeDisplayName(name).flatMap { canonicalName ->
            val parentCheck: AppResult<Unit> =
                if (parentId == null) {
                    AppResult.Success(Unit)
                } else {
                    categories.get(parentId).flatMap { parent ->
                        when {
                            parent == null ->
                                AppResult.Failure(
                                    AppError.NotFound(
                                        entityKind = "Category",
                                        identifier = parentId.value,
                                        message = "Parent category '${parentId.value}' does not exist.",
                                    ),
                                )

                            parent.kind != kind ->
                                AppResult.Failure(
                                    AppError.Validation(
                                        field = "parentId",
                                        reason = ValidationReason.INVALID_STATE,
                                        message =
                                            "${kind.name} category cannot use ${parent.kind.name} category " +
                                                "'${parentId.value}' as parent.",
                                    ),
                                )

                            parent.parentId != null ->
                                AppResult.Failure(
                                    AppError.Validation(
                                        field = "parentId",
                                        reason = ValidationReason.INVALID_STATE,
                                        message =
                                            "Cannot create child category under child category '${parentId.value}'.",
                                    ),
                                )

                            !parent.isActive ->
                                AppResult.Failure(
                                    AppError.Validation(
                                        field = "parentId",
                                        reason = ValidationReason.INVALID_STATE,
                                        message =
                                            "Cannot create child category under archived parent '${parentId.value}'.",
                                    ),
                                )

                            else -> AppResult.Success(Unit)
                        }
                    }
                }
            parentCheck.flatMap {
                val now = clock.now()
                val id = idGenerator.nextCategoryId()
                Category
                    .create(
                        id = id,
                        kind = kind,
                        name = canonicalName,
                        parentId = parentId,
                        sortOrder = sortOrder,
                        lifecycle = CategoryLifecycle.ACTIVE,
                        visibleInSelectors = visibleInSelectors,
                        createdAt = now,
                        updatedAt = now,
                    ).flatMap { category ->
                        categories.insert(category).map { category }
                    }
            }
        }
    }
}

/**
 * Convenience facade to create an active [CategoryKind.INCOME] root or child [Category].
 * Delegates directly to [CreateCategoryUseCase].
 */
class CreateIncomeCategoryUseCase(
    categories: CategoryRepository,
    idGenerator: IdGenerator,
    clock: HouseholdClock,
) {
    private val createCategory: CreateCategoryUseCase =
        CreateCategoryUseCase(
            categories = categories,
            idGenerator = idGenerator,
            clock = clock,
        )

    suspend operator fun invoke(
        name: String,
        parentId: CategoryId? = null,
        sortOrder: Int = 0,
        visibleInSelectors: Boolean = true,
    ): AppResult<Category> =
        createCategory(
            kind = CategoryKind.INCOME,
            name = name,
            parentId = parentId,
            sortOrder = sortOrder,
            visibleInSelectors = visibleInSelectors,
        )
}

/**
 * Explicit use case to rename a [Category] while preserving its [CategoryId], [CategoryKind],
 * parent relationship, lifecycle, and selector visibility.
 */
class RenameCategoryUseCase(
    private val categories: CategoryRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(
        id: CategoryId,
        newName: String,
    ): AppResult<Category> =
        Category.normalizeDisplayName(newName).flatMap { canonicalName ->
            categories.rename(
                id = id,
                newName = canonicalName,
                updatedAt = clock.now(),
            )
        }
}

/**
 * Explicit use case to move a [Category] between root (`targetParentId = null`) and child
 * (`targetParentId = rootId`) while enforcing two-level hierarchy, kind immutability,
 * and lifecycle/visibility independence.
 */
class MoveCategoryUseCase(
    private val categories: CategoryRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(
        id: CategoryId,
        targetParentId: CategoryId?,
    ): AppResult<Category> {
        if (targetParentId == id) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "parentId",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Category '${id.value}' cannot be moved under itself.",
                ),
            )
        }
        return categories.move(
            id = id,
            targetParentId = targetParentId,
            updatedAt = clock.now(),
        )
    }
}

/**
 * Explicit use case to reorder [Category] siblings without altering identity, kind, or parent.
 */
class ReorderCategoriesUseCase(
    private val categories: CategoryRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(orderedCategoryIds: List<CategoryId>): AppResult<Unit> {
        val updates =
            orderedCategoryIds.mapIndexed { index, categoryId ->
                CategoryOrderUpdate(id = categoryId, sortOrder = index)
            }
        return applyExplicitSortOrders(updates)
    }

    suspend fun applyExplicitSortOrders(updates: List<CategoryOrderUpdate>): AppResult<Unit> {
        if (updates.isEmpty()) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "updates",
                    reason = ValidationReason.REQUIRED,
                    message = "At least one category order update is required.",
                ),
            )
        }
        val negativeUpdate = updates.firstOrNull { update -> update.sortOrder < 0 }
        if (negativeUpdate != null) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "sortOrder",
                    reason = ValidationReason.OUT_OF_RANGE,
                    message = "Category sortOrder must be non-negative.",
                ),
            )
        }
        val uniqueIds = updates.map { it.id }.toSet()
        if (uniqueIds.size != updates.size) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "updates",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Category reorder updates must not contain duplicate IDs.",
                ),
            )
        }
        return categories.reorder(
            updates = updates,
            updatedAt = clock.now(),
        )
    }
}

/**
 * Explicit use case to toggle [Category.visibleInSelectors] independently of lifecycle.
 */
class SetCategoryVisibilityUseCase(
    private val categories: CategoryRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(
        id: CategoryId,
        visibleInSelectors: Boolean,
    ): AppResult<Category> =
        categories.setSelectorVisibility(
            id = id,
            visibleInSelectors = visibleInSelectors,
            updatedAt = clock.now(),
        )
}

/**
 * Explicit use case to archive a [Category] while preserving [CategoryId] and historical readability.
 */
class ArchiveCategoryUseCase(
    private val categories: CategoryRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(id: CategoryId): AppResult<Category> =
        categories.archive(
            id = id,
            updatedAt = clock.now(),
        )
}
