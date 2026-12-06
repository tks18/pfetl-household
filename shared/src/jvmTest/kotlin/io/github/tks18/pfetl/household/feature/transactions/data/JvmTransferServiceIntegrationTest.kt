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
import io.github.tks18.pfetl.household.feature.currency.data.SqlDelightExchangeRateRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateFact
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateId
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateSource
import io.github.tks18.pfetl.household.feature.currency.domain.RateDirection
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.transactions.application.CreateTransferCommand
import io.github.tks18.pfetl.household.feature.transactions.application.CreatedTransfer
import io.github.tks18.pfetl.household.feature.transactions.application.DeleteTransferCommand
import io.github.tks18.pfetl.household.feature.transactions.application.DeletedTransfer
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceCommand
import io.github.tks18.pfetl.household.feature.transactions.application.TransferAmountSpec
import io.github.tks18.pfetl.household.feature.transactions.application.UpdateTransferCommand
import io.github.tks18.pfetl.household.feature.transactions.application.UpdatedTransfer
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedTransfer
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferExchangeDerivation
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
import io.github.tks18.pfetl.household.infrastructure.database.DatabaseKind
import io.github.tks18.pfetl.household.infrastructure.database.HouseholdReadWriteDriverFactory
import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class JvmTransferServiceIntegrationTest {
    private val dispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )
    private val inr = CurrencyCode.fromTrusted("INR")
    private val usd = CurrencyCode.fromTrusted("USD")
    private val inrId = CurrencyId.fromTrusted("30000000-0000-0000-0000-000000000001")
    private val usdId = CurrencyId.fromTrusted("30000000-0000-0000-0000-000000000002")
    private val groupId = AccountGroupId.fromTrusted("10000000-0000-0000-0000-000000000001")
    private val checkingId = AccountId.fromTrusted("20000000-0000-0000-0000-000000000001")
    private val cardId = AccountId.fromTrusted("20000000-0000-0000-0000-000000000002")
    private val usdAccountId = AccountId.fromTrusted("20000000-0000-0000-0000-000000000003")

    @Test
    fun transfer_service_persists_atomically_updates_balances_and_rolls_back_on_db_failure() =
        runBlocking {
            val driver =
                JdbcSqliteDriver(
                    JdbcSqliteDriver.IN_MEMORY,
                    Properties().apply { setProperty("foreign_keys", "true") },
                )
            driver.use {
                HouseholdDatabase.Schema.create(driver)
                var idCounter = 0
                val clockNow = EpochMillis(50_000L)
                val factory =
                    object : HouseholdReadWriteDriverFactory {
                        override fun databaseFilePath(kind: DatabaseKind): String = JdbcSqliteDriver.IN_MEMORY

                        override fun openReadWriteDriver(kind: DatabaseKind): AppResult<SqlDriver> =
                            AppResult.Success(driver)
                    }
                val session =
                    assertIs<AppResult.Success<TransactionWriteSession>>(
                        openTransactionWriteSession(
                            driverFactory = factory,
                            dispatchers = dispatchers,
                            idGenerator = {
                                idCounter++
                                "90000000-0000-4000-8000-${idCounter.toString().padStart(12, '0')}"
                            },
                            clock =
                                object : HouseholdClock {
                                    override fun now(): EpochMillis = clockNow

                                    override fun today(): HouseholdDate = HouseholdDate(2026, 2, 10)

                                    override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
                                },
                        ),
                    ).value

                val group = AccountGroup(groupId, "Household", 0, AccountGroupLifecycle.ACTIVE, clockNow, clockNow)
                assertIs<AppResult.Success<Unit>>(SqlDelightAccountGroupRepository(driver, dispatchers).insert(group))
                val inrCurrency =
                    Currency(inrId, inr, "Indian Rupee", "₹", 2, SymbolPosition.BEFORE, CurrencyLifecycle.ACTIVE, 0)
                val usdCurrency =
                    Currency(usdId, usd, "US Dollar", "$", 2, SymbolPosition.BEFORE, CurrencyLifecycle.ACTIVE, 1)
                assertIs<AppResult.Success<Unit>>(session.currencies.insert(inrCurrency))
                assertIs<AppResult.Success<Unit>>(session.currencies.insert(usdCurrency))
                assertIs<AppResult.Success<Unit>>(
                    session.accounts.insert(
                        Account(
                            id = checkingId,
                            name = "Checking",
                            groupId = groupId,
                            currencyId = inrId,
                            classification = AccountClassification.ASSET,
                            behavior = AccountBehavior.STANDARD,
                            sortOrder = 0,
                            lifecycle = AccountLifecycle.ACTIVE,
                            visibleInSelectors = true,
                            includeInTotals = true,
                            createdAt = clockNow,
                            updatedAt = clockNow,
                        ),
                    ),
                )
                assertIs<AppResult.Success<Unit>>(
                    session.accounts.insert(
                        Account(
                            id = cardId,
                            name = "Card",
                            groupId = groupId,
                            currencyId = inrId,
                            classification = AccountClassification.LIABILITY,
                            behavior = AccountBehavior.CREDIT_CARD,
                            sortOrder = 1,
                            lifecycle = AccountLifecycle.ACTIVE,
                            visibleInSelectors = true,
                            includeInTotals = true,
                            createdAt = clockNow,
                            updatedAt = clockNow,
                        ),
                    ),
                )
                assertIs<AppResult.Success<Unit>>(
                    session.accounts.insert(
                        Account(
                            id = usdAccountId,
                            name = "Travel USD",
                            groupId = groupId,
                            currencyId = usdId,
                            classification = AccountClassification.ASSET,
                            behavior = AccountBehavior.STANDARD,
                            sortOrder = 2,
                            lifecycle = AccountLifecycle.ACTIVE,
                            visibleInSelectors = true,
                            includeInTotals = true,
                            createdAt = clockNow,
                            updatedAt = clockNow,
                        ),
                    ),
                )
                assertIs<AppResult.Success<*>>(
                    session.setOpeningBalance(
                        SetOpeningBalanceCommand(
                            accountId = checkingId,
                            financialDate = HouseholdDate(2026, 2, 1),
                            rawBookBalance = MoneyAmount(100_000L, inr),
                        ),
                    ),
                )
                assertIs<AppResult.Success<*>>(
                    session.setOpeningBalance(
                        SetOpeningBalanceCommand(
                            accountId = cardId,
                            financialDate = HouseholdDate(2026, 2, 1),
                            rawBookBalance = MoneyAmount(-20_000L, inr),
                        ),
                    ),
                )

                val created =
                    assertIs<AppResult.Success<CreatedTransfer>>(
                        session.transferService.createTransfer(
                            CreateTransferCommand(
                                sourceAccountId = checkingId,
                                destinationAccountId = cardId,
                                amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(15_000L, inr)),
                                financialDate = HouseholdDate(2026, 2, 5),
                                occurredAt = EpochMillis(123_456L),
                            ),
                        ),
                    ).value

                val persisted =
                    assertIs<AppResult.Success<PersistedTransfer?>>(
                        session.transfers.getPair(created.transferPairId),
                    ).value
                assertEquals(PersistedTransfer(created.pair, created.outLeg, created.inLeg), persisted)

                val crossRate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("0.01175")).value
                val crossCreated =
                    assertIs<AppResult.Success<CreatedTransfer>>(
                        session.transferService.createTransfer(
                            CreateTransferCommand(
                                sourceAccountId = checkingId,
                                destinationAccountId = usdAccountId,
                                amountSpec =
                                    TransferAmountSpec.CrossCurrencyByRate(
                                        sourceAmount = MoneyAmount(10_000L, inr),
                                        destinationCurrency = usd,
                                        rate = crossRate,
                                    ),
                                financialDate = HouseholdDate(2026, 2, 6),
                            ),
                        ),
                    ).value
                assertEquals(118L, crossCreated.inLeg.enteredMinorUnits)
                assertEquals(1L, crossCreated.exchangeFact?.roundingDeltaMinor)

                // Mutating global currency_rate history later must not alter reconstructed pair facts.
                val exchangeRates = SqlDelightExchangeRateRepository(driver, dispatchers)
                assertIs<AppResult.Success<Unit>>(
                    exchangeRates.insert(
                        ExchangeRateFact(
                            id = ExchangeRateId.fromTrusted("80000000-0000-4000-8000-000000000001"),
                            baseCurrencyId = inrId,
                            quoteCurrencyId = usdId,
                            effectiveDate = HouseholdDate(2026, 2, 6),
                            rate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("0.025")).value,
                            source = ExchangeRateSource.MANUAL,
                            createdAt = EpochMillis(99_000L),
                        ),
                    ),
                )
                val persistedCross =
                    assertIs<AppResult.Success<PersistedTransfer?>>(
                        session.transfers.getPair(crossCreated.transferPairId),
                    ).value
                assertEquals(
                    PersistedTransfer(crossCreated.pair, crossCreated.outLeg, crossCreated.inLeg),
                    persistedCross,
                )
                assertEquals(crossRate, persistedCross?.exchangeFact?.exactRate)
                assertEquals(RateDirection.DIRECT, persistedCross?.exchangeFact?.rateDirection)
                assertEquals(
                    TransferExchangeDerivation.SOURCE_AMOUNT_AND_RATE,
                    persistedCross?.exchangeFact?.derivation,
                )
                assertEquals(ExactRoundingMode.HALF_UP, persistedCross?.exchangeFact?.roundingMode)

                // No phantom balancing transaction rows; 2 opening + 2 same-currency + 2 cross-currency = 6 rows.
                assertEquals(2L, scalar(driver, "SELECT COUNT(*) FROM transfer_pair"))
                assertEquals(6L, scalar(driver, "SELECT COUNT(*) FROM transaction_record"))

                val positions =
                    assertIs<AppResult.Success<List<AccountPosition>>>(
                        session.accountBalances.getAllPositions(),
                    ).value.associateBy { it.accountId }
                assertEquals(75_000L, positions.getValue(checkingId).rawBalance.minorUnits)
                assertEquals(-5_000L, positions.getValue(cardId).rawBalance.minorUnits)
                assertEquals(118L, positions.getValue(usdAccountId).rawBalance.minorUnits)
                assertEquals(5_000L, positions.getValue(cardId).classificationAmount.minorUnits)
                assertEquals(
                    70_000L,
                    listOf(checkingId, cardId).sumOf { positions.getValue(it).netWorthContribution.minorUnits },
                )

                driver.execute(
                    null,
                    """
                    CREATE TRIGGER abort_transfer_pair BEFORE INSERT ON transfer_pair
                    BEGIN
                        SELECT RAISE(ABORT, 'forced transfer rollback');
                    END;
                    """.trimIndent(),
                    0,
                )
                val failed =
                    assertIs<AppResult.Failure>(
                        session.transferService.createTransfer(
                            CreateTransferCommand(
                                sourceAccountId = checkingId,
                                destinationAccountId = usdAccountId,
                                amountSpec =
                                    TransferAmountSpec.CrossCurrencyAmounts(
                                        sourceAmount = MoneyAmount(5_000L, inr),
                                        destinationAmount = MoneyAmount(60L, usd),
                                    ),
                                financialDate = HouseholdDate(2026, 2, 7),
                            ),
                        ),
                    )
                assertIs<AppError.StorageFailure>(failed.error)
                assertEquals(2L, scalar(driver, "SELECT COUNT(*) FROM transfer_pair"))
                assertEquals(6L, scalar(driver, "SELECT COUNT(*) FROM transaction_record"))
                assertEquals(
                    75_000L,
                    assertIs<AppResult.Success<AccountPosition>>(
                        session.accountBalances.getPosition(checkingId),
                    ).value.rawBalance.minorUnits,
                )
                assertEquals(
                    118L,
                    assertIs<AppResult.Success<AccountPosition>>(
                        session.accountBalances.getPosition(usdAccountId),
                    ).value.rawBalance.minorUnits,
                )

                // Now test atomic updateTransfer end-to-end against real SQLite:
                // Edit same-currency transfer -> cross-currency, preserving pair/leg IDs and updating balances.
                val editedCross =
                    assertIs<AppResult.Success<UpdatedTransfer>>(
                        session.transferService.updateTransfer(
                            UpdateTransferCommand(
                                transferPairId = created.transferPairId,
                                sourceAccountId = checkingId,
                                destinationAccountId = usdAccountId,
                                amountSpec =
                                    TransferAmountSpec.CrossCurrencyAmounts(
                                        sourceAmount = MoneyAmount(20_000L, inr),
                                        destinationAmount = MoneyAmount(240L, usd),
                                    ),
                                financialDate = HouseholdDate(2026, 2, 8),
                                occurredAt = EpochMillis(222_222L),
                                expectedUpdatedAt = created.pair.updatedAt,
                            ),
                        ),
                    ).value
                assertEquals(created.transferPairId, editedCross.transferPairId)
                assertEquals(created.outTransactionId, editedCross.outTransactionId)
                assertEquals(created.inTransactionId, editedCross.inTransactionId)
                assertEquals(2L, scalar(driver, "SELECT COUNT(*) FROM transfer_pair"))
                assertEquals(6L, scalar(driver, "SELECT COUNT(*) FROM transaction_record"))
                assertEquals(
                    70_000L,
                    assertIs<AppResult.Success<AccountPosition>>(
                        session.accountBalances.getPosition(checkingId),
                    ).value.rawBalance.minorUnits,
                )
                assertEquals(
                    -20_000L,
                    assertIs<AppResult.Success<AccountPosition>>(
                        session.accountBalances.getPosition(cardId),
                    ).value.rawBalance.minorUnits,
                )
                assertEquals(
                    358L,
                    assertIs<AppResult.Success<AccountPosition>>(
                        session.accountBalances.getPosition(usdAccountId),
                    ).value.rawBalance.minorUnits,
                )

                // Inject failure during transfer_pair UPDATE and verify full rollback.
                driver.execute(
                    null,
                    """
                    CREATE TRIGGER abort_transfer_update BEFORE UPDATE ON transfer_pair
                    BEGIN
                        SELECT RAISE(ABORT, 'forced update rollback');
                    END;
                    """.trimIndent(),
                    0,
                )
                val failedEdit =
                    assertIs<AppResult.Failure>(
                        session.transferService.updateTransfer(
                            UpdateTransferCommand(
                                transferPairId = created.transferPairId,
                                sourceAccountId = checkingId,
                                destinationAccountId = cardId,
                                amountSpec = TransferAmountSpec.SameCurrency(MoneyAmount(5_000L, inr)),
                                financialDate = HouseholdDate(2026, 2, 9),
                                expectedUpdatedAt = editedCross.updatedAt,
                            ),
                        ),
                    )
                assertIs<AppError.StorageFailure>(failedEdit.error)
                assertEquals(
                    PersistedTransfer(editedCross.pair, editedCross.outLeg, editedCross.inLeg),
                    assertIs<AppResult.Success<PersistedTransfer?>>(
                        session.transfers.getPair(created.transferPairId),
                    ).value,
                )
                assertEquals(
                    70_000L,
                    assertIs<AppResult.Success<AccountPosition>>(
                        session.accountBalances.getPosition(checkingId),
                    ).value.rawBalance.minorUnits,
                )
                assertEquals(
                    358L,
                    assertIs<AppResult.Success<AccountPosition>>(
                        session.accountBalances.getPosition(usdAccountId),
                    ).value.rawBalance.minorUnits,
                )

                // Drop update trigger and verify end-to-end deleteTransfer reverts balances & retains history
                driver.execute(null, "DROP TRIGGER abort_transfer_update;", 0)
                val deleted =
                    assertIs<AppResult.Success<DeletedTransfer>>(
                        session.transferService.deleteTransfer(
                            DeleteTransferCommand(
                                transferPairId = created.transferPairId,
                                expectedUpdatedAt = editedCross.updatedAt,
                            ),
                        ),
                    ).value
                assertEquals(TransactionStatus.VOIDED, deleted.outLeg.status)
                assertEquals(TransactionStatus.VOIDED, deleted.inLeg.status)
                assertEquals(created.transferPairId, deleted.transferPairId)
                assertEquals(
                    90_000L,
                    assertIs<AppResult.Success<AccountPosition>>(
                        session.accountBalances.getPosition(checkingId),
                    ).value.rawBalance.minorUnits,
                )
                assertEquals(
                    -20_000L,
                    assertIs<AppResult.Success<AccountPosition>>(
                        session.accountBalances.getPosition(cardId),
                    ).value.rawBalance.minorUnits,
                )
                assertEquals(
                    118L,
                    assertIs<AppResult.Success<AccountPosition>>(
                        session.accountBalances.getPosition(usdAccountId),
                    ).value.rawBalance.minorUnits,
                )
                val stored =
                    assertIs<AppResult.Success<PersistedTransfer?>>(
                        session.transfers.getPair(created.transferPairId),
                    ).value
                assertEquals(true, stored?.isVoided)
                assertEquals(editedCross.exchangeFact, stored?.exchangeFact)
            }
        }

    private fun scalar(
        driver: SqlDriver,
        sql: String,
    ): Long =
        driver
            .executeQuery(
                identifier = null,
                sql = sql,
                mapper = { cursor ->
                    check(cursor.next().value)
                    QueryResult.Value(requireNotNull(cursor.getLong(0)))
                },
                parameters = 0,
            ).value
}
