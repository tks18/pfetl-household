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
    private val cashGroupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001")
    private val cardsGroupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000002")
    private val archivedGroupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000003")
    private val unknownGroupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000099")

    private val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
    private val usdId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002")
    private val archivedEurId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000003")
    private val unknownCurrencyId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000099")

    private val cashGroup =
        AccountGroup(
            id = cashGroupId,
            name = "Cash",
            sortOrder = 0,
            lifecycle = AccountGroupLifecycle.ACTIVE,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val cardsGroup =
        AccountGroup(
            id = cardsGroupId,
            name = "Credit Cards",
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
                groupId = cashGroupId,
                currencyId = inrId,
                classification = AccountClassification.ASSET,
                behavior = AccountBehavior.STANDARD,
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
                groupId = cashGroupId,
                currencyId = inrId,
                classification = AccountClassification.ASSET,
                behavior = AccountBehavior.STANDARD,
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
                groupId = cashGroupId,
                currencyId = inrId,
                classification = AccountClassification.ASSET,
                behavior = AccountBehavior.STANDARD,
                createdAt = EpochMillis(2_000L),
                updatedAt = EpochMillis(1_000L),
            )
        assertEquals(
            ValidationReason.INVALID_STATE,
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(badTimestampResult).error).reason,
        )

        val badProfileResult =
            Account.create(
                id = parsed,
                name = "Bad Combo",
                groupId = cashGroupId,
                currencyId = inrId,
                classification = AccountClassification.ASSET,
                behavior = AccountBehavior.CREDIT_CARD,
                createdAt = EpochMillis(1_000L),
            )
        assertEquals(
            ValidationReason.INVALID_STATE,
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(badProfileResult).error).reason,
        )

        assertFailsWith<IllegalArgumentException> {
            Account(
                id = parsed,
                name = "Bad Direct",
                groupId = cashGroupId,
                currencyId = inrId,
                classification = AccountClassification.LIABILITY,
                behavior = AccountBehavior.DEBIT_CARD,
                sortOrder = 0,
                lifecycle = AccountLifecycle.ACTIVE,
                visibleInSelectors = true,
                includeInTotals = true,
                createdAt = EpochMillis(1_000L),
                updatedAt = EpochMillis(1_000L),
            )
        }
    }

    @Test
    fun create_account_with_all_allowed_classification_behavior_pairs_succeeds() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val assetStandard =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(
                        name = "  Household   Wallet ",
                        groupId = cashGroupId,
                        currencyId = inrId,
                        classification = AccountClassification.ASSET,
                        behavior = AccountBehavior.STANDARD,
                        sortOrder = 1,
                    ),
                ).value
            assertEquals("Household Wallet", assetStandard.name)
            assertEquals(AccountClassification.ASSET, assetStandard.classification)
            assertEquals(AccountBehavior.STANDARD, assetStandard.behavior)
            assertEquals(
                AccountFinancialProfile(AccountClassification.ASSET, AccountBehavior.STANDARD),
                assetStandard.financialProfile,
            )

            val liabilityStandard =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(
                        name = "Home Loan",
                        groupId = cashGroupId,
                        currencyId = inrId,
                        classification = AccountClassification.LIABILITY,
                        behavior = AccountBehavior.STANDARD,
                        sortOrder = 2,
                    ),
                ).value
            assertEquals(AccountClassification.LIABILITY, liabilityStandard.classification)
            assertEquals(AccountBehavior.STANDARD, liabilityStandard.behavior)

            val liabilityCreditCard =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(
                        name = "Rewards Credit Card",
                        groupId = cardsGroupId,
                        currencyId = inrId,
                        classification = AccountClassification.LIABILITY,
                        behavior = AccountBehavior.CREDIT_CARD,
                        sortOrder = 3,
                    ),
                ).value
            assertEquals(AccountClassification.LIABILITY, liabilityCreditCard.classification)
            assertEquals(AccountBehavior.CREDIT_CARD, liabilityCreditCard.behavior)

            val assetDebitCard =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(
                        name = "Checking Debit Card",
                        groupId = cardsGroupId,
                        currencyId = usdId,
                        classification = AccountClassification.ASSET,
                        behavior = AccountBehavior.DEBIT_CARD,
                        sortOrder = 4,
                    ),
                ).value
            assertEquals(AccountClassification.ASSET, assetDebitCard.classification)
            assertEquals(AccountBehavior.DEBIT_CARD, assetDebitCard.behavior)
        }
    }

    @Test
    fun create_account_rejects_incompatible_classification_behavior_pairs() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val assetCredit =
                env.createAccount(
                    name = "Invalid Asset Card",
                    groupId = cardsGroupId,
                    currencyId = inrId,
                    classification = AccountClassification.ASSET,
                    behavior = AccountBehavior.CREDIT_CARD,
                )
            val assetCreditError = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(assetCredit).error)
            assertEquals("behavior", assetCreditError.field)
            assertEquals(ValidationReason.INVALID_STATE, assetCreditError.reason)

            val liabilityDebit =
                env.createAccount(
                    name = "Invalid Liability Debit",
                    groupId = cardsGroupId,
                    currencyId = inrId,
                    classification = AccountClassification.LIABILITY,
                    behavior = AccountBehavior.DEBIT_CARD,
                )
            val liabilityDebitError = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(liabilityDebit).error)
            assertEquals("behavior", liabilityDebitError.field)
            assertEquals(ValidationReason.INVALID_STATE, liabilityDebitError.reason)
        }
    }

    @Test
    fun group_name_does_not_infer_classification() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val assetInCardsGroup =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(
                        name = "Prepaid Transit Card",
                        groupId = cardsGroupId,
                        currencyId = inrId,
                        classification = AccountClassification.ASSET,
                        behavior = AccountBehavior.STANDARD,
                    ),
                ).value
            assertEquals(cardsGroupId, assetInCardsGroup.groupId)
            assertEquals(AccountClassification.ASSET, assetInCardsGroup.classification)
            assertEquals(AccountBehavior.STANDARD, assetInCardsGroup.behavior)

            val liabilityInCashGroup =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(
                        name = "Cash Overdraft",
                        groupId = cashGroupId,
                        currencyId = inrId,
                        classification = AccountClassification.LIABILITY,
                        behavior = AccountBehavior.STANDARD,
                    ),
                ).value
            assertEquals(cashGroupId, liabilityInCashGroup.groupId)
            assertEquals(AccountClassification.LIABILITY, liabilityInCashGroup.classification)
            assertEquals(AccountBehavior.STANDARD, liabilityInCashGroup.behavior)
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
                    classification = AccountClassification.ASSET,
                    behavior = AccountBehavior.STANDARD,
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
                    classification = AccountClassification.ASSET,
                    behavior = AccountBehavior.STANDARD,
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
                    groupId = cashGroupId,
                    currencyId = unknownCurrencyId,
                    classification = AccountClassification.ASSET,
                    behavior = AccountBehavior.STANDARD,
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
                    groupId = cashGroupId,
                    currencyId = archivedEurId,
                    classification = AccountClassification.ASSET,
                    behavior = AccountBehavior.STANDARD,
                )
            val error = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
            assertEquals("currencyId", error.field)
            assertEquals(ValidationReason.INVALID_STATE, error.reason)
        }
    }

    @Test
    fun rename_preserves_account_id_and_financial_profile() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val created =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(
                        name = "Daily Card",
                        groupId = cardsGroupId,
                        currencyId = inrId,
                        classification = AccountClassification.LIABILITY,
                        behavior = AccountBehavior.CREDIT_CARD,
                    ),
                ).value

            env.clock.nowMillis = EpochMillis(2_000L)
            val renamed =
                assertIs<AppResult.Success<Account>>(
                    env.renameAccount(created.id, "  Travel   Card "),
                ).value

            assertEquals(created.id, renamed.id)
            assertEquals("Travel Card", renamed.name)
            assertEquals(created.groupId, renamed.groupId)
            assertEquals(created.currencyId, renamed.currencyId)
            assertEquals(AccountClassification.LIABILITY, renamed.classification)
            assertEquals(AccountBehavior.CREDIT_CARD, renamed.behavior)
            assertEquals(created.createdAt, renamed.createdAt)
            assertEquals(EpochMillis(2_000L), renamed.updatedAt)
        }
    }

    @Test
    fun move_group_preserves_currency_classification_behavior_and_id() {
        runSynchronousSuspend {
            val env = TestEnvironment()
            val created =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(
                        name = "Primary Debit",
                        groupId = cashGroupId,
                        currencyId = usdId,
                        classification = AccountClassification.ASSET,
                        behavior = AccountBehavior.DEBIT_CARD,
                    ),
                ).value

            env.clock.nowMillis = EpochMillis(3_000L)
            val moved =
                assertIs<AppResult.Success<Account>>(
                    env.moveAccountToGroup(created.id, cardsGroupId),
                ).value

            assertEquals(created.id, moved.id)
            assertEquals(usdId, moved.currencyId)
            assertEquals(cardsGroupId, moved.groupId)
            assertEquals(AccountClassification.ASSET, moved.classification)
            assertEquals(AccountBehavior.DEBIT_CARD, moved.behavior)
            assertEquals(created.name, moved.name)
            assertEquals(EpochMillis(3_000L), moved.updatedAt)

            assertIs<AppError.Validation>(
                assertIs<AppResult.Failure>(env.moveAccountToGroup(created.id, archivedGroupId)).error,
            )
            assertIs<AppError.NotFound>(
                assertIs<AppResult.Failure>(env.moveAccountToGroup(created.id, unknownGroupId)).error,
            )
            assertEquals(
                cardsGroupId,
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
                    env.createAccount(
                        name = "Cash",
                        groupId = cashGroupId,
                        currencyId = inrId,
                        classification = AccountClassification.ASSET,
                        behavior = AccountBehavior.STANDARD,
                        sortOrder = 0,
                    ),
                ).value
            val a2 =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(
                        name = "Card",
                        groupId = cardsGroupId,
                        currencyId = usdId,
                        classification = AccountClassification.LIABILITY,
                        behavior = AccountBehavior.CREDIT_CARD,
                        sortOrder = 1,
                    ),
                ).value

            env.clock.nowMillis = EpochMillis(4_000L)
            assertIs<AppResult.Success<Unit>>(env.reorderAccounts(listOf(a2.id, a1.id)))

            val ordered = assertIs<AppResult.Success<List<Account>>>(env.accounts.listAll()).value
            assertEquals(listOf(a2.id, a1.id), ordered.map { it.id })
            assertEquals(listOf(usdId, inrId), ordered.map { it.currencyId })
            assertEquals(
                listOf(AccountClassification.LIABILITY, AccountClassification.ASSET),
                ordered.map { it.classification },
            )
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
                    env.createAccount(
                        name = "Main Card",
                        groupId = cashGroupId,
                        currencyId = inrId,
                        classification = AccountClassification.ASSET,
                        behavior = AccountBehavior.DEBIT_CARD,
                        sortOrder = 0,
                    ),
                ).value
            val second =
                assertIs<AppResult.Success<Account>>(
                    env.createAccount(
                        name = "Main Card",
                        groupId = cardsGroupId,
                        currencyId = usdId,
                        classification = AccountClassification.LIABILITY,
                        behavior = AccountBehavior.CREDIT_CARD,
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
                        cashGroupId to cashGroup,
                        cardsGroupId to cardsGroup,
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

                override suspend fun listAll(): AppResult<List<Currency>> = AppResult.Success(data.values.toList())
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

        override suspend fun listByIds(ids: Set<AccountId>): AppResult<List<Account>> =
            AppResult.Success(
                items.values
                    .filter { it.id in ids }
                    .sortedWith(compareBy<Account>({ it.sortOrder }, { it.normalizedName }, { it.id.value })),
            )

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

        override suspend fun listActive(): AppResult<List<Account>> =
            AppResult.Success(
                items.values
                    .filter { it.isActive }
                    .sortedWith(compareBy<Account>({ it.sortOrder }, { it.normalizedName }, { it.id.value })),
            )

        override suspend fun listSelectable(): AppResult<List<Account>> =
            AppResult.Success(
                items.values
                    .filter { it.isSelectableForNewActivity }
                    .sortedWith(compareBy<Account>({ it.sortOrder }, { it.normalizedName }, { it.id.value })),
            )

        override suspend fun listIncludedInTotals(): AppResult<List<Account>> =
            AppResult.Success(
                items.values
                    .filter { it.includeInTotals }
                    .sortedWith(compareBy<Account>({ it.sortOrder }, { it.normalizedName }, { it.id.value })),
            )

        override suspend fun listArchived(): AppResult<List<Account>> =
            AppResult.Success(
                items.values
                    .filter { it.isArchived }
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

        override suspend fun setSelectorVisibility(
            id: AccountId,
            visibleInSelectors: Boolean,
            updatedAt: EpochMillis,
        ): AppResult<Account> {
            val existing =
                items[id]
                    ?: return AppResult.Failure(AppError.NotFound("Account", id.value))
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
                items[id]
                    ?: return AppResult.Failure(AppError.NotFound("Account", id.value))
            val updated = existing.copy(includeInTotals = includeInTotals, updatedAt = updatedAt)
            items[id] = updated
            return AppResult.Success(updated)
        }

        override suspend fun archive(
            id: AccountId,
            updatedAt: EpochMillis,
        ): AppResult<Account> {
            val existing =
                items[id]
                    ?: return AppResult.Failure(AppError.NotFound("Account", id.value))
            val updated = existing.copy(lifecycle = AccountLifecycle.ARCHIVED, updatedAt = updatedAt)
            items[id] = updated
            return AppResult.Success(updated)
        }

        override suspend fun restore(
            id: AccountId,
            updatedAt: EpochMillis,
        ): AppResult<Account> {
            val existing =
                items[id]
                    ?: return AppResult.Failure(AppError.NotFound("Account", id.value))
            val updated = existing.copy(lifecycle = AccountLifecycle.ACTIVE, updatedAt = updatedAt)
            items[id] = updated
            return AppResult.Success(updated)
        }
    }
}
