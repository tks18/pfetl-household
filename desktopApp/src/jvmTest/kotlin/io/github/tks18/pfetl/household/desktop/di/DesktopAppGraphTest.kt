package io.github.tks18.pfetl.household.desktop.di

import io.github.tks18.pfetl.household.desktop.DesktopBuildConfig
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountPosition
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryReadRepository
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryLifecycle
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.application.port.ExchangeRateReadRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateFact
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateId
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateSource
import io.github.tks18.pfetl.household.feature.currency.domain.MoneyConversion
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.tags.application.port.TagReadRepository
import io.github.tks18.pfetl.household.feature.tags.domain.Tag
import io.github.tks18.pfetl.household.feature.tags.domain.TagId
import io.github.tks18.pfetl.household.feature.tags.domain.TagLifecycle
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionReadRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedCategorizedTransaction
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeFact
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.id.nextCanonicalUuid
import io.github.tks18.pfetl.household.foundation.logging.LogLevel
import io.github.tks18.pfetl.household.foundation.logging.LogTag
import io.github.tks18.pfetl.household.foundation.logging.NoOpAppLogger
import io.github.tks18.pfetl.household.foundation.logging.info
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
import io.github.tks18.pfetl.household.platform.contract.PlatformInfo
import io.github.tks18.pfetl.household.platform.contract.PlatformKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class DesktopAppGraphTest {
    @Test
    fun productionFactoryWiresReadOnlyDesktopCompositionRoot() {
        val graph = DesktopAppGraph.create(versionName = DesktopBuildConfig.VERSION_NAME)

        assertEquals(DesktopBuildConfig.VERSION_NAME, graph.bootstrapMetadata.versionName)
        assertEquals(PlatformKind.DESKTOP_JVM, graph.platformInfo.kind)
        assertFalse(graph.platformInfo.isAuthoritativeWriter)
        assertTrue(graph.clock.now().value > 0L)
        assertEquals(36, graph.idGenerator.nextCanonicalUuid().length)
        assertEquals(Dispatchers.IO, graph.dispatchers.io)
        assertEquals(LogLevel.INFO, graph.logger.minLevel)
        assertTrue(
            graph.readOnlyDatabaseFactory::class.java.simpleName.contains("ReadOnly"),
            "Expected read-only database driver factory in DesktopAppGraph.",
        )
        val missingFileSession = graph.openCurrencyReadSession("nonexistent-dir/household.db")
        assertIs<AppError.StorageFailure>(assertIs<AppResult.Failure>(missingFileSession).error)
        val missingFxSession = graph.openExchangeRateReadSession("nonexistent-dir/household.db")
        assertIs<AppError.StorageFailure>(assertIs<AppResult.Failure>(missingFxSession).error)
        val missingGroupSession = graph.openAccountGroupReadSession("nonexistent-dir/household.db")
        assertIs<AppError.StorageFailure>(assertIs<AppResult.Failure>(missingGroupSession).error)
        val missingAccountSession = graph.openAccountReadSession("nonexistent-dir/household.db")
        assertIs<AppError.StorageFailure>(assertIs<AppResult.Failure>(missingAccountSession).error)
        val missingTxSession = graph.openTransactionReadSession("nonexistent-dir/household.db")
        assertIs<AppError.StorageFailure>(assertIs<AppResult.Failure>(missingTxSession).error)
        val missingCategorySession = graph.openCategoryReadSession("nonexistent-dir/household.db")
        assertIs<AppError.StorageFailure>(assertIs<AppResult.Failure>(missingCategorySession).error)
        val missingTagSession = graph.openTagReadSession("nonexistent-dir/household.db")
        assertIs<AppError.StorageFailure>(assertIs<AppResult.Failure>(missingTagSession).error)
        graph.logger.info(LogTag.fromTrusted("DesktopGraphTest"), "Smoke check")
    }

    @Test
    fun desktopGraphRejectsAuthoritativeWriterOrAndroidPlatform() {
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

        assertFailsWith<IllegalArgumentException> {
            DesktopAppGraph(
                versionName = "0.1.0-dev",
                platformInfo =
                    PlatformInfo(
                        kind = PlatformKind.DESKTOP_JVM,
                        runtimeLabel = "Invalid Writer Desktop",
                        isAuthoritativeWriter = true,
                    ),
                clock = fakeClock,
                idGenerator = IdGenerator { "00000000-0000-0000-0000-000000000001" },
                dispatchers = fakeDispatchers,
                logger = NoOpAppLogger,
            )
        }

        assertFailsWith<IllegalArgumentException> {
            DesktopAppGraph(
                versionName = "0.1.0-dev",
                platformInfo =
                    PlatformInfo(
                        kind = PlatformKind.ANDROID,
                        runtimeLabel = "Android",
                        isAuthoritativeWriter = false,
                    ),
                clock = fakeClock,
                idGenerator = IdGenerator { "00000000-0000-0000-0000-000000000001" },
                dispatchers = fakeDispatchers,
                logger = NoOpAppLogger,
            )
        }
    }

    @Test
    fun desktopAppGraphExposesNoMutationMembers() {
        val memberNames = DesktopAppGraph::class.java.declaredMethods.map { it.name.lowercase() }
        val forbiddenTokens = listOf("write", "mutation", "mutate", "delete", "insert", "update")
        val offendingMembers =
            memberNames.filter { name ->
                forbiddenTokens.any { token -> name.contains(token) }
            }

        assertEquals(emptyList<String>(), offendingMembers)
    }

    @Test
    fun desktopConverterUsesReadOnlyPortsWithoutWriteAccess() {
        runBlocking {
            val graph = DesktopAppGraph.create(versionName = DesktopBuildConfig.VERSION_NAME)
            val usdId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
            val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002")
            val usd =
                Currency(
                    id = usdId,
                    code = CurrencyCode.fromTrusted("USD"),
                    name = "US Dollar",
                    symbol = "$",
                    decimalScale = 2,
                    symbolPosition = SymbolPosition.BEFORE,
                    lifecycle = CurrencyLifecycle.ACTIVE,
                    sortOrder = 1,
                )
            val inr =
                Currency(
                    id = inrId,
                    code = CurrencyCode.fromTrusted("INR"),
                    name = "Indian Rupee",
                    symbol = "₹",
                    decimalScale = 2,
                    symbolPosition = SymbolPosition.BEFORE,
                    lifecycle = CurrencyLifecycle.ACTIVE,
                    sortOrder = 2,
                )
            val fact =
                ExchangeRateFact(
                    id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000001"),
                    baseCurrencyId = usdId,
                    quoteCurrencyId = inrId,
                    effectiveDate = HouseholdDate(2025, 1, 1),
                    rate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("86.58")).value,
                    source = ExchangeRateSource.MANUAL,
                    createdAt = EpochMillis(1_000L),
                )
            val converter =
                graph.createCurrencyConverter(
                    currencies =
                        object : CurrencyReadRepository {
                            override suspend fun get(id: CurrencyId) =
                                AppResult.Success(listOf(usd, inr).firstOrNull { it.id == id })

                            override suspend fun getByCode(code: CurrencyCode) =
                                AppResult.Success(listOf(usd, inr).firstOrNull { it.code == code })

                            override suspend fun listActive() = AppResult.Success(listOf(usd, inr))

                            override suspend fun listAll() = AppResult.Success(listOf(usd, inr))
                        },
                    exchangeRates =
                        object : ExchangeRateReadRepository {
                            override suspend fun get(id: ExchangeRateId) =
                                AppResult.Success(if (id == fact.id) fact else null)

                            override suspend fun selectLatestEligible(
                                baseCurrencyId: CurrencyId,
                                quoteCurrencyId: CurrencyId,
                                asOfDate: HouseholdDate,
                            ) = AppResult.Success(
                                if (baseCurrencyId == usdId && quoteCurrencyId == inrId) fact else null,
                            )

                            override suspend fun listForPair(
                                baseCurrencyId: CurrencyId,
                                quoteCurrencyId: CurrencyId,
                                fromDate: HouseholdDate,
                                toDate: HouseholdDate,
                            ) = AppResult.Success(listOf(fact))
                        },
                )
            val result =
                assertIs<AppResult.Success<MoneyConversion>>(
                    converter.convertWithLatestRate(
                        sourceMoney = MoneyAmount(100_00L, usd.code),
                        targetCurrencyId = inrId,
                        asOfDate = HouseholdDate(2025, 1, 5),
                        roundingMode = ExactRoundingMode.UNNECESSARY,
                    ),
                ).value
            assertEquals(865_800L, result.target.minorUnits)
        }
    }

    @Test
    fun desktopAccountBalanceServiceUsesReadOnlyPortsWithoutWriteAccess() {
        runBlocking {
            val graph = DesktopAppGraph.create(versionName = DesktopBuildConfig.VERSION_NAME)
            val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
            val inr =
                Currency(
                    id = inrId,
                    code = CurrencyCode.fromTrusted("INR"),
                    name = "Indian Rupee",
                    symbol = "₹",
                    decimalScale = 2,
                    symbolPosition = SymbolPosition.BEFORE,
                    lifecycle = CurrencyLifecycle.ACTIVE,
                    sortOrder = 1,
                )
            val cardId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001")
            val card =
                Account(
                    id = cardId,
                    name = "Card",
                    groupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001"),
                    currencyId = inrId,
                    classification = AccountClassification.LIABILITY,
                    behavior = AccountBehavior.CREDIT_CARD,
                    sortOrder = 0,
                    lifecycle = AccountLifecycle.ACTIVE,
                    visibleInSelectors = true,
                    includeInTotals = true,
                    createdAt = EpochMillis(1_000L),
                    updatedAt = EpochMillis(1_000L),
                )
            val service =
                graph.createAccountBalanceService(
                    accounts =
                        object : AccountReadRepository {
                            override suspend fun get(id: AccountId) =
                                AppResult.Success(if (id == cardId) card else null)

                            override suspend fun listByIds(ids: Set<AccountId>) =
                                AppResult.Success(if (cardId in ids) listOf(card) else emptyList())

                            override suspend fun listByGroup(groupId: AccountGroupId) = AppResult.Success(listOf(card))

                            override suspend fun listAll() = AppResult.Success(listOf(card))

                            override suspend fun listActive() = AppResult.Success(listOf(card))

                            override suspend fun listSelectable() = AppResult.Success(listOf(card))

                            override suspend fun listIncludedInTotals() = AppResult.Success(listOf(card))

                            override suspend fun listArchived() = AppResult.Success(emptyList<Account>())
                        },
                    currencies =
                        object : CurrencyReadRepository {
                            override suspend fun get(id: CurrencyId) = AppResult.Success(if (id == inrId) inr else null)

                            override suspend fun getByCode(code: CurrencyCode) =
                                AppResult.Success(if (code == inr.code) inr else null)

                            override suspend fun listActive() = AppResult.Success(listOf(inr))

                            override suspend fun listAll() = AppResult.Success(listOf(inr))
                        },
                    transactions =
                        object : TransactionReadRepository {
                            override suspend fun get(id: TransactionId) = AppResult.Success(null)

                            override suspend fun getExchangeFact(
                                id: TransactionId,
                            ): AppResult<TransactionExchangeFact?> = AppResult.Success(null)

                            override suspend fun getWithExchangeFact(
                                id: TransactionId,
                            ): AppResult<PersistedCategorizedTransaction?> = AppResult.Success(null)

                            override suspend fun getOpeningBalanceByAccount(accountId: AccountId) =
                                AppResult.Success(null)

                            override suspend fun selectRawBalanceMinorForAccount(
                                accountId: AccountId,
                                asOfDate: HouseholdDate?,
                            ) = AppResult.Success(-3_500L)

                            override suspend fun selectRawBalancesMinorForAccounts(
                                accountIds: Set<AccountId>,
                                asOfDate: HouseholdDate?,
                            ) = AppResult.Success(mapOf(cardId to -3_500L))

                            override suspend fun selectRawBalancesMinorForAllAccounts(asOfDate: HouseholdDate?) =
                                AppResult.Success(mapOf(cardId to -3_500L))
                        },
                )
            val position =
                assertIs<AppResult.Success<AccountPosition>>(service.getPosition(cardId)).value
            assertEquals(-3_500L, position.rawBalance.minorUnits)
            assertEquals(3_500L, position.classificationAmount.minorUnits)
            assertEquals(-3_500L, position.netWorthContribution.minorUnits)
        }
    }

    @Test
    fun desktopCategoryReadPortSeparatesIncomeAndExpenseWithoutMutations() {
        runBlocking {
            val salary =
                Category(
                    id = CategoryId.fromTrusted("54000000-0000-0000-0000-000000000001"),
                    kind = CategoryKind.INCOME,
                    name = "Salary",
                    parentId = null,
                    sortOrder = 0,
                    lifecycle = CategoryLifecycle.ACTIVE,
                    visibleInSelectors = true,
                    createdAt = EpochMillis(1_000L),
                    updatedAt = EpochMillis(1_000L),
                )
            val food =
                Category(
                    id = CategoryId.fromTrusted("54000000-0000-0000-0000-000000000002"),
                    kind = CategoryKind.EXPENSE,
                    name = "Food",
                    parentId = null,
                    sortOrder = 0,
                    lifecycle = CategoryLifecycle.ACTIVE,
                    visibleInSelectors = true,
                    createdAt = EpochMillis(1_000L),
                    updatedAt = EpochMillis(1_000L),
                )
            val dining =
                Category(
                    id = CategoryId.fromTrusted("54000000-0000-0000-0000-000000000003"),
                    kind = CategoryKind.EXPENSE,
                    name = "Dining",
                    parentId = food.id,
                    sortOrder = 0,
                    lifecycle = CategoryLifecycle.ARCHIVED,
                    visibleInSelectors = false,
                    createdAt = EpochMillis(1_000L),
                    updatedAt = EpochMillis(2_000L),
                )
            val items = listOf(salary, food, dining)
            val readOnlyCategories =
                object : CategoryReadRepository {
                    override suspend fun get(id: CategoryId) = AppResult.Success(items.firstOrNull { it.id == id })

                    override suspend fun listRoots(
                        kind: CategoryKind,
                        includeArchived: Boolean,
                    ) = AppResult.Success(
                        items.filter { it.kind == kind && it.parentId == null && (includeArchived || it.isActive) },
                    )

                    override suspend fun listSelectableRoots(kind: CategoryKind) =
                        AppResult.Success(
                            items.filter {
                                it.kind == kind && it.parentId == null && it.isSelectableForNewActivity
                            },
                        )

                    override suspend fun listChildren(
                        parentId: CategoryId,
                        includeArchived: Boolean,
                    ) = AppResult.Success(
                        items.filter { it.parentId == parentId && (includeArchived || it.isActive) },
                    )

                    override suspend fun listSelectableChildren(parentId: CategoryId) =
                        AppResult.Success(
                            items.filter { it.parentId == parentId && it.isSelectableForNewActivity },
                        )

                    override suspend fun isReferenced(id: CategoryId) =
                        AppResult.Success(items.any { it.parentId == id })
                }

            assertEquals(
                listOf(salary),
                assertIs<AppResult.Success<List<Category>>>(
                    readOnlyCategories.listSelectableRoots(CategoryKind.INCOME),
                ).value,
            )
            assertEquals(
                listOf(food),
                assertIs<AppResult.Success<List<Category>>>(
                    readOnlyCategories.listSelectableRoots(CategoryKind.EXPENSE),
                ).value,
            )
            assertEquals(
                emptyList(),
                assertIs<AppResult.Success<List<Category>>>(
                    readOnlyCategories.listSelectableChildren(food.id),
                ).value,
            )
            assertEquals(
                dining,
                assertIs<AppResult.Success<Category?>>(readOnlyCategories.get(dining.id)).value,
            )
        }
    }

    @Test
    fun desktopTagReadPortExposesActiveSelectableAndHistoricalWithoutMutations() {
        runBlocking {
            val groceries =
                Tag(
                    id = TagId.fromTrusted("56000000-0000-0000-0000-000000000001"),
                    name = "Groceries",
                    sortOrder = 0,
                    lifecycle = TagLifecycle.ACTIVE,
                    visibleInSelectors = true,
                    createdAt = EpochMillis(1_000L),
                    updatedAt = EpochMillis(1_000L),
                )
            val internal =
                Tag(
                    id = TagId.fromTrusted("56000000-0000-0000-0000-000000000002"),
                    name = "Internal",
                    sortOrder = 1,
                    lifecycle = TagLifecycle.ACTIVE,
                    visibleInSelectors = false,
                    createdAt = EpochMillis(1_000L),
                    updatedAt = EpochMillis(1_500L),
                )
            val trip2024 =
                Tag(
                    id = TagId.fromTrusted("56000000-0000-0000-0000-000000000003"),
                    name = "Trip 2024",
                    sortOrder = 2,
                    lifecycle = TagLifecycle.ARCHIVED,
                    visibleInSelectors = true,
                    createdAt = EpochMillis(1_000L),
                    updatedAt = EpochMillis(2_000L),
                )
            val items = listOf(groceries, internal, trip2024)
            val readOnlyTags =
                object : TagReadRepository {
                    override suspend fun get(id: TagId) = AppResult.Success(items.firstOrNull { it.id == id })

                    override suspend fun listActive() = AppResult.Success(items.filter { it.isActive })

                    override suspend fun listSelectable() =
                        AppResult.Success(items.filter { it.isSelectableForNewActivity })

                    override suspend fun listAll() = AppResult.Success(items)

                    override suspend fun isReferenced(id: TagId) = AppResult.Success(false)
                }

            assertEquals(
                listOf(groceries, internal),
                assertIs<AppResult.Success<List<Tag>>>(readOnlyTags.listActive()).value,
            )
            assertEquals(
                listOf(groceries),
                assertIs<AppResult.Success<List<Tag>>>(readOnlyTags.listSelectable()).value,
            )
            assertEquals(
                items,
                assertIs<AppResult.Success<List<Tag>>>(readOnlyTags.listAll()).value,
            )
            assertEquals(
                trip2024,
                assertIs<AppResult.Success<Tag?>>(readOnlyTags.get(trip2024.id)).value,
            )
        }
    }
}
