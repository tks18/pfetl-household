package io.github.tks18.pfetl.household.feature.accounts.data

import app.cash.sqldelight.db.SqlDriver
import io.github.tks18.pfetl.household.feature.accounts.application.CreateAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.MoveAccountToGroupUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.RenameAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.ReorderAccountsUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountGroupReadRepository
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountGroupRepository
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountOrderUpdate
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountFinancialProfile
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyRepository
import io.github.tks18.pfetl.household.feature.currency.data.SqlDelightCurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.data.SqlDelightCurrencyRepository
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.foundation.concurrency.AppDispatchers
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.flatMap
import io.github.tks18.pfetl.household.foundation.result.map
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.infrastructure.database.DatabaseKind
import io.github.tks18.pfetl.household.infrastructure.database.HouseholdReadOnlyDriverFactory
import io.github.tks18.pfetl.household.infrastructure.database.HouseholdReadWriteDriverFactory
import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase
import io.github.tks18.pfetl.household.infrastructure.database.runDatabaseCall
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import io.github.tks18.pfetl.household.infrastructure.database.household.Account as AccountRow

/**
 * Read-only SQLDelight adapter for household accounts.
 * Generated SQLDelight row types never escape this adapter.
 */
class SqlDelightAccountReadRepository(
    driver: SqlDriver,
    private val dispatchers: AppDispatchers,
) : AccountReadRepository {
    private val database: HouseholdDatabase = HouseholdDatabase(driver)

    override suspend fun get(id: AccountId): AppResult<Account?> =
        withContext(dispatchers.io) {
            runDatabaseCall("account.get") {
                database.accountQueries
                    .selectAccountById(accountId = id.value)
                    .executeAsOneOrNull()
                    ?.toDomain()
            }
        }

    override suspend fun listByGroup(groupId: AccountGroupId): AppResult<List<Account>> =
        withContext(dispatchers.io) {
            runDatabaseCall("account.listByGroup") {
                database.accountQueries
                    .selectAccountsByGroup(accountGroupId = groupId.value)
                    .executeAsList()
                    .map { row -> row.toDomain() }
            }
        }

    override suspend fun listAll(): AppResult<List<Account>> =
        withContext(dispatchers.io) {
            runDatabaseCall("account.listAll") {
                database.accountQueries
                    .selectAllAccountsOrdered()
                    .executeAsList()
                    .map { row -> row.toDomain() }
            }
        }
}

/**
 * Authoritative read/write SQLDelight adapter for household accounts.
 * Must only be wired on the authoritative Android writer platform.
 */
