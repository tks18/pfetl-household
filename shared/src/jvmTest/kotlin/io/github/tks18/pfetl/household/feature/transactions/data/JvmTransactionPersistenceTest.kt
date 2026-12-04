package io.github.tks18.pfetl.household.feature.transactions.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.accounts.application.ArchiveAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.data.SqlDelightAccountGroupRepository
import io.github.tks18.pfetl.household.feature.accounts.data.SqlDelightAccountRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroup
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLifecycle
import io.github.tks18.pfetl.household.feature.currency.data.SqlDelightCurrencyRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.transactions.application.EditOpeningBalanceCommand
import io.github.tks18.pfetl.household.feature.transactions.application.EditOpeningBalanceUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceCommand
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceUseCase
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JvmTransactionPersistenceTest {
    private val testDispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )

    private val cashGroup =
        AccountGroup(
            id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001"),
            name = "Cash",
            sortOrder = 0,
            lifecycle = AccountGroupLifecycle.ACTIVE,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val cardsGroup =
        AccountGroup(
            id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000002"),
            name = "Cards",
            sortOrder = 1,
            lifecycle = AccountGroupLifecycle.ACTIVE,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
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

    private val assetAccount =
        Account(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001"),
            name = "Household Cash",
            groupId = cashGroup.id,
            currencyId = inr.id,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 0,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val liabilityCard =
        Account(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000002"),
            name = "Rewards Credit Card",
            groupId = cardsGroup.id,
            currencyId = inr.id,
            classification = AccountClassification.LIABILITY,
            behavior = AccountBehavior.CREDIT_CARD,
            sortOrder = 1,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val hiddenActiveAccount =
        Account(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000003"),
            name = "Hidden Reserve",
            groupId = cashGroup.id,
            currencyId = usd.id,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 2,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = false,
            includeInTotals = false,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val archivedAccount =
        Account(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000004"),
            name = "Archived Wallet",
            groupId = cashGroup.id,
            currencyId = inr.id,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 3,
            lifecycle = AccountLifecycle.ARCHIVED,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(600L),
        )

    @Test
    fun asset_liability_zero_hidden_and_archived_opening_balance_persistence_rules() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)

                // Zero vs absent
                assertNull(
                    assertIs<AppResult.Success<TransactionRecord?>>(
                        env.transactionRepo.getOpeningBalanceByAccount(assetAccount.id),
                    ).value,
                )

                val zeroRecorded =
                    assertIs<AppResult.Success<TransactionRecord>>(
                        env.setOpening(
                            SetOpeningBalanceCommand(
                                accountId = assetAccount.id,
                                financialDate = HouseholdDate(2025, 1, 1),
                                rawBookBalance = MoneyAmount.zero(inr.code),
                            ),
                        ),
                    ).value
                assertEquals(0L, zeroRecorded.enteredMinorUnits)
                assertEquals(0L, zeroRecorded.accountDeltaMinor)
                assertNotNull(
                    assertIs<AppResult.Success<TransactionRecord?>>(
                        env.transactionRepo.getOpeningBalanceByAccount(assetAccount.id),
                    ).value,
                )

                // Hidden active account allowed
                val hiddenRecorded =
                    assertIs<AppResult.Success<TransactionRecord>>(
                        env.setOpening(
                            SetOpeningBalanceCommand(
                                accountId = hiddenActiveAccount.id,
                                financialDate = HouseholdDate(2025, 1, 2),
                                rawBookBalance = MoneyAmount(-12_500L, usd.code),
                            ),
                        ),
                    ).value
                assertEquals(-12_500L, hiddenRecorded.accountDeltaMinor)
                assertEquals(usd.id, hiddenRecorded.currencyId)

                // Currency mismatch rejected
                val mismatch =
                    env.setOpening(
                        SetOpeningBalanceCommand(
                            accountId = liabilityCard.id,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(-5_000L, usd.code),
                        ),
                    )
                assertIs<AppError.Validation>(assertIs<AppResult.Failure>(mismatch).error)

                // Archived account rejected
                val archivedResult =
                    env.setOpening(
                        SetOpeningBalanceCommand(
                            accountId = archivedAccount.id,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(1_000L, inr.code),
                        ),
                    )
                val archivedErr = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(archivedResult).error)
                assertEquals(ValidationReason.INVALID_STATE, archivedErr.reason)
            }
        }
    }

    @Test
    fun second_opening_balance_rejected_atomically_and_by_partial_unique_index() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)

                val first =
                    assertIs<AppResult.Success<TransactionRecord>>(
                        env.setOpening(
                            SetOpeningBalanceCommand(
                                accountId = assetAccount.id,
                                financialDate = HouseholdDate(2025, 1, 1),
                                rawBookBalance = MoneyAmount(10_000L, inr.code),
                            ),
                        ),
                    ).value

                val secondViaUseCase =
                    env.setOpening(
                        SetOpeningBalanceCommand(
                            accountId = assetAccount.id,
                            financialDate = HouseholdDate(2025, 1, 2),
                            rawBookBalance = MoneyAmount(20_000L, inr.code),
                        ),
                    )
                val conflict = assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(secondViaUseCase).error)
                assertEquals("duplicate_opening_balance", conflict.reason)

                val sqlEx =
                    assertFailsWith<SQLException> {
                        insertRawTransactionRow(
                            driver = driver,
                            transactionId = "40000000-0000-0000-0000-000000000901",
                            kind = "OPENING_BALANCE",
                            financialDate = "2025-01-03",
                            accountId = assetAccount.id.value,
                            currencyId = inr.id.value,
                            enteredMinorUnits = 500L,
                            accountDeltaMinor = 500L,
                        )
                    }
                assertTrue(sqlEx.message.orEmpty().contains("UNIQUE", ignoreCase = true))

                assertEquals(
                    first,
                    assertIs<AppResult.Success<TransactionRecord?>>(
                        env.transactionRepo.getOpeningBalanceByAccount(assetAccount.id),
                    ).value,
                )
            }
        }
    }

    @Test
    fun account_and_currency_fk_restrict_delete() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)
                assertIs<AppResult.Success<TransactionRecord>>(
                    env.setOpening(
                        SetOpeningBalanceCommand(
                            accountId = assetAccount.id,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(10_000L, inr.code),
                        ),
                    ),
                )

                val accountFkEx =
                    assertFailsWith<SQLException> {
                        driver.execute(null, "DELETE FROM account WHERE account_id = ?;", 1) {
                            bindString(0, assetAccount.id.value)
                        }
                    }
                assertTrue(accountFkEx.message.orEmpty().contains("FOREIGN KEY", ignoreCase = true))

                val currencyFkEx =
                    assertFailsWith<SQLException> {
                        driver.execute(null, "DELETE FROM currency WHERE currency_id = ?;", 1) {
                            bindString(0, inr.id.value)
                        }
                    }
                assertTrue(currencyFkEx.message.orEmpty().contains("FOREIGN KEY", ignoreCase = true))
            }
        }
    }

    @Test
    fun corrupt_db_row_fails_mapping_visibly() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)
                val badKindId = TransactionId.fromTrusted("40000000-0000-0000-0000-000000000701")
                val badDeltaId = TransactionId.fromTrusted("40000000-0000-0000-0000-000000000702")

                driver.execute(null, "PRAGMA ignore_check_constraints = ON;", 0)
                insertRawTransactionRow(
                    driver = driver,
                    transactionId = badKindId.value,
                    kind = "INCOME",
                    financialDate = "2025-01-01",
                    accountId = assetAccount.id.value,
                    currencyId = inr.id.value,
                    enteredMinorUnits = 1_000L,
                    accountDeltaMinor = 1_000L,
                )
                insertRawTransactionRow(
                    driver = driver,
                    transactionId = badDeltaId.value,
                    kind = "OPENING_BALANCE",
                    financialDate = "2025-01-01",
                    accountId = liabilityCard.id.value,
                    currencyId = inr.id.value,
                    enteredMinorUnits = 5_000L,
                    accountDeltaMinor = -5_000L,
                )
                driver.execute(null, "PRAGMA ignore_check_constraints = OFF;", 0)

                val badKindErr =
                    assertIs<AppError.StorageFailure>(
                        assertIs<AppResult.Failure>(env.transactionRepo.get(badKindId)).error,
                    )
                assertTrue(badKindErr.message.contains("Unsupported TransactionKind"))

                val badDeltaErr =
                    assertIs<AppError.StorageFailure>(
                        assertIs<AppResult.Failure>(env.transactionRepo.get(badDeltaId)).error,
                    )
                assertTrue(badDeltaErr.message.contains("entered_minor_units"))
            }
        }
    }

    @Test
    fun query_plan_uses_opening_and_account_date_indexes() {
        openInMemoryDriver().use { driver ->
            HouseholdDatabase.Schema.create(driver)

            val openingPlan =
                explainQueryPlan(
                    driver,
                    """
                    SELECT transaction_id
                    FROM transaction_record
                    WHERE account_id = '30000000-0000-0000-0000-000000000001'
                      AND kind = 'OPENING_BALANCE';
                    """.trimIndent(),
                )
            assertTrue(
                openingPlan.any {
                    it.contains("idx_transaction_one_opening_per_account") ||
                        it.contains("idx_transaction_account_date")
                },
                "Expected index lookup for opening balance query, got: $openingPlan",
            )
            assertFalse(openingPlan.any { it.contains("TEMP B-TREE", ignoreCase = true) })
        }
    }

    @Test
    fun fresh_schema_matches_migrated_schema() {
        val tempDir = Files.createTempDirectory("pfetl-phase22-mig-").toFile()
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
                readTableColumns(freshFile, "transaction_record"),
                readTableColumns(migratedFile, "transaction_record"),
            )
            assertEquals(
                readTableIndexes(freshFile, "transaction_record"),
                readTableIndexes(migratedFile, "transaction_record"),
            )
            for (indexName in listOf(
                "idx_transaction_one_opening_per_account",
                "idx_transaction_account_date",
            )) {
                assertEquals(
                    readIndexColumns(freshFile, indexName),
                    readIndexColumns(migratedFile, indexName),
                    "Index columns differed for $indexName",
                )
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun read_only_driver_reads_opening_balance_and_rejects_writes_as_read_only_violation() {
        runBlocking {
            val tempDir = Files.createTempDirectory("pfetl-phase22-ro-").toFile()
            try {
                val householdFile = File(tempDir, DatabaseFileNames.HOUSEHOLD_DB)
                lateinit var savedRecord: TransactionRecord

                openFileDriver(householdFile).use { rwDriver ->
                    val env = setupSchemaAndUseCases(rwDriver)
                    savedRecord =
                        assertIs<AppResult.Success<TransactionRecord>>(
                            env.setOpening(
                                SetOpeningBalanceCommand(
                                    accountId = liabilityCard.id,
                                    financialDate = HouseholdDate(2025, 1, 1),
                                    rawBookBalance = MoneyAmount(-5_000L, inr.code),
                                ),
                            ),
                        ).value
                }

                val roFactory = JvmReadOnlyDatabaseDriverFactory()
                val session =
                    assertIs<AppResult.Success<TransactionReadSession>>(
                        openTransactionReadSession(
                            driverFactory = roFactory,
                            databasePath = householdFile.absolutePath,
                            dispatchers = testDispatchers,
                        ),
                    ).value

                session.use {
                    assertEquals(
                        savedRecord,
                        assertIs<AppResult.Success<TransactionRecord?>>(it.transactions.get(savedRecord.id)).value,
                    )
                    assertEquals(
                        savedRecord,
                        assertIs<AppResult.Success<TransactionRecord?>>(
                            it.transactions.getOpeningBalanceByAccount(liabilityCard.id),
                        ).value,
                    )
                }

                val rawRoDriver =
                    assertIs<AppResult.Success<SqlDriver>>(
                        roFactory.openReadOnlyDriver(DatabaseKind.HOUSEHOLD, householdFile.absolutePath),
                    ).value
                rawRoDriver.use { driver ->
                    val roWrappedAsWriter = SqlDelightTransactionRepository(driver, testDispatchers)
                    val writeAttempt =
                        roWrappedAsWriter.updateOpeningBalancePreservingId(
                            accountId = liabilityCard.id,
                            expectedTransactionId = savedRecord.id,
                            financialDate = HouseholdDate(2025, 1, 2),
                            occurredAt = null,
                            rawBookBalance = MoneyAmount(-4_000L, inr.code),
                            updatedAt = EpochMillis(2_000L),
                        )
                    assertIs<AppError.ReadOnlyViolation>(assertIs<AppResult.Failure>(writeAttempt).error)
                }
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    @Test
    fun phase_22_manual_proof_opening_balance_sequence() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)

                // 1. Create ASSET Account & set +10000 raw minor units
                val assetOpening =
                    assertIs<AppResult.Success<TransactionRecord>>(
                        env.setOpening(
                            SetOpeningBalanceCommand(
                                accountId = assetAccount.id,
                                financialDate = HouseholdDate(2025, 1, 1),
                                rawBookBalance = MoneyAmount(10_000L, inr.code),
                            ),
                        ),
                    ).value

                // 2. Create LIABILITY Account & set -5000 raw minor units
                val liabilityOpening =
                    assertIs<AppResult.Success<TransactionRecord>>(
                        env.setOpening(
                            SetOpeningBalanceCommand(
                                accountId = liabilityCard.id,
                                financialDate = HouseholdDate(2025, 1, 1),
                                rawBookBalance = MoneyAmount(-5_000L, inr.code),
                            ),
                        ),
                    ).value

                // 3. Prove no classification-based sign rewrite occurred
                assertEquals(10_000L, assetOpening.enteredMinorUnits)
                assertEquals(10_000L, assetOpening.accountDeltaMinor)
                assertEquals(-5_000L, liabilityOpening.enteredMinorUnits)
                assertEquals(-5_000L, liabilityOpening.accountDeltaMinor)

                // 4. Edit liability opening to -4500 & prove TransactionId unchanged
                env.clock.nowMillis = EpochMillis(2_000L)
                val editedLiability =
                    assertIs<AppResult.Success<TransactionRecord>>(
                        env.editOpening(
                            EditOpeningBalanceCommand(
                                accountId = liabilityCard.id,
                                transactionId = liabilityOpening.id,
                                financialDate = HouseholdDate(2025, 1, 3),
                                rawBookBalance = MoneyAmount(-4_500L, inr.code),
                            ),
                        ),
                    ).value
                assertEquals(liabilityOpening.id, editedLiability.id)
                assertEquals(liabilityOpening.currencyId, editedLiability.currencyId)
                assertEquals(-4_500L, editedLiability.accountDeltaMinor)

                // 5. Attempt second opening row & observe rejection
                val duplicateAttempt =
                    env.setOpening(
                        SetOpeningBalanceCommand(
                            accountId = liabilityCard.id,
                            financialDate = HouseholdDate(2025, 1, 4),
                            rawBookBalance = MoneyAmount(-1_000L, inr.code),
                        ),
                    )
                assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(duplicateAttempt).error)

                // 6. Archive account & prove opening row remains readable while mutations are blocked
                env.clock.nowMillis = EpochMillis(3_000L)
                val archivedCard =
                    assertIs<AppResult.Success<Account>>(env.archiveAccount(liabilityCard.id)).value
                assertEquals(AccountLifecycle.ARCHIVED, archivedCard.lifecycle)

                val readableAfterArchive =
                    assertIs<AppResult.Success<TransactionRecord?>>(
                        env.transactionRepo.getOpeningBalanceByAccount(liabilityCard.id),
                    ).value
                assertEquals(editedLiability, readableAfterArchive)

                val blockedEditAfterArchive =
                    env.editOpening(
                        EditOpeningBalanceCommand(
                            accountId = liabilityCard.id,
                            financialDate = HouseholdDate(2025, 1, 5),
                            rawBookBalance = MoneyAmount(-3_000L, inr.code),
                        ),
                    )
                assertIs<AppError.Validation>(assertIs<AppResult.Failure>(blockedEditAfterArchive).error)
            }
        }
    }

    private suspend fun setupSchemaAndUseCases(driver: SqlDriver): PersistenceTestEnv {
        HouseholdDatabase.Schema.create(driver)
        val clock = MutableFakeClock(EpochMillis(1_000L))
        val groupRepo = SqlDelightAccountGroupRepository(driver, testDispatchers)
        val currencyRepo = SqlDelightCurrencyRepository(driver, testDispatchers, clock)
        val accountRepo = SqlDelightAccountRepository(driver, testDispatchers)
        val transactionRepo = SqlDelightTransactionRepository(driver, testDispatchers)

        listOf(cashGroup, cardsGroup).forEach { group ->
            assertIs<AppResult.Success<Unit>>(groupRepo.insert(group))
        }
        listOf(inr, usd).forEach { currency ->
            assertIs<AppResult.Success<Unit>>(currencyRepo.insert(currency))
        }
        listOf(assetAccount, liabilityCard, hiddenActiveAccount, archivedAccount).forEach { account ->
            assertIs<AppResult.Success<Unit>>(accountRepo.insert(account))
        }

        var idCounter = 1
        val idGen =
            IdGenerator {
                val suffix = (idCounter++).toString().padStart(12, '0')
                "40000000-0000-0000-0000-$suffix"
            }

        return PersistenceTestEnv(
            clock = clock,
            transactionRepo = transactionRepo,
            setOpening = SetOpeningBalanceUseCase(transactionRepo, accountRepo, currencyRepo, idGen, clock),
            editOpening = EditOpeningBalanceUseCase(transactionRepo, accountRepo, currencyRepo, clock),
            archiveAccount = ArchiveAccountUseCase(accountRepo, clock),
        )
    }

    private fun insertRawTransactionRow(
        driver: SqlDriver,
        transactionId: String,
        kind: String,
        financialDate: String,
        accountId: String,
        currencyId: String,
        enteredMinorUnits: Long,
        accountDeltaMinor: Long,
    ) {
        driver.execute(
            identifier = null,
            sql =
                """
                INSERT INTO transaction_record(
                    transaction_id,
                    kind,
                    financial_date,
                    occurred_at_epoch_ms,
                    account_id,
                    currency_id,
                    entered_minor_units,
                    account_delta_minor,
                    created_at_epoch_ms,
                    updated_at_epoch_ms
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
                """.trimIndent(),
            parameters = 10,
        ) {
            bindString(0, transactionId)
            bindString(1, kind)
            bindString(2, financialDate)
            bindLong(3, null)
            bindString(4, accountId)
            bindString(5, currencyId)
            bindLong(6, enteredMinorUnits)
            bindLong(7, accountDeltaMinor)
            bindLong(8, 1_000L)
            bindLong(9, 1_000L)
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

    private class PersistenceTestEnv(
        val clock: MutableFakeClock,
        val transactionRepo: SqlDelightTransactionRepository,
        val setOpening: SetOpeningBalanceUseCase,
        val editOpening: EditOpeningBalanceUseCase,
        val archiveAccount: ArchiveAccountUseCase,
    )

    private class MutableFakeClock(
        var nowMillis: EpochMillis,
    ) : HouseholdClock {
        override fun now(): EpochMillis = nowMillis

        override fun today(): HouseholdDate = HouseholdDate(2025, 1, 1)

        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
    }
}
