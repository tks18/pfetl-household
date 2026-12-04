package io.github.tks18.pfetl.household.feature.transactions.data

import app.cash.sqldelight.db.SqlDriver
import io.github.tks18.pfetl.household.feature.accounts.application.AccountBalanceService
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountRepository
import io.github.tks18.pfetl.household.feature.accounts.data.SqlDelightAccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.data.SqlDelightAccountRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyRepository
import io.github.tks18.pfetl.household.feature.currency.data.SqlDelightCurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.data.SqlDelightCurrencyRepository
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.transactions.application.EditOpeningBalanceUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionReadRepository
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.foundation.concurrency.AppDispatchers
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.map
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.infrastructure.database.DatabaseKind
import io.github.tks18.pfetl.household.infrastructure.database.HouseholdReadOnlyDriverFactory
import io.github.tks18.pfetl.household.infrastructure.database.HouseholdReadWriteDriverFactory
import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase
import io.github.tks18.pfetl.household.infrastructure.database.runDatabaseCall
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import io.github.tks18.pfetl.household.infrastructure.database.household.Transaction_record as TransactionRow

/**
 * Read-only SQLDelight adapter for canonical ledger transactions.
 * Generated SQLDelight row types never escape this adapter.
 */
class SqlDelightTransactionReadRepository(
    driver: SqlDriver,
    private val dispatchers: AppDispatchers,
) : TransactionReadRepository {
    private val database: HouseholdDatabase = HouseholdDatabase(driver)

    override suspend fun get(id: TransactionId): AppResult<TransactionRecord?> =
        withContext(dispatchers.io) {
            runDatabaseCall("transaction.get") {
                database.transactionQueries
                    .selectTransactionById(transactionId = id.value)
                    .executeAsOneOrNull()
                    ?.toDomain()
            }
        }

    override suspend fun getOpeningBalanceByAccount(accountId: AccountId): AppResult<TransactionRecord?> =
        withContext(dispatchers.io) {
            runDatabaseCall("transaction.getOpeningBalanceByAccount") {
                database.transactionQueries
                    .selectOpeningBalanceByAccount(accountId = accountId.value)
                    .executeAsOneOrNull()
                    ?.toDomain()
            }
        }

    override suspend fun selectRawBalanceMinorForAccount(
        accountId: AccountId,
        asOfDate: HouseholdDate?,
    ): AppResult<Long> =
        withContext(dispatchers.io) {
            runDatabaseCall("transaction.selectRawBalanceMinorForAccount") {
                if (asOfDate == null) {
                    database.transactionQueries
                        .selectRawBalanceForAccount(accountId = accountId.value)
                        .executeAsOne()
                } else {
                    database.transactionQueries
                        .selectRawBalanceForAccountAsOf(
                            accountId = accountId.value,
                            financialDate = asOfDate.toIsoString(),
                        ).executeAsOne()
                }
            }
        }

    override suspend fun selectRawBalancesMinorForAccounts(
        accountIds: Set<AccountId>,
        asOfDate: HouseholdDate?,
    ): AppResult<Map<AccountId, Long>> {
        if (accountIds.isEmpty()) {
            return AppResult.Success(emptyMap())
        }
        return withContext(dispatchers.io) {
            runDatabaseCall("transaction.selectRawBalancesMinorForAccounts") {
                val rawIds = accountIds.map { id -> id.value }
                val result = linkedMapOf<AccountId, Long>()
                val asOfIso = asOfDate?.toIsoString()
                for (chunk in rawIds.chunked(SQLITE_IN_BATCH_SIZE)) {
                    if (asOfIso == null) {
                        val rows =
                            database.transactionQueries
                                .selectRawBalancesForAccounts(accountIds = chunk)
                                .executeAsList()
                        for (row in rows) {
                            result[parseAccountIdStrict(row.account_id)] = row.raw_balance_minor
                        }
                    } else {
                        val rows =
                            database.transactionQueries
                                .selectRawBalancesForAccountsAsOf(
                                    accountIds = chunk,
                                    financialDate = asOfIso,
                                ).executeAsList()
                        for (row in rows) {
                            result[parseAccountIdStrict(row.account_id)] = row.raw_balance_minor
                        }
                    }
                }
                result
            }
        }
    }

    override suspend fun selectRawBalancesMinorForAllAccounts(
        asOfDate: HouseholdDate?,
    ): AppResult<Map<AccountId, Long>> =
        withContext(dispatchers.io) {
            runDatabaseCall("transaction.selectRawBalancesMinorForAllAccounts") {
                val result = linkedMapOf<AccountId, Long>()
                if (asOfDate == null) {
                    val rows =
                        database.transactionQueries
                            .selectRawBalancesForAllAccounts()
                            .executeAsList()
                    for (row in rows) {
                        result[parseAccountIdStrict(row.account_id)] = row.raw_balance_minor
                    }
                } else {
                    val rows =
                        database.transactionQueries
                            .selectRawBalancesForAllAccountsAsOf(financialDate = asOfDate.toIsoString())
                            .executeAsList()
                    for (row in rows) {
                        result[parseAccountIdStrict(row.account_id)] = row.raw_balance_minor
                    }
                }
                result
            }
        }

    private companion object {
        const val SQLITE_IN_BATCH_SIZE: Int = 500
    }
}

