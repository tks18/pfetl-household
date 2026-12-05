package io.github.tks18.pfetl.household.feature.tags.application

import io.github.tks18.pfetl.household.feature.tags.application.port.TagOrderUpdate
import io.github.tks18.pfetl.household.feature.tags.application.port.TagRepository
import io.github.tks18.pfetl.household.feature.tags.domain.Tag
import io.github.tks18.pfetl.household.feature.tags.domain.TagId
import io.github.tks18.pfetl.household.feature.tags.domain.TagLifecycle
import io.github.tks18.pfetl.household.feature.tags.domain.nextTagId
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.flatMap
import io.github.tks18.pfetl.household.foundation.result.map
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock

/**
 * Explicit use case to create an active [Tag] with canonical name normalization and non-negative sortOrder.
 */
class CreateTagUseCase(
    private val tags: TagRepository,
    private val idGenerator: IdGenerator,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(
        name: String,
        sortOrder: Int = 0,
        visibleInSelectors: Boolean = true,
    ): AppResult<Tag> {
        if (sortOrder < 0) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "sortOrder",
                    reason = ValidationReason.OUT_OF_RANGE,
                    message = "Tag sortOrder must be non-negative.",
                ),
            )
        }
        val now = clock.now()
        val id = idGenerator.nextTagId()
        return Tag
            .create(
                id = id,
                name = name,
                sortOrder = sortOrder,
                lifecycle = TagLifecycle.ACTIVE,
                visibleInSelectors = visibleInSelectors,
                createdAt = now,
                updatedAt = now,
            ).flatMap { tag ->
                tags.insert(tag).map { tag }
            }
    }
}

/**
 * Explicit use case to rename a [Tag] while preserving its [TagId], lifecycle, and selector visibility.
 */
class RenameTagUseCase(
    private val tags: TagRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(
        id: TagId,
        newName: String,
    ): AppResult<Tag> =
        Tag.normalizeDisplayName(newName).flatMap { canonicalName ->
            tags.rename(
                id = id,
                newName = canonicalName,
                updatedAt = clock.now(),
            )
        }
}

/**
 * Explicit use case to update tag presentation order without mutating [TagId] or lifecycle.
 */
class ReorderTagsUseCase(
    private val tags: TagRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(orderedTagIds: List<TagId>): AppResult<Unit> {
        val updates =
            orderedTagIds.mapIndexed { index, tagId ->
                TagOrderUpdate(id = tagId, sortOrder = index)
            }
        return applyExplicitSortOrders(updates)
    }

    suspend fun applyExplicitSortOrders(updates: List<TagOrderUpdate>): AppResult<Unit> {
        if (updates.isEmpty()) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "updates",
                    reason = ValidationReason.REQUIRED,
                    message = "At least one tag order update is required.",
                ),
            )
        }
        val negativeUpdate = updates.firstOrNull { update -> update.sortOrder < 0 }
        if (negativeUpdate != null) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "sortOrder",
                    reason = ValidationReason.OUT_OF_RANGE,
                    message = "Tag sortOrder must be non-negative.",
                ),
            )
        }
        val uniqueIds = updates.map { it.id }.toSet()
        if (uniqueIds.size != updates.size) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "updates",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Tag reorder updates must not contain duplicate IDs.",
                ),
            )
        }
        return tags.reorder(
            updates = updates,
            updatedAt = clock.now(),
        )
    }
}

/**
 * Explicit use case to toggle [Tag.visibleInSelectors] independently of [Tag.lifecycle].
 */
class SetTagVisibilityUseCase(
    private val tags: TagRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(
        id: TagId,
        visibleInSelectors: Boolean,
    ): AppResult<Tag> =
        tags.setSelectorVisibility(
            id = id,
            visibleInSelectors = visibleInSelectors,
            updatedAt = clock.now(),
        )
}

/**
 * Explicit use case to archive a [Tag] while preserving [TagId] and historical readability.
 */
class ArchiveTagUseCase(
    private val tags: TagRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(id: TagId): AppResult<Tag> =
        tags.archive(
            id = id,
            updatedAt = clock.now(),
        )
}
