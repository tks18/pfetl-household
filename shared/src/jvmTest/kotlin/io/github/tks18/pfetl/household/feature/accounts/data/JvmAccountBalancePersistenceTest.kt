package io.github.tks18.pfetl.household.feature.accounts.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.accounts.application.AccountBalanceService
import io.github.tks18.pfetl.household.feature.accounts.application.ArchiveAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.MoveAccountToGroupUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.SetAccountIncludeInTotalsUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.SetAccountSelectorVisibilityUseCase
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
import io.github.tks18.pfetl.household.feature.currency.data.SqlDelightCurrencyRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceCommand
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceUseCase
import io.github.tks18.pfetl.household.feature.transactions.data.SqlDelightTransactionRepository
import io.github.tks18.pfetl.household.feature.transactions.data.TransactionReadSession
import io.github.tks18.pfetl.household.feature.transactions.data.openTransactionReadSession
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
import kotlin.test.assertTrue

class JvmAccountBalancePersistenceTest {
    private val testDispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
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

    private val cashGroup =
        AccountGroup(
            id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001"),
            name = "Cash & Bank",
            sortOrder = 0,
            lifecycle = AccountGroupLifecycle.ACTIVE,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val altGroup =
        AccountGroup(
            id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000002"),
            name = "Cards & Loans",
            sortOrder = 1,
            lifecycle = AccountGroupLifecycle.ACTIVE,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )

    private val cashAsset =
        Account(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001"),
            name = "Cash",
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
    private val bankAsset =
        Account(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000002"),
            name = "Bank",
            groupId = cashGroup.id,
            currencyId = inr.id,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.DEBIT_CARD,
            sortOrder = 1,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val cardLiability =
        Account(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000003"),
            name = "Card",
            groupId = altGroup.id,
            currencyId = inr.id,
            classification = AccountClassification.LIABILITY,
            behavior = AccountBehavior.CREDIT_CARD,
            sortOrder = 2,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val loanLiability =
        Account(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000004"),
            name = "Loan",
            groupId = altGroup.id,
            currencyId = usd.id,
            classification = AccountClassification.LIABILITY,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 3,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )

    @Test
    fun no_transactions_and_worked_asset_liability_credit_and_as_of_semantics() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupEnv(driver)

                // No transactions -> zero in account currency
                val emptyUsd =
                    assertIs<AppResult.Success<AccountRawBalance>>(env.service.getRawBalance(loanLiability.id)).value
                assertEquals(MoneyAmount.zero(usd.code), emptyUsd.amount)
                val emptyUsdPos =
                    assertIs<AppResult.Success<AccountPosition>>(env.service.getPosition(loanLiability.id)).value
                assertEquals(MoneyAmount.zero(usd.code), emptyUsdPos.classificationAmount)

                // Asset opening + synthetic deltas: +10_000 - 2_000 + 500 = +8_500
                assertIs<AppResult.Success<*>>(
                    env.setOpening(
                        SetOpeningBalanceCommand(
                            accountId = cashAsset.id,
                            financialDate = HouseholdDate(2025, 1, 10),
                            rawBookBalance = MoneyAmount(10_000L, inr.code),
                        ),
                    ),
                )
                insertSyntheticDelta(
                    driver = driver,
                    transactionId = "41000000-0000-0000-0000-000000000001",
                    accountId = cashAsset.id,
                    currencyId = inr.id,
                    financialDate = "2025-01-11",
                    deltaMinor = -2_000L,
                )
                insertSyntheticDelta(
                    driver = driver,
                    transactionId = "41000000-0000-0000-0000-000000000002",
                    accountId = cashAsset.id,
                    currencyId = inr.id,
                    financialDate = "2025-01-15",
                    deltaMinor = 500L,
                )

                // As-of before opening -> 0
                val beforeOpening =
                    assertIs<AppResult.Success<AccountRawBalance>>(
                        env.service.getRawBalance(cashAsset.id, HouseholdDate(2025, 1, 9)),
                    ).value
                assertEquals(0L, beforeOpening.amount.minorUnits)

                // As-of on opening -> +10_000
                val onOpening =
                    assertIs<AppResult.Success<AccountRawBalance>>(
                        env.service.getRawBalance(cashAsset.id, HouseholdDate(2025, 1, 10)),
                    ).value
                assertEquals(10_000L, onOpening.amount.minorUnits)

                // Future transaction excluded on 2025-01-12 -> +8_000
                val midDate =
                    assertIs<AppResult.Success<AccountPosition>>(
                        env.service.getPosition(cashAsset.id, HouseholdDate(2025, 1, 12)),
                    ).value
                assertEquals(8_000L, midDate.rawBalance.minorUnits)
                assertEquals(8_000L, midDate.classificationAmount.minorUnits)
                assertEquals(8_000L, midDate.netWorthContribution.minorUnits)

                // Current -> +8_500
                val currentAsset =
                    assertIs<AppResult.Success<AccountPosition>>(env.service.getPosition(cashAsset.id)).value
                assertEquals(8_500L, currentAsset.rawBalance.minorUnits)
                assertEquals(8_500L, currentAsset.classificationAmount.minorUnits)
                assertEquals(8_500L, currentAsset.netWorthContribution.minorUnits)

                // Liability credit balance: raw +300 -> signed outstanding -300, net worth +300
                assertIs<AppResult.Success<*>>(
                    env.setOpening(
                        SetOpeningBalanceCommand(
                            accountId = loanLiability.id,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(300L, usd.code),
                        ),
                    ),
                )
                val creditLiability =
                    assertIs<AppResult.Success<AccountPosition>>(env.service.getPosition(loanLiability.id)).value
                assertEquals(300L, creditLiability.rawBalance.minorUnits)
                assertEquals(-300L, creditLiability.classificationAmount.minorUnits)
                assertEquals(300L, creditLiability.netWorthContribution.minorUnits)
            }
        }
    }

    @Test
    fun phase_23_manual_financial_proof_and_policy_independence() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupEnv(driver)

                assertIs<AppResult.Success<*>>(
                    env.setOpening(
                        SetOpeningBalanceCommand(
                            accountId = cashAsset.id,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(10_000L, inr.code),
                        ),
                    ),
                )
                assertIs<AppResult.Success<*>>(
                    env.setOpening(
                        SetOpeningBalanceCommand(
                            accountId = bankAsset.id,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(25_000L, inr.code),
                        ),
                    ),
                )
                assertIs<AppResult.Success<*>>(
                    env.setOpening(
                        SetOpeningBalanceCommand(
                            accountId = cardLiability.id,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(-5_000L, inr.code),
                        ),
                    ),
                )
                assertIs<AppResult.Success<*>>(
                    env.setOpening(
                        SetOpeningBalanceCommand(
                            accountId = loanLiability.id,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(-50_000L, usd.code),
                        ),
                    ),
                )

                // Card synthetic deltas: opening -5000, purchase -2000, payment +3000, rebate +500
                insertSyntheticDelta(
                    driver = driver,
                    transactionId = "42000000-0000-0000-0000-000000000001",
                    accountId = cardLiability.id,
                    currencyId = inr.id,
                    financialDate = "2025-01-02",
                    deltaMinor = -2_000L,
                )
                insertSyntheticDelta(
                    driver = driver,
                    transactionId = "42000000-0000-0000-0000-000000000002",
                    accountId = cardLiability.id,
                    currencyId = inr.id,
                    financialDate = "2025-01-03",
                    deltaMinor = 3_000L,
                )
                insertSyntheticDelta(
                    driver = driver,
                    transactionId = "42000000-0000-0000-0000-000000000003",
                    accountId = cardLiability.id,
                    currencyId = inr.id,
                    financialDate = "2025-01-04",
                    deltaMinor = 500L,
                )

                val initialCardPos =
                    assertIs<AppResult.Success<AccountPosition>>(env.service.getPosition(cardLiability.id)).value
                assertEquals(-3_500L, initialCardPos.rawBalance.minorUnits)
                assertEquals(3_500L, initialCardPos.classificationAmount.minorUnits)
                assertEquals(-3_500L, initialCardPos.netWorthContribution.minorUnits)

                // Toggle visibility, includeInTotals, group membership, and archive; values must stay identical
                env.clock.nowMillis = EpochMillis(2_000L)
                assertIs<AppResult.Success<Account>>(env.setVisibility(cardLiability.id, false))
                val afterHidden =
                    assertIs<AppResult.Success<AccountPosition>>(env.service.getPosition(cardLiability.id)).value
                assertEquals(initialCardPos, afterHidden)

                env.clock.nowMillis = EpochMillis(3_000L)
                assertIs<AppResult.Success<Account>>(env.setIncludeInTotals(cardLiability.id, false))
                val afterTotalsExcluded =
                    assertIs<AppResult.Success<AccountPosition>>(env.service.getPosition(cardLiability.id)).value
                assertEquals(initialCardPos, afterTotalsExcluded)

                env.clock.nowMillis = EpochMillis(4_000L)
                assertIs<AppResult.Success<Account>>(env.moveToGroup(cardLiability.id, cashGroup.id))
                val afterGroupMove =
                    assertIs<AppResult.Success<AccountPosition>>(env.service.getPosition(cardLiability.id)).value
                assertEquals(initialCardPos, afterGroupMove)

                env.clock.nowMillis = EpochMillis(5_000L)
                assertIs<AppResult.Success<Account>>(env.archive(cardLiability.id))
                val afterArchive =
                    assertIs<AppResult.Success<AccountPosition>>(env.service.getPosition(cardLiability.id)).value
                assertEquals(initialCardPos, afterArchive)

                // Cross-currency batch preserves separate currencies cleanly
                val allPositions =
                    assertIs<AppResult.Success<List<AccountPosition>>>(env.service.getAllPositions()).value
                assertEquals(4, allPositions.size)
                assertEquals(inr.code, allPositions.first { it.accountId == bankAsset.id }.rawBalance.currency)
                assertEquals(usd.code, allPositions.first { it.accountId == loanLiability.id }.rawBalance.currency)
            }
        }
    }

    @Test
    fun batch_query_avoids_per_account_sql_loop_and_resolves_archived_currency() {
        runBlocking {
            val countingDriver = CountingSqlDriver(openInMemoryDriver())
            countingDriver.use { driver ->
                val env = setupEnv(driver)
                val eur =
                    Currency(
                        id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000003"),
                        code = CurrencyCode.fromTrusted("EUR"),
                        name = "Euro",
                        symbol = "€",
                        decimalScale = 2,
                        symbolPosition = SymbolPosition.BEFORE,
                        lifecycle = CurrencyLifecycle.ACTIVE,
                        sortOrder = 3,
                    )
                assertIs<AppResult.Success<Unit>>(env.currencyRepo.insert(eur))

                val seededIds = linkedSetOf<AccountId>()
                for (i in 1..10) {
                    val accountId = AccountId.fromTrusted("31000000-0000-0000-0000-${i.toString().padStart(12, '0')}")
                    seededIds.add(accountId)
                    val account =
                        Account(
                            id = accountId,
                            name = "Account $i",
                            groupId = cashGroup.id,
                            currencyId = if (i == 10) eur.id else inr.id,
                            classification =
                                if (i % 2 == 0) AccountClassification.LIABILITY else AccountClassification.ASSET,
                            behavior =
                                if (i % 2 == 0) AccountBehavior.CREDIT_CARD else AccountBehavior.STANDARD,
                            sortOrder = 10 + i,
                            lifecycle = AccountLifecycle.ACTIVE,
                            visibleInSelectors = true,
                            includeInTotals = true,
                            createdAt = EpochMillis(500L),
                            updatedAt = EpochMillis(500L),
                        )
                    assertIs<AppResult.Success<Unit>>(env.accountRepo.insert(account))
                    assertIs<AppResult.Success<*>>(
                        env.setOpening(
                            SetOpeningBalanceCommand(
                                accountId = accountId,
                                financialDate = HouseholdDate(2025, 1, 1),
                                rawBookBalance =
                                    MoneyAmount(
                                        minorUnits = i * 100L,
                                        currency = if (i == 10) eur.code else inr.code,
                                    ),
                            ),
                        ),
                    )
                }

                // Archive EUR after account creation; batch read must still resolve EUR
                assertIs<AppResult.Success<Unit>>(env.currencyRepo.archive(eur.id, EpochMillis(2_000L)))

                driver.resetQueryCount()
                val batchPositions =
                    assertIs<AppResult.Success<List<AccountPosition>>>(
                        env.service.getPositionsForAccounts(seededIds),
                    ).value
                assertEquals(10, batchPositions.size)
                // Fixed 3 queries: accounts.listByIds + currencies.listAll + transaction aggregate
                assertEquals(3, driver.queryCount)
                assertEquals(eur.code, batchPositions.last().rawBalance.currency)

                driver.resetQueryCount()
                val allPositions =
                    assertIs<AppResult.Success<List<AccountPosition>>>(
                        env.service.getAllPositions(HouseholdDate(2025, 1, 1)),
                    ).value
                assertEquals(14, allPositions.size)
                // Fixed 3 queries regardless of 14 accounts
                assertEquals(3, driver.queryCount)
            }
        }
    }

    @Test
    fun aggregate_overflow_and_near_supported_bounds_behave_visibly() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupEnv(driver)

                // Near Long.MAX_VALUE succeeds without wrapping
                assertIs<AppResult.Success<*>>(
                    env.setOpening(
                        SetOpeningBalanceCommand(
                            accountId = cashAsset.id,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(Long.MAX_VALUE - 10L, inr.code),
                        ),
                    ),
                )
                insertSyntheticDelta(
                    driver = driver,
                    transactionId = "43000000-0000-0000-0000-000000000001",
                    accountId = cashAsset.id,
                    currencyId = inr.id,
                    financialDate = "2025-01-02",
                    deltaMinor = 10L,
                )
                val maxAsset =
                    assertIs<AppResult.Success<AccountPosition>>(env.service.getPosition(cashAsset.id)).value
                assertEquals(Long.MAX_VALUE, maxAsset.rawBalance.minorUnits)

                // Exceeding Long.MAX_VALUE triggers SQLite integer overflow -> AppError.StorageFailure
                insertSyntheticDelta(
                    driver = driver,
                    transactionId = "43000000-0000-0000-0000-000000000002",
                    accountId = cashAsset.id,
                    currencyId = inr.id,
                    financialDate = "2025-01-03",
                    deltaMinor = 1L,
                )
                val maxOverflow = env.service.getRawBalance(cashAsset.id)
                val maxErr = assertIs<AppError.StorageFailure>(assertIs<AppResult.Failure>(maxOverflow).error)
                assertTrue(maxErr.message.contains("overflow", ignoreCase = true))

                // Near Long.MIN_VALUE succeeds as raw balance & asset, and exceeding fails visibly
                assertIs<AppResult.Success<*>>(
                    env.setOpening(
                        SetOpeningBalanceCommand(
                            accountId = bankAsset.id,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(Long.MIN_VALUE + 10L, inr.code),
                        ),
                    ),
                )
                insertSyntheticDelta(
                    driver = driver,
                    transactionId = "43000000-0000-0000-0000-000000000003",
                    accountId = bankAsset.id,
                    currencyId = inr.id,
                    financialDate = "2025-01-02",
                    deltaMinor = -10L,
                )
                val minAsset =
                    assertIs<AppResult.Success<AccountRawBalance>>(env.service.getRawBalance(bankAsset.id)).value
                assertEquals(Long.MIN_VALUE, minAsset.amount.minorUnits)

                insertSyntheticDelta(
                    driver = driver,
                    transactionId = "43000000-0000-0000-0000-000000000004",
                    accountId = bankAsset.id,
                    currencyId = inr.id,
                    financialDate = "2025-01-03",
                    deltaMinor = -1L,
                )
                val minOverflow = env.service.getRawBalance(bankAsset.id)
                val minErr = assertIs<AppError.StorageFailure>(assertIs<AppResult.Failure>(minOverflow).error)
                assertTrue(minErr.message.contains("overflow", ignoreCase = true))

                // Liability at exact Long.MIN_VALUE fails negation projection visibly rather than wrapping
                assertIs<AppResult.Success<*>>(
                    env.setOpening(
                        SetOpeningBalanceCommand(
                            accountId = loanLiability.id,
                            financialDate = HouseholdDate(2025, 1, 1),
                            rawBookBalance = MoneyAmount(Long.MIN_VALUE, usd.code),
                        ),
                    ),
                )
                val minLiabilityPos = env.service.getPosition(loanLiability.id)
                val liabilityErr =
                    assertIs<AppError.Validation>(assertIs<AppResult.Failure>(minLiabilityPos).error)
                assertEquals(ValidationReason.OUT_OF_RANGE, liabilityErr.reason)
            }
        }
    }

    @Test
    fun query_plan_uses_account_date_index_on_synthetic_history_without_temp_btree() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupEnv(driver)
                val allAccounts = listOf(cashAsset, bankAsset, cardLiability, loanLiability)
                driver.execute(null, "PRAGMA ignore_check_constraints = ON;", 0)
                var seq = 1
                for (day in 1..30) {
                    val date = "2025-01-${day.toString().padStart(2, '0')}"
                    for (acc in allAccounts) {
                        for (entry in 1..10) {
                            val id = "44000000-0000-0000-0000-${(seq++).toString().padStart(12, '0')}"
                            insertSyntheticRowUnsafe(
                                driver = driver,
                                transactionId = id,
                                accountId = acc.id,
                                currencyId = acc.currencyId,
                                financialDate = date,
                                deltaMinor = if (entry % 2 == 0) 100L else -50L,
                            )
                        }
                    }
                }
                driver.execute(null, "PRAGMA ignore_check_constraints = OFF;", 0)

                // Verify single-account current & as-of use idx_transaction_account_status_date SEARCH
                val singlePlan =
                    explainQueryPlan(
                        driver,
                        """
                        SELECT CAST(COALESCE(SUM(account_delta_minor), 0) AS INTEGER)
                        FROM transaction_record
                        WHERE account_id = '${cashAsset.id.value}'
                          AND status = 'POSTED';
                        """.trimIndent(),
                    )
                assertTrue(
                    singlePlan.any { it.contains("idx_transaction_account_status_date") && it.contains("SEARCH") },
                    "Expected SEARCH on idx_transaction_account_status_date, got: $singlePlan",
                )

                val singleAsOfPlan =
                    explainQueryPlan(
                        driver,
                        """
                        SELECT CAST(COALESCE(SUM(account_delta_minor), 0) AS INTEGER)
                        FROM transaction_record
                        WHERE account_id = '${cashAsset.id.value}'
                          AND status = 'POSTED'
                          AND financial_date <= '2025-01-15';
                        """.trimIndent(),
                    )
                assertTrue(
                    singleAsOfPlan.any {
                        it.contains("idx_transaction_account_status_date") && it.contains("SEARCH")
                    },
                    "Expected SEARCH on idx_transaction_account_status_date for as-of, got: $singleAsOfPlan",
                )

                // Verify batch GROUP BY scans index in account_id order with zero TEMP B-TREE
                val allPlan =
                    explainQueryPlan(
                        driver,
                        """
                        SELECT account_id, CAST(COALESCE(SUM(account_delta_minor), 0) AS INTEGER)
                        FROM transaction_record
                        WHERE status = 'POSTED'
                        GROUP BY account_id;
                        """.trimIndent(),
                    )
                assertTrue(
                    allPlan.any { it.contains("idx_transaction_account_status_date") },
                    "Expected idx_transaction_account_status_date for GROUP BY, got: $allPlan",
                )
                assertFalse(allPlan.any { it.contains("TEMP B-TREE", ignoreCase = true) })

                val subsetAsOfPlan =
                    explainQueryPlan(
                        driver,
                        """
                        SELECT account_id, CAST(COALESCE(SUM(account_delta_minor), 0) AS INTEGER)
                        FROM transaction_record
                        WHERE account_id IN ('${cashAsset.id.value}', '${cardLiability.id.value}')
                          AND status = 'POSTED'
                          AND financial_date <= '2025-01-15'
                        GROUP BY account_id;
                        """.trimIndent(),
                    )
                assertTrue(
                    subsetAsOfPlan.any { it.contains("idx_transaction_account_status_date") },
                    "Expected idx_transaction_account_status_date for IN + as-of GROUP BY, got: $subsetAsOfPlan",
                )
                assertFalse(subsetAsOfPlan.any { it.contains("TEMP B-TREE", ignoreCase = true) })

                // Check aggregated sum for 15 days * 10 rows/day = 150 rows (+50 net per 2 rows -> +3_750)
                val cashHalfMonth =
                    assertIs<AppResult.Success<AccountRawBalance>>(
                        env.service.getRawBalance(cashAsset.id, HouseholdDate(2025, 1, 15)),
                    ).value
                assertEquals(3_750L, cashHalfMonth.amount.minorUnits)
            }
        }
    }

    @Test
    fun read_only_session_derives_identical_balances_and_positions() {
        runBlocking {
            val tempDir = Files.createTempDirectory("pfetl-phase23-ro-").toFile()
            try {
                val householdFile = File(tempDir, DatabaseFileNames.HOUSEHOLD_DB)
                openFileDriver(householdFile).use { rwDriver ->
                    val env = setupEnv(rwDriver)
                    assertIs<AppResult.Success<*>>(
                        env.setOpening(
                            SetOpeningBalanceCommand(
                                accountId = cardLiability.id,
                                financialDate = HouseholdDate(2025, 1, 1),
                                rawBookBalance = MoneyAmount(-5_000L, inr.code),
                            ),
                        ),
                    )
                    insertSyntheticDelta(
                        rwDriver,
                        "45000000-0000-0000-0000-000000000001",
                        cardLiability.id,
                        inr.id,
                        "2025-01-02",
                        1_500L,
                    )
                }

                val session =
                    assertIs<AppResult.Success<TransactionReadSession>>(
                        openTransactionReadSession(
                            driverFactory = JvmReadOnlyDatabaseDriverFactory(),
                            databasePath = householdFile.absolutePath,
                            dispatchers = testDispatchers,
                        ),
                    ).value
                session.use {
                    val pos =
                        assertIs<AppResult.Success<AccountPosition>>(
                            it.accountBalances.getPosition(cardLiability.id),
                        ).value
                    assertEquals(-3_500L, pos.rawBalance.minorUnits)
                    assertEquals(3_500L, pos.classificationAmount.minorUnits)
                    assertEquals(-3_500L, pos.netWorthContribution.minorUnits)
                }
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    private suspend fun setupEnv(driver: SqlDriver): BalanceTestEnv {
        HouseholdDatabase.Schema.create(driver)
        val clock = MutableFakeClock(EpochMillis(1_000L))
        val groupRepo = SqlDelightAccountGroupRepository(driver, testDispatchers)
        val currencyRepo = SqlDelightCurrencyRepository(driver, testDispatchers, clock)
        val accountRepo = SqlDelightAccountRepository(driver, testDispatchers)
        val txRepo = SqlDelightTransactionRepository(driver, testDispatchers)

        listOf(cashGroup, altGroup).forEach { assertIs<AppResult.Success<Unit>>(groupRepo.insert(it)) }
        listOf(inr, usd).forEach { assertIs<AppResult.Success<Unit>>(currencyRepo.insert(it)) }
        listOf(cashAsset, bankAsset, cardLiability, loanLiability).forEach {
            assertIs<AppResult.Success<Unit>>(accountRepo.insert(it))
        }

        var idCounter = 1
        val idGen =
            IdGenerator {
                val suffix = (idCounter++).toString().padStart(12, '0')
                "40000000-0000-0000-0000-$suffix"
            }

        return BalanceTestEnv(
            clock = clock,
            currencyRepo = currencyRepo,
            accountRepo = accountRepo,
            service = AccountBalanceService(accountRepo, currencyRepo, txRepo),
            setOpening = SetOpeningBalanceUseCase(txRepo, accountRepo, currencyRepo, idGen, clock),
            setVisibility = SetAccountSelectorVisibilityUseCase(accountRepo, clock),
            setIncludeInTotals = SetAccountIncludeInTotalsUseCase(accountRepo, clock),
            moveToGroup = MoveAccountToGroupUseCase(accountRepo, groupRepo, clock),
            archive = ArchiveAccountUseCase(accountRepo, clock),
        )
    }

    private fun insertSyntheticDelta(
        driver: SqlDriver,
        transactionId: String,
        accountId: AccountId,
        currencyId: CurrencyId,
        financialDate: String,
        deltaMinor: Long,
    ) {
        HouseholdDatabase(driver).transaction {
            driver.execute(null, "PRAGMA ignore_check_constraints = ON;", 0)
            insertSyntheticRowUnsafe(driver, transactionId, accountId, currencyId, financialDate, deltaMinor)
            driver.execute(null, "PRAGMA ignore_check_constraints = OFF;", 0)
        }
    }

    private fun insertSyntheticRowUnsafe(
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

    private class CountingSqlDriver(
        private val delegate: SqlDriver,
    ) : SqlDriver by delegate {
        var queryCount: Int = 0
            private set

        fun resetQueryCount() {
            queryCount = 0
        }

        override fun <R> executeQuery(
            identifier: Int?,
            sql: String,
            mapper: (SqlCursor) -> QueryResult<R>,
            parameters: Int,
            binders: (SqlPreparedStatement.() -> Unit)?,
        ): QueryResult<R> {
            queryCount++
            return delegate.executeQuery(identifier, sql, mapper, parameters, binders)
        }
    }

    private class BalanceTestEnv(
        val clock: MutableFakeClock,
        val currencyRepo: SqlDelightCurrencyRepository,
        val accountRepo: SqlDelightAccountRepository,
        val service: AccountBalanceService,
        val setOpening: SetOpeningBalanceUseCase,
        val setVisibility: SetAccountSelectorVisibilityUseCase,
        val setIncludeInTotals: SetAccountIncludeInTotalsUseCase,
        val moveToGroup: MoveAccountToGroupUseCase,
        val archive: ArchiveAccountUseCase,
    )

    private class MutableFakeClock(
        var nowMillis: EpochMillis,
    ) : HouseholdClock {
        override fun now(): EpochMillis = nowMillis

        override fun today(): HouseholdDate = HouseholdDate(2025, 1, 1)

        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
    }
}
