package io.github.tks18.pfetl.household.feature.transactions.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.accounts.data.SqlDelightAccountGroupRepository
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
import io.github.tks18.pfetl.household.feature.categories.data.SqlDelightCategoryRepository
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.transactions.application.CategorizedAmountSpec
import io.github.tks18.pfetl.household.feature.transactions.application.CreateExpenseCommand
import io.github.tks18.pfetl.household.feature.transactions.application.CreatedTransaction
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceCommand
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedCategorizedTransaction
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeDerivation
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeFact
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import io.github.tks18.pfetl.household.infrastructure.database.DatabaseKind
import io.github.tks18.pfetl.household.infrastructure.database.HouseholdReadWriteDriverFactory
import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull

class JvmExpenseTransactionPersistenceTest {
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
    private val assetAccount =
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
    private val liabilityAccount =
        assetAccount.copy(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000002"),
            name = "Household Liability",
            classification = AccountClassification.LIABILITY,
            includeInTotals = false,
            sortOrder = 1,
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

    private val expenseDate = HouseholdDate(2025, 2, 5)

    @Test
    fun posted_expenses_decrease_asset_and_liability_balances_and_increase_outstanding() {
        runBlocking {
            withExpenseDatabase { driver, session ->
                setAssetOpeningBalance(session)
                assertEquals(5_000L, rawBalance(session, assetAccount.id))
                assertEquals(0L, rawBalance(session, liabilityAccount.id))
                assertFalse(liabilityAccount.includeInTotals)

                val assetExpense =
                    assertIs<AppResult.Success<CreatedTransaction>>(
                        session.createExpense(expenseFor(assetAccount.id)),
                    ).value
                assertEquals(1L, countTransactions(driver, TransactionKind.EXPENSE))
                val liabilityExpense =
                    assertIs<AppResult.Success<CreatedTransaction>>(
                        session.createExpense(expenseFor(liabilityAccount.id)),
                    ).value
                assertEquals(2L, countTransactions(driver, TransactionKind.EXPENSE))

                for ((receipt, account) in listOf(assetExpense to assetAccount, liabilityExpense to liabilityAccount)) {
                    val record =
                        assertNotNull(
                            assertIs<AppResult.Success<TransactionRecord?>>(
                                session.transactions.get(receipt.transactionId),
                            ).value,
                        )
                    assertEquals(TransactionKind.EXPENSE, record.kind)
                    assertEquals(TransactionStatus.POSTED, record.status)
                    assertEquals(account.id, record.accountId)
                    assertEquals(inr.id, record.currencyId)
                    assertEquals(groceriesCategory.id, record.categoryId)
                    assertEquals(expenseDate, record.financialDate)
                    assertEquals(1_200L, record.enteredMinorUnits)
                    assertEquals(-1_200L, record.accountDeltaMinor)
                }

                assertEquals(3_800L, rawBalance(session, assetAccount.id))
                val liability =
                    assertIs<AppResult.Success<AccountPosition>>(
                        session.accountBalances.getPosition(liabilityAccount.id),
                    ).value
                assertEquals(-1_200L, liability.rawBalance.minorUnits)
                assertEquals(1_200L, liability.classificationAmount.minorUnits)
            }
        }
    }

    @Test
    fun insert_abort_rolls_back_expense_and_preserves_balance() {
        runBlocking {
            withExpenseDatabase { driver, session ->
                setAssetOpeningBalance(session)
                driver.execute(
                    identifier = null,
                    sql =
                        """
                        CREATE TRIGGER abort_expense_insert
                        AFTER INSERT ON transaction_record
                        WHEN NEW.kind = 'EXPENSE'
                        BEGIN
                            SELECT RAISE(ABORT, 'simulated expense write failure');
                        END;
                        """.trimIndent(),
                    parameters = 0,
                )

                val failure = assertIs<AppResult.Failure>(session.createExpense(expenseFor(assetAccount.id)))
                assertIs<AppError.StorageFailure>(failure.error)
                assertEquals(0L, countTransactions(driver, TransactionKind.EXPENSE))
                assertEquals(5_000L, rawBalance(session, assetAccount.id))
            }
        }
    }

    @Test
    fun asset_rebate_restores_balance_and_nets_signed_expense_without_income() {
        runBlocking {
            withExpenseDatabase { driver, session ->
                val purchase = postExpense(session, assetAccount.id, 10_000L)
                assertEquals(-10_000L, rawBalance(session, assetAccount.id))

                val rebate = postExpense(session, assetAccount.id, -2_500L)
                val expenses = listOf(purchase, rebate)
                for (expense in expenses) {
                    assertEquals(TransactionKind.EXPENSE, expense.kind)
                    assertEquals(TransactionStatus.POSTED, expense.status)
                    assertEquals(groceriesCategory.id, expense.categoryId)
                }
                assertEquals(-2_500L, rebate.enteredMinorUnits)
                assertEquals(2_500L, rebate.accountDeltaMinor)
                assertEquals(-7_500L, expenses.sumOf { it.accountDeltaMinor })
                assertEquals(-7_500L, rawBalance(session, assetAccount.id))
                assertEquals(7_500L, expenses.sumOf { it.enteredMinorUnits })
                assertEquals(2L, countTransactions(driver, TransactionKind.EXPENSE))
                assertEquals(0L, countTransactions(driver, TransactionKind.INCOME))
            }
        }
    }

    @Test
    fun liability_rebate_reduces_outstanding_from_100_to_75() {
        runBlocking {
            withExpenseDatabase { _, session ->
                postExpense(session, liabilityAccount.id, 10_000L)
                val before =
                    assertIs<AppResult.Success<AccountPosition>>(
                        session.accountBalances.getPosition(liabilityAccount.id),
                    ).value
                assertEquals(10_000L, before.classificationAmount.minorUnits)

                val rebate = postExpense(session, liabilityAccount.id, -2_500L)
                assertEquals(2_500L, rebate.accountDeltaMinor)
                val after =
                    assertIs<AppResult.Success<AccountPosition>>(
                        session.accountBalances.getPosition(liabilityAccount.id),
                    ).value
                assertEquals(-7_500L, after.rawBalance.minorUnits)
                assertEquals(7_500L, after.classificationAmount.minorUnits)
            }
        }
    }

    @Test
    fun rebate_can_exceed_prior_expense() {
        runBlocking {
            withExpenseDatabase { driver, session ->
                val purchase = postExpense(session, assetAccount.id, 10_000L)
                val rebate = postExpense(session, assetAccount.id, -12_500L)

                assertEquals(TransactionKind.EXPENSE, rebate.kind)
                assertEquals(-2_500L, purchase.enteredMinorUnits + rebate.enteredMinorUnits)
                assertEquals(2_500L, rawBalance(session, assetAccount.id))
                assertEquals(2L, countTransactions(driver, TransactionKind.EXPENSE))
                assertEquals(0L, countTransactions(driver, TransactionKind.INCOME))
            }
        }
    }

    @Test
    fun zero_and_negation_overflow_leave_no_ledger_rows() {
        runBlocking {
            withExpenseDatabase { driver, session ->
                for (amount in listOf(0L, Long.MIN_VALUE)) {
                    val command = expenseFor(assetAccount.id, amount)
                    val failure = assertIs<AppResult.Failure>(session.createExpense(command))
                    val validation = assertIs<AppError.Validation>(failure.error)
                    assertEquals("enteredAmountMinor", validation.field)
                    assertEquals(ValidationReason.OUT_OF_RANGE, validation.reason)
                }
                for (kind in TransactionKind.entries) {
                    assertEquals(0L, countTransactions(driver, kind), "Unexpected ledger row of kind $kind")
                }
                assertEquals(0L, rawBalance(session, assetAccount.id))
            }
        }
    }

    @Test
    fun cross_currency_expense_and_rebate_update_card_outstanding_and_rollback_on_invalid_fact() {
        runBlocking {
            withExpenseDatabase { driver, session ->
                val spend =
                    assertIs<AppResult.Success<CreatedTransaction>>(
                        session.createExpense(
                            CreateExpenseCommand(
                                accountId = liabilityAccount.id,
                                categoryId = groceriesCategory.id,
                                amountSpec =
                                    CategorizedAmountSpec.ForeignCurrencyByRate(
                                        foreignAmount = MoneyAmount(2_000L, usd.code),
                                        accountCurrency = inr.code,
                                        rate = ExactRate(85_500_000L, 6),
                                    ),
                                financialDate = expenseDate,
                            ),
                        ),
                    ).value
                val rebate =
                    assertIs<AppResult.Success<CreatedTransaction>>(
                        session.createExpense(
                            CreateExpenseCommand(
                                accountId = liabilityAccount.id,
                                categoryId = groceriesCategory.id,
                                amountSpec =
                                    CategorizedAmountSpec.ForeignCurrencyAmounts(
                                        foreignAmount = MoneyAmount(-500L, usd.code),
                                        accountAmount = MoneyAmount(-42_750L, inr.code),
                                    ),
                                financialDate = expenseDate,
                            ),
                        ),
                    ).value

                assertEquals(-128_250L, rawBalance(session, liabilityAccount.id))
                val spendPersisted =
                    assertIs<AppResult.Success<PersistedCategorizedTransaction?>>(
                        session.transactions.getWithExchangeFact(spend.transactionId),
                    ).value
                assertEquals(MoneyAmount(2_000L, usd.code), spendPersisted?.exchangeFact?.foreignAmount)
                assertEquals(
                    TransactionExchangeDerivation.FOREIGN_AMOUNT_AND_RATE,
                    spendPersisted?.exchangeFact?.derivation,
                )

                val rebatePersisted =
                    assertIs<AppResult.Success<PersistedCategorizedTransaction?>>(
                        session.transactions.getWithExchangeFact(rebate.transactionId),
                    ).value
                assertEquals(-42_750L, rebatePersisted?.record?.enteredMinorUnits)
                assertEquals(42_750L, rebatePersisted?.record?.accountDeltaMinor)
                assertEquals("85.5", rebatePersisted?.exchangeFact?.exactRate?.toDecimalString())

                // Attempting to persist a mismatched TransactionExchangeFact rolls back the record too.
                val badId =
                    io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId.fromTrusted(
                        "49000000-0000-0000-0000-000000000099",
                    )
                val badRecord =
                    spendPersisted!!.record.copy(
                        id = badId,
                        enteredMinorUnits = 99_999L,
                        accountDeltaMinor = -99_999L,
                    )
                val badFact =
                    TransactionExchangeFact(
                        transactionId = badId,
                        foreignCurrencyId = usd.id,
                        accountCurrencyId = inr.id,
                        foreignAmount = MoneyAmount(1_000L, usd.code),
                        accountAmount = MoneyAmount(85_500L, inr.code),
                        exactRate = ExactRate(85_500_000L, 6),
                        derivation = TransactionExchangeDerivation.EXPLICIT_AMOUNTS,
                        roundingMode = io.github.tks18.pfetl.household.foundation.money.ExactRoundingMode.HALF_UP,
                    )
                val failed =
                    assertIs<AppResult.Failure>(
                        session.transactions.insertWithExchangeFact(badRecord, badFact),
                    ).error
                assertIs<AppError.Validation>(failed)
                assertEquals(2L, countTransactions(driver, TransactionKind.EXPENSE))
            }
        }
    }

    private suspend fun postExpense(
        session: TransactionWriteSession,
        accountId: AccountId,
        enteredMinor: Long,
    ): TransactionRecord {
        val command = expenseFor(accountId, enteredMinor)
        val receipt = assertIs<AppResult.Success<CreatedTransaction>>(session.createExpense(command)).value
        return assertNotNull(
            assertIs<AppResult.Success<TransactionRecord?>>(session.transactions.get(receipt.transactionId)).value,
        )
    }

    private suspend fun withExpenseDatabase(block: suspend (SqlDriver, TransactionWriteSession) -> Unit) {
        val driver =
            JdbcSqliteDriver(
                url = JdbcSqliteDriver.IN_MEMORY,
                properties = Properties().apply { setProperty("foreign_keys", "true") },
            )
        val clock =
            object : HouseholdClock {
                override fun now(): EpochMillis = EpochMillis(1_000L)

                override fun today(): HouseholdDate = expenseDate

                override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
            }
        val driverFactory =
            object : HouseholdReadWriteDriverFactory {
                override fun databaseFilePath(kind: DatabaseKind): String = JdbcSqliteDriver.IN_MEMORY

                override fun openReadWriteDriver(kind: DatabaseKind): AppResult<SqlDriver> {
                    assertEquals(DatabaseKind.HOUSEHOLD, kind)
                    return AppResult.Success(driver)
                }
            }
        var nextId = 1
        val session =
            assertIs<AppResult.Success<TransactionWriteSession>>(
                openTransactionWriteSession(
                    driverFactory = driverFactory,
                    dispatchers = testDispatchers,
                    idGenerator = { "41000000-0000-0000-0000-${(nextId++).toString().padStart(12, '0')}" },
                    clock = clock,
                ),
            ).value
        session.use {
            HouseholdDatabase.Schema.create(driver)
            val groupRepository = SqlDelightAccountGroupRepository(driver, testDispatchers)
            val categoryRepository = SqlDelightCategoryRepository(driver, testDispatchers)
            assertIs<AppResult.Success<Unit>>(groupRepository.insert(cashGroup))
            assertIs<AppResult.Success<Unit>>(session.currencies.insert(inr))
            assertIs<AppResult.Success<Unit>>(session.currencies.insert(usd))
            assertIs<AppResult.Success<Unit>>(session.accounts.insert(assetAccount))
            assertIs<AppResult.Success<Unit>>(session.accounts.insert(liabilityAccount))
            assertIs<AppResult.Success<Unit>>(categoryRepository.insert(groceriesCategory))
            block(driver, session)
        }
    }

    private suspend fun setAssetOpeningBalance(session: TransactionWriteSession) {
        assertIs<AppResult.Success<TransactionRecord>>(
            session.setOpeningBalance(
                SetOpeningBalanceCommand(
                    accountId = assetAccount.id,
                    financialDate = HouseholdDate(2025, 2, 1),
                    rawBookBalance = MoneyAmount(5_000L, inr.code),
                ),
            ),
        )
    }

    private fun expenseFor(
        accountId: AccountId,
        enteredMinor: Long = 1_200L,
    ): CreateExpenseCommand =
        CreateExpenseCommand(
            accountId = accountId,
            categoryId = groceriesCategory.id,
            amount = MoneyAmount(enteredMinor, inr.code),
            financialDate = expenseDate,
        )

    private suspend fun rawBalance(
        session: TransactionWriteSession,
        accountId: AccountId,
    ): Long =
        assertIs<AppResult.Success<AccountRawBalance>>(
            session.accountBalances.getRawBalance(accountId),
        ).value.amount.minorUnits

    private fun countTransactions(
        driver: SqlDriver,
        kind: TransactionKind,
    ): Long =
        driver
            .executeQuery(
                identifier = null,
                sql = "SELECT COUNT(*) FROM transaction_record WHERE kind = ?;",
                mapper = { cursor ->
                    check(cursor.next().value)
                    QueryResult.Value(requireNotNull(cursor.getLong(0)))
                },
                parameters = 1,
                binders = { bindString(0, kind.name) },
            ).value
}
