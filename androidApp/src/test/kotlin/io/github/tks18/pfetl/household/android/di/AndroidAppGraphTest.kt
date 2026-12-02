package io.github.tks18.pfetl.household.android.di

import io.github.tks18.pfetl.household.android.BuildConfig
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.id.nextAccountId
import io.github.tks18.pfetl.household.foundation.logging.LogLevel
import io.github.tks18.pfetl.household.foundation.logging.LogTag
import io.github.tks18.pfetl.household.foundation.logging.NoOpAppLogger
import io.github.tks18.pfetl.household.foundation.logging.error
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import io.github.tks18.pfetl.household.platform.contract.PlatformInfo
import io.github.tks18.pfetl.household.platform.contract.PlatformKind
import io.github.tks18.pfetl.household.platform.contract.StandardAppDispatchers
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidAppGraphTest {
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
        assertEquals("00000000-0000-0000-0000-000000000099", graph.idGenerator.nextAccountId().value)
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
