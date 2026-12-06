package io.github.tks18.pfetl.household.feature.transactions.application

import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLifecycle
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryReadRepository
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryLifecycle
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedCategorizedTransaction
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeDerivation
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeFact
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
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
import kotlin.test.assertIs

class CreateExpenseUseCaseTest {
    private val accountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001")
    private val categoryId = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000001")
    private val transactionId = TransactionId.fromTrusted("40000000-0000-0000-0000-000000000001")
    private val now = EpochMillis(1_000L)
    private val date = HouseholdDate(2025, 2, 1)
    private val currency =
        Currency(
            id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001"),
            code = CurrencyCode.fromTrusted("INR"),
            name = "Indian Rupee",
            symbol = "₹",
            decimalScale = 2,
            symbolPosition = SymbolPosition.BEFORE,
            lifecycle = CurrencyLifecycle.ACTIVE,
            sortOrder = 0,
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
            sortOrder = 1,
        )
    private val account =
        Account(
            id = accountId,
            name = "Wallet",
            groupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001"),
            currencyId = currency.id,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 0,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = false,
            createdAt = now,
            updatedAt = now,
        )
    private val category =
        Category(
            id = categoryId,
            kind = CategoryKind.EXPENSE,
            name = "Groceries",
            parentId = null,
            sortOrder = 0,
            lifecycle = CategoryLifecycle.ACTIVE,
            visibleInSelectors = true,
            createdAt = now,
            updatedAt = now,
        )
    private val command = CreateExpenseCommand(accountId, categoryId, MoneyAmount(1_200L, currency.code), date, now)

    @Test
    fun create_expense_persists_one_posted_row_with_negative_delta_for_either_classification() =
        runSynchronousSuspend {
            for (classification in AccountClassification.entries) {
                val fixture = Fixture(selectedAccount = account.copy(classification = classification))
                val result = assertIs<AppResult.Success<CreatedTransaction>>(fixture.createExpense(command))

                assertEquals(transactionId, result.value.transactionId)
                assertEquals(
                    TransactionRecord(
                        id = transactionId,
                        kind = TransactionKind.EXPENSE,
                        status = TransactionStatus.POSTED,
                        financialDate = date,
                        occurredAt = now,
                        accountId = accountId,
                        currencyId = currency.id,
                        categoryId = categoryId,
                        enteredMinorUnits = 1_200L,
                        accountDeltaMinor = -1_200L,
                        createdAt = now,
                        updatedAt = now,
                    ),
                    fixture.inserted.single(),
                )
            }
        }

    @Test
    fun negative_expense_posts_with_the_same_category_and_positive_delta() =
        runSynchronousSuspend {
            for (classification in AccountClassification.entries) {
                val fixture = Fixture(selectedAccount = account.copy(classification = classification))
                val rebate =
                    command.copy(
                        amountSpec = CategorizedAmountSpec.AccountCurrency(MoneyAmount(-2_500L, currency.code)),
                    )
                val result = assertIs<AppResult.Success<CreatedTransaction>>(fixture.createExpense(rebate))

                val posted = fixture.inserted.single()
                assertEquals(result.value.transactionId, posted.id)
                assertEquals(TransactionKind.EXPENSE, posted.kind)
                assertEquals(TransactionStatus.POSTED, posted.status)
                assertEquals(categoryId, posted.categoryId)
                assertEquals(-2_500L, posted.enteredMinorUnits)
                assertEquals(2_500L, posted.accountDeltaMinor)
            }
        }

    @Test
    fun zero_and_unnegatable_amounts_are_rejected_before_insert() =
        runSynchronousSuspend {
            val fixture = Fixture()
            for (amount in listOf(0L, Long.MIN_VALUE)) {
                val error =
                    assertIs<AppResult.Failure>(
                        fixture.createExpense(
                            command.copy(
                                amountSpec = CategorizedAmountSpec.AccountCurrency(MoneyAmount(amount, currency.code)),
                            ),
                        ),
                    ).error
                val validation = assertIs<AppError.Validation>(error)
                assertEquals("enteredAmountMinor", validation.field)
                assertEquals(ValidationReason.OUT_OF_RANGE, validation.reason)
            }
            assertEquals(emptyList(), fixture.inserted)
        }

    @Test
    fun income_archived_and_hidden_categories_are_rejected() =
        runSynchronousSuspend {
            val ineligibleCategories =
                listOf(
                    category.copy(kind = CategoryKind.INCOME),
                    category.copy(lifecycle = CategoryLifecycle.ARCHIVED),
                    category.copy(visibleInSelectors = false),
                )
            for (ineligible in ineligibleCategories) {
                val fixture = Fixture(selectedCategory = ineligible)
                assertInvalidField(fixture, command, "categoryId")
            }
        }

    @Test
    fun archived_and_hidden_accounts_are_rejected() =
        runSynchronousSuspend {
            val ineligibleAccounts =
                listOf(account.copy(lifecycle = AccountLifecycle.ARCHIVED), account.copy(visibleInSelectors = false))
            for (ineligible in ineligibleAccounts) {
                assertInvalidField(Fixture(selectedAccount = ineligible), command, "accountId")
            }
        }

