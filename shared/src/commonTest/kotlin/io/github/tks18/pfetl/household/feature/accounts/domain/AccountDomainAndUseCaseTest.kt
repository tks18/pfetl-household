package io.github.tks18.pfetl.household.feature.accounts.domain

import io.github.tks18.pfetl.household.feature.accounts.application.CreateAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.MoveAccountToGroupUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.RenameAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.ReorderAccountsUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountGroupReadRepository
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountOrderUpdate
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountRepository
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotEquals

class AccountDomainAndUseCaseTest {
    private val activeGroupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001")
    private val secondaryActiveGroupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000002")
    private val archivedGroupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000003")
    private val unknownGroupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000099")

    private val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
    private val usdId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002")
    private val archivedEurId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000003")
    private val unknownCurrencyId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000099")

    private val activeGroup =
        AccountGroup(
            id = activeGroupId,
            name = "Daily Cash",
            sortOrder = 0,
            lifecycle = AccountGroupLifecycle.ACTIVE,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val secondaryActiveGroup =
        AccountGroup(
            id = secondaryActiveGroupId,
            name = "Cards",
            sortOrder = 1,
            lifecycle = AccountGroupLifecycle.ACTIVE,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val archivedGroup =
        AccountGroup(
            id = archivedGroupId,
            name = "Old Group",
            sortOrder = 2,
            lifecycle = AccountGroupLifecycle.ARCHIVED,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(600L),
        )

    private val inr =
        Currency(
            id = inrId,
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
            id = usdId,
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
            id = archivedEurId,
            code = CurrencyCode.fromTrusted("EUR"),
            name = "Euro",
            symbol = "€",
            decimalScale = 2,
            symbolPosition = SymbolPosition.BEFORE,
            lifecycle = CurrencyLifecycle.ARCHIVED,
            sortOrder = 3,
        )

    @Test
    fun account_id_and_name_validation_enforce_canonical_invariants() {
        val parsed =
            assertIs<AppResult.Success<AccountId>>(
                AccountId.parse("30000000-0000-0000-0000-000000000001"),
            ).value
        assertEquals("30000000-0000-0000-0000-000000000001", parsed.value)
        assertIs<AppError.Validation>(assertIs<AppResult.Failure>(AccountId.parse("invalid")).error)
        assertFailsWith<IllegalArgumentException> { AccountId.fromTrusted("bad") }

        val blankResult =
            Account.create(
                id = parsed,
                name = "  \t  ",
                groupId = activeGroupId,
                currencyId = inrId,
                createdAt = EpochMillis(1_000L),
            )
        assertEquals(
            ValidationReason.REQUIRED,
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(blankResult).error).reason,
        )

        val tooLongResult =
            Account.create(
                id = parsed,
                name = "X".repeat(Account.MAX_NAME_LENGTH + 1),
                groupId = activeGroupId,
                currencyId = inrId,
                createdAt = EpochMillis(1_000L),
            )
        assertEquals(
            ValidationReason.OUT_OF_RANGE,
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(tooLongResult).error).reason,
        )

        val badTimestampResult =
            Account.create(
                id = parsed,
                name = "Cash",
                groupId = activeGroupId,
                currencyId = inrId,
                createdAt = EpochMillis(2_000L),
                updatedAt = EpochMillis(1_000L),
            )
        assertEquals(
            ValidationReason.INVALID_STATE,
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(badTimestampResult).error).reason,
        )
    }

    @Test
    fun create_account_with_active_group_currency_succeeds() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val created =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(
                        name = "  Household   Wallet ",
                        groupId = activeGroupId,
                        currencyId = inrId,
                        sortOrder = 1,
                    ),
                ).value

            assertEquals("30000000-0000-0000-0000-000000000001", created.id.value)
            assertEquals("Household Wallet", created.name)
            assertEquals("household wallet", created.normalizedName)
            assertEquals(activeGroupId, created.groupId)
            assertEquals(inrId, created.currencyId)
            assertEquals(1, created.sortOrder)
            assertEquals(EpochMillis(1_000L), created.createdAt)
            assertEquals(EpochMillis(1_000L), created.updatedAt)
        }
    }

    @Test
    fun create_account_unknown_group_rejected() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val result =
                env.createAccount(
                    name = "Cash",
                    groupId = unknownGroupId,
                    currencyId = inrId,
                )
            val error = assertIs<AppError.NotFound>(assertIs<AppResult.Failure>(result).error)
            assertEquals("AccountGroup", error.entityKind)
        }
    }

    @Test
    fun create_account_archived_group_rejected() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val result =
                env.createAccount(
                    name = "Cash",
                    groupId = archivedGroupId,
                    currencyId = inrId,
                )
            val error = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
            assertEquals("groupId", error.field)
            assertEquals(ValidationReason.INVALID_STATE, error.reason)
        }
    }

    @Test
    fun create_account_unknown_currency_rejected() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val result =
                env.createAccount(
                    name = "Cash",
                    groupId = activeGroupId,
                    currencyId = unknownCurrencyId,
                )
            val error = assertIs<AppError.NotFound>(assertIs<AppResult.Failure>(result).error)
            assertEquals("Currency", error.entityKind)
        }
    }

    @Test
    fun create_account_archived_currency_rejected() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val result =
                env.createAccount(
                    name = "Euro Wallet",
                    groupId = activeGroupId,
                    currencyId = archivedEurId,
                )
            val error = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
            assertEquals("currencyId", error.field)
            assertEquals(ValidationReason.INVALID_STATE, error.reason)
        }
    }

    @Test
    fun rename_preserves_account_id() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val created =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(name = "Daily Wallet", groupId = activeGroupId, currencyId = inrId),
                ).value

            env.clock.nowMillis = EpochMillis(2_000L)
            val renamed =
                assertIs<AppResult.Success<Account>>(
                    env.renameAccount(created.id, "  Travel   Cash "),
                ).value

            assertEquals(created.id, renamed.id)
            assertEquals("Travel Cash", renamed.name)
            assertEquals(created.groupId, renamed.groupId)
            assertEquals(created.currencyId, renamed.currencyId)
            assertEquals(created.createdAt, renamed.createdAt)
            assertEquals(EpochMillis(2_000L), renamed.updatedAt)
        }
    }

    @Test
    fun move_group_preserves_currency_and_id() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val created =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(name = "Primary Checking", groupId = activeGroupId, currencyId = usdId),
                ).value

            env.clock.nowMillis = EpochMillis(3_000L)
            val moved =
                assertIs<AppResult.Success<Account>>(
                    env.moveAccountToGroup(created.id, secondaryActiveGroupId),
                ).value

            assertEquals(created.id, moved.id)
            assertEquals(usdId, moved.currencyId)
            assertEquals(secondaryActiveGroupId, moved.groupId)
            assertEquals(created.name, moved.name)
            assertEquals(EpochMillis(3_000L), moved.updatedAt)

            // Moving to archived or unknown group fails without mutating account
            assertIs<AppError.Validation>(
                assertIs<AppResult.Failure>(env.moveAccountToGroup(created.id, archivedGroupId)).error,
            )
            assertIs<AppError.NotFound>(
                assertIs<AppResult.Failure>(env.moveAccountToGroup(created.id, unknownGroupId)).error,
            )
            assertEquals(
                secondaryActiveGroupId,
                assertIs<AppResult.Success<Account?>>(env.accounts.get(created.id)).value?.groupId,
            )
        }
    }

    @Test
    fun reorder_preserves_financial_identity() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val a1 =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(name = "Cash", groupId = activeGroupId, currencyId = inrId, sortOrder = 0),
                ).value
            val a2 =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(name = "Bank", groupId = activeGroupId, currencyId = usdId, sortOrder = 1),
                ).value

            env.clock.nowMillis = EpochMillis(4_000L)
            assertIs<AppResult.Success<Unit>>(env.reorderAccounts(listOf(a2.id, a1.id)))

            val ordered = assertIs<AppResult.Success<List<Account>>>(env.accounts.listAll()).value
            assertEquals(listOf(a2.id, a1.id), ordered.map { it.id })
            assertEquals(listOf(usdId, inrId), ordered.map { it.currencyId })
            assertEquals(listOf(activeGroupId, activeGroupId), ordered.map { it.groupId })
            assertEquals(listOf(0, 1), ordered.map { it.sortOrder })

            assertIs<AppError.Validation>(
                assertIs<AppResult.Failure>(env.reorderAccounts(emptyList())).error,
            )
            assertIs<AppError.Validation>(
                assertIs<AppResult.Failure>(env.reorderAccounts(listOf(a1.id, a1.id))).error,
            )
        }
    }

    @Test
    fun duplicate_display_names_can_be_disambiguated_by_id() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val first =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(name = "Main Card", groupId = activeGroupId, currencyId = inrId, sortOrder = 0),
                ).value
            val second =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(
                        name = "Main Card",
                        groupId = secondaryActiveGroupId,
                        currencyId = usdId,
                        sortOrder = 0,
                    ),
                ).value

            assertNotEquals(first.id, second.id)
            assertEquals(first.name, second.name)
            assertEquals(first, assertIs<AppResult.Success<Account?>>(env.accounts.get(first.id)).value)
            assertEquals(second, assertIs<AppResult.Success<Account?>>(env.accounts.get(second.id)).value)
            assertEquals(2, assertIs<AppResult.Success<List<Account>>>(env.accounts.listAll()).value.size)
        }
    }

    private inner class TestEnvironment {
        val clock = MutableFakeClock(EpochMillis(1_000L))
        private var counter = 1
        private val idGen =
            IdGenerator {
                val suffix = (counter++).toString().padStart(12, '0')
                "30000000-0000-0000-0000-$suffix"
            }

        val accounts = FakeAccountRepository()
        private val accountGroups =
            object : AccountGroupReadRepository {
                private val data =
                    mapOf(
                        activeGroupId to activeGroup,
                        secondaryActiveGroupId to secondaryActiveGroup,
                        archivedGroupId to archivedGroup,
                    )

                override suspend fun get(id: AccountGroupId): AppResult<AccountGroup?> = AppResult.Success(data[id])

                override suspend fun listActive(): AppResult<List<AccountGroup>> =
                    AppResult.Success(data.values.filter { it.isActive })

                override suspend fun listAll(): AppResult<List<AccountGroup>> = AppResult.Success(data.values.toList())
            }
        private val currencies =
            object : CurrencyReadRepository {
                private val data =
                    mapOf(
                        inrId to inr,
                        usdId to usd,
                        archivedEurId to archivedEur,
                    )

                override suspend fun get(id: CurrencyId): AppResult<Currency?> = AppResult.Success(data[id])

                override suspend fun getByCode(code: CurrencyCode): AppResult<Currency?> =
                    AppResult.Success(data.values.firstOrNull { it.code == code })

                override suspend fun listActive(): AppResult<List<Currency>> =
                    AppResult.Success(data.values.filter { it.isActive })
            }

        val createAccount = CreateAccountUseCase(accounts, accountGroups, currencies, idGen, clock)
        val renameAccount = RenameAccountUseCase(accounts, clock)
        val moveAccountToGroup = MoveAccountToGroupUseCase(accounts, accountGroups, clock)
        val reorderAccounts = ReorderAccountsUseCase(accounts, clock)
    }

    private fun runSynchronousSuspend(block: suspend () -> Unit) {
        var completionResult: Result<Unit>? = null
        block.startCoroutine(
            Continuation(EmptyCoroutineContext) { result ->
                completionResult = result
            },
        )
        completionResult?.getOrThrow() ?: error("Suspend test body did not complete synchronously.")
    }

    private class MutableFakeClock(
        var nowMillis: EpochMillis,
    ) : HouseholdClock {
        override fun now(): EpochMillis = nowMillis

        override fun today(): HouseholdDate = HouseholdDate(2025, 1, 1)

        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
    }

    private class FakeAccountRepository : AccountRepository {
        private val items = linkedMapOf<AccountId, Account>()

        override suspend fun get(id: AccountId): AppResult<Account?> = AppResult.Success(items[id])

        override suspend fun listByGroup(groupId: AccountGroupId): AppResult<List<Account>> =
            AppResult.Success(
                items.values
                    .filter { it.groupId == groupId }
                    .sortedWith(compareBy<Account>({ it.sortOrder }, { it.normalizedName }, { it.id.value })),
            )

        override suspend fun listAll(): AppResult<List<Account>> =
            AppResult.Success(
                items.values
                    .sortedWith(compareBy<Account>({ it.sortOrder }, { it.normalizedName }, { it.id.value })),
            )

        override suspend fun insert(account: Account): AppResult<Unit> {
            if (items.containsKey(account.id)) {
                return AppResult.Failure(
                    AppError.Conflict(reason = "duplicate_account_id", message = "Duplicate ID"),
                )
            }
            items[account.id] = account
            return AppResult.Success(Unit)
        }

        override suspend fun rename(
            id: AccountId,
            newName: String,
            updatedAt: EpochMillis,
        ): AppResult<Account> {
            val existing =
                items[id]
                    ?: return AppResult.Failure(AppError.NotFound("Account", id.value))
            val updated = existing.copy(name = newName, updatedAt = updatedAt)
            items[id] = updated
            return AppResult.Success(updated)
        }

        override suspend fun moveToGroup(
            id: AccountId,
            groupId: AccountGroupId,
            updatedAt: EpochMillis,
        ): AppResult<Account> {
            val existing =
                items[id]
                    ?: return AppResult.Failure(AppError.NotFound("Account", id.value))
            val moved = existing.copy(groupId = groupId, updatedAt = updatedAt)
            items[id] = moved
            return AppResult.Success(moved)
        }

        override suspend fun reorder(
            updates: List<AccountOrderUpdate>,
            updatedAt: EpochMillis,
        ): AppResult<Unit> {
            for (update in updates) {
                if (!items.containsKey(update.id)) {
                    return AppResult.Failure(AppError.NotFound("Account", update.id.value))
                }
            }
            for (update in updates) {
                val existing = items.getValue(update.id)
                items[update.id] = existing.copy(sortOrder = update.sortOrder, updatedAt = updatedAt)
            }
            return AppResult.Success(Unit)
        }
    }
}
