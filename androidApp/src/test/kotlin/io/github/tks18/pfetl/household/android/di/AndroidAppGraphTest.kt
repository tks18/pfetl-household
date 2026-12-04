package io.github.tks18.pfetl.household.android.di

import io.github.tks18.pfetl.household.android.BuildConfig
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.id.nextCanonicalUuid
import io.github.tks18.pfetl.household.foundation.logging.LogLevel
import io.github.tks18.pfetl.household.foundation.logging.LogTag
import io.github.tks18.pfetl.household.foundation.logging.NoOpAppLogger
import io.github.tks18.pfetl.household.foundation.logging.error
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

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
