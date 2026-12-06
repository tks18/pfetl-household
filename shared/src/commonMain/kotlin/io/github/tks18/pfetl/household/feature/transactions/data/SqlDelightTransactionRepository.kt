package io.github.tks18.pfetl.household.feature.transactions.data

import app.cash.sqldelight.db.SqlDriver
import io.github.tks18.pfetl.household.feature.accounts.application.AccountBalanceService
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountRepository
import io.github.tks18.pfetl.household.feature.accounts.data.SqlDelightAccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.data.SqlDelightAccountRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryReadRepository
import io.github.tks18.pfetl.household.feature.categories.data.SqlDelightCategoryReadRepository
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyRepository
import io.github.tks18.pfetl.household.feature.currency.data.SqlDelightCurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.data.SqlDelightCurrencyRepository
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.RateDirection
import io.github.tks18.pfetl.household.feature.transactions.application.CreateExpenseUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.CreateIncomeUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.EditOpeningBalanceUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.TransferService
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionReadRepository
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionRepository
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransferExpensePolicyRepository
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransferExpenseReporting
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransferRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedCategorizedTransaction
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeDerivation
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeFact
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.concurrency.AppDispatchers
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactArithmetic
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.ExactRoundingMode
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
import io.github.tks18.pfetl.household.infrastructure.database.household.SelectTransactionExchangeFactById
import io.github.tks18.pfetl.household.infrastructure.database.household.TransactionExchangeFactQueries
import io.github.tks18.pfetl.household.infrastructure.database.household.TransactionQueries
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

    override suspend fun getExchangeFact(id: TransactionId): AppResult<TransactionExchangeFact?> =
        withContext(dispatchers.io) {
            runDatabaseCall("transaction.getExchangeFact") {
                database.transactionExchangeFactQueries
                    .selectTransactionExchangeFactById(transactionId = id.value)
                    .executeAsOneOrNull()
                    ?.toDomain()
            }
        }

    override suspend fun getWithExchangeFact(id: TransactionId): AppResult<PersistedCategorizedTransaction?> =
        withContext(dispatchers.io) {
            runDatabaseCall("transaction.getWithExchangeFact") {
                database.transactionWithResult {
                    val record =
                        database.transactionQueries
                            .selectTransactionById(transactionId = id.value)
                            .executeAsOneOrNull()
                            ?.toDomain()
                            ?: return@transactionWithResult null
                    val fact =
                        database.transactionExchangeFactQueries
                            .selectTransactionExchangeFactById(transactionId = id.value)
                            .executeAsOneOrNull()
                            ?.toDomain()
                    PersistedCategorizedTransaction(record = record, exchangeFact = fact)
                }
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

    override suspend fun getExchangeFact(id: TransactionId): AppResult<TransactionExchangeFact?> =
        readDelegate.getExchangeFact(id)

    override suspend fun getWithExchangeFact(id: TransactionId): AppResult<PersistedCategorizedTransaction?> =
        readDelegate.getWithExchangeFact(id)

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

    override suspend fun insert(record: TransactionRecord): AppResult<Unit> =
        insertWithExchangeFact(record = record, exchangeFact = null)

    override suspend fun insertWithExchangeFact(
        record: TransactionRecord,
        exchangeFact: TransactionExchangeFact?,
    ): AppResult<Unit> =
        withContext(dispatchers.io) {
            if (record.kind.isTransfer) return@withContext transferLegMutationFailure()
            validateRecordAndExchangeFactPairing(record, exchangeFact)?.let { return@withContext it }
            runTransactionWriteCallWithResult(
                operation =
                    if (exchangeFact == null) {
                        "transaction.insert"
                    } else {
                        "transaction.insertWithExchangeFact"
                    },
                transactionId = record.id,
                accountId = record.accountId,
            ) {
                database.transactionWithResult {
                    database.transactionQueries.insertRecord(record)
                    if (exchangeFact != null) {
                        database.transactionExchangeFactQueries.insertExchangeFactRecord(exchangeFact)
                    }
                    AppResult.Success(Unit)
                }
            }
        }

    override suspend fun update(record: TransactionRecord): AppResult<TransactionRecord> =
        withContext(dispatchers.io) {
            runTransactionWriteCallWithResult(
                operation = "transaction.update",
                transactionId = record.id,
                accountId = record.accountId,
            ) {
                database.transactionWithResult {
                    val existing =
                        database.transactionQueries
                            .selectTransactionById(transactionId = record.id.value)
                            .executeAsOneOrNull()
                            ?: rollback(
                                AppResult.Failure(
                                    AppError.NotFound(
                                        entityKind = "Transaction",
                                        identifier = record.id.value,
                                        message = "Transaction '${record.id.value}' does not exist.",
                                    ),
                                ),
                            )
                    if (existing.transfer_pair_id != null ||
                        record.kind.isTransfer ||
                        database.transferFeeQueries.isTransferFee(record.id.value).executeAsOne()
                    ) {
                        rollback(transferLegMutationFailure())
                    }
                    if (existing.status != "POSTED") {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "status",
                                    reason = ValidationReason.INVALID_STATE,
                                    message = "VOIDED transaction '${record.id.value}' cannot be updated.",
                                ),
                            ),
                        )
                    }
                    if (record.status != TransactionStatus.POSTED) {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "status",
                                    reason = ValidationReason.INVALID_STATE,
                                    message = "Use void() to transition transaction '${record.id.value}' to VOIDED.",
                                ),
                            ),
                        )
                    }
                    if (existing.kind != record.kind.toDatabaseToken()) {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "kind",
                                    reason = ValidationReason.INVALID_STATE,
                                    message = "Transaction kind '${existing.kind}' cannot be changed during update.",
                                ),
                            ),
                        )
                    }
                    if (record.updatedAt.value < existing.created_at_epoch_ms) {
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
                    database.transactionQueries.updateTransaction(
                        financialDate = record.financialDate.toIsoString(),
                        occurredAtEpochMs = record.occurredAt?.value,
                        accountId = record.accountId.value,
                        currencyId = record.currencyId.value,
                        categoryId = record.categoryId?.value,
                        enteredMinorUnits = record.enteredMinorUnits,
                        accountDeltaMinor = record.accountDeltaMinor,
                        updatedAtEpochMs = record.updatedAt.value,
                        transactionId = record.id.value,
                    )
                    val updatedRow =
                        database.transactionQueries
                            .selectTransactionById(transactionId = record.id.value)
                            .executeAsOne()
                    AppResult.Success(updatedRow.toDomain())
                }
            }
        }

    override suspend fun updateWithExchangeFact(
        record: TransactionRecord,
        exchangeFact: TransactionExchangeFact?,
    ): AppResult<PersistedCategorizedTransaction> =
        withContext(dispatchers.io) {
            if (record.kind.isTransfer) return@withContext transferLegMutationFailure()
            validateRecordAndExchangeFactPairing(record, exchangeFact)?.let { return@withContext it }
            runTransactionWriteCallWithResult(
                operation = "transaction.updateWithExchangeFact",
                transactionId = record.id,
                accountId = record.accountId,
            ) {
                database.transactionWithResult {
                    val existing =
                        database.transactionQueries
                            .selectTransactionById(transactionId = record.id.value)
                            .executeAsOneOrNull()
                            ?: rollback(
                                AppResult.Failure(
                                    AppError.NotFound(
                                        entityKind = "Transaction",
                                        identifier = record.id.value,
                                        message = "Transaction '${record.id.value}' does not exist.",
                                    ),
                                ),
                            )
                    if (existing.transfer_pair_id != null ||
                        record.kind.isTransfer ||
                        database.transferFeeQueries.isTransferFee(record.id.value).executeAsOne()
                    ) {
                        rollback(transferLegMutationFailure())
                    }
                    if (existing.status != "POSTED") {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "status",
                                    reason = ValidationReason.INVALID_STATE,
                                    message = "VOIDED transaction '${record.id.value}' cannot be updated.",
                                ),
                            ),
                        )
                    }
                    if (record.status != TransactionStatus.POSTED) {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "status",
                                    reason = ValidationReason.INVALID_STATE,
                                    message = "Use void() to transition transaction '${record.id.value}' to VOIDED.",
                                ),
                            ),
                        )
                    }
                    if (existing.kind != record.kind.toDatabaseToken()) {
                        rollback(
                            AppResult.Failure(
                                AppError.Validation(
                                    field = "kind",
                                    reason = ValidationReason.INVALID_STATE,
                                    message = "Transaction kind '${existing.kind}' cannot be changed during update.",
                                ),
                            ),
                        )
                    }
                    if (record.updatedAt.value < existing.created_at_epoch_ms) {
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
                    database.transactionExchangeFactQueries.clearTransactionExchangeFactById(record.id.value)
                    database.transactionQueries.updateTransaction(
                        financialDate = record.financialDate.toIsoString(),
                        occurredAtEpochMs = record.occurredAt?.value,
                        accountId = record.accountId.value,
                        currencyId = record.currencyId.value,
                        categoryId = record.categoryId?.value,
                        enteredMinorUnits = record.enteredMinorUnits,
                        accountDeltaMinor = record.accountDeltaMinor,
                        updatedAtEpochMs = record.updatedAt.value,
                        transactionId = record.id.value,
                    )
                    if (exchangeFact != null) {
                        database.transactionExchangeFactQueries.insertExchangeFactRecord(exchangeFact)
                    }
                    val updatedRow =
                        database.transactionQueries
                            .selectTransactionById(transactionId = record.id.value)
                            .executeAsOne()
                    val persistedFact =
                        database.transactionExchangeFactQueries
                            .selectTransactionExchangeFactById(transactionId = record.id.value)
                            .executeAsOneOrNull()
                            ?.toDomain()
                    AppResult.Success(
                        PersistedCategorizedTransaction(
                            record = updatedRow.toDomain(),
                            exchangeFact = persistedFact,
                        ),
                    )
                }
            }
        }

    override suspend fun void(
        id: TransactionId,
        voidedAt: EpochMillis,
    ): AppResult<TransactionRecord> =
        withContext(dispatchers.io) {
            runTransactionWriteCallWithResult(
                operation = "transaction.void",
                transactionId = id,
                accountId = null,
            ) {
                database.transactionWithResult {
                    val existingRow =
                        database.transactionQueries
                            .selectTransactionById(transactionId = id.value)
                            .executeAsOneOrNull()
                            ?: rollback(
                                AppResult.Failure(
                                    AppError.NotFound(
                                        entityKind = "Transaction",
                                        identifier = id.value,
                                        message = "Transaction '${id.value}' does not exist.",
                                    ),
                                ),
                            )
                    if (existingRow.transfer_pair_id != null ||
                        database.transferFeeQueries.isTransferFee(id.value).executeAsOne()
                    ) {
                        rollback(transferLegMutationFailure())
                    }
                    val voidedDomain =
                        when (val result = existingRow.toDomain().markVoided(voidedAt)) {
                            is AppResult.Success -> result.value
                            is AppResult.Failure -> rollback(result)
                        }
                    database.transactionQueries.voidTransaction(
                        voidedAtEpochMs = voidedDomain.voidedAt?.value,
                        updatedAtEpochMs = voidedDomain.updatedAt.value,
                        transactionId = id.value,
                    )
                    val updatedRow =
                        database.transactionQueries
                            .selectTransactionById(transactionId = id.value)
                            .executeAsOne()
                    AppResult.Success(updatedRow.toDomain())
                }
            }
        }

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
        if (record.status != TransactionStatus.POSTED) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "status",
                    reason = ValidationReason.INVALID_STATE,
                    message = "insertOpeningBalance accepts only POSTED records.",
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
                        status = record.status.toDatabaseToken(),
                        financialDate = record.financialDate.toIsoString(),
                        occurredAtEpochMs = record.occurredAt?.value,
                        accountId = record.accountId.value,
                        currencyId = record.currencyId.value,
                        categoryId = null,
                        enteredMinorUnits = record.enteredMinorUnits,
                        accountDeltaMinor = record.accountDeltaMinor,
                        createdAtEpochMs = record.createdAt.value,
                        updatedAtEpochMs = record.updatedAt.value,
                        voidedAtEpochMs = null,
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
    val transferExpenseReporting: TransferExpenseReporting,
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
 * Encapsulated authoritative read/write session exposing [TransactionRepository], account/currency/category ports,
 * [AccountBalanceService], opening-balance use cases, and income persistence without leaking SQLDelight types.
 */
