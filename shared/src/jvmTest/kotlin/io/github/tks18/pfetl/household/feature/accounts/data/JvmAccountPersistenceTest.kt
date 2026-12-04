package io.github.tks18.pfetl.household.feature.accounts.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.accounts.application.CreateAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.MoveAccountToGroupUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.RenameAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.ReorderAccountsUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountOrderUpdate
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroup
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLedgerProjection
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLedgerSemantics
import io.github.tks18.pfetl.household.feature.currency.data.SqlDelightCurrencyRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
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
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JvmAccountPersistenceTest {
    private val testDispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )

    private val cashGroup =
        AccountGroup(
            id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001"),
            name = "Cash",
            sortOrder = 0,
            lifecycle = AccountGroupLifecycle.ACTIVE,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val bankGroup =
        AccountGroup(
            id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000002"),
            name = "Bank Accounts",
            sortOrder = 1,
            lifecycle = AccountGroupLifecycle.ACTIVE,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val cardsGroup =
        AccountGroup(
            id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000003"),
            name = "Credit Cards",
            sortOrder = 2,
            lifecycle = AccountGroupLifecycle.ACTIVE,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val archivedGroup =
        AccountGroup(
            id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000004"),
            name = "Archived Group",
            sortOrder = 3,
            lifecycle = AccountGroupLifecycle.ARCHIVED,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(600L),
        )

    private val inr =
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
    private val usd =
        Currency(
            id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002"),
            code = CurrencyCode.fromTrusted("USD"),
            name = "US Dollar",
            symbol = "$",
            decimalScale = 2,
            symbolPosition = SymbolPosition.BEFORE,
            lifecycle = CurrencyLifecycle.ACTIVE,
            sortOrder = 2,
        )
    private val archivedEur =
        Currency(
            id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000003"),
            code = CurrencyCode.fromTrusted("EUR"),
            name = "Euro",
            symbol = "€",
            decimalScale = 2,
            symbolPosition = SymbolPosition.BEFORE,
            lifecycle = CurrencyLifecycle.ARCHIVED,
            sortOrder = 3,
        )

    @Test
    fun asset_standard_account_created() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)
                val created =
                    assertIs<AppResult.Success<Account>>(
                        env.create(
                            name = "Household Cash",
                            groupId = cashGroup.id,
                            currencyId = inr.id,
                            classification = AccountClassification.ASSET,
                            behavior = AccountBehavior.STANDARD,
                            sortOrder = 0,
                        ),
                    ).value
                assertEquals(AccountClassification.ASSET, created.classification)
                assertEquals(AccountBehavior.STANDARD, created.behavior)
                assertEquals(created, assertIs<AppResult.Success<Account?>>(env.accountRepo.get(created.id)).value)
            }
        }
    }

    @Test
    fun liability_standard_account_created() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)
                val created =
                    assertIs<AppResult.Success<Account>>(
                        env.create(
                            name = "Education Loan",
                            groupId = bankGroup.id,
                            currencyId = inr.id,
                            classification = AccountClassification.LIABILITY,
                            behavior = AccountBehavior.STANDARD,
                            sortOrder = 0,
                        ),
                    ).value
                assertEquals(AccountClassification.LIABILITY, created.classification)
                assertEquals(AccountBehavior.STANDARD, created.behavior)
                assertEquals(created, assertIs<AppResult.Success<Account?>>(env.accountRepo.get(created.id)).value)
            }
        }
    }

    @Test
    fun liability_credit_card_account_created() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)
                val created =
                    assertIs<AppResult.Success<Account>>(
                        env.create(
                            name = "Sapphire Credit Card",
                            groupId = cardsGroup.id,
                            currencyId = usd.id,
                            classification = AccountClassification.LIABILITY,
                            behavior = AccountBehavior.CREDIT_CARD,
                            sortOrder = 0,
                        ),
                    ).value
                assertEquals(AccountClassification.LIABILITY, created.classification)
                assertEquals(AccountBehavior.CREDIT_CARD, created.behavior)
                assertEquals(created, assertIs<AppResult.Success<Account?>>(env.accountRepo.get(created.id)).value)
            }
        }
    }

    @Test
    fun asset_debit_card_account_created() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)
                val created =
                    assertIs<AppResult.Success<Account>>(
                        env.create(
                            name = "Checking Debit Card",
                            groupId = bankGroup.id,
                            currencyId = inr.id,
                            classification = AccountClassification.ASSET,
                            behavior = AccountBehavior.DEBIT_CARD,
                            sortOrder = 0,
                        ),
                    ).value
                assertEquals(AccountClassification.ASSET, created.classification)
                assertEquals(AccountBehavior.DEBIT_CARD, created.behavior)
                assertEquals(created, assertIs<AppResult.Success<Account?>>(env.accountRepo.get(created.id)).value)
            }
        }
    }

    @Test
    fun asset_credit_card_rejected() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)
                val result =
                    env.create(
                        name = "Invalid Asset Card",
                        groupId = cardsGroup.id,
                        currencyId = inr.id,
                        classification = AccountClassification.ASSET,
                        behavior = AccountBehavior.CREDIT_CARD,
                    )
                val error = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
                assertEquals(ValidationReason.INVALID_STATE, error.reason)
                assertEquals(emptyList(), assertIs<AppResult.Success<List<Account>>>(env.accountRepo.listAll()).value)

                val sqlEx =
                    assertFailsWith<SQLException> {
                        insertRawAccountRow(
                            driver = driver,
                            accountId = "30000000-0000-0000-0000-000000000901",
                            groupId = cardsGroup.id.value,
                            currencyId = inr.id.value,
                            classification = "ASSET",
                            behavior = "CREDIT_CARD",
                        )
                    }
                assertTrue(sqlEx.message.orEmpty().contains("CHECK", ignoreCase = true))
            }
        }
    }

    @Test
    fun liability_debit_card_rejected() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)
                val result =
                    env.create(
                        name = "Invalid Liability Debit",
                        groupId = bankGroup.id,
                        currencyId = usd.id,
                        classification = AccountClassification.LIABILITY,
                        behavior = AccountBehavior.DEBIT_CARD,
                    )
                val error = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
                assertEquals(ValidationReason.INVALID_STATE, error.reason)
                assertEquals(emptyList(), assertIs<AppResult.Success<List<Account>>>(env.accountRepo.listAll()).value)

                val sqlEx =
                    assertFailsWith<SQLException> {
                        insertRawAccountRow(
                            driver = driver,
                            accountId = "30000000-0000-0000-0000-000000000902",
                            groupId = bankGroup.id.value,
                            currencyId = usd.id.value,
                            classification = "LIABILITY",
                            behavior = "DEBIT_CARD",
                        )
                    }
                assertTrue(sqlEx.message.orEmpty().contains("CHECK", ignoreCase = true))
            }
        }
    }

    @Test
    fun group_name_does_not_infer_classification() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)
                val assetInCardsGroup =
                    assertIs<AppResult.Success<Account>>(
                        env.create(
                            name = "Wallet Inside Cards Group",
                            groupId = cardsGroup.id,
                            currencyId = inr.id,
                            classification = AccountClassification.ASSET,
                            behavior = AccountBehavior.STANDARD,
                        ),
                    ).value
                val liabilityInCashGroup =
                    assertIs<AppResult.Success<Account>>(
                        env.create(
                            name = "IOU Inside Cash Group",
                            groupId = cashGroup.id,
                            currencyId = inr.id,
                            classification = AccountClassification.LIABILITY,
                            behavior = AccountBehavior.STANDARD,
                        ),
                    ).value

                val fetchedAsset =
                    assertIs<AppResult.Success<Account?>>(env.accountRepo.get(assetInCardsGroup.id)).value
                val fetchedLiability =
                    assertIs<AppResult.Success<Account?>>(env.accountRepo.get(liabilityInCashGroup.id)).value

                assertEquals(cardsGroup.id, fetchedAsset?.groupId)
                assertEquals(AccountClassification.ASSET, fetchedAsset?.classification)
                assertEquals(AccountBehavior.STANDARD, fetchedAsset?.behavior)

                assertEquals(cashGroup.id, fetchedLiability?.groupId)
                assertEquals(AccountClassification.LIABILITY, fetchedLiability?.classification)
                assertEquals(AccountBehavior.STANDARD, fetchedLiability?.behavior)
            }
        }
    }

    @Test
    fun invalid_db_enum_fails_mapping() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)

                val badEnumId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000701")
                val badPairId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000702")

                driver.execute(null, "PRAGMA ignore_check_constraints = ON;", 0)
                insertRawAccountRow(
                    driver = driver,
                    accountId = badEnumId.value,
                    groupId = cashGroup.id.value,
                    currencyId = inr.id.value,
                    classification = "ASSET",
                    behavior = "CRYPTO_VAULT",
                )
                insertRawAccountRow(
                    driver = driver,
                    accountId = badPairId.value,
                    groupId = cardsGroup.id.value,
                    currencyId = inr.id.value,
                    classification = "ASSET",
                    behavior = "CREDIT_CARD",
                )
                driver.execute(null, "PRAGMA ignore_check_constraints = OFF;", 0)

                val badEnumRead = env.accountRepo.get(badEnumId)
                val badEnumError = assertIs<AppError.StorageFailure>(assertIs<AppResult.Failure>(badEnumRead).error)
                assertTrue(badEnumError.message.contains("Unsupported AccountBehavior"))

                val badPairRead = env.accountRepo.get(badPairId)
                val badPairError = assertIs<AppError.StorageFailure>(assertIs<AppResult.Failure>(badPairRead).error)
                assertTrue(badPairError.message.contains("incompatible"))
            }
        }
    }

    @Test
    fun account_crud_ordering_duplicate_names_and_atomic_reorder() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)

                assertIs<AppError.Validation>(
                    assertIs<AppResult.Failure>(
                        env.create(
                            name = "Blocked",
                            groupId = archivedGroup.id,
                            currencyId = inr.id,
                            classification = AccountClassification.ASSET,
                            behavior = AccountBehavior.STANDARD,
                        ),
                    ).error,
                )
                assertIs<AppError.Validation>(
                    assertIs<AppResult.Failure>(
                        env.create(
                            name = "Blocked",
                            groupId = cashGroup.id,
                            currencyId = archivedEur.id,
                            classification = AccountClassification.ASSET,
                            behavior = AccountBehavior.STANDARD,
                        ),
                    ).error,
                )

                val a1 =
                    assertIs<AppResult.Success<Account>>(
                        env.create(
                            name = "Main Card",
                            groupId = cardsGroup.id,
                            currencyId = inr.id,
                            classification = AccountClassification.LIABILITY,
                            behavior = AccountBehavior.CREDIT_CARD,
                            sortOrder = 1,
                        ),
                    ).value
                val a2 =
                    assertIs<AppResult.Success<Account>>(
                        env.create(
                            name = "Main Card",
                            groupId = cardsGroup.id,
                            currencyId = usd.id,
                            classification = AccountClassification.ASSET,
                            behavior = AccountBehavior.DEBIT_CARD,
                            sortOrder = 0,
                        ),
                    ).value
                val a3 =
                    assertIs<AppResult.Success<Account>>(
                        env.create(
                            name = "Alpha Wallet",
                            groupId = cashGroup.id,
                            currencyId = inr.id,
                            classification = AccountClassification.ASSET,
                            behavior = AccountBehavior.STANDARD,
                            sortOrder = 0,
                        ),
                    ).value

                assertEquals(a1.name, a2.name)
                assertNotEquals(a1.id, a2.id)

                val byCards =
                    assertIs<AppResult.Success<List<Account>>>(env.accountRepo.listByGroup(cardsGroup.id)).value
                assertEquals(listOf(a2, a1), byCards)
                assertEquals(
                    listOf(a3, a2, a1),
                    assertIs<AppResult.Success<List<Account>>>(env.accountRepo.listAll()).value,
                )

                env.clock.nowMillis = EpochMillis(2_000L)
                val renamed = assertIs<AppResult.Success<Account>>(env.rename(a1.id, "  Travel   Card ")).value
                assertEquals(a1.id, renamed.id)
                assertEquals(inr.id, renamed.currencyId)
                assertEquals(AccountClassification.LIABILITY, renamed.classification)
                assertEquals(AccountBehavior.CREDIT_CARD, renamed.behavior)
                assertEquals("Travel Card", renamed.name)

                env.clock.nowMillis = EpochMillis(3_000L)
                val moved = assertIs<AppResult.Success<Account>>(env.move(renamed.id, bankGroup.id)).value
                assertEquals(a1.id, moved.id)
                assertEquals(inr.id, moved.currencyId)
                assertEquals(bankGroup.id, moved.groupId)
                assertEquals(AccountClassification.LIABILITY, moved.classification)
                assertEquals(AccountBehavior.CREDIT_CARD, moved.behavior)
                assertEquals(
                    listOf(moved),
                    assertIs<AppResult.Success<List<Account>>>(env.accountRepo.listByGroup(bankGroup.id)).value,
                )

                val missingId = AccountId.fromTrusted("30000000-0000-0000-0000-000000009999")
                val failedReorder =
                    env.accountRepo.reorder(
                        updates =
                            listOf(
                                AccountOrderUpdate(a3.id, 10),
                                AccountOrderUpdate(missingId, 20),
                            ),
                        updatedAt = EpochMillis(4_000L),
                    )
                assertIs<AppError.NotFound>(assertIs<AppResult.Failure>(failedReorder).error)
                assertEquals(0, assertIs<AppResult.Success<Account?>>(env.accountRepo.get(a3.id)).value?.sortOrder)

                env.clock.nowMillis = EpochMillis(5_000L)
                assertIs<AppResult.Success<Unit>>(env.reorder(listOf(a1.id, a2.id, a3.id)))
                val reorderedAll = assertIs<AppResult.Success<List<Account>>>(env.accountRepo.listAll()).value
                assertEquals(listOf(a1.id, a2.id, a3.id), reorderedAll.map { it.id })
                assertEquals(listOf(inr.id, usd.id, inr.id), reorderedAll.map { it.currencyId })
                assertEquals(listOf(0, 1, 2), reorderedAll.map { it.sortOrder })

                assertNull(assertIs<AppResult.Success<Account?>>(env.accountRepo.get(missingId)).value)
            }
        }
    }

    @Test
    fun currency_fk_delete_restricted() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)
                val account =
                    Account(
                        id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000020"),
                        name = "Household Cash",
                        groupId = cashGroup.id,
                        currencyId = inr.id,
                        classification = AccountClassification.ASSET,
                        behavior = AccountBehavior.STANDARD,
                        sortOrder = 0,
                        createdAt = EpochMillis(1_000L),
                        updatedAt = EpochMillis(1_000L),
                    )
                assertIs<AppResult.Success<Unit>>(env.accountRepo.insert(account))

                val exception =
                    assertFailsWith<SQLException> {
                        driver.execute(
                            identifier = null,
                            sql = "DELETE FROM currency WHERE currency_id = ?;",
                            parameters = 1,
                        ) {
                            bindString(0, inr.id.value)
                        }
                    }
                assertTrue(
                    exception.message.orEmpty().contains("FOREIGN KEY", ignoreCase = true),
                    "Expected FOREIGN KEY restriction deleting referenced currency, got: ${exception.message}",
                )
            }
        }
    }

    @Test
    fun group_fk_delete_restricted() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                val env = setupSchemaAndUseCases(driver)
                val account =
                    Account(
                        id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000021"),
                        name = "Primary Bank",
                        groupId = bankGroup.id,
                        currencyId = usd.id,
                        classification = AccountClassification.ASSET,
                        behavior = AccountBehavior.STANDARD,
                        sortOrder = 0,
                        createdAt = EpochMillis(1_000L),
                        updatedAt = EpochMillis(1_000L),
                    )
                assertIs<AppResult.Success<Unit>>(env.accountRepo.insert(account))

                val exception =
                    assertFailsWith<SQLException> {
                        driver.execute(
                            identifier = null,
                            sql = "DELETE FROM account_group WHERE account_group_id = ?;",
                            parameters = 1,
                        ) {
                            bindString(0, bankGroup.id.value)
                        }
                    }
                assertTrue(
                    exception.message.orEmpty().contains("FOREIGN KEY", ignoreCase = true),
                    "Expected FOREIGN KEY restriction deleting referenced account_group, got: ${exception.message}",
                )
            }
        }
    }

    @Test
    fun query_plan_uses_group_sort_index_without_temp_sort() {
        openInMemoryDriver().use { driver ->
            HouseholdDatabase.Schema.create(driver)
            val plan =
                explainQueryPlan(
                    driver,
                    """
                    SELECT account_id
                    FROM account
                    WHERE account_group_id = '20000000-0000-0000-0000-000000000001'
                    ORDER BY sort_order ASC, normalized_name ASC, account_id ASC;
                    """.trimIndent(),
                )
            assertTrue(
                plan.any { it.contains("idx_account_group_sort") },
                "Expected query plan to use idx_account_group_sort, got: $plan",
            )
            assertFalse(
                plan.any { it.contains("TEMP B-TREE", ignoreCase = true) },
                "Expected no temp B-tree sort in group account query plan, got: $plan",
            )
        }
    }

    @Test
    fun fresh_schema_matches_migrated_schema() {
        runBlocking {
            val tempDir = Files.createTempDirectory("pfetl-phase20-mig-").toFile()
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
                    HouseholdDatabase.Schema.migrate(driver, 1L, 6L)
                    seedParents(driver, MutableFakeClock(EpochMillis(1_000L)))
                    driver.execute(
                        identifier = null,
                        sql =
                            """
                            INSERT INTO account(
                                account_id,
                                name,
                                normalized_name,
                                account_group_id,
                                currency_id,
                                sort_order,
                                created_at_epoch_ms,
                                updated_at_epoch_ms
                            )
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?);
                            """.trimIndent(),
                        parameters = 8,
                    ) {
                        bindString(0, "30000000-0000-0000-0000-000000000801")
                        bindString(1, "Synthetic Preexisting Row")
                        bindString(2, "synthetic preexisting row")
                        bindString(3, cashGroup.id.value)
                        bindString(4, inr.id.value)
                        bindLong(5, 0L)
                        bindLong(6, 500L)
                        bindLong(7, 500L)
                    }

                    HouseholdDatabase.Schema.migrate(driver, 6L, HouseholdDatabase.Schema.version)

                    val repo = SqlDelightAccountRepository(driver, testDispatchers)
                    val migratedRow =
                        assertIs<AppResult.Success<Account?>>(
                            repo.get(AccountId.fromTrusted("30000000-0000-0000-0000-000000000801")),
                        ).value
                    assertEquals(AccountClassification.ASSET, migratedRow?.classification)
                    assertEquals(AccountBehavior.STANDARD, migratedRow?.behavior)
                }

                assertEquals(
                    readTableColumns(freshFile, "account"),
                    readTableColumns(migratedFile, "account"),
                )
                assertEquals(
                    readTableIndexes(freshFile, "account"),
                    readTableIndexes(migratedFile, "account"),
                )
                assertEquals(
                    readIndexColumns(freshFile, "idx_account_group_sort"),
                    readIndexColumns(migratedFile, "idx_account_group_sort"),
                )
                assertEquals(
                    readIndexColumns(freshFile, "idx_account_currency"),
                    readIndexColumns(migratedFile, "idx_account_currency"),
                )
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    @Test
    fun read_only_driver_reads_accounts_and_rejects_writes_as_read_only_violation() {
        runBlocking {
            val tempDir = Files.createTempDirectory("pfetl-phase20-ro-").toFile()
            try {
                val householdFile = File(tempDir, DatabaseFileNames.HOUSEHOLD_DB)
                val clock = MutableFakeClock(EpochMillis(1_000L))
                val account =
                    Account(
                        id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000050"),
                        name = "Household Card",
                        groupId = cardsGroup.id,
                        currencyId = inr.id,
                        classification = AccountClassification.LIABILITY,
                        behavior = AccountBehavior.CREDIT_CARD,
                        sortOrder = 0,
                        createdAt = EpochMillis(1_000L),
                        updatedAt = EpochMillis(1_000L),
                    )

                openFileDriver(householdFile).use { rwDriver ->
                    HouseholdDatabase.Schema.create(rwDriver)
                    seedParents(rwDriver, clock)
                    val repo = SqlDelightAccountRepository(rwDriver, testDispatchers)
                    assertIs<AppResult.Success<Unit>>(repo.insert(account))
                }

                val roFactory = JvmReadOnlyDatabaseDriverFactory()
                val session =
                    assertIs<AppResult.Success<AccountReadSession>>(
                        openAccountReadSession(
                            driverFactory = roFactory,
                            databasePath = householdFile.absolutePath,
                            dispatchers = testDispatchers,
                        ),
                    ).value

                session.use {
                    assertEquals(
                        account,
                        assertIs<AppResult.Success<Account?>>(it.accounts.get(account.id)).value,
                    )
                    assertEquals(
                        listOf(account),
                        assertIs<AppResult.Success<List<Account>>>(it.accounts.listByGroup(cardsGroup.id)).value,
                    )
                    assertEquals(
                        listOf(account),
                        assertIs<AppResult.Success<List<Account>>>(it.accounts.listAll()).value,
                    )
                }

                val rawRoDriver =
                    assertIs<AppResult.Success<SqlDriver>>(
                        roFactory.openReadOnlyDriver(DatabaseKind.HOUSEHOLD, householdFile.absolutePath),
                    ).value
                rawRoDriver.use { driver ->
                    val roWrappedAsWriter = SqlDelightAccountRepository(driver, testDispatchers)
                    val renameAttempt = roWrappedAsWriter.rename(account.id, "Blocked", EpochMillis(2_000L))
                    assertIs<AppError.ReadOnlyViolation>(assertIs<AppResult.Failure>(renameAttempt).error)
                }
            } finally {
                tempDir.deleteRecursively()
            }
        }
    }

    @Test
    fun synthetic_four_allowed_accounts_and_ledger_sign_table_manual_proof() {
        runBlocking {
            val tempDir = Files.createTempDirectory("pfetl-phase20-proof-").toFile()
            try {
                val dbFile = File(tempDir, DatabaseFileNames.HOUSEHOLD_DB)
                openFileDriver(dbFile).use { driver ->
                    val env = setupSchemaAndUseCases(driver)

                    val assetStandard =
                        assertIs<AppResult.Success<Account>>(
                            env.create(
                                name = "Synthetic Cash",
                                groupId = cashGroup.id,
                                currencyId = inr.id,
                                classification = AccountClassification.ASSET,
                                behavior = AccountBehavior.STANDARD,
                                sortOrder = 0,
                            ),
                        ).value
                    val liabilityStandard =
                        assertIs<AppResult.Success<Account>>(
                            env.create(
                                name = "Synthetic Loan",
                                groupId = bankGroup.id,
                                currencyId = inr.id,
                                classification = AccountClassification.LIABILITY,
                                behavior = AccountBehavior.STANDARD,
                                sortOrder = 1,
                            ),
                        ).value
                    val liabilityCard =
                        assertIs<AppResult.Success<Account>>(
                            env.create(
                                name = "Synthetic Credit Card",
                                groupId = cardsGroup.id,
                                currencyId = usd.id,
                                classification = AccountClassification.LIABILITY,
                                behavior = AccountBehavior.CREDIT_CARD,
                                sortOrder = 2,
                            ),
                        ).value
                    val assetDebit =
                        assertIs<AppResult.Success<Account>>(
                            env.create(
                                name = "Synthetic Debit Card",
                                groupId = bankGroup.id,
                                currencyId = inr.id,
                                classification = AccountClassification.ASSET,
                                behavior = AccountBehavior.DEBIT_CARD,
                                sortOrder = 3,
                            ),
                        ).value

                    val stored =
                        assertIs<AppResult.Success<List<Account>>>(env.accountRepo.listAll()).value
                    assertEquals(
                        listOf(
                            assetStandard.id to (AccountClassification.ASSET to AccountBehavior.STANDARD),
                            liabilityStandard.id to (AccountClassification.LIABILITY to AccountBehavior.STANDARD),
                            liabilityCard.id to (AccountClassification.LIABILITY to AccountBehavior.CREDIT_CARD),
                            assetDebit.id to (AccountClassification.ASSET to AccountBehavior.DEBIT_CARD),
                        ),
                        stored.map { it.id to (it.classification to it.behavior) },
                    )
                }

                val liabilityProjection =
                    assertIs<AccountLedgerProjection.Liability>(
                        AccountLedgerSemantics.project(
                            classification = AccountClassification.LIABILITY,
                            rawBalanceMinor = -5000L,
                        ),
                    )
                assertEquals(-5000L, liabilityProjection.rawBalanceMinor)
                assertEquals(5000L, liabilityProjection.signedOutstandingMinor)
                assertEquals(-5000L, liabilityProjection.netWorthContributionMinor)

                val columns = readTableColumns(dbFile, "account").map { it.substringBefore(':') }
                assertEquals(
                    listOf(
                        "account_id",
                        "name",
                        "normalized_name",
                        "account_group_id",
                        "currency_id",
                        "classification",
                        "behavior",
                        "sort_order",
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

    private suspend fun setupSchemaAndUseCases(driver: SqlDriver): PersistenceTestEnv {
        HouseholdDatabase.Schema.create(driver)
        val clock = MutableFakeClock(EpochMillis(1_000L))
        seedParents(driver, clock)

        val accountRepo = SqlDelightAccountRepository(driver, testDispatchers)
        val groupRepo = SqlDelightAccountGroupRepository(driver, testDispatchers)
        val currencyRepo = SqlDelightCurrencyRepository(driver, testDispatchers, clock)

        var idCounter = 1
        val idGen =
            IdGenerator {
                val suffix = (idCounter++).toString().padStart(12, '0')
                "30000000-0000-0000-0000-$suffix"
            }

        return PersistenceTestEnv(
            clock = clock,
            accountRepo = accountRepo,
            create = CreateAccountUseCase(accountRepo, groupRepo, currencyRepo, idGen, clock),
            rename = RenameAccountUseCase(accountRepo, clock),
            move = MoveAccountToGroupUseCase(accountRepo, groupRepo, clock),
            reorder = ReorderAccountsUseCase(accountRepo, clock),
        )
    }

    private fun insertRawAccountRow(
        driver: SqlDriver,
        accountId: String,
        groupId: String,
        currencyId: String,
        classification: String,
        behavior: String,
    ) {
        driver.execute(
            identifier = null,
            sql =
                """
                INSERT INTO account(
                    account_id,
                    name,
                    normalized_name,
                    account_group_id,
                    currency_id,
                    classification,
                    behavior,
                    sort_order,
                    created_at_epoch_ms,
                    updated_at_epoch_ms
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
                """.trimIndent(),
            parameters = 10,
        ) {
            bindString(0, accountId)
            bindString(1, "Raw Row")
            bindString(2, "raw row")
            bindString(3, groupId)
            bindString(4, currencyId)
            bindString(5, classification)
            bindString(6, behavior)
            bindLong(7, 0L)
            bindLong(8, 1_000L)
            bindLong(9, 1_000L)
        }
    }

    private suspend fun seedParents(
        driver: SqlDriver,
        clock: HouseholdClock,
    ) {
        val groupRepo = SqlDelightAccountGroupRepository(driver, testDispatchers)
        val currencyRepo = SqlDelightCurrencyRepository(driver, testDispatchers, clock)
        listOf(cashGroup, bankGroup, cardsGroup, archivedGroup).forEach { group ->
            assertIs<AppResult.Success<Unit>>(groupRepo.insert(group))
        }
        listOf(inr, usd, archivedEur).forEach { currency ->
            assertIs<AppResult.Success<Unit>>(currencyRepo.insert(currency))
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

    private class PersistenceTestEnv(
        val clock: MutableFakeClock,
        val accountRepo: SqlDelightAccountRepository,
        val create: CreateAccountUseCase,
        val rename: RenameAccountUseCase,
        val move: MoveAccountToGroupUseCase,
        val reorder: ReorderAccountsUseCase,
    )

    private class MutableFakeClock(
        var nowMillis: EpochMillis,
    ) : HouseholdClock {
        override fun now(): EpochMillis = nowMillis

        override fun today(): HouseholdDate = HouseholdDate(2025, 1, 1)

        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
    }
}
