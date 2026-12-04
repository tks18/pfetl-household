package io.github.tks18.pfetl.household.desktop.di

import io.github.tks18.pfetl.household.desktop.DesktopBuildConfig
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
}
