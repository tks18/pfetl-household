package io.github.tks18.pfetl.household.feature.transactions.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.accounts.application.AccountBalanceService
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
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountPosition
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountRawBalance
import io.github.tks18.pfetl.household.feature.categories.data.SqlDelightCategoryReadRepository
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
import io.github.tks18.pfetl.household.feature.transactions.application.CreateIncomeCommand
import io.github.tks18.pfetl.household.feature.transactions.application.CreateIncomeUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.CreatedTransaction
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
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JvmIncomeTransactionPersistenceTest {
    private val testDispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )

    private val cashGroup =
        AccountGroup(
            id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001"),
            name = "Cash & Bank",
            sortOrder = 0,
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

    private val activeAccount =
        Account(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001"),
            name = "Household Checking",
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
    private val excludedAccount =
        Account(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000002"),
            name = "Off-Totals Vault",
            groupId = cashGroup.id,
            currencyId = inr.id,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 1,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = false,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val hiddenAccount =
        Account(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000003"),
            name = "Hidden Account",
            groupId = cashGroup.id,
            currencyId = inr.id,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 2,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = false,
            includeInTotals = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val archivedAccount =
        Account(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000004"),
            name = "Archived Account",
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

    private val salaryCategory =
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
    private val hiddenIncomeCategory =
        Category(
            id = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000002"),
            kind = CategoryKind.INCOME,
            name = "Hidden Windfall",
            parentId = null,
            sortOrder = 1,
            lifecycle = CategoryLifecycle.ACTIVE,
            visibleInSelectors = false,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(600L),
        )
    private val archivedIncomeCategory =
        Category(
            id = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000003"),
            kind = CategoryKind.INCOME,
            name = "Archived Stipend",
            parentId = null,
            sortOrder = 2,
            lifecycle = CategoryLifecycle.ARCHIVED,
            visibleInSelectors = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(600L),
        )
    private val groceriesCategory =
        Category(
            id = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000004"),
            kind = CategoryKind.EXPENSE,
            name = "Groceries",
            parentId = null,
            sortOrder = 0,
            lifecycle = CategoryLifecycle.ACTIVE,
            visibleInSelectors = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )

    @Test
    fun manual_persisted_state_proof_income_and_balance_visibility() {
        runBlocking {
            val tempDir = Files.createTempDirectory("pfetl_phase028_proof").toFile()
            try {
                val dbFile = File(tempDir, DatabaseFileNames.HOUSEHOLD_DB)
                openFileDriver(dbFile).use { driver ->
                    val env = setupSchemaAndUseCases(driver)

                    // 1. Note starting raw balance
                    val startingBalance =
                        assertIs<AppResult.Success<AccountRawBalance>>(
                            env.balanceService.getRawBalance(activeAccount.id),
                        ).value
                    assertEquals(0L, startingBalance.amount.minorUnits)
                    assertEquals(0L, countTransactionRows(driver))
                    assertFalse(
                        assertIs<AppResult.Success<Boolean>>(
                            env.categoryReadRepo.isReferenced(salaryCategory.id),
                        ).value,
                    )

                    // 2. Create +₹1,000 equivalent income (100_000 minor units or 1000 minor units as exact minor)
                    env.clock.nowMillis = EpochMillis(5_000L)
                    val created =
                        assertIs<AppResult.Success<CreatedTransaction>>(
                            env.createIncome(
                                CreateIncomeCommand(
                                    accountId = activeAccount.id,
                                    categoryId = salaryCategory.id,
                                    amount = MoneyAmount(1_000L, inr.code),
                                    financialDate = HouseholdDate(2025, 2, 10),
                                    occurredAt = EpochMillis(1_739_145_600_000L),
                                ),
                            ),
                        ).value

                    // 3 & 4. Query transaction row and verify kind=INCOME, status=POSTED, entered=1000, delta=1000
                    val persisted =
                        assertNotNull(
                            assertIs<AppResult.Success<TransactionRecord?>>(
                                env.transactionRepo.get(created.transactionId),
                            ).value,
                        )
                    assertEquals(TransactionKind.INCOME, persisted.kind)
                    assertEquals(TransactionStatus.POSTED, persisted.status)
                    assertEquals(1_000L, persisted.enteredMinorUnits)
                    assertEquals(1_000L, persisted.accountDeltaMinor)
                    assertEquals(salaryCategory.id, persisted.categoryId)
                    assertEquals(activeAccount.id, persisted.accountId)
                    assertEquals(inr.id, persisted.currencyId)
                    assertEquals(EpochMillis(5_000L), persisted.createdAt)
                    assertEquals(EpochMillis(5_000L), persisted.updatedAt)
                    assertNull(persisted.voidedAt)
                    assertEquals(1L, countTransactionRows(driver))
                    assertTrue(
                        assertIs<AppResult.Success<Boolean>>(
                            env.categoryReadRepo.isReferenced(salaryCategory.id),
                        ).value,
                    )

                    // 5. Query balance and verify exact +1000 change
                    val updatedPosition =
                        assertIs<AppResult.Success<AccountPosition>>(
                            env.balanceService.getPosition(activeAccount.id),
                        ).value
                    assertEquals(1_000L, updatedPosition.rawBalance.minorUnits)
                    assertEquals(1_000L, updatedPosition.classificationAmount.minorUnits)

                    // 6. Retry validation-invalid commands and verify row count and balance unchanged
                    val invalidResults =
                        listOf(
                            env.createIncome(
                                CreateIncomeCommand(
                                    accountId = activeAccount.id,
                                    categoryId = salaryCategory.id,
                                    amount = MoneyAmount(0L, inr.code),
                                    financialDate = HouseholdDate(2025, 2, 10),
                                ),
                            ),
                            env.createIncome(
                                CreateIncomeCommand(
                                    accountId = activeAccount.id,
                                    categoryId = groceriesCategory.id,
                                    amount = MoneyAmount(500L, inr.code),
                                    financialDate = HouseholdDate(2025, 2, 10),
                                ),
                            ),
                            env.createIncome(
                                CreateIncomeCommand(
                                    accountId = hiddenAccount.id,
                                    categoryId = salaryCategory.id,
                                    amount = MoneyAmount(500L, inr.code),
                                    financialDate = HouseholdDate(2025, 2, 10),
                                ),
                            ),
                            env.createIncome(
                                CreateIncomeCommand(
                                    accountId = activeAccount.id,
                                    categoryId = salaryCategory.id,
                                    amount = MoneyAmount(500L, usd.code),
                                    financialDate = HouseholdDate(2025, 2, 10),
                                ),
                            ),
                        )
                    invalidResults.forEach { result ->
                        assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
                    }
                    assertEquals(1L, countTransactionRows(driver))
                    assertEquals(
                        1_000L,
                        assertIs<AppResult.Success<AccountRawBalance>>(
                            env.balanceService.getRawBalance(activeAccount.id),
                        ).value.amount.minorUnits,
                    )
                }

                // Read-only session observes the exact committed row and balance immediately
                openTransactionReadSession(
                    driverFactory = JvmReadOnlyDatabaseDriverFactory(),
                    databasePath = dbFile.absolutePath,
                    dispatchers = testDispatchers,
                ).let { sessionResult ->
                    val readSession = assertIs<AppResult.Success<TransactionReadSession>>(sessionResult).value
                    readSession.use { session ->
                        val readPos =
                            assertIs<AppResult.Success<AccountPosition>>(
                                session.accountBalances.getPosition(activeAccount.id),
                            ).value
                        assertEquals(1_000L, readPos.rawBalance.minorUnits)
                    }
                }
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    @Test
    fun negative_income_correction_persists_against_income_category_and_updates_balance() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)

                val initial =
                    assertIs<AppResult.Success<CreatedTransaction>>(
                        env.createIncome(
                            CreateIncomeCommand(
                                accountId = activeAccount.id,
                                categoryId = salaryCategory.id,
                                amount = MoneyAmount(10_000L, inr.code),
                                financialDate = HouseholdDate(2025, 2, 1),
                            ),
                        ),
                    ).value

                val correction =
                    assertIs<AppResult.Success<CreatedTransaction>>(
                        env.createIncome(
                            CreateIncomeCommand(
                                accountId = activeAccount.id,
                                categoryId = salaryCategory.id,
                                amount = MoneyAmount(-1_500L, inr.code),
                                financialDate = HouseholdDate(2025, 2, 2),
                            ),
                        ),
                    ).value

                val initialRow =
                    assertNotNull(
                        assertIs<AppResult.Success<TransactionRecord?>>(
                            env.transactionRepo.get(initial.transactionId),
                        ).value,
                    )
                val correctionRow =
                    assertNotNull(
                        assertIs<AppResult.Success<TransactionRecord?>>(
                            env.transactionRepo.get(correction.transactionId),
                        ).value,
                    )
                assertEquals(10_000L, initialRow.accountDeltaMinor)
                assertEquals(TransactionKind.INCOME, correctionRow.kind)
                assertEquals(TransactionStatus.POSTED, correctionRow.status)
                assertEquals(salaryCategory.id, correctionRow.categoryId)
                assertEquals(-1_500L, correctionRow.enteredMinorUnits)
                assertEquals(-1_500L, correctionRow.accountDeltaMinor)

                assertEquals(
                    8_500L,
                    assertIs<AppResult.Success<AccountRawBalance>>(
                        env.balanceService.getRawBalance(activeAccount.id),
                    ).value.amount.minorUnits,
                )
            }
        }
    }

    @Test
    fun include_in_totals_false_account_allowed_and_ineligible_targets_rejected_in_sqlite() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)

                val offTotalsCreated =
                    assertIs<AppResult.Success<CreatedTransaction>>(
                        env.createIncome(
                            CreateIncomeCommand(
                                accountId = excludedAccount.id,
                                categoryId = salaryCategory.id,
                                amount = MoneyAmount(3_000L, inr.code),
                                financialDate = HouseholdDate(2025, 2, 1),
                            ),
                        ),
                    ).value
                assertNotNull(
                    assertIs<AppResult.Success<TransactionRecord?>>(
                        env.transactionRepo.get(offTotalsCreated.transactionId),
                    ).value,
                )
                assertEquals(
                    3_000L,
                    assertIs<AppResult.Success<AccountRawBalance>>(
                        env.balanceService.getRawBalance(excludedAccount.id),
                    ).value.amount.minorUnits,
                )

                val rejections =
                    listOf(
                        archivedAccount.id to salaryCategory.id,
                        hiddenAccount.id to salaryCategory.id,
                        activeAccount.id to archivedIncomeCategory.id,
                        activeAccount.id to hiddenIncomeCategory.id,
                        activeAccount.id to groceriesCategory.id,
                    )
                for ((accountId, categoryId) in rejections) {
                    val failure =
                        assertIs<AppResult.Failure>(
                            env.createIncome(
                                CreateIncomeCommand(
                                    accountId = accountId,
                                    categoryId = categoryId,
                                    amount = MoneyAmount(1_000L, inr.code),
                                    financialDate = HouseholdDate(2025, 2, 1),
                                ),
                            ),
                        ).error
                    val validation = assertIs<AppError.Validation>(failure)
                    assertEquals(ValidationReason.INVALID_STATE, validation.reason)
                }
                assertEquals(1L, countTransactionRows(driver))
            }
        }
    }

    @Test
    fun persistence_failure_and_trigger_abort_roll_back_atomically_with_zero_phantom_rows() {
        runBlocking {
            val tempDir = Files.createTempDirectory("pfetl_phase028_rollback").toFile()
            try {
                val dbFile = File(tempDir, DatabaseFileNames.HOUSEHOLD_DB)
                openFileDriver(dbFile).use { driver ->
                    val env = setupSchemaAndUseCases(driver)

                    // Trigger abort inside transaction_record insert simulates mid-transaction failure
                    driver.execute(
                        null,
                        """
                        CREATE TRIGGER abort_income_insert
                        BEFORE INSERT ON transaction_record
                        WHEN NEW.entered_minor_units = 9999
                        BEGIN
                            SELECT RAISE(ABORT, 'simulated mid-commit failure');
                        END;
                        """.trimIndent(),
                        0,
                    )

                    val triggerAbortResult =
                        env.createIncome(
                            CreateIncomeCommand(
                                accountId = activeAccount.id,
                                categoryId = salaryCategory.id,
                                amount = MoneyAmount(9_999L, inr.code),
                                financialDate = HouseholdDate(2025, 2, 5),
                            ),
                        )
                    assertIs<AppError.StorageFailure>(assertIs<AppResult.Failure>(triggerAbortResult).error)
                    assertEquals(0L, countTransactionRows(driver))
                    assertEquals(
                        0L,
                        assertIs<AppResult.Success<AccountRawBalance>>(
                            env.balanceService.getRawBalance(activeAccount.id),
                        ).value.amount.minorUnits,
                    )

                    // Duplicate TransactionId fails cleanly with Conflict and leaves zero duplicate rows
                    val fixedIdGen = IdGenerator { "41000000-0000-0000-0000-000000000123" }
                    val fixedIdUseCase =
                        CreateIncomeUseCase(
                            transactions = env.transactionRepo,
                            accounts = env.accountRepo,
                            currencies = env.currencyRepo,
                            categories = env.categoryReadRepo,
                            idGenerator = fixedIdGen,
                            clock = env.clock,
                        )
                    assertIs<AppResult.Success<CreatedTransaction>>(
                        fixedIdUseCase(
                            CreateIncomeCommand(
                                accountId = activeAccount.id,
                                categoryId = salaryCategory.id,
                                amount = MoneyAmount(2_000L, inr.code),
                                financialDate = HouseholdDate(2025, 2, 5),
                            ),
                        ),
                    )
                    val duplicateIdResult =
                        fixedIdUseCase(
                            CreateIncomeCommand(
                                accountId = activeAccount.id,
                                categoryId = salaryCategory.id,
                                amount = MoneyAmount(3_000L, inr.code),
                                financialDate = HouseholdDate(2025, 2, 5),
                            ),
                        )
                    assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(duplicateIdResult).error)
                    assertEquals(1L, countTransactionRows(driver))
                    assertEquals(
                        2_000L,
                        assertIs<AppResult.Success<AccountRawBalance>>(
                            env.balanceService.getRawBalance(activeAccount.id),
                        ).value.amount.minorUnits,
                    )
                }

                // Read-only driver on SqlDelightTransactionRepository translates READONLY error
                val roDriverResult =
                    JvmReadOnlyDatabaseDriverFactory().openReadOnlyDriver(
                        kind = DatabaseKind.HOUSEHOLD,
                        databasePath = dbFile.absolutePath,
                    )
                val roDriver = assertIs<AppResult.Success<SqlDriver>>(roDriverResult).value
                roDriver.use { driver ->
                    val roTxRepo = SqlDelightTransactionRepository(driver, testDispatchers)
                    val roAccountRepo = SqlDelightAccountRepository(driver, testDispatchers)
                    val roCurrencyRepo =
                        SqlDelightCurrencyRepository(
                            driver,
                            testDispatchers,
                            MutableFakeClock(EpochMillis(1_000L)),
                        )
                    val roCategoryReadRepo = SqlDelightCategoryReadRepository(driver, testDispatchers)
                    val roCreateIncome =
                        CreateIncomeUseCase(
                            transactions = roTxRepo,
                            accounts = roAccountRepo,
                            currencies = roCurrencyRepo,
                            categories = roCategoryReadRepo,
                            idGenerator = { "41000000-0000-0000-0000-000000000888" },
                            clock = MutableFakeClock(EpochMillis(6_000L)),
                        )
                    val roFailure =
                        assertIs<AppResult.Failure>(
                            roCreateIncome(
                                CreateIncomeCommand(
                                    accountId = activeAccount.id,
                                    categoryId = salaryCategory.id,
                                    amount = MoneyAmount(1_000L, inr.code),
                                    financialDate = HouseholdDate(2025, 2, 6),
                                ),
                            ),
                        ).error
                    assertIs<AppError.ReadOnlyViolation>(roFailure)
                }
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    @Test
    fun canonical_transaction_repository_update_and_void_preserve_audit_and_balance() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)

                env.clock.nowMillis = EpochMillis(2_000L)
                val created =
                    assertIs<AppResult.Success<CreatedTransaction>>(
                        env.createIncome(
                            CreateIncomeCommand(
                                accountId = activeAccount.id,
                                categoryId = salaryCategory.id,
                                amount = MoneyAmount(4_000L, inr.code),
                                financialDate = HouseholdDate(2025, 2, 1),
                            ),
                        ),
                    ).value

                val initial =
                    assertNotNull(
                        assertIs<AppResult.Success<TransactionRecord?>>(
                            env.transactionRepo.get(created.transactionId),
                        ).value,
                    )
                val updated =
                    assertIs<AppResult.Success<TransactionRecord>>(
                        env.transactionRepo.update(
                            initial.copy(
                                financialDate = HouseholdDate(2025, 2, 2),
                                enteredMinorUnits = 6_500L,
                                accountDeltaMinor = 6_500L,
                                updatedAt = EpochMillis(3_000L),
                            ),
                        ),
                    ).value
                assertEquals(6_500L, updated.accountDeltaMinor)
                assertEquals(EpochMillis(2_000L), updated.createdAt)
                assertEquals(EpochMillis(3_000L), updated.updatedAt)
                assertEquals(
                    6_500L,
                    assertIs<AppResult.Success<AccountRawBalance>>(
                        env.balanceService.getRawBalance(activeAccount.id),
                    ).value.amount.minorUnits,
                )

                val voided =
                    assertIs<AppResult.Success<TransactionRecord>>(
                        env.transactionRepo.void(created.transactionId, EpochMillis(4_000L)),
                    ).value
                assertEquals(TransactionStatus.VOIDED, voided.status)
                assertEquals(EpochMillis(4_000L), voided.voidedAt)
                assertEquals(1L, countTransactionRows(driver))
                assertEquals(
                    0L,
                    assertIs<AppResult.Success<AccountRawBalance>>(
                        env.balanceService.getRawBalance(activeAccount.id),
                    ).value.amount.minorUnits,
                )

                // Updating or double-voiding a VOIDED transaction is rejected
                val updateVoided =
                    env.transactionRepo.update(voided.copy(status = TransactionStatus.POSTED, voidedAt = null))
                assertIs<AppError.Validation>(assertIs<AppResult.Failure>(updateVoided).error)
                val doubleVoid =
                    env.transactionRepo.void(created.transactionId, EpochMillis(5_000L))
                assertIs<AppError.Validation>(assertIs<AppResult.Failure>(doubleVoid).error)
            }
        }
    }

    private suspend fun setupSchemaAndUseCases(driver: SqlDriver): TestEnv {
        HouseholdDatabase.Schema.create(driver)
        val clock = MutableFakeClock(EpochMillis(1_000L))
        val groupRepo = SqlDelightAccountGroupRepository(driver, testDispatchers)
        val currencyRepo = SqlDelightCurrencyRepository(driver, testDispatchers, clock)
        val accountRepo = SqlDelightAccountRepository(driver, testDispatchers)
        val categoryRepo = SqlDelightCategoryRepository(driver, testDispatchers)
        val categoryReadRepo = SqlDelightCategoryReadRepository(driver, testDispatchers)
        val transactionRepo = SqlDelightTransactionRepository(driver, testDispatchers)

        assertIs<AppResult.Success<Unit>>(groupRepo.insert(cashGroup))
        listOf(inr, usd).forEach { currency ->
            assertIs<AppResult.Success<Unit>>(currencyRepo.insert(currency))
        }
        listOf(activeAccount, excludedAccount, hiddenAccount, archivedAccount).forEach { account ->
            assertIs<AppResult.Success<Unit>>(accountRepo.insert(account))
        }
        listOf(salaryCategory, hiddenIncomeCategory, archivedIncomeCategory, groceriesCategory).forEach { category ->
            assertIs<AppResult.Success<Unit>>(categoryRepo.insert(category))
        }

        var idCounter = 1
        val idGen =
            IdGenerator {
                val suffix = (idCounter++).toString().padStart(12, '0')
                "41000000-0000-0000-0000-$suffix"
            }

        return TestEnv(
            clock = clock,
            transactionRepo = transactionRepo,
            accountRepo = accountRepo,
            currencyRepo = currencyRepo,
            categoryReadRepo = categoryReadRepo,
            balanceService = AccountBalanceService(accountRepo, currencyRepo, transactionRepo),
            createIncome =
                CreateIncomeUseCase(
                    transactions = transactionRepo,
                    accounts = accountRepo,
                    currencies = currencyRepo,
                    categories = categoryReadRepo,
                    idGenerator = idGen,
                    clock = clock,
                ),
        )
    }

    private fun countTransactionRows(driver: SqlDriver): Long =
        driver
            .executeQuery(
                identifier = null,
                sql = "SELECT COUNT(*) FROM transaction_record;",
                mapper = { cursor ->
                    cursor.next()
                    QueryResult.Value(cursor.getLong(0) ?: 0L)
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

    private class TestEnv(
        val clock: MutableFakeClock,
        val transactionRepo: SqlDelightTransactionRepository,
        val accountRepo: SqlDelightAccountRepository,
        val currencyRepo: SqlDelightCurrencyRepository,
        val categoryReadRepo: SqlDelightCategoryReadRepository,
        val balanceService: AccountBalanceService,
        val createIncome: CreateIncomeUseCase,
    )

    private class MutableFakeClock(
        var nowMillis: EpochMillis,
    ) : HouseholdClock {
        override fun now(): EpochMillis = nowMillis

        override fun today(): HouseholdDate = HouseholdDate(2025, 1, 1)

        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
    }
}
