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
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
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
import java.sql.SQLException
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class AndroidHostTransactionPersistenceTest {
    private val dispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )

    @Test
    fun openingBalanceCrudAndV8ToV9MigrationWorkOnAndroidHost() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                driver.execute(
                    null,
                    "CREATE TABLE household_platform_probe(probe_id TEXT NOT NULL PRIMARY KEY, text_value TEXT NOT NULL);",
                    0,
                )
                HouseholdDatabase.Schema.migrate(driver, 1L, 8L)

                val clock = MutableFakeClock(EpochMillis(1_000L))
                val groupRepo = SqlDelightAccountGroupRepository(driver, dispatchers)
                val currencyRepo = SqlDelightCurrencyRepository(driver, dispatchers, clock)
                val accountRepo = SqlDelightAccountRepository(driver, dispatchers)

                val cardsGroup =
                    AccountGroup(
                        id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001"),
                        name = "Cards",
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
                val cardAccount =
                    Account(
                        id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001"),
                        name = "Rewards Credit Card",
                        groupId = cardsGroup.id,
                        currencyId = inr.id,
                        classification = AccountClassification.LIABILITY,
                        behavior = AccountBehavior.CREDIT_CARD,
                        sortOrder = 0,
                        lifecycle = AccountLifecycle.ACTIVE,
                        visibleInSelectors = true,
                        includeInTotals = true,
                        createdAt = EpochMillis(500L),
                        updatedAt = EpochMillis(500L),
                    )
                assertIs<AppResult.Success<Unit>>(groupRepo.insert(cardsGroup))
                assertIs<AppResult.Success<Unit>>(currencyRepo.insert(inr))
                assertIs<AppResult.Success<Unit>>(accountRepo.insert(cardAccount))

                HouseholdDatabase.Schema.migrate(driver, 8L, HouseholdDatabase.Schema.version)

                val cols =
                    driver
                        .executeQuery(
                            identifier = null,
                            sql = "PRAGMA table_info(transaction_record);",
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
                        "transaction_id",
                        "kind",
                        "financial_date",
                        "occurred_at_epoch_ms",
                        "account_id",
                        "currency_id",
                        "entered_minor_units",
                        "account_delta_minor",
                        "created_at_epoch_ms",
                        "updated_at_epoch_ms",
                    ),
                    cols,
                )

                var counter = 1
                val idGen =
                    IdGenerator {
                        val suffix = (counter++).toString().padStart(12, '0')
                        "40000000-0000-0000-0000-$suffix"
                    }
                val transactionRepo = SqlDelightTransactionRepository(driver, dispatchers)
                val setOpening = SetOpeningBalanceUseCase(transactionRepo, accountRepo, currencyRepo, idGen, clock)
                val editOpening = EditOpeningBalanceUseCase(transactionRepo, accountRepo, currencyRepo, clock)
                val archiveAccount = ArchiveAccountUseCase(accountRepo, clock)

                val created =
                    assertIs<AppResult.Success<TransactionRecord>>(
                        setOpening(
                            SetOpeningBalanceCommand(
                                accountId = cardAccount.id,
                                financialDate = HouseholdDate(2025, 1, 1),
                                rawBookBalance = MoneyAmount(-5_000L, inr.code),
                            ),
                        ),
                    ).value
                assertEquals(-5_000L, created.accountDeltaMinor)

                clock.nowMillis = EpochMillis(2_000L)
                val edited =
                    assertIs<AppResult.Success<TransactionRecord>>(
                        editOpening(
                            EditOpeningBalanceCommand(
                                accountId = cardAccount.id,
                                transactionId = created.id,
                                financialDate = HouseholdDate(2025, 1, 2),
                                rawBookBalance = MoneyAmount(-4_500L, inr.code),
                            ),
                        ),
                    ).value
                assertEquals(created.id, edited.id)
                assertEquals(-4_500L, edited.accountDeltaMinor)

                val duplicate =
                    setOpening(
                        SetOpeningBalanceCommand(
                            accountId = cardAccount.id,
                            financialDate = HouseholdDate(2025, 1, 3),
                            rawBookBalance = MoneyAmount(-1_000L, inr.code),
                        ),
                    )
                assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(duplicate).error)

                assertFailsWith<SQLException> {
                    driver.execute(null, "DELETE FROM account WHERE account_id = ?;", 1) {
                        bindString(0, cardAccount.id.value)
                    }
                }
                assertFailsWith<SQLException> {
                    driver.execute(null, "DELETE FROM currency WHERE currency_id = ?;", 1) {
                        bindString(0, inr.id.value)
                    }
                }

                clock.nowMillis = EpochMillis(3_000L)
                assertIs<AppResult.Success<Account>>(archiveAccount(cardAccount.id))
                assertEquals(
                    edited,
                    assertIs<AppResult.Success<TransactionRecord?>>(
                        transactionRepo.getOpeningBalanceByAccount(cardAccount.id),
                    ).value,
                )
            }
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
