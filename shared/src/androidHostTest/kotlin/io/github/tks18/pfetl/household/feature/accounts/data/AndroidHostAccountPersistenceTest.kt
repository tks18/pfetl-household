package io.github.tks18.pfetl.household.feature.accounts.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.github.tks18.pfetl.household.feature.accounts.application.ArchiveAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.CreateAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.MoveAccountToGroupUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.RenameAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.ReorderAccountsUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.RestoreAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.SetAccountIncludeInTotalsUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.SetAccountSelectorVisibilityUseCase
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroup
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLifecycle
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
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import io.github.tks18.pfetl.household.infrastructure.database.household.generated.HouseholdDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.sql.SQLException
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AndroidHostAccountPersistenceTest {
    private val dispatchers =
        StandardAppDispatchers(
            main = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
            io = Dispatchers.Unconfined,
        )

    @Test
    fun accountCrudAndV7ToV8MigrationWorkOnAndroidHost() {
        runBlocking {
            openInMemoryDriver().use { driver ->
                driver.execute(
                    null,
                    "CREATE TABLE household_platform_probe(probe_id TEXT NOT NULL PRIMARY KEY, text_value TEXT NOT NULL);",
                    0,
                )
                HouseholdDatabase.Schema.migrate(driver, 1L, 7L)

                val clock = MutableFakeClock(EpochMillis(1_000L))
                val groupRepo = SqlDelightAccountGroupRepository(driver, dispatchers)
                val currencyRepo = SqlDelightCurrencyRepository(driver, dispatchers, clock)

                val cashGroup =
                    AccountGroup(
                        id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001"),
                        name = "Daily Cash",
                        sortOrder = 0,
                        lifecycle = AccountGroupLifecycle.ACTIVE,
                        createdAt = EpochMillis(500L),
                        updatedAt = EpochMillis(500L),
                    )
                val cardsGroup =
                    AccountGroup(
                        id = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000002"),
                        name = "Cards",
                        sortOrder = 1,
                        lifecycle = AccountGroupLifecycle.ACTIVE,
                        createdAt = EpochMillis(500L),
                        updatedAt = EpochMillis(500L),
                    )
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
                assertIs<AppResult.Success<Unit>>(groupRepo.insert(cashGroup))
                assertIs<AppResult.Success<Unit>>(groupRepo.insert(cardsGroup))
                assertIs<AppResult.Success<Unit>>(currencyRepo.insert(inr))

                // Seed a synthetic preexisting v7 row before migrating to v8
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
                    bindString(0, "30000000-0000-0000-0000-000000000099")
                    bindString(1, "Legacy Cash")
                    bindString(2, "legacy cash")
                    bindString(3, cashGroup.id.value)
                    bindString(4, inr.id.value)
                    bindString(5, "ASSET")
                    bindString(6, "STANDARD")
                    bindLong(7, 9L)
                    bindLong(8, 500L)
                    bindLong(9, 500L)
                }

                HouseholdDatabase.Schema.migrate(driver, 7L, HouseholdDatabase.Schema.version)

                val cols =
                    driver
                        .executeQuery(
                            identifier = null,
                            sql = "PRAGMA table_info(account);",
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
                        "account_id",
                        "name",
                        "normalized_name",
                        "account_group_id",
                        "currency_id",
                        "classification",
                        "behavior",
                        "sort_order",
                        "lifecycle",
                        "visible_in_selectors",
                        "include_in_totals",
                        "created_at_epoch_ms",
                        "updated_at_epoch_ms",
                    ),
                    cols,
                )

                val accountRepo = SqlDelightAccountRepository(driver, dispatchers)

                val backfilled =
                    assertIs<AppResult.Success<Account?>>(
                        accountRepo.get(AccountId.fromTrusted("30000000-0000-0000-0000-000000000099")),
                    ).value
                assertEquals(AccountClassification.ASSET, backfilled?.classification)
                assertEquals(AccountBehavior.STANDARD, backfilled?.behavior)
                assertEquals(AccountLifecycle.ACTIVE, backfilled?.lifecycle)
                assertEquals(true, backfilled?.visibleInSelectors)
                assertEquals(true, backfilled?.includeInTotals)

                var nextIdCounter = 1
                val idGen =
                    IdGenerator {
                        val suffix = (nextIdCounter++).toString().padStart(12, '0')
                        "30000000-0000-0000-0000-$suffix"
                    }

                val create = CreateAccountUseCase(accountRepo, groupRepo, currencyRepo, idGen, clock)
                val rename = RenameAccountUseCase(accountRepo, clock)
                val move = MoveAccountToGroupUseCase(accountRepo, groupRepo, clock)
                val reorder = ReorderAccountsUseCase(accountRepo, clock)
                val setSelectorVisibility = SetAccountSelectorVisibilityUseCase(accountRepo, clock)
                val setIncludeInTotals = SetAccountIncludeInTotalsUseCase(accountRepo, clock)
                val archive = ArchiveAccountUseCase(accountRepo, clock)
                val restore = RestoreAccountUseCase(accountRepo, clock)

                val a1 =
                    assertIs<AppResult.Success<Account>>(
                        create(
                            name = "Wallet",
                            groupId = cashGroup.id,
                            currencyId = inr.id,
                            classification = AccountClassification.ASSET,
                            behavior = AccountBehavior.DEBIT_CARD,
                            sortOrder = 0,
                        ),
                    ).value
                val a2 =
                    assertIs<AppResult.Success<Account>>(
                        create(
                            name = "Platinum Card",
                            groupId = cardsGroup.id,
                            currencyId = inr.id,
                            classification = AccountClassification.LIABILITY,
                            behavior = AccountBehavior.CREDIT_CARD,
                            sortOrder = 1,
                        ),
                    ).value

                assertIs<AppError.Validation>(
                    assertIs<AppResult.Failure>(
                        create(
                            name = "Rejected Combo",
                            groupId = cardsGroup.id,
                            currencyId = inr.id,
                            classification = AccountClassification.ASSET,
                            behavior = AccountBehavior.CREDIT_CARD,
                        ),
                    ).error,
                )

                clock.nowMillis = EpochMillis(2_000L)
                val renamed = assertIs<AppResult.Success<Account>>(rename(a1.id, "Pocket Debit")).value
                assertEquals(a1.id, renamed.id)
                assertEquals(AccountClassification.ASSET, renamed.classification)
                assertEquals(AccountBehavior.DEBIT_CARD, renamed.behavior)

                clock.nowMillis = EpochMillis(3_000L)
                val moved = assertIs<AppResult.Success<Account>>(move(renamed.id, cardsGroup.id)).value
                assertEquals(cardsGroup.id, moved.groupId)
                assertEquals(inr.id, moved.currencyId)

                clock.nowMillis = EpochMillis(4_000L)
                assertIs<AppResult.Success<Unit>>(reorder(listOf(a2.id, a1.id)))
                assertEquals(
                    listOf(a2.id, a1.id),
                    assertIs<AppResult.Success<List<Account>>>(accountRepo.listAll()).value.take(2).map { it.id },
                )

                // Independent policy mutations on Android host
                clock.nowMillis = EpochMillis(5_000L)
                val hidden = assertIs<AppResult.Success<Account>>(setSelectorVisibility(a1.id, false)).value
                assertFalse(hidden.visibleInSelectors)
                assertTrue(hidden.isActive)
                assertTrue(hidden.includeInTotals)

                clock.nowMillis = EpochMillis(6_000L)
                val excluded = assertIs<AppResult.Success<Account>>(setIncludeInTotals(a1.id, false)).value
                assertFalse(excluded.includeInTotals)
                assertFalse(excluded.visibleInSelectors)

                clock.nowMillis = EpochMillis(7_000L)
                val archived = assertIs<AppResult.Success<Account>>(archive(a1.id)).value
                assertEquals(AccountLifecycle.ARCHIVED, archived.lifecycle)
                assertEquals(
                    archived,
                    assertIs<AppResult.Success<Account?>>(accountRepo.get(a1.id)).value,
                )
                assertEquals(
                    listOf(archived.id),
                    assertIs<AppResult.Success<List<Account>>>(accountRepo.listArchived()).value.map { it.id },
                )

                clock.nowMillis = EpochMillis(8_000L)
                val restored = assertIs<AppResult.Success<Account>>(restore(a1.id)).value
                assertEquals(AccountLifecycle.ACTIVE, restored.lifecycle)
                assertFalse(restored.visibleInSelectors)
                assertFalse(restored.includeInTotals)

                assertFailsWith<SQLException> {
                    driver.execute(null, "DELETE FROM currency WHERE currency_id = ?;", 1) {
                        bindString(0, inr.id.value)
                    }
                }
                assertFailsWith<SQLException> {
                    driver.execute(null, "DELETE FROM account_group WHERE account_group_id = ?;", 1) {
                        bindString(0, cardsGroup.id.value)
                    }
                }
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
