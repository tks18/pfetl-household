package io.github.tks18.pfetl.household.feature.currency.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class AndroidHostCurrencyPersistenceTest {
    private val dispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )

    @Test
    fun currencyCrudAndV2ToV3MigrationWorkOnAndroidHost() =
        runBlocking {
            openInMemoryDriver().use { driver ->
                driver.execute(
                    null,
                    "CREATE TABLE household_platform_probe(probe_id TEXT NOT NULL PRIMARY KEY, text_value TEXT NOT NULL, probe_note TEXT NOT NULL DEFAULT '');",
                    0,
                )
                HouseholdDatabase.Schema.migrate(driver, 2L, HouseholdDatabase.Schema.version)

                val cols =
                    driver
                        .executeQuery(
                            identifier = null,
                            sql = "PRAGMA table_info(currency);",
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
                        "currency_id",
                        "code",
                        "name",
                        "symbol",
                        "decimal_scale",
                        "symbol_position",
                        "lifecycle",
                        "sort_order",
                        "created_at_epoch_ms",
                        "updated_at_epoch_ms",
                    ),
                    cols,
                )

                val repository = SqlDelightCurrencyRepository(driver, dispatchers, FakeClock())
                val inr =
                    Currency(
                        id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001"),
                        code = CurrencyCode.fromTrusted("INR"),
                        name = "Indian Rupee",
                        symbol = "₹",
                        decimalScale = 2,
                        symbolPosition = SymbolPosition.BEFORE,
                        lifecycle = CurrencyLifecycle.ACTIVE,
                        sortOrder = 1,
                    )
                assertIs<AppResult.Success<Unit>>(repository.insert(inr))
                assertEquals(inr, assertIs<AppResult.Success<Currency?>>(repository.get(inr.id)).value)
                assertEquals(inr, assertIs<AppResult.Success<Currency?>>(repository.getByCode(inr.code)).value)

                val dup =
                    repository.insert(
                        inr.copy(id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002")),
                    )
                assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(dup).error)

                assertIs<AppResult.Success<Unit>>(repository.archive(inr.id, EpochMillis(2_000L)))
                assertEquals(emptyList(), assertIs<AppResult.Success<List<Currency>>>(repository.listActive()).value)
                assertEquals(
                    CurrencyLifecycle.ARCHIVED,
                    assertIs<AppResult.Success<Currency?>>(repository.get(inr.id)).value?.lifecycle,
                )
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
