package io.github.tks18.pfetl.household.feature.accounts.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.accounts.application.ArchiveAccountGroupUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.CreateAccountGroupUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.RenameAccountGroupUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.ReorderAccountGroupsUseCase
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroup
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupLifecycle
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
import kotlin.test.assertIs

class AndroidHostAccountGroupPersistenceTest {
    private val dispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )

    @Test
    fun accountGroupCrudAndV4ToV5MigrationWorkOnAndroidHost() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                driver.execute(
                    null,
                    "CREATE TABLE household_platform_probe(probe_id TEXT NOT NULL PRIMARY KEY, text_value TEXT NOT NULL);",
                    0,
                )
                HouseholdDatabase.Schema.migrate(driver, 1L, 4L)
                HouseholdDatabase.Schema.migrate(driver, 4L, HouseholdDatabase.Schema.version)

                val cols =
                    driver
                        .executeQuery(
                            identifier = null,
                            sql = "PRAGMA table_info(account_group);",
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
                        "account_group_id",
                        "name",
                        "normalized_name",
                        "sort_order",
                        "lifecycle",
                        "created_at_epoch_ms",
                        "updated_at_epoch_ms",
                    ),
                    cols,
                )

                val repo = SqlDelightAccountGroupRepository(driver, dispatchers)
                val clock = MutableFakeClock(EpochMillis(1_000L))
                var nextIdCounter = 1
                val idGen =
                    IdGenerator {
                        val suffix = (nextIdCounter++).toString().padStart(12, '0')
                        "20000000-0000-0000-0000-$suffix"
                    }

                val create = CreateAccountGroupUseCase(repo, idGen, clock)
                val reorder = ReorderAccountGroupsUseCase(repo, clock)
                val rename = RenameAccountGroupUseCase(repo, clock)
                val archive = ArchiveAccountGroupUseCase(repo, clock)

                val cash = assertIs<AppResult.Success<AccountGroup>>(create("Daily Cash", sortOrder = 0)).value
                val bank = assertIs<AppResult.Success<AccountGroup>>(create("Bank Accounts", sortOrder = 1)).value

                assertIs<AppError.Conflict>(
                    assertIs<AppResult.Failure>(create("  daily cash ")).error,
                )

                clock.nowMillis = EpochMillis(2_000L)
                assertIs<AppResult.Success<Unit>>(reorder(listOf(bank.id, cash.id)))

                clock.nowMillis = EpochMillis(3_000L)
                val renamed = assertIs<AppResult.Success<AccountGroup>>(rename(cash.id, "Pocket Cash")).value
                assertEquals(cash.id, renamed.id)

                clock.nowMillis = EpochMillis(4_000L)
                val archived = assertIs<AppResult.Success<AccountGroup>>(archive(bank.id)).value
                assertEquals(AccountGroupLifecycle.ARCHIVED, archived.lifecycle)

                val active = assertIs<AppResult.Success<List<AccountGroup>>>(repo.listActive()).value
                assertEquals(listOf(renamed.id), active.map { it.id })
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
