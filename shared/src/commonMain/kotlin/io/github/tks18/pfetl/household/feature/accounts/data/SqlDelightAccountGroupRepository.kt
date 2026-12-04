package io.github.tks18.pfetl.household.feature.accounts.data

import app.cash.sqldelight.db.SqlDriver
import io.github.tks18.pfetl.household.feature.accounts.application.ArchiveAccountGroupUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.CreateAccountGroupUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.RenameAccountGroupUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.ReorderAccountGroupsUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountGroupOrderUpdate
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountGroupReadRepository
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountGroupRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroup
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupLifecycle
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
import io.github.tks18.pfetl.household.infrastructure.database.household.Account_group as AccountGroupRow

/**
 * Read-only SQLDelight adapter for organizational account groups.
 * Generated SQLDelight row types never escape this adapter.
 */
class SqlDelightAccountGroupReadRepository(
    driver: SqlDriver,
    private val dispatchers: AppDispatchers,
) : AccountGroupReadRepository {
    private val database: HouseholdDatabase = HouseholdDatabase(driver)

    override suspend fun get(id: AccountGroupId): AppResult<AccountGroup?> =
        withContext(dispatchers.io) {
            runDatabaseCall("accountGroup.get") {
                database.accountGroupQueries
                    .selectAccountGroupById(accountGroupId = id.value)
                    .executeAsOneOrNull()
                    ?.toDomain()
            }
        }

    override suspend fun listActive(): AppResult<List<AccountGroup>> =
        withContext(dispatchers.io) {
            runDatabaseCall("accountGroup.listActive") {
                database.accountGroupQueries
                    .selectActiveAccountGroupsOrdered()
                    .executeAsList()
                    .map { row -> row.toDomain() }
            }
        }

    override suspend fun listAll(): AppResult<List<AccountGroup>> =
        withContext(dispatchers.io) {
            runDatabaseCall("accountGroup.listAll") {
                database.accountGroupQueries
                    .selectAllAccountGroupsOrdered()
                    .executeAsList()
                    .map { row -> row.toDomain() }
            }
        }
}

/**
 * Authoritative read/write SQLDelight adapter for organizational account groups.
 * Must only be wired on the authoritative Android writer platform.
 */
