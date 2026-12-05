package io.github.tks18.pfetl.household.feature.categories.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.accounts.data.SqlDelightAccountGroupRepository
import io.github.tks18.pfetl.household.feature.accounts.data.SqlDelightAccountRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroup
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLifecycle
import io.github.tks18.pfetl.household.feature.categories.application.ArchiveCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.CreateCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.CreateIncomeCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.MoveCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.RenameCategoryUseCase
import io.github.tks18.pfetl.household.feature.categories.application.ReorderCategoriesUseCase
import io.github.tks18.pfetl.household.feature.categories.application.SetCategoryVisibilityUseCase
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryRepository
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryLifecycle
import io.github.tks18.pfetl.household.feature.currency.data.SqlDelightCurrencyRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.transactions.data.SqlDelightTransactionRepository
import io.github.tks18.pfetl.household.foundation.concurrency.StandardAppDispatchers
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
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

class JvmCategoryPersistenceTest {
    private val testDispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )

    @Test
    fun income_root_and_child_crud_visibility_archive_and_guards() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupCategoryEnv(driver)

                val salary =
                    assertIs<AppResult.Success<Category>>(
                        env.createIncome(name = "Salary", sortOrder = 0),
                    ).value
                val bonus =
                    assertIs<AppResult.Success<Category>>(
                        env.createIncome(name = "Bonus", parentId = salary.id, sortOrder = 1),
                    ).value

                // Child of child rejected
                val grandchildAttempt = env.createIncome(name = "Spot Bonus", parentId = bonus.id)
                assertIs<AppError.Validation>(assertIs<AppResult.Failure>(grandchildAttempt).error)

                // Self parent rejected
                val selfMove = env.move(salary.id, targetParentId = salary.id)
                assertIs<AppError.Validation>(assertIs<AppResult.Failure>(selfMove).error)

                // Blank name rejected
                val blankRename = env.rename(bonus.id, "   ")
                assertIs<AppError.Validation>(assertIs<AppResult.Failure>(blankRename).error)

                // Cross-kind parent rejected once EXPENSE fixture row exists
                val expenseRoot =
                    Category(
                        id = CategoryId.fromTrusted("51000000-0000-0000-0000-000000000001"),
                        kind = CategoryKind.EXPENSE,
                        name = "Food",
                        parentId = null,
                        sortOrder = 0,
                        lifecycle = CategoryLifecycle.ACTIVE,
                        visibleInSelectors = true,
                        createdAt = EpochMillis(500L),
                        updatedAt = EpochMillis(500L),
                    )
                assertIs<AppResult.Success<Unit>>(env.repo.insert(expenseRoot))
                val crossKindCreate = env.createIncome(name = "Refund", parentId = expenseRoot.id)
                assertIs<AppError.Validation>(assertIs<AppResult.Failure>(crossKindCreate).error)
                val crossKindMove = env.move(bonus.id, targetParentId = expenseRoot.id)
                assertIs<AppError.Validation>(assertIs<AppResult.Failure>(crossKindMove).error)

                // Rename preserves ID, parent, visibility, lifecycle
                env.clock.nowMillis = EpochMillis(2_000L)
                val renamedBonus = assertIs<AppResult.Success<Category>>(env.rename(bonus.id, "Year-End Bonus")).value
                assertEquals(bonus.id, renamedBonus.id)
                assertEquals(salary.id, renamedBonus.parentId)

                // Hide from selectors -> excluded from selector queries, still readable by ID & active list
                env.clock.nowMillis = EpochMillis(3_000L)
                val hiddenBonus =
                    assertIs<AppResult.Success<Category>>(env.setVisibility(bonus.id, false)).value
                assertFalse(hiddenBonus.visibleInSelectors)
                assertEquals(
                    hiddenBonus,
                    assertIs<AppResult.Success<Category?>>(env.repo.get(bonus.id)).value,
                )
                assertEquals(
                    emptyList(),
                    assertIs<AppResult.Success<List<Category>>>(env.repo.listSelectableChildren(salary.id)).value,
                )
                assertEquals(
                    listOf(hiddenBonus),
                    assertIs<AppResult.Success<List<Category>>>(env.repo.listChildren(salary.id)).value,
                )

                // Archive -> omitted from active/selector queries, readable via get(id) and includeArchived
                env.clock.nowMillis = EpochMillis(4_000L)
                val archivedBonus = assertIs<AppResult.Success<Category>>(env.archive(bonus.id)).value
                assertEquals(bonus.id, archivedBonus.id)
                assertEquals(CategoryLifecycle.ARCHIVED, archivedBonus.lifecycle)
                assertEquals(
                    archivedBonus,
                    assertIs<AppResult.Success<Category?>>(env.repo.get(bonus.id)).value,
                )
                assertEquals(
                    emptyList(),
                    assertIs<AppResult.Success<List<Category>>>(env.repo.listChildren(salary.id)).value,
                )
                assertEquals(
                    listOf(archivedBonus),
                    assertIs<AppResult.Success<List<Category>>>(
                        env.repo.listChildren(salary.id, includeArchived = true),
                    ).value,
                )

                // Referenced category has no hard delete path & SQLite FK prevents deleting parent
                assertTrue(assertIs<AppResult.Success<Boolean>>(env.repo.isReferenced(salary.id)).value)
                assertFalse(
                    CategoryRepository::class.java.declaredMethods.any { method ->
                        val lower = method.name.lowercase()
                        lower.contains("delete") || lower.contains("remove") || lower.contains("purge")
                    },
                )
                val fkEx =
                    assertFailsWith<SQLException> {
                        driver.execute(
                            null,
                            "DELETE FROM category WHERE category_id = '${salary.id.value}';",
                            0,
                        )
                    }
                assertTrue(fkEx.message.orEmpty().contains("FOREIGN KEY", ignoreCase = true))
            }
        }
    }

    @Test
    fun roots_and_children_ordered_by_sort_then_stable_id_and_reordered() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env =
                    setupCategoryEnv(
                        driver = driver,
                        ids =
                            listOf(
                                "52000000-0000-0000-0000-00000000000b",
                                "52000000-0000-0000-0000-00000000000a",
                                "52000000-0000-0000-0000-000000000001",
                                "52000000-0000-0000-0000-00000000000d",
                                "52000000-0000-0000-0000-00000000000c",
                                "52000000-0000-0000-0000-000000000002",
                            ),
                    )
                val rootB = assertIs<AppResult.Success<Category>>(env.createIncome(name = "Alpha", sortOrder = 5)).value
                val rootA = assertIs<AppResult.Success<Category>>(env.createIncome(name = "Zebra", sortOrder = 5)).value
                val root1 = assertIs<AppResult.Success<Category>>(env.createIncome(name = "Core", sortOrder = 1)).value

                val roots =
                    assertIs<AppResult.Success<List<Category>>>(env.repo.listRoots(CategoryKind.INCOME)).value
                assertEquals(listOf(root1.id, rootA.id, rootB.id), roots.map { it.id })

                val childD =
                    assertIs<AppResult.Success<Category>>(
                        env.createIncome(name = "Alpha Child", parentId = root1.id, sortOrder = 3),
                    ).value
                val childC =
                    assertIs<AppResult.Success<Category>>(
                        env.createIncome(name = "Zebra Child", parentId = root1.id, sortOrder = 3),
                    ).value
                val child2 =
                    assertIs<AppResult.Success<Category>>(
                        env.createIncome(name = "First Child", parentId = root1.id, sortOrder = 0),
                    ).value

                val children =
                    assertIs<AppResult.Success<List<Category>>>(env.repo.listChildren(root1.id)).value
                assertEquals(listOf(child2.id, childC.id, childD.id), children.map { it.id })

                assertIs<AppResult.Success<Unit>>(env.reorder(listOf(childD.id, child2.id, childC.id)))
                val reordered =
                    assertIs<AppResult.Success<List<Category>>>(env.repo.listChildren(root1.id)).value
                assertEquals(listOf(childD.id, child2.id, childC.id), reordered.map { it.id })
            }
        }
    }

    @Test
    fun corrupt_db_row_and_sql_constraints_fail_visibly() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupCategoryEnv(driver)

                val checkEx =
                    assertFailsWith<SQLException> {
                        driver.execute(
                            null,
                            """
                            INSERT INTO category(
                                category_id, kind, name, normalized_name, parent_category_id,
                                sort_order, lifecycle, visible_in_selectors,
                                created_at_epoch_ms, updated_at_epoch_ms
                            ) VALUES (
                                '53000000-0000-0000-0000-000000000001', 'INCOME', 'Self', 'self',
                                '53000000-0000-0000-0000-000000000001', 0, 'ACTIVE', 1, 1000, 1000
                            );
                            """.trimIndent(),
                            0,
                        )
                    }
                assertTrue(checkEx.message.orEmpty().contains("CHECK", ignoreCase = true))

                val badKindId = CategoryId.fromTrusted("53000000-0000-0000-0000-000000000002")
                driver.execute(null, "PRAGMA ignore_check_constraints = ON;", 0)
                driver.execute(
                    null,
                    """
                    INSERT INTO category(
                        category_id, kind, name, normalized_name, parent_category_id,
                        sort_order, lifecycle, visible_in_selectors,
                        created_at_epoch_ms, updated_at_epoch_ms
                    ) VALUES (
                        '${badKindId.value}', 'TRANSFER', 'Corrupt', 'corrupt',
                        NULL, 0, 'ACTIVE', 1, 1000, 1000
                    );
                    """.trimIndent(),
                    0,
                )
                driver.execute(null, "PRAGMA ignore_check_constraints = OFF;", 0)

                val err =
                    assertIs<AppError.StorageFailure>(
                        assertIs<AppResult.Failure>(env.repo.get(badKindId)).error,
                    )
                assertTrue(err.message.contains("Unsupported CategoryKind"))
            }
        }
    }

    @Test
    fun query_plan_uses_category_indexes_without_temp_btree() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupCategoryEnv(driver)
                for (r in 1..20) {
                    val root =
                        assertIs<AppResult.Success<Category>>(
                            env.createIncome(name = "Root $r", sortOrder = r),
                        ).value
                    for (c in 1..10) {
                        assertIs<AppResult.Success<Category>>(
                            env.createIncome(name = "Child $r-$c", parentId = root.id, sortOrder = c),
                        )
                    }
                }

                val rootPlan =
                    explainQueryPlan(
                        driver,
                        """
                        SELECT category_id
                        FROM category
                        WHERE kind = 'INCOME'
                          AND lifecycle = 'ACTIVE'
                          AND parent_category_id IS NULL
                          AND visible_in_selectors = 1
                        ORDER BY sort_order ASC, category_id ASC;
                        """.trimIndent(),
                    )
                assertTrue(
                    rootPlan.any { it.contains("idx_category_kind_lifecycle_parent_sort") },
                    "Expected idx_category_kind_lifecycle_parent_sort for root query, got: $rootPlan",
                )
                assertFalse(rootPlan.any { it.contains("TEMP B-TREE", ignoreCase = true) })

                val childPlan =
                    explainQueryPlan(
                        driver,
                        """
                        SELECT category_id
                        FROM category
                        WHERE parent_category_id = '50000000-0000-0000-0000-000000000001'
                          AND lifecycle = 'ACTIVE'
                        ORDER BY sort_order ASC, category_id ASC;
                        """.trimIndent(),
                    )
                assertTrue(
                    childPlan.any { it.contains("idx_category_parent_sort") },
                    "Expected idx_category_parent_sort for child query, got: $childPlan",
                )
                assertFalse(childPlan.any { it.contains("TEMP B-TREE", ignoreCase = true) })
            }
        }
    }

    @Test
    fun fresh_schema_matches_migrated_schema() {
        val tempDir = Files.createTempDirectory("pfetl-phase24-mig-").toFile()
        try {
            val freshFile = File(tempDir, "fresh.db")
            val migratedFile = File(tempDir, "migrated.db")
            val v9MigratedFile = File(tempDir, "v9migrated.db")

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

            assertEquals(
                readTableColumns(freshFile, "category"),
                readTableColumns(migratedFile, "category"),
            )
            assertEquals(
                readTableIndexes(freshFile, "category"),
                readTableIndexes(migratedFile, "category"),
            )
            for (indexName in listOf("idx_category_kind_lifecycle_parent_sort", "idx_category_parent_sort")) {
                assertEquals(
                    readIndexColumns(freshFile, indexName),
                    readIndexColumns(migratedFile, indexName),
                    "Index columns differed for $indexName",
                )
            }

            // Verify explicit v9 -> v10 migration preserves existing v9 financial data cleanly
            runBlocking {
                openFileDriver(v9MigratedFile).use { driver ->
                    driver.execute(
                        null,
                        "CREATE TABLE household_platform_probe(" +
                            "probe_id TEXT NOT NULL PRIMARY KEY, text_value TEXT NOT NULL);",
                        0,
                    )
                    HouseholdDatabase.Schema.migrate(driver, 1L, 9L)

                    val clock = MutableFakeClock(EpochMillis(1_000L))
                    val currencyRepo = SqlDelightCurrencyRepository(driver, testDispatchers, clock)
                    val groupRepo = SqlDelightAccountGroupRepository(driver, testDispatchers)
                    val accountRepo = SqlDelightAccountRepository(driver, testDispatchers)
                    val txRepo = SqlDelightTransactionRepository(driver, testDispatchers)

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
                    val group =
                        AccountGroup(
                            id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001"),
                            name = "Cash",
                            sortOrder = 0,
                            lifecycle = AccountGroupLifecycle.ACTIVE,
                            createdAt = EpochMillis(500L),
                            updatedAt = EpochMillis(500L),
                        )
                    val account =
                        Account(
                            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001"),
                            name = "Wallet",
                            groupId = group.id,
                            currencyId = inr.id,
                            classification = AccountClassification.ASSET,
                            behavior = AccountBehavior.STANDARD,
                            sortOrder = 0,
                            lifecycle = AccountLifecycle.ACTIVE,
                            visibleInSelectors = true,
                            includeInTotals = true,
                            createdAt = EpochMillis(500L),
                            updatedAt = EpochMillis(500L),
                        )
                    assertIs<AppResult.Success<Unit>>(currencyRepo.insert(inr))
                    assertIs<AppResult.Success<Unit>>(groupRepo.insert(group))
                    assertIs<AppResult.Success<Unit>>(accountRepo.insert(account))
                    // Seed v9 opening-balance row using the v9 10-column schema before migrating to v12
                    driver.execute(
                        null,
                        """
                        INSERT INTO transaction_record(
                            transaction_id,
                            kind,
                            financial_date,
                            occurred_at_epoch_ms,
                            account_id,
                            currency_id,
                            entered_minor_units,
                            account_delta_minor,
                            created_at_epoch_ms,
                            updated_at_epoch_ms
                        ) VALUES (
                            '40000000-0000-0000-0000-000000000001',
                            'OPENING_BALANCE',
                            '2025-01-01',
                            NULL,
                            '${account.id.value}',
                            '${inr.id.value}',
                            10000,
                            10000,
                            1000,
                            1000
                        );
                        """.trimIndent(),
                        0,
                    )

                    HouseholdDatabase.Schema.migrate(driver, 9L, HouseholdDatabase.Schema.version)
                    assertEquals(
                        10_000L,
                        assertIs<AppResult.Success<Long>>(
                            txRepo.selectRawBalanceMinorForAccount(account.id, null),
                        ).value,
                    )
                }
            }
            assertEquals(
                readTableColumns(freshFile, "category"),
                readTableColumns(v9MigratedFile, "category"),
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun phase_24_manual_proof_and_read_only_enforcement() {
        runBlocking {
            val tempDir = Files.createTempDirectory("pfetl-phase24-ro-").toFile()
            try {
                val householdFile = File(tempDir, DatabaseFileNames.HOUSEHOLD_DB)
                lateinit var salary: Category
                lateinit var bonus: Category

                openFileDriver(householdFile).use { rwDriver ->
                    val env = setupCategoryEnv(rwDriver)

                    // 1. Create two INCOME roots
                    salary =
                        assertIs<AppResult.Success<Category>>(
                            env.createIncome(name = "Salary", sortOrder = 0),
                        ).value
                    assertIs<AppResult.Success<Category>>(env.createIncome(name = "Investments", sortOrder = 1))

                    // 2. Create child under root
                    val createdBonus =
                        assertIs<AppResult.Success<Category>>(
                            env.createIncome(name = "Bonus", parentId = salary.id, sortOrder = 0),
                        ).value

                    // 3. Rename child and verify ID unchanged
                    env.clock.nowMillis = EpochMillis(2_000L)
                    val renamedBonus =
                        assertIs<AppResult.Success<Category>>(env.rename(createdBonus.id, "Annual Bonus")).value
                    assertEquals(createdBonus.id, renamedBonus.id)

                    // 4. Hide from selectors and verify direct get(id) still works
                    env.clock.nowMillis = EpochMillis(3_000L)
                    val hiddenBonus =
                        assertIs<AppResult.Success<Category>>(env.setVisibility(renamedBonus.id, false)).value
                    assertFalse(hiddenBonus.visibleInSelectors)
                    assertEquals(
                        hiddenBonus,
                        assertIs<AppResult.Success<Category?>>(env.repo.get(hiddenBonus.id)).value,
                    )

                    // 5. Archive and verify history read still works
                    env.clock.nowMillis = EpochMillis(4_000L)
                    bonus = assertIs<AppResult.Success<Category>>(env.archive(hiddenBonus.id)).value
                    assertEquals(CategoryLifecycle.ARCHIVED, bonus.lifecycle)
                    assertEquals(bonus, assertIs<AppResult.Success<Category?>>(env.repo.get(bonus.id)).value)

                    // 6. Attempt child-under-child and prove rejection
                    val activeChild =
                        assertIs<AppResult.Success<Category>>(
                            env.createIncome(name = "Base Pay", parentId = salary.id, sortOrder = 1),
                        ).value
                    val grandchild = env.createIncome(name = "Shift Allowance", parentId = activeChild.id)
                    val grandchildErr = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(grandchild).error)
                    assertEquals(ValidationReason.INVALID_STATE, grandchildErr.reason)
                }

                // Read-only desktop session reads historical archived row and blocks writes
                val roFactory = JvmReadOnlyDatabaseDriverFactory()
                val session =
                    assertIs<AppResult.Success<CategoryReadSession>>(
                        openCategoryReadSession(
                            driverFactory = roFactory,
                            databasePath = householdFile.absolutePath,
                            dispatchers = testDispatchers,
                        ),
                    ).value
                session.use {
                    assertEquals(bonus, assertIs<AppResult.Success<Category?>>(it.categories.get(bonus.id)).value)
                    val activeRoots =
                        assertIs<AppResult.Success<List<Category>>>(
                            it.categories.listRoots(CategoryKind.INCOME),
                        ).value
                    assertEquals(2, activeRoots.size)
                }

                val rawRoDriver =
                    assertIs<AppResult.Success<SqlDriver>>(
                        roFactory.openReadOnlyDriver(DatabaseKind.HOUSEHOLD, householdFile.absolutePath),
                    ).value
                rawRoDriver.use { driver ->
                    val roWriter = SqlDelightCategoryRepository(driver, testDispatchers)
                    val writeAttempt = roWriter.rename(salary.id, "Blocked", EpochMillis(5_000L))
                    assertIs<AppError.ReadOnlyViolation>(assertIs<AppResult.Failure>(writeAttempt).error)
                }
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    @Test
    fun expense_root_child_cross_kind_immutability_and_normalization_persisted() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupCategoryEnv(driver)

                val salary =
                    assertIs<AppResult.Success<Category>>(
                        env.create(kind = CategoryKind.INCOME, name = "Salary", sortOrder = 0),
                    ).value
                val bonus =
                    assertIs<AppResult.Success<Category>>(
                        env.create(kind = CategoryKind.INCOME, name = "Bonus", parentId = salary.id),
                    ).value

                val food =
                    assertIs<AppResult.Success<Category>>(
                        env.create(kind = CategoryKind.EXPENSE, name = "  Food   &  Drink ", sortOrder = 0),
                    ).value
                assertEquals("Food & Drink", food.name)
                assertEquals(CategoryKind.EXPENSE, food.kind)

                val dining =
                    assertIs<AppResult.Success<Category>>(
                        env.create(
                            kind = CategoryKind.EXPENSE,
                            name = "Dining",
                            parentId = food.id,
                            sortOrder = 0,
                        ),
                    ).value
                assertEquals(CategoryKind.EXPENSE, dining.kind)
                assertEquals(food.id, dining.parentId)

                // Cross-kind parent rejected in both directions
                assertIs<AppError.Validation>(
                    assertIs<AppResult.Failure>(
                        env.create(kind = CategoryKind.EXPENSE, name = "Tax", parentId = salary.id),
                    ).error,
                )
                assertIs<AppError.Validation>(
                    assertIs<AppResult.Failure>(
                        env.create(kind = CategoryKind.INCOME, name = "Cashback", parentId = food.id),
                    ).error,
                )
                assertIs<AppError.Validation>(
                    assertIs<AppResult.Failure>(env.move(dining.id, targetParentId = salary.id)).error,
                )
                assertIs<AppError.Validation>(
                    assertIs<AppResult.Failure>(env.move(bonus.id, targetParentId = food.id)).error,
                )

                // Re-inserting existing persisted ID with flipped kind rejected; kind stays EXPENSE
                val conflictErr =
                    assertIs<AppError.Conflict>(
                        assertIs<AppResult.Failure>(env.repo.insert(food.copy(kind = CategoryKind.INCOME))).error,
                    )
                assertEquals("duplicate_category_id", conflictErr.reason)
                assertEquals(
                    CategoryKind.EXPENSE,
                    assertIs<AppResult.Success<Category?>>(env.repo.get(food.id)).value?.kind,
                )

                // Same visible name allowed across INCOME and EXPENSE; normalized duplicates blocked within kind
                val expenseBonus =
                    assertIs<AppResult.Success<Category>>(
                        env.create(kind = CategoryKind.EXPENSE, name = "Bonus", parentId = food.id),
                    ).value
                assertEquals(CategoryKind.EXPENSE, expenseBonus.kind)
                val normalizedDuplicate =
                    env.create(kind = CategoryKind.EXPENSE, name = "  dining ", parentId = food.id)
                assertIs<AppError.Conflict>(assertIs<AppResult.Failure>(normalizedDuplicate).error)

                // Selector isolation: INCOME never sees EXPENSE and vice versa
                assertEquals(
                    listOf(salary.id),
                    assertIs<AppResult.Success<List<Category>>>(env.repo.listRoots(CategoryKind.INCOME))
                        .value
                        .map { it.id },
                )
                assertEquals(
                    listOf(food.id),
                    assertIs<AppResult.Success<List<Category>>>(env.repo.listRoots(CategoryKind.EXPENSE))
                        .value
                        .map { it.id },
                )
            }
        }
    }

    @Test
    fun expense_query_plan_uses_category_indexes_without_temp_btree() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupCategoryEnv(driver)
                for (r in 1..20) {
                    val root =
                        assertIs<AppResult.Success<Category>>(
                            env.create(kind = CategoryKind.EXPENSE, name = "Expense Root $r", sortOrder = r),
                        ).value
                    for (c in 1..10) {
                        assertIs<AppResult.Success<Category>>(
                            env.create(
                                kind = CategoryKind.EXPENSE,
                                name = "Expense Child $r-$c",
                                parentId = root.id,
                                sortOrder = c,
                            ),
                        )
                    }
                }

                val rootPlan =
                    explainQueryPlan(
                        driver,
                        """
                        SELECT category_id
                        FROM category
                        WHERE kind = 'EXPENSE'
                          AND lifecycle = 'ACTIVE'
                          AND parent_category_id IS NULL
                          AND visible_in_selectors = 1
                        ORDER BY sort_order ASC, category_id ASC;
                        """.trimIndent(),
                    )
                assertTrue(
                    rootPlan.any { it.contains("idx_category_kind_lifecycle_parent_sort") },
                    "Expected idx_category_kind_lifecycle_parent_sort for EXPENSE root query, got: $rootPlan",
                )
                assertFalse(rootPlan.any { it.contains("TEMP B-TREE", ignoreCase = true) })

                val childPlan =
                    explainQueryPlan(
                        driver,
                        """
                        SELECT category_id
                        FROM category
                        WHERE parent_category_id = '50000000-0000-0000-0000-000000000001'
                          AND lifecycle = 'ACTIVE'
                          AND visible_in_selectors = 1
                        ORDER BY sort_order ASC, category_id ASC;
                        """.trimIndent(),
                    )
                assertTrue(
                    childPlan.any { it.contains("idx_category_parent_sort") },
                    "Expected idx_category_parent_sort for EXPENSE child query, got: $childPlan",
                )
                assertFalse(childPlan.any { it.contains("TEMP B-TREE", ignoreCase = true) })
            }
        }
    }

    @Test
    fun phase_25_manual_proof_and_read_only_expense_isolation() {
        runBlocking {
            val tempDir = Files.createTempDirectory("pfetl-phase25-ro-").toFile()
            try {
                val householdFile = File(tempDir, DatabaseFileNames.HOUSEHOLD_DB)
                lateinit var salary: Category
                lateinit var food: Category
                lateinit var archivedDining: Category

                openFileDriver(householdFile).use { rwDriver ->
                    val env = setupCategoryEnv(rwDriver)

                    // Create synthetic roots: Income -> Salary; Expense -> Food -> Dining
                    salary =
                        assertIs<AppResult.Success<Category>>(
                            env.create(kind = CategoryKind.INCOME, name = "Salary", sortOrder = 0),
                        ).value
                    food =
                        assertIs<AppResult.Success<Category>>(
                            env.create(kind = CategoryKind.EXPENSE, name = "Food", sortOrder = 0),
                        ).value
                    val dining =
                        assertIs<AppResult.Success<Category>>(
                            env.create(
                                kind = CategoryKind.EXPENSE,
                                name = "Dining",
                                parentId = food.id,
                                sortOrder = 0,
                            ),
                        ).value

                    // Verify selector isolation
                    assertEquals(
                        listOf(salary.id),
                        assertIs<AppResult.Success<List<Category>>>(
                            env.repo.listSelectableRoots(CategoryKind.INCOME),
                        ).value.map { it.id },
                    )
                    assertEquals(
                        listOf(food.id),
                        assertIs<AppResult.Success<List<Category>>>(
                            env.repo.listSelectableRoots(CategoryKind.EXPENSE),
                        ).value.map { it.id },
                    )

                    // Cross-kind re-parent fails
                    assertIs<AppError.Validation>(
                        assertIs<AppResult.Failure>(env.move(dining.id, targetParentId = salary.id)).error,
                    )

                    // Archive Dining removes from default selection while get(DiningId) still resolves
                    env.clock.nowMillis = EpochMillis(2_000L)
                    archivedDining = assertIs<AppResult.Success<Category>>(env.archive(dining.id)).value
                    assertEquals(
                        emptyList(),
                        assertIs<AppResult.Success<List<Category>>>(
                            env.repo.listSelectableChildren(food.id),
                        ).value,
                    )
                    assertEquals(
                        emptyList(),
                        assertIs<AppResult.Success<List<Category>>>(env.repo.listChildren(food.id)).value,
                    )
                    assertEquals(
                        archivedDining,
                        assertIs<AppResult.Success<Category?>>(env.repo.get(dining.id)).value,
                    )
                }

                // Read-only session honors isolation and blocks writes
                val roFactory = JvmReadOnlyDatabaseDriverFactory()
                val session =
                    assertIs<AppResult.Success<CategoryReadSession>>(
                        openCategoryReadSession(
                            driverFactory = roFactory,
                            databasePath = householdFile.absolutePath,
                            dispatchers = testDispatchers,
                        ),
                    ).value
                session.use {
                    assertEquals(
                        listOf(salary.id),
                        assertIs<AppResult.Success<List<Category>>>(
                            it.categories.listSelectableRoots(CategoryKind.INCOME),
                        ).value.map { row -> row.id },
                    )
                    assertEquals(
                        listOf(food.id),
                        assertIs<AppResult.Success<List<Category>>>(
                            it.categories.listSelectableRoots(CategoryKind.EXPENSE),
                        ).value.map { row -> row.id },
                    )
                    assertEquals(
                        archivedDining,
                        assertIs<AppResult.Success<Category?>>(it.categories.get(archivedDining.id)).value,
                    )
                }

                val rawRoDriver =
                    assertIs<AppResult.Success<SqlDriver>>(
                        roFactory.openReadOnlyDriver(DatabaseKind.HOUSEHOLD, householdFile.absolutePath),
                    ).value
                rawRoDriver.use { driver ->
                    val roWriter = SqlDelightCategoryRepository(driver, testDispatchers)
                    val writeAttempt = roWriter.rename(food.id, "Blocked", EpochMillis(3_000L))
                    assertIs<AppError.ReadOnlyViolation>(assertIs<AppResult.Failure>(writeAttempt).error)
                }
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    private fun setupCategoryEnv(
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
                    "50000000-0000-0000-0000-${(seq++).toString().padStart(12, '0')}"
                }
            }
        val repo = SqlDelightCategoryRepository(driver, testDispatchers)
        return PersistenceEnv(
            clock = clock,
            repo = repo,
            create = CreateCategoryUseCase(repo, idGen, clock),
            createIncome = CreateIncomeCategoryUseCase(repo, idGen, clock),
            rename = RenameCategoryUseCase(repo, clock),
            move = MoveCategoryUseCase(repo, clock),
            reorder = ReorderCategoriesUseCase(repo, clock),
            setVisibility = SetCategoryVisibilityUseCase(repo, clock),
            archive = ArchiveCategoryUseCase(repo, clock),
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
        val repo: SqlDelightCategoryRepository,
        val create: CreateCategoryUseCase,
        val createIncome: CreateIncomeCategoryUseCase,
        val rename: RenameCategoryUseCase,
        val move: MoveCategoryUseCase,
        val reorder: ReorderCategoriesUseCase,
        val setVisibility: SetCategoryVisibilityUseCase,
        val archive: ArchiveCategoryUseCase,
    )

    private class MutableFakeClock(
        var nowMillis: EpochMillis,
    ) : HouseholdClock {
        override fun now(): EpochMillis = nowMillis

        override fun today(): HouseholdDate = HouseholdDate(2025, 1, 1)

        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
    }
}