    @Test
    fun currency_mismatch_is_rejected() =
        runSynchronousSuspend {
            val wrongCurrency = MoneyAmount(1_200L, CurrencyCode.fromTrusted("USD"))
            assertInvalidField(
                Fixture(),
                command.copy(amountSpec = CategorizedAmountSpec.AccountCurrency(wrongCurrency)),
                "enteredAmount",
            )
        }

    @Test
    fun missing_references_are_rejected() =
        runSynchronousSuspend {
            val missingReferences =
                listOf(
                    "Account" to Fixture(selectedAccount = null),
                    "Currency" to Fixture(selectedCurrency = null),
                    "Category" to Fixture(selectedCategory = null),
                )
            for ((entity, fixture) in missingReferences) {
                val error = assertIs<AppResult.Failure>(fixture.createExpense(command)).error
                assertEquals(entity, assertIs<AppError.NotFound>(error).entityKind)
                assertEquals(emptyList(), fixture.inserted)
            }
        }

    @Test
    fun persistence_failure_is_returned_without_a_created_identity() =
        runSynchronousSuspend {
            val failure = AppError.StorageFailure("transaction.insert", "Simulated write failure.")
            val fixture = Fixture(insertFailure = failure)

            assertEquals(AppResult.Failure(failure), fixture.createExpense(command))
            assertEquals(emptyList(), fixture.inserted)
        }

    @Test
    fun cross_currency_expense_and_negative_rebate_persist_account_delta_and_exchange_fact() =
        runSynchronousSuspend {
            val fixture =
                Fixture(
                    selectedAccount = account.copy(classification = AccountClassification.LIABILITY),
                    foreignCurrencies = listOf(usd),
                )
            val spendCommand =
                command.copy(
                    amountSpec =
                        CategorizedAmountSpec.ForeignCurrencyByRate(
                            foreignAmount = MoneyAmount(2_000L, usd.code),
                            accountCurrency = currency.code,
                            rate = ExactRate(85_500_000L, 6),
                        ),
                )
            val spendReceipt =
                assertIs<AppResult.Success<CreatedTransaction>>(
                    fixture.createExpense(spendCommand),
                ).value
            val spendFact = fixture.insertedFacts[spendReceipt.transactionId]
            assertEquals(spendFact, spendReceipt.exchangeFact)
            assertEquals(MoneyAmount(2_000L, usd.code), spendFact?.foreignAmount)
            assertEquals(MoneyAmount(171_000L, currency.code), spendFact?.accountAmount)
            assertEquals(TransactionExchangeDerivation.FOREIGN_AMOUNT_AND_RATE, spendFact?.derivation)
            assertEquals(171_000L, fixture.inserted.first().enteredMinorUnits)
            assertEquals(-171_000L, fixture.inserted.first().accountDeltaMinor)

            val rebateCommand =
                command.copy(
                    amountSpec =
                        CategorizedAmountSpec.ForeignCurrencyAmounts(
                            foreignAmount = MoneyAmount(-500L, usd.code),
                            accountAmount = MoneyAmount(-42_750L, currency.code),
                        ),
                )
            val rebateReceipt =
                assertIs<AppResult.Success<CreatedTransaction>>(fixture.createExpense(rebateCommand)).value
            assertEquals(-42_750L, fixture.inserted[1].enteredMinorUnits)
            assertEquals(42_750L, fixture.inserted[1].accountDeltaMinor)
            assertEquals("85.5", rebateReceipt.exchangeFact?.exactRate?.toDecimalString())
        }

    private suspend fun assertInvalidField(
        fixture: Fixture,
        input: CreateExpenseCommand,
        field: String,
    ) {
        val error = assertIs<AppResult.Failure>(fixture.createExpense(input)).error
        val validation = assertIs<AppError.Validation>(error)
        assertEquals(field, validation.field)
        assertEquals(ValidationReason.INVALID_STATE, validation.reason)
        assertEquals(emptyList(), fixture.inserted)
    }

