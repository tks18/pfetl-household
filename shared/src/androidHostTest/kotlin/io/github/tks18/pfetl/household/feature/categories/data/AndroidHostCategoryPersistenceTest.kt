package io.github.tks18.pfetl.household.feature.categories.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.categories.application.ArchiveCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.CreateCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.CreateIncomeCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.MoveCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.SetCategoryVisibilityUseCase
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryLifecycle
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

class AndroidHostCategoryPersistenceTest {
    private val dispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )

    @Test
    fun migrateFromV9AndPersistIncomeHierarchyOnAndroidHost() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                driver.execute(
                    null,
                    "CREATE TABLE household_platform_probe(" +
                        "probe_id TEXT NOT NULL PRIMARY KEY, text_value TEXT NOT NULL);",
                    0,
                )
                HouseholdDatabase.Schema.migrate(driver, 1L, 9L)
                HouseholdDatabase.Schema.migrate(driver, 9L, HouseholdDatabase.Schema.version)

                val cols =
                    driver
                        .executeQuery(
                            identifier = null,
                            sql = "PRAGMA table_info(category);",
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
                        listOf("category_id", "kind", "name", "parent_category_id", "lifecycle"),
                    ),
                )

                val clock = MutableFakeClock(EpochMillis(1_000L))
                var seq = 1
                val idGen =
                    IdGenerator {
                        "50000000-0000-0000-0000-${(seq++).toString().padStart(12, '0')}"
                    }
                val repo = SqlDelightCategoryRepository(driver, dispatchers)
                val createIncome = CreateIncomeCategoryUseCase(repo, idGen, clock)
                val setVisibility = SetCategoryVisibilityUseCase(repo, clock)
                val archive = ArchiveCategoryUseCase(repo, clock)

                val root = assertIs<AppResult.Success<Category>>(createIncome("Salary")).value
                val child =
                    assertIs<AppResult.Success<Category>>(
                        createIncome("Bonus", parentId = root.id),
                    ).value
                val grandchild = createIncome("Extra", parentId = child.id)
                assertIs<AppError.Validation>(assertIs<AppResult.Failure>(grandchild).error)

                clock.nowMillis = EpochMillis(2_000L)
                val hidden =
                    assertIs<AppResult.Success<Category>>(setVisibility(child.id, false)).value
                assertFalse(hidden.visibleInSelectors)
                assertEquals(
                    emptyList(),
                    assertIs<AppResult.Success<List<Category>>>(repo.listSelectableChildren(root.id)).value,
                )

                clock.nowMillis = EpochMillis(3_000L)
                val archived = assertIs<AppResult.Success<Category>>(archive(child.id)).value
                assertEquals(CategoryLifecycle.ARCHIVED, archived.lifecycle)
                assertEquals(
                    archived,
                    assertIs<AppResult.Success<Category?>>(repo.get(child.id)).value,
                )
                assertEquals(
                    listOf(root),
                    assertIs<AppResult.Success<List<Category>>>(repo.listRoots(CategoryKind.INCOME)).value,
                )

                val createCategory = CreateCategoryUseCase(repo, idGen, clock)
                val moveCategory = MoveCategoryUseCase(repo, clock)
                val food =
                    assertIs<AppResult.Success<Category>>(
                        createCategory(kind = CategoryKind.EXPENSE, name = "Food"),
                    ).value
                val dining =
                    assertIs<AppResult.Success<Category>>(
                        createCategory(kind = CategoryKind.EXPENSE, name = "Dining", parentId = food.id),
                    ).value
                assertIs<AppError.Validation>(
                    assertIs<AppResult.Failure>(
                        createCategory(kind = CategoryKind.EXPENSE, name = "Tax", parentId = root.id),
                    ).error,
                )
                assertIs<AppError.Validation>(
                    assertIs<AppResult.Failure>(moveCategory(dining.id, targetParentId = root.id)).error,
                )

                clock.nowMillis = EpochMillis(4_000L)
                val archivedDining = assertIs<AppResult.Success<Category>>(archive(dining.id)).value
                assertEquals(
                    archivedDining,
                    assertIs<AppResult.Success<Category?>>(repo.get(dining.id)).value,
                )
                assertEquals(
                    listOf(food),
                    assertIs<AppResult.Success<List<Category>>>(repo.listRoots(CategoryKind.EXPENSE)).value,
                )
                assertEquals(
                    listOf(root),
                    assertIs<AppResult.Success<List<Category>>>(repo.listRoots(CategoryKind.INCOME)).value,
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
