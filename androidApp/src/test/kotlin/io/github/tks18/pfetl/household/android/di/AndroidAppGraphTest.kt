package io.github.tks18.pfetl.household.android.di

import android.os.Looper
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import io.github.tks18.pfetl.household.android.BuildConfig
import io.github.tks18.pfetl.household.android.feature.transactions.income.IncomeEntryAction
import io.github.tks18.pfetl.household.android.feature.transactions.income.IncomeEntryViewModel
import io.github.tks18.pfetl.household.android.feature.transactions.transfer.TransferEntryAction
import io.github.tks18.pfetl.household.android.feature.transactions.transfer.TransferEntryViewModel
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroup
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountPosition
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateFact
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateId
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateSource
import io.github.tks18.pfetl.household.feature.currency.domain.MoneyConversion
import io.github.tks18.pfetl.household.feature.currency.domain.RateDirection
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.tags.domain.Tag
import io.github.tks18.pfetl.household.feature.tags.domain.TagLifecycle
import io.github.tks18.pfetl.household.feature.transactions.application.CreateIncomeCommand
import io.github.tks18.pfetl.household.feature.transactions.application.CreateTransferCommand
import io.github.tks18.pfetl.household.feature.transactions.application.CreatedTransaction
import io.github.tks18.pfetl.household.feature.transactions.application.CreatedTransfer
import io.github.tks18.pfetl.household.feature.transactions.application.EditOpeningBalanceCommand
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceCommand
import io.github.tks18.pfetl.household.feature.transactions.application.TransferAmountSpec
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedTransfer
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferExchangeDerivation
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.id.nextCanonicalUuid
import io.github.tks18.pfetl.household.foundation.logging.LogLevel
import io.github.tks18.pfetl.household.foundation.logging.LogTag
import io.github.tks18.pfetl.household.foundation.logging.NoOpAppLogger
import io.github.tks18.pfetl.household.foundation.logging.error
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
import io.github.tks18.pfetl.household.platform.contract.PlatformInfo
import io.github.tks18.pfetl.household.platform.contract.PlatformKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows

@RunWith(RobolectricTestRunner::class)
class AndroidAppGraphTest {
    @Test
    fun productionFactoryWiresAuthoritativeAndroidAdapters() {
        val graph =
            AndroidAppGraph.create(
                versionName = BuildConfig.VERSION_NAME,
                mainDispatcher = Dispatchers.Unconfined,
            )

        assertEquals(BuildConfig.VERSION_NAME, graph.bootstrapMetadata.versionName)
        assertEquals(PlatformKind.ANDROID, graph.platformInfo.kind)
        assertTrue(graph.platformInfo.isAuthoritativeWriter)
        assertTrue(graph.clock.now().value > 0L)
        assertEquals(36, graph.idGenerator.nextCanonicalUuid().length)
        assertEquals(Dispatchers.Unconfined, graph.dispatchers.main)
        assertEquals(Dispatchers.IO, graph.dispatchers.io)
        assertEquals(LogLevel.INFO, graph.logger.minLevel)

        val missingContextSession = graph.openCurrencySession()
        assertTrue(missingContextSession is AppResult.Failure)
        assertTrue((missingContextSession as AppResult.Failure).error is AppError.PlatformFailure)

        val missingFxSession = graph.openExchangeRateSession()
        assertTrue(missingFxSession is AppResult.Failure)
        assertTrue((missingFxSession as AppResult.Failure).error is AppError.PlatformFailure)

        val missingAccountGroupSession = graph.openAccountGroupSession()
        assertTrue(missingAccountGroupSession is AppResult.Failure)
        assertTrue((missingAccountGroupSession as AppResult.Failure).error is AppError.PlatformFailure)

        val missingAccountSession = graph.openAccountSession()
        assertTrue(missingAccountSession is AppResult.Failure)
        assertTrue((missingAccountSession as AppResult.Failure).error is AppError.PlatformFailure)

        val missingTransactionSession = graph.openTransactionSession()
        assertTrue(missingTransactionSession is AppResult.Failure)
        assertTrue((missingTransactionSession as AppResult.Failure).error is AppError.PlatformFailure)

        val missingCategorySession = graph.openCategorySession()
        assertTrue(missingCategorySession is AppResult.Failure)
        assertTrue((missingCategorySession as AppResult.Failure).error is AppError.PlatformFailure)

        val missingTagSession = graph.openTagSession()
        assertTrue(missingTagSession is AppResult.Failure)
        assertTrue((missingTagSession as AppResult.Failure).error is AppError.PlatformFailure)
    }

