package io.github.tks18.pfetl.household.feature.accounts.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.accounts.application.CreateAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.MoveAccountToGroupUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.RenameAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.ReorderAccountsUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountOrderUpdate
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroup
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.currency.data.SqlDelightCurrencyRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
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
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JvmAccountPersistenceTest {
    private val testDispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )

    private val cashGroup =
        AccountGroup(
            id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001"),
            name = "Daily Cash",
            sortOrder = 0,
            lifecycle = AccountGroupLifecycle.ACTIVE,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val bankGroup =
        AccountGroup(
            id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000002"),
            name = "Bank Accounts",
            sortOrder = 1,
            lifecycle = AccountGroupLifecycle.ACTIVE,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val cardsGroup =
        AccountGroup(
            id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000003"),
            name = "Cards",
            sortOrder = 2,
            lifecycle = AccountGroupLifecycle.ACTIVE,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val archivedGroup =
        AccountGroup(
            id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000004"),
            name = "Archived Group",
            sortOrder = 3,
            lifecycle = AccountGroupLifecycle.ARCHIVED,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(600L),
        )

    private val inr =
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
    private val usd =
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
    private val archivedEur =
        Currency(
            id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000003"),
            code = CurrencyCode.fromTrusted("EUR"),
            name = "Euro",
            symbol = "€",
            decimalScale = 2,
            symbolPosition = SymbolPosition.BEFORE,
            lifecycle = CurrencyLifecycle.ARCHIVED,
            sortOrder = 3,
        )

    @Test
    fun account_crud_ordering_duplicate_names_and_atomic_reorder() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val clock = MutableFakeClock(EpochMillis(1_000L))
                seedParents(driver, clock)

                val accountRepo = SqlDelightAccountRepository(driver, testDispatchers)
                val groupRepo = SqlDelightAccountGroupRepository(driver, testDispatchers)
                val currencyRepo = SqlDelightCurrencyRepository(driver, testDispatchers, clock)

                var idCounter = 1
                val idGen =
                    IdGenerator {
                        val suffix = (idCounter++).toString().padStart(12, '0')
                        "30000000-0000-0000-0000-$suffix"
                    }

                val create = CreateAccountUseCase(accountRepo, groupRepo, currencyRepo, idGen, clock)
                val rename = RenameAccountUseCase(accountRepo, clock)
                val move = MoveAccountToGroupUseCase(accountRepo, groupRepo, clock)
                val reorder = ReorderAccountsUseCase(accountRepo, clock)

                // Reject archived/unknown parents even on repository insert
                assertIs<AppError.Validation>(
                    assertIs<AppResult.Failure>(
                        create("Blocked", archivedGroup.id, inr.id),
                    ).error,
                )
                assertIs<AppError.Validation>(
                    assertIs<AppResult.Failure>(
                        create("Blocked", cashGroup.id, archivedEur.id),
                    ).error,
                )

                val a1 =
                    assertIs<AppResult.Success<Account>>(
                        create(name = "Main Card", groupId = cardsGroup.id, currencyId = inr.id, sortOrder = 1),
                    ).value
                val a2 =
                    assertIs<AppResult.Success<Account>>(
                        create(name = "Main Card", groupId = cardsGroup.id, currencyId = usd.id, sortOrder = 0),
                    ).value
                val a3 =
                    assertIs<AppResult.Success<Account>>(
                        create(name = "Alpha Wallet", groupId = cashGroup.id, currencyId = inr.id, sortOrder = 0),
                    ).value

                // Duplicate display names are disambiguated by AccountId
                assertEquals(a1.name, a2.name)
                assertNotEquals(a1.id, a2.id)

                // Deterministic ordering per group
                val byCards = assertIs<AppResult.Success<List<Account>>>(accountRepo.listByGroup(cardsGroup.id)).value
                assertEquals(listOf(a2, a1), byCards)
                assertEquals(
                    listOf(a3, a2, a1),
                    assertIs<AppResult.Success<List<Account>>>(accountRepo.listAll()).value,
                )

                // Rename preserves ID and currency
                clock.nowMillis = EpochMillis(2_000L)
                val renamed = assertIs<AppResult.Success<Account>>(rename(a1.id, "  Travel   Card ")).value
                assertEquals(a1.id, renamed.id)
                assertEquals(inr.id, renamed.currencyId)
                assertEquals("Travel Card", renamed.name)

                // Move group preserves ID and currency
                clock.nowMillis = EpochMillis(3_000L)
                val moved = assertIs<AppResult.Success<Account>>(move(renamed.id, bankGroup.id)).value
                assertEquals(a1.id, moved.id)
                assertEquals(inr.id, moved.currencyId)
                assertEquals(bankGroup.id, moved.groupId)
                assertEquals(
                    listOf(moved),
                    assertIs<AppResult.Success<List<Account>>>(accountRepo.listByGroup(bankGroup.id)).value,
                )

                // Atomic reorder rollback on unknown ID
                val missingId = AccountId.fromTrusted("30000000-0000-0000-0000-000000009999")
                val failedReorder =
                    accountRepo.reorder(
                        updates =
                            listOf(
                                AccountOrderUpdate(a3.id, 10),
                                AccountOrderUpdate(missingId, 20),
                            ),
                        updatedAt = EpochMillis(4_000L),
                    )
                assertIs<AppError.NotFound>(assertIs<AppResult.Failure>(failedReorder).error)
                assertEquals(0, assertIs<AppResult.Success<Account?>>(accountRepo.get(a3.id)).value?.sortOrder)

                // Successful reorder updates presentation order only
                clock.nowMillis = EpochMillis(5_000L)
                assertIs<AppResult.Success<Unit>>(reorder(listOf(a1.id, a2.id, a3.id)))
                val reorderedAll = assertIs<AppResult.Success<List<Account>>>(accountRepo.listAll()).value
                assertEquals(listOf(a1.id, a2.id, a3.id), reorderedAll.map { it.id })
                assertEquals(listOf(inr.id, usd.id, inr.id), reorderedAll.map { it.currencyId })
                assertEquals(listOf(0, 1, 2), reorderedAll.map { it.sortOrder })

                assertNull(assertIs<AppResult.Success<Account?>>(accountRepo.get(missingId)).value)
            }
        }
    }

    @Test
    fun currency_fk_delete_restricted() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val clock = MutableFakeClock(EpochMillis(1_000L))
                seedParents(driver, clock)
                val accountRepo = SqlDelightAccountRepository(driver, testDispatchers)

                val account =
                    Account(
                        id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000020"),
                        name = "Household Cash",
                        groupId = cashGroup.id,
                        currencyId = inr.id,
                        sortOrder = 0,
                        createdAt = EpochMillis(1_000L),
                        updatedAt = EpochMillis(1_000L),
                    )
                assertIs<AppResult.Success<Unit>>(accountRepo.insert(account))

                val exception =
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
                    exception.message.orEmpty().contains("FOREIGN KEY", ignoreCase = true),
                    "Expected FOREIGN KEY restriction deleting referenced currency, got: ${exception.message}",
                )
            }
        }
    }

    @Test
    fun group_fk_delete_restricted() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val clock = MutableFakeClock(EpochMillis(1_000L))
                seedParents(driver, clock)
                val accountRepo = SqlDelightAccountRepository(driver, testDispatchers)

                val account =
                    Account(
                        id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000021"),
                        name = "Primary Bank",
                        groupId = bankGroup.id,
                        currencyId = usd.id,
                        sortOrder = 0,
                        createdAt = EpochMillis(1_000L),
                        updatedAt = EpochMillis(1_000L),
                    )
                assertIs<AppResult.Success<Unit>>(accountRepo.insert(account))

                val exception =
                    assertFailsWith<SQLException> {
                        driver.execute(
                            identifier = null,
                            sql = "DELETE FROM account_group WHERE account_group_id = ?;",
                            parameters = 1,
                        ) {
                            bindString(0, bankGroup.id.value)
                        }
                    }
                assertTrue(
                    exception.message.orEmpty().contains("FOREIGN KEY", ignoreCase = true),
                    "Expected FOREIGN KEY restriction deleting referenced account_group, got: ${exception.message}",
                )
            }
        }
    }

    @Test
    fun query_plan_uses_group_sort_index_without_temp_sort() {
        openInMemoryDriver().use { driver ->
            HouseholdDatabase.Schema.create(driver)
            val plan =
                explainQueryPlan(
                    driver,
                    """
                    SELECT account_id
                    FROM account
                    WHERE account_group_id = '20000000-0000-0000-0000-000000000001'
                    ORDER BY sort_order ASC, normalized_name ASC, account_id ASC;
                    """.trimIndent(),
                )
            assertTrue(
                plan.any { it.contains("idx_account_group_sort") },
                "Expected query plan to use idx_account_group_sort, got: $plan",
            )
            assertFalse(
                plan.any { it.contains("TEMP B-TREE", ignoreCase = true) },
                "Expected no temp B-tree sort in group account query plan, got: $plan",
            )
        }
    }

    @Test
    fun fresh_schema_equals_migrated_schema() {
        val tempDir = Files.createTempDirectory("pfetl-phase19-mig-").toFile()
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
                readTableColumns(freshFile, "account"),
                readTableColumns(migratedFile, "account"),
            )
            assertEquals(
                readTableIndexes(freshFile, "account"),
                readTableIndexes(migratedFile, "account"),
            )
            assertEquals(
                readIndexColumns(freshFile, "idx_account_group_sort"),
                readIndexColumns(migratedFile, "idx_account_group_sort"),
            )
            assertEquals(
                readIndexColumns(freshFile, "idx_account_currency"),
                readIndexColumns(migratedFile, "idx_account_currency"),
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun read_only_driver_reads_accounts_and_rejects_writes_as_read_only_violation() {
        runBlocking {
            val tempDir = Files.createTempDirectory("pfetl-phase19-ro-").toFile()
            try {
                val householdFile = File(tempDir, DatabaseFileNames.HOUSEHOLD_DB)
                val clock = MutableFakeClock(EpochMillis(1_000L))
                val account =
                    Account(
                        id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000050"),
                        name = "Household Cash",
                        groupId = cashGroup.id,
                        currencyId = inr.id,
                        sortOrder = 0,
                        createdAt = EpochMillis(1_000L),
                        updatedAt = EpochMillis(1_000L),
                    )

                openFileDriver(householdFile).use { rwDriver ->
                    HouseholdDatabase.Schema.create(rwDriver)
                    seedParents(rwDriver, clock)
                    val repo = SqlDelightAccountRepository(rwDriver, testDispatchers)
                    assertIs<AppResult.Success<Unit>>(repo.insert(account))
                }

                val roFactory = JvmReadOnlyDatabaseDriverFactory()
                val session =
                    assertIs<AppResult.Success<AccountReadSession>>(
                        openAccountReadSession(
                            driverFactory = roFactory,
                            databasePath = householdFile.absolutePath,
                            dispatchers = testDispatchers,
                        ),
                    ).value

                session.use {
                    assertEquals(
                        account,
                        assertIs<AppResult.Success<Account?>>(it.accounts.get(account.id)).value,
                    )
                    assertEquals(
                        listOf(account),
                        assertIs<AppResult.Success<List<Account>>>(it.accounts.listByGroup(cashGroup.id)).value,
                    )
                    assertEquals(
                        listOf(account),
                        assertIs<AppResult.Success<List<Account>>>(it.accounts.listAll()).value,
                    )
                }

                val rawRoDriver =
                    assertIs<AppResult.Success<SqlDriver>>(
                        roFactory.openReadOnlyDriver(DatabaseKind.HOUSEHOLD, householdFile.absolutePath),
                    ).value
                rawRoDriver.use { driver ->
                    val roWrappedAsWriter = SqlDelightAccountRepository(driver, testDispatchers)
                    val renameAttempt = roWrappedAsWriter.rename(account.id, "Blocked", EpochMillis(2_000L))
                    assertIs<AppError.ReadOnlyViolation>(assertIs<AppResult.Failure>(renameAttempt).error)
                }
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    @Test
    fun synthetic_cash_bank_card_manual_proof_workflow() {
        runBlocking {
            val tempDir = Files.createTempDirectory("pfetl-phase19-proof-").toFile()
            try {
                val dbFile = File(tempDir, DatabaseFileNames.HOUSEHOLD_DB)
                val clock = MutableFakeClock(EpochMillis(1_735_689_600_000L))
                var idCounter = 101
                val idGen =
                    IdGenerator {
                        val suffix = (idCounter++).toString().padStart(12, '0')
                        "30000000-0000-0000-0000-$suffix"
                    }

                openFileDriver(dbFile).use { driver ->
                    HouseholdDatabase.Schema.create(driver)
                    seedParents(driver, clock)
                    val accountRepo = SqlDelightAccountRepository(driver, testDispatchers)
                    val groupRepo = SqlDelightAccountGroupRepository(driver, testDispatchers)
                    val currencyRepo = SqlDelightCurrencyRepository(driver, testDispatchers, clock)

                    val create = CreateAccountUseCase(accountRepo, groupRepo, currencyRepo, idGen, clock)
                    val rename = RenameAccountUseCase(accountRepo, clock)
                    val move = MoveAccountToGroupUseCase(accountRepo, groupRepo, clock)

                    val cash =
                        assertIs<AppResult.Success<Account>>(
                            create(name = "Synthetic Cash", groupId = cashGroup.id, currencyId = inr.id, sortOrder = 0),
                        ).value
                    val bank =
                        assertIs<AppResult.Success<Account>>(
                            create(name = "Synthetic Bank", groupId = bankGroup.id, currencyId = usd.id, sortOrder = 1),
                        ).value
                    val cardNamed =
                        assertIs<AppResult.Success<Account>>(
                            create(
                                name = "Synthetic Card",
                                groupId = cardsGroup.id,
                                currencyId = inr.id,
                                sortOrder = 2,
                            ),
                        ).value

                    // Rename card-named account and move it to Cash group (organization-only)
                    clock.nowMillis = EpochMillis(1_735_689_601_000L)
                    val renamedCard =
                        assertIs<AppResult.Success<Account>>(rename(cardNamed.id, "Synthetic Rewards Card")).value
                    assertEquals(cardNamed.id, renamedCard.id)

                    clock.nowMillis = EpochMillis(1_735_689_602_000L)
                    val movedCard =
                        assertIs<AppResult.Success<Account>>(move(renamedCard.id, cashGroup.id)).value
                    assertEquals(cardNamed.id, movedCard.id)
                    assertEquals(inr.id, movedCard.currencyId)
                    assertEquals(cashGroup.id, movedCard.groupId)
                    assertEquals("Synthetic Rewards Card", movedCard.name)
                    assertEquals(cardNamed.createdAt, movedCard.createdAt)
                    assertEquals(EpochMillis(1_735_689_602_000L), movedCard.updatedAt)

                    // Prove only intended columns exist (no classification/behavior/card/balance columns)
                    assertEquals(cash, assertIs<AppResult.Success<Account?>>(accountRepo.get(cash.id)).value)
                    assertEquals(bank, assertIs<AppResult.Success<Account?>>(accountRepo.get(bank.id)).value)

                    // Prove Currency and Group FK delete restrictions
                    assertFailsWith<SQLException> {
                        driver.execute(null, "DELETE FROM currency WHERE currency_id = ?;", 1) {
                            bindString(0, usd.id.value)
                        }
                    }
                    assertFailsWith<SQLException> {
                        driver.execute(null, "DELETE FROM account_group WHERE account_group_id = ?;", 1) {
                            bindString(0, cashGroup.id.value)
                        }
                    }
                }

                val columns = readTableColumns(dbFile, "account").map { it.substringBefore(':') }
                assertEquals(
                    listOf(
                        "account_id",
                        "name",
                        "normalized_name",
                        "account_group_id",
                        "currency_id",
                        "sort_order",
                        "created_at_epoch_ms",
                        "updated_at_epoch_ms",
                    ),
                    columns,
                )
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    private suspend fun seedParents(
        driver: SqlDriver,
        clock: HouseholdClock,
    ) {
        val groupRepo = SqlDelightAccountGroupRepository(driver, testDispatchers)
        val currencyRepo = SqlDelightCurrencyRepository(driver, testDispatchers, clock)
        listOf(cashGroup, bankGroup, cardsGroup, archivedGroup).forEach { group ->
            assertIs<AppResult.Success<Unit>>(groupRepo.insert(group))
        }
        listOf(inr, usd, archivedEur).forEach { currency ->
            assertIs<AppResult.Success<Unit>>(currencyRepo.insert(currency))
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

    private class MutableFakeClock(
        var nowMillis: EpochMillis,
    ) : HouseholdClock {
        override fun now(): EpochMillis = nowMillis

        override fun today(): HouseholdDate = HouseholdDate(2025, 1, 1)

        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
    }
}