class SqlDelightAccountRepository(
    driver: SqlDriver,
    private val dispatchers: AppDispatchers,
) : AccountRepository {
    private val database: HouseholdDatabase = HouseholdDatabase(driver)
    private val readDelegate: SqlDelightAccountReadRepository =
        SqlDelightAccountReadRepository(driver = driver, dispatchers = dispatchers)

    override suspend fun get(id: AccountId): AppResult<Account?> = readDelegate.get(id)

    override suspend fun listByGroup(groupId: AccountGroupId): AppResult<List<Account>> =
        readDelegate.listByGroup(groupId)

    override suspend fun listAll(): AppResult<List<Account>> = readDelegate.listAll()

    override suspend fun insert(account: Account): AppResult<Unit> =
        withContext(dispatchers.io) {
            runAccountWriteCallWithResult(
                operation = "account.insert",
                accountId = account.id,
            ) {
                database.transactionWithResult {
                    val group =
                        database.accountGroupQueries
                            .selectAccountGroupById(accountGroupId = account.groupId.value)
                            .executeAsOneOrNull()
                            ?: rollback(
                                AppResult.Failure(
                                    AppError.NotFound(
                                        entityKind = "AccountGroup",
                                        identifier = account.groupId.value,
                                        message = "Account group '${account.groupId.value}' does not exist.",
                                    ),
                                ),
                            )
                    if (group.lifecycle != "ACTIVE") {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "groupId",
                                    reason = ValidationReason.INVALID_STATE,
                                    message = "Cannot create account in archived group '${account.groupId.value}'.",
                                ),
                            ),
                        )
                    }
                    val currency =
                        database.currencyQueries
                            .selectCurrencyById(currencyId = account.currencyId.value)
                            .executeAsOneOrNull()
                            ?: rollback(
                                AppResult.Failure(
                                    AppError.NotFound(
                                        entityKind = "Currency",
                                        identifier = account.currencyId.value,
                                        message = "Currency '${account.currencyId.value}' does not exist.",
                                    ),
                                ),
                            )
                    if (currency.lifecycle != "ACTIVE") {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "currencyId",
                                    reason = ValidationReason.INVALID_STATE,
                                    message =
                                        "Cannot create account with archived currency '${account.currencyId.value}'.",
                                ),
                            ),
                        )
                    }
                    database.accountQueries.insertAccount(
                        accountId = account.id.value,
                        name = account.name,
                        normalizedName = account.normalizedName,
                        accountGroupId = account.groupId.value,
                        currencyId = account.currencyId.value,
                        classification = account.classification.name,
                        behavior = account.behavior.name,
                        sortOrder = account.sortOrder.toLong(),
                        createdAtEpochMs = account.createdAt.value,
                        updatedAtEpochMs = account.updatedAt.value,
                    )
                    AppResult.Success(Unit)
                }
            }
        }

    override suspend fun rename(
        id: AccountId,
        newName: String,
        updatedAt: EpochMillis,
    ): AppResult<Account> =
        Account.normalizeDisplayName(newName).flatMap { canonicalName ->
            val normalizedKey = Account.normalizeComparisonKey(canonicalName)
            withContext(dispatchers.io) {
                runAccountWriteCallWithResult(
                    operation = "account.rename",
                    accountId = id,
                ) {
                    database.transactionWithResult {
                        val existing =
                            database.accountQueries
                                .selectAccountById(accountId = id.value)
                                .executeAsOneOrNull()
                                ?: rollback(
                                    AppResult.Failure(
                                        AppError.NotFound(
                                            entityKind = "Account",
                                            identifier = id.value,
                                            message = "Account '${id.value}' was not found.",
                                        ),
                                    ),
                                )
                        if (updatedAt.value < existing.created_at_epoch_ms) {
                            rollback(
                                AppResult.Failure(
                                    AppError.Validation(
                                        field = "updatedAt",
                                        reason = ValidationReason.INVALID_STATE,
                                        message = "Account updatedAt must not precede createdAt.",
                                    ),
                                ),
                            )
                        }
                        database.accountQueries.renameAccount(
                            name = canonicalName,
                            normalizedName = normalizedKey,
                            updatedAtEpochMs = updatedAt.value,
                            accountId = id.value,
                        )
                        val updatedRow =
                            database.accountQueries
                                .selectAccountById(accountId = id.value)
                                .executeAsOne()
                        AppResult.Success(updatedRow.toDomain())
                    }
                }
            }
        }

    override suspend fun moveToGroup(
        id: AccountId,
        groupId: AccountGroupId,
        updatedAt: EpochMillis,
    ): AppResult<Account> =
        withContext(dispatchers.io) {
            runAccountWriteCallWithResult(
                operation = "account.moveToGroup",
                accountId = id,
            ) {
                database.transactionWithResult {
                    val existing =
                        database.accountQueries
                            .selectAccountById(accountId = id.value)
                            .executeAsOneOrNull()
                            ?: rollback(
                                AppResult.Failure(
                                    AppError.NotFound(
                                        entityKind = "Account",
                                        identifier = id.value,
                                        message = "Account '${id.value}' was not found.",
                                    ),
                                ),
                            )
                    if (updatedAt.value < existing.created_at_epoch_ms) {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "updatedAt",
                                    reason = ValidationReason.INVALID_STATE,
                                    message = "Account updatedAt must not precede createdAt.",
                                ),
                            ),
                        )
                    }
                    val targetGroup =
                        database.accountGroupQueries
                            .selectAccountGroupById(accountGroupId = groupId.value)
                            .executeAsOneOrNull()
                            ?: rollback(
                                AppResult.Failure(
                                    AppError.NotFound(
                                        entityKind = "AccountGroup",
                                        identifier = groupId.value,
                                        message = "Account group '${groupId.value}' does not exist.",
                                    ),
                                ),
                            )
                    if (targetGroup.lifecycle != "ACTIVE") {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "groupId",
                                    reason = ValidationReason.INVALID_STATE,
                                    message = "Cannot move account to archived group '${groupId.value}'.",
                                ),
                            ),
                        )
                    }
                    database.accountQueries.moveAccountToGroup(
                        accountGroupId = groupId.value,
                        updatedAtEpochMs = updatedAt.value,
                        accountId = id.value,
                    )
                    val movedRow =
                        database.accountQueries
                            .selectAccountById(accountId = id.value)
                            .executeAsOne()
                    AppResult.Success(movedRow.toDomain())
                }
            }
        }

    override suspend fun reorder(
        updates: List<AccountOrderUpdate>,
        updatedAt: EpochMillis,
    ): AppResult<Unit> {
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
        return withContext(dispatchers.io) {
            runAccountWriteCallWithResult(
                operation = "account.reorder",
                accountId = null,
            ) {
                database.transactionWithResult {
                    for (update in updates) {
                        val existing =
                            database.accountQueries
                                .selectAccountById(accountId = update.id.value)
                                .executeAsOneOrNull()
                                ?: rollback(
                                    AppResult.Failure(
                                        AppError.NotFound(
                                            entityKind = "Account",
                                            identifier = update.id.value,
                                            message = "Account '${update.id.value}' was not found.",
                                        ),
                                    ),
                                )
                        if (updatedAt.value < existing.created_at_epoch_ms) {
                            rollback(
                                AppResult.Failure(
                                    AppError.Validation(
                                        field = "updatedAt",
                                        reason = ValidationReason.INVALID_STATE,
                                        message = "Account updatedAt must not precede createdAt.",
                                    ),
                                ),
                            )
                        }
                    }
                    for (update in updates) {
                        database.accountQueries.reorderAccount(
                            sortOrder = update.sortOrder.toLong(),
                            updatedAtEpochMs = updatedAt.value,
                            accountId = update.id.value,
                        )
                    }
                    AppResult.Success(Unit)
                }
            }
        }
    }
}

