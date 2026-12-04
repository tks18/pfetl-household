package io.github.tks18.pfetl.household.feature.categories.application.port

import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis

data class CategoryOrderUpdate(
    val id: CategoryId,
    val sortOrder: Int,
)

/**
 * Read-only persistence port for canonical household categories.
 * Safe for both Android and the read-only Windows companion.
 */
interface CategoryReadRepository {
    suspend fun get(id: CategoryId): AppResult<Category?>

    suspend fun listRoots(
        kind: CategoryKind,
        includeArchived: Boolean = false,
    ): AppResult<List<Category>>

    suspend fun listSelectableRoots(kind: CategoryKind): AppResult<List<Category>>

    suspend fun listChildren(
        parentId: CategoryId,
        includeArchived: Boolean = false,
    ): AppResult<List<Category>>

    suspend fun listSelectableChildren(parentId: CategoryId): AppResult<List<Category>>

    suspend fun isReferenced(id: CategoryId): AppResult<Boolean>
}

/**
 * Authoritative read/write persistence port for canonical household categories.
 * Deliberately exposes no hard-delete or kind-mutation operations so historical category
 * references remain intact.
 * Restricted to the authoritative Android writer platform.
 */
interface CategoryRepository : CategoryReadRepository {
    suspend fun insert(category: Category): AppResult<Unit>

    suspend fun rename(
        id: CategoryId,
        newName: String,
        updatedAt: EpochMillis,
    ): AppResult<Category>

    suspend fun move(
        id: CategoryId,
        targetParentId: CategoryId?,
        updatedAt: EpochMillis,
    ): AppResult<Category>

    suspend fun reorder(
        updates: List<CategoryOrderUpdate>,
        updatedAt: EpochMillis,
    ): AppResult<Unit>

    suspend fun setSelectorVisibility(
        id: CategoryId,
        visibleInSelectors: Boolean,
        updatedAt: EpochMillis,
    ): AppResult<Category>

    suspend fun archive(
        id: CategoryId,
        updatedAt: EpochMillis,
    ): AppResult<Category>
}
