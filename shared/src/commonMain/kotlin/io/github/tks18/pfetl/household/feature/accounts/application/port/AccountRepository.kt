package io.github.tks18.pfetl.household.feature.accounts.application.port

import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis

data class AccountOrderUpdate(
    val id: AccountId,
    val sortOrder: Int,
)

/**
 * Read-only persistence port for household accounts.
 * Safe for both Android and the read-only Windows companion.
 */
interface AccountReadRepository {
    suspend fun get(id: AccountId): AppResult<Account?>

    suspend fun listByIds(ids: Set<AccountId>): AppResult<List<Account>>

    suspend fun listByGroup(groupId: AccountGroupId): AppResult<List<Account>>

    suspend fun listAll(): AppResult<List<Account>>

    suspend fun listActive(): AppResult<List<Account>>

    suspend fun listSelectable(): AppResult<List<Account>>

    suspend fun listIncludedInTotals(): AppResult<List<Account>>

    suspend fun listArchived(): AppResult<List<Account>>
}

/**
 * Authoritative read/write persistence port for household accounts.
 * Deliberately exposes explicit identity-preserving and single-policy mutations without any
 * currency-change API or generic patch update.
 * Restricted to the authoritative Android writer platform.
 */
interface AccountRepository : AccountReadRepository {
    suspend fun insert(account: Account): AppResult<Unit>

    suspend fun rename(
        id: AccountId,
        newName: String,
        updatedAt: EpochMillis,
    ): AppResult<Account>

    suspend fun moveToGroup(
        id: AccountId,
        groupId: AccountGroupId,
        updatedAt: EpochMillis,
    ): AppResult<Account>

    suspend fun reorder(
        updates: List<AccountOrderUpdate>,
        updatedAt: EpochMillis,
    ): AppResult<Unit>

    suspend fun setSelectorVisibility(
        id: AccountId,
        visibleInSelectors: Boolean,
        updatedAt: EpochMillis,
    ): AppResult<Account>

    suspend fun setIncludeInTotals(
        id: AccountId,
        includeInTotals: Boolean,
        updatedAt: EpochMillis,
    ): AppResult<Account>

    suspend fun archive(
        id: AccountId,
        updatedAt: EpochMillis,
    ): AppResult<Account>

    suspend fun restore(
        id: AccountId,
        updatedAt: EpochMillis,
    ): AppResult<Account>
}
