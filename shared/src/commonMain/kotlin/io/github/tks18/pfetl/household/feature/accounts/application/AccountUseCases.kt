package io.github.tks18.pfetl.household.feature.accounts.application

import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountGroupReadRepository
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountOrderUpdate
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountFinancialProfile
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.nextAccountId
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.flatMap
import io.github.tks18.pfetl.household.foundation.result.map
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock

/**
 * Explicit use case to create an [Account] referencing an active [AccountGroup] and active [Currency]
 * with an explicitly validated ([AccountClassification], [AccountBehavior]) pair.
 *
 * Group membership never implies or overrides financial classification or behavior.
 */
class CreateAccountUseCase(
    private val accounts: AccountRepository,
    private val accountGroups: AccountGroupReadRepository,
    private val currencies: CurrencyReadRepository,
    private val idGenerator: IdGenerator,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(
        name: String,
        groupId: AccountGroupId,
        currencyId: CurrencyId,
        classification: AccountClassification,
        behavior: AccountBehavior,
        sortOrder: Int = 0,
    ): AppResult<Account> =
        AccountFinancialProfile
            .create(classification = classification, behavior = behavior)
            .flatMap { profile ->
                Account.normalizeDisplayName(name).flatMap { canonicalName ->
                    accountGroups
                        .get(groupId)
                        .flatMap { group ->
                            when {
                                group == null ->
                                    AppResult.Failure(
                                        AppError.NotFound(
                                            entityKind = "AccountGroup",
                                            identifier = groupId.value,
                                            message = "Account group '${groupId.value}' does not exist.",
                                        ),
                                    )

                                !group.isActive ->
                                    AppResult.Failure(
                                        AppError.Validation(
                                            field = "groupId",
                                            reason = ValidationReason.INVALID_STATE,
                                            message = "Cannot create account in archived group '${groupId.value}'.",
                                        ),
                                    )

                                else -> AppResult.Success(group)
                            }
                        }.flatMap {
                            currencies.get(currencyId).flatMap { currency ->
                                when {
                                    currency == null ->
                                        AppResult.Failure(
                                            AppError.NotFound(
                                                entityKind = "Currency",
                                                identifier = currencyId.value,
                                                message = "Currency '${currencyId.value}' does not exist.",
                                            ),
                                        )

                                    !currency.isActive ->
                                        AppResult.Failure(
                                            AppError.Validation(
                                                field = "currencyId",
                                                reason = ValidationReason.INVALID_STATE,
                                                message =
                                                    "Cannot create account with archived currency '${currencyId.value}'.",
                                            ),
                                        )

                                    else -> AppResult.Success(currency)
                                }
                            }
                        }.flatMap {
                            val now = clock.now()
                            val id = idGenerator.nextAccountId()
                            Account
                                .create(
                                    id = id,
                                    name = canonicalName,
                                    groupId = groupId,
                                    currencyId = currencyId,
                                    classification = profile.classification,
                                    behavior = profile.behavior,
                                    sortOrder = sortOrder,
                                    createdAt = now,
                                    updatedAt = now,
                                ).flatMap { account ->
                                    accounts.insert(account).map { account }
                                }
                        }
                }
            }
}

/**
 * Explicit use case to rename an [Account] while preserving its [AccountId] and denomination currency.
 */
class RenameAccountUseCase(
    private val accounts: AccountRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(
        id: AccountId,
        newName: String,
    ): AppResult<Account> =
        Account.normalizeDisplayName(newName).flatMap { canonicalName ->
            accounts.rename(
                id = id,
                newName = canonicalName,
                updatedAt = clock.now(),
            )
        }
}

/**
 * Explicit use case to move an [Account] to another active [AccountGroup] without altering currency or ID.
 */
class MoveAccountToGroupUseCase(
    private val accounts: AccountRepository,
    private val accountGroups: AccountGroupReadRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(
        id: AccountId,
        targetGroupId: AccountGroupId,
    ): AppResult<Account> =
        accountGroups.get(targetGroupId).flatMap { group ->
            when {
                group == null ->
                    AppResult.Failure(
                        AppError.NotFound(
                            entityKind = "AccountGroup",
                            identifier = targetGroupId.value,
                            message = "Account group '${targetGroupId.value}' does not exist.",
                        ),
                    )

                !group.isActive ->
                    AppResult.Failure(
                        AppError.Validation(
                            field = "groupId",
                            reason = ValidationReason.INVALID_STATE,
                            message = "Cannot move account to archived group '${targetGroupId.value}'.",
                        ),
                    )

                else ->
                    accounts.moveToGroup(
                        id = id,
                        groupId = targetGroupId,
                        updatedAt = clock.now(),
                    )
            }
        }
}

/**
 * Explicit use case to reorder [Account] presentation order without touching identity or denomination.
 */
class ReorderAccountsUseCase(
    private val accounts: AccountRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(orderedAccountIds: List<AccountId>): AppResult<Unit> {
        val updates =
            orderedAccountIds.mapIndexed { index, accountId ->
                AccountOrderUpdate(id = accountId, sortOrder = index)
            }
        return applyExplicitSortOrders(updates)
    }

    suspend fun applyExplicitSortOrders(updates: List<AccountOrderUpdate>): AppResult<Unit> {
        if (updates.isEmpty()) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "updates",
                    reason = ValidationReason.REQUIRED,
                    message = "At least one account order update is required.",
                ),
            )
        }
        val uniqueIds = updates.map { it.id }.toSet()
        if (uniqueIds.size != updates.size) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "updates",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Account reorder updates must not contain duplicate IDs.",
                ),
            )
        }
        return accounts.reorder(
            updates = updates,
            updatedAt = clock.now(),
        )
    }
}

/**
 * Explicit use case to toggle [Account.visibleInSelectors] without altering lifecycle,
 * include-in-totals policy, or financial classification/behavior/currency.
 */
class SetAccountSelectorVisibilityUseCase(
    private val accounts: AccountRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(
        id: AccountId,
        visible: Boolean,
    ): AppResult<Account> =
        accounts.setSelectorVisibility(
            id = id,
            visibleInSelectors = visible,
            updatedAt = clock.now(),
        )
}

/**
 * Explicit use case to toggle [Account.includeInTotals] without altering lifecycle,
 * selector visibility, or financial classification/behavior/currency.
 */
class SetAccountIncludeInTotalsUseCase(
    private val accounts: AccountRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(
        id: AccountId,
        include: Boolean,
    ): AppResult<Account> =
        accounts.setIncludeInTotals(
            id = id,
            includeInTotals = include,
            updatedAt = clock.now(),
        )
}

/**
 * Explicit use case to archive an [Account] while preserving historical identity, direct reads,
 * parent group/currency states, and independent presentation policies.
 */
class ArchiveAccountUseCase(
    private val accounts: AccountRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(id: AccountId): AppResult<Account> =
        accounts.archive(
            id = id,
            updatedAt = clock.now(),
        )
}

/**
 * Explicit use case to restore an archived [Account] back to ACTIVE while preserving stored
 * `visibleInSelectors` and `includeInTotals` choices.
 */
class RestoreAccountUseCase(
    private val accounts: AccountRepository,
    private val clock: HouseholdClock,
) {
    suspend operator fun invoke(id: AccountId): AppResult<Account> =
        accounts.restore(
            id = id,
            updatedAt = clock.now(),
        )
}
