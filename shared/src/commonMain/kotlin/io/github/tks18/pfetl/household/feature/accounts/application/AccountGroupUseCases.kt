package io.github.tks18.pfetl.household.feature.accounts.application

import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountGroupOrderUpdate
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountGroupRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroup
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.nextAccountGroupId
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.flatMap
import io.github.tks18.pfetl.household.foundation.result.map
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock

/**
 * Explicit use case to create a new active organizational [AccountGroup].
 */
class CreateAccountGroupUseCase(
    private val accountGroups: AccountGroupRepository,
    private val idGenerator: IdGenerator,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(
        name: String,
        sortOrder: Int = 0,
    ): AppResult<AccountGroup> {
        val now = clock.now()
        val id = idGenerator.nextAccountGroupId()
        return AccountGroup
            .create(
                id = id,
                name = name,
                sortOrder = sortOrder,
                lifecycle = AccountGroupLifecycle.ACTIVE,
                createdAt = now,
                updatedAt = now,
            ).flatMap { group ->
                accountGroups.insert(group).map { group }
            }
    }
}

/**
 * Explicit use case to rename an [AccountGroup] while preserving its [AccountGroupId].
 */
class RenameAccountGroupUseCase(
    private val accountGroups: AccountGroupRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(
        id: AccountGroupId,
        newName: String,
    ): AppResult<AccountGroup> =
        AccountGroup.normalizeDisplayName(newName).flatMap { canonicalName ->
            accountGroups.rename(
                id = id,
                newName = canonicalName,
                updatedAt = clock.now(),
            )
        }
}

/**
 * Explicit use case to reorder [AccountGroup] presentation order without touching identity or semantics.
 */
class ReorderAccountGroupsUseCase(
    private val accountGroups: AccountGroupRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(orderedGroupIds: List<AccountGroupId>): AppResult<Unit> {
        val updates =
            orderedGroupIds.mapIndexed { index, groupId ->
                AccountGroupOrderUpdate(id = groupId, sortOrder = index)
            }
        return applyExplicitSortOrders(updates)
    }

    suspend fun applyExplicitSortOrders(updates: List<AccountGroupOrderUpdate>): AppResult<Unit> {
        if (updates.isEmpty()) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "updates",
                    reason = ValidationReason.REQUIRED,
                    message = "At least one account group order update is required.",
                ),
            )
        }
        val uniqueIds = updates.map { it.id }.toSet()
        if (uniqueIds.size != updates.size) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "updates",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Account group reorder updates must not contain duplicate IDs.",
                ),
            )
        }
        return accountGroups.reorder(
            updates = updates,
            updatedAt = clock.now(),
        )
    }
}

/**
 * Explicit use case to archive an [AccountGroup] while preserving identity and historical references.
 */
class ArchiveAccountGroupUseCase(
    private val accountGroups: AccountGroupRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(id: AccountGroupId): AppResult<AccountGroup> =
        accountGroups.archive(
            id = id,
            updatedAt = clock.now(),
        )
}
