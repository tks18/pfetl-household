package io.github.tks18.pfetl.household.feature.accounts.domain

import io.github.tks18.pfetl.household.feature.accounts.application.ArchiveAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.CreateAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.RestoreAccountUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.SetAccountIncludeInTotalsUseCase
import io.github.tks18.pfetl.household.feature.accounts.application.SetAccountSelectorVisibilityUseCase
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
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AccountLifecycleAndPolicyTest {
    private val groupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001")
    private val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")

    private val activeGroup =
        AccountGroup(
            id = groupId,
            name = "Bank Accounts",
            sortOrder = 0,
            lifecycle = AccountGroupLifecycle.ACTIVE,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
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

    @Test
    fun new_account_defaults_active_visible_included() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val account =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(
                        name = "Household Checking",
                        groupId = groupId,
                        currencyId = inrId,
                        classification = AccountClassification.ASSET,
                        behavior = AccountBehavior.DEBIT_CARD,
                    ),
                ).value

            assertEquals(AccountLifecycle.ACTIVE, account.lifecycle)
            assertTrue(account.isActive)
            assertFalse(account.isArchived)
            assertTrue(account.visibleInSelectors)
            assertTrue(account.includeInTotals)
            assertTrue(account.isSelectableForNewActivity)
            assertIs<AppResult.Success<Account>>(account.requireActiveForNewFinancialActivity())
        }
    }

    @Test
    fun hide_from_selectors_keeps_account_active() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val created =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(
                        name = "Reserve Checking",
                        groupId = groupId,
                        currencyId = inrId,
                        classification = AccountClassification.ASSET,
                        behavior = AccountBehavior.STANDARD,
                    ),
                ).value

            env.clock.nowMillis = EpochMillis(2_000L)
            val hidden =
                assertIs<AppResult.Success<Account>>(
                    env.setSelectorVisibility(created.id, visible = false),
                ).value

            assertEquals(AccountLifecycle.ACTIVE, hidden.lifecycle)
            assertTrue(hidden.isActive)
            assertFalse(hidden.visibleInSelectors)
            assertTrue(hidden.includeInTotals)
            assertFalse(hidden.isSelectableForNewActivity)
            assertIs<AppResult.Success<Account>>(hidden.requireActiveForNewFinancialActivity())

            assertEquals(
                listOf(hidden),
                assertIs<AppResult.Success<List<Account>>>(env.accounts.listActive()).value,
            )
            assertEquals(
                emptyList(),
                assertIs<AppResult.Success<List<Account>>>(env.accounts.listSelectable()).value,
            )
            assertEquals(
                listOf(hidden),
                assertIs<AppResult.Success<List<Account>>>(env.accounts.listIncludedInTotals()).value,
            )
            assertEquals(
                emptyList(),
                assertIs<AppResult.Success<List<Account>>>(env.accounts.listArchived()).value,
            )
        }
    }

    @Test
    fun exclude_from_totals_keeps_account_selectable_if_visible() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val created =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(
                        name = "Pass-Through Wallet",
                        groupId = groupId,
                        currencyId = inrId,
                        classification = AccountClassification.ASSET,
                        behavior = AccountBehavior.STANDARD,
                    ),
                ).value

            env.clock.nowMillis = EpochMillis(2_000L)
            val excluded =
                assertIs<AppResult.Success<Account>>(
                    env.setIncludeInTotals(created.id, include = false),
                ).value

            assertEquals(AccountLifecycle.ACTIVE, excluded.lifecycle)
            assertTrue(excluded.visibleInSelectors)
            assertFalse(excluded.includeInTotals)
            assertTrue(excluded.isSelectableForNewActivity)
            assertIs<AppResult.Success<Account>>(excluded.requireActiveForNewFinancialActivity())

            assertEquals(
                listOf(excluded),
                assertIs<AppResult.Success<List<Account>>>(env.accounts.listSelectable()).value,
            )
            assertEquals(
                emptyList(),
                assertIs<AppResult.Success<List<Account>>>(env.accounts.listIncludedInTotals()).value,
            )
            // Financial sign/projection remains unaffected by includeInTotals.
            val projection = AccountLedgerSemantics.project(excluded.classification, rawBalanceMinor = 25_000L)
            assertEquals(25_000L, projection.rawBalanceMinor)
            assertEquals(25_000L, projection.netWorthContributionMinor)
        }
    }

    @Test
    fun archive_excludes_from_selectable_and_preserves_direct_read_and_financial_fields() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val created =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(
                        name = "Sapphire Card",
                        groupId = groupId,
                        currencyId = inrId,
                        classification = AccountClassification.LIABILITY,
                        behavior = AccountBehavior.CREDIT_CARD,
                    ),
                ).value

            env.clock.nowMillis = EpochMillis(3_000L)
            val archived =
                assertIs<AppResult.Success<Account>>(
                    env.archiveAccount(created.id),
                ).value

            assertEquals(created.id, archived.id)
            assertEquals(AccountLifecycle.ARCHIVED, archived.lifecycle)
            assertTrue(archived.isArchived)
            assertFalse(archived.isActive)
            assertTrue(archived.visibleInSelectors)
            assertTrue(archived.includeInTotals)
            assertFalse(archived.isSelectableForNewActivity)
            assertEquals(AccountClassification.LIABILITY, archived.classification)
            assertEquals(AccountBehavior.CREDIT_CARD, archived.behavior)
            assertEquals(inrId, archived.currencyId)
            assertEquals(groupId, archived.groupId)

            assertEquals(
                archived,
                assertIs<AppResult.Success<Account?>>(env.accounts.get(created.id)).value,
            )
            assertEquals(
                emptyList(),
                assertIs<AppResult.Success<List<Account>>>(env.accounts.listActive()).value,
            )
            assertEquals(
                emptyList(),
                assertIs<AppResult.Success<List<Account>>>(env.accounts.listSelectable()).value,
            )
            assertEquals(
                listOf(archived),
                assertIs<AppResult.Success<List<Account>>>(env.accounts.listArchived()).value,
            )
            // Parent group and currency remain active without cascade.
            assertTrue(activeGroup.isActive)
            assertTrue(inr.isActive)
        }
    }

    @Test
    fun restore_preserves_visibility_and_include_in_totals_choices() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val created =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(
                        name = "Vault Account",
                        groupId = groupId,
                        currencyId = inrId,
                        classification = AccountClassification.ASSET,
                        behavior = AccountBehavior.STANDARD,
                    ),
                ).value

            env.clock.nowMillis = EpochMillis(2_000L)
            assertIs<AppResult.Success<Account>>(env.setSelectorVisibility(created.id, visible = false))
            env.clock.nowMillis = EpochMillis(3_000L)
            assertIs<AppResult.Success<Account>>(env.setIncludeInTotals(created.id, include = false))
            env.clock.nowMillis = EpochMillis(4_000L)
            val archived = assertIs<AppResult.Success<Account>>(env.archiveAccount(created.id)).value
            assertEquals(AccountLifecycle.ARCHIVED, archived.lifecycle)
            assertFalse(archived.visibleInSelectors)
            assertFalse(archived.includeInTotals)

            env.clock.nowMillis = EpochMillis(5_000L)
            val restored = assertIs<AppResult.Success<Account>>(env.restoreAccount(created.id)).value
            assertEquals(AccountLifecycle.ACTIVE, restored.lifecycle)
            assertFalse(restored.visibleInSelectors)
            assertFalse(restored.includeInTotals)
            assertFalse(restored.isSelectableForNewActivity)
            assertIs<AppResult.Success<Account>>(restored.requireActiveForNewFinancialActivity())
        }
    }

    @Test
    fun archived_account_cannot_be_used_for_new_financial_mutation_contract() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val created =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(
                        name = "Old Loan",
                        groupId = groupId,
                        currencyId = inrId,
                        classification = AccountClassification.LIABILITY,
                        behavior = AccountBehavior.STANDARD,
                    ),
                ).value

            env.clock.nowMillis = EpochMillis(2_000L)
            val archived = assertIs<AppResult.Success<Account>>(env.archiveAccount(created.id)).value

            val mutationGate = archived.requireActiveForNewFinancialActivity(field = "sourceAccountId")
            val error = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(mutationGate).error)
            assertEquals("sourceAccountId", error.field)
            assertEquals(ValidationReason.INVALID_STATE, error.reason)
            assertTrue(error.message.contains("Archived account"))

            env.clock.nowMillis = EpochMillis(3_000L)
            val restored = assertIs<AppResult.Success<Account>>(env.restoreAccount(created.id)).value
            assertIs<AppResult.Success<Account>>(restored.requireActiveForNewFinancialActivity("sourceAccountId"))
        }
    }

    @Test
    fun policy_mutations_report_not_found_for_missing_account() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val missingId = AccountId.fromTrusted("30000000-0000-0000-0000-000000009999")

            assertIs<AppError.NotFound>(
                assertIs<AppResult.Failure>(env.setSelectorVisibility(missingId, false)).error,
            )
            assertIs<AppError.NotFound>(
                assertIs<AppResult.Failure>(env.setIncludeInTotals(missingId, false)).error,
            )
            assertIs<AppError.NotFound>(
                assertIs<AppResult.Failure>(env.archiveAccount(missingId)).error,
            )
            assertIs<AppError.NotFound>(
                assertIs<AppResult.Failure>(env.restoreAccount(missingId)).error,
            )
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

        val accounts = FakePolicyAccountRepository()
        private val accountGroups =
            object : AccountGroupReadRepository {
                private val activeGroups = listOf(activeGroup)

                override suspend fun get(id: AccountGroupId): AppResult<AccountGroup?> =
                    AppResult.Success(if (id == groupId) activeGroup else null)

                override suspend fun listActive(): AppResult<List<AccountGroup>> = AppResult.Success(activeGroups)

                override suspend fun listAll(): AppResult<List<AccountGroup>> = AppResult.Success(activeGroups)
            }
        private val currencies =
            object : CurrencyReadRepository {
                private val activeCurrencies = listOf(inr)

                override suspend fun get(id: CurrencyId): AppResult<Currency?> =
                    AppResult.Success(if (id == inrId) inr else null)

                override suspend fun getByCode(code: CurrencyCode): AppResult<Currency?> =
                    AppResult.Success(if (code == inr.code) inr else null)

                override suspend fun listActive(): AppResult<List<Currency>> = AppResult.Success(activeCurrencies)

                override suspend fun listAll(): AppResult<List<Currency>> = AppResult.Success(activeCurrencies)
            }

        val createAccount = CreateAccountUseCase(accounts, accountGroups, currencies, idGen, clock)
        val setSelectorVisibility = SetAccountSelectorVisibilityUseCase(accounts, clock)
        val setIncludeInTotals = SetAccountIncludeInTotalsUseCase(accounts, clock)
        val archiveAccount = ArchiveAccountUseCase(accounts, clock)
        val restoreAccount = RestoreAccountUseCase(accounts, clock)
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

    private class FakePolicyAccountRepository : AccountRepository {
        private val items = linkedMapOf<AccountId, Account>()
        private val ordering = compareBy<Account>({ it.sortOrder }, { it.normalizedName }, { it.id.value })

        override suspend fun get(id: AccountId): AppResult<Account?> = AppResult.Success(items[id])

        override suspend fun listByIds(ids: Set<AccountId>): AppResult<List<Account>> =
            AppResult.Success(items.values.filter { it.id in ids }.sortedWith(ordering))

        override suspend fun listByGroup(groupId: AccountGroupId): AppResult<List<Account>> =
            AppResult.Success(items.values.filter { it.groupId == groupId }.sortedWith(ordering))

        private fun sortedAll(): List<Account> = items.values.sortedWith(ordering)

        override suspend fun listAll(): AppResult<List<Account>> = AppResult.Success(sortedAll())

        override suspend fun listActive(): AppResult<List<Account>> =
            AppResult.Success(items.values.filter { it.isActive }.sortedWith(ordering))

        override suspend fun listSelectable(): AppResult<List<Account>> =
            AppResult.Success(items.values.filter { it.isSelectableForNewActivity }.sortedWith(ordering))

        override suspend fun listIncludedInTotals(): AppResult<List<Account>> =
            AppResult.Success(items.values.filter { it.includeInTotals }.sortedWith(ordering))

        override suspend fun listArchived(): AppResult<List<Account>> =
            AppResult.Success(items.values.filter { it.isArchived }.sortedWith(ordering))

        override suspend fun insert(account: Account): AppResult<Unit> {
            items[account.id] = account
            return AppResult.Success(Unit)
        }

        override suspend fun rename(
            id: AccountId,
            newName: String,
            updatedAt: EpochMillis,
        ): AppResult<Account> = error("Not used in policy test")

        override suspend fun moveToGroup(
            id: AccountId,
            groupId: AccountGroupId,
            updatedAt: EpochMillis,
        ): AppResult<Account> = error("Not used in policy test")

        override suspend fun reorder(
            updates: List<AccountOrderUpdate>,
            updatedAt: EpochMillis,
        ): AppResult<Unit> = error("Not used in policy test")

        override suspend fun setSelectorVisibility(
            id: AccountId,
            visibleInSelectors: Boolean,
            updatedAt: EpochMillis,
        ): AppResult<Account> {
            val existing =
                items[id] ?: return AppResult.Failure(AppError.NotFound("Account", id.value))
            val updated = existing.copy(visibleInSelectors = visibleInSelectors, updatedAt = updatedAt)
            items[id] = updated
            return AppResult.Success(updated)
        }

        override suspend fun setIncludeInTotals(
            id: AccountId,
            includeInTotals: Boolean,
            updatedAt: EpochMillis,
        ): AppResult<Account> {
            val existing =
                items[id] ?: return AppResult.Failure(AppError.NotFound("Account", id.value))
            val updated = existing.copy(includeInTotals = includeInTotals, updatedAt = updatedAt)
            items[id] = updated
            return AppResult.Success(updated)
        }

        override suspend fun archive(
            id: AccountId,
            updatedAt: EpochMillis,
        ): AppResult<Account> {
            val existing =
                items[id] ?: return AppResult.Failure(AppError.NotFound("Account", id.value))
            val updated = existing.copy(lifecycle = AccountLifecycle.ARCHIVED, updatedAt = updatedAt)
            items[id] = updated
            return AppResult.Success(updated)
        }

        override suspend fun restore(
            id: AccountId,
            updatedAt: EpochMillis,
        ): AppResult<Account> {
            val existing =
                items[id] ?: return AppResult.Failure(AppError.NotFound("Account", id.value))
            val updated = existing.copy(lifecycle = AccountLifecycle.ACTIVE, updatedAt = updatedAt)
            items[id] = updated
            return AppResult.Success(updated)
        }
    }
}
