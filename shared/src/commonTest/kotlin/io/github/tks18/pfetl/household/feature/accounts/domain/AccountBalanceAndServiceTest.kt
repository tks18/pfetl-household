package io.github.tks18.pfetl.household.feature.accounts.domain

import io.github.tks18.pfetl.household.feature.accounts.application.AccountBalanceService
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionReadRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedCategorizedTransaction
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeFact
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class AccountBalanceAndServiceTest {
    private val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
    private val usdId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002")
    private val archivedEurId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000003")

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

    private val cashGroupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001")
    private val cardsGroupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000002")

    private val cashAccount =
        Account(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001"),
            name = "Cash",
            groupId = cashGroupId,
            currencyId = inrId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 0,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = EpochMillis(1_000L),
            updatedAt = EpochMillis(1_000L),
        )
    private val cardAccount =
        Account(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000002"),
            name = "Card",
            groupId = cardsGroupId,
            currencyId = inrId,
            classification = AccountClassification.LIABILITY,
            behavior = AccountBehavior.CREDIT_CARD,
            sortOrder = 1,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = EpochMillis(1_000L),
            updatedAt = EpochMillis(1_000L),
        )
    private val usdHiddenArchivedAccount =
        Account(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000003"),
            name = "USD Legacy",
            groupId = cashGroupId,
            currencyId = usdId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.DEBIT_CARD,
            sortOrder = 2,
            lifecycle = AccountLifecycle.ARCHIVED,
            visibleInSelectors = false,
            includeInTotals = false,
            createdAt = EpochMillis(1_000L),
            updatedAt = EpochMillis(2_000L),
        )
    private val eurArchivedCurrencyAccount =
        Account(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000004"),
            name = "EUR Reserve",
            groupId = cashGroupId,
            currencyId = archivedEurId,
            classification = AccountClassification.LIABILITY,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 3,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = EpochMillis(1_000L),
            updatedAt = EpochMillis(1_000L),
        )

    @Test
    fun worked_asset_liability_and_credit_balance_invariants() {
        val assetPosition =
            assertIs<AppResult.Success<AccountPosition>>(
                AccountPosition.fromRaw(
                    accountId = cashAccount.id,
                    classification = AccountClassification.ASSET,
                    rawBalance = MoneyAmount(8_500L, inr.code),
                    asOfDate = null,
                ),
            ).value
        assertEquals(8_500L, assetPosition.rawBalance.minorUnits)
        assertEquals(8_500L, assetPosition.classificationAmount.minorUnits)
        assertEquals(8_500L, assetPosition.netWorthContribution.minorUnits)

        val liabilityPosition =
            assertIs<AppResult.Success<AccountPosition>>(
                AccountPosition.fromRaw(
                    accountId = cardAccount.id,
                    classification = AccountClassification.LIABILITY,
                    rawBalance = MoneyAmount(-3_500L, inr.code),
                    asOfDate = null,
                ),
            ).value
        assertEquals(-3_500L, liabilityPosition.rawBalance.minorUnits)
        assertEquals(3_500L, liabilityPosition.classificationAmount.minorUnits)
        assertEquals(-3_500L, liabilityPosition.netWorthContribution.minorUnits)

        val liabilityCreditPosition =
            assertIs<AppResult.Success<AccountPosition>>(
                AccountPosition.fromRaw(
                    accountId = cardAccount.id,
                    classification = AccountClassification.LIABILITY,
                    rawBalance = MoneyAmount(300L, inr.code),
                    asOfDate = null,
                ),
            ).value
        assertEquals(300L, liabilityCreditPosition.rawBalance.minorUnits)
        assertEquals(-300L, liabilityCreditPosition.classificationAmount.minorUnits)
        assertEquals(300L, liabilityCreditPosition.netWorthContribution.minorUnits)
    }

    @Test
    fun account_position_rejects_inconsistent_invariants_and_overflow_negation() {
        assertFailsWith<IllegalArgumentException> {
            AccountPosition(
                accountId = cardAccount.id,
                classification = AccountClassification.LIABILITY,
                rawBalance = MoneyAmount(-500L, inr.code),
                classificationAmount = MoneyAmount(-500L, inr.code),
                netWorthContribution = MoneyAmount(-500L, inr.code),
                asOfDate = null,
            )
        }
        assertFailsWith<IllegalArgumentException> {
            AccountPosition(
                accountId = cashAccount.id,
                classification = AccountClassification.ASSET,
                rawBalance = MoneyAmount(500L, inr.code),
                classificationAmount = MoneyAmount(500L, usd.code),
                netWorthContribution = MoneyAmount(500L, inr.code),
                asOfDate = null,
            )
        }

        val minValueAsset =
            assertIs<AppResult.Success<AccountPosition>>(
                AccountPosition.fromRaw(
                    accountId = cashAccount.id,
                    classification = AccountClassification.ASSET,
                    rawBalance = MoneyAmount(Long.MIN_VALUE, inr.code),
                    asOfDate = null,
                ),
            ).value
        assertEquals(Long.MIN_VALUE, minValueAsset.classificationAmount.minorUnits)

        val minValueLiability =
            AccountPosition.fromRaw(
                accountId = cardAccount.id,
                classification = AccountClassification.LIABILITY,
                rawBalance = MoneyAmount(Long.MIN_VALUE, inr.code),
                asOfDate = null,
            )
        val err = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(minValueLiability).error)
        assertEquals(ValidationReason.OUT_OF_RANGE, err.reason)
    }

    @Test
    fun service_returns_zero_worked_invariants_and_as_of_without_n_plus_one() =
        runSynchronousSuspend {
            val env = TestEnvironment()
            env.accounts.seed(cashAccount, cardAccount, usdHiddenArchivedAccount, eurArchivedCurrencyAccount)
            env.deltas.add(DeltaEntry(cashAccount.id, HouseholdDate(2025, 1, 1), 10_000L))
            env.deltas.add(DeltaEntry(cashAccount.id, HouseholdDate(2025, 1, 2), -2_000L))
            env.deltas.add(DeltaEntry(cashAccount.id, HouseholdDate(2025, 1, 3), 500L))

            env.deltas.add(DeltaEntry(cardAccount.id, HouseholdDate(2025, 1, 1), -5_000L))
            env.deltas.add(DeltaEntry(cardAccount.id, HouseholdDate(2025, 1, 2), -2_000L))
            env.deltas.add(DeltaEntry(cardAccount.id, HouseholdDate(2025, 1, 3), 3_000L))
            env.deltas.add(DeltaEntry(cardAccount.id, HouseholdDate(2025, 1, 4), 500L))

            // Zero when no ledger rows exist (usdHiddenArchivedAccount)
            val zeroRaw =
                assertIs<AppResult.Success<AccountRawBalance>>(
                    env.service.getRawBalance(usdHiddenArchivedAccount.id),
                ).value
            assertEquals(MoneyAmount.zero(usd.code), zeroRaw.amount)

            // As-of before opening returns zero
            val beforeOpening =
                assertIs<AppResult.Success<AccountPosition>>(
                    env.service.getPosition(cashAccount.id, HouseholdDate(2024, 12, 31)),
                ).value
            assertEquals(0L, beforeOpening.rawBalance.minorUnits)

            // As-of on opening includes opening only
            val onOpening =
                assertIs<AppResult.Success<AccountPosition>>(
                    env.service.getPosition(cashAccount.id, HouseholdDate(2025, 1, 1)),
                ).value
            assertEquals(10_000L, onOpening.rawBalance.minorUnits)

            // Future rows excluded on intermediate date
            val midCard =
                assertIs<AppResult.Success<AccountPosition>>(
                    env.service.getPosition(cardAccount.id, HouseholdDate(2025, 1, 2)),
                ).value
            assertEquals(-7_000L, midCard.rawBalance.minorUnits)
            assertEquals(7_000L, midCard.classificationAmount.minorUnits)
            assertEquals(-7_000L, midCard.netWorthContribution.minorUnits)

            // Current totals match worked invariants
            env.transactions.resetCounters()
            val allPositions =
                assertIs<AppResult.Success<List<AccountPosition>>>(
                    env.service.getAllPositions(),
                ).value
            assertEquals(4, allPositions.size)
            assertEquals(0, env.transactions.singleQueries)
            assertEquals(1, env.transactions.batchAllQueries)

            val byId = allPositions.associateBy { it.accountId }
            assertEquals(MoneyAmount(8_500L, inr.code), byId.getValue(cashAccount.id).classificationAmount)
            assertEquals(MoneyAmount(3_500L, inr.code), byId.getValue(cardAccount.id).classificationAmount)
            assertEquals(MoneyAmount(-3_500L, inr.code), byId.getValue(cardAccount.id).netWorthContribution)
            assertEquals(MoneyAmount(0L, usd.code), byId.getValue(usdHiddenArchivedAccount.id).rawBalance)
            assertEquals(MoneyAmount(0L, archivedEur.code), byId.getValue(eurArchivedCurrencyAccount.id).rawBalance)

            // Subset batch also issues 1 aggregate query & rejects missing accounts visibly
            env.transactions.resetCounters()
            val subsetPositions =
                assertIs<AppResult.Success<List<AccountPosition>>>(
                    env.service.getPositionsForAccounts(setOf(cashAccount.id, eurArchivedCurrencyAccount.id)),
                ).value
            assertEquals(2, subsetPositions.size)
            assertEquals(0, env.transactions.singleQueries)
            assertEquals(1, env.transactions.batchSubsetQueries)

            val missingAccount =
                env.service.getPositionsForAccounts(
                    setOf(AccountId.fromTrusted("30000000-0000-0000-0000-999999999999")),
                )
            assertIs<AppError.NotFound>(assertIs<AppResult.Failure>(missingAccount).error)

            // Empty set short-circuits with zero DB calls
            env.transactions.resetCounters()
            val emptySubset =
                assertIs<AppResult.Success<List<AccountRawBalance>>>(
                    env.service.getRawBalancesForAccounts(emptySet()),
                ).value
            assertEquals(emptyList(), emptySubset)
            assertEquals(0, env.transactions.singleQueries)
            assertEquals(0, env.transactions.batchSubsetQueries)
            assertEquals(0, env.transactions.batchAllQueries)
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

    private inner class TestEnvironment {
        val deltas = mutableListOf<DeltaEntry>()
        val accounts = FakeAccountReadRepo()
        val currencies = FakeCurrencyReadRepo(listOf(inr, usd, archivedEur))
        val transactions = FakeTransactionBalanceReadRepo(deltas)
        val service = AccountBalanceService(accounts = accounts, currencies = currencies, transactions = transactions)
    }

    private data class DeltaEntry(
        val accountId: AccountId,
        val financialDate: HouseholdDate,
        val deltaMinor: Long,
    )

    private class FakeAccountReadRepo : AccountReadRepository {
        private val items = linkedMapOf<AccountId, Account>()
        private val ordering = compareBy<Account>({ it.sortOrder }, { it.normalizedName }, { it.id.value })

        fun seed(vararg accounts: Account) {
            for (account in accounts) {
                items[account.id] = account
            }
        }

        override suspend fun get(id: AccountId): AppResult<Account?> = AppResult.Success(items[id])

        override suspend fun listByIds(ids: Set<AccountId>): AppResult<List<Account>> =
            AppResult.Success(items.values.filter { it.id in ids }.sortedWith(ordering))

        override suspend fun listByGroup(groupId: AccountGroupId): AppResult<List<Account>> =
            AppResult.Success(items.values.filter { it.groupId == groupId }.sortedWith(ordering))

        override suspend fun listAll(): AppResult<List<Account>> = AppResult.Success(items.values.sortedWith(ordering))

        override suspend fun listActive(): AppResult<List<Account>> =
            AppResult.Success(items.values.filter { it.isActive }.sortedWith(ordering))

        override suspend fun listSelectable(): AppResult<List<Account>> =
            AppResult.Success(items.values.filter { it.isSelectableForNewActivity }.sortedWith(ordering))

        override suspend fun listIncludedInTotals(): AppResult<List<Account>> =
            AppResult.Success(items.values.filter { it.includeInTotals }.sortedWith(ordering))

        override suspend fun listArchived(): AppResult<List<Account>> =
            AppResult.Success(items.values.filter { it.isArchived }.sortedWith(ordering))
    }

    private class FakeCurrencyReadRepo(
        items: List<Currency>,
    ) : CurrencyReadRepository {
        private val byId = items.associateBy { it.id }

        override suspend fun get(id: CurrencyId): AppResult<Currency?> = AppResult.Success(byId[id])

        override suspend fun getByCode(code: CurrencyCode): AppResult<Currency?> =
            AppResult.Success(byId.values.firstOrNull { it.code == code })

        override suspend fun listActive(): AppResult<List<Currency>> =
            AppResult.Success(byId.values.filter { it.isActive })

        override suspend fun listAll(): AppResult<List<Currency>> = AppResult.Success(byId.values.toList())
    }

    private class FakeTransactionBalanceReadRepo(
        private val entries: List<DeltaEntry>,
    ) : TransactionReadRepository {
        var singleQueries: Int = 0
        var batchSubsetQueries: Int = 0
        var batchAllQueries: Int = 0

        fun resetCounters() {
            singleQueries = 0
            batchSubsetQueries = 0
            batchAllQueries = 0
        }

        override suspend fun get(id: TransactionId): AppResult<TransactionRecord?> = AppResult.Success(null)

        override suspend fun getExchangeFact(id: TransactionId): AppResult<TransactionExchangeFact?> =
            AppResult.Success(null)

        override suspend fun getWithExchangeFact(id: TransactionId): AppResult<PersistedCategorizedTransaction?> =
            AppResult.Success(null)

        override suspend fun getOpeningBalanceByAccount(accountId: AccountId): AppResult<TransactionRecord?> =
            AppResult.Success(null)

        override suspend fun selectRawBalanceMinorForAccount(
            accountId: AccountId,
            asOfDate: HouseholdDate?,
        ): AppResult<Long> {
            singleQueries++
            val sum =
                entries
                    .filter { it.accountId == accountId && (asOfDate == null || it.financialDate <= asOfDate) }
                    .sumOf { it.deltaMinor }
            return AppResult.Success(sum)
        }

        override suspend fun selectRawBalancesMinorForAccounts(
            accountIds: Set<AccountId>,
            asOfDate: HouseholdDate?,
        ): AppResult<Map<AccountId, Long>> {
            batchSubsetQueries++
            val map =
                entries
                    .filter { it.accountId in accountIds && (asOfDate == null || it.financialDate <= asOfDate) }
                    .groupBy { it.accountId }
                    .mapValues { (_, list) -> list.sumOf { it.deltaMinor } }
            return AppResult.Success(map)
        }

        override suspend fun selectRawBalancesMinorForAllAccounts(
            asOfDate: HouseholdDate?,
        ): AppResult<Map<AccountId, Long>> {
            batchAllQueries++
            val map =
                entries
                    .filter { asOfDate == null || it.financialDate <= asOfDate }
                    .groupBy { it.accountId }
                    .mapValues { (_, list) -> list.sumOf { it.deltaMinor } }
            return AppResult.Success(map)
        }
    }
}