class SqlDelightAccountGroupRepository(
    driver: SqlDriver,
    private val dispatchers: AppDispatchers,
) : AccountGroupRepository {
    private val database: HouseholdDatabase = HouseholdDatabase(driver)
    private val readDelegate: SqlDelightAccountGroupReadRepository =
        SqlDelightAccountGroupReadRepository(driver = driver, dispatchers = dispatchers)

    override suspend fun get(id: AccountGroupId): AppResult<AccountGroup?> = readDelegate.get(id)

    override suspend fun listActive(): AppResult<List<AccountGroup>> = readDelegate.listActive()

    override suspend fun listAll(): AppResult<List<AccountGroup>> = readDelegate.listAll()

    override suspend fun insert(group: AccountGroup): AppResult<Unit> =
        withContext(dispatchers.io) {
            runAccountGroupWriteCallWithResult(
                operation = "accountGroup.insert",
                groupId = group.id,
                groupName = group.name,
            ) {
                database.accountGroupQueries.insertAccountGroup(
                    accountGroupId = group.id.value,
                    name = group.name,
                    normalizedName = group.normalizedName,
                    sortOrder = group.sortOrder.toLong(),
                    lifecycle = group.lifecycle.toDatabaseToken(),
                    createdAtEpochMs = group.createdAt.value,
                    updatedAtEpochMs = group.updatedAt.value,
                )
                AppResult.Success(Unit)
            }
        }

    override suspend fun rename(
        id: AccountGroupId,
        newName: String,
        updatedAt: EpochMillis,
    ): AppResult<AccountGroup> =
        AccountGroup.normalizeDisplayName(newName).flatMap { canonicalName ->
            val normalizedKey = AccountGroup.normalizeComparisonKey(canonicalName)
            withContext(dispatchers.io) {
                runAccountGroupWriteCallWithResult(
                    operation = "accountGroup.rename",
                    groupId = id,
                    groupName = canonicalName,
                ) {
                    database.transactionWithResult {
                        val existing =
                            database.accountGroupQueries
                                .selectAccountGroupById(accountGroupId = id.value)
                                .executeAsOneOrNull()
                                ?: rollback(
                                    AppResult.Failure(
                                        AppError.NotFound(
                                            entityKind = "AccountGroup",
                                            identifier = id.value,
                                            message = "Account group '${id.value}' was not found.",
                                        ),
                                    ),
                                )
                        if (updatedAt.value < existing.created_at_epoch_ms) {
                            rollback(
                                AppResult.Failure(
                                    AppError.Validation(
                                        field = "updatedAt",
                                        reason = ValidationReason.INVALID_STATE,
                                        message = "Account group updatedAt must not precede createdAt.",
                                    ),
                                ),
                            )
                        }
                        database.accountGroupQueries.renameAccountGroup(
                            name = canonicalName,
                            normalizedName = normalizedKey,
                            updatedAtEpochMs = updatedAt.value,
                            accountGroupId = id.value,
                        )
                        val updatedRow =
                            database.accountGroupQueries
                                .selectAccountGroupById(accountGroupId = id.value)
                                .executeAsOne()
                        AppResult.Success(updatedRow.toDomain())
                    }
                }
            }
        }

    override suspend fun reorder(
        updates: List<AccountGroupOrderUpdate>,
        updatedAt: EpochMillis,
    ): AppResult<Unit> {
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
        return withContext(dispatchers.io) {
            runAccountGroupWriteCallWithResult(
                operation = "accountGroup.reorder",
                groupId = null,
                groupName = null,
            ) {
                database.transactionWithResult {
                    for (update in updates) {
                        val existing =
                            database.accountGroupQueries
                                .selectAccountGroupById(accountGroupId = update.id.value)
                                .executeAsOneOrNull()
                                ?: rollback(
                                    AppResult.Failure(
                                        AppError.NotFound(
                                            entityKind = "AccountGroup",
                                            identifier = update.id.value,
                                            message = "Account group '${update.id.value}' was not found.",
                                        ),
                                    ),
                                )
                        if (updatedAt.value < existing.created_at_epoch_ms) {
                            rollback(
                                AppResult.Failure(
                                    AppError.Validation(
                                        field = "updatedAt",
                                        reason = ValidationReason.INVALID_STATE,
                                        message = "Account group updatedAt must not precede createdAt.",
                                    ),
                                ),
                            )
                        }
                    }
                    for (update in updates) {
                        database.accountGroupQueries.reorderAccountGroup(
                            sortOrder = update.sortOrder.toLong(),
                            updatedAtEpochMs = updatedAt.value,
                            accountGroupId = update.id.value,
                        )
                    }
                    AppResult.Success(Unit)
                }
            }
        }
    }

    override suspend fun archive(
        id: AccountGroupId,
        updatedAt: EpochMillis,
    ): AppResult<AccountGroup> =
        withContext(dispatchers.io) {
            runAccountGroupWriteCallWithResult(
                operation = "accountGroup.archive",
                groupId = id,
                groupName = null,
            ) {
                database.transactionWithResult {
                    val existing =
                        database.accountGroupQueries
                            .selectAccountGroupById(accountGroupId = id.value)
                            .executeAsOneOrNull()
                            ?: rollback(
                                AppResult.Failure(
                                    AppError.NotFound(
                                        entityKind = "AccountGroup",
                                        identifier = id.value,
                                        message = "Account group '${id.value}' was not found.",
                                    ),
                                ),
                            )
                    if (updatedAt.value < existing.created_at_epoch_ms) {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "updatedAt",
                                    reason = ValidationReason.INVALID_STATE,
                                    message = "Account group updatedAt must not precede createdAt.",
                                ),
                            ),
                        )
                    }
                    database.accountGroupQueries.archiveAccountGroup(
                        updatedAtEpochMs = updatedAt.value,
                        accountGroupId = id.value,
                    )
                    val archivedRow =
                        database.accountGroupQueries
                            .selectAccountGroupById(accountGroupId = id.value)
                            .executeAsOne()
                    AppResult.Success(archivedRow.toDomain())
                }
            }
        }
}

/**
 * Encapsulated read-only session exposing [AccountGroupReadRepository] without leaking SQLDelight types.
 */
class AccountGroupReadSession internal constructor(
    private val driver: SqlDriver,
    val accountGroups: AccountGroupReadRepository,
) : AutoCloseable {
    override fun close() {
        driver.close()
    }
}

/**
 * Encapsulated authoritative read/write session exposing [AccountGroupRepository] and explicit use cases
 * without leaking SQLDelight types.
 */
