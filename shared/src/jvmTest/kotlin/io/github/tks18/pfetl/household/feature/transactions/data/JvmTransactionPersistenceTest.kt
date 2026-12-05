package io.github.tks18.pfetl.household.feature.transactions.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.accounts.application.AccountBalanceService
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
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLedgerProjection
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountPosition
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountRawBalance
import io.github.tks18.pfetl.household.feature.categories.data.SqlDelightCategoryRepository
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryLifecycle
import io.github.tks18.pfetl.household.feature.currency.data.SqlDelightCurrencyRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.tags.data.SqlDelightTagReadRepository
import io.github.tks18.pfetl.household.feature.tags.data.SqlDelightTagRepository
import io.github.tks18.pfetl.household.feature.tags.domain.Tag
import io.github.tks18.pfetl.household.feature.tags.domain.TagId
import io.github.tks18.pfetl.household.feature.tags.domain.TagLifecycle
import io.github.tks18.pfetl.household.feature.transactions.application.EditOpeningBalanceCommand
import io.github.tks18.pfetl.household.feature.transactions.application.EditOpeningBalanceUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceCommand
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceUseCase
import io.github.tks18.pfetl.household.feature.transactions.domain.CanonicalTransactionPolicy
import io.github.tks18.pfetl.household.feature.transactions.domain.DerivedTransactionSemantics
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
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
                val badStatusId = TransactionId.fromTrusted("40000000-0000-0000-0000-000000000703")
                val badExpenseId = TransactionId.fromTrusted("40000000-0000-0000-0000-000000000704")

                driver.execute(null, "PRAGMA ignore_check_constraints = ON;", 0)
                insertRawTransactionRow(
                    driver = driver,
                    transactionId = badKindId.value,
                    kind = "REFUND",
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
                insertRawTransactionRow(
                    driver = driver,
                    transactionId = badStatusId.value,
                    kind = "INCOME",
                    status = "DELETED",
                    financialDate = "2025-01-01",
                    accountId = assetAccount.id.value,
                    currencyId = inr.id.value,
                    enteredMinorUnits = 500L,
                    accountDeltaMinor = 500L,
                )
                insertRawTransactionRow(
                    driver = driver,
                    transactionId = badExpenseId.value,
                    kind = "EXPENSE",
                    status = "POSTED",
                    financialDate = "2025-01-01",
                    accountId = assetAccount.id.value,
                    currencyId = inr.id.value,
                    enteredMinorUnits = 500L,
                    accountDeltaMinor = 500L,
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

                val badStatusErr =
                    assertIs<AppError.StorageFailure>(
                        assertIs<AppResult.Failure>(env.transactionRepo.get(badStatusId)).error,
                    )
                assertTrue(badStatusErr.message.contains("Unsupported TransactionStatus"))

                val badExpenseErr =
                    assertIs<AppError.StorageFailure>(
                        assertIs<AppResult.Failure>(env.transactionRepo.get(badExpenseId)).error,
                    )
                assertTrue(badExpenseErr.message.contains("EXPENSE"))
            }
        }
    }

    @Test
    fun query_plan_uses_opening_and_canonical_status_indexes() {
        openInMemoryDriver().use { driver ->
            HouseholdDatabase.Schema.create(driver)

            val openingPlan =
                explainQueryPlan(
                    driver,
                    """
                    SELECT transaction_id
                    FROM transaction_record
                    WHERE account_id = '30000000-0000-0000-0000-000000000001'
                      AND kind = 'OPENING_BALANCE'
                      AND status = 'POSTED';
                    """.trimIndent(),
                )
            assertTrue(
                openingPlan.any {
                    it.contains("idx_transaction_one_opening_per_account") ||
                        it.contains("idx_transaction_account_status_date")
                },
                "Expected index lookup for opening balance query, got: $openingPlan",
            )
            assertFalse(openingPlan.any { it.contains("TEMP B-TREE", ignoreCase = true) })

            val kindPlan =
                explainQueryPlan(
                    driver,
                    """
                    SELECT transaction_id
                    FROM transaction_record
                    WHERE kind = 'EXPENSE'
                      AND status = 'POSTED'
                      AND financial_date >= '2025-01-01';
                    """.trimIndent(),
                )
            assertTrue(
                kindPlan.any { it.contains("idx_transaction_kind_status_date") },
                "Expected idx_transaction_kind_status_date for kind/status/date query, got: $kindPlan",
            )

            val categoryPlan =
                explainQueryPlan(
                    driver,
                    """
                    SELECT transaction_id
                    FROM transaction_record
                    WHERE category_id = '50000000-0000-0000-0000-000000000001'
                      AND status = 'POSTED'
                      AND financial_date >= '2025-01-01';
                    """.trimIndent(),
                )
            assertTrue(
                categoryPlan.any { it.contains("idx_transaction_category_status_date") },
                "Expected idx_transaction_category_status_date for category/status/date query, got: $categoryPlan",
            )
        }
    }

    @Test
    fun fresh_schema_matches_migrated_schema() {
        val tempDir = Files.createTempDirectory("pfetl-phase27-mig-").toFile()
        try {
            val freshFile = File(tempDir, "fresh.db")
            val migratedFile = File(tempDir, "migrated.db")

            openFileDriver(freshFile).use { driver ->
                HouseholdDatabase.Schema.create(driver)
            }

            openFileDriver(migratedFile).use { driver ->
                driver.execute(
                    null,
                    "CREATE TABLE household_platform_probe(" +
                        "probe_id TEXT NOT NULL PRIMARY KEY, text_value TEXT NOT NULL);",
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
                "idx_transaction_account_status_date",
                "idx_transaction_kind_status_date",
                "idx_transaction_category_status_date",
            )) {
                assertEquals(
                    readIndexColumns(freshFile, indexName),
                    readIndexColumns(migratedFile, indexName),
                    "Index columns differed for $indexName",
                )
            }

            assertEquals(
                readTableColumns(freshFile, "transaction_tag"),
                readTableColumns(migratedFile, "transaction_tag"),
            )
            assertEquals(
                readTableIndexes(freshFile, "transaction_tag"),
                readTableIndexes(migratedFile, "transaction_tag"),
            )
            assertEquals(
                readIndexColumns(freshFile, "idx_transaction_tag_tag_id"),
                readIndexColumns(migratedFile, "idx_transaction_tag_tag_id"),
            )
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

    @Test
    fun voided_and_posted_transactions_participate_correctly_in_balance_queries() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)
                val (incomeCat, expenseCat) = seedCategories(driver)

                assertIs<AppResult.Success<TransactionRecord>>(
                    env.setOpening(
                        SetOpeningBalanceCommand(
                            accountId = assetAccount.id,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(1_000L, inr.code),
                        ),
                    ),
                )
                val postedIncomeId = "45000000-0000-0000-0000-000000000001"
                val postedExpenseId = "45000000-0000-0000-0000-000000000002"
                val voidedExpenseId = "45000000-0000-0000-0000-000000000003"
                val voidedCardExpenseId = "45000000-0000-0000-0000-000000000004"

                insertRawTransactionRow(
                    driver = driver,
                    transactionId = postedIncomeId,
                    kind = "INCOME",
                    status = "POSTED",
                    financialDate = "2025-01-02",
                    accountId = assetAccount.id.value,
                    currencyId = inr.id.value,
                    categoryId = incomeCat.id.value,
                    enteredMinorUnits = 2_000L,
                    accountDeltaMinor = 2_000L,
                )
                insertRawTransactionRow(
                    driver = driver,
                    transactionId = postedExpenseId,
                    kind = "EXPENSE",
                    status = "POSTED",
                    financialDate = "2025-01-03",
                    accountId = assetAccount.id.value,
                    currencyId = inr.id.value,
                    categoryId = expenseCat.id.value,
                    enteredMinorUnits = 500L,
                    accountDeltaMinor = -500L,
                )
                insertRawTransactionRow(
                    driver = driver,
                    transactionId = voidedExpenseId,
                    kind = "EXPENSE",
                    status = "VOIDED",
                    financialDate = "2025-01-03",
                    accountId = assetAccount.id.value,
                    currencyId = inr.id.value,
                    categoryId = expenseCat.id.value,
                    enteredMinorUnits = 9_999L,
                    accountDeltaMinor = -9_999L,
                    updatedAtEpochMs = 2_000L,
                    voidedAtEpochMs = 2_000L,
                )
                insertRawTransactionRow(
                    driver = driver,
                    transactionId = voidedCardExpenseId,
                    kind = "EXPENSE",
                    status = "VOIDED",
                    financialDate = "2025-01-03",
                    accountId = liabilityCard.id.value,
                    currencyId = inr.id.value,
                    categoryId = expenseCat.id.value,
                    enteredMinorUnits = 4_000L,
                    accountDeltaMinor = -4_000L,
                    updatedAtEpochMs = 2_000L,
                    voidedAtEpochMs = 2_000L,
                )

                // Asset balance = 1_000 + 2_000 - 500 = 2_500 (VOIDED -9_999 excluded)
                val singleBalance =
                    assertIs<AppResult.Success<AccountRawBalance>>(
                        env.balanceService.getRawBalance(assetAccount.id),
                    ).value
                assertEquals(2_500L, singleBalance.amount.minorUnits)

                val asOfBalance =
                    assertIs<AppResult.Success<AccountRawBalance>>(
                        env.balanceService.getRawBalance(assetAccount.id, HouseholdDate(2025, 1, 2)),
                    ).value
                assertEquals(3_000L, asOfBalance.amount.minorUnits)

                // Liability with only VOIDED transaction has 0 balance
                val cardPos =
                    assertIs<AppResult.Success<AccountPosition>>(
                        env.balanceService.getPosition(liabilityCard.id),
                    ).value
                assertEquals(0L, cardPos.rawBalance.minorUnits)

                val batchAll =
                    assertIs<AppResult.Success<List<AccountPosition>>>(
                        env.balanceService.getAllPositions(),
                    ).value
                assertEquals(
                    2_500L,
                    batchAll.first { it.accountId == assetAccount.id }.rawBalance.minorUnits,
                )
                assertEquals(
                    0L,
                    batchAll.first { it.accountId == liabilityCard.id }.rawBalance.minorUnits,
                )

                // VOIDED record remains durably readable via repository
                val retainedVoid =
                    assertIs<AppResult.Success<TransactionRecord?>>(
                        env.transactionRepo.get(TransactionId.fromTrusted(voidedExpenseId)),
                    ).value
                assertNotNull(retainedVoid)
                assertEquals(TransactionStatus.VOIDED, retainedVoid.status)
                assertEquals(EpochMillis(2_000L), retainedVoid.voidedAt)
                assertEquals(9_999L, retainedVoid.enteredMinorUnits)
                assertEquals(-9_999L, retainedVoid.accountDeltaMinor)
                assertEquals(expenseCat.id, retainedVoid.categoryId)
            }
        }
    }

    @Test
    fun opening_balance_rows_survive_v11_to_v12_schema_migration() {
        runBlocking {
            val tempDir = Files.createTempDirectory("pfetl-phase27-v11-").toFile()
            try {
                val migratedFile = File(tempDir, "household_v11.db")
                lateinit var preMigrationAssetOpening: TransactionRecord
                lateinit var preMigrationCardOpening: TransactionRecord
                lateinit var preMigrationZeroOpening: TransactionRecord

                openFileDriver(migratedFile).use { driver ->
                    driver.execute(
                        null,
                        "CREATE TABLE household_platform_probe(" +
                            "probe_id TEXT NOT NULL PRIMARY KEY, text_value TEXT NOT NULL);",
                        0,
                    )
                    HouseholdDatabase.Schema.migrate(driver, 1L, 11L)

                    val clock = MutableFakeClock(EpochMillis(1_000L))
                    val groupRepo = SqlDelightAccountGroupRepository(driver, testDispatchers)
                    val currencyRepo = SqlDelightCurrencyRepository(driver, testDispatchers, clock)
                    val accountRepo = SqlDelightAccountRepository(driver, testDispatchers)

                    listOf(cashGroup, cardsGroup).forEach { assertIs<AppResult.Success<Unit>>(groupRepo.insert(it)) }
                    listOf(inr, usd).forEach { assertIs<AppResult.Success<Unit>>(currencyRepo.insert(it)) }
                    listOf(assetAccount, liabilityCard, hiddenActiveAccount).forEach {
                        assertIs<AppResult.Success<Unit>>(accountRepo.insert(it))
                    }

                    // Insert v11 10-column opening balance rows directly at schema v11
                    insertV11OpeningRow(
                        driver = driver,
                        transactionId = "46000000-0000-0000-0000-000000000001",
                        financialDate = "2025-01-01",
                        accountId = assetAccount.id.value,
                        currencyId = inr.id.value,
                        amountMinor = 10_000L,
                    )
                    insertV11OpeningRow(
                        driver = driver,
                        transactionId = "46000000-0000-0000-0000-000000000002",
                        financialDate = "2025-01-01",
                        accountId = liabilityCard.id.value,
                        currencyId = inr.id.value,
                        amountMinor = -5_000L,
                    )
                    insertV11OpeningRow(
                        driver = driver,
                        transactionId = "46000000-0000-0000-0000-000000000003",
                        financialDate = "2025-01-02",
                        accountId = hiddenActiveAccount.id.value,
                        currencyId = usd.id.value,
                        amountMinor = 0L,
                    )

                    HouseholdDatabase.Schema.migrate(driver, 11L, HouseholdDatabase.Schema.version)

                    val txRepo = SqlDelightTransactionRepository(driver, testDispatchers)
                    preMigrationAssetOpening =
                        assertNotNull(
                            assertIs<AppResult.Success<TransactionRecord?>>(
                                txRepo.getOpeningBalanceByAccount(assetAccount.id),
                            ).value,
                        )
                    preMigrationCardOpening =
                        assertNotNull(
                            assertIs<AppResult.Success<TransactionRecord?>>(
                                txRepo.getOpeningBalanceByAccount(liabilityCard.id),
                            ).value,
                        )
                    preMigrationZeroOpening =
                        assertNotNull(
                            assertIs<AppResult.Success<TransactionRecord?>>(
                                txRepo.getOpeningBalanceByAccount(hiddenActiveAccount.id),
                            ).value,
                        )

                    assertEquals(TransactionStatus.POSTED, preMigrationAssetOpening.status)
                    assertEquals(10_000L, preMigrationAssetOpening.enteredMinorUnits)
                    assertEquals(10_000L, preMigrationAssetOpening.accountDeltaMinor)
                    assertNull(preMigrationAssetOpening.categoryId)
                    assertNull(preMigrationAssetOpening.voidedAt)

                    assertEquals(TransactionStatus.POSTED, preMigrationCardOpening.status)
                    assertEquals(-5_000L, preMigrationCardOpening.enteredMinorUnits)
                    assertEquals(-5_000L, preMigrationCardOpening.accountDeltaMinor)

                    assertEquals(TransactionStatus.POSTED, preMigrationZeroOpening.status)
                    assertEquals(0L, preMigrationZeroOpening.accountDeltaMinor)

                    val balanceService = AccountBalanceService(accountRepo, currencyRepo, txRepo)
                    val cardPos =
                        assertIs<AppResult.Success<AccountPosition>>(
                            balanceService.getPosition(liabilityCard.id),
                        ).value
                    assertEquals(-5_000L, cardPos.rawBalance.minorUnits)
                    assertEquals(5_000L, cardPos.classificationAmount.minorUnits)
                }
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    @Test
    fun sql_check_constraints_nullable_category_seam_and_category_fk_restrict_work() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)
                val (incomeCat, expenseCat) = seedCategories(driver)

                // Invalid kind rejected
                assertFailsWith<SQLException> {
                    insertRawTransactionRow(
                        driver = driver,
                        transactionId = "47000000-0000-0000-0000-000000000001",
                        kind = "CARD_PURCHASE",
                        financialDate = "2025-01-01",
                        accountId = assetAccount.id.value,
                        currencyId = inr.id.value,
                        enteredMinorUnits = 100L,
                        accountDeltaMinor = -100L,
                    )
                }

                // EXPENSE with Long.MIN_VALUE rejected by CHECK constraint
                assertFailsWith<SQLException> {
                    insertRawTransactionRow(
                        driver = driver,
                        transactionId = "47000000-0000-0000-0000-000000000002",
                        kind = "EXPENSE",
                        financialDate = "2025-01-01",
                        accountId = assetAccount.id.value,
                        currencyId = inr.id.value,
                        categoryId = expenseCat.id.value,
                        enteredMinorUnits = Long.MIN_VALUE,
                        accountDeltaMinor = Long.MIN_VALUE,
                    )
                }

                // TRANSFER_OUT / OPENING_BALANCE with non-null category_id rejected
                assertFailsWith<SQLException> {
                    insertRawTransactionRow(
                        driver = driver,
                        transactionId = "47000000-0000-0000-0000-000000000003",
                        kind = "TRANSFER_OUT",
                        financialDate = "2025-01-01",
                        accountId = assetAccount.id.value,
                        currencyId = inr.id.value,
                        categoryId = expenseCat.id.value,
                        enteredMinorUnits = 100L,
                        accountDeltaMinor = -100L,
                    )
                }

                // VOIDED without voided_at_epoch_ms rejected
                assertFailsWith<SQLException> {
                    insertRawTransactionRow(
                        driver = driver,
                        transactionId = "47000000-0000-0000-0000-000000000004",
                        kind = "INCOME",
                        status = "VOIDED",
                        financialDate = "2025-01-01",
                        accountId = assetAccount.id.value,
                        currencyId = inr.id.value,
                        categoryId = incomeCat.id.value,
                        enteredMinorUnits = 100L,
                        accountDeltaMinor = 100L,
                        voidedAtEpochMs = null,
                    )
                }

                // Physical nullable category_id seam supports historical unresolved INCOME/EXPENSE provenance
                val legacyUnresolvedId = TransactionId.fromTrusted("47000000-0000-0000-0000-000000000005")
                insertRawTransactionRow(
                    driver = driver,
                    transactionId = legacyUnresolvedId.value,
                    kind = "EXPENSE",
                    financialDate = "2025-01-01",
                    accountId = assetAccount.id.value,
                    currencyId = inr.id.value,
                    categoryId = null,
                    enteredMinorUnits = 250L,
                    accountDeltaMinor = -250L,
                )
                val unresolvedRow =
                    assertNotNull(
                        assertIs<AppResult.Success<TransactionRecord?>>(
                            env.transactionRepo.get(legacyUnresolvedId),
                        ).value,
                    )
                assertNull(unresolvedRow.categoryId)

                // Referenced category cannot be deleted (ON DELETE RESTRICT)
                insertRawTransactionRow(
                    driver = driver,
                    transactionId = "47000000-0000-0000-0000-000000000006",
                    kind = "EXPENSE",
                    financialDate = "2025-01-02",
                    accountId = assetAccount.id.value,
                    currencyId = inr.id.value,
                    categoryId = expenseCat.id.value,
                    enteredMinorUnits = 300L,
                    accountDeltaMinor = -300L,
                )
                val catFkEx =
                    assertFailsWith<SQLException> {
                        driver.execute(null, "DELETE FROM category WHERE category_id = ?;", 1) {
                            bindString(0, expenseCat.id.value)
                        }
                    }
                assertTrue(catFkEx.message.orEmpty().contains("FOREIGN KEY", ignoreCase = true))
            }
        }
    }

    @Test
    fun transaction_tag_relation_enforces_pk_fks_cascade_restrict_and_is_referenced() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)
                val (_, expenseCat) = seedCategories(driver)
                val tagRepo = SqlDelightTagRepository(driver, testDispatchers)
                val tagReadRepo = SqlDelightTagReadRepository(driver, testDispatchers)

                val travelTag =
                    Tag(
                        id = TagId.fromTrusted("60000000-0000-0000-0000-000000000001"),
                        name = "Travel",
                        sortOrder = 0,
                        lifecycle = TagLifecycle.ACTIVE,
                        visibleInSelectors = true,
                        createdAt = EpochMillis(1_000L),
                        updatedAt = EpochMillis(1_000L),
                    )
                assertIs<AppResult.Success<Unit>>(tagRepo.insert(travelTag))
                assertFalse(assertIs<AppResult.Success<Boolean>>(tagReadRepo.isReferenced(travelTag.id)).value)

                val txId = "48000000-0000-0000-0000-000000000001"
                insertRawTransactionRow(
                    driver = driver,
                    transactionId = txId,
                    kind = "EXPENSE",
                    financialDate = "2025-01-05",
                    accountId = assetAccount.id.value,
                    currencyId = inr.id.value,
                    categoryId = expenseCat.id.value,
                    enteredMinorUnits = 800L,
                    accountDeltaMinor = -800L,
                )

                // Link tag to transaction
                driver.execute(
                    null,
                    "INSERT INTO transaction_tag(transaction_id, tag_id, sort_order) VALUES (?, ?, 0);",
                    2,
                ) {
                    bindString(0, txId)
                    bindString(1, travelTag.id.value)
                }
                assertTrue(assertIs<AppResult.Success<Boolean>>(tagReadRepo.isReferenced(travelTag.id)).value)

                // Duplicate (transaction_id, tag_id) primary key rejected
                val dupEx =
                    assertFailsWith<SQLException> {
                        driver.execute(
                            null,
                            "INSERT INTO transaction_tag(transaction_id, tag_id, sort_order) VALUES (?, ?, 1);",
                            2,
                        ) {
                            bindString(0, txId)
                            bindString(1, travelTag.id.value)
                        }
                    }
                assertTrue(
                    dupEx.message.orEmpty().contains("UNIQUE", ignoreCase = true) ||
                        dupEx.message.orEmpty().contains("PRIMARY KEY", ignoreCase = true),
                )

                // Missing transaction_id / missing tag_id rejected by FK
                assertFailsWith<SQLException> {
                    driver.execute(
                        null,
                        "INSERT INTO transaction_tag(transaction_id, tag_id, sort_order) VALUES (?, ?, 0);",
                        2,
                    ) {
                        bindString(0, "48000000-0000-0000-0000-999999999999")
                        bindString(1, travelTag.id.value)
                    }
                }
                assertFailsWith<SQLException> {
                    driver.execute(
                        null,
                        "INSERT INTO transaction_tag(transaction_id, tag_id, sort_order) VALUES (?, ?, 0);",
                        2,
                    ) {
                        bindString(0, txId)
                        bindString(1, "60000000-0000-0000-0000-999999999999")
                    }
                }

                // Deleting referenced tag is blocked (ON DELETE RESTRICT)
                val tagFkEx =
                    assertFailsWith<SQLException> {
                        driver.execute(null, "DELETE FROM tag WHERE tag_id = ?;", 1) {
                            bindString(0, travelTag.id.value)
                        }
                    }
                assertTrue(tagFkEx.message.orEmpty().contains("FOREIGN KEY", ignoreCase = true))

                // Removing the parent transaction row cascades to transaction_tag (ON DELETE CASCADE)
                driver.execute(null, "DELETE FROM transaction_record WHERE transaction_id = ?;", 1) {
                    bindString(0, txId)
                }
                assertFalse(assertIs<AppResult.Success<Boolean>>(tagReadRepo.isReferenced(travelTag.id)).value)
                assertTrue(env.transactionRepo.get(TransactionId.fromTrusted(txId)) is AppResult.Success)
            }
        }
    }

    @Test
    fun phase_27_manual_proof_canonical_policy_and_void_balance_sequence() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)
                val (incomeCat, expenseCat) = seedCategories(driver)

                // 1 & 2. Derive +1000 income into asset
                val incomeDerived =
                    assertIs<AppResult.Success<DerivedTransactionSemantics>>(
                        CanonicalTransactionPolicy.validateAndDerive(
                            kind = TransactionKind.INCOME,
                            enteredAmount = MoneyAmount(1_000L, inr.code),
                            account = assetAccount,
                            accountCurrency = inr,
                            category = incomeCat,
                        ),
                    ).value
                assertEquals(1_000L, incomeDerived.accountDeltaMinor)
                val assetIncomeId = "49000000-0000-0000-0000-000000000001"
                insertRawTransactionRow(
                    driver = driver,
                    transactionId = assetIncomeId,
                    kind = "INCOME",
                    financialDate = "2025-01-01",
                    accountId = assetAccount.id.value,
                    currencyId = inr.id.value,
                    categoryId = incomeCat.id.value,
                    enteredMinorUnits = 1_000L,
                    accountDeltaMinor = incomeDerived.accountDeltaMinor,
                )

                // 3. Derive +250 expense from asset -> delta -250 (raw balance 750)
                val assetExpenseDerived =
                    assertIs<AppResult.Success<DerivedTransactionSemantics>>(
                        CanonicalTransactionPolicy.validateAndDerive(
                            kind = TransactionKind.EXPENSE,
                            enteredAmount = MoneyAmount(250L, inr.code),
                            account = assetAccount,
                            accountCurrency = inr,
                            category = expenseCat,
                        ),
                    ).value
                assertEquals(-250L, assetExpenseDerived.accountDeltaMinor)
                val assetExpenseId = "49000000-0000-0000-0000-000000000002"
                insertRawTransactionRow(
                    driver = driver,
                    transactionId = assetExpenseId,
                    kind = "EXPENSE",
                    financialDate = "2025-01-02",
                    accountId = assetAccount.id.value,
                    currencyId = inr.id.value,
                    categoryId = expenseCat.id.value,
                    enteredMinorUnits = 250L,
                    accountDeltaMinor = assetExpenseDerived.accountDeltaMinor,
                )

                // 4 & 5. Derive +5000 expense on liability -> delta -5000, outstanding = +5000
                val cardExpenseDerived =
                    assertIs<AppResult.Success<DerivedTransactionSemantics>>(
                        CanonicalTransactionPolicy.validateAndDerive(
                            kind = TransactionKind.EXPENSE,
                            enteredAmount = MoneyAmount(5_000L, inr.code),
                            account = liabilityCard,
                            accountCurrency = inr,
                            category = expenseCat,
                        ),
                    ).value
                assertEquals(-5_000L, cardExpenseDerived.accountDeltaMinor)
                insertRawTransactionRow(
                    driver = driver,
                    transactionId = "49000000-0000-0000-0000-000000000003",
                    kind = "EXPENSE",
                    financialDate = "2025-01-02",
                    accountId = liabilityCard.id.value,
                    currencyId = inr.id.value,
                    categoryId = expenseCat.id.value,
                    enteredMinorUnits = 5_000L,
                    accountDeltaMinor = cardExpenseDerived.accountDeltaMinor,
                )
                val cardPosBeforeRebate =
                    assertIs<AppResult.Success<AccountPosition>>(
                        env.balanceService.getPosition(liabilityCard.id),
                    ).value
                assertEquals(-5_000L, cardPosBeforeRebate.rawBalance.minorUnits)
                assertEquals(5_000L, cardPosBeforeRebate.classificationAmount.minorUnits)
                assertIs<AccountLedgerProjection.Liability>(
                    io.github.tks18.pfetl.household.feature.accounts.domain.AccountLedgerSemantics.project(
                        AccountClassification.LIABILITY,
                        cardPosBeforeRebate.rawBalance.minorUnits,
                    ),
                )

                // 6. Derive -500 expense rebate -> delta +500 (card outstanding drops to +4500)
                val cardRebateDerived =
                    assertIs<AppResult.Success<DerivedTransactionSemantics>>(
                        CanonicalTransactionPolicy.validateAndDerive(
                            kind = TransactionKind.EXPENSE,
                            enteredAmount = MoneyAmount(-500L, inr.code),
                            account = liabilityCard,
                            accountCurrency = inr,
                            category = expenseCat,
                        ),
                    ).value
                assertEquals(500L, cardRebateDerived.accountDeltaMinor)
                insertRawTransactionRow(
                    driver = driver,
                    transactionId = "49000000-0000-0000-0000-000000000004",
                    kind = "EXPENSE",
                    financialDate = "2025-01-03",
                    accountId = liabilityCard.id.value,
                    currencyId = inr.id.value,
                    categoryId = expenseCat.id.value,
                    enteredMinorUnits = -500L,
                    accountDeltaMinor = cardRebateDerived.accountDeltaMinor,
                )
                val cardPosAfterRebate =
                    assertIs<AppResult.Success<AccountPosition>>(
                        env.balanceService.getPosition(liabilityCard.id),
                    ).value
                assertEquals(-4_500L, cardPosAfterRebate.rawBalance.minorUnits)
                assertEquals(4_500L, cardPosAfterRebate.classificationAmount.minorUnits)

                // 7. Mark asset expense VOIDED -> asset raw balance rises from 750 to 1000 without deletion
                assertEquals(
                    750L,
                    assertIs<AppResult.Success<AccountRawBalance>>(
                        env.balanceService.getRawBalance(assetAccount.id),
                    ).value.amount.minorUnits,
                )
                val assetExpenseRow =
                    assertNotNull(
                        assertIs<AppResult.Success<TransactionRecord?>>(
                            env.transactionRepo.get(TransactionId.fromTrusted(assetExpenseId)),
                        ).value,
                    )
                val voidedRow =
                    assertIs<AppResult.Success<TransactionRecord>>(
                        assetExpenseRow.markVoided(EpochMillis(3_000L)),
                    ).value
                driver.execute(
                    null,
                    "UPDATE transaction_record SET status = 'VOIDED', voided_at_epoch_ms = ?, " +
                        "updated_at_epoch_ms = ? WHERE transaction_id = ?;",
                    3,
                ) {
                    bindLong(0, voidedRow.voidedAt?.value)
                    bindLong(1, voidedRow.updatedAt.value)
                    bindString(2, voidedRow.id.value)
                }
                assertEquals(
                    1_000L,
                    assertIs<AppResult.Success<AccountRawBalance>>(
                        env.balanceService.getRawBalance(assetAccount.id),
                    ).value.amount.minorUnits,
                )
                val retained =
                    assertNotNull(
                        assertIs<AppResult.Success<TransactionRecord?>>(
                            env.transactionRepo.get(TransactionId.fromTrusted(assetExpenseId)),
                        ).value,
                    )
                assertEquals(TransactionStatus.VOIDED, retained.status)
                assertEquals(-250L, retained.accountDeltaMinor)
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
            balanceService = AccountBalanceService(accountRepo, currencyRepo, transactionRepo),
            setOpening = SetOpeningBalanceUseCase(transactionRepo, accountRepo, currencyRepo, idGen, clock),
            editOpening = EditOpeningBalanceUseCase(transactionRepo, accountRepo, currencyRepo, clock),
            archiveAccount = ArchiveAccountUseCase(accountRepo, clock),
        )
    }

    private suspend fun seedCategories(driver: SqlDriver): Pair<Category, Category> {
        val categoryRepo = SqlDelightCategoryRepository(driver, testDispatchers)
        val salary =
            Category(
                id = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000001"),
                kind = CategoryKind.INCOME,
                name = "Salary",
                parentId = null,
                sortOrder = 0,
                lifecycle = CategoryLifecycle.ACTIVE,
                visibleInSelectors = true,
                createdAt = EpochMillis(500L),
                updatedAt = EpochMillis(500L),
            )
        val groceries =
            Category(
                id = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000002"),
                kind = CategoryKind.EXPENSE,
                name = "Groceries",
                parentId = null,
                sortOrder = 0,
                lifecycle = CategoryLifecycle.ACTIVE,
                visibleInSelectors = true,
                createdAt = EpochMillis(500L),
                updatedAt = EpochMillis(500L),
            )
        assertIs<AppResult.Success<Unit>>(categoryRepo.insert(salary))
        assertIs<AppResult.Success<Unit>>(categoryRepo.insert(groceries))
        return salary to groceries
    }

    private fun insertV11OpeningRow(
        driver: SqlDriver,
        transactionId: String,
        financialDate: String,
        accountId: String,
        currencyId: String,
        amountMinor: Long,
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
                VALUES (?, 'OPENING_BALANCE', ?, NULL, ?, ?, ?, ?, 1000, 1000);
                """.trimIndent(),
            parameters = 6,
        ) {
            bindString(0, transactionId)
            bindString(1, financialDate)
            bindString(2, accountId)
            bindString(3, currencyId)
            bindLong(4, amountMinor)
            bindLong(5, amountMinor)
        }
    }

    private fun insertRawTransactionRow(
        driver: SqlDriver,
        transactionId: String,
        kind: String,
        status: String = "POSTED",
        financialDate: String,
        accountId: String,
        currencyId: String,
        categoryId: String? = null,
        enteredMinorUnits: Long,
        accountDeltaMinor: Long,
        updatedAtEpochMs: Long = 1_000L,
        voidedAtEpochMs: Long? = null,
    ) {
        driver.execute(
            identifier = null,
            sql =
                """
                INSERT INTO transaction_record(
                    transaction_id,
                    kind,
                    status,
                    financial_date,
                    occurred_at_epoch_ms,
                    account_id,
                    currency_id,
                    category_id,
                    entered_minor_units,
                    account_delta_minor,
                    created_at_epoch_ms,
                    updated_at_epoch_ms,
                    voided_at_epoch_ms
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
                """.trimIndent(),
            parameters = 13,
        ) {
            bindString(0, transactionId)
            bindString(1, kind)
            bindString(2, status)
            bindString(3, financialDate)
            bindLong(4, null)
            bindString(5, accountId)
            bindString(6, currencyId)
            bindString(7, categoryId)
            bindLong(8, enteredMinorUnits)
            bindLong(9, accountDeltaMinor)
            bindLong(10, 1_000L)
            bindLong(11, updatedAtEpochMs)
            bindLong(12, voidedAtEpochMs)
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
        val balanceService: AccountBalanceService,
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