/**
 * Authoritative read/write SQLDelight adapter for canonical opening-balance ledger records.
 * Must only be wired on the authoritative Android writer platform.
 */
class SqlDelightTransactionRepository(
    driver: SqlDriver,
    private val dispatchers: AppDispatchers,
) : TransactionRepository {
    private val database: HouseholdDatabase = HouseholdDatabase(driver)
    private val readDelegate: SqlDelightTransactionReadRepository =
        SqlDelightTransactionReadRepository(driver = driver, dispatchers = dispatchers)

    override suspend fun get(id: TransactionId): AppResult<TransactionRecord?> = readDelegate.get(id)

    override suspend fun getOpeningBalanceByAccount(accountId: AccountId): AppResult<TransactionRecord?> =
        readDelegate.getOpeningBalanceByAccount(accountId)

    override suspend fun selectRawBalanceMinorForAccount(
        accountId: AccountId,
        asOfDate: HouseholdDate?,
    ): AppResult<Long> = readDelegate.selectRawBalanceMinorForAccount(accountId = accountId, asOfDate = asOfDate)

    override suspend fun selectRawBalancesMinorForAccounts(
        accountIds: Set<AccountId>,
        asOfDate: HouseholdDate?,
    ): AppResult<Map<AccountId, Long>> =
        readDelegate.selectRawBalancesMinorForAccounts(accountIds = accountIds, asOfDate = asOfDate)

    override suspend fun selectRawBalancesMinorForAllAccounts(
        asOfDate: HouseholdDate?,
    ): AppResult<Map<AccountId, Long>> = readDelegate.selectRawBalancesMinorForAllAccounts(asOfDate = asOfDate)

    override suspend fun insertOpeningBalance(record: TransactionRecord): AppResult<Unit> {
        if (record.kind != TransactionKind.OPENING_BALANCE) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "kind",
                    reason = ValidationReason.INVALID_STATE,
                    message = "insertOpeningBalance accepts only OPENING_BALANCE records.",
                ),
            )
        }
        return withContext(dispatchers.io) {
            runTransactionWriteCallWithResult(
                operation = "transaction.insertOpeningBalance",
                transactionId = record.id,
                accountId = record.accountId,
            ) {
                database.transactionWithResult {
                    val account =
                        database.accountQueries
                            .selectAccountById(accountId = record.accountId.value)
                            .executeAsOneOrNull()
                            ?: rollback(
                                AppResult.Failure(
                                    AppError.NotFound(
                                        entityKind = "Account",
                                        identifier = record.accountId.value,
                                        message = "Account '${record.accountId.value}' does not exist.",
                                    ),
                                ),
                            )
                    if (account.lifecycle != "ACTIVE") {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "accountId",
                                    reason = ValidationReason.INVALID_STATE,
                                    message =
                                        "Archived account '${record.accountId.value}' " +
                                            "cannot be used for new financial activity.",
                                ),
                            ),
                        )
                    }
                    if (account.currency_id != record.currencyId.value) {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "currencyId",
                                    reason = ValidationReason.INVALID_STATE,
                                    message =
                                        "Transaction currency '${record.currencyId.value}' " +
                                            "does not match account currency '${account.currency_id}'.",
                                ),
                            ),
                        )
                    }
                    val existingOpening =
                        database.transactionQueries
                            .selectOpeningBalanceByAccount(accountId = record.accountId.value)
                            .executeAsOneOrNull()
                    if (existingOpening != null) {
                        rollback(
                            AppResult.Failure(
                                AppError.Conflict(
                                    reason = "duplicate_opening_balance",
                                    message =
                                        "Account '${record.accountId.value}' already has an opening balance record.",
                                ),
                            ),
                        )
                    }
                    database.transactionQueries.insertOpeningBalance(
                        transactionId = record.id.value,
                        kind = record.kind.toDatabaseToken(),
                        financialDate = record.financialDate.toIsoString(),
                        occurredAtEpochMs = record.occurredAt?.value,
                        accountId = record.accountId.value,
                        currencyId = record.currencyId.value,
                        enteredMinorUnits = record.enteredMinorUnits,
                        accountDeltaMinor = record.accountDeltaMinor,
                        createdAtEpochMs = record.createdAt.value,
                        updatedAtEpochMs = record.updatedAt.value,
                    )
                    AppResult.Success(Unit)
                }
            }
        }
    }

    override suspend fun updateOpeningBalancePreservingId(
        accountId: AccountId,
        expectedTransactionId: TransactionId?,
        financialDate: HouseholdDate,
        occurredAt: EpochMillis?,
        rawBookBalance: MoneyAmount,
        updatedAt: EpochMillis,
    ): AppResult<TransactionRecord> =
        withContext(dispatchers.io) {
            runTransactionWriteCallWithResult(
                operation = "transaction.updateOpeningBalancePreservingId",
                transactionId = expectedTransactionId,
                accountId = accountId,
            ) {
                database.transactionWithResult {
                    val account =
                        database.accountQueries
                            .selectAccountById(accountId = accountId.value)
                            .executeAsOneOrNull()
                            ?: rollback(
                                AppResult.Failure(
                                    AppError.NotFound(
                                        entityKind = "Account",
                                        identifier = accountId.value,
                                        message = "Account '${accountId.value}' does not exist.",
                                    ),
                                ),
                            )
                    if (account.lifecycle != "ACTIVE") {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "accountId",
                                    reason = ValidationReason.INVALID_STATE,
                                    message =
                                        "Archived account '${accountId.value}' " +
                                            "cannot be used for new financial activity.",
                                ),
                            ),
                        )
                    }
                    val currency =
                        database.currencyQueries
                            .selectCurrencyById(currencyId = account.currency_id)
                            .executeAsOneOrNull()
                            ?: rollback(
                                AppResult.Failure(
                                    AppError.NotFound(
                                        entityKind = "Currency",
                                        identifier = account.currency_id,
                                        message = "Currency '${account.currency_id}' does not exist.",
                                    ),
                                ),
                            )
                    if (currency.code != rawBookBalance.currency.value) {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "rawBookBalance",
                                    reason = ValidationReason.INVALID_STATE,
                                    message =
                                        "Opening balance currency '${rawBookBalance.currency.value}' " +
                                            "does not match account currency '${currency.code}'.",
                                ),
                            ),
                        )
                    }
                    val existing =
                        database.transactionQueries
                            .selectOpeningBalanceByAccount(accountId = accountId.value)
                            .executeAsOneOrNull()
                            ?: rollback(
                                AppResult.Failure(
                                    AppError.NotFound(
                                        entityKind = "OpeningBalance",
                                        identifier = expectedTransactionId?.value ?: accountId.value,
                                        message = "No opening balance record exists for account '${accountId.value}'.",
                                    ),
                                ),
                            )
                    if (expectedTransactionId != null && existing.transaction_id != expectedTransactionId.value) {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "transactionId",
                                    reason = ValidationReason.INVALID_STATE,
                                    message =
                                        "Opening balance id '${expectedTransactionId.value}' " +
                                            "does not match account '${accountId.value}'.",
                                ),
                            ),
                        )
                    }
                    if (updatedAt.value < existing.created_at_epoch_ms) {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "updatedAt",
                                    reason = ValidationReason.INVALID_STATE,
                                    message = "Transaction updatedAt must not precede createdAt.",
                                ),
                            ),
                        )
                    }
                    database.transactionQueries.updateOpeningBalancePreservingId(
                        financialDate = financialDate.toIsoString(),
                        occurredAtEpochMs = occurredAt?.value,
                        enteredMinorUnits = rawBookBalance.minorUnits,
                        accountDeltaMinor = rawBookBalance.minorUnits,
                        updatedAtEpochMs = updatedAt.value,
                        transactionId = existing.transaction_id,
                    )
                    val updatedRow =
                        database.transactionQueries
                            .selectTransactionById(transactionId = existing.transaction_id)
                            .executeAsOne()
                    AppResult.Success(updatedRow.toDomain())
                }
            }
        }
}

