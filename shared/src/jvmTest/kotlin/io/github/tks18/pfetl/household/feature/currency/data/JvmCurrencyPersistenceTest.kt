package io.github.tks18.pfetl.household.feature.currency.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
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
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class JvmCurrencyPersistenceTest {
    private val testDispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )

    @Test
    fun currency_round_trip_preserves_identity_and_scale() =
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val clock = FakeClock(EpochMillis(1_735_689_600_000L))
                val repository: CurrencyRepository = SqlDelightCurrencyRepository(driver, testDispatchers, clock)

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
                val bhd =
                    Currency(
                        id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002"),
                        code = CurrencyCode.fromTrusted("BHD"),
                        name = "Bahraini Dinar",
                        symbol = "BD",
                        decimalScale = 3,
                        symbolPosition = SymbolPosition.AFTER,
                        lifecycle = CurrencyLifecycle.ACTIVE,
                        sortOrder = 2,
                    )

                assertIs<AppResult.Success<Unit>>(repository.insert(inr))
                assertIs<AppResult.Success<Unit>>(repository.insert(bhd))

                val loadedInrById = assertIs<AppResult.Success<Currency?>>(repository.get(inr.id)).value
                assertEquals(inr, loadedInrById)

                val loadedInrByCode =
                    assertIs<AppResult.Success<Currency?>>(repository.getByCode(inr.code)).value
                assertEquals(inr, loadedInrByCode)

                val loadedBhdById = assertIs<AppResult.Success<Currency?>>(repository.get(bhd.id)).value
                assertEquals(bhd, loadedBhdById)

                assertNull(
                    assertIs<AppResult.Success<Currency?>>(
                        repository.get(CurrencyId.fromTrusted("00000000-0000-0000-0000-000000009999")),
                    ).value,
                )
            }
        }

    @Test
    fun duplicate_currency_code_rejected() =
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val repository = SqlDelightCurrencyRepository(driver, testDispatchers, FakeClock())

                val first =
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
                val duplicateCode =
                    Currency(
                        id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002"),
                        code = CurrencyCode.fromTrusted("INR"),
                        name = "Duplicate Rupee",
                        symbol = "Rs",
                        decimalScale = 2,
                        symbolPosition = SymbolPosition.BEFORE,
                        lifecycle = CurrencyLifecycle.ACTIVE,
                        sortOrder = 2,
                    )

                assertIs<AppResult.Success<Unit>>(repository.insert(first))
                val failure = assertIs<AppResult.Failure>(repository.insert(duplicateCode))
                val conflict = assertIs<AppError.Conflict>(failure.error)
                assertEquals("duplicate_currency_code", conflict.reason)
            }
        }

    @Test
    fun active_currency_order_deterministic() =
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val repository = SqlDelightCurrencyRepository(driver, testDispatchers, FakeClock())

                val usd =
                    Currency(
                        id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000003"),
                        code = CurrencyCode.fromTrusted("USD"),
                        name = "US Dollar",
                        symbol = "$",
                        decimalScale = 2,
                        symbolPosition = SymbolPosition.BEFORE,
                        lifecycle = CurrencyLifecycle.ACTIVE,
                        sortOrder = 10,
                    )
                val eur =
                    Currency(
                        id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001"),
                        code = CurrencyCode.fromTrusted("EUR"),
                        name = "Euro",
                        symbol = "€",
                        decimalScale = 2,
                        symbolPosition = SymbolPosition.BEFORE,
                        lifecycle = CurrencyLifecycle.ACTIVE,
                        sortOrder = 10,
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
                        sortOrder = 1,
                    )
                val archivedJpy =
                    Currency(
                        id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000004"),
                        code = CurrencyCode.fromTrusted("JPY"),
                        name = "Japanese Yen",
                        symbol = "¥",
                        decimalScale = 0,
                        symbolPosition = SymbolPosition.BEFORE,
                        lifecycle = CurrencyLifecycle.ARCHIVED,
                        sortOrder = 0,
                    )

                assertIs<AppResult.Success<Unit>>(repository.insert(usd))
                assertIs<AppResult.Success<Unit>>(repository.insert(eur))
                assertIs<AppResult.Success<Unit>>(repository.insert(inr))
                assertIs<AppResult.Success<Unit>>(repository.insert(archivedJpy))

                val active = assertIs<AppResult.Success<List<Currency>>>(repository.listActive()).value
                assertEquals(listOf("INR", "EUR", "USD"), active.map { it.code.value })
            }
        }

    @Test
    fun archive_preserves_row_identity() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val clock = FakeClock(EpochMillis(1_735_689_600_000L))
                val repository = SqlDelightCurrencyRepository(driver, testDispatchers, clock)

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
                val usd =
                    Currency(
                        id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002"),
                        code = CurrencyCode.fromTrusted("USD"),
                        name = "US Dollar",
                        symbol = "$",
                        decimalScale = 2,
                        symbolPosition = SymbolPosition.BEFORE,
                        lifecycle = CurrencyLifecycle.ACTIVE,
                        sortOrder = 2,
                    )

                assertIs<AppResult.Success<Unit>>(repository.insert(inr))
                assertIs<AppResult.Success<Unit>>(repository.insert(usd))

                val archiveAt = EpochMillis(1_735_776_000_000L)
                assertIs<AppResult.Success<Unit>>(repository.archive(usd.id, archiveAt))

                val active = assertIs<AppResult.Success<List<Currency>>>(repository.listActive()).value
                assertEquals(listOf(inr), active)

                val archivedById = assertIs<AppResult.Success<Currency?>>(repository.get(usd.id)).value
                assertNotNull(archivedById)
                assertEquals(usd.id, archivedById.id)
                assertEquals(usd.code, archivedById.code)
                assertEquals(CurrencyLifecycle.ARCHIVED, archivedById.lifecycle)

                val archivedByCode = assertIs<AppResult.Success<Currency?>>(repository.getByCode(usd.code)).value
                assertEquals(archivedById, archivedByCode)

                val persistedUpdatedAt =
                    driver
                        .executeQuery(
                            identifier = null,
                            sql = "SELECT updated_at_epoch_ms FROM currency WHERE currency_id = ?;",
                            mapper = { cursor ->
                                QueryResult.Value(if (cursor.next().value) cursor.getLong(0) else null)
                            },
                            parameters = 1,
                            binders = { bindString(0, usd.id.value) },
                        ).value
                assertEquals(archiveAt.value, persistedUpdatedAt)

                val missingArchive =
                    repository.archive(
                        id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000009999"),
                        updatedAt = archiveAt,
                    )
                assertIs<AppError.NotFound>(assertIs<AppResult.Failure>(missingArchive).error)
            }
        }
    }

    @Test
    fun fresh_schema_equals_migrated_schema_for_currency() {
        val tempDir = Files.createTempDirectory("pfetl-phase16-mig-").toFile()
        try {
            val freshFile = File(tempDir, "fresh_household.db")
            val migratedFromV2File = File(tempDir, "migrated_v2_household.db")

            openFileDriver(freshFile).use { driver ->
                HouseholdDatabase.Schema.create(driver)
            }

            openFileDriver(migratedFromV2File).use { driver ->
                // Exact v2 schema from Phase 015
                driver.execute(
                    null,
                    """
                    CREATE TABLE household_platform_probe(
                        probe_id TEXT NOT NULL PRIMARY KEY,
                        text_value TEXT NOT NULL,
                        probe_note TEXT NOT NULL DEFAULT ''
                    );
                    """.trimIndent(),
                    0,
                )
                driver.execute(
                    null,
                    """
                    INSERT INTO household_platform_probe(probe_id, text_value, probe_note)
                    VALUES ('p-v2', 'val', 'note');
                    """.trimIndent(),
                    0,
                )
                HouseholdDatabase.Schema.migrate(driver, 2L, HouseholdDatabase.Schema.version)

                val preservedProbe =
                    driver
                        .executeQuery(
                            identifier = null,
                            sql =
                                "SELECT text_value || ':' || probe_note " +
                                    "FROM household_platform_probe WHERE probe_id = 'p-v2';",
                            mapper = { cursor ->
                                QueryResult.Value(if (cursor.next().value) cursor.getString(0) else null)
                            },
                            parameters = 0,
                        ).value
                assertEquals("val:note", preservedProbe)
            }

            assertEquals(
                readTableColumns(freshFile, "currency"),
                readTableColumns(migratedFromV2File, "currency"),
            )
            assertEquals(
                readTableIndexes(freshFile, "currency"),
                readTableIndexes(migratedFromV2File, "currency"),
            )
            assertEquals(
                readIndexColumns(freshFile, "idx_currency_lifecycle_sort"),
                readIndexColumns(migratedFromV2File, "idx_currency_lifecycle_sort"),
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun database_check_constraints_reject_invalid_scale_and_enums() {
        openInMemoryDriver().use { driver ->
            HouseholdDatabase.Schema.create(driver)

            // Invalid decimal_scale < 0
            assertFailsWith<SQLException> {
                driver.execute(
                    null,
                    "INSERT INTO currency VALUES ('id-1','AAA','Test','A',-1,'BEFORE','ACTIVE',1,100,100);",
                    0,
                )
            }
            // Invalid decimal_scale > 6
            assertFailsWith<SQLException> {
                driver.execute(
                    null,
                    "INSERT INTO currency VALUES ('id-2','AAB','Test','A',7,'BEFORE','ACTIVE',1,100,100);",
                    0,
                )
            }
            // Invalid symbol_position
            assertFailsWith<SQLException> {
                driver.execute(
                    null,
                    "INSERT INTO currency VALUES ('id-3','AAC','Test','A',2,'MIDDLE','ACTIVE',1,100,100);",
                    0,
                )
            }
            // Invalid lifecycle
            assertFailsWith<SQLException> {
                driver.execute(
                    null,
                    "INSERT INTO currency VALUES ('id-4','AAD','Test','A',2,'BEFORE','DELETED',1,100,100);",
                    0,
                )
            }
            // Blank name
            assertFailsWith<SQLException> {
                driver.execute(
                    null,
                    "INSERT INTO currency VALUES ('id-5','AAE','   ','A',2,'BEFORE','ACTIVE',1,100,100);",
                    0,
                )
            }
        }
    }

    @Test
    fun update_metadata_updates_fields_and_returns_not_found_for_missing_id() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val clock = FakeClock(EpochMillis(1_000L))
                val repository = SqlDelightCurrencyRepository(driver, testDispatchers, clock)

                val id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
                val initial =
                    Currency(
                        id = id,
                        code = CurrencyCode.fromTrusted("INR"),
                        name = "Indian Rupee",
                        symbol = "Rs",
                        decimalScale = 2,
                        symbolPosition = SymbolPosition.BEFORE,
                        lifecycle = CurrencyLifecycle.ACTIVE,
                        sortOrder = 5,
                    )
                assertIs<AppResult.Success<Unit>>(repository.insert(initial))

                clock.nowMillis = EpochMillis(2_000L)
                val updated =
                    initial.copy(
                        name = "Rupee (INR)",
                        symbol = "₹",
                        symbolPosition = SymbolPosition.AFTER,
                        sortOrder = 1,
                    )
                assertIs<AppResult.Success<Unit>>(repository.updateMetadata(updated))

                val loaded = assertIs<AppResult.Success<Currency?>>(repository.get(id)).value
                assertEquals(updated, loaded)

                val missing =
                    repository.updateMetadata(
                        updated.copy(id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000009999")),
                    )
                assertIs<AppError.NotFound>(assertIs<AppResult.Failure>(missing).error)
            }
        }
    }

    @Test
    fun read_only_driver_reads_currencies_and_rejects_writes_as_read_only_violation() {
        runBlocking {
            val tempDir = Files.createTempDirectory("pfetl-phase16-ro-").toFile()
            try {
                val householdFile = File(tempDir, DatabaseFileNames.HOUSEHOLD_DB)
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

                openFileDriver(householdFile).use { rwDriver ->
                    HouseholdDatabase.Schema.create(rwDriver)
                    val rwRepo = SqlDelightCurrencyRepository(rwDriver, testDispatchers, FakeClock())
                    assertIs<AppResult.Success<Unit>>(rwRepo.insert(inr))
                }

                val roFactory = JvmReadOnlyDatabaseDriverFactory()
                val session =
                    assertIs<AppResult.Success<CurrencyReadSession>>(
                        openCurrencyReadSession(
                            driverFactory = roFactory,
                            databasePath = householdFile.absolutePath,
                            dispatchers = testDispatchers,
                        ),
                    ).value

                session.use {
                    val active = assertIs<AppResult.Success<List<Currency>>>(it.currencies.listActive()).value
                    assertEquals(listOf(inr), active)
                    assertEquals(
                        inr,
                        assertIs<AppResult.Success<Currency?>>(it.currencies.getByCode(inr.code)).value,
                    )
                }

                val rawRoDriver =
                    assertIs<AppResult.Success<SqlDriver>>(
                        roFactory.openReadOnlyDriver(DatabaseKind.HOUSEHOLD, householdFile.absolutePath),
                    ).value
                rawRoDriver.use { driver ->
                    val roWrappedAsWriter = SqlDelightCurrencyRepository(driver, testDispatchers, FakeClock())
                    val writeAttempt =
                        roWrappedAsWriter.insert(
                            inr.copy(
                                id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002"),
                                code = CurrencyCode.fromTrusted("USD"),
                            ),
                        )
                    assertIs<AppError.ReadOnlyViolation>(assertIs<AppResult.Failure>(writeAttempt).error)
                }
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    @Test
    fun synthetic_inr_usd_manual_proof_workflow() =
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val clock = FakeClock(EpochMillis(1_735_689_600_000L))
                val repository = SqlDelightCurrencyRepository(driver, testDispatchers, clock)

                val inr =
                    Currency(
                        id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000101"),
                        code = CurrencyCode.fromTrusted("INR"),
                        name = "Indian Rupee",
                        symbol = "₹",
                        decimalScale = 2,
                        symbolPosition = SymbolPosition.BEFORE,
                        lifecycle = CurrencyLifecycle.ACTIVE,
                        sortOrder = 1,
                    )
                val usd =
                    Currency(
                        id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000102"),
                        code = CurrencyCode.fromTrusted("USD"),
                        name = "US Dollar",
                        symbol = "$",
                        decimalScale = 2,
                        symbolPosition = SymbolPosition.BEFORE,
                        lifecycle = CurrencyLifecycle.ACTIVE,
                        sortOrder = 2,
                    )

                // 1. Insert two synthetic currencies
                assertIs<AppResult.Success<Unit>>(repository.insert(inr))
                assertIs<AppResult.Success<Unit>>(repository.insert(usd))

                // 2. Query by ID and code
                assertEquals(inr, assertIs<AppResult.Success<Currency?>>(repository.get(inr.id)).value)
                assertEquals(usd, assertIs<AppResult.Success<Currency?>>(repository.getByCode(usd.code)).value)

                // 3-4. Prove 12345 minor INR renders canonically as 123.45 with scale 2
                val sampleInr = MoneyAmount(minorUnits = 123_45L, currency = inr.code)
                assertEquals("123.45", inr.formatCanonicalDecimal(sampleInr))

                // 5. Reject duplicate code and invalid scale explicitly
                val dupFailure =
                    repository.insert(
                        usd.copy(id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000103")),
                    )
                assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(dupFailure).error)
                val invalidScaleResult =
                    Currency.create(
                        id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000104"),
                        code = CurrencyCode.fromTrusted("EUR"),
                        name = "Euro",
                        decimalScale = 9,
                    )
                assertIs<AppError.Validation>(
                    assertIs<AppResult.Failure>(invalidScaleResult).error,
                )

                // 6. Archive USD and prove identity remains readable while listActive excludes it
                assertIs<AppResult.Success<Unit>>(repository.archive(usd.id, EpochMillis(1_735_690_000_000L)))
                val activeList = assertIs<AppResult.Success<List<Currency>>>(repository.listActive()).value
                assertEquals(listOf(inr), activeList)
                val archivedUsd = assertIs<AppResult.Success<Currency?>>(repository.get(usd.id)).value
                assertNotNull(archivedUsd)
                assertEquals(CurrencyLifecycle.ARCHIVED, archivedUsd.lifecycle)
            }
        }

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