    @Test
    fun productionFactoryWiresAndroidDatabaseDriverFactoryWhenContextProvided() {
        val appContext = RuntimeEnvironment.getApplication()
        val graph =
            AndroidAppGraph.create(
                versionName = BuildConfig.VERSION_NAME,
                mainDispatcher = Dispatchers.Unconfined,
                applicationContext = appContext,
            )

        val factory = graph.databaseDriverFactory
        assertNotNull(factory)
        val nonNullFactory = requireNotNull(factory)
        assertTrue(nonNullFactory.databaseFilePath(DatabaseKind.HOUSEHOLD).endsWith("household.db"))
        assertTrue(nonNullFactory.databaseFilePath(DatabaseKind.EVIDENCE).endsWith("household_evidence.db"))

        val sessionResult = graph.openCurrencySession()
        assertTrue(sessionResult is AppResult.Success)
        val session = (sessionResult as AppResult.Success).value
        session.use {
            runBlocking {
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
                assertTrue(it.currencies.insert(inr) is AppResult.Success)
                assertEquals(inr, (it.currencies.getByCode(inr.code) as AppResult.Success).value)
            }
        }

        val fxSessionResult = graph.openExchangeRateSession()
        assertTrue(fxSessionResult is AppResult.Success)
        val fxSession = (fxSessionResult as AppResult.Success).value
        fxSession.use {
            runBlocking {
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
                val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
                assertTrue(it.currencies.insert(usd) is AppResult.Success)

                val fact =
                    ExchangeRateFact(
                        id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000001"),
                        baseCurrencyId = usd.id,
                        quoteCurrencyId = inrId,
                        effectiveDate = HouseholdDate(2025, 1, 1),
                        rate = (ExactRate.parse("86.58475") as AppResult.Success).value,
                        source = ExchangeRateSource.MANUAL,
                        createdAt = EpochMillis(1_000L),
                    )
                assertTrue(it.exchangeRates.insert(fact) is AppResult.Success)
                val converter = graph.createCurrencyConverter(it.currencies, it.exchangeRates)
                val conversion =
                    converter.convertWithLatestRate(
                        sourceMoney = MoneyAmount(100_00L, usd.code),
                        targetCurrencyId = inrId,
                        asOfDate = HouseholdDate(2025, 1, 5),
                        roundingMode = ExactRoundingMode.HALF_UP,
                    ) as AppResult.Success<MoneyConversion>
                assertEquals(865_848L, conversion.value.target.minorUnits)
                assertEquals(RateDirection.DIRECT, conversion.value.rateDirection)
            }
        }

        val groupSessionResult = graph.openAccountGroupSession()
        assertTrue(groupSessionResult is AppResult.Success)
        val groupSession = (groupSessionResult as AppResult.Success).value
        groupSession.use {
            runBlocking {
                val cash =
                    (it.createAccountGroup("Daily Cash", sortOrder = 0) as AppResult.Success<AccountGroup>).value
                val bank =
                    (it.createAccountGroup("Bank Accounts", sortOrder = 1) as AppResult.Success<AccountGroup>).value
                assertTrue(it.reorderAccountGroups(listOf(bank.id, cash.id)) is AppResult.Success)
                val renamed =
                    (it.renameAccountGroup(cash.id, "Pocket Cash") as AppResult.Success<AccountGroup>).value
                assertEquals(cash.id, renamed.id)
                val archived =
                    (it.archiveAccountGroup(bank.id) as AppResult.Success<AccountGroup>).value
                assertEquals(AccountGroupLifecycle.ARCHIVED, archived.lifecycle)
                val active =
                    (it.accountGroups.listActive() as AppResult.Success<List<AccountGroup>>).value
                assertEquals(listOf(renamed.id), active.map { item -> item.id })
            }
        }

        val accountSessionResult = graph.openAccountSession()
        assertTrue(accountSessionResult is AppResult.Success)
        val accountSession = (accountSessionResult as AppResult.Success).value
        accountSession.use {
            runBlocking {
                val activeGroups =
                    (it.accountGroups.listActive() as AppResult.Success<List<AccountGroup>>).value
                val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
                val targetGroupId = activeGroups.first().id
                val account =
                    (
                        it.createAccount(
                            name = "Primary Cash",
                            groupId = targetGroupId,
                            currencyId = inrId,
                            classification = AccountClassification.ASSET,
                            behavior = AccountBehavior.STANDARD,
                            sortOrder = 0,
                        ) as AppResult.Success<Account>
                    ).value
                val renamedAccount =
                    (it.renameAccount(account.id, "Household Cash") as AppResult.Success<Account>).value
                assertEquals(account.id, renamedAccount.id)
                assertEquals(inrId, renamedAccount.currencyId)
                assertEquals(
                    listOf(renamedAccount),
                    (it.accounts.listByGroup(targetGroupId) as AppResult.Success<List<Account>>).value,
                )

                val hiddenAccount =
                    (it.setAccountSelectorVisibility(account.id, false) as AppResult.Success<Account>).value
                assertFalse(hiddenAccount.visibleInSelectors)
                assertTrue(hiddenAccount.isActive)
                assertEquals(
                    emptyList<Account>(),
                    (it.accounts.listSelectable() as AppResult.Success<List<Account>>).value,
                )

                val excludedAccount =
                    (it.setAccountIncludeInTotals(account.id, false) as AppResult.Success<Account>).value
                assertFalse(excludedAccount.includeInTotals)
                assertEquals(
                    emptyList<Account>(),
                    (it.accounts.listIncludedInTotals() as AppResult.Success<List<Account>>).value,
                )

                val archivedAccount =
                    (it.archiveAccount(account.id) as AppResult.Success<Account>).value
                assertEquals(AccountLifecycle.ARCHIVED, archivedAccount.lifecycle)
                assertEquals(
                    archivedAccount,
                    (it.accounts.get(account.id) as AppResult.Success<Account?>).value,
                )

                val restoredAccount =
                    (it.restoreAccount(account.id) as AppResult.Success<Account>).value
                assertEquals(AccountLifecycle.ACTIVE, restoredAccount.lifecycle)
                assertFalse(restoredAccount.visibleInSelectors)
                assertFalse(restoredAccount.includeInTotals)
            }
        }

        val txSessionResult = graph.openTransactionSession()
        assertTrue(txSessionResult is AppResult.Success)
        val txSession = (txSessionResult as AppResult.Success).value
        txSession.use {
            runBlocking {
                val activeAccount =
                    (it.accounts.listActive() as AppResult.Success<List<Account>>).value.first()
                val opening =
                    (
                        it.setOpeningBalance(
                            SetOpeningBalanceCommand(
                                accountId = activeAccount.id,
                                financialDate = HouseholdDate(2025, 1, 1),
                                rawBookBalance = MoneyAmount(10_000L, CurrencyCode.fromTrusted("INR")),
                            ),
                        ) as AppResult.Success<TransactionRecord>
                    ).value
                assertEquals(10_000L, opening.accountDeltaMinor)

                val edited =
                    (
                        it.editOpeningBalance(
                            EditOpeningBalanceCommand(
                                accountId = activeAccount.id,
                                transactionId = opening.id,
                                financialDate = HouseholdDate(2025, 1, 2),
                                rawBookBalance = MoneyAmount(12_500L, CurrencyCode.fromTrusted("INR")),
                            ),
                        ) as AppResult.Success<TransactionRecord>
                    ).value
                assertEquals(opening.id, edited.id)
                assertEquals(12_500L, edited.accountDeltaMinor)

                val position =
                    (it.accountBalances.getPosition(activeAccount.id) as AppResult.Success<AccountPosition>).value
                assertEquals(12_500L, position.rawBalance.minorUnits)
                assertEquals(12_500L, position.classificationAmount.minorUnits)
                assertEquals(12_500L, position.netWorthContribution.minorUnits)

                val balanceService = graph.createAccountBalanceService(it.accounts, it.currencies, it.transactions)
                val allPositions =
                    (balanceService.getAllPositions() as AppResult.Success<List<AccountPosition>>).value
                assertEquals(listOf(position), allPositions)
            }
        }

        val categorySessionResult = graph.openCategorySession()
        assertTrue(categorySessionResult is AppResult.Success)
        val categorySession = (categorySessionResult as AppResult.Success).value
        categorySession.use {
            runBlocking {
                val salary =
                    (it.createIncomeCategory(name = "Salary", sortOrder = 0) as AppResult.Success<Category>).value
                val bonus =
                    (
                        it.createIncomeCategory(
                            name = "Bonus",
                            parentId = salary.id,
                            sortOrder = 0,
                        ) as AppResult.Success<Category>
                    ).value
                val renamed =
                    (it.renameCategory(bonus.id, "Annual Bonus") as AppResult.Success<Category>).value
                assertEquals(bonus.id, renamed.id)
                val hidden =
                    (it.setCategoryVisibility(renamed.id, false) as AppResult.Success<Category>).value
                assertFalse(hidden.visibleInSelectors)
                val archived =
                    (it.archiveCategory(hidden.id) as AppResult.Success<Category>).value
                assertEquals(CategoryLifecycle.ARCHIVED, archived.lifecycle)
                assertEquals(
                    archived,
                    (it.categories.get(bonus.id) as AppResult.Success<Category?>).value,
                )
                assertEquals(
                    listOf(salary),
                    (it.categories.listRoots(CategoryKind.INCOME) as AppResult.Success<List<Category>>).value,
                )

                val food =
                    (
                        it.createCategory(
                            kind = CategoryKind.EXPENSE,
                            name = "Food",
                            sortOrder = 0,
                        ) as AppResult.Success<Category>
                    ).value
                val dining =
                    (
                        it.createCategory(
                            kind = CategoryKind.EXPENSE,
                            name = "Dining",
                            parentId = food.id,
                            sortOrder = 0,
                        ) as AppResult.Success<Category>
                    ).value
                assertTrue(it.moveCategory(dining.id, salary.id) is AppResult.Failure)
                val archivedDining =
                    (it.archiveCategory(dining.id) as AppResult.Success<Category>).value
                assertEquals(
                    archivedDining,
                    (it.categories.get(dining.id) as AppResult.Success<Category?>).value,
                )
                assertEquals(
                    listOf(food),
                    (it.categories.listRoots(CategoryKind.EXPENSE) as AppResult.Success<List<Category>>).value,
                )
                assertEquals(
                    listOf(salary),
                    (it.categories.listRoots(CategoryKind.INCOME) as AppResult.Success<List<Category>>).value,
                )
            }
        }

        val tagSessionResult = graph.openTagSession()
        assertTrue(tagSessionResult is AppResult.Success)
        val tagSession = (tagSessionResult as AppResult.Success).value
        tagSession.use {
            runBlocking {
                val groceries =
                    (it.createTag(name = "Groceries", sortOrder = 0) as AppResult.Success<Tag>).value
                val trip =
                    (it.createTag(name = "Trip 2025", sortOrder = 1) as AppResult.Success<Tag>).value
                assertTrue(it.reorderTags(listOf(trip.id, groceries.id)) is AppResult.Success)

                val renamedTrip =
                    (it.renameTag(trip.id, "Summer Trip") as AppResult.Success<Tag>).value
                assertEquals(trip.id, renamedTrip.id)
                assertEquals("Summer Trip", renamedTrip.name)

                val hiddenGroceries =
                    (it.setTagVisibility(groceries.id, false) as AppResult.Success<Tag>).value
                assertFalse(hiddenGroceries.visibleInSelectors)
                assertEquals(
                    listOf(renamedTrip),
                    (it.tags.listSelectable() as AppResult.Success<List<Tag>>).value,
                )

                val archivedTrip =
                    (it.archiveTag(trip.id) as AppResult.Success<Tag>).value
                assertEquals(TagLifecycle.ARCHIVED, archivedTrip.lifecycle)
                assertEquals(
                    archivedTrip,
                    (it.tags.get(trip.id) as AppResult.Success<Tag?>).value,
                )
                assertEquals(
                    listOf(hiddenGroceries),
                    (it.tags.listActive() as AppResult.Success<List<Tag>>).value,
                )
            }
        }

        val incomeAccountSession = (graph.openAccountSession() as AppResult.Success).value
        val (incomeAccount, usdAccount) =
            incomeAccountSession.use {
                runBlocking {
                    val activeGroupId =
                        (it.accountGroups.listActive() as AppResult.Success<List<AccountGroup>>).value.first().id
                    val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
                    val usdId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002")
                    val salaryBank =
                        (
                            it.createAccount(
                                name = "Salary Bank",
                                groupId = activeGroupId,
                                currencyId = inrId,
                                classification = AccountClassification.ASSET,
                                behavior = AccountBehavior.STANDARD,
                                sortOrder = 1,
                            ) as AppResult.Success<Account>
                        ).value
                    val travelUsd =
                        (
                            it.createAccount(
                                name = "Travel USD",
                                groupId = activeGroupId,
                                currencyId = usdId,
                                classification = AccountClassification.ASSET,
                                behavior = AccountBehavior.STANDARD,
                                sortOrder = 2,
                            ) as AppResult.Success<Account>
                        ).value
                    salaryBank to travelUsd
                }
            }

        val incomeTxSession = (graph.openTransactionSession() as AppResult.Success).value
        incomeTxSession.use {
            runBlocking {
                val salaryCategory =
                    (
                        it.categories.listSelectableRoots(CategoryKind.INCOME) as AppResult.Success<List<Category>>
                    ).value.first()
                val created =
                    (
                        it.createIncome(
                            CreateIncomeCommand(
                                accountId = incomeAccount.id,
                                categoryId = salaryCategory.id,
                                amount = MoneyAmount(1_000L, CurrencyCode.fromTrusted("INR")),
                                financialDate = HouseholdDate(2025, 1, 5),
                            ),
                        ) as AppResult.Success<CreatedTransaction>
                    ).value
                val saved =
                    (it.transactions.get(created.transactionId) as AppResult.Success<TransactionRecord?>).value
                assertNotNull(saved)
                assertEquals(TransactionKind.INCOME, saved?.kind)
                assertEquals(TransactionStatus.POSTED, saved?.status)
                assertEquals(1_000L, saved?.accountDeltaMinor)

                val position =
                    (it.accountBalances.getPosition(incomeAccount.id) as AppResult.Success<AccountPosition>).value
                assertEquals(1_000L, position.rawBalance.minorUnits)

                val allAccounts =
                    (it.accounts.listActive() as AppResult.Success<List<Account>>).value
                val sourceAccount =
                    allAccounts.first { candidate ->
                        candidate.id != incomeAccount.id && candidate.id != usdAccount.id
                    }
                val transferService =
                    graph.createTransferService(
                        transfers = it.transfers,
                        accounts = it.accounts,
                        currencies = it.currencies,
                        categories = it.categories,
                    )
                val createdTransfer =
                    (
                        transferService.createTransfer(
                            CreateTransferCommand(
                                sourceAccountId = sourceAccount.id,
                                destinationAccountId = incomeAccount.id,
                                amountSpec =
                                    TransferAmountSpec.SameCurrency(
                                        MoneyAmount(400L, CurrencyCode.fromTrusted("INR")),
                                    ),
                                financialDate = HouseholdDate(2025, 1, 6),
                            ),
                        ) as AppResult.Success<CreatedTransfer>
                    ).value
                val persistedTransfer =
                    (
                        it.transfers.getPair(createdTransfer.transferPairId)
                            as AppResult.Success<PersistedTransfer?>
                    ).value
                assertEquals(
                    PersistedTransfer(createdTransfer.pair, createdTransfer.outLeg, createdTransfer.inLeg),
                    persistedTransfer,
                )
                val sourceAfter =
                    (it.accountBalances.getPosition(sourceAccount.id) as AppResult.Success<AccountPosition>).value
                val destinationAfter =
                    (it.accountBalances.getPosition(incomeAccount.id) as AppResult.Success<AccountPosition>).value
                assertEquals(12_100L, sourceAfter.rawBalance.minorUnits)
                assertEquals(1_400L, destinationAfter.rawBalance.minorUnits)

                val sessionTransfer =
                    (
                        it.transferService.createTransfer(
                            CreateTransferCommand(
                                sourceAccountId = incomeAccount.id,
                                destinationAccountId = sourceAccount.id,
                                amountSpec =
                                    TransferAmountSpec.SameCurrency(
                                        MoneyAmount(100L, CurrencyCode.fromTrusted("INR")),
                                    ),
                                financialDate = HouseholdDate(2025, 1, 7),
                            ),
                        ) as AppResult.Success<CreatedTransfer>
                    ).value
                assertNotNull(
                    (
                        it.transfers.getPair(sessionTransfer.transferPairId)
                            as AppResult.Success<PersistedTransfer?>
                    ).value,
                )

                val fxRate = (ExactRate.parse("0.012") as AppResult.Success<ExactRate>).value
                val crossCurrencyTransfer =
                    (
                        it.transferService.createTransfer(
                            CreateTransferCommand(
                                sourceAccountId = sourceAccount.id,
                                destinationAccountId = usdAccount.id,
                                amountSpec =
                                    TransferAmountSpec.CrossCurrencyByRate(
                                        sourceAmount = MoneyAmount(10_000L, CurrencyCode.fromTrusted("INR")),
                                        destinationCurrency = CurrencyCode.fromTrusted("USD"),
                                        rate = fxRate,
                                    ),
                                financialDate = HouseholdDate(2025, 1, 8),
                            ),
                        ) as AppResult.Success<CreatedTransfer>
                    ).value
                val persistedCross =
                    (
                        it.transfers.getPair(crossCurrencyTransfer.transferPairId)
                            as AppResult.Success<PersistedTransfer?>
                    ).value
                assertEquals(
                    PersistedTransfer(
                        crossCurrencyTransfer.pair,
                        crossCurrencyTransfer.outLeg,
                        crossCurrencyTransfer.inLeg,
                    ),
                    persistedCross,
                )
                assertEquals(
                    TransferExchangeDerivation.SOURCE_AMOUNT_AND_RATE,
                    persistedCross?.exchangeFact?.derivation,
                )
                assertEquals(120L, persistedCross?.inLeg?.enteredMinorUnits)
                val usdAfter =
                    (it.accountBalances.getPosition(usdAccount.id) as AppResult.Success<AccountPosition>).value
                assertEquals(120L, usdAfter.rawBalance.minorUnits)
                val inrAfter =
                    (it.accountBalances.getPosition(sourceAccount.id) as AppResult.Success<AccountPosition>).value
                assertEquals(2_200L, inrAfter.rawBalance.minorUnits)
            }
        }
    }

