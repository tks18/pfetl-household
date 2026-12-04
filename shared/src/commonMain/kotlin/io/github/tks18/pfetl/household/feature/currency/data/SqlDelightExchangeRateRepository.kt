package io.github.tks18.pfetl.household.feature.currency.data

import app.cash.sqldelight.db.SqlDriver
import io.github.tks18.pfetl.household.feature.currency.application.CurrencyConverter
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyRepository
import io.github.tks18.pfetl.household.feature.currency.application.port.ExchangeRateReadRepository
import io.github.tks18.pfetl.household.feature.currency.application.port.ExchangeRateRepository
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateFact
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateId
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateSource
import io.github.tks18.pfetl.household.foundation.concurrency.AppDispatchers
import io.github.tks18.pfetl.household.foundation.money.ExactRate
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
import io.github.tks18.pfetl.household.infrastructure.database.household.Exchange_rate_fact as ExchangeRateFactRow

/**
 * Read-only SQLDelight adapter for immutable exchange-rate facts.
 * Generated SQLDelight row types never escape this adapter.
 */
class SqlDelightExchangeRateReadRepository(
    driver: SqlDriver,
    private val dispatchers: AppDispatchers,
) : ExchangeRateReadRepository {
    private val database: HouseholdDatabase = HouseholdDatabase(driver)

    override suspend fun get(id: ExchangeRateId): AppResult<ExchangeRateFact?> =
        withContext(dispatchers.io) {
            runDatabaseCall("exchangeRate.get") {
                database.exchangeRateQueries
                    .selectRateById(exchangeRateId = id.value)
                    .executeAsOneOrNull()
                    ?.toDomain()
            }
        }

    override suspend fun selectLatestEligible(
        baseCurrencyId: CurrencyId,
        quoteCurrencyId: CurrencyId,
        asOfDate: HouseholdDate,
    ): AppResult<ExchangeRateFact?> {
        if (baseCurrencyId == quoteCurrencyId) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "quoteCurrencyId",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Exchange rate base and quote currencies must differ.",
                ),
            )
        }
        return withContext(dispatchers.io) {
            runDatabaseCall("exchangeRate.selectLatestEligible") {
                database.exchangeRateQueries
                    .selectLatestEligibleRate(
                        baseCurrencyId = baseCurrencyId.value,
                        quoteCurrencyId = quoteCurrencyId.value,
                        asOfDate = asOfDate.toIsoString(),
                    ).executeAsOneOrNull()
                    ?.toDomain()
            }
        }
    }

    override suspend fun listForPair(
        baseCurrencyId: CurrencyId,
        quoteCurrencyId: CurrencyId,
        fromDate: HouseholdDate,
        toDate: HouseholdDate,
    ): AppResult<List<ExchangeRateFact>> {
        if (baseCurrencyId == quoteCurrencyId) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "quoteCurrencyId",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Exchange rate base and quote currencies must differ.",
                ),
            )
        }
        if (fromDate > toDate) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "fromDate",
                    reason = ValidationReason.OUT_OF_RANGE,
                    message =
                        "fromDate (${fromDate.toIsoString()}) must not be after " +
                            "toDate (${toDate.toIsoString()}).",
                ),
            )
        }
        return withContext(dispatchers.io) {
            runDatabaseCall("exchangeRate.listForPair") {
                database.exchangeRateQueries
                    .selectRatesForPair(
                        baseCurrencyId = baseCurrencyId.value,
                        quoteCurrencyId = quoteCurrencyId.value,
                        fromDate = fromDate.toIsoString(),
                        toDate = toDate.toIsoString(),
                    ).executeAsList()
                    .map { row -> row.toDomain() }
            }
        }
    }
}

/**
 * Authoritative read/write SQLDelight adapter for immutable exchange-rate facts.
 * Must only be wired on the authoritative Android writer platform.
 */
