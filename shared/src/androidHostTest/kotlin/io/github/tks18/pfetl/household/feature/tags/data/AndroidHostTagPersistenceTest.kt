package io.github.tks18.pfetl.household.feature.tags.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.tags.application.ArchiveTagUseCase
import io.github.tks18.pfetl.household.feature.tags.application.CreateTagUseCase
import io.github.tks18.pfetl.household.feature.tags.application.RenameTagUseCase
import io.github.tks18.pfetl.household.feature.tags.application.SetTagVisibilityUseCase
import io.github.tks18.pfetl.household.feature.tags.domain.Tag
import io.github.tks18.pfetl.household.feature.tags.domain.TagLifecycle
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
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
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AndroidHostTagPersistenceTest {
    private val dispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )

    @Test
    fun migrateFromV10AndPersistTagsOnAndroidHost() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                driver.execute(
                    null,
                    "CREATE TABLE household_platform_probe(" +
                        "probe_id TEXT NOT NULL PRIMARY KEY, text_value TEXT NOT NULL);",
                    0,
                )
                HouseholdDatabase.Schema.migrate(driver, 1L, 10L)
                HouseholdDatabase.Schema.migrate(driver, 10L, HouseholdDatabase.Schema.version)

                val cols =
                    driver
                        .executeQuery(
                            identifier = null,
                            sql = "PRAGMA table_info(tag);",
                            mapper = { cursor ->
                                val names = mutableListOf<String>()
                                while (cursor.next().value) {
                                    names.add(cursor.getString(1).orEmpty())
                                }
                                QueryResult.Value(names)
                            },
                            parameters = 0,
                        ).value
                assertTrue(
                    cols.containsAll(
                        listOf("tag_id", "name", "normalized_name", "sort_order", "lifecycle"),
                    ),
                )

                val clock = MutableFakeClock(EpochMillis(1_000L))
                var seq = 1
                val idGen =
                    IdGenerator {
                        "60000000-0000-0000-0000-${(seq++).toString().padStart(12, '0')}"
                    }
                val repo = SqlDelightTagRepository(driver, dispatchers)
                val createTag = CreateTagUseCase(repo, idGen, clock)
                val renameTag = RenameTagUseCase(repo, clock)
                val setVisibility = SetTagVisibilityUseCase(repo, clock)
                val archiveTag = ArchiveTagUseCase(repo, clock)

                val holiday = assertIs<AppResult.Success<Tag>>(createTag("Holiday")).value
                assertIs<AppError.Validation>(assertIs<AppResult.Failure>(createTag("   ")).error)

                clock.nowMillis = EpochMillis(2_000L)
                val renamed =
                    assertIs<AppResult.Success<Tag>>(renameTag(holiday.id, "Family Holiday")).value
                assertEquals(holiday.id, renamed.id)

                clock.nowMillis = EpochMillis(3_000L)
                val hidden =
                    assertIs<AppResult.Success<Tag>>(setVisibility(renamed.id, false)).value
                assertFalse(hidden.visibleInSelectors)
                assertEquals(
                    emptyList(),
                    assertIs<AppResult.Success<List<Tag>>>(repo.listSelectable()).value,
                )

                clock.nowMillis = EpochMillis(4_000L)
                val archived = assertIs<AppResult.Success<Tag>>(archiveTag(hidden.id)).value
                assertEquals(TagLifecycle.ARCHIVED, archived.lifecycle)
                assertEquals(
                    archived,
                    assertIs<AppResult.Success<Tag?>>(repo.get(archived.id)).value,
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
