package io.github.tks18.pfetl.household.feature.currency.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.currency.application.CurrencyConverter
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyRepository
import io.github.tks18.pfetl.household.feature.currency.application.port.ExchangeRateRepository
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
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import io.github.tks18.pfetl.household.infrastructure.database.DatabaseFileNames
import io.github.tks18.pfetl.household.infrastructure.database.DatabaseKind
import io.github.tks18.pfetl.household.infrastructure.database.JvmReadOnlyDatabaseDriverFactory
import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import java.sql.SQLException
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JvmExchangeRatePersistenceTest {
    private val testDispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )

    private val usd =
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

    private val inr =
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

    @Test
    fun rate_round_trip_preserves_unscaled_and_scale() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val currencyRepo = SqlDelightCurrencyRepository(driver, testDispatchers, FakeClock())
                val rateRepo: ExchangeRateRepository = SqlDelightExchangeRateRepository(driver, testDispatchers)

                assertIs<AppResult.Success<Unit>>(currencyRepo.insert(usd))
                assertIs<AppResult.Success<Unit>>(currencyRepo.insert(inr))

                val fact =
                    ExchangeRateFact(
                        id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000001"),
                        baseCurrencyId = usd.id,
                        quoteCurrencyId = inr.id,
                        effectiveDate = HouseholdDate(2025, 1, 5),
                        rate = ExactRate(unscaled = 8_658_4750L, scale = 6),
                        source = ExchangeRateSource.MANUAL,
                        createdAt = EpochMillis(1_736_035_200_000L),
                    )
                assertIs<AppResult.Success<Unit>>(rateRepo.insert(fact))

                val loaded = assertIs<AppResult.Success<ExchangeRateFact?>>(rateRepo.get(fact.id)).value
                assertEquals(fact, loaded)
                assertEquals(8_658_4750L, loaded?.rate?.unscaled)
                assertEquals(6, loaded?.rate?.scale)
                assertEquals("86.584750", loaded?.rate?.toDecimalString())

                assertNull(
                    assertIs<AppResult.Success<ExchangeRateFact?>>(
                        rateRepo.get(ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000009999")),
                    ).value,
                )
            }
        }
    }

    @Test
    fun latest_rate_selection_deterministic_and_future_rate_not_selected_for_past_as_of() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val currencyRepo = SqlDelightCurrencyRepository(driver, testDispatchers, FakeClock())
                val rateRepo = SqlDelightExchangeRateRepository(driver, testDispatchers)
                assertIs<AppResult.Success<Unit>>(currencyRepo.insert(usd))
                assertIs<AppResult.Success<Unit>>(currencyRepo.insert(inr))

                val jan01 =
                    ExchangeRateFact(
                        id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000001"),
                        baseCurrencyId = usd.id,
                        quoteCurrencyId = inr.id,
                        effectiveDate = HouseholdDate(2025, 1, 1),
                        rate = ExactRate(unscaled = 8_600_000L, scale = 5),
                        source = ExchangeRateSource.MIGRATED,
                        createdAt = EpochMillis(1_000L),
                    )
                val jan10TieLowId =
                    ExchangeRateFact(
                        id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000002"),
                        baseCurrencyId = usd.id,
                        quoteCurrencyId = inr.id,
                        effectiveDate = HouseholdDate(2025, 1, 10),
                        rate = ExactRate(unscaled = 8_650_000L, scale = 5),
                        source = ExchangeRateSource.MANUAL,
                        createdAt = EpochMillis(2_000L),
                    )
                val jan10TieHighId =
                    ExchangeRateFact(
                        id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000003"),
                        baseCurrencyId = usd.id,
                        quoteCurrencyId = inr.id,
                        effectiveDate = HouseholdDate(2025, 1, 10),
                        rate = ExactRate(unscaled = 8_660_000L, scale = 5),
                        source = ExchangeRateSource.SYSTEM,
                        createdAt = EpochMillis(2_000L),
                    )
                val jan10NewerCreated =
                    ExchangeRateFact(
                        id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000004"),
                        baseCurrencyId = usd.id,
                        quoteCurrencyId = inr.id,
                        effectiveDate = HouseholdDate(2025, 1, 10),
                        rate = ExactRate(unscaled = 8_675_000L, scale = 5),
                        source = ExchangeRateSource.MIGRATED,
                        createdAt = EpochMillis(3_000L),
                    )
                val feb01Future =
                    ExchangeRateFact(
                        id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000005"),
                        baseCurrencyId = usd.id,
                        quoteCurrencyId = inr.id,
                        effectiveDate = HouseholdDate(2025, 2, 1),
                        rate = ExactRate(unscaled = 8_800_000L, scale = 5),
                        source = ExchangeRateSource.MANUAL,
                        createdAt = EpochMillis(4_000L),
                    )

                // Insert intentionally out of chronological order
                listOf(feb01Future, jan10TieLowId, jan01, jan10NewerCreated, jan10TieHighId).forEach { fact ->
                    assertIs<AppResult.Success<Unit>>(rateRepo.insert(fact))
                }

                // Past as-of before any fact
                assertNull(
                    assertIs<AppResult.Success<ExchangeRateFact?>>(
                        rateRepo.selectLatestEligible(usd.id, inr.id, HouseholdDate(2024, 12, 31)),
                    ).value,
                )

                // As-of 2025-01-05 must NOT select 2025-01-10 or 2025-02-01
                assertEquals(
                    jan01,
                    assertIs<AppResult.Success<ExchangeRateFact?>>(
                        rateRepo.selectLatestEligible(usd.id, inr.id, HouseholdDate(2025, 1, 5)),
                    ).value,
                )

                // As-of 2025-01-15 selects latest effective_date (2025-01-10), highest created_at_epoch_ms (3000)
                assertEquals(
                    jan10NewerCreated,
                    assertIs<AppResult.Success<ExchangeRateFact?>>(
                        rateRepo.selectLatestEligible(usd.id, inr.id, HouseholdDate(2025, 1, 15)),
                    ).value,
                )

                // listForPair returns deterministic descending order within inclusive range
                val rangeFacts =
                    assertIs<AppResult.Success<List<ExchangeRateFact>>>(
                        rateRepo.listForPair(
                            baseCurrencyId = usd.id,
                            quoteCurrencyId = inr.id,
                            fromDate = HouseholdDate(2025, 1, 1),
                            toDate = HouseholdDate(2025, 1, 31),
                        ),
                    ).value
                assertEquals(
                    listOf(jan10NewerCreated, jan10TieHighId, jan10TieLowId, jan01),
                    rangeFacts,
                )
            }
        }
    }

    @Test
    fun archived_currency_history_still_allows_fact_read() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val currencyRepo: CurrencyRepository =
                    SqlDelightCurrencyRepository(driver, testDispatchers, FakeClock())
                val rateRepo = SqlDelightExchangeRateRepository(driver, testDispatchers)

                assertIs<AppResult.Success<Unit>>(currencyRepo.insert(usd))
                assertIs<AppResult.Success<Unit>>(currencyRepo.insert(inr))

                val fact =
                    ExchangeRateFact(
                        id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000010"),
                        baseCurrencyId = usd.id,
                        quoteCurrencyId = inr.id,
                        effectiveDate = HouseholdDate(2025, 1, 1),
                        rate = ExactRate(unscaled = 865_000L, scale = 4),
                        source = ExchangeRateSource.MIGRATED,
                        createdAt = EpochMillis(1_000L),
                    )
                assertIs<AppResult.Success<Unit>>(rateRepo.insert(fact))

                // Archive USD
                assertIs<AppResult.Success<Unit>>(currencyRepo.archive(usd.id, EpochMillis(2_000L)))

                // Historical fact read and conversion remain available
                assertEquals(fact, assertIs<AppResult.Success<ExchangeRateFact?>>(rateRepo.get(fact.id)).value)
                assertEquals(
                    fact,
                    assertIs<AppResult.Success<ExchangeRateFact?>>(
                        rateRepo.selectLatestEligible(usd.id, inr.id, HouseholdDate(2025, 1, 15)),
                    ).value,
                )

                val converter = CurrencyConverter(currencyRepo, rateRepo)
                val converted =
                    assertIs<AppResult.Success<MoneyConversion>>(
                        converter.convertWithLatestRate(
                            sourceMoney = MoneyAmount(100_00L, usd.code),
                            targetCurrencyId = inr.id,
                            asOfDate = HouseholdDate(2025, 1, 15),
                            roundingMode = ExactRoundingMode.UNNECESSARY,
                        ),
                    ).value
                assertEquals(MoneyAmount(865_000L, inr.code), converted.target)
            }
        }
    }

    @Test
    fun currency_delete_restricted_while_rate_fact_exists() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val currencyRepo = SqlDelightCurrencyRepository(driver, testDispatchers, FakeClock())
                val rateRepo = SqlDelightExchangeRateRepository(driver, testDispatchers)

                assertIs<AppResult.Success<Unit>>(currencyRepo.insert(usd))
                assertIs<AppResult.Success<Unit>>(currencyRepo.insert(inr))

                val fact =
                    ExchangeRateFact(
                        id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000020"),
                        baseCurrencyId = usd.id,
                        quoteCurrencyId = inr.id,
                        effectiveDate = HouseholdDate(2025, 1, 1),
                        rate = ExactRate(unscaled = 865_000L, scale = 4),
                        source = ExchangeRateSource.MANUAL,
                        createdAt = EpochMillis(1_000L),
                    )
                assertIs<AppResult.Success<Unit>>(rateRepo.insert(fact))

                // Direct SQL delete of either referenced currency must fail due to ON DELETE RESTRICT
                val baseDeleteException =
                    assertFailsWith<SQLException> {
                        driver.execute(
                            identifier = null,
                            sql = "DELETE FROM currency WHERE currency_id = ?;",
                            parameters = 1,
                        ) {
                            bindString(0, usd.id.value)
                        }
                    }
                assertTrue(
                    baseDeleteException.message.orEmpty().contains("FOREIGN KEY", ignoreCase = true),
                    "Expected FOREIGN KEY restriction deleting base currency, got: ${baseDeleteException.message}",
                )

                val quoteDeleteException =
                    assertFailsWith<SQLException> {
                        driver.execute(
                            identifier = null,
                            sql = "DELETE FROM currency WHERE currency_id = ?;",
                            parameters = 1,
                        ) {
                            bindString(0, inr.id.value)
                        }
                    }
                assertTrue(
                    quoteDeleteException.message.orEmpty().contains("FOREIGN KEY", ignoreCase = true),
                    "Expected FOREIGN KEY restriction deleting quote currency, got: ${quoteDeleteException.message}",
                )
            }
        }
    }

    @Test
    fun sql_check_and_foreign_key_constraints_enforce_invariants() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val currencyRepo = SqlDelightCurrencyRepository(driver, testDispatchers, FakeClock())
                val rateRepo = SqlDelightExchangeRateRepository(driver, testDispatchers)

                assertIs<AppResult.Success<Unit>>(currencyRepo.insert(usd))

                // Missing quote currency rejected by repository
                val missingQuoteFact =
                    ExchangeRateFact(
                        id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000030"),
                        baseCurrencyId = usd.id,
                        quoteCurrencyId = inr.id,
                        effectiveDate = HouseholdDate(2025, 1, 1),
                        rate = ExactRate(86_500L, 3),
                        source = ExchangeRateSource.MANUAL,
                        createdAt = EpochMillis(1_000L),
                    )
                assertIs<AppError.NotFound>(assertIs<AppResult.Failure>(rateRepo.insert(missingQuoteFact)).error)

                assertIs<AppResult.Success<Unit>>(currencyRepo.insert(inr))
                assertIs<AppResult.Success<Unit>>(rateRepo.insert(missingQuoteFact))

                // Duplicate ID rejected as Conflict
                assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(rateRepo.insert(missingQuoteFact)).error)

                // SQLite CHECK rejects zero/negative rate and same base/quote even on raw SQL
                assertFailsWith<SQLException> {
                    driver.execute(
                        identifier = null,
                        sql =
                            "INSERT INTO exchange_rate_fact VALUES " +
                                "('10000000-0000-0000-0000-000000000031', ?, ?, '2025-01-01', 0, 2, 'MANUAL', 1000);",
                        parameters = 2,
                    ) {
                        bindString(0, usd.id.value)
                        bindString(1, inr.id.value)
                    }
                }
                assertFailsWith<SQLException> {
                    driver.execute(
                        identifier = null,
                        sql =
                            "INSERT INTO exchange_rate_fact VALUES " +
                                "('10000000-0000-0000-0000-000000000032', ?, ?, '2025-01-01', 100, 2, 'MANUAL', 1000);",
                        parameters = 2,
                    ) {
                        bindString(0, usd.id.value)
                        bindString(1, usd.id.value)
                    }
                }
            }
        }
    }

    @Test
    fun query_plan_uses_pair_effective_index_without_temp_sort() {
        openInMemoryDriver().use { driver ->
            HouseholdDatabase.Schema.create(driver)
            val latestPlan =
                explainQueryPlan(
                    driver,
                    """
                    SELECT exchange_rate_id
                    FROM exchange_rate_fact
                    WHERE base_currency_id = 'a'
                      AND quote_currency_id = 'b'
                      AND effective_date <= '2025-01-15'
                    ORDER BY effective_date DESC, created_at_epoch_ms DESC, exchange_rate_id DESC
                    LIMIT 1;
                    """.trimIndent(),
                )
            assertTrue(
                latestPlan.any { it.contains("idx_exchange_rate_pair_effective") },
                "Expected query plan to use idx_exchange_rate_pair_effective, got: $latestPlan",
            )
            assertFalse(
                latestPlan.any { it.contains("TEMP B-TREE", ignoreCase = true) },
                "Expected no temp B-tree sort in latest eligible query plan, got: $latestPlan",
            )

            val rangePlan =
                explainQueryPlan(
                    driver,
                    """
                    SELECT exchange_rate_id
                    FROM exchange_rate_fact
                    WHERE base_currency_id = 'a'
                      AND quote_currency_id = 'b'
                      AND effective_date >= '2025-01-01'
                      AND effective_date <= '2025-01-31'
                    ORDER BY effective_date DESC, created_at_epoch_ms DESC, exchange_rate_id DESC;
                    """.trimIndent(),
                )
            assertTrue(
                rangePlan.any { it.contains("idx_exchange_rate_pair_effective") },
                "Expected range query plan to use idx_exchange_rate_pair_effective, got: $rangePlan",
            )
            assertFalse(
                rangePlan.any { it.contains("TEMP B-TREE", ignoreCase = true) },
                "Expected no temp B-tree sort in range query plan, got: $rangePlan",
            )
        }
    }

    @Test
    fun fresh_and_migrated_v1_to_v4_schemas_are_identical() {
        val tempDir = Files.createTempDirectory("pfetl-phase17-mig-").toFile()
        try {
            val freshFile = File(tempDir, "fresh.db")
            val migratedFile = File(tempDir, "migrated.db")

            openFileDriver(freshFile).use { driver ->
                HouseholdDatabase.Schema.create(driver)
            }

            openFileDriver(migratedFile).use { driver ->
                driver.execute(
                    null,
                    "CREATE TABLE household_platform_probe(probe_id TEXT NOT NULL PRIMARY KEY, text_value TEXT NOT NULL);",
                    0,
                )
                HouseholdDatabase.Schema.migrate(driver, 1L, HouseholdDatabase.Schema.version)
            }

            assertEquals(
                readTableColumns(freshFile, "exchange_rate_fact"),
                readTableColumns(migratedFile, "exchange_rate_fact"),
            )
            assertEquals(
                readTableIndexes(freshFile, "exchange_rate_fact"),
                readTableIndexes(migratedFile, "exchange_rate_fact"),
            )
            assertEquals(
                readIndexColumns(freshFile, "idx_exchange_rate_pair_effective"),
                readIndexColumns(migratedFile, "idx_exchange_rate_pair_effective"),
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun read_only_driver_reads_exchange_rates_and_rejects_writes_as_read_only_violation() {
        runBlocking {
            val tempDir = Files.createTempDirectory("pfetl-phase17-ro-").toFile()
            try {
                val householdFile = File(tempDir, DatabaseFileNames.HOUSEHOLD_DB)
                val fact =
                    ExchangeRateFact(
                        id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000050"),
                        baseCurrencyId = usd.id,
                        quoteCurrencyId = inr.id,
                        effectiveDate = HouseholdDate(2025, 1, 1),
                        rate = ExactRate(unscaled = 8_658_475L, scale = 5),
                        source = ExchangeRateSource.MANUAL,
                        createdAt = EpochMillis(1_000L),
                    )

                openFileDriver(householdFile).use { rwDriver ->
                    HouseholdDatabase.Schema.create(rwDriver)
                    val currencyRepo = SqlDelightCurrencyRepository(rwDriver, testDispatchers, FakeClock())
                    val rateRepo = SqlDelightExchangeRateRepository(rwDriver, testDispatchers)
                    assertIs<AppResult.Success<Unit>>(currencyRepo.insert(usd))
                    assertIs<AppResult.Success<Unit>>(currencyRepo.insert(inr))
                    assertIs<AppResult.Success<Unit>>(rateRepo.insert(fact))
                }

                val roFactory = JvmReadOnlyDatabaseDriverFactory()
                val session =
                    assertIs<AppResult.Success<ExchangeRateReadSession>>(
                        openExchangeRateReadSession(
                            driverFactory = roFactory,
                            databasePath = householdFile.absolutePath,
                            dispatchers = testDispatchers,
                        ),
                    ).value

                session.use {
                    val loadedFact =
                        assertIs<AppResult.Success<ExchangeRateFact?>>(
                            it.exchangeRates.get(fact.id),
                        ).value
                    assertEquals(fact, loadedFact)
                    val converter = it.createConverter()
                    val converted =
                        assertIs<AppResult.Success<MoneyConversion>>(
                            converter.convertWithLatestRate(
                                sourceMoney = MoneyAmount(100_00L, usd.code),
                                targetCurrencyId = inr.id,
                                asOfDate = HouseholdDate(2025, 1, 5),
                                roundingMode = ExactRoundingMode.HALF_UP,
                            ),
                        ).value
                    assertEquals(MoneyAmount(865_848L, inr.code), converted.target)
                }

                val rawRoDriver =
                    assertIs<AppResult.Success<SqlDriver>>(
                        roFactory.openReadOnlyDriver(DatabaseKind.HOUSEHOLD, householdFile.absolutePath),
                    ).value
                rawRoDriver.use { driver ->
                    val roWrappedAsWriter = SqlDelightExchangeRateRepository(driver, testDispatchers)
                    val writeAttempt =
                        roWrappedAsWriter.insert(
                            fact.copy(id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000051")),
                        )
                    assertIs<AppError.ReadOnlyViolation>(assertIs<AppResult.Failure>(writeAttempt).error)
                }
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    @Test
    fun synthetic_usd_inr_manual_proof_workflow() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val currencyRepo = SqlDelightCurrencyRepository(driver, testDispatchers, FakeClock())
                val rateRepo = SqlDelightExchangeRateRepository(driver, testDispatchers)
                val converter = CurrencyConverter(currencyRepo, rateRepo)

                assertIs<AppResult.Success<Unit>>(currencyRepo.insert(usd))
                assertIs<AppResult.Success<Unit>>(currencyRepo.insert(inr))

                val factJan01 =
                    ExchangeRateFact(
                        id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000101"),
                        baseCurrencyId = usd.id,
                        quoteCurrencyId = inr.id,
                        effectiveDate = HouseholdDate(2025, 1, 1),
                        rate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("86.58475")).value,
                        source = ExchangeRateSource.MANUAL,
                        createdAt = EpochMillis(1_735_689_600_000L),
                    )
                val factJan10 =
                    ExchangeRateFact(
                        id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000102"),
                        baseCurrencyId = usd.id,
                        quoteCurrencyId = inr.id,
                        effectiveDate = HouseholdDate(2025, 1, 10),
                        rate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("87.12500")).value,
                        source = ExchangeRateSource.MANUAL,
                        createdAt = EpochMillis(1_736_467_200_000L),
                    )
                assertIs<AppResult.Success<Unit>>(rateRepo.insert(factJan01))
                assertIs<AppResult.Success<Unit>>(rateRepo.insert(factJan10))

                val asOfMid = HouseholdDate(2025, 1, 5)
                val sourceAmount = MoneyAmount(minorUnits = 100_00L, currency = usd.code)
                val conversionBeforeFuture =
                    assertIs<AppResult.Success<MoneyConversion>>(
                        converter.convertWithLatestRate(
                            sourceMoney = sourceAmount,
                            targetCurrencyId = inr.id,
                            asOfDate = asOfMid,
                            roundingMode = ExactRoundingMode.HALF_UP,
                        ),
                    ).value

                assertEquals(10_000L, conversionBeforeFuture.source.minorUnits)
                assertEquals(factJan01.id, conversionBeforeFuture.rateFactId)
                assertEquals(RateDirection.DIRECT, conversionBeforeFuture.rateDirection)
                assertEquals(ExactRoundingMode.HALF_UP, conversionBeforeFuture.roundingMode)
                assertEquals(865_848L, conversionBeforeFuture.target.minorUnits)
                assertEquals(1L, conversionBeforeFuture.roundingDeltaMinor)

                // Insert future-dated rate and prove historical conversion output does not change
                val futureFact =
                    ExchangeRateFact(
                        id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000103"),
                        baseCurrencyId = usd.id,
                        quoteCurrencyId = inr.id,
                        effectiveDate = HouseholdDate(2025, 2, 1),
                        rate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("88.00000")).value,
                        source = ExchangeRateSource.SYSTEM,
                        createdAt = EpochMillis(1_738_368_000_000L),
                    )
                assertIs<AppResult.Success<Unit>>(rateRepo.insert(futureFact))

                val conversionAfterFuture =
                    assertIs<AppResult.Success<MoneyConversion>>(
                        converter.convertWithLatestRate(
                            sourceMoney = sourceAmount,
                            targetCurrencyId = inr.id,
                            asOfDate = asOfMid,
                            roundingMode = ExactRoundingMode.HALF_UP,
                        ),
                    ).value
                assertEquals(conversionBeforeFuture, conversionAfterFuture)
            }
        }
    }

    private fun explainQueryPlan(
        driver: SqlDriver,
        sql: String,
    ): List<String> =
        driver
            .executeQuery(
                identifier = null,
                sql = "EXPLAIN QUERY PLAN $sql",
                mapper = { cursor ->
                    val rows = mutableListOf<String>()
                    while (cursor.next().value) {
                        rows.add(cursor.getString(3).orEmpty())
                    }
                    QueryResult.Value(rows)
                },
                parameters = 0,
            ).value

    private fun openInMemoryDriver(): SqlDriver =
        JdbcSqliteDriver(
            url = JdbcSqliteDriver.IN_MEMORY,
            properties = Properties().apply { setProperty("foreign_keys", "true") },
        )

    private fun openFileDriver(file: File): SqlDriver =
        JdbcSqliteDriver(
            url = "jdbc:sqlite:${file.absolutePath}",
            properties = Properties().apply { setProperty("foreign_keys", "true") },
        )

    private fun readTableColumns(
        file: File,
        tableName: String,
    ): List<String> =
        openFileDriver(file).use { driver ->
            driver
                .executeQuery(
                    identifier = null,
                    sql = "PRAGMA table_info($tableName);",
                    mapper = { cursor ->
                        val cols = mutableListOf<String>()
                        while (cursor.next().value) {
                            val name = cursor.getString(1).orEmpty()
                            val type = cursor.getString(2).orEmpty()
                            val notNull = cursor.getLong(3) ?: 0L
                            val defaultVal = cursor.getString(4).orEmpty()
                            val pk = cursor.getLong(5) ?: 0L
                            cols.add("$name:$type:$notNull:$defaultVal:$pk")
                        }
                        QueryResult.Value(cols)
                    },
                    parameters = 0,
                ).value
        }

    private fun readTableIndexes(
        file: File,
        tableName: String,
    ): List<String> =
        openFileDriver(file).use { driver ->
            driver
                .executeQuery(
                    identifier = null,
                    sql = "PRAGMA index_list($tableName);",
                    mapper = { cursor ->
                        val indexes = mutableListOf<String>()
                        while (cursor.next().value) {
                            val name = cursor.getString(1).orEmpty()
                            val unique = cursor.getLong(2) ?: 0L
                            indexes.add("$name:$unique")
                        }
                        QueryResult.Value(indexes.sorted())
                    },
                    parameters = 0,
                ).value
        }

    private fun readIndexColumns(
        file: File,
        indexName: String,
    ): List<String> =
        openFileDriver(file).use { driver ->
            driver
                .executeQuery(
                    identifier = null,
                    sql = "PRAGMA index_info($indexName);",
                    mapper = { cursor ->
                        val cols = mutableListOf<String>()
                        while (cursor.next().value) {
                            val seq = cursor.getLong(0) ?: 0L
                            val colName = cursor.getString(2).orEmpty()
                            cols.add("$seq:$colName")
                        }
                        QueryResult.Value(cols)
                    },
                    parameters = 0,
                ).value
        }

    private class FakeClock(
        var nowMillis: EpochMillis = EpochMillis(1_735_689_600_000L),
    ) : HouseholdClock {
        override fun now(): EpochMillis = nowMillis

        override fun today(): HouseholdDate = HouseholdDate(2025, 1, 1)

        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
    }
}