    @Test
    fun createIncomeEntryViewModelFactoryHandlesMissingContextAndWiresRealDatabase() {
        val noContextGraph =
            AndroidAppGraph.create(
                versionName = BuildConfig.VERSION_NAME,
                mainDispatcher = Dispatchers.Unconfined,
            )
        val missingStore = ViewModelStore()
        try {
            val missingVm =
                ViewModelProvider(missingStore, noContextGraph.createIncomeEntryViewModelFactory())[
                    IncomeEntryViewModel::class.java,
                ]
            assertFalse(missingVm.uiState.value.isLoading)
            assertNotNull(missingVm.uiState.value.loadError)
        } finally {
            missingStore.clear()
        }

        val appContext = RuntimeEnvironment.getApplication()
        appContext.deleteDatabase(DatabaseKind.HOUSEHOLD.fileName)
        val graph =
            AndroidAppGraph.create(
                versionName = BuildConfig.VERSION_NAME,
                mainDispatcher = Dispatchers.Unconfined,
                applicationContext = appContext,
            )
        val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
        val accountId: io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
        val categoryId: io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
        runBlocking {
            (graph.openCurrencySession() as AppResult.Success).value.use { session ->
                assertTrue(
                    session.currencies.insert(
                        Currency(
                            id = inrId,
                            code = CurrencyCode.fromTrusted("INR"),
                            name = "Indian Rupee",
                            symbol = "₹",
                            decimalScale = 2,
                            symbolPosition = SymbolPosition.BEFORE,
                            lifecycle = CurrencyLifecycle.ACTIVE,
                            sortOrder = 0,
                        ),
                    ) is AppResult.Success,
                )
            }
            val group =
                (graph.openAccountGroupSession() as AppResult.Success).value.use { session ->
                    (session.createAccountGroup("Cash", sortOrder = 0) as AppResult.Success<AccountGroup>).value
                }
            accountId =
                (graph.openAccountSession() as AppResult.Success).value.use { session ->
                    (
                        session.createAccount(
                            name = "Cash Wallet",
                            groupId = group.id,
                            currencyId = inrId,
                            classification = AccountClassification.ASSET,
                            behavior = AccountBehavior.STANDARD,
                            sortOrder = 0,
                        ) as AppResult.Success<Account>
                    ).value.id
                }
            categoryId =
                (graph.openCategorySession() as AppResult.Success).value.use { session ->
                    (session.createIncomeCategory("Salary", sortOrder = 0) as AppResult.Success<Category>).value.id
                }
        }

        val store = ViewModelStore()
        try {
            val viewModel =
                ViewModelProvider(store, graph.createIncomeEntryViewModelFactory())[
                    IncomeEntryViewModel::class.java,
                ]
            val deadline = System.currentTimeMillis() + 5_000L
            while (viewModel.uiState.value.isLoading && System.currentTimeMillis() < deadline) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(10L)
            }
            assertFalse(viewModel.uiState.value.isLoading)
            assertEquals(
                listOf(accountId),
                viewModel.uiState.value.availableAccounts
                    .map { it.id },
            )
            assertEquals(
                listOf(categoryId),
                viewModel.uiState.value.availableCategories
                    .map { it.id },
            )

            viewModel.onAction(IncomeEntryAction.AmountChanged("500.00"))
            viewModel.onAction(IncomeEntryAction.SelectAccount(accountId))
            viewModel.onAction(IncomeEntryAction.SelectCategory(categoryId))
            viewModel.onAction(IncomeEntryAction.Save)

            val saveDeadline = System.currentTimeMillis() + 5_000L
            while (viewModel.uiState.value.savedTransactionCount == 0 && System.currentTimeMillis() < saveDeadline) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(10L)
            }
            assertEquals(1, viewModel.uiState.value.savedTransactionCount)
        } finally {
            store.clear()
        }
    }

    @Test
    fun createTransferEntryViewModelFactoryHandlesMissingContextAndWiresRealDatabase() {
        val noContextGraph =
            AndroidAppGraph.create(
                versionName = BuildConfig.VERSION_NAME,
                mainDispatcher = Dispatchers.Unconfined,
            )
        val missingStore = ViewModelStore()
        try {
            val missingVm =
                ViewModelProvider(missingStore, noContextGraph.createTransferEntryViewModelFactory())[
                    TransferEntryViewModel::class.java,
                ]
            val missingDeadline = System.currentTimeMillis() + 5_000L
            while (missingVm.uiState.value.isLoading && System.currentTimeMillis() < missingDeadline) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(10L)
            }
            assertFalse(missingVm.uiState.value.isLoading)
            assertNotNull(missingVm.uiState.value.loadError)
        } finally {
            missingStore.clear()
        }

        val appContext = RuntimeEnvironment.getApplication()
        appContext.deleteDatabase(DatabaseKind.HOUSEHOLD.fileName)
        val graph =
            AndroidAppGraph.create(
                versionName = BuildConfig.VERSION_NAME,
                mainDispatcher = Dispatchers.Unconfined,
                applicationContext = appContext,
            )
        val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
        val usdId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002")
        val usdAccountId: io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
        val inrAccountId: io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
        runBlocking {
            (graph.openCurrencySession() as AppResult.Success).value.use { session ->
                assertTrue(
                    session.currencies.insert(
                        Currency(
                            id = inrId,
                            code = CurrencyCode.fromTrusted("INR"),
                            name = "Indian Rupee",
                            symbol = "₹",
                            decimalScale = 2,
                            symbolPosition = SymbolPosition.BEFORE,
                            lifecycle = CurrencyLifecycle.ACTIVE,
                            sortOrder = 0,
                        ),
                    ) is AppResult.Success,
                )
                assertTrue(
                    session.currencies.insert(
                        Currency(
                            id = usdId,
                            code = CurrencyCode.fromTrusted("USD"),
                            name = "US Dollar",
                            symbol = "$",
                            decimalScale = 2,
                            symbolPosition = SymbolPosition.BEFORE,
                            lifecycle = CurrencyLifecycle.ACTIVE,
                            sortOrder = 1,
                        ),
                    ) is AppResult.Success,
                )
            }
            (graph.openExchangeRateSession() as AppResult.Success).value.use { fxSession ->
                assertTrue(
                    fxSession.exchangeRates.insert(
                        ExchangeRateFact(
                            id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000001"),
                            baseCurrencyId = usdId,
                            quoteCurrencyId = inrId,
                            effectiveDate = HouseholdDate(2025, 1, 1),
                            rate = ExactRate(unscaled = 85L, scale = 0),
                            source = ExchangeRateSource.MANUAL,
                            createdAt = graph.clock.now(),
                        ),
                    ) is AppResult.Success,
                )
            }
            val group =
                (graph.openAccountGroupSession() as AppResult.Success).value.use { session ->
                    (session.createAccountGroup("Cash", sortOrder = 0) as AppResult.Success<AccountGroup>).value
                }
            (graph.openAccountSession() as AppResult.Success).value.use { session ->
                usdAccountId =
                    (
                        session.createAccount(
                            name = "Travel USD",
                            groupId = group.id,
                            currencyId = usdId,
                            classification = AccountClassification.ASSET,
                            behavior = AccountBehavior.STANDARD,
                            sortOrder = 0,
                        ) as AppResult.Success<Account>
                    ).value.id
                inrAccountId =
                    (
                        session.createAccount(
                            name = "Main INR",
                            groupId = group.id,
                            currencyId = inrId,
                            classification = AccountClassification.ASSET,
                            behavior = AccountBehavior.STANDARD,
                            sortOrder = 1,
                        ) as AppResult.Success<Account>
                    ).value.id
            }
        }

        val store = ViewModelStore()
        try {
            val viewModel =
                ViewModelProvider(store, graph.createTransferEntryViewModelFactory())[
                    TransferEntryViewModel::class.java,
                ]
            val deadline = System.currentTimeMillis() + 5_000L
            while (viewModel.uiState.value.isLoading && System.currentTimeMillis() < deadline) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(10L)
            }
            assertFalse(viewModel.uiState.value.isLoading)
            assertEquals(
                2,
                viewModel.uiState.value.options
                    ?.accounts
                    ?.size,
            )

            viewModel.onAction(TransferEntryAction.SourceAccountSelected(usdAccountId))
            viewModel.onAction(TransferEntryAction.DestinationAccountSelected(inrAccountId))
            val rateDeadline = System.currentTimeMillis() + 5_000L
            while (viewModel.uiState.value.isRateLookupLoading && System.currentTimeMillis() < rateDeadline) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(10L)
            }
            assertEquals(
                85L,
                viewModel.uiState.value.savedRateHint
                    ?.rate
                    ?.unscaled,
            )

            viewModel.onAction(TransferEntryAction.SourceAmountChanged("10.00"))
            viewModel.onAction(TransferEntryAction.ApplySavedRate)
            viewModel.onAction(TransferEntryAction.SaveAndContinue)
            val saveDeadline = System.currentTimeMillis() + 5_000L
            while (viewModel.uiState.value.isSaving && System.currentTimeMillis() < saveDeadline) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(10L)
            }
            assertEquals(1, viewModel.uiState.value.formRevision)
        } finally {
            store.clear()
        }

        // Now load the persisted transfer in Edit mode through AndroidAppGraph and verify atomic update
        val savedPairId: TransferPairId
        val initialOutId: String
        val initialInId: String
        (graph.openTransactionSession() as AppResult.Success).value.use { session ->
            runBlocking {
                // Locate the persisted transfer pair id from SQLite via TransactionWriteSession
                session.accountBalances.getRawBalance(usdAccountId).let { bal ->
                    assertTrue(bal is AppResult.Success)
                }
            }
            savedPairId =
                appContext
                    .openOrCreateDatabase(DatabaseKind.HOUSEHOLD.fileName, android.content.Context.MODE_PRIVATE, null)
                    .use { db ->
                        db
                            .rawQuery(
                                "SELECT transfer_pair_id, transfer_out_transaction_id, transfer_in_transaction_id " +
                                    "FROM transfer_pair LIMIT 1",
                                null,
                            ).use { cursor ->
                                assertTrue(cursor.moveToFirst())
                                initialOutId = cursor.getString(1)
                                initialInId = cursor.getString(2)
                                TransferPairId.fromTrusted(cursor.getString(0))
                            }
                    }
        }

        val editStore = ViewModelStore()
        try {
            val editVm =
                ViewModelProvider(
                    editStore,
                    graph.createTransferEntryViewModelFactory(editingPairId = savedPairId),
                )[TransferEntryViewModel::class.java]
            val editDeadline = System.currentTimeMillis() + 5_000L
            while (editVm.uiState.value.isLoading && System.currentTimeMillis() < editDeadline) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(10L)
            }
            assertTrue(editVm.uiState.value.isEditMode)
            assertEquals("10.00", editVm.uiState.value.amountText)
            assertEquals("85", editVm.uiState.value.exchangeRateText)

            editVm.onAction(TransferEntryAction.SourceAmountChanged("15.00"))
            editVm.onAction(TransferEntryAction.Save)
            val saveEditDeadline = System.currentTimeMillis() + 5_000L
            while (editVm.uiState.value.isSaving && System.currentTimeMillis() < saveEditDeadline) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(10L)
            }
            assertFalse(editVm.uiState.value.isSaving)
            assertEquals(null, editVm.uiState.value.submissionError)
        } finally {
            editStore.clear()
        }

        (graph.openTransactionSession() as AppResult.Success).value.use { session ->
            runBlocking {
                val persisted = requireNotNull((session.transfers.getPair(savedPairId) as AppResult.Success).value)
                assertEquals(initialOutId, persisted.outLeg.id.value)
                assertEquals(initialInId, persisted.inLeg.id.value)
                assertEquals(1_500L, persisted.outLeg.enteredMinorUnits)
                assertEquals(127_500L, persisted.inLeg.enteredMinorUnits)
            }
        }

        // Delete the edited transfer through AndroidAppGraph and verify atomic void & balance reversal
        val deleteStore = ViewModelStore()
        try {
            val deleteVm =
                ViewModelProvider(
                    deleteStore,
                    graph.createTransferEntryViewModelFactory(editingPairId = savedPairId),
                )[TransferEntryViewModel::class.java]
            val loadDeadline = System.currentTimeMillis() + 5_000L
            while (deleteVm.uiState.value.isLoading && System.currentTimeMillis() < loadDeadline) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(10L)
            }
            assertTrue(deleteVm.uiState.value.canDelete)
            assertEquals("Travel USD", deleteVm.uiState.value.deleteDialogSourceName)
            assertEquals("Main INR", deleteVm.uiState.value.deleteDialogDestinationName)

            deleteVm.onAction(TransferEntryAction.DeleteRequested)
            assertTrue(deleteVm.uiState.value.showDeleteConfirmation)
            deleteVm.onAction(TransferEntryAction.DeleteConfirmed)
            val deleteDeadline = System.currentTimeMillis() + 5_000L
            while (deleteVm.uiState.value.isDeleting && System.currentTimeMillis() < deleteDeadline) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(10L)
            }
            assertFalse(deleteVm.uiState.value.isDeleting)
            assertEquals(null, deleteVm.uiState.value.submissionError)
        } finally {
            deleteStore.clear()
        }

        (graph.openTransactionSession() as AppResult.Success).value.use { session ->
            runBlocking {
                val persisted = requireNotNull((session.transfers.getPair(savedPairId) as AppResult.Success).value)
                assertTrue(persisted.isVoided)
                assertEquals(TransactionStatus.VOIDED, persisted.outLeg.status)
                assertEquals(TransactionStatus.VOIDED, persisted.inLeg.status)
                assertNotNull(persisted.exchangeFact)

                val usdPosition =
                    (session.accountBalances.getPosition(usdAccountId) as AppResult.Success<AccountPosition>).value
                val inrPosition =
                    (session.accountBalances.getPosition(inrAccountId) as AppResult.Success<AccountPosition>).value
                assertEquals(0L, usdPosition.rawBalance.minorUnits)
                assertEquals(0L, inrPosition.rawBalance.minorUnits)
            }
        }
    }

    @Test
    fun manualConstructorGraphWiresFakeSeamsWithoutGlobalSingleton() {
        val graph =
            AndroidAppGraph(
                versionName = BuildConfig.VERSION_NAME,
                platformInfo =
                    PlatformInfo(
                        kind = PlatformKind.ANDROID,
                        runtimeLabel = "Android Unit Test",
                        isAuthoritativeWriter = true,
                    ),
                clock =
                    object : HouseholdClock {
                        override fun now(): EpochMillis = EpochMillis(1_735_689_600_000L)

                        override fun today(): HouseholdDate = HouseholdDate(2025, 1, 1)

                        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
                    },
                idGenerator = IdGenerator { "00000000-0000-0000-0000-000000000099" },
                dispatchers =
                    StandardAppDispatchers(
                        main = Dispatchers.Unconfined,
                        default = Dispatchers.Unconfined,
                        io = Dispatchers.Unconfined,
                    ),
                logger = NoOpAppLogger,
            )

        assertEquals(BuildConfig.VERSION_NAME, graph.bootstrapMetadata.versionName)
        assertTrue(graph.bootstrapMetadata.platform.isAuthoritativeWriter)
        assertEquals("00000000-0000-0000-0000-000000000099", graph.idGenerator.nextCanonicalUuid())
        assertEquals("2025-01-01", graph.clock.today().toIsoString())
        assertEquals(Dispatchers.Unconfined, graph.dispatchers.main)
        assertEquals(LogLevel.ERROR, graph.logger.minLevel)
        graph.logger.error(LogTag.fromTrusted("AndroidGraphTest"), "Smoke check")
    }

    @Test
    fun androidGraphRejectsReadOnlyOrDesktopPlatformContract() {
        val fakeClock =
            object : HouseholdClock {
                override fun now(): EpochMillis = EpochMillis(1_735_689_600_000L)

                override fun today(): HouseholdDate = HouseholdDate(2025, 1, 1)

                override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
            }
        val fakeDispatchers =
            StandardAppDispatchers(
                main = Dispatchers.Unconfined,
                default = Dispatchers.Unconfined,
                io = Dispatchers.Unconfined,
            )

        assertThrows(IllegalArgumentException::class.java) {
            AndroidAppGraph(
                versionName = "0.1.0-dev",
                platformInfo =
                    PlatformInfo(
                        kind = PlatformKind.ANDROID,
                        runtimeLabel = "Invalid Read-Only Android",
                        isAuthoritativeWriter = false,
                    ),
                clock = fakeClock,
                idGenerator = IdGenerator { "00000000-0000-0000-0000-000000000001" },
                dispatchers = fakeDispatchers,
                logger = NoOpAppLogger,
            )
        }

        assertThrows(IllegalArgumentException::class.java) {
            AndroidAppGraph(
                versionName = "0.1.0-dev",
                platformInfo =
                    PlatformInfo(
                        kind = PlatformKind.DESKTOP_JVM,
                        runtimeLabel = "Desktop",
                        isAuthoritativeWriter = true,
                    ),
                clock = fakeClock,
                idGenerator = IdGenerator { "00000000-0000-0000-0000-000000000001" },
                dispatchers = fakeDispatchers,
                logger = NoOpAppLogger,
            )
        }
    }
}