    private inner class Fixture(
        selectedAccount: Account? = account,
        selectedCurrency: Currency? = currency,
        selectedCategory: Category? = category,
        foreignCurrencies: List<Currency> = emptyList(),
        insertFailure: AppError? = null,
    ) {
        val inserted = mutableListOf<TransactionRecord>()
        val insertedFacts = mutableMapOf<TransactionId, TransactionExchangeFact>()

        private val accounts =
            object : AccountReadRepository {
                override suspend fun get(id: AccountId): AppResult<Account?> =
                    AppResult.Success(selectedAccount?.takeIf { it.id == id })

                override suspend fun listByIds(ids: Set<AccountId>): AppResult<List<Account>> = unused()

                override suspend fun listByGroup(groupId: AccountGroupId): AppResult<List<Account>> = unused()

                override suspend fun listAll(): AppResult<List<Account>> = unused()

                override suspend fun listActive(): AppResult<List<Account>> = unused()

                override suspend fun listSelectable(): AppResult<List<Account>> = unused()

                override suspend fun listIncludedInTotals(): AppResult<List<Account>> = unused()

                override suspend fun listArchived(): AppResult<List<Account>> = unused()
            }

        private val currencies =
            object : CurrencyReadRepository {
                override suspend fun get(id: CurrencyId): AppResult<Currency?> =
                    AppResult.Success(selectedCurrency?.takeIf { it.id == id })

                override suspend fun getByCode(code: CurrencyCode): AppResult<Currency?> =
                    AppResult.Success(
                        (listOfNotNull(selectedCurrency) + foreignCurrencies).firstOrNull { it.code == code },
                    )

                override suspend fun listActive(): AppResult<List<Currency>> = unused()

                override suspend fun listAll(): AppResult<List<Currency>> = unused()
            }

        private val categories =
            object : CategoryReadRepository {
                override suspend fun get(id: CategoryId): AppResult<Category?> =
                    AppResult.Success(selectedCategory?.takeIf { it.id == id })

                override suspend fun listRoots(
                    kind: CategoryKind,
                    includeArchived: Boolean,
                ): AppResult<List<Category>> = unused()

                override suspend fun listSelectableRoots(kind: CategoryKind): AppResult<List<Category>> = unused()

                override suspend fun listChildren(
                    parentId: CategoryId,
                    includeArchived: Boolean,
                ): AppResult<List<Category>> = unused()

                override suspend fun listSelectableChildren(parentId: CategoryId): AppResult<List<Category>> = unused()

                override suspend fun isReferenced(id: CategoryId): AppResult<Boolean> = unused()
            }

        private val transactions =
            object : TransactionRepository {
                override suspend fun insert(record: TransactionRecord): AppResult<Unit> =
                    insertWithExchangeFact(record, exchangeFact = null)

                override suspend fun insertWithExchangeFact(
                    record: TransactionRecord,
                    exchangeFact: TransactionExchangeFact?,
                ): AppResult<Unit> {
                    if (insertFailure != null) return AppResult.Failure(insertFailure)
                    inserted.add(record)
                    if (exchangeFact != null) {
                        insertedFacts[record.id] = exchangeFact
                    }
                    return AppResult.Success(Unit)
                }

                override suspend fun get(id: TransactionId): AppResult<TransactionRecord?> = unused()

                override suspend fun getExchangeFact(id: TransactionId): AppResult<TransactionExchangeFact?> = unused()

                override suspend fun getWithExchangeFact(
                    id: TransactionId,
                ): AppResult<PersistedCategorizedTransaction?> = unused()

                override suspend fun getOpeningBalanceByAccount(accountId: AccountId): AppResult<TransactionRecord?> =
                    unused()

                override suspend fun selectRawBalanceMinorForAccount(
                    accountId: AccountId,
                    asOfDate: HouseholdDate?,
                ): AppResult<Long> = unused()

                override suspend fun selectRawBalancesMinorForAccounts(
                    accountIds: Set<AccountId>,
                    asOfDate: HouseholdDate?,
                ): AppResult<Map<AccountId, Long>> = unused()

                override suspend fun selectRawBalancesMinorForAllAccounts(
                    asOfDate: HouseholdDate?,
                ): AppResult<Map<AccountId, Long>> = unused()

                override suspend fun update(record: TransactionRecord): AppResult<TransactionRecord> = unused()

                override suspend fun updateWithExchangeFact(
                    record: TransactionRecord,
                    exchangeFact: TransactionExchangeFact?,
                ): AppResult<PersistedCategorizedTransaction> = unused()

                override suspend fun void(
                    id: TransactionId,
                    voidedAt: EpochMillis,
                ): AppResult<TransactionRecord> = unused()

                override suspend fun insertOpeningBalance(record: TransactionRecord): AppResult<Unit> = unused()

                override suspend fun updateOpeningBalancePreservingId(
                    accountId: AccountId,
                    expectedTransactionId: TransactionId?,
                    financialDate: HouseholdDate,
                    occurredAt: EpochMillis?,
                    rawBookBalance: MoneyAmount,
                    updatedAt: EpochMillis,
                ): AppResult<TransactionRecord> = unused()
            }

        val createExpense =
            CreateExpenseUseCase(
                transactions = transactions,
                accounts = accounts,
                currencies = currencies,
                categories = categories,
                idGenerator = { transactionId.value },
                clock =
                    object : HouseholdClock {
                        override fun now(): EpochMillis = now

                        override fun today(): HouseholdDate = date

                        override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
                    },
            )
    }

    private fun unused(): Nothing = error("Unexpected repository call during expense creation.")

    private fun runSynchronousSuspend(block: suspend () -> Unit) {
        var completionResult: Result<Unit>? = null
        block.startCoroutine(
            Continuation(EmptyCoroutineContext) { result ->
                completionResult = result
            },
        )
        completionResult?.getOrThrow() ?: error("Suspend test body did not complete synchronously.")
    }
}