/**
 * Encapsulated read-only session exposing [TransactionReadRepository], [AccountReadRepository],
 * and [CurrencyReadRepository] without leaking SQLDelight types.
 */
class TransactionReadSession internal constructor(
    private val driver: SqlDriver,
    val transactions: TransactionReadRepository,
    val accounts: AccountReadRepository,
    val currencies: CurrencyReadRepository,
) : AutoCloseable {
    val accountBalances: AccountBalanceService =
        AccountBalanceService(
            accounts = accounts,
            currencies = currencies,
            transactions = transactions,
        )

    override fun close() {
        driver.close()
    }
}

/**
 * Encapsulated authoritative read/write session exposing [TransactionRepository], account/currency ports,
 * [AccountBalanceService], and explicit opening-balance use cases without leaking SQLDelight types.
 */
class TransactionWriteSession internal constructor(
    private val driver: SqlDriver,
    val transactions: TransactionRepository,
    val accounts: AccountRepository,
    val currencies: CurrencyRepository,
    idGenerator: IdGenerator,
    clock: HouseholdClock,
) : AutoCloseable {
    val accountBalances: AccountBalanceService =
        AccountBalanceService(
            accounts = accounts,
            currencies = currencies,
            transactions = transactions,
        )

    val setOpeningBalance: SetOpeningBalanceUseCase =
        SetOpeningBalanceUseCase(
            transactions = transactions,
            accounts = accounts,
            currencies = currencies,
            idGenerator = idGenerator,
            clock = clock,
        )

    val editOpeningBalance: EditOpeningBalanceUseCase =
        EditOpeningBalanceUseCase(
            transactions = transactions,
            accounts = accounts,
            currencies = currencies,
            clock = clock,
        )

    override fun close() {
        driver.close()
    }
}

