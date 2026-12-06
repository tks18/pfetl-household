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
import io.github.tks18.pfetl.household.feature.accounts.domain.TransferExpensePolicy
import io.github.tks18.pfetl.household.feature.accounts.domain.TransferExpensePurpose
import io.github.tks18.pfetl.household.feature.categories.data.SqlDelightCategoryRepository
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.transactions.application.CreateTransferCommand
import io.github.tks18.pfetl.household.feature.transactions.application.DeleteTransferCommand
import io.github.tks18.pfetl.household.feature.transactions.application.TransferAmountSpec
import io.github.tks18.pfetl.household.feature.transactions.application.TransferFeeChange
import io.github.tks18.pfetl.household.feature.transactions.application.TransferFeeSpec
import io.github.tks18.pfetl.household.feature.transactions.application.UpdateTransferCommand
import io.github.tks18.pfetl.household.feature.transactions.application.port.ExpenseReportingTotal
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import io.github.tks18.pfetl.household.infrastructure.database.DatabaseKind
import io.github.tks18.pfetl.household.infrastructure.database.HouseholdReadWriteDriverFactory
import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.sql.SQLException
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class TransferFeeAndReportingIntegrationTest {
    private val inr = CurrencyCode.fromTrusted("INR")
    private val usd = CurrencyCode.fromTrusted("USD")
    private val inrId = CurrencyId.fromTrusted("10000000-0000-0000-0000-000000000001")
    private val usdId = CurrencyId.fromTrusted("10000000-0000-0000-0000-000000000002")
    private val checking = AccountId.fromTrusted("20000000-0000-0000-0000-000000000001")
    private val savings = AccountId.fromTrusted("20000000-0000-0000-0000-000000000002")
    private val wallet = AccountId.fromTrusted("20000000-0000-0000-0000-000000000003")
    private val card = AccountId.fromTrusted("20000000-0000-0000-0000-000000000004")
    private val category = CategoryId.fromTrusted("30000000-0000-0000-0000-000000000001")
    private val otherCategory = CategoryId.fromTrusted("30000000-0000-0000-0000-000000000002")
    private val incomeCategory = CategoryId.fromTrusted("30000000-0000-0000-0000-000000000003")
    private val date = HouseholdDate(2026, 12, 7)
    private val nextDay = HouseholdDate(2026, 12, 8)
    private val feeSpec = TransferFeeSpec(wallet, category, MoneyAmount(125, usd))
    private val command =
        CreateTransferCommand(
            sourceAccountId = checking,
            destinationAccountId = savings,
            amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(2_000, inr)),
            financialDate = date,
            fee = feeSpec,
        )

    @Test
    fun fee_is_an_expense_and_reporting_opt_in_leaves_ledger_unchanged() =
        withLedger { driver, session ->
            val reporting = session.transferExpenseReporting
            val created = success(session.transferService.createTransfer(command))
            val fee = assertNotNull(created.fee)
            assertEquals(fee.id, created.pair.feeTransactionId)
            assertEquals(TransactionKind.EXPENSE, fee.kind)
            assertEquals(-125L, fee.accountDeltaMinor)
            assertEquals(wallet, fee.accountId)
            assertEquals(date, fee.financialDate)
            assertNull(fee.transferPairId)
            assertNull(success(session.transactions.getExchangeFact(fee.id)))
            assertEquals(3L, count(driver, "transaction_record"))
            assertEquals(1L, count(driver, "transfer_pair"))
            assertEquals(1L, count(driver, "transfer_fee_link"))
            val balances = mapOf(checking to -2_000L, savings to 2_000L, wallet to -125L)
            assertEquals(balances, success(session.transactions.selectRawBalancesMinorForAllAccounts()))
            val ordinaryUsd = ExpenseReportingTotal(MoneyAmount(125, usd), MoneyAmount(0, usd))
            assertEquals(listOf(ordinaryUsd), success(reporting.expenseTotals(date, date)))

            val savingsPolicy = TransferExpensePolicy(TransferExpensePurpose.SAVINGS, enabled = true)
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(reporting.setPolicy(card, savingsPolicy)).error)
            assertNull(success(reporting.getPolicy(card)))
            assertNull(success(reporting.getPolicy(checking)))
            success(reporting.setPolicy(savings, savingsPolicy))
            val classifiedInr = ExpenseReportingTotal(MoneyAmount(0, inr), MoneyAmount(2_000, inr))
            assertEquals(listOf(classifiedInr, ordinaryUsd), success(reporting.expenseTotals(date, date)))
            assertEquals(emptyList(), success(reporting.expenseTotals(nextDay, nextDay)))
            assertEquals(balances, success(session.transactions.selectRawBalancesMinorForAllAccounts()))
            val persisted = assertNotNull(success(session.transfers.getPair(created.transferPairId)))
            assertEquals(created.outLeg, persisted.outLeg)
            assertEquals(created.inLeg, persisted.inLeg)
            assertEquals(fee, persisted.fee)

            success(reporting.setPolicy(savings, savingsPolicy.copy(enabled = false)))
            assertEquals(listOf(ordinaryUsd), success(reporting.expenseTotals(date, date)))
            assertEquals(balances, success(session.transactions.selectRawBalancesMinorForAllAccounts()))

            assertIs<AppResult.Failure>(session.transactions.void(fee.id, EpochMillis(60_000)))
            assertIs<AppResult.Failure>(session.transactions.update(fee))
            assertIs<AppResult.Failure>(session.transactions.updateWithExchangeFact(fee, null))
            assertFailsWith<SQLException> {
                driver.execute(null, "DELETE FROM transaction_record WHERE transaction_id = '${fee.id.value}'", 0)
            }
            assertFailsWith<SQLException> { driver.execute(null, "DELETE FROM transfer_fee_link", 0) }
            assertFailsWith<SQLException> {
                driver.execute(
                    null,
                    "UPDATE transaction_record SET category_id = '${incomeCategory.value}' " +
                        "WHERE transaction_id = '${fee.id.value}'",
                    0,
                )
            }
        }

    @Test
    fun editing_removing_and_readding_fee_preserves_aggregate_and_fee_provenance() =
        withLedger { driver, session ->
            val created = success(session.transferService.createTransfer(command))
            val original = assertNotNull(created.fee)
            val edit =
                UpdateTransferCommand(
                    transferPairId = created.transferPairId,
                    sourceAccountId = command.sourceAccountId,
                    destinationAccountId = command.destinationAccountId,
                    amountSpec = command.amountSpec,
                    financialDate = nextDay,
                    expectedUpdatedAt = created.pair.updatedAt,
                    feeChange = TransferFeeChange.Set(TransferFeeSpec(checking, otherCategory, MoneyAmount(250, inr))),
                )
            val updated = success(session.transferService.updateTransfer(edit))
            val changed = assertNotNull(updated.fee)
            assertEquals(original.id, changed.id)
            assertEquals(original.createdAt, changed.createdAt)
            assertEquals(checking, changed.accountId)
            assertEquals(otherCategory, changed.categoryId)
            assertEquals(nextDay, changed.financialDate)
            assertEquals(-250L, changed.accountDeltaMinor)
            assertEquals(created.outTransactionId, updated.outTransactionId)
            assertEquals(created.inTransactionId, updated.inTransactionId)
            assertIs<AppError.Conflict>(
                assertIs<AppResult.Failure>(
                    session.transferService.deleteTransfer(
                        DeleteTransferCommand(created.transferPairId, created.pair.updatedAt),
                    ),
                ).error,
            )

            val removed =
                success(
                    session.transferService.updateTransfer(
                        edit.copy(expectedUpdatedAt = updated.updatedAt, feeChange = TransferFeeChange.Remove),
                    ),
                )
            assertNull(removed.fee)
            assertNull(removed.pair.feeTransactionId)
            val afterRemoval = assertNotNull(success(session.transfers.getPair(created.transferPairId)))
            val historical = afterRemoval.removedFees.single()
            assertEquals(original.id, historical.id)
            assertEquals(TransactionStatus.VOIDED, historical.status)
            assertEquals(changed.accountDeltaMinor, historical.accountDeltaMinor)
            assertEquals(emptyList(), success(session.transferExpenseReporting.expenseTotals(date, nextDay)))

            val readded =
                success(
                    session.transferService.updateTransfer(
                        edit.copy(expectedUpdatedAt = removed.updatedAt, feeChange = TransferFeeChange.Set(feeSpec)),
                    ),
                )
            assertNotEquals(original.id, readded.pair.feeTransactionId)
            val reporting = session.transferExpenseReporting
            success(reporting.setPolicy(savings, TransferExpensePolicy(TransferExpensePurpose.SAVINGS, enabled = true)))
            assertEquals(
                listOf(
                    ExpenseReportingTotal(MoneyAmount(0, inr), MoneyAmount(2_000, inr)),
                    ExpenseReportingTotal(MoneyAmount(125, usd), MoneyAmount(0, usd)),
                ),
                success(reporting.expenseTotals(date, nextDay)),
            )
            val deletion = DeleteTransferCommand(created.transferPairId, readded.updatedAt)
            val voided = success(session.transferService.deleteTransfer(deletion))
            assertEquals(readded.pair.feeTransactionId, voided.fee?.id)
            assertEquals(TransactionStatus.VOIDED, voided.fee?.status)
            assertEquals(voided.voidedAt, voided.fee?.voidedAt)
            assertEquals(created.outTransactionId, voided.outTransactionId)
            assertEquals(created.inTransactionId, voided.inTransactionId)
            val stored = assertNotNull(success(session.transfers.getPair(created.transferPairId)))
            assertEquals(listOf(historical), stored.removedFees)
            assertEquals(4L, count(driver, "transaction_record"))
            assertEquals(2L, count(driver, "transfer_fee_link"))
            assertEquals(emptyMap(), success(session.transactions.selectRawBalancesMinorForAllAccounts()))
            assertEquals(emptyList(), success(session.transferExpenseReporting.expenseTotals(date, nextDay)))
        }

    @Test
    fun invalid_fees_and_failed_fee_writes_leave_the_entire_aggregate_unchanged() =
        withLedger { driver, session ->
            val service = session.transferService
            listOf(
                feeSpec.copy(amount = MoneyAmount(0, usd)),
                feeSpec.copy(amount = MoneyAmount(-1, usd)),
                feeSpec.copy(amount = MoneyAmount(125, inr)),
                feeSpec.copy(categoryId = incomeCategory),
            ).forEach { invalid ->
                assertIs<AppError.Validation>(
                    assertIs<AppResult.Failure>(service.createTransfer(command.copy(fee = invalid))).error,
                )
            }
            driver.execute(
                null,
                """
                CREATE TRIGGER fail_fee_link BEFORE INSERT ON transfer_fee_link
                BEGIN SELECT RAISE(ABORT, 'synthetic fee link failure'); END;
                """.trimIndent(),
                0,
            )
            assertIs<AppResult.Failure>(service.createTransfer(command))
            assertEquals(0L, count(driver, "transaction_record"))
            assertEquals(0L, count(driver, "transfer_pair"))
            driver.execute(null, "DROP TRIGGER fail_fee_link", 0)

            val created = success(service.createTransfer(command))
            val original = assertNotNull(success(session.transfers.getPair(created.transferPairId)))
            driver.execute(
                null,
                """
                CREATE TRIGGER fail_fee_update BEFORE UPDATE ON transaction_record
                WHEN old.kind = 'EXPENSE'
                BEGIN SELECT RAISE(ABORT, 'synthetic fee write failure'); END;
                """.trimIndent(),
                0,
            )
            val edit =
                UpdateTransferCommand(
                    transferPairId = created.transferPairId,
                    sourceAccountId = checking,
                    destinationAccountId = savings,
                    amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(3_000, inr)),
                    financialDate = nextDay,
                )
            assertIs<AppResult.Failure>(service.updateTransfer(edit))
            assertEquals(original, success(session.transfers.getPair(created.transferPairId)))
            assertIs<AppResult.Failure>(service.deleteTransfer(DeleteTransferCommand(created.transferPairId)))
            assertEquals(original, success(session.transfers.getPair(created.transferPairId)))
            driver.execute(null, "DROP TRIGGER fail_fee_update", 0)

            val kept = success(service.updateTransfer(edit))
            assertEquals(original.fee?.id, kept.fee?.id)
            assertEquals(nextDay, kept.fee?.financialDate)
            assertEquals(original.fee?.accountDeltaMinor, kept.fee?.accountDeltaMinor)
        }

    private fun withLedger(block: suspend (SqlDriver, TransactionWriteSession) -> Unit) =
        runBlocking {
            val properties = Properties().apply { setProperty("foreign_keys", "true") }
            JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, properties).use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val dispatchers =
                    StandardAppDispatchers(
                        main = Dispatchers.Unconfined,
                        default = Dispatchers.Unconfined,
                        io = Dispatchers.Unconfined,
                    )
                val factory =
                    object : HouseholdReadWriteDriverFactory {
                        override fun databaseFilePath(kind: DatabaseKind): String = JdbcSqliteDriver.IN_MEMORY

                        override fun openReadWriteDriver(kind: DatabaseKind): AppResult<SqlDriver> =
                            AppResult.Success(driver)
                    }
                val clock =
                    object : HouseholdClock {
                        override fun now(): EpochMillis = EpochMillis(50_000)

                        override fun today(): HouseholdDate = date

                        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
                    }
                var nextId = 0
                val session =
                    success(
                        openTransactionWriteSession(
                            factory,
                            dispatchers,
                            idGenerator = { "90000000-0000-4000-8000-${(++nextId).toString().padStart(12, '0')}" },
                            clock = clock,
                        ),
                    )
                val group = AccountGroupId.fromTrusted("40000000-0000-0000-0000-000000000001")
                val now = clock.now()
                success(
                    SqlDelightAccountGroupRepository(driver, dispatchers)
                        .insert(AccountGroup(group, "Sample accounts", 0, AccountGroupLifecycle.ACTIVE, now, now)),
                )
                val rupee = Currency(inrId, inr, "Rupee", "₹", 2, SymbolPosition.BEFORE, CurrencyLifecycle.ACTIVE, 0)
                val dollar = Currency(usdId, usd, "Dollar", "$", 2, SymbolPosition.BEFORE, CurrencyLifecycle.ACTIVE, 1)
                success(session.currencies.insert(rupee))
                success(session.currencies.insert(dollar))
                listOf(checking to "Checking", savings to "Savings", wallet to "Wallet", card to "Card")
                    .forEachIndexed { index, (id, name) ->
                        val classification =
                            if (id == card) AccountClassification.LIABILITY else AccountClassification.ASSET
                        val behavior = if (id == card) AccountBehavior.CREDIT_CARD else AccountBehavior.STANDARD
                        val account =
                            success(
                                Account.create(
                                    id = id,
                                    name = name,
                                    groupId = group,
                                    currencyId = if (id == wallet) usdId else inrId,
                                    classification = classification,
                                    behavior = behavior,
                                    sortOrder = index,
                                    createdAt = now,
                                ),
                            )
                        success(session.accounts.insert(account))
                    }
                val categories = SqlDelightCategoryRepository(driver, dispatchers)
                listOf(category to "Fees", otherCategory to "Services", incomeCategory to "Salary")
                    .forEachIndexed { index, (id, name) ->
                        val kind = if (id == incomeCategory) CategoryKind.INCOME else CategoryKind.EXPENSE
                        val record = Category(id, kind, name, null, index, CategoryLifecycle.ACTIVE, true, now, now)
                        success(categories.insert(record))
                    }
                block(driver, session)
            }
        }

    private fun count(
        driver: SqlDriver,
        table: String,
    ): Long =
        driver
            .executeQuery(
                identifier = null,
                sql = "SELECT COUNT(*) FROM $table",
                mapper = { cursor ->
                    check(cursor.next().value)
                    QueryResult.Value(requireNotNull(cursor.getLong(0)))
                },
                parameters = 0,
            ).value

    private fun <T> success(result: AppResult<T>): T = assertIs<AppResult.Success<T>>(result).value
}