class SqlDelightExchangeRateRepository(
    driver: SqlDriver,
    private val dispatchers: AppDispatchers,
) : ExchangeRateRepository {
    private val database: HouseholdDatabase = HouseholdDatabase(driver)
    private val readDelegate: SqlDelightExchangeRateReadRepository =
        SqlDelightExchangeRateReadRepository(driver = driver, dispatchers = dispatchers)

    override suspend fun get(id: ExchangeRateId): AppResult<ExchangeRateFact?> = readDelegate.get(id)

    override suspend fun selectLatestEligible(
        baseCurrencyId: CurrencyId,
        quoteCurrencyId: CurrencyId,
        asOfDate: HouseholdDate,
    ): AppResult<ExchangeRateFact?> =
        readDelegate.selectLatestEligible(
            baseCurrencyId = baseCurrencyId,
            quoteCurrencyId = quoteCurrencyId,
            asOfDate = asOfDate,
        )

    override suspend fun listForPair(
        baseCurrencyId: CurrencyId,
        quoteCurrencyId: CurrencyId,
        fromDate: HouseholdDate,
        toDate: HouseholdDate,
    ): AppResult<List<ExchangeRateFact>> =
        readDelegate.listForPair(
            baseCurrencyId = baseCurrencyId,
            quoteCurrencyId = quoteCurrencyId,
            fromDate = fromDate,
            toDate = toDate,
        )

    override suspend fun insert(fact: ExchangeRateFact): AppResult<Unit> =
        withContext(dispatchers.io) {
            runExchangeRateWriteCall(operation = "exchangeRate.insert", fact = fact) {
                database.transactionWithResult {
                    val baseExists =
                        database.currencyQueries
                            .selectCurrencyById(currencyId = fact.baseCurrencyId.value)
                            .executeAsOneOrNull() != null
                    if (!baseExists) {
                        return@transactionWithResult AppResult.Failure(
                            AppError.NotFound(
                                entityKind = "Currency",
                                identifier = fact.baseCurrencyId.value,
                                message = "Base currency '${fact.baseCurrencyId.value}' does not exist.",
                            ),
                        )
                    }
                    val quoteExists =
                        database.currencyQueries
                            .selectCurrencyById(currencyId = fact.quoteCurrencyId.value)
                            .executeAsOneOrNull() != null
                    if (!quoteExists) {
                        return@transactionWithResult AppResult.Failure(
                            AppError.NotFound(
                                entityKind = "Currency",
                                identifier = fact.quoteCurrencyId.value,
                                message = "Quote currency '${fact.quoteCurrencyId.value}' does not exist.",
                            ),
                        )
                    }
                    database.exchangeRateQueries.insertRateFact(
                        exchangeRateId = fact.id.value,
                        baseCurrencyId = fact.baseCurrencyId.value,
                        quoteCurrencyId = fact.quoteCurrencyId.value,
                        effectiveDate = fact.effectiveDate.toIsoString(),
                        rateUnscaled = fact.rate.unscaled,
                        rateScale = fact.rate.scale.toLong(),
                        source = fact.source.toDatabaseToken(),
                        createdAtEpochMs = fact.createdAt.value,
                    )
                    AppResult.Success(Unit)
                }
            }
        }
}

/**
 * Encapsulated read-only session exposing [CurrencyReadRepository], [ExchangeRateReadRepository],
 * and exact conversion without leaking SQLDelight types.
 */
class ExchangeRateReadSession internal constructor(
    private val driver: SqlDriver,
    val currencies: CurrencyReadRepository,
    val exchangeRates: ExchangeRateReadRepository,
) : AutoCloseable {
    fun createConverter(): CurrencyConverter =
        CurrencyConverter(
            currencies = currencies,
            exchangeRates = exchangeRates,
        )

    override fun close() {
        driver.close()
    }
}

/**
 * Encapsulated authoritative read/write session exposing [CurrencyRepository],
 * [ExchangeRateRepository], and exact conversion without leaking SQLDelight types.
 */
class ExchangeRateWriteSession internal constructor(
    private val driver: SqlDriver,
    val currencies: CurrencyRepository,
    val exchangeRates: ExchangeRateRepository,
) : AutoCloseable {
    fun createConverter(): CurrencyConverter =
        CurrencyConverter(
            currencies = currencies,
            exchangeRates = exchangeRates,
        )

    override fun close() {
        driver.close()
    }
}

fun openExchangeRateReadSession(
    driverFactory: HouseholdReadOnlyDriverFactory,
    databasePath: String,
    dispatchers: AppDispatchers,
): AppResult<ExchangeRateReadSession> =
    driverFactory
        .openReadOnlyDriver(kind = DatabaseKind.HOUSEHOLD, databasePath = databasePath)
        .map { driver ->
            ExchangeRateReadSession(
                driver = driver,
                currencies = SqlDelightCurrencyReadRepository(driver = driver, dispatchers = dispatchers),
                exchangeRates = SqlDelightExchangeRateReadRepository(driver = driver, dispatchers = dispatchers),
            )
        }