class TransactionWriteSession internal constructor(
    private val driver: SqlDriver,
    val transactions: TransactionRepository,
    val transfers: TransferRepository,
    val transferExpenseReporting: TransferExpensePolicyRepository,
    val accounts: AccountRepository,
    val currencies: CurrencyRepository,
    val categories: CategoryReadRepository,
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

    val createIncome: CreateIncomeUseCase =
        CreateIncomeUseCase(
            transactions = transactions,
            accounts = accounts,
            currencies = currencies,
            categories = categories,
            idGenerator = idGenerator,
            clock = clock,
        )

    val createExpense: CreateExpenseUseCase =
        CreateExpenseUseCase(
            transactions = transactions,
            accounts = accounts,
            currencies = currencies,
            categories = categories,
            idGenerator = idGenerator,
            clock = clock,
        )

    val transferService: TransferService =
        TransferService(
            transfers = transfers,
            accounts = accounts,
            currencies = currencies,
            idGenerator = idGenerator,
            clock = clock,
            getCategory = categories::get,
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
                transferExpenseReporting = SqlDelightTransferExpenseReporting(driver, dispatchers),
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
                transfers = SqlDelightTransferRepository(driver = driver, dispatchers = dispatchers),
                transferExpenseReporting = SqlDelightTransferExpensePolicyRepository(driver, dispatchers),
                accounts = SqlDelightAccountRepository(driver = driver, dispatchers = dispatchers),
                currencies =
                    SqlDelightCurrencyRepository(
                        driver = driver,
                        dispatchers = dispatchers,
                        clock = clock,
                    ),
                categories = SqlDelightCategoryReadRepository(driver = driver, dispatchers = dispatchers),
                idGenerator = idGenerator,
                clock = clock,
            )
        }

