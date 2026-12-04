package io.github.tks18.pfetl.household.feature.currency.data

import app.cash.sqldelight.db.SqlDriver
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.foundation.concurrency.AppDispatchers
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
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
import io.github.tks18.pfetl.household.infrastructure.database.household.Currency as CurrencyRow

/**
 * Read-only SQLDelight adapter for canonical currencies.
 * Generated SQLDelight row types never escape this adapter.
 */
class SqlDelightCurrencyReadRepository(
    driver: SqlDriver,
    private val dispatchers: AppDispatchers,
) : CurrencyReadRepository {
    private val database: HouseholdDatabase = HouseholdDatabase(driver)

    override suspend fun get(id: CurrencyId): AppResult<Currency?> =
        withContext(dispatchers.io) {
            runDatabaseCall("currency.get") {
                database.currencyQueries
                    .selectCurrencyById(currencyId = id.value)
                    .executeAsOneOrNull()
                    ?.toDomain()
            }
        }

    override suspend fun getByCode(code: CurrencyCode): AppResult<Currency?> =
        withContext(dispatchers.io) {
            runDatabaseCall("currency.getByCode") {
                database.currencyQueries
                    .selectCurrencyByCode(code = code.value)
                    .executeAsOneOrNull()
                    ?.toDomain()
            }
        }

    override suspend fun listActive(): AppResult<List<Currency>> =
        withContext(dispatchers.io) {
            runDatabaseCall("currency.listActive") {
                database.currencyQueries
                    .selectActiveCurrenciesOrdered()
                    .executeAsList()
                    .map { row -> row.toDomain() }
            }
        }

    override suspend fun listAll(): AppResult<List<Currency>> =
        withContext(dispatchers.io) {
            runDatabaseCall("currency.listAll") {
                database.currencyQueries
                    .selectAllCurrenciesOrdered()
                    .executeAsList()
                    .map { row -> row.toDomain() }
            }
        }
}

/**
 * Authoritative read/write SQLDelight adapter for canonical currencies.
 * Must only be wired on the authoritative Android writer platform.
 */
class SqlDelightCurrencyRepository(
    driver: SqlDriver,
    private val dispatchers: AppDispatchers,
    private val clock: HouseholdClock,
) : CurrencyRepository {
    private val database: HouseholdDatabase = HouseholdDatabase(driver)
    private val readDelegate: SqlDelightCurrencyReadRepository =
        SqlDelightCurrencyReadRepository(driver = driver, dispatchers = dispatchers)

    override suspend fun get(id: CurrencyId): AppResult<Currency?> = readDelegate.get(id)

    override suspend fun getByCode(code: CurrencyCode): AppResult<Currency?> = readDelegate.getByCode(code)

    override suspend fun listActive(): AppResult<List<Currency>> = readDelegate.listActive()

    override suspend fun listAll(): AppResult<List<Currency>> = readDelegate.listAll()

    override suspend fun insert(currency: Currency): AppResult<Unit> =
        withContext(dispatchers.io) {
            val nowEpochMs = clock.now().value
            runCurrencyWriteCall(operation = "currency.insert", currency = currency) {
                database.currencyQueries.insertCurrency(
                    currencyId = currency.id.value,
                    code = currency.code.value,
                    name = currency.name,
                    symbol = currency.symbol,
                    decimalScale = currency.decimalScale.toLong(),
                    symbolPosition = currency.symbolPosition.toDatabaseToken(),
                    lifecycle = currency.lifecycle.toDatabaseToken(),
                    sortOrder = currency.sortOrder.toLong(),
                    createdAtEpochMs = nowEpochMs,
                    updatedAtEpochMs = nowEpochMs,
                )
            }
        }

    override suspend fun updateMetadata(currency: Currency): AppResult<Unit> =
        withContext(dispatchers.io) {
            val nowEpochMs = clock.now().value
            runCurrencyWriteCallWithResult(operation = "currency.updateMetadata", currency = currency) {
                database.transactionWithResult {
                    val existing =
                        database.currencyQueries
                            .selectCurrencyById(currencyId = currency.id.value)
                            .executeAsOneOrNull()
                    if (existing == null) {
                        return@transactionWithResult AppResult.Failure(
                            AppError.NotFound(
                                entityKind = "Currency",
                                identifier = currency.id.value,
                            ),
                        )
                    }
                    database.currencyQueries.updateCurrencyMetadata(
                        name = currency.name,
                        symbol = currency.symbol,
                        decimalScale = currency.decimalScale.toLong(),
                        symbolPosition = currency.symbolPosition.toDatabaseToken(),
                        sortOrder = currency.sortOrder.toLong(),
                        updatedAtEpochMs = nowEpochMs,
                        currencyId = currency.id.value,
                    )
                    AppResult.Success(Unit)
                }
            }
        }

    override suspend fun archive(
        id: CurrencyId,
        updatedAt: EpochMillis,
    ): AppResult<Unit> =
        withContext(dispatchers.io) {
            runCurrencyWriteCallWithResult(operation = "currency.archive", currency = null) {
                database.transactionWithResult {
                    val existing =
                        database.currencyQueries
                            .selectCurrencyById(currencyId = id.value)
                            .executeAsOneOrNull()
                    if (existing == null) {
                        return@transactionWithResult AppResult.Failure(
                            AppError.NotFound(
                                entityKind = "Currency",
                                identifier = id.value,
                            ),
                        )
                    }
                    database.currencyQueries.archiveCurrency(
                        updatedAtEpochMs = updatedAt.value,
                        currencyId = id.value,
                    )
                    AppResult.Success(Unit)
                }
            }
        }
}