/**
 * Encapsulated read-only session exposing [AccountReadRepository], [AccountGroupReadRepository],
 * and [CurrencyReadRepository] without leaking SQLDelight types.
 */
class AccountReadSession internal constructor(
    private val driver: SqlDriver,
    val accounts: AccountReadRepository,
    val accountGroups: AccountGroupReadRepository,
    val currencies: CurrencyReadRepository,
) : AutoCloseable {
    override fun close() {
        driver.close()
    }
}

/**
 * Encapsulated authoritative read/write session exposing [AccountRepository], parent repositories,
 * and explicit account use cases without leaking SQLDelight types.
 */
class AccountWriteSession internal constructor(
    private val driver: SqlDriver,
    val accounts: AccountRepository,
    val accountGroups: AccountGroupRepository,
    val currencies: CurrencyRepository,
    idGenerator: IdGenerator,
    clock: HouseholdClock,
) : AutoCloseable {
    val createAccount: CreateAccountUseCase =
        CreateAccountUseCase(
            accounts = accounts,
            accountGroups = accountGroups,
            currencies = currencies,
            idGenerator = idGenerator,
            clock = clock,
        )

    val renameAccount: RenameAccountUseCase =
        RenameAccountUseCase(
            accounts = accounts,
            clock = clock,
        )

    val moveAccountToGroup: MoveAccountToGroupUseCase =
        MoveAccountToGroupUseCase(
            accounts = accounts,
            accountGroups = accountGroups,
            clock = clock,
        )

    val reorderAccounts: ReorderAccountsUseCase =
        ReorderAccountsUseCase(
            accounts = accounts,
            clock = clock,
        )

    override fun close() {
        driver.close()
    }
}

fun openAccountReadSession(
    driverFactory: HouseholdReadOnlyDriverFactory,
    databasePath: String,
    dispatchers: AppDispatchers,
): AppResult<AccountReadSession> =
    driverFactory
        .openReadOnlyDriver(kind = DatabaseKind.HOUSEHOLD, databasePath = databasePath)
        .map { driver ->
            AccountReadSession(
                driver = driver,
                accounts = SqlDelightAccountReadRepository(driver = driver, dispatchers = dispatchers),
                accountGroups = SqlDelightAccountGroupReadRepository(driver = driver, dispatchers = dispatchers),
                currencies = SqlDelightCurrencyReadRepository(driver = driver, dispatchers = dispatchers),
            )
        }