internal fun TransactionQueries.insertRecord(record: TransactionRecord) {
    insertTransaction(
        transactionId = record.id.value,
        kind = record.kind.toDatabaseToken(),
        status = record.status.toDatabaseToken(),
        financialDate = record.financialDate.toIsoString(),
        occurredAtEpochMs = record.occurredAt?.value,
        accountId = record.accountId.value,
        currencyId = record.currencyId.value,
        categoryId = record.categoryId?.value,
        enteredMinorUnits = record.enteredMinorUnits,
        accountDeltaMinor = record.accountDeltaMinor,
        createdAtEpochMs = record.createdAt.value,
        updatedAtEpochMs = record.updatedAt.value,
        voidedAtEpochMs = record.voidedAt?.value,
        transferPairId = record.transferPairId?.value,
    )
}

private fun transferLegMutationFailure(): AppResult.Failure =
    AppResult.Failure(
        AppError.Validation(
            field = "transferPair",
            reason = ValidationReason.INVALID_STATE,
            message = "Transfer legs and fees can only be written through their aggregate.",
        ),
    )

internal inline fun <T> runTransactionWriteCallWithResult(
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
                        message = "Referenced account, currency, or category does not exist during '$operation'.",
                    ),
                )
            }

            message.contains("Invalid transfer pair legs") -> {
                AppResult.Failure(
                    AppError.Validation(
                        field = "transferPair",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Transfer legs must match their accounts and the pair.",
                    ),
                )
            }

            message.contains("Invalid transaction exchange fact") -> {
                AppResult.Failure(
                    AppError.Validation(
                        field = "exchangeFact",
                        reason = ValidationReason.INVALID_STATE,
                        message =
                            "Transaction exchange fact must match an income/expense record's account " +
                                "currency and settled amount.",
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

internal fun TransactionRow.toDomain(): TransactionRecord {
    val parsedId =
        when (val result = TransactionId.parse(transaction_id)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException("Corrupt transaction_id in database: ${result.error.message}")
        }
    val parsedKind = parseTransactionKind(kind)
    val parsedStatus = parseTransactionStatus(status)
    val parsedDate =
        when (val result = HouseholdDate.parse(financial_date)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException("Corrupt financial_date in transaction_record: ${result.error.message}")
        }
    val parsedAccountId = parseAccountIdStrict(account_id)
    val parsedCurrencyId =
        when (val result = CurrencyId.parse(currency_id)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException("Corrupt currency_id in transaction_record: ${result.error.message}")
        }
    val parsedCategoryId =
        category_id?.let { rawCategoryId ->
            when (val result = CategoryId.parse(rawCategoryId)) {
                is AppResult.Success -> result.value
                is AppResult.Failure ->
                    throw IllegalStateException("Corrupt category_id in transaction_record: ${result.error.message}")
            }
        }
    val createdAt = EpochMillis(created_at_epoch_ms)
    val updatedAt = EpochMillis(updated_at_epoch_ms)
    val voidedAt = voided_at_epoch_ms?.let(::EpochMillis)
    if (updatedAt < createdAt) {
        throw IllegalStateException(
            "Corrupt transaction_record timestamps: updated_at_epoch_ms ($updated_at_epoch_ms) " +
                "< created_at_epoch_ms ($created_at_epoch_ms)",
        )
    }
    validateStatusTimestamps(parsedStatus, createdAt, updatedAt, voidedAt)
    validateKindRowInvariants(
        kind = parsedKind,
        categoryId = parsedCategoryId,
        enteredMinorUnits = entered_minor_units,
        accountDeltaMinor = account_delta_minor,
    )
    val pairId = transfer_pair_id?.let(TransferPairId::fromTrusted)
    check(parsedKind.isTransfer == (pairId != null)) { "Corrupt transfer pair link in transaction_record." }
    return TransactionRecord(
        id = parsedId,
        kind = parsedKind,
        status = parsedStatus,
        financialDate = parsedDate,
        occurredAt = occurred_at_epoch_ms?.let(::EpochMillis),
        accountId = parsedAccountId,
        currencyId = parsedCurrencyId,
        categoryId = parsedCategoryId,
        enteredMinorUnits = entered_minor_units,
        accountDeltaMinor = account_delta_minor,
        createdAt = createdAt,
        updatedAt = updatedAt,
        voidedAt = voidedAt,
        transferPairId = pairId,
    )
}

private fun validateStatusTimestamps(
    status: TransactionStatus,
    createdAt: EpochMillis,
    updatedAt: EpochMillis,
    voidedAt: EpochMillis?,
) {
    when (status) {
        TransactionStatus.POSTED -> {
            if (voidedAt != null) {
                throw IllegalStateException(
                    "Corrupt POSTED row in transaction_record: voided_at_epoch_ms must be NULL.",
                )
            }
        }

        TransactionStatus.VOIDED -> {
            if (voidedAt == null || voidedAt < createdAt || updatedAt < voidedAt) {
                throw IllegalStateException(
                    "Corrupt VOIDED row in transaction_record: invalid voided_at_epoch_ms (${voidedAt?.value}).",
                )
            }
        }
    }
}

private fun validateKindRowInvariants(
    kind: TransactionKind,
    categoryId: CategoryId?,
    enteredMinorUnits: Long,
    accountDeltaMinor: Long,
) {
    when (kind) {
        TransactionKind.INCOME -> {
            if (enteredMinorUnits == 0L || accountDeltaMinor != enteredMinorUnits) {
                throw IllegalStateException(
                    "Corrupt INCOME row in transaction_record: " +
                        "entered_minor_units ($enteredMinorUnits) vs account_delta_minor ($accountDeltaMinor)",
                )
            }
        }

        TransactionKind.EXPENSE -> {
            if (enteredMinorUnits == 0L ||
                enteredMinorUnits == Long.MIN_VALUE ||
                accountDeltaMinor != ExactArithmetic.negateExact(enteredMinorUnits)
            ) {
                throw IllegalStateException(
                    "Corrupt EXPENSE row in transaction_record: " +
                        "entered_minor_units ($enteredMinorUnits) vs account_delta_minor ($accountDeltaMinor)",
                )
            }
        }

        TransactionKind.TRANSFER_OUT -> {
            if (enteredMinorUnits <= 0L ||
                accountDeltaMinor != ExactArithmetic.negateExact(enteredMinorUnits) ||
                categoryId != null
            ) {
                throw IllegalStateException(
                    "Corrupt TRANSFER_OUT row in transaction_record: " +
                        "entered_minor_units ($enteredMinorUnits), account_delta_minor ($accountDeltaMinor)",
                )
            }
        }

        TransactionKind.TRANSFER_IN -> {
            if (enteredMinorUnits <= 0L || accountDeltaMinor != enteredMinorUnits || categoryId != null) {
                throw IllegalStateException(
                    "Corrupt TRANSFER_IN row in transaction_record: " +
                        "entered_minor_units ($enteredMinorUnits), account_delta_minor ($accountDeltaMinor)",
                )
            }
        }

        TransactionKind.OPENING_BALANCE -> {
            if (enteredMinorUnits != accountDeltaMinor || categoryId != null) {
                throw IllegalStateException(
                    "Corrupt OPENING_BALANCE row in transaction_record: " +
                        "entered_minor_units ($enteredMinorUnits) != account_delta_minor ($accountDeltaMinor)",
                )
            }
        }
    }
}

private fun parseTransactionKind(token: String): TransactionKind =
    when (token) {
        "INCOME" -> TransactionKind.INCOME
        "EXPENSE" -> TransactionKind.EXPENSE
        "TRANSFER_OUT" -> TransactionKind.TRANSFER_OUT
        "TRANSFER_IN" -> TransactionKind.TRANSFER_IN
        "OPENING_BALANCE" -> TransactionKind.OPENING_BALANCE
        else -> throw IllegalStateException("Unsupported TransactionKind '$token' in transaction_record table.")
    }

private fun TransactionKind.toDatabaseToken(): String =
    when (this) {
        TransactionKind.INCOME -> "INCOME"
        TransactionKind.EXPENSE -> "EXPENSE"
        TransactionKind.TRANSFER_OUT -> "TRANSFER_OUT"
        TransactionKind.TRANSFER_IN -> "TRANSFER_IN"
        TransactionKind.OPENING_BALANCE -> "OPENING_BALANCE"
    }

private fun parseTransactionStatus(token: String): TransactionStatus =
    when (token) {
        "POSTED" -> TransactionStatus.POSTED
        "VOIDED" -> TransactionStatus.VOIDED
        else -> throw IllegalStateException("Unsupported TransactionStatus '$token' in transaction_record table.")
    }

private fun TransactionStatus.toDatabaseToken(): String =
    when (this) {
        TransactionStatus.POSTED -> "POSTED"
        TransactionStatus.VOIDED -> "VOIDED"
    }

private fun TransactionExchangeFactQueries.insertExchangeFactRecord(fact: TransactionExchangeFact) {
    insertTransactionExchangeFact(
        transactionId = fact.transactionId.value,
        foreignCurrencyId = fact.foreignCurrencyId.value,
        accountCurrencyId = fact.accountCurrencyId.value,
        foreignMinorUnits = fact.foreignAmount.minorUnits,
        accountMinorUnits = fact.accountAmount.minorUnits,
        fxRateUnscaled = fact.exactRate.unscaled,
        fxRateScale = fact.exactRate.scale.toLong(),
        fxRateDirection = fact.rateDirection.toDatabaseToken(),
        fxDerivation = fact.derivation.toDatabaseToken(),
        fxRoundingMode = fact.roundingMode.toDatabaseToken(),
        fxRoundingDeltaMinor = fact.roundingDeltaMinor,
    )
}

private fun validateRecordAndExchangeFactPairing(
    record: TransactionRecord,
    exchangeFact: TransactionExchangeFact?,
): AppResult.Failure? {
    if (exchangeFact == null) return null
    if (record.kind != TransactionKind.INCOME && record.kind != TransactionKind.EXPENSE) {
        return AppResult.Failure(
            AppError.Validation(
                field = "exchangeFact",
                reason = ValidationReason.INVALID_STATE,
                message = "Only INCOME or EXPENSE transactions can own a TransactionExchangeFact.",
            ),
        )
    }
    if (exchangeFact.transactionId != record.id ||
        exchangeFact.accountCurrencyId != record.currencyId ||
        exchangeFact.accountAmount.minorUnits != record.enteredMinorUnits
    ) {
        return AppResult.Failure(
            AppError.Validation(
                field = "exchangeFact",
                reason = ValidationReason.INVALID_STATE,
                message =
                    "TransactionExchangeFact must match the owning transaction id, account currency, " +
                        "and settled minor units.",
            ),
        )
    }
    return null
}

private fun SelectTransactionExchangeFactById.toDomain(): TransactionExchangeFact {
    val txId =
        when (val result = TransactionId.parse(transaction_id)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException(
                    "Corrupt transaction_id in transaction_exchange_fact: ${result.error.message}",
                )
        }
    val foreignId =
        when (val result = CurrencyId.parse(foreign_currency_id)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException(
                    "Corrupt foreign_currency_id in transaction_exchange_fact: ${result.error.message}",
                )
        }
    val accountCurrencyId =
        when (val result = CurrencyId.parse(account_currency_id)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException(
                    "Corrupt account_currency_id in transaction_exchange_fact: ${result.error.message}",
                )
        }
    val foreignCode = CurrencyCode.fromTrusted(foreign_currency_code)
    val accountCode = CurrencyCode.fromTrusted(account_currency_code)
    check(fx_rate_scale in 0L..ExactRate.MAX_SCALE.toLong()) {
        "Corrupt fx_rate_scale '$fx_rate_scale' in transaction_exchange_fact '$transaction_id'."
    }
    return TransactionExchangeFact(
        transactionId = txId,
        foreignCurrencyId = foreignId,
        accountCurrencyId = accountCurrencyId,
        foreignAmount = MoneyAmount(minorUnits = foreign_minor_units, currency = foreignCode),
        accountAmount = MoneyAmount(minorUnits = account_minor_units, currency = accountCode),
        exactRate = ExactRate(unscaled = fx_rate_unscaled, scale = fx_rate_scale.toInt()),
        rateDirection = parseTransactionExchangeRateDirection(fx_rate_direction),
        derivation = parseTransactionExchangeDerivation(fx_derivation),
        roundingMode = parseTransactionRoundingMode(fx_rounding_mode),
        roundingDeltaMinor = fx_rounding_delta_minor,
    )
}

private fun RateDirection.toDatabaseToken(): String =
    when (this) {
        RateDirection.DIRECT -> "DIRECT"
        RateDirection.INVERTED -> "INVERTED"
    }

private fun parseTransactionExchangeRateDirection(token: String): RateDirection =
    when (token) {
        "DIRECT" -> RateDirection.DIRECT
        else ->
            throw IllegalStateException(
                "Unsupported fx_rate_direction '$token' in transaction_exchange_fact.",
            )
    }

private fun TransactionExchangeDerivation.toDatabaseToken(): String =
    when (this) {
        TransactionExchangeDerivation.EXPLICIT_AMOUNTS -> "EXPLICIT_AMOUNTS"
        TransactionExchangeDerivation.FOREIGN_AMOUNT_AND_RATE -> "FOREIGN_AMOUNT_AND_RATE"
    }

private fun parseTransactionExchangeDerivation(token: String): TransactionExchangeDerivation =
    when (token) {
        "EXPLICIT_AMOUNTS" -> TransactionExchangeDerivation.EXPLICIT_AMOUNTS
        "FOREIGN_AMOUNT_AND_RATE" -> TransactionExchangeDerivation.FOREIGN_AMOUNT_AND_RATE
        else ->
            throw IllegalStateException(
                "Unsupported fx_derivation '$token' in transaction_exchange_fact.",
            )
    }

private fun ExactRoundingMode.toDatabaseToken(): String =
    when (this) {
        ExactRoundingMode.UNNECESSARY -> "UNNECESSARY"
        ExactRoundingMode.HALF_UP -> "HALF_UP"
        ExactRoundingMode.HALF_EVEN -> "HALF_EVEN"
        ExactRoundingMode.DOWN -> "DOWN"
        ExactRoundingMode.UP -> "UP"
    }

private fun parseTransactionRoundingMode(token: String): ExactRoundingMode =
    when (token) {
        "UNNECESSARY" -> ExactRoundingMode.UNNECESSARY
        "HALF_UP" -> ExactRoundingMode.HALF_UP
        "HALF_EVEN" -> ExactRoundingMode.HALF_EVEN
        "DOWN" -> ExactRoundingMode.DOWN
        "UP" -> ExactRoundingMode.UP
        else ->
            throw IllegalStateException(
                "Unsupported fx_rounding_mode '$token' in transaction_exchange_fact.",
            )
    }

private fun parseAccountIdStrict(raw: String): AccountId =
    when (val result = AccountId.parse(raw)) {
        is AppResult.Success -> result.value
        is AppResult.Failure ->
            throw IllegalStateException("Corrupt account_id in transaction_record: ${result.error.message}")
    }
