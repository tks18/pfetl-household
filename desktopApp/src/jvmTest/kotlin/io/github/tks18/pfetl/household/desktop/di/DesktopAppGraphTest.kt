package io.github.tks18.pfetl.household.desktop.di

import io.github.tks18.pfetl.household.desktop.DesktopBuildConfig
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.id.nextCanonicalUuid
import io.github.tks18.pfetl.household.foundation.logging.LogLevel
import io.github.tks18.pfetl.household.foundation.logging.LogTag
import io.github.tks18.pfetl.household.foundation.logging.NoOpAppLogger
import io.github.tks18.pfetl.household.foundation.logging.info
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import io.github.tks18.pfetl.household.platform.contract.PlatformInfo
import io.github.tks18.pfetl.household.platform.contract.PlatformKind
import kotlinx.coroutines.Dispatchers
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
}
