package io.github.tks18.pfetl.household.feature.accounts.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.accounts.application.ArchiveAccountGroupUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.CreateAccountGroupUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.RenameAccountGroupUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.ReorderAccountGroupsUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountGroupOrderUpdate
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroup
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupLifecycle
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import io.github.tks18.pfetl.household.infrastructure.database.DatabaseFileNames
import io.github.tks18.pfetl.household.infrastructure.database.DatabaseKind
import io.github.tks18.pfetl.household.infrastructure.database.JvmReadOnlyDatabaseDriverFactory
import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import java.sql.SQLException
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JvmAccountGroupPersistenceTest {
    private val testDispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )

    @Test
    fun active_group_order_stable() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val repo = SqlDelightAccountGroupRepository(driver, testDispatchers)

                val gSort2 =
                    AccountGroup(
                        id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000003"),
                        name = "Alpha Later",
                        sortOrder = 2,
                        lifecycle = AccountGroupLifecycle.ACTIVE,
                        createdAt = EpochMillis(1_000L),
                        updatedAt = EpochMillis(1_000L),
                    )
                val gSort1Zeta =
                    AccountGroup(
                        id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001"),
                        name = "Zeta",
                        sortOrder = 1,
                        lifecycle = AccountGroupLifecycle.ACTIVE,
                        createdAt = EpochMillis(1_000L),
                        updatedAt = EpochMillis(1_000L),
                    )
                val gSort1Beta =
                    AccountGroup(
                        id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000002"),
                        name = "Beta",
                        sortOrder = 1,
                        lifecycle = AccountGroupLifecycle.ACTIVE,
                        createdAt = EpochMillis(1_000L),
                        updatedAt = EpochMillis(1_000L),
                    )

                // Insert out of expected order
                listOf(gSort2, gSort1Zeta, gSort1Beta).forEach { group ->
                    assertIs<AppResult.Success<Unit>>(repo.insert(group))
                }

                val ordered = assertIs<AppResult.Success<List<AccountGroup>>>(repo.listActive()).value
                assertEquals(listOf(gSort1Beta, gSort1Zeta, gSort2), ordered)
                assertNull(
                    assertIs<AppResult.Success<AccountGroup?>>(
                        repo.get(AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000009999")),
                    ).value,
                )
            }
        }
    }

    @Test
    fun rename_preserves_group_id_and_enforces_active_name_uniqueness() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val repo = SqlDelightAccountGroupRepository(driver, testDispatchers)

                val cashId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000010")
                val bankId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000011")
                val cash =
                    AccountGroup(
                        id = cashId,
                        name = "Daily Cash",
                        sortOrder = 1,
                        lifecycle = AccountGroupLifecycle.ACTIVE,
                        createdAt = EpochMillis(1_000L),
                        updatedAt = EpochMillis(1_000L),
                    )
                val bank =
                    AccountGroup(
                        id = bankId,
                        name = "Bank Accounts",
                        sortOrder = 2,
                        lifecycle = AccountGroupLifecycle.ACTIVE,
                        createdAt = EpochMillis(1_000L),
                        updatedAt = EpochMillis(1_000L),
                    )
                assertIs<AppResult.Success<Unit>>(repo.insert(cash))
                assertIs<AppResult.Success<Unit>>(repo.insert(bank))

                // Case and whitespace collision on insert rejected as Conflict
                val duplicateInsert =
                    AccountGroup(
                        id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000012"),
                        name = "daily cash",
                        sortOrder = 3,
                        lifecycle = AccountGroupLifecycle.ACTIVE,
                        createdAt = EpochMillis(1_000L),
                        updatedAt = EpochMillis(1_000L),
                    )
                val insertConflict =
                    assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(repo.insert(duplicateInsert)).error)
                assertEquals("duplicate_account_group_name", insertConflict.reason)

                // Casing-only rename on the SAME group ID succeeds and preserves identity
                val caseRename =
                    assertIs<AppResult.Success<AccountGroup>>(
                        repo.rename(cashId, "  DAILY   CASH ", EpochMillis(2_000L)),
                    ).value
                assertEquals(cashId, caseRename.id)
                assertEquals("DAILY CASH", caseRename.name)
                assertEquals(1, caseRename.sortOrder)
                assertEquals(EpochMillis(1_000L), caseRename.createdAt)
                assertEquals(EpochMillis(2_000L), caseRename.updatedAt)

                // Renaming to another active group's normalized name fails cleanly
                val renameConflict =
                    assertIs<AppError.Conflict>(
                        assertIs<AppResult.Failure>(
                            repo.rename(cashId, "  bank   accounts ", EpochMillis(3_000L)),
                        ).error,
                    )
                assertEquals("duplicate_account_group_name", renameConflict.reason)
                assertEquals("DAILY CASH", assertIs<AppResult.Success<AccountGroup?>>(repo.get(cashId)).value?.name)

                // Renaming to a fresh name preserves ID
                val renamed =
                    assertIs<AppResult.Success<AccountGroup>>(
                        repo.rename(cashId, "Household Cash", EpochMillis(4_000L)),
                    ).value
                assertEquals(cashId, renamed.id)
                assertEquals("Household Cash", renamed.name)

                // Archiving allows a new active group to reuse the historical name
                assertIs<AppResult.Success<AccountGroup>>(repo.archive(cashId, EpochMillis(5_000L)))
                val reused =
                    AccountGroup(
                        id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000013"),
                        name = "Household Cash",
                        sortOrder = 4,
                        lifecycle = AccountGroupLifecycle.ACTIVE,
                        createdAt = EpochMillis(6_000L),
                        updatedAt = EpochMillis(6_000L),
                    )
                assertIs<AppResult.Success<Unit>>(repo.insert(reused))
                assertEquals(2, assertIs<AppResult.Success<List<AccountGroup>>>(repo.listActive()).value.size)
                assertEquals(3, assertIs<AppResult.Success<List<AccountGroup>>>(repo.listAll()).value.size)
            }
        }
    }

    @Test
    fun reorder_changes_presentation_only_and_rolls_back_atomically_on_missing_id() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val repo = SqlDelightAccountGroupRepository(driver, testDispatchers)

                val g1 =
                    AccountGroup(
                        id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000021"),
                        name = "Cash",
                        sortOrder = 0,
                        lifecycle = AccountGroupLifecycle.ACTIVE,
                        createdAt = EpochMillis(1_000L),
                        updatedAt = EpochMillis(1_000L),
                    )
                val g2 =
                    AccountGroup(
                        id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000022"),
                        name = "Bank",
                        sortOrder = 1,
                        lifecycle = AccountGroupLifecycle.ACTIVE,
                        createdAt = EpochMillis(1_000L),
                        updatedAt = EpochMillis(1_000L),
                    )
                assertIs<AppResult.Success<Unit>>(repo.insert(g1))
                assertIs<AppResult.Success<Unit>>(repo.insert(g2))

                // Unknown ID mid-batch must roll back the entire reorder atomically
                val missingId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000009999")
                val failedReorder =
                    repo.reorder(
                        updates =
                            listOf(
                                AccountGroupOrderUpdate(g1.id, 10),
                                AccountGroupOrderUpdate(missingId, 20),
                            ),
                        updatedAt = EpochMillis(2_000L),
                    )
                assertIs<AppError.NotFound>(assertIs<AppResult.Failure>(failedReorder).error)
                assertEquals(
                    0,
                    assertIs<AppResult.Success<AccountGroup?>>(repo.get(g1.id)).value?.sortOrder,
                )
                assertEquals(
                    EpochMillis(1_000L),
                    assertIs<AppResult.Success<AccountGroup?>>(repo.get(g1.id)).value?.updatedAt,
                )

                // Valid reorder updates sortOrder & updatedAt only
                assertIs<AppResult.Success<Unit>>(
                    repo.reorder(
                        updates =
                            listOf(
                                AccountGroupOrderUpdate(g2.id, 0),
                                AccountGroupOrderUpdate(g1.id, 1),
                            ),
                        updatedAt = EpochMillis(3_000L),
                    ),
                )
                val active = assertIs<AppResult.Success<List<AccountGroup>>>(repo.listActive()).value
                assertEquals(listOf(g2.id, g1.id), active.map { it.id })
                assertEquals(listOf("Bank", "Cash"), active.map { it.name })
                assertEquals(listOf(0, 1), active.map { it.sortOrder })
                assertEquals(listOf(EpochMillis(3_000L), EpochMillis(3_000L)), active.map { it.updatedAt })
            }
        }
    }

    @Test
    fun archive_preserves_row_identity_and_archived_group_excluded_from_active_list() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                HouseholdDatabase.Schema.create(driver)
                val repo = SqlDelightAccountGroupRepository(driver, testDispatchers)

                val g1 =
                    AccountGroup(
                        id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000031"),
                        name = "Old Travel Wallet",
                        sortOrder = 0,
                        lifecycle = AccountGroupLifecycle.ACTIVE,
                        createdAt = EpochMillis(1_000L),
                        updatedAt = EpochMillis(1_000L),
                    )
                val g2 =
                    AccountGroup(
                        id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000032"),
                        name = "Primary Bank",
                        sortOrder = 1,
                        lifecycle = AccountGroupLifecycle.ACTIVE,
                        createdAt = EpochMillis(1_000L),
                        updatedAt = EpochMillis(1_000L),
                    )
                assertIs<AppResult.Success<Unit>>(repo.insert(g1))
                assertIs<AppResult.Success<Unit>>(repo.insert(g2))

                val archived =
                    assertIs<AppResult.Success<AccountGroup>>(
                        repo.archive(g1.id, EpochMillis(2_500L)),
                    ).value
                assertEquals(g1.id, archived.id)
                assertEquals("Old Travel Wallet", archived.name)
                assertEquals(AccountGroupLifecycle.ARCHIVED, archived.lifecycle)
                assertEquals(EpochMillis(2_500L), archived.updatedAt)

                val activeList = assertIs<AppResult.Success<List<AccountGroup>>>(repo.listActive()).value
                assertEquals(listOf(g2), activeList)
                assertFalse(activeList.any { it.id == g1.id })

                assertEquals(archived, assertIs<AppResult.Success<AccountGroup?>>(repo.get(g1.id)).value)
                assertEquals(
                    listOf(archived, g2),
                    assertIs<AppResult.Success<List<AccountGroup>>>(repo.listAll()).value,
                )
            }
        }
    }

    @Test
    fun sql_check_constraints_reject_invalid_rows() {
        openInMemoryDriver().use { driver ->
            HouseholdDatabase.Schema.create(driver)

            assertFailsWith<SQLException> {
                driver.execute(
                    identifier = null,
                    sql =
                        "INSERT INTO account_group VALUES " +
                            "('20000000-0000-0000-0000-000000000040', '   ', '   ', 0, 'ACTIVE', 1000, 1000);",
                    parameters = 0,
                )
            }
            assertFailsWith<SQLException> {
                driver.execute(
                    identifier = null,
                    sql =
                        "INSERT INTO account_group VALUES " +
                            "('20000000-0000-0000-0000-000000000041', 'Cash', 'cash', 0, 'INVALID', 1000, 1000);",
                    parameters = 0,
                )
            }
            assertFailsWith<SQLException> {
                driver.execute(
                    identifier = null,
                    sql =
                        "INSERT INTO account_group VALUES " +
                            "('20000000-0000-0000-0000-000000000042', 'Cash', 'cash', 0, 'ACTIVE', 2000, 1000);",
                    parameters = 0,
                )
            }
        }
    }

    @Test
    fun query_plan_uses_lifecycle_sort_index_without_temp_sort() {
        openInMemoryDriver().use { driver ->
            HouseholdDatabase.Schema.create(driver)
            val plan =
                explainQueryPlan(
                    driver,
                    """
                    SELECT account_group_id
                    FROM account_group
                    WHERE lifecycle = 'ACTIVE'
                    ORDER BY sort_order ASC, normalized_name ASC, account_group_id ASC;
                    """.trimIndent(),
                )
            assertTrue(
                plan.any { it.contains("idx_account_group_lifecycle_sort") },
                "Expected query plan to use idx_account_group_lifecycle_sort, got: $plan",
            )
            assertFalse(
                plan.any { it.contains("TEMP B-TREE", ignoreCase = true) },
                "Expected no temp B-tree sort in active group ordering plan, got: $plan",
            )
        }
    }

    @Test
    fun fresh_schema_equals_migrated_schema() {
        val tempDir = Files.createTempDirectory("pfetl-phase18-mig-").toFile()
        try {
            val freshFile = File(tempDir, "fresh.db")
            val migratedFile = File(tempDir, "migrated.db")

            openFileDriver(freshFile).use { driver ->
                HouseholdDatabase.Schema.create(driver)
            }

            openFileDriver(migratedFile).use { driver ->
                driver.execute(
                    null,
                    "CREATE TABLE household_platform_probe(probe_id TEXT NOT NULL PRIMARY KEY, text_value TEXT NOT NULL);",
                    0,
                )
                HouseholdDatabase.Schema.migrate(driver, 1L, HouseholdDatabase.Schema.version)
            }

            assertEquals(
                readTableColumns(freshFile, "account_group"),
                readTableColumns(migratedFile, "account_group"),
            )
            assertEquals(
                readTableIndexes(freshFile, "account_group"),
                readTableIndexes(migratedFile, "account_group"),
            )
            assertEquals(
                readIndexColumns(freshFile, "idx_account_group_active_normalized_name"),
                readIndexColumns(migratedFile, "idx_account_group_active_normalized_name"),
            )
            assertEquals(
                readIndexColumns(freshFile, "idx_account_group_lifecycle_sort"),
                readIndexColumns(migratedFile, "idx_account_group_lifecycle_sort"),
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun read_only_driver_reads_account_groups_and_rejects_writes_as_read_only_violation() {
        runBlocking {
            val tempDir = Files.createTempDirectory("pfetl-phase18-ro-").toFile()
            try {
                val householdFile = File(tempDir, DatabaseFileNames.HOUSEHOLD_DB)
                val group =
                    AccountGroup(
                        id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000050"),
                        name = "Daily Cash",
                        sortOrder = 0,
                        lifecycle = AccountGroupLifecycle.ACTIVE,
                        createdAt = EpochMillis(1_000L),
                        updatedAt = EpochMillis(1_000L),
                    )

                openFileDriver(householdFile).use { rwDriver ->
                    HouseholdDatabase.Schema.create(rwDriver)
                    val repo = SqlDelightAccountGroupRepository(rwDriver, testDispatchers)
                    assertIs<AppResult.Success<Unit>>(repo.insert(group))
                }

                val roFactory = JvmReadOnlyDatabaseDriverFactory()
                val session =
                    assertIs<AppResult.Success<AccountGroupReadSession>>(
                        openAccountGroupReadSession(
                            driverFactory = roFactory,
                            databasePath = householdFile.absolutePath,
                            dispatchers = testDispatchers,
                        ),
                    ).value

                session.use {
                    assertEquals(
                        group,
                        assertIs<AppResult.Success<AccountGroup?>>(it.accountGroups.get(group.id)).value,
                    )
                    assertEquals(
                        listOf(group),
                        assertIs<AppResult.Success<List<AccountGroup>>>(it.accountGroups.listActive()).value,
                    )
                }

                val rawRoDriver =
                    assertIs<AppResult.Success<SqlDriver>>(
                        roFactory.openReadOnlyDriver(DatabaseKind.HOUSEHOLD, householdFile.absolutePath),
                    ).value
                rawRoDriver.use { driver ->
                    val roWrappedAsWriter = SqlDelightAccountGroupRepository(driver, testDispatchers)
                    val writeAttempt =
                        roWrappedAsWriter.insert(
                            group.copy(
                                id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000051"),
                                name = "Savings",
                            ),
                        )
                    assertIs<AppError.ReadOnlyViolation>(assertIs<AppResult.Failure>(writeAttempt).error)

                    val archiveAttempt = roWrappedAsWriter.archive(group.id, EpochMillis(2_000L))
                    assertIs<AppError.ReadOnlyViolation>(assertIs<AppResult.Failure>(archiveAttempt).error)
                }
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    @Test
    fun synthetic_three_group_manual_proof_workflow() {
        runBlocking {
            val tempDir = Files.createTempDirectory("pfetl-phase18-proof-").toFile()
            try {
                val dbFile = File(tempDir, DatabaseFileNames.HOUSEHOLD_DB)
                val clock = MutableFakeClock(EpochMillis(1_735_689_600_000L))
                val ids =
                    ArrayDeque(
                        listOf(
                            "20000000-0000-0000-0000-000000000101",
                            "20000000-0000-0000-0000-000000000102",
                            "20000000-0000-0000-0000-000000000103",
                        ),
                    )
                val idGen = IdGenerator { ids.removeFirst() }

                openFileDriver(dbFile).use { driver ->
                    HouseholdDatabase.Schema.create(driver)
                    val repo = SqlDelightAccountGroupRepository(driver, testDispatchers)
                    val create = CreateAccountGroupUseCase(repo, idGen, clock)
                    val reorder = ReorderAccountGroupsUseCase(repo, clock)
                    val rename = RenameAccountGroupUseCase(repo, clock)
                    val archive = ArchiveAccountGroupUseCase(repo, clock)

                    val cash = assertIs<AppResult.Success<AccountGroup>>(create("Daily Cash", sortOrder = 0)).value
                    val bank = assertIs<AppResult.Success<AccountGroup>>(create("Bank Accounts", sortOrder = 1)).value
                    val savings = assertIs<AppResult.Success<AccountGroup>>(create("Savings", sortOrder = 2)).value

                    // Reorder: Savings, Daily Cash, Bank Accounts
                    clock.nowMillis = EpochMillis(1_735_689_601_000L)
                    assertIs<AppResult.Success<Unit>>(reorder(listOf(savings.id, cash.id, bank.id)))

                    // Rename Bank Accounts -> Household Checking
                    clock.nowMillis = EpochMillis(1_735_689_602_000L)
                    val renamedBank =
                        assertIs<AppResult.Success<AccountGroup>>(
                            rename(bank.id, "Household Checking"),
                        ).value
                    assertEquals(bank.id, renamedBank.id)

                    // Archive Daily Cash
                    clock.nowMillis = EpochMillis(1_735_689_603_000L)
                    val archivedCash = assertIs<AppResult.Success<AccountGroup>>(archive(cash.id)).value
                    assertEquals(cash.id, archivedCash.id)

                    // Active list deterministic: Savings (0), Household Checking (2)
                    val active = assertIs<AppResult.Success<List<AccountGroup>>>(repo.listActive()).value
                    assertEquals(listOf(savings.id, bank.id), active.map { it.id })
                    assertEquals(listOf("Savings", "Household Checking"), active.map { it.name })

                    // Archived group remains directly readable
                    val directArchived = assertIs<AppResult.Success<AccountGroup?>>(repo.get(cash.id)).value
                    assertEquals(AccountGroupLifecycle.ARCHIVED, directArchived?.lifecycle)
                    assertEquals("Daily Cash", directArchived?.name)
                }

                // Prove no classification/behavior/type/currency/balance column exists in DB
                val columns = readTableColumns(dbFile, "account_group").map { it.substringBefore(':') }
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
                    columns,
                )
            } finally {
                tempDir.deleteRecursively()
            }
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

    private fun readTableColumns(
        file: File,
        tableName: String,
    ): List<String> =
        openFileDriver(file).use { driver ->
            driver
                .executeQuery(
                    identifier = null,
                    sql = "PRAGMA table_info($tableName);",
                    mapper = { cursor ->
                        val cols = mutableListOf<String>()
                        while (cursor.next().value) {
                            val name = cursor.getString(1).orEmpty()
                            val type = cursor.getString(2).orEmpty()
                            val notNull = cursor.getLong(3) ?: 0L
                            val defaultVal = cursor.getString(4).orEmpty()
                            val pk = cursor.getLong(5) ?: 0L
                            cols.add("$name:$type:$notNull:$defaultVal:$pk")
                        }
                        QueryResult.Value(cols)
                    },
                    parameters = 0,
                ).value
        }

    private fun readTableIndexes(
        file: File,
        tableName: String,
    ): List<String> =
        openFileDriver(file).use { driver ->
            driver
                .executeQuery(
                    identifier = null,
                    sql = "PRAGMA index_list($tableName);",
                    mapper = { cursor ->
                        val indexes = mutableListOf<String>()
                        while (cursor.next().value) {
                            val name = cursor.getString(1).orEmpty()
                            val unique = cursor.getLong(2) ?: 0L
                            indexes.add("$name:$unique")
                        }
                        QueryResult.Value(indexes.sorted())
                    },
                    parameters = 0,
                ).value
        }

    private fun readIndexColumns(
        file: File,
        indexName: String,
    ): List<String> =
        openFileDriver(file).use { driver ->
            driver
                .executeQuery(
                    identifier = null,
                    sql = "PRAGMA index_info($indexName);",
                    mapper = { cursor ->
                        val cols = mutableListOf<String>()
                        while (cursor.next().value) {
                            val seq = cursor.getLong(0) ?: 0L
                            val colName = cursor.getString(2).orEmpty()
                            cols.add("$seq:$colName")
                        }
                        QueryResult.Value(cols)
                    },
                    parameters = 0,
                ).value
        }

    private class MutableFakeClock(
        var nowMillis: EpochMillis,
    ) : HouseholdClock {
        override fun now(): EpochMillis = nowMillis

        override fun today(): HouseholdDate = HouseholdDate(2025, 1, 1)

        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
    }
}
