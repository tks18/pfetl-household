package io.github.tks18.pfetl.household.feature.tags.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.categories.application.CreateCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.data.SqlDelightCategoryRepository
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.tags.application.ArchiveTagUseCase
import io.github.tks18.pfetl.household.feature.tags.application.CreateTagUseCase
import io.github.tks18.pfetl.household.feature.tags.application.RenameTagUseCase
import io.github.tks18.pfetl.household.feature.tags.application.ReorderTagsUseCase
import io.github.tks18.pfetl.household.feature.tags.application.SetTagVisibilityUseCase
import io.github.tks18.pfetl.household.feature.tags.application.port.TagRepository
import io.github.tks18.pfetl.household.feature.tags.domain.Tag
import io.github.tks18.pfetl.household.feature.tags.domain.TagId
import io.github.tks18.pfetl.household.feature.tags.domain.TagLifecycle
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
import kotlin.test.assertTrue

class JvmTagPersistenceTest {
    private val testDispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )

    @Test
    fun tag_crud_visibility_archive_normalization_and_no_delete() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupTagEnv(driver)

                val travel =
                    assertIs<AppResult.Success<Tag>>(
                        env.create(name = "  Family   Travel ", sortOrder = 0),
                    ).value
                assertEquals("Family Travel", travel.name)
                assertEquals("family travel", travel.normalizedName)
                assertEquals(travel, assertIs<AppResult.Success<Tag?>>(env.repo.get(travel.id)).value)

                // Duplicate normalized active tag name rejected
                val dup = env.create(name = "family travel")
                val dupErr = assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(dup).error)
                assertEquals("duplicate_tag_name", dupErr.reason)

                // Rename preserves TagId
                env.clock.nowMillis = EpochMillis(2_000L)
                val renamed = assertIs<AppResult.Success<Tag>>(env.rename(travel.id, "Vacation")).value
                assertEquals(travel.id, renamed.id)
                assertEquals("Vacation", renamed.name)

                // Visibility false != archived
                env.clock.nowMillis = EpochMillis(3_000L)
                val hidden = assertIs<AppResult.Success<Tag>>(env.setVisibility(travel.id, false)).value
                assertEquals(TagLifecycle.ACTIVE, hidden.lifecycle)
                assertFalse(hidden.visibleInSelectors)
                assertEquals(emptyList(), assertIs<AppResult.Success<List<Tag>>>(env.repo.listSelectable()).value)
                assertEquals(listOf(hidden), assertIs<AppResult.Success<List<Tag>>>(env.repo.listActive()).value)
                assertEquals(hidden, assertIs<AppResult.Success<Tag?>>(env.repo.get(travel.id)).value)

                // Archive omits from active and selectable, keeps readable by ID
                env.clock.nowMillis = EpochMillis(4_000L)
                val archived = assertIs<AppResult.Success<Tag>>(env.archive(travel.id)).value
                assertEquals(TagLifecycle.ARCHIVED, archived.lifecycle)
                assertEquals(emptyList(), assertIs<AppResult.Success<List<Tag>>>(env.repo.listSelectable()).value)
                assertEquals(emptyList(), assertIs<AppResult.Success<List<Tag>>>(env.repo.listActive()).value)
                assertEquals(listOf(archived), assertIs<AppResult.Success<List<Tag>>>(env.repo.listAll()).value)
                assertEquals(archived, assertIs<AppResult.Success<Tag?>>(env.repo.get(travel.id)).value)

                // Reusing archived name works without colliding with historical row
                env.clock.nowMillis = EpochMillis(5_000L)
                val replacement = assertIs<AppResult.Success<Tag>>(env.create(name = "Vacation")).value
                assertTrue(replacement.id != travel.id)

                // Repository exposes no hard delete or premature transaction-tag linking methods
                assertFalse(
                    TagRepository::class.java.declaredMethods.any { method ->
                        val lower = method.name.lowercase()
                        lower.contains("delete") ||
                            lower.contains("remove") ||
                            lower.contains("purge") ||
                            lower.contains("transaction")
                    },
                )
            }
        }
    }

    @Test
    fun tags_ordered_by_sort_then_stable_id_and_reordered() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env =
                    setupTagEnv(
                        driver = driver,
                        ids =
                            listOf(
                                "61000000-0000-0000-0000-00000000000b",
                                "61000000-0000-0000-0000-00000000000a",
                                "61000000-0000-0000-0000-000000000001",
                            ),
                    )
                val tagB = assertIs<AppResult.Success<Tag>>(env.create(name = "Alpha", sortOrder = 5)).value
                val tagA = assertIs<AppResult.Success<Tag>>(env.create(name = "Zebra", sortOrder = 5)).value
                val tag1 = assertIs<AppResult.Success<Tag>>(env.create(name = "Core", sortOrder = 0)).value

                val initial = assertIs<AppResult.Success<List<Tag>>>(env.repo.listSelectable()).value
                assertEquals(listOf(tag1.id, tagA.id, tagB.id), initial.map { it.id })

                assertIs<AppResult.Success<Unit>>(env.reorder(listOf(tagB.id, tag1.id, tagA.id)))
                val reordered = assertIs<AppResult.Success<List<Tag>>>(env.repo.listSelectable()).value
                assertEquals(listOf(tagB.id, tag1.id, tagA.id), reordered.map { it.id })
            }
        }
    }

    @Test
    fun corrupt_tag_row_and_sql_constraints_fail_visibly() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupTagEnv(driver)

                val checkEx =
                    assertFailsWith<SQLException> {
                        driver.execute(
                            null,
                            """
                            INSERT INTO tag(
                                tag_id, name, normalized_name, sort_order, lifecycle,
                                visible_in_selectors, created_at_epoch_ms, updated_at_epoch_ms
                            ) VALUES (
                                '62000000-0000-0000-0000-000000000001', '   ', 'blank',
                                0, 'ACTIVE', 1, 1000, 1000
                            );
                            """.trimIndent(),
                            0,
                        )
                    }
                assertTrue(checkEx.message.orEmpty().contains("CHECK", ignoreCase = true))

                val badLifecycleId = TagId.fromTrusted("62000000-0000-0000-0000-000000000002")
                driver.execute(null, "PRAGMA ignore_check_constraints = ON;", 0)
                driver.execute(
                    null,
                    """
                    INSERT INTO tag(
                        tag_id, name, normalized_name, sort_order, lifecycle,
                        visible_in_selectors, created_at_epoch_ms, updated_at_epoch_ms
                    ) VALUES (
                        '${badLifecycleId.value}', 'Corrupt', 'corrupt',
                        0, 'DELETED', 1, 1000, 1000
                    );
                    """.trimIndent(),
                    0,
                )
                driver.execute(null, "PRAGMA ignore_check_constraints = OFF;", 0)

                val err =
                    assertIs<AppError.StorageFailure>(
                        assertIs<AppResult.Failure>(env.repo.get(badLifecycleId)).error,
                    )
                assertTrue(err.message.contains("Unsupported TagLifecycle"))
            }
        }
    }

    @Test
    fun query_plan_uses_tag_index_without_temp_btree() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupTagEnv(driver)
                for (i in 1..40) {
                    assertIs<AppResult.Success<Tag>>(
                        env.create(name = "Tag $i", sortOrder = i, visibleInSelectors = i % 2 == 0),
                    )
                }

                val selectablePlan =
                    explainQueryPlan(
                        driver,
                        """
                        SELECT tag_id
                        FROM tag
                        WHERE lifecycle = 'ACTIVE'
                          AND visible_in_selectors = 1
                        ORDER BY sort_order ASC, tag_id ASC;
                        """.trimIndent(),
                    )
                assertTrue(
                    selectablePlan.any { it.contains("idx_tag_lifecycle_visibility_sort") },
                    "Expected idx_tag_lifecycle_visibility_sort for selectable tag query, got: $selectablePlan",
                )
                assertFalse(selectablePlan.any { it.contains("TEMP B-TREE", ignoreCase = true) })
            }
        }
    }

    @Test
    fun fresh_schema_matches_migrated_schema_and_preserves_v10_data() {
        val tempDir = Files.createTempDirectory("pfetl-phase26-mig-").toFile()
        try {
            val freshFile = File(tempDir, "fresh.db")
            val migratedFile = File(tempDir, "migrated.db")
            val v10MigratedFile = File(tempDir, "v10migrated.db")

            openFileDriver(freshFile).use { driver ->
                HouseholdDatabase.Schema.create(driver)
            }

            openFileDriver(migratedFile).use { driver ->
                driver.execute(
                    null,
                    "CREATE TABLE household_platform_probe(" +
                        "probe_id TEXT NOT NULL PRIMARY KEY, text_value TEXT NOT NULL);",
                    0,
                )
                HouseholdDatabase.Schema.migrate(driver, 1L, HouseholdDatabase.Schema.version)
            }

            assertEquals(readTableColumns(freshFile, "tag"), readTableColumns(migratedFile, "tag"))
            assertEquals(readTableIndexes(freshFile, "tag"), readTableIndexes(migratedFile, "tag"))
            for (indexName in listOf("idx_tag_active_normalized_name", "idx_tag_lifecycle_visibility_sort")) {
                assertEquals(
                    readIndexColumns(freshFile, indexName),
                    readIndexColumns(migratedFile, indexName),
                    "Index columns differed for $indexName",
                )
            }

            // Explicit v10 -> v11 migration preserves existing v10 category rows
            runBlocking {
                openFileDriver(v10MigratedFile).use { driver ->
                    driver.execute(
                        null,
                        "CREATE TABLE household_platform_probe(" +
                            "probe_id TEXT NOT NULL PRIMARY KEY, text_value TEXT NOT NULL);",
                        0,
                    )
                    HouseholdDatabase.Schema.migrate(driver, 1L, 10L)

                    val clock = MutableFakeClock(EpochMillis(1_000L))
                    val categoryRepo = SqlDelightCategoryRepository(driver, testDispatchers)
                    val createCategory =
                        CreateCategoryUseCase(
                            categoryRepo,
                            { "50000000-0000-0000-0000-000000000001" },
                            clock,
                        )
                    val food =
                        assertIs<AppResult.Success<Category>>(
                            createCategory(kind = CategoryKind.EXPENSE, name = "Food"),
                        ).value

                    HouseholdDatabase.Schema.migrate(driver, 10L, HouseholdDatabase.Schema.version)

                    assertEquals(
                        food,
                        assertIs<AppResult.Success<Category?>>(categoryRepo.get(food.id)).value,
                    )
                    val tagRepo = SqlDelightTagRepository(driver, testDispatchers)
                    val createTag =
                        CreateTagUseCase(
                            tagRepo,
                            { "60000000-0000-0000-0000-000000000001" },
                            clock,
                        )
                    val vacation = assertIs<AppResult.Success<Tag>>(createTag("Vacation")).value
                    assertEquals(
                        vacation,
                        assertIs<AppResult.Success<Tag?>>(tagRepo.get(vacation.id)).value,
                    )
                }
            }
            assertEquals(readTableColumns(freshFile, "tag"), readTableColumns(v10MigratedFile, "tag"))
            assertEquals(readTableIndexes(freshFile, "tag"), readTableIndexes(v10MigratedFile, "tag"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun phase_26_manual_proof_and_read_only_enforcement() {
        runBlocking {
            val tempDir = Files.createTempDirectory("pfetl-phase26-ro-").toFile()
            try {
                val householdFile = File(tempDir, DatabaseFileNames.HOUSEHOLD_DB)
                lateinit var tagOne: Tag
                lateinit var tagTwoHidden: Tag
                lateinit var tagTwoArchived: Tag

                openFileDriver(householdFile).use { rwDriver ->
                    val env = setupTagEnv(rwDriver)

                    // 1. Create two tags
                    val createdOne = assertIs<AppResult.Success<Tag>>(env.create(name = "Trip", sortOrder = 0)).value
                    val createdTwo =
                        assertIs<AppResult.Success<Tag>>(env.create(name = "Work", sortOrder = 1)).value

                    // 2. Rename one
                    env.clock.nowMillis = EpochMillis(2_000L)
                    tagOne = assertIs<AppResult.Success<Tag>>(env.rename(createdOne.id, "Holiday")).value
                    assertEquals(createdOne.id, tagOne.id)

                    // 3. Hide one
                    env.clock.nowMillis = EpochMillis(3_000L)
                    tagTwoHidden =
                        assertIs<AppResult.Success<Tag>>(env.setVisibility(createdTwo.id, false)).value
                    assertEquals(TagLifecycle.ACTIVE, tagTwoHidden.lifecycle)
                    assertFalse(tagTwoHidden.visibleInSelectors)

                    // 4. Archive one
                    env.clock.nowMillis = EpochMillis(4_000L)
                    tagTwoArchived = assertIs<AppResult.Success<Tag>>(env.archive(tagTwoHidden.id)).value
                    assertEquals(TagLifecycle.ARCHIVED, tagTwoArchived.lifecycle)

                    // 5. Inspect DB rows and indexes
                    val indexes = readTableIndexes(householdFile, "tag")
                    assertTrue("idx_tag_active_normalized_name" in indexes)
                    assertTrue("idx_tag_lifecycle_visibility_sort" in indexes)
                    assertEquals(
                        listOf(tagOne),
                        assertIs<AppResult.Success<List<Tag>>>(env.repo.listSelectable()).value,
                    )
                    assertEquals(
                        listOf(tagOne, tagTwoArchived),
                        assertIs<AppResult.Success<List<Tag>>>(env.repo.listAll()).value,
                    )
                }

                // Read-only session inspects archived & selectable tags and blocks writes
                val roFactory = JvmReadOnlyDatabaseDriverFactory()
                val session =
                    assertIs<AppResult.Success<TagReadSession>>(
                        openTagReadSession(
                            driverFactory = roFactory,
                            databasePath = householdFile.absolutePath,
                            dispatchers = testDispatchers,
                        ),
                    ).value
                session.use {
                    assertEquals(
                        listOf(tagOne),
                        assertIs<AppResult.Success<List<Tag>>>(it.tags.listSelectable()).value,
                    )
                    assertEquals(
                        tagTwoArchived,
                        assertIs<AppResult.Success<Tag?>>(it.tags.get(tagTwoArchived.id)).value,
                    )
                }

                val rawRoDriver =
                    assertIs<AppResult.Success<SqlDriver>>(
                        roFactory.openReadOnlyDriver(DatabaseKind.HOUSEHOLD, householdFile.absolutePath),
                    ).value
                rawRoDriver.use { driver ->
                    val roWriter = SqlDelightTagRepository(driver, testDispatchers)
                    val writeAttempt = roWriter.rename(tagOne.id, "Blocked", EpochMillis(5_000L))
                    assertIs<AppError.ReadOnlyViolation>(assertIs<AppResult.Failure>(writeAttempt).error)
                }
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    private fun setupTagEnv(
        driver: SqlDriver,
        ids: List<String>? = null,
    ): PersistenceEnv {
        HouseholdDatabase.Schema.create(driver)
        val clock = MutableFakeClock(EpochMillis(1_000L))
        var seq = 1
        val idGen =
            IdGenerator {
                if (ids != null && seq <= ids.size) {
                    ids[seq++ - 1]
                } else {
                    "60000000-0000-0000-0000-${(seq++).toString().padStart(12, '0')}"
                }
            }
        val repo = SqlDelightTagRepository(driver, testDispatchers)
        return PersistenceEnv(
            clock = clock,
            repo = repo,
            create = CreateTagUseCase(repo, idGen, clock),
            rename = RenameTagUseCase(repo, clock),
            reorder = ReorderTagsUseCase(repo, clock),
            setVisibility = SetTagVisibilityUseCase(repo, clock),
            archive = ArchiveTagUseCase(repo, clock),
        )
    }

    private fun openInMemoryDriver(): SqlDriver =
        JdbcSqliteDriver(
            url = JdbcSqliteDriver.IN_MEMORY,
            properties = Properties().apply { setProperty("foreign_keys", "true") },
        )

    private fun openFileDriver(dbFile: File): SqlDriver =
        JdbcSqliteDriver(
            url = "jdbc:sqlite:${dbFile.absolutePath}",
            properties = Properties().apply { setProperty("foreign_keys", "true") },
        )

    private fun explainQueryPlan(
        driver: SqlDriver,
        sql: String,
    ): List<String> =
        driver
            .executeQuery(
                identifier = null,
                sql = "EXPLAIN QUERY PLAN $sql",
                mapper = { cursor ->
                    val details = mutableListOf<String>()
                    while (cursor.next().value) {
                        details.add(cursor.getString(3).orEmpty())
                    }
                    QueryResult.Value(details)
                },
                parameters = 0,
            ).value

    private fun readTableColumns(
        dbFile: File,
        tableName: String,
    ): List<String> =
        openFileDriver(dbFile).use { driver ->
            driver
                .executeQuery(
                    identifier = null,
                    sql = "PRAGMA table_info($tableName);",
                    mapper = { cursor ->
                        val cols = mutableListOf<String>()
                        while (cursor.next().value) {
                            cols.add("${cursor.getString(1)}:${cursor.getString(2)}:${cursor.getLong(3)}")
                        }
                        QueryResult.Value(cols)
                    },
                    parameters = 0,
                ).value
        }

    private fun readTableIndexes(
        dbFile: File,
        tableName: String,
    ): Set<String> =
        openFileDriver(dbFile).use { driver ->
            driver
                .executeQuery(
                    identifier = null,
                    sql = "PRAGMA index_list($tableName);",
                    mapper = { cursor ->
                        val indexes = linkedSetOf<String>()
                        while (cursor.next().value) {
                            val name = cursor.getString(1).orEmpty()
                            if (!name.startsWith("sqlite_autoindex_")) {
                                indexes.add(name)
                            }
                        }
                        QueryResult.Value(indexes)
                    },
                    parameters = 0,
                ).value
        }

    private fun readIndexColumns(
        dbFile: File,
        indexName: String,
    ): List<String> =
        openFileDriver(dbFile).use { driver ->
            driver
                .executeQuery(
                    identifier = null,
                    sql = "PRAGMA index_info($indexName);",
                    mapper = { cursor ->
                        val cols = mutableListOf<String>()
                        while (cursor.next().value) {
                            cols.add(cursor.getString(2).orEmpty())
                        }
                        QueryResult.Value(cols)
                    },
                    parameters = 0,
                ).value
        }

    private data class PersistenceEnv(
        val clock: MutableFakeClock,
        val repo: SqlDelightTagRepository,
        val create: CreateTagUseCase,
        val rename: RenameTagUseCase,
        val reorder: ReorderTagsUseCase,
        val setVisibility: SetTagVisibilityUseCase,
        val archive: ArchiveTagUseCase,
    )

    private class MutableFakeClock(
        var nowMillis: EpochMillis,
    ) : HouseholdClock {
        override fun now(): EpochMillis = nowMillis

        override fun today(): HouseholdDate = HouseholdDate(2025, 1, 1)

        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
    }
}