fun openExchangeRateWriteSession(
    driverFactory: HouseholdReadWriteDriverFactory,
    dispatchers: AppDispatchers,
    clock: HouseholdClock,
): AppResult<ExchangeRateWriteSession> =
    driverFactory
        .openReadWriteDriver(kind = DatabaseKind.HOUSEHOLD)
        .map { driver ->
            ExchangeRateWriteSession(
                driver = driver,
                currencies =
                    SqlDelightCurrencyRepository(
                        driver = driver,
                        dispatchers = dispatchers,
                        clock = clock,
                    ),
                exchangeRates =
                    SqlDelightExchangeRateRepository(
                        driver = driver,
                        dispatchers = dispatchers,
                    ),
            )
        }

private inline fun runExchangeRateWriteCall(
    operation: String,
    fact: ExchangeRateFact,
    block: () -> AppResult<Unit>,
): AppResult<Unit> =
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
                AppResult.Failure(
                    AppError.Conflict(
                        reason = "duplicate_exchange_rate_id",
                        message = "Exchange rate fact id '${fact.id.value}' already exists.",
                    ),
                )
            }

            message.contains("FOREIGN KEY", ignoreCase = true) -> {
                AppResult.Failure(
                    AppError.Validation(
                        field = "currencyId",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Referenced currency does not exist for exchange rate '${fact.id.value}'.",
                    ),
                )
            }

            message.contains("CHECK", ignoreCase = true) -> {
                AppResult.Failure(
                    AppError.Validation(
                        field = "exchangeRate",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Exchange rate constraint violated during '$operation'.",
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

private fun ExchangeRateFactRow.toDomain(): ExchangeRateFact {
    val parsedId =
        when (val result = ExchangeRateId.parse(exchange_rate_id)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException("Corrupt exchange_rate_id in database: ${result.error.message}")
        }
    val parsedBaseId =
        when (val result = CurrencyId.parse(base_currency_id)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException("Corrupt base_currency_id in database: ${result.error.message}")
        }
    val parsedQuoteId =
        when (val result = CurrencyId.parse(quote_currency_id)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException("Corrupt quote_currency_id in database: ${result.error.message}")
        }
    val parsedEffectiveDate =
        when (val result = HouseholdDate.parse(effective_date)) {
            is AppResult.Success -> result.value
            is AppResult.Failure ->
                throw IllegalStateException("Corrupt effective_date in database: ${result.error.message}")
        }
    if (rate_unscaled <= 0L) {
        throw IllegalStateException("Corrupt rate_unscaled in database: $rate_unscaled")
    }
    if (rate_scale !in 0L..ExactRate.MAX_SCALE.toLong()) {
        throw IllegalStateException("Corrupt rate_scale in database: $rate_scale")
    }
    val parsedRate = ExactRate(unscaled = rate_unscaled, scale = rate_scale.toInt())
    val parsedSource = parseExchangeRateSource(source)

    return when (
        val created =
            ExchangeRateFact.create(
                id = parsedId,
                baseCurrencyId = parsedBaseId,
                quoteCurrencyId = parsedQuoteId,
                effectiveDate = parsedEffectiveDate,
                rate = parsedRate,
                source = parsedSource,
                createdAt = EpochMillis(created_at_epoch_ms),
            )
    ) {
        is AppResult.Success -> created.value
        is AppResult.Failure ->
            throw IllegalStateException("Corrupt exchange_rate_fact row in database: ${created.error.message}")
    }
}

private fun parseExchangeRateSource(token: String): ExchangeRateSource =
    when (token) {
        "MANUAL" -> ExchangeRateSource.MANUAL
        "MIGRATED" -> ExchangeRateSource.MIGRATED
        "SYSTEM" -> ExchangeRateSource.SYSTEM
        else -> throw IllegalStateException("Unsupported source '$token' in exchange_rate_fact table.")
    }

private fun ExchangeRateSource.toDatabaseToken(): String =
    when (this) {
        ExchangeRateSource.MANUAL -> "MANUAL"
        ExchangeRateSource.MIGRATED -> "MIGRATED"
        ExchangeRateSource.SYSTEM -> "SYSTEM"
    }
