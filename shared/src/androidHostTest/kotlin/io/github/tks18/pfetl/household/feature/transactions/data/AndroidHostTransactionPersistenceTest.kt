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
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountPosition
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
import io.github.tks18.pfetl.household.feature.tags.data.SqlDelightTagReadRepository
import io.github.tks18.pfetl.household.feature.tags.data.SqlDelightTagRepository
import io.github.tks18.pfetl.household.feature.tags.domain.Tag
import io.github.tks18.pfetl.household.feature.tags.domain.TagId
import io.github.tks18.pfetl.household.feature.tags.domain.TagLifecycle
import io.github.tks18.pfetl.household.feature.transactions.application.CategorizedAmountSpec
import io.github.tks18.pfetl.household.feature.transactions.application.CreateExpenseCommand
import io.github.tks18.pfetl.household.feature.transactions.application.CreateExpenseUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.CreateIncomeCommand
import io.github.tks18.pfetl.household.feature.transactions.application.CreateIncomeUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.CreatedTransaction
import io.github.tks18.pfetl.household.feature.transactions.application.EditOpeningBalanceCommand
import io.github.tks18.pfetl.household.feature.transactions.application.EditOpeningBalanceUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceCommand
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceUseCase
import io.github.tks18.pfetl.household.feature.transactions.domain.CanonicalTransactionPolicy
import io.github.tks18.pfetl.household.feature.transactions.domain.DerivedTransactionSemantics
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedCategorizedTransaction
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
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
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AndroidHostTransactionPersistenceTest {
    private val dispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )

    @Test
    fun openingBalanceCrudAndUpgradeFromV8WorkOnAndroidHost() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                driver.execute(
                    null,
                    "CREATE TABLE household_platform_probe(" +
                        "probe_id TEXT NOT NULL PRIMARY KEY, text_value TEXT NOT NULL);",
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

                // Migrate 8 -> 11 so transaction_record exists at v11, then seed an opening row before v12
                HouseholdDatabase.Schema.migrate(driver, 8L, 11L)
                driver.execute(
                    null,
                    """
                    INSERT INTO transaction_record(
                        transaction_id, kind, financial_date, occurred_at_epoch_ms,
                        account_id, currency_id, entered_minor_units, account_delta_minor,
                        created_at_epoch_ms, updated_at_epoch_ms
                    ) VALUES (
                        '40000000-0000-0000-0000-000000000001', 'OPENING_BALANCE', '2025-01-01', NULL,
                        '${cardAccount.id.value}', '${inr.id.value}', -5000, -5000, 1000, 1000
                    );
                    """.trimIndent(),
                    0,
                )

                HouseholdDatabase.Schema.migrate(driver, 11L, HouseholdDatabase.Schema.version)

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
                        "status",
                        "financial_date",
                        "occurred_at_epoch_ms",
                        "account_id",
                        "currency_id",
                        "category_id",
                        "entered_minor_units",
                        "account_delta_minor",
                        "created_at_epoch_ms",
                        "updated_at_epoch_ms",
                        "voided_at_epoch_ms",
                        "transfer_pair_id",
                    ),
                    cols,
                )

                val transactionRepo = SqlDelightTransactionRepository(driver, dispatchers)
                val migratedOpening =
                    assertIs<AppResult.Success<TransactionRecord?>>(
                        transactionRepo.getOpeningBalanceByAccount(cardAccount.id),
                    ).value
                assertEquals(-5_000L, migratedOpening?.accountDeltaMinor)
                assertEquals(TransactionStatus.POSTED, migratedOpening?.status)
                assertNull(migratedOpening?.categoryId)
                assertNull(migratedOpening?.transferPairId)

                clock.nowMillis = EpochMillis(2_000L)
                val editOpening = EditOpeningBalanceUseCase(transactionRepo, accountRepo, currencyRepo, clock)
                val edited =
                    assertIs<AppResult.Success<TransactionRecord>>(
                        editOpening(
                            EditOpeningBalanceCommand(
                                accountId = cardAccount.id,
                                transactionId = migratedOpening?.id,
                                financialDate = HouseholdDate(2025, 1, 2),
                                rawBookBalance = MoneyAmount(-4_500L, inr.code),
                            ),
                        ),
                    ).value
                assertEquals(migratedOpening?.id, edited.id)
                assertEquals(-4_500L, edited.accountDeltaMinor)

                val setOpening =
                    SetOpeningBalanceUseCase(
                        transactionRepo,
                        accountRepo,
                        currencyRepo,
                        { "40000000-0000-0000-0000-000000000099" },
                        clock,
                    )
                val duplicate =
                    setOpening(
                        SetOpeningBalanceCommand(
                            accountId = cardAccount.id,
                            financialDate = HouseholdDate(2025, 1, 3),
                            rawBookBalance = MoneyAmount(-1_000L, inr.code),
                        ),
                    )
                assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(duplicate).error)

                // Verify canonical EXPENSE + VOIDED exclusion + transaction_tag on Android host
                val categoryRepo = SqlDelightCategoryRepository(driver, dispatchers)
                val groceries =
                    Category(
                        id = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000001"),
                        kind = CategoryKind.EXPENSE,
                        name = "Groceries",
                        parentId = null,
                        sortOrder = 0,
                        lifecycle = CategoryLifecycle.ACTIVE,
                        visibleInSelectors = true,
                        createdAt = EpochMillis(500L),
                        updatedAt = EpochMillis(500L),
                    )
                assertIs<AppResult.Success<Unit>>(categoryRepo.insert(groceries))

                val expenseDelta =
                    assertIs<AppResult.Success<DerivedTransactionSemantics>>(
                        CanonicalTransactionPolicy.validateAndDerive(
                            kind = TransactionKind.EXPENSE,
                            enteredAmount = MoneyAmount(500L, inr.code),
                            account = cardAccount,
                            accountCurrency = inr,
                            category = groceries,
                        ),
                    ).value
                assertEquals(-500L, expenseDelta.accountDeltaMinor)

                val postedExpenseId = "40000000-0000-0000-0000-000000000002"
                val voidedExpenseId = "40000000-0000-0000-0000-000000000003"
                driver.execute(
                    null,
                    """
                    INSERT INTO transaction_record(
                        transaction_id, kind, status, financial_date, occurred_at_epoch_ms,
                        account_id, currency_id, category_id, entered_minor_units, account_delta_minor,
                        created_at_epoch_ms, updated_at_epoch_ms, voided_at_epoch_ms
                    ) VALUES
                    (?, 'EXPENSE', 'POSTED', '2025-01-03', NULL, ?, ?, ?, 500, -500, 2000, 2000, NULL),
                    (?, 'EXPENSE', 'VOIDED', '2025-01-03', NULL, ?, ?, ?, 1000, -1000, 2000, 2500, 2500);
                    """.trimIndent(),
                    8,
                ) {
                    bindString(0, postedExpenseId)
                    bindString(1, cardAccount.id.value)
                    bindString(2, inr.id.value)
                    bindString(3, groceries.id.value)
                    bindString(4, voidedExpenseId)
                    bindString(5, cardAccount.id.value)
                    bindString(6, inr.id.value)
                    bindString(7, groceries.id.value)
                }

                val balanceService = AccountBalanceService(accountRepo, currencyRepo, transactionRepo)
                val cardPos =
                    assertIs<AppResult.Success<AccountPosition>>(balanceService.getPosition(cardAccount.id)).value
                assertEquals(-5_000L, cardPos.rawBalance.minorUnits)
                assertEquals(5_000L, cardPos.classificationAmount.minorUnits)

                val tagRepo = SqlDelightTagRepository(driver, dispatchers)
                val tagReadRepo = SqlDelightTagReadRepository(driver, dispatchers)
                val tag =
                    Tag(
                        id = TagId.fromTrusted("60000000-0000-0000-0000-000000000001"),
                        name = "Card Spend",
                        sortOrder = 0,
                        lifecycle = TagLifecycle.ACTIVE,
                        visibleInSelectors = true,
                        createdAt = EpochMillis(500L),
                        updatedAt = EpochMillis(500L),
                    )
                assertIs<AppResult.Success<Unit>>(tagRepo.insert(tag))
                assertFalse(assertIs<AppResult.Success<Boolean>>(tagReadRepo.isReferenced(tag.id)).value)

                driver.execute(
                    null,
                    "INSERT INTO transaction_tag(transaction_id, tag_id, sort_order) VALUES (?, ?, 0);",
                    2,
                ) {
                    bindString(0, postedExpenseId)
                    bindString(1, tag.id.value)
                }
                assertTrue(assertIs<AppResult.Success<Boolean>>(tagReadRepo.isReferenced(tag.id)).value)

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

                // Verify Phase 028 CreateIncomeUseCase + void on Android host SQLite
                val salaryCategory =
                    Category(
                        id = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000002"),
                        kind = CategoryKind.INCOME,
                        name = "Cashback",
                        parentId = null,
                        sortOrder = 0,
                        lifecycle = CategoryLifecycle.ACTIVE,
                        visibleInSelectors = true,
                        createdAt = EpochMillis(500L),
                        updatedAt = EpochMillis(500L),
                    )
                assertIs<AppResult.Success<Unit>>(categoryRepo.insert(salaryCategory))
                val categoryReadRepo = SqlDelightCategoryReadRepository(driver, dispatchers)
                var incomeCounter = 10
                val incomeIdGen =
                    IdGenerator {
                        val suffix = (incomeCounter++).toString().padStart(12, '0')
                        "40000000-0000-0000-0000-$suffix"
                    }
                val createIncome =
                    CreateIncomeUseCase(
                        transactions = transactionRepo,
                        accounts = accountRepo,
                        currencies = currencyRepo,
                        categories = categoryReadRepo,
                        idGenerator = incomeIdGen,
                        clock = clock,
                    )
                clock.nowMillis = EpochMillis(2_600L)
                val createdIncome =
                    assertIs<AppResult.Success<CreatedTransaction>>(
                        createIncome(
                            CreateIncomeCommand(
                                accountId = cardAccount.id,
                                categoryId = salaryCategory.id,
                                amount = MoneyAmount(1_000L, inr.code),
                                financialDate = HouseholdDate(2025, 1, 4),
                            ),
                        ),
                    ).value
                assertTrue(assertIs<AppResult.Success<Boolean>>(categoryReadRepo.isReferenced(salaryCategory.id)).value)
                assertEquals(
                    -4_000L,
                    assertIs<AppResult.Success<AccountPosition>>(
                        balanceService.getPosition(cardAccount.id),
                    ).value.rawBalance.minorUnits,
                )

                val voidedIncome =
                    assertIs<AppResult.Success<TransactionRecord>>(
                        transactionRepo.void(createdIncome.transactionId, EpochMillis(2_800L)),
                    ).value
                assertEquals(TransactionStatus.VOIDED, voidedIncome.status)
                assertEquals(
                    -5_000L,
                    assertIs<AppResult.Success<AccountPosition>>(
                        balanceService.getPosition(cardAccount.id),
                    ).value.rawBalance.minorUnits,
                )

                clock.nowMillis = EpochMillis(2_900L)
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
                assertIs<AppResult.Success<Unit>>(currencyRepo.insert(usd))
                val travelCategory =
                    Category(
                        id = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000003"),
                        kind = CategoryKind.EXPENSE,
                        name = "Travel",
                        parentId = null,
                        sortOrder = 1,
                        lifecycle = CategoryLifecycle.ACTIVE,
                        visibleInSelectors = true,
                        createdAt = EpochMillis(500L),
                        updatedAt = EpochMillis(500L),
                    )
                assertIs<AppResult.Success<Unit>>(categoryRepo.insert(travelCategory))
                val createExpense =
                    CreateExpenseUseCase(
                        transactions = transactionRepo,
                        accounts = accountRepo,
                        currencies = currencyRepo,
                        categories = categoryReadRepo,
                        idGenerator = incomeIdGen,
                        clock = clock,
                    )
                val foreignExpense =
                    assertIs<AppResult.Success<CreatedTransaction>>(
                        createExpense(
                            CreateExpenseCommand(
                                accountId = cardAccount.id,
                                categoryId = travelCategory.id,
                                amountSpec =
                                    CategorizedAmountSpec.ForeignCurrencyByRate(
                                        foreignAmount = MoneyAmount(1_000L, usd.code),
                                        accountCurrency = inr.code,
                                        rate = ExactRate(85_500_000L, 6),
                                    ),
                                financialDate = HouseholdDate(2025, 1, 5),
                            ),
                        ),
                    ).value
                val persistedFx =
                    assertIs<AppResult.Success<PersistedCategorizedTransaction?>>(
                        transactionRepo.getWithExchangeFact(foreignExpense.transactionId),
                    ).value
                assertEquals(MoneyAmount(1_000L, usd.code), persistedFx?.exchangeFact?.foreignAmount)
                assertEquals(MoneyAmount(85_500L, inr.code), persistedFx?.exchangeFact?.accountAmount)
                assertEquals(
                    -90_500L,
                    assertIs<AppResult.Success<AccountPosition>>(
                        balanceService.getPosition(cardAccount.id),
                    ).value.rawBalance.minorUnits,
                )

                clock.nowMillis = EpochMillis(3_000L)
                assertIs<AppResult.Success<Account>>(ArchiveAccountUseCase(accountRepo, clock)(cardAccount.id))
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
