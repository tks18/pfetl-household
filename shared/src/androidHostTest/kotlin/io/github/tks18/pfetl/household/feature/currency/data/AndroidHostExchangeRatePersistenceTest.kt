package io.github.tks18.pfetl.household.feature.currency.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.currency.application.CurrencyConverter
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateFact
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateId
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateSource
import io.github.tks18.pfetl.household.feature.currency.domain.MoneyConversion
import io.github.tks18.pfetl.household.feature.currency.domain.RateDirection
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.ExactRoundingMode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.sql.SQLException
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class AndroidHostExchangeRatePersistenceTest {
    private val dispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )

    @Test
    fun exchangeRateCrudAndV3ToV4MigrationWorkOnAndroidHost() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                // Bootstrap v1 schema, migrate up to v3, then migrate v3 -> v4
                driver.execute(
                    null,
                    "CREATE TABLE household_platform_probe(probe_id TEXT NOT NULL PRIMARY KEY, text_value TEXT NOT NULL);",
                    0,
                )
                HouseholdDatabase.Schema.migrate(driver, 1L, 3L)
                HouseholdDatabase.Schema.migrate(driver, 3L, HouseholdDatabase.Schema.version)

                val cols =
                    driver
                        .executeQuery(
                            identifier = null,
                            sql = "PRAGMA table_info(exchange_rate_fact);",
                            mapper = { cursor ->
                                val names = mutableListOf<String>()
                                while (cursor.next().value) {
                                    names.add(cursor.getString(1).orEmpty())
                                }
                                QueryResult.Value(names)
                            },
                            parameters = 0,
                        ).value
                assertEquals(
                    listOf(
                        "exchange_rate_id",
                        "base_currency_id",
                        "quote_currency_id",
                        "effective_date",
                        "rate_unscaled",
                        "rate_scale",
                        "source",
                        "created_at_epoch_ms",
                    ),
                    cols,
                )

                val currencyRepo = SqlDelightCurrencyRepository(driver, dispatchers, FakeClock())
                val rateRepo = SqlDelightExchangeRateRepository(driver, dispatchers)
                val converter = CurrencyConverter(currencyRepo, rateRepo)

                val usd =
                    Currency(
                        id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001"),
                        code = CurrencyCode.fromTrusted("USD"),
                        name = "US Dollar",
                        symbol = "$",
                        decimalScale = 2,
                        symbolPosition = SymbolPosition.BEFORE,
                        lifecycle = CurrencyLifecycle.ACTIVE,
                        sortOrder = 1,
                    )
                val inr =
                    Currency(
                        id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002"),
                        code = CurrencyCode.fromTrusted("INR"),
                        name = "Indian Rupee",
                        symbol = "₹",
                        decimalScale = 2,
                        symbolPosition = SymbolPosition.BEFORE,
                        lifecycle = CurrencyLifecycle.ACTIVE,
                        sortOrder = 2,
                    )
                assertIs<AppResult.Success<Unit>>(currencyRepo.insert(usd))
                assertIs<AppResult.Success<Unit>>(currencyRepo.insert(inr))

                val fact =
                    ExchangeRateFact(
                        id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000001"),
                        baseCurrencyId = usd.id,
                        quoteCurrencyId = inr.id,
                        effectiveDate = HouseholdDate(2025, 1, 1),
                        rate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("86.58475")).value,
                        source = ExchangeRateSource.MANUAL,
                        createdAt = EpochMillis(1_000L),
                    )
                assertIs<AppResult.Success<Unit>>(rateRepo.insert(fact))

                val conversion =
                    assertIs<AppResult.Success<MoneyConversion>>(
                        converter.convertWithLatestRate(
                            sourceMoney = MoneyAmount(100_00L, usd.code),
                            targetCurrencyId = inr.id,
                            asOfDate = HouseholdDate(2025, 1, 5),
                            roundingMode = ExactRoundingMode.HALF_UP,
                        ),
                    ).value
                assertEquals(MoneyAmount(865_848L, inr.code), conversion.target)
                assertEquals(RateDirection.DIRECT, conversion.rateDirection)
                assertEquals(1L, conversion.roundingDeltaMinor)

                assertFailsWith<SQLException> {
                    driver.execute(
                        identifier = null,
                        sql = "DELETE FROM currency WHERE currency_id = ?;",
                        parameters = 1,
                    ) {
                        bindString(0, usd.id.value)
                    }
                }
            }
        }
    }

    private fun openInMemoryDriver(): SqlDriver =
        JdbcSqliteDriver(
            url = JdbcSqliteDriver.IN_MEMORY,
            properties = Properties().apply { setProperty("foreign_keys", "true") },
        )

    private class FakeClock : HouseholdClock {
        override fun now(): EpochMillis = EpochMillis(1_000L)

        override fun today(): HouseholdDate = HouseholdDate(2025, 1, 1)

        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
    }
}
