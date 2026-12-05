package io.github.tks18.pfetl.household.feature.accounts.data

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.accounts.application.AccountBalanceService
import io.github.tks18.pfetl.household.feature.accounts.application.ArchiveAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroup
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountPosition
import io.github.tks18.pfetl.household.feature.currency.data.SqlDelightCurrencyRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceCommand
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceUseCase
import io.github.tks18.pfetl.household.feature.transactions.data.SqlDelightTransactionRepository
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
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
import kotlin.test.assertTrue

class AndroidHostAccountBalancePersistenceTest {
    private val dispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )

    @Test
    fun accountBalanceEngineAsOfBatchAndOverflowWorkOnAndroidHost() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)

                val clock = MutableFakeClock(EpochMillis(1_000L))
                val groupRepo = SqlDelightAccountGroupRepository(driver, dispatchers)
                val currencyRepo = SqlDelightCurrencyRepository(driver, dispatchers, clock)
                val accountRepo = SqlDelightAccountRepository(driver, dispatchers)
                val txRepo = SqlDelightTransactionRepository(driver, dispatchers)
                val balanceService = AccountBalanceService(accountRepo, currencyRepo, txRepo)

                val group =
                    AccountGroup(
                        id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001"),
                        name = "Household",
                        sortOrder = 0,
                        lifecycle = AccountGroupLifecycle.ACTIVE,
                        createdAt = EpochMillis(500L),
                        updatedAt = EpochMillis(500L),
                    )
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
                val cash =
                    Account(
                        id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001"),
                        name = "Cash",
                        groupId = group.id,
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
                val card =
                    Account(
                        id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000002"),
                        name = "Card",
                        groupId = group.id,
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

                assertIs<AppResult.Success<Unit>>(groupRepo.insert(group))
                assertIs<AppResult.Success<Unit>>(currencyRepo.insert(inr))
                assertIs<AppResult.Success<Unit>>(accountRepo.insert(cash))
                assertIs<AppResult.Success<Unit>>(accountRepo.insert(card))

                var seq = 1
                val idGen =
                    IdGenerator {
                        "40000000-0000-0000-0000-${(seq++).toString().padStart(12, '0')}"
                    }
                val setOpening = SetOpeningBalanceUseCase(txRepo, accountRepo, currencyRepo, idGen, clock)
                val archive = ArchiveAccountUseCase(accountRepo, clock)

                assertIs<AppResult.Success<*>>(
                    setOpening(
                        SetOpeningBalanceCommand(
                            accountId = cash.id,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(10_000L, inr.code),
                        ),
                    ),
                )
                assertIs<AppResult.Success<*>>(
                    setOpening(
                        SetOpeningBalanceCommand(
                            accountId = card.id,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(-5_000L, inr.code),
                        ),
                    ),
                )

                driver.execute(null, "PRAGMA ignore_check_constraints = ON;", 0)
                insertSynthetic(
                    driver = driver,
                    transactionId = "41000000-0000-0000-0000-000000000001",
                    accountId = card.id,
                    currencyId = inr.id,
                    financialDate = "2025-01-02",
                    deltaMinor = -2_000L,
                )
                insertSynthetic(
                    driver = driver,
                    transactionId = "41000000-0000-0000-0000-000000000002",
                    accountId = card.id,
                    currencyId = inr.id,
                    financialDate = "2025-01-03",
                    deltaMinor = 3_000L,
                )
                insertSynthetic(
                    driver = driver,
                    transactionId = "41000000-0000-0000-0000-000000000003",
                    accountId = card.id,
                    currencyId = inr.id,
                    financialDate = "2025-01-04",
                    deltaMinor = 500L,
                )
                driver.execute(null, "PRAGMA ignore_check_constraints = OFF;", 0)

                val asOfPositions =
                    assertIs<AppResult.Success<List<AccountPosition>>>(
                        balanceService.getAllPositions(HouseholdDate(2025, 1, 2)),
                    ).value
                assertEquals(
                    -7_000L,
                    asOfPositions.first { it.accountId == card.id }.rawBalance.minorUnits,
                )
                assertEquals(
                    7_000L,
                    asOfPositions.first { it.accountId == card.id }.classificationAmount.minorUnits,
                )

                clock.nowMillis = EpochMillis(2_000L)
                assertIs<AppResult.Success<Account>>(archive(card.id))

                val currentCard =
                    assertIs<AppResult.Success<AccountPosition>>(balanceService.getPosition(card.id)).value
                assertEquals(-3_500L, currentCard.rawBalance.minorUnits)
                assertEquals(3_500L, currentCard.classificationAmount.minorUnits)
                assertEquals(-3_500L, currentCard.netWorthContribution.minorUnits)

                // Visible SQLite overflow check
                driver.execute(null, "PRAGMA ignore_check_constraints = ON;", 0)
                insertSynthetic(
                    driver,
                    "41000000-0000-0000-0000-000000000099",
                    cash.id,
                    inr.id,
                    "2025-01-05",
                    Long.MAX_VALUE,
                )
                driver.execute(null, "PRAGMA ignore_check_constraints = OFF;", 0)
                val overflowResult = balanceService.getRawBalance(cash.id)
                val overflowErr =
                    assertIs<AppError.StorageFailure>(assertIs<AppResult.Failure>(overflowResult).error)
                assertTrue(overflowErr.message.contains("overflow", ignoreCase = true))
            }
        }
    }

    private fun insertSynthetic(
        driver: SqlDriver,
        transactionId: String,
        accountId: AccountId,
        currencyId: CurrencyId,
        financialDate: String,
        deltaMinor: Long,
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
                VALUES (?, 'SYNTHETIC_DELTA', 'POSTED', ?, NULL, ?, ?, NULL, ?, ?, 1000, 1000, NULL);
                """.trimIndent(),
            parameters = 6,
        ) {
            bindString(0, transactionId)
            bindString(1, financialDate)
            bindString(2, accountId.value)
            bindString(3, currencyId.value)
            bindLong(4, deltaMinor)
            bindLong(5, deltaMinor)
        }
    }

    private fun openInMemoryDriver(): SqlDriver =
        JdbcSqliteDriver(
            url = JdbcSqliteDriver.IN_MEMORY,
            properties = Properties().apply { setProperty("foreign_keys", "true") },
        )

    private class MutableFakeClock(
        var nowMillis: EpochMillis,
    ) : HouseholdClock {
        override fun now(): EpochMillis = nowMillis

        override fun today(): HouseholdDate = HouseholdDate(2025, 1, 1)

        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
    }
}