/**
 * Encapsulated read-only session exposing [CurrencyReadRepository] without leaking SQLDelight types.
 */
class CurrencyReadSession internal constructor(
    private val driver: SqlDriver,
    val currencies: CurrencyReadRepository,
) : AutoCloseable {
    override fun close() {
        driver.close()
    }
}

/**
 * Encapsulated authoritative read/write session exposing [CurrencyRepository] without leaking SQLDelight types.
 */
class CurrencyWriteSession internal constructor(
    private val driver: SqlDriver,
    val currencies: CurrencyRepository,
) : AutoCloseable {
    override fun close() {
        driver.close()
    }
}

fun openCurrencyReadSession(
    driverFactory: HouseholdReadOnlyDriverFactory,
    databasePath: String,
    dispatchers: AppDispatchers,
): AppResult<CurrencyReadSession> =
    driverFactory
        .openReadOnlyDriver(kind = DatabaseKind.HOUSEHOLD, databasePath = databasePath)
        .map { driver ->
            CurrencyReadSession(
                driver = driver,
                currencies = SqlDelightCurrencyReadRepository(driver = driver, dispatchers = dispatchers),
            )
        }

fun openCurrencyWriteSession(
    driverFactory: HouseholdReadWriteDriverFactory,
    dispatchers: AppDispatchers,
    clock: HouseholdClock,
): AppResult<CurrencyWriteSession> =
    driverFactory
        .openReadWriteDriver(kind = DatabaseKind.HOUSEHOLD)
        .map { driver ->
            CurrencyWriteSession(
                driver = driver,
                currencies =
                    SqlDelightCurrencyRepository(
                        driver = driver,
                        dispatchers = dispatchers,
                        clock = clock,
                    ),
            )
        }

private inline fun runCurrencyWriteCall(
    operation: String,
    currency: Currency?,
    block: () -> Unit,
): AppResult<Unit> =
    runCurrencyWriteCallWithResult(operation = operation, currency = currency) {
        block()
        AppResult.Success(Unit)
    }

private inline fun <T> runCurrencyWriteCallWithResult(
    operation: String,
    currency: Currency?,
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
                val isCodeConflict = message.contains("currency.code", ignoreCase = true)
                val conflictReason = if (isCodeConflict) "duplicate_currency_code" else "duplicate_currency_id"
                val detail =
                    when {
                        isCodeConflict && currency != null ->
                            "Currency code '${currency.code.value}' already exists."

                        currency != null ->
                            "Currency id '${currency.id.value}' already exists."

                        else -> "Currency uniqueness constraint violated during '$operation'."
                    }
                AppResult.Failure(
                    AppError.Conflict(
                        reason = conflictReason,
                        message = detail,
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

private fun CurrencyRow.toDomain(): Currency {
    val parsedId =
        when (val result = CurrencyId.parse(currency_id)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException("Corrupt currency_id in database: ${result.error.message}")
        }
    val parsedCode =
        when (val result = CurrencyCode.parse(code)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException("Corrupt currency code in database: ${result.error.message}")
        }
    val parsedScale =
        if (decimal_scale in Currency.MIN_DECIMAL_SCALE.toLong()..Currency.MAX_DECIMAL_SCALE.toLong()) {
            decimal_scale.toInt()
        } else {
            throw IllegalStateException("Corrupt decimal_scale in database: $decimal_scale")
        }
    val parsedSortOrder =
        if (sort_order in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) {
            sort_order.toInt()
        } else {
            throw IllegalStateException("Corrupt sort_order in database: $sort_order")
        }
    val parsedSymbolPosition = parseSymbolPosition(symbol_position)
    val parsedLifecycle = parseLifecycle(lifecycle)

    return when (
        val created =
            Currency.create(
                id = parsedId,
                code = parsedCode,
                name = name,
                symbol = symbol,
                decimalScale = parsedScale,
                symbolPosition = parsedSymbolPosition,
                lifecycle = parsedLifecycle,
                sortOrder = parsedSortOrder,
            )
    ) {
        is AppResult.Success -> created.value
        is AppResult.Failure ->
            throw IllegalStateException("Corrupt currency row in database: ${created.error.message}")
    }
}

private fun parseSymbolPosition(token: String): SymbolPosition =
    when (token) {
        "BEFORE" -> SymbolPosition.BEFORE
        "AFTER" -> SymbolPosition.AFTER
        else -> throw IllegalStateException("Unsupported symbol_position '$token' in currency table.")
    }

private fun parseLifecycle(token: String): CurrencyLifecycle =
    when (token) {
        "ACTIVE" -> CurrencyLifecycle.ACTIVE
        "ARCHIVED" -> CurrencyLifecycle.ARCHIVED
        else -> throw IllegalStateException("Unsupported lifecycle '$token' in currency table.")
    }

private fun SymbolPosition.toDatabaseToken(): String =
    when (this) {
        SymbolPosition.BEFORE -> "BEFORE"
        SymbolPosition.AFTER -> "AFTER"
    }

private fun CurrencyLifecycle.toDatabaseToken(): String =
    when (this) {
        CurrencyLifecycle.ACTIVE -> "ACTIVE"
        CurrencyLifecycle.ARCHIVED -> "ARCHIVED"
    }
