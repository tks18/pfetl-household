package io.github.tks18.pfetl.household.feature.accounts.application.port

import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroup
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis

data class AccountGroupOrderUpdate(
    val id: AccountGroupId,
    val sortOrder: Int,
)

/**
 * Read-only persistence port for organizational account groups.
 * Safe for both Android and the read-only Windows companion.
 */
interface AccountGroupReadRepository {
    suspend fun get(id: AccountGroupId): AppResult<AccountGroup?>

    suspend fun listActive(): AppResult<List<AccountGroup>>

    suspend fun listAll(): AppResult<List<AccountGroup>>
}

/**
 * Authoritative read/write persistence port for organizational account groups.
 * Restricted to the authoritative Android writer platform.
 */
interface AccountGroupRepository : AccountGroupReadRepository {
    suspend fun insert(group: AccountGroup): AppResult<Unit>

    suspend fun rename(
        id: AccountGroupId,
        newName: String,
        updatedAt: EpochMillis,
    ): AppResult<AccountGroup>

    suspend fun reorder(
        updates: List<AccountGroupOrderUpdate>,
        updatedAt: EpochMillis,
    ): AppResult<Unit>

    suspend fun archive(
        id: AccountGroupId,
        updatedAt: EpochMillis,
    ): AppResult<AccountGroup>
}