class AccountGroupWriteSession internal constructor(
    private val driver: SqlDriver,
    val accountGroups: AccountGroupRepository,
    idGenerator: IdGenerator,
    clock: HouseholdClock,
) : AutoCloseable {
    val createAccountGroup: CreateAccountGroupUseCase =
        CreateAccountGroupUseCase(
            accountGroups = accountGroups,
            idGenerator = idGenerator,
            clock = clock,
        )

    val renameAccountGroup: RenameAccountGroupUseCase =
        RenameAccountGroupUseCase(
            accountGroups = accountGroups,
            clock = clock,
        )

    val reorderAccountGroups: ReorderAccountGroupsUseCase =
        ReorderAccountGroupsUseCase(
            accountGroups = accountGroups,
            clock = clock,
        )

    val archiveAccountGroup: ArchiveAccountGroupUseCase =
        ArchiveAccountGroupUseCase(
            accountGroups = accountGroups,
            clock = clock,
        )

    override fun close() {
        driver.close()
    }
}

fun openAccountGroupReadSession(
    driverFactory: HouseholdReadOnlyDriverFactory,
    databasePath: String,
    dispatchers: AppDispatchers,
): AppResult<AccountGroupReadSession> =
    driverFactory
        .openReadOnlyDriver(kind = DatabaseKind.HOUSEHOLD, databasePath = databasePath)
        .map { driver ->
            AccountGroupReadSession(
                driver = driver,
                accountGroups = SqlDelightAccountGroupReadRepository(driver = driver, dispatchers = dispatchers),
            )
        }

fun openAccountGroupWriteSession(
    driverFactory: HouseholdReadWriteDriverFactory,
    dispatchers: AppDispatchers,
    idGenerator: IdGenerator,
    clock: HouseholdClock,
): AppResult<AccountGroupWriteSession> =
    driverFactory
        .openReadWriteDriver(kind = DatabaseKind.HOUSEHOLD)
        .map { driver ->
            AccountGroupWriteSession(
                driver = driver,
                accountGroups = SqlDelightAccountGroupRepository(driver = driver, dispatchers = dispatchers),
                idGenerator = idGenerator,
                clock = clock,
            )
        }

private inline fun <T> runAccountGroupWriteCallWithResult(
    operation: String,
    groupId: AccountGroupId?,
    groupName: String?,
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
                val isNameConflict =
                    message.contains("normalized_name", ignoreCase = true) ||
                        message.contains("idx_account_group_active_normalized_name", ignoreCase = true)
                val conflictReason =
                    if (isNameConflict) "duplicate_account_group_name" else "duplicate_account_group_id"
                val detail =
                    when {
                        isNameConflict && groupName != null ->
                            "Active account group named '$groupName' already exists."

                        groupId != null ->
                            "Account group id '${groupId.value}' already exists."

                        else -> "Account group uniqueness constraint violated during '$operation'."
                    }
                AppResult.Failure(
                    AppError.Conflict(
                        reason = conflictReason,
                        message = detail,
                    ),
                )
            }

            message.contains("CHECK", ignoreCase = true) -> {
                AppResult.Failure(
                    AppError.Validation(
                        field = "accountGroup",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Account group constraint violated during '$operation'.",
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

private fun AccountGroupRow.toDomain(): AccountGroup {
    val parsedId =
        when (val result = AccountGroupId.parse(account_group_id)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException("Corrupt account_group_id in database: ${result.error.message}")
        }
    val parsedSortOrder =
        if (sort_order in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) {
            sort_order.toInt()
        } else {
            throw IllegalStateException("Corrupt sort_order in account_group table: $sort_order")
        }
    val parsedLifecycle = parseAccountGroupLifecycle(lifecycle)

    return when (
        val created =
            AccountGroup.create(
                id = parsedId,
                name = name,
                sortOrder = parsedSortOrder,
                lifecycle = parsedLifecycle,
                createdAt = EpochMillis(created_at_epoch_ms),
                updatedAt = EpochMillis(updated_at_epoch_ms),
            )
    ) {
        is AppResult.Success -> created.value
        is AppResult.Failure ->
            throw IllegalStateException("Corrupt account_group row in database: ${created.error.message}")
    }
}

private fun parseAccountGroupLifecycle(token: String): AccountGroupLifecycle =
    when (token) {
        "ACTIVE" -> AccountGroupLifecycle.ACTIVE
        "ARCHIVED" -> AccountGroupLifecycle.ARCHIVED
        else -> throw IllegalStateException("Unsupported lifecycle '$token' in account_group table.")
    }

private fun AccountGroupLifecycle.toDatabaseToken(): String =
    when (this) {
        AccountGroupLifecycle.ACTIVE -> "ACTIVE"
        AccountGroupLifecycle.ARCHIVED -> "ARCHIVED"
    }