fun openTransactionReadSession(
    driverFactory: HouseholdReadOnlyDriverFactory,
    databasePath: String,
    dispatchers: AppDispatchers,
): AppResult<TransactionReadSession> =
    driverFactory
        .openReadOnlyDriver(kind = DatabaseKind.HOUSEHOLD, databasePath = databasePath)
        .map { driver ->
            TransactionReadSession(
                driver = driver,
                transactions = SqlDelightTransactionReadRepository(driver = driver, dispatchers = dispatchers),
                accounts = SqlDelightAccountReadRepository(driver = driver, dispatchers = dispatchers),
                currencies = SqlDelightCurrencyReadRepository(driver = driver, dispatchers = dispatchers),
            )
        }

fun openTransactionWriteSession(
    driverFactory: HouseholdReadWriteDriverFactory,
    dispatchers: AppDispatchers,
    idGenerator: IdGenerator,
    clock: HouseholdClock,
): AppResult<TransactionWriteSession> =
    driverFactory
        .openReadWriteDriver(kind = DatabaseKind.HOUSEHOLD)
        .map { driver ->
            TransactionWriteSession(
                driver = driver,
                transactions = SqlDelightTransactionRepository(driver = driver, dispatchers = dispatchers),
                accounts = SqlDelightAccountRepository(driver = driver, dispatchers = dispatchers),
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

private inline fun <T> runTransactionWriteCallWithResult(
    operation: String,
    transactionId: TransactionId?,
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
                val isOpeningUniqueness =
                    message.contains("idx_transaction_one_opening_per_account", ignoreCase = true) ||
                        message.contains("account_id", ignoreCase = true)
                val reason =
                    if (isOpeningUniqueness) "duplicate_opening_balance" else "duplicate_transaction_id"
                val detail =
                    when {
                        isOpeningUniqueness && accountId != null ->
                            "Account '${accountId.value}' already has an opening balance record."

                        transactionId != null ->
                            "Transaction id '${transactionId.value}' already exists."

                        else -> "Transaction uniqueness constraint violated during '$operation'."
                    }
                AppResult.Failure(
                    AppError.Conflict(
                        reason = reason,
                        message = detail,
                    ),
                )
            }

            message.contains("FOREIGN KEY", ignoreCase = true) -> {
                AppResult.Failure(
                    AppError.Validation(
                        field = "transaction",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Referenced account or currency does not exist during '$operation'.",
                    ),
                )
            }

            message.contains("CHECK", ignoreCase = true) -> {
                AppResult.Failure(
                    AppError.Validation(
                        field = "transaction",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Transaction constraint violated during '$operation'.",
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

private fun TransactionRow.toDomain(): TransactionRecord {
    val parsedId =
        when (val result = TransactionId.parse(transaction_id)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException("Corrupt transaction_id in database: ${result.error.message}")
        }
    val parsedKind = parseTransactionKind(kind)
    val parsedDate =
        when (val result = HouseholdDate.parse(financial_date)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException("Corrupt financial_date in transaction_record: ${result.error.message}")
        }
    val parsedAccountId =
        when (val result = AccountId.parse(account_id)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException("Corrupt account_id in transaction_record: ${result.error.message}")
        }
    val parsedCurrencyId =
        when (val result = CurrencyId.parse(currency_id)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException("Corrupt currency_id in transaction_record: ${result.error.message}")
        }
    val createdAt = EpochMillis(created_at_epoch_ms)
    val updatedAt = EpochMillis(updated_at_epoch_ms)
    if (updatedAt < createdAt) {
        throw IllegalStateException(
            "Corrupt transaction_record timestamps: updated_at_epoch_ms ($updated_at_epoch_ms) " +
                "< created_at_epoch_ms ($created_at_epoch_ms)",
        )
    }
    if (parsedKind == TransactionKind.OPENING_BALANCE && entered_minor_units != account_delta_minor) {
        throw IllegalStateException(
            "Corrupt OPENING_BALANCE row in transaction_record: " +
                "entered_minor_units ($entered_minor_units) != account_delta_minor ($account_delta_minor)",
        )
    }
    return TransactionRecord(
        id = parsedId,
        kind = parsedKind,
        financialDate = parsedDate,
        occurredAt = occurred_at_epoch_ms?.let(::EpochMillis),
        accountId = parsedAccountId,
        currencyId = parsedCurrencyId,
        enteredMinorUnits = entered_minor_units,
        accountDeltaMinor = account_delta_minor,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}

private fun parseTransactionKind(token: String): TransactionKind =
    when (token) {
        "OPENING_BALANCE" -> TransactionKind.OPENING_BALANCE
        else -> throw IllegalStateException("Unsupported TransactionKind '$token' in transaction_record table.")
    }

private fun TransactionKind.toDatabaseToken(): String =
    when (this) {
        TransactionKind.OPENING_BALANCE -> "OPENING_BALANCE"
    }

private fun parseAccountIdStrict(raw: String): AccountId =
    when (val result = AccountId.parse(raw)) {
        is AppResult.Success -> result.value
        is AppResult.Failure ->
            throw IllegalStateException("Corrupt account_id in transaction_record aggregate: ${result.error.message}")
    }