fun openAccountWriteSession(
    driverFactory: HouseholdReadWriteDriverFactory,
    dispatchers: AppDispatchers,
    idGenerator: IdGenerator,
    clock: HouseholdClock,
): AppResult<AccountWriteSession> =
    driverFactory
        .openReadWriteDriver(kind = DatabaseKind.HOUSEHOLD)
        .map { driver ->
            AccountWriteSession(
                driver = driver,
                accounts = SqlDelightAccountRepository(driver = driver, dispatchers = dispatchers),
                accountGroups = SqlDelightAccountGroupRepository(driver = driver, dispatchers = dispatchers),
                currencies =
                    SqlDelightCurrencyRepository(
                        driver = driver,
                        dispatchers = dispatchers,
                        clock = clock,
                    ),
                idGenerator = idGenerator,
                clock = clock,
            )
        }

private inline fun <T> runAccountWriteCallWithResult(
    operation: String,
    accountId: AccountId?,
    block: () -> AppResult<T>,
): AppResult<T> =
    try {
        block()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (throwable: Throwable) {
        val message = throwable.message.orEmpty()
        when {
            message.contains("READONLY", ignoreCase = true) ||
                message.contains("read-only", ignoreCase = true) ||
                message.contains("readonly", ignoreCase = true) -> {
                AppResult.Failure(
                    AppError.ReadOnlyViolation(
                        message = "Database rejected write during '$operation': read-only mode enforced.",
                    ),
                )
            }

            message.contains("UNIQUE", ignoreCase = true) -> {
                val detail =
                    if (accountId != null) {
                        "Account id '${accountId.value}' already exists."
                    } else {
                        "Account uniqueness constraint violated during '$operation'."
                    }
                AppResult.Failure(
                    AppError.Conflict(
                        reason = "duplicate_account_id",
                        message = detail,
                    ),
                )
            }

            message.contains("FOREIGN KEY", ignoreCase = true) -> {
                AppResult.Failure(
                    AppError.Validation(
                        field = "account",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Referenced account group or currency does not exist during '$operation'.",
                    ),
                )
            }

            message.contains("CHECK", ignoreCase = true) -> {
                AppResult.Failure(
                    AppError.Validation(
                        field = "account",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Account constraint violated during '$operation'.",
                    ),
                )
            }

            else -> {
                AppResult.Failure(
                    AppError.StorageFailure(
                        operation = operation,
                        message = message.ifBlank { "Database operation '$operation' failed." },
                    ),
                )
            }
        }
    }

private fun AccountRow.toDomain(): Account {
    val parsedId =
        when (val result = AccountId.parse(account_id)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException("Corrupt account_id in database: ${result.error.message}")
        }
    val parsedGroupId =
        when (val result = AccountGroupId.parse(account_group_id)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException("Corrupt account_group_id in account table: ${result.error.message}")
        }
    val parsedCurrencyId =
        when (val result = CurrencyId.parse(currency_id)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException("Corrupt currency_id in account table: ${result.error.message}")
        }
    val parsedSortOrder =
        if (sort_order in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) {
            sort_order.toInt()
        } else {
            throw IllegalStateException("Corrupt sort_order in account table: $sort_order")
        }

    val parsedProfile =
        when (val result = AccountFinancialProfile.parse(classification, behavior)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException(
                    "Corrupt account classification/behavior in database: ${result.error.message}",
                )
        }

    return when (
        val created =
            Account.create(
                id = parsedId,
                name = name,
                groupId = parsedGroupId,
                currencyId = parsedCurrencyId,
                classification = parsedProfile.classification,
                behavior = parsedProfile.behavior,
                sortOrder = parsedSortOrder,
                createdAt = EpochMillis(created_at_epoch_ms),
                updatedAt = EpochMillis(updated_at_epoch_ms),
            )
    ) {
        is AppResult.Success -> created.value
        is AppResult.Failure ->
            throw IllegalStateException("Corrupt account row in database: ${created.error.message}")
    }
}
