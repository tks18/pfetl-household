package io.github.tks18.pfetl.household.feature.transactions.application

import io.github.tks18.pfetl.household.feature.accounts.application.AccountBalanceService
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountRawBalance
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryReadRepository
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryLifecycle
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.RateDirection
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.CanonicalTransactionPolicy
import io.github.tks18.pfetl.household.feature.transactions.domain.DerivedTransactionSemantics
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedCategorizedTransaction
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeDerivation
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeFact
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionPolicy
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.ExactRoundingMode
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CreateIncomeUseCaseTest {
    private val cashGroupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001")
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

    private val activeSelectableAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001")
    private val excludedFromTotalsAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000002")
    private val hiddenAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000003")
    private val archivedAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000004")

    private val activeSelectableAccount =
        Account(
            id = activeSelectableAccountId,
            name = "Salary Bank",
            groupId = cashGroupId,
            currencyId = inrId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 0,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val excludedFromTotalsAccount =
        Account(
            id = excludedFromTotalsAccountId,
            name = "Excluded Wallet",
            groupId = cashGroupId,
            currencyId = inrId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 1,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = false,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val hiddenAccount =
        Account(
            id = hiddenAccountId,
            name = "Hidden Wallet",
            groupId = cashGroupId,
            currencyId = inrId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 2,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = false,
            includeInTotals = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val archivedAccount =
        Account(
            id = archivedAccountId,
            name = "Closed Bank",
            groupId = cashGroupId,
            currencyId = inrId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 3,
            lifecycle = AccountLifecycle.ARCHIVED,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(600L),
        )

    private val activeIncomeCategoryId = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000001")
    private val archivedIncomeCategoryId = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000002")
    private val hiddenIncomeCategoryId = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000003")
    private val activeExpenseCategoryId = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000004")

    private val activeIncomeCategory =
        Category(
            id = activeIncomeCategoryId,
            kind = CategoryKind.INCOME,
            name = "Salary",
            parentId = null,
            sortOrder = 0,
            lifecycle = CategoryLifecycle.ACTIVE,
            visibleInSelectors = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val archivedIncomeCategory =
        Category(
            id = archivedIncomeCategoryId,
            kind = CategoryKind.INCOME,
            name = "Old Stipend",
            parentId = null,
            sortOrder = 1,
            lifecycle = CategoryLifecycle.ARCHIVED,
            visibleInSelectors = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(600L),
        )
    private val hiddenIncomeCategory =
        Category(
            id = hiddenIncomeCategoryId,
            kind = CategoryKind.INCOME,
            name = "Hidden Bonus",
            parentId = null,
            sortOrder = 2,
            lifecycle = CategoryLifecycle.ACTIVE,
            visibleInSelectors = false,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(600L),
        )
    private val activeExpenseCategory =
        Category(
            id = activeExpenseCategoryId,
            kind = CategoryKind.EXPENSE,
            name = "Groceries",
            parentId = null,
            sortOrder = 0,
            lifecycle = CategoryLifecycle.ACTIVE,
            visibleInSelectors = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )

    @Test
    fun create_income_persists_one_posted_row() =
        runSynchronousSuspend {
            val env = TestEnvironment()
            val created =
                assertIs<AppResult.Success<CreatedTransaction>>(
                    env.createIncome(
                        CreateIncomeCommand(
                            accountId = activeSelectableAccountId,
                            categoryId = activeIncomeCategoryId,
                            amount = MoneyAmount(150_000L, inr.code),
                            financialDate = HouseholdDate(2025, 2, 1),
                            occurredAt = EpochMillis(1_738_368_000_000L),
                        ),
                    ),
                ).value

            assertEquals(1, env.transactions.storedRecords().size)
            val saved =
                assertNotNull(
                    assertIs<AppResult.Success<TransactionRecord?>>(env.transactions.get(created.transactionId)).value,
                )
            assertEquals(TransactionKind.INCOME, saved.kind)
            assertEquals(TransactionStatus.POSTED, saved.status)
            assertEquals(activeSelectableAccountId, saved.accountId)
            assertEquals(inrId, saved.currencyId)
            assertEquals(activeIncomeCategoryId, saved.categoryId)
            assertEquals(HouseholdDate(2025, 2, 1), saved.financialDate)
            assertEquals(EpochMillis(1_738_368_000_000L), saved.occurredAt)
            assertEquals(150_000L, saved.enteredMinorUnits)
            assertEquals(150_000L, saved.accountDeltaMinor)
            assertNull(saved.voidedAt)
        }

    @Test
    fun income_uses_injected_transaction_id() =
        runSynchronousSuspend {
            val expectedId = "41000000-0000-0000-0000-000000000777"
            val env = TestEnvironment(fixedId = expectedId)
            val created =
                assertIs<AppResult.Success<CreatedTransaction>>(
                    env.createIncome(
                        CreateIncomeCommand(
                            accountId = activeSelectableAccountId,
                            categoryId = activeIncomeCategoryId,
                            amount = MoneyAmount(1_000L, inr.code),
                            financialDate = HouseholdDate(2025, 2, 1),
                        ),
                    ),
                ).value

            assertEquals(TransactionId.fromTrusted(expectedId), created.transactionId)
            assertNotNull(
                assertIs<AppResult.Success<TransactionRecord?>>(
                    env.transactions.get(TransactionId.fromTrusted(expectedId)),
                ).value,
            )
        }

    @Test
    fun income_uses_injected_clock() =
        runSynchronousSuspend {
            val env = TestEnvironment()
            env.clock.nowMillis = EpochMillis(9_876_543L)
            val created =
                assertIs<AppResult.Success<CreatedTransaction>>(
                    env.createIncome(
                        CreateIncomeCommand(
                            accountId = activeSelectableAccountId,
                            categoryId = activeIncomeCategoryId,
                            amount = MoneyAmount(2_500L, inr.code),
                            financialDate = HouseholdDate(2025, 2, 2),
                        ),
                    ),
                ).value

            val saved =
                assertNotNull(
                    assertIs<AppResult.Success<TransactionRecord?>>(env.transactions.get(created.transactionId)).value,
                )
            assertEquals(EpochMillis(9_876_543L), saved.createdAt)
            assertEquals(EpochMillis(9_876_543L), saved.updatedAt)
        }

    @Test
    fun income_account_delta_equals_signed_entered_amount() =
        runSynchronousSuspend {
            val env = TestEnvironment()
            val policySpy = SpyTransactionPolicy()
            val createWithSpy =
                CreateIncomeUseCase(
                    transactions = env.transactions,
                    accounts = env.accounts,
                    currencies = env.currencies,
                    categories = env.categories,
                    idGenerator = env.idGen,
                    clock = env.clock,
                    policy = policySpy,
                )

            val positiveResult =
                assertIs<AppResult.Success<CreatedTransaction>>(
                    createWithSpy(
                        CreateIncomeCommand(
                            accountId = activeSelectableAccountId,
                            categoryId = activeIncomeCategoryId,
                            amount = MoneyAmount(12_345L, inr.code),
                            financialDate = HouseholdDate(2025, 2, 3),
                        ),
                    ),
                ).value
            val positiveRow =
                assertNotNull(
                    assertIs<AppResult.Success<TransactionRecord?>>(
                        env.transactions.get(positiveResult.transactionId),
                    ).value,
                )
            assertEquals(12_345L, positiveRow.enteredMinorUnits)
            assertEquals(12_345L, positiveRow.accountDeltaMinor)

            // Negative INCOME is a supported correction/deduction against an INCOME category
            val correctionResult =
                assertIs<AppResult.Success<CreatedTransaction>>(
                    createWithSpy(
                        CreateIncomeCommand(
                            accountId = activeSelectableAccountId,
                            categoryId = activeIncomeCategoryId,
                            amount = MoneyAmount(-2_000L, inr.code),
                            financialDate = HouseholdDate(2025, 2, 4),
                        ),
                    ),
                ).value
            val correctionRow =
                assertNotNull(
                    assertIs<AppResult.Success<TransactionRecord?>>(
                        env.transactions.get(correctionResult.transactionId),
                    ).value,
                )
            assertEquals(TransactionKind.INCOME, correctionRow.kind)
            assertEquals(activeIncomeCategoryId, correctionRow.categoryId)
            assertEquals(-2_000L, correctionRow.enteredMinorUnits)
            assertEquals(-2_000L, correctionRow.accountDeltaMinor)
            assertEquals(listOf(TransactionKind.INCOME, TransactionKind.INCOME), policySpy.recordedKinds)
        }

    @Test
    fun income_immediately_increases_account_balance() =
        runSynchronousSuspend {
            val env = TestEnvironment()
            val before =
                assertIs<AppResult.Success<AccountRawBalance>>(
                    env.balanceService.getRawBalance(activeSelectableAccountId),
                ).value
            assertEquals(0L, before.amount.minorUnits)

            assertIs<AppResult.Success<CreatedTransaction>>(
                env.createIncome(
                    CreateIncomeCommand(
                        accountId = activeSelectableAccountId,
                        categoryId = activeIncomeCategoryId,
                        amount = MoneyAmount(100_000L, inr.code),
                        financialDate = HouseholdDate(2025, 2, 1),
                    ),
                ),
            )
            val after =
                assertIs<AppResult.Success<AccountRawBalance>>(
                    env.balanceService.getRawBalance(activeSelectableAccountId),
                ).value
            assertEquals(100_000L, after.amount.minorUnits)
        }

    @Test
    fun missing_account_currency_and_category_rejected() =
        runSynchronousSuspend {
            val env = TestEnvironment()
            val missingAccount =
                env.createIncome(
                    CreateIncomeCommand(
                        accountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000999"),
                        categoryId = activeIncomeCategoryId,
                        amount = MoneyAmount(1_000L, inr.code),
                        financialDate = HouseholdDate(2025, 2, 1),
                    ),
                )
            assertIs<AppError.NotFound>(assertIs<AppResult.Failure>(missingAccount).error)

            val missingCategory =
                env.createIncome(
                    CreateIncomeCommand(
                        accountId = activeSelectableAccountId,
                        categoryId = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000999"),
                        amount = MoneyAmount(1_000L, inr.code),
                        financialDate = HouseholdDate(2025, 2, 1),
                    ),
                )
            assertIs<AppError.NotFound>(assertIs<AppResult.Failure>(missingCategory).error)
            assertTrue(env.transactions.storedRecords().isEmpty())
        }

    @Test
    fun inactive_account_rejected() =
        runSynchronousSuspend {
            val env = TestEnvironment()
            val failure =
                assertIs<AppResult.Failure>(
                    env.createIncome(
                        CreateIncomeCommand(
                            accountId = archivedAccountId,
                            categoryId = activeIncomeCategoryId,
                            amount = MoneyAmount(1_000L, inr.code),
                            financialDate = HouseholdDate(2025, 2, 1),
                        ),
                    ),
                ).error
            val validation = assertIs<AppError.Validation>(failure)
            assertEquals("accountId", validation.field)
            assertEquals(ValidationReason.INVALID_STATE, validation.reason)
            assertTrue(env.transactions.storedRecords().isEmpty())
        }

    @Test
    fun hidden_account_rejected_for_new_entry() =
        runSynchronousSuspend {
            val env = TestEnvironment()
            val failure =
                assertIs<AppResult.Failure>(
                    env.createIncome(
                        CreateIncomeCommand(
                            accountId = hiddenAccountId,
                            categoryId = activeIncomeCategoryId,
                            amount = MoneyAmount(1_000L, inr.code),
                            financialDate = HouseholdDate(2025, 2, 1),
                        ),
                    ),
                ).error
            val validation = assertIs<AppError.Validation>(failure)
            assertEquals("accountId", validation.field)
            assertEquals(ValidationReason.INVALID_STATE, validation.reason)
            assertTrue(env.transactions.storedRecords().isEmpty())
        }

    @Test
    fun include_in_totals_false_account_still_allowed() =
        runSynchronousSuspend {
            val env = TestEnvironment()
            val created =
                assertIs<AppResult.Success<CreatedTransaction>>(
                    env.createIncome(
                        CreateIncomeCommand(
                            accountId = excludedFromTotalsAccountId,
                            categoryId = activeIncomeCategoryId,
                            amount = MoneyAmount(4_200L, inr.code),
                            financialDate = HouseholdDate(2025, 2, 1),
                        ),
                    ),
                ).value
            val saved =
                assertNotNull(
                    assertIs<AppResult.Success<TransactionRecord?>>(env.transactions.get(created.transactionId)).value,
                )
            assertEquals(4_200L, saved.accountDeltaMinor)
            assertEquals(
                4_200L,
                assertIs<AppResult.Success<AccountRawBalance>>(
                    env.balanceService.getRawBalance(excludedFromTotalsAccountId),
                ).value.amount.minorUnits,
            )
        }

    @Test
    fun expense_category_rejected() =
        runSynchronousSuspend {
            val env = TestEnvironment()
            val failure =
                assertIs<AppResult.Failure>(
                    env.createIncome(
                        CreateIncomeCommand(
                            accountId = activeSelectableAccountId,
                            categoryId = activeExpenseCategoryId,
                            amount = MoneyAmount(1_000L, inr.code),
                            financialDate = HouseholdDate(2025, 2, 1),
                        ),
                    ),
                ).error
            val validation = assertIs<AppError.Validation>(failure)
            assertEquals("categoryId", validation.field)
            assertEquals(ValidationReason.INVALID_STATE, validation.reason)
            assertTrue(env.transactions.storedRecords().isEmpty())
        }

    @Test
    fun archived_income_category_rejected() =
        runSynchronousSuspend {
            val env = TestEnvironment()
            val failure =
                assertIs<AppResult.Failure>(
                    env.createIncome(
                        CreateIncomeCommand(
                            accountId = activeSelectableAccountId,
                            categoryId = archivedIncomeCategoryId,
                            amount = MoneyAmount(1_000L, inr.code),
                            financialDate = HouseholdDate(2025, 2, 1),
                        ),
                    ),
                ).error
            val validation = assertIs<AppError.Validation>(failure)
            assertEquals("categoryId", validation.field)
            assertEquals(ValidationReason.INVALID_STATE, validation.reason)
            assertTrue(env.transactions.storedRecords().isEmpty())
        }

    @Test
    fun hidden_income_category_rejected() =
        runSynchronousSuspend {
            val env = TestEnvironment()
            val failure =
                assertIs<AppResult.Failure>(
                    env.createIncome(
                        CreateIncomeCommand(
                            accountId = activeSelectableAccountId,
                            categoryId = hiddenIncomeCategoryId,
                            amount = MoneyAmount(1_000L, inr.code),
                            financialDate = HouseholdDate(2025, 2, 1),
                        ),
                    ),
                ).error
            val validation = assertIs<AppError.Validation>(failure)
            assertEquals("categoryId", validation.field)
            assertEquals(ValidationReason.INVALID_STATE, validation.reason)
            assertTrue(env.transactions.storedRecords().isEmpty())
        }

    @Test
    fun currency_mismatch_rejected() =
        runSynchronousSuspend {
            val env = TestEnvironment()
            val failure =
                assertIs<AppResult.Failure>(
                    env.createIncome(
                        CreateIncomeCommand(
                            accountId = activeSelectableAccountId,
                            categoryId = activeIncomeCategoryId,
                            amount = MoneyAmount(1_000L, usd.code),
                            financialDate = HouseholdDate(2025, 2, 1),
                        ),
                    ),
                ).error
            val validation = assertIs<AppError.Validation>(failure)
            assertEquals("enteredAmount", validation.field)
            assertEquals(ValidationReason.INVALID_STATE, validation.reason)
            assertTrue(env.transactions.storedRecords().isEmpty())
        }

    @Test
    fun zero_income_rejected() =
        runSynchronousSuspend {
            val env = TestEnvironment()
            val failure =
                assertIs<AppResult.Failure>(
                    env.createIncome(
                        CreateIncomeCommand(
                            accountId = activeSelectableAccountId,
                            categoryId = activeIncomeCategoryId,
                            amount = MoneyAmount(0L, inr.code),
                            financialDate = HouseholdDate(2025, 2, 1),
                        ),
                    ),
                ).error
            val validation = assertIs<AppError.Validation>(failure)
            assertEquals("enteredAmountMinor", validation.field)
            assertEquals(ValidationReason.OUT_OF_RANGE, validation.reason)
            assertTrue(env.transactions.storedRecords().isEmpty())
        }

    @Test
    fun persistence_failure_leaves_no_row() =
        runSynchronousSuspend {
            val env = TestEnvironment()
            env.transactions.nextInsertFailure =
                AppError.StorageFailure(
                    operation = "transaction.insert",
                    message = "Simulated SQLite I/O failure before commit.",
                )

            val failure =
                assertIs<AppResult.Failure>(
                    env.createIncome(
                        CreateIncomeCommand(
                            accountId = activeSelectableAccountId,
                            categoryId = activeIncomeCategoryId,
                            amount = MoneyAmount(5_000L, inr.code),
                            financialDate = HouseholdDate(2025, 2, 1),
                        ),
                    ),
                ).error

            assertIs<AppError.StorageFailure>(failure)
            assertTrue(env.transactions.storedRecords().isEmpty())
            assertEquals(
                0L,
                assertIs<AppResult.Success<AccountRawBalance>>(
                    env.balanceService.getRawBalance(activeSelectableAccountId),
                ).value.amount.minorUnits,
            )
        }

    @Test
    fun cross_currency_income_with_explicit_amounts_and_negative_correction_persist_facts_and_account_balance() =
        runSynchronousSuspend {
            val env = TestEnvironment()
            val foreignReceipt =
                assertIs<AppResult.Success<CreatedTransaction>>(
                    env.createIncome(
                        CreateIncomeCommand(
                            accountId = activeSelectableAccountId,
                            categoryId = activeIncomeCategoryId,
                            amountSpec =
                                CategorizedAmountSpec.ForeignCurrencyAmounts(
                                    foreignAmount = MoneyAmount(10_000L, usd.code),
                                    accountAmount = MoneyAmount(855_000L, inr.code),
                                ),
                            financialDate = HouseholdDate(2025, 2, 2),
                        ),
                    ),
                ).value

            val fact = assertNotNull(foreignReceipt.exchangeFact)
            assertEquals(usdId, fact.foreignCurrencyId)
            assertEquals(inrId, fact.accountCurrencyId)
            assertEquals(MoneyAmount(10_000L, usd.code), fact.foreignAmount)
            assertEquals(MoneyAmount(855_000L, inr.code), fact.accountAmount)
            assertEquals("85.5", fact.exactRate.toDecimalString())
            assertEquals(TransactionExchangeDerivation.EXPLICIT_AMOUNTS, fact.derivation)
            assertEquals(fact, env.transactions.storedExchangeFacts()[foreignReceipt.transactionId])

            val record = assertNotNull(env.transactions.storedRecords().singleOrNull())
            assertEquals(inrId, record.currencyId)
            assertEquals(855_000L, record.enteredMinorUnits)
            assertEquals(855_000L, record.accountDeltaMinor)

            val correction =
                assertIs<AppResult.Success<CreatedTransaction>>(
                    env.createIncome(
                        CreateIncomeCommand(
                            accountId = activeSelectableAccountId,
                            categoryId = activeIncomeCategoryId,
                            amountSpec =
                                CategorizedAmountSpec.ForeignCurrencyAmounts(
                                    foreignAmount = MoneyAmount(-2_000L, usd.code),
                                    accountAmount = MoneyAmount(-171_000L, inr.code),
                                ),
                            financialDate = HouseholdDate(2025, 2, 3),
                        ),
                    ),
                ).value
            val correctionFact = assertNotNull(correction.exchangeFact)
            assertEquals(-2_000L, correctionFact.foreignAmount.minorUnits)
            assertEquals(-171_000L, correctionFact.accountAmount.minorUnits)
            assertEquals("85.5", correctionFact.exactRate.toDecimalString())

            assertEquals(
                684_000L,
                assertIs<AppResult.Success<AccountRawBalance>>(
                    env.balanceService.getRawBalance(activeSelectableAccountId),
                ).value.amount.minorUnits,
            )
        }

    @Test
    fun cross_currency_income_by_rate_converts_with_exact_rounding_and_rejects_invalid_specs() =
        runSynchronousSuspend {
            val env = TestEnvironment()
            val rate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("83.335")).value
            val byRate =
                assertIs<AppResult.Success<CreatedTransaction>>(
                    env.createIncome(
                        CreateIncomeCommand(
                            accountId = activeSelectableAccountId,
                            categoryId = activeIncomeCategoryId,
                            amountSpec =
                                CategorizedAmountSpec.ForeignCurrencyByRate(
                                    foreignAmount = MoneyAmount(100L, usd.code),
                                    accountCurrency = inr.code,
                                    rate = rate,
                                ),
                            financialDate = HouseholdDate(2025, 2, 4),
                        ),
                    ),
                ).value

            val fact = assertNotNull(byRate.exchangeFact)
            assertEquals(MoneyAmount(8_334L, inr.code), fact.accountAmount)
            assertEquals(TransactionExchangeDerivation.FOREIGN_AMOUNT_AND_RATE, fact.derivation)
            assertEquals(ExactRoundingMode.HALF_UP, fact.roundingMode)
            assertTrue(fact.roundingDeltaMinor != 0L)

            val invalidSpecs =
                listOf(
                    CategorizedAmountSpec.ForeignCurrencyAmounts(
                        foreignAmount = MoneyAmount(1_000L, inr.code),
                        accountAmount = MoneyAmount(1_000L, inr.code),
                    ) to "foreignAmount",
                    CategorizedAmountSpec.ForeignCurrencyAmounts(
                        foreignAmount = MoneyAmount(1_000L, usd.code),
                        accountAmount = MoneyAmount(-85_500L, inr.code),
                    ) to "enteredAmountMinor",
                    CategorizedAmountSpec.ForeignCurrencyAmounts(
                        foreignAmount = MoneyAmount(1_000L, archivedEur.code),
                        accountAmount = MoneyAmount(90_000L, inr.code),
                    ) to "foreignCurrency",
                    CategorizedAmountSpec.ForeignCurrencyByRate(
                        foreignAmount = MoneyAmount(100L, usd.code),
                        accountCurrency = inr.code,
                        rate = rate,
                        rateDirection = RateDirection.INVERTED,
                    ) to "rateDirection",
                    CategorizedAmountSpec.ForeignCurrencyByRate(
                        foreignAmount = MoneyAmount(100L, usd.code),
                        accountCurrency = inr.code,
                        rate = rate,
                        rateBaseCurrency = inr.code,
                        rateQuoteCurrency = usd.code,
                    ) to "rateCurrencyPair",
                    CategorizedAmountSpec.ForeignCurrencyByRate(
                        foreignAmount = MoneyAmount(1L, usd.code),
                        accountCurrency = inr.code,
                        rate = ExactRate(1L, 3),
                    ) to "enteredAmountMinor",
                )
            for ((spec, expectedField) in invalidSpecs) {
                val failure =
                    assertIs<AppResult.Failure>(
                        env.createIncome(
                            CreateIncomeCommand(
                                accountId = activeSelectableAccountId,
                                categoryId = activeIncomeCategoryId,
                                amountSpec = spec,
                                financialDate = HouseholdDate(2025, 2, 5),
                            ),
                        ),
                    ).error
                assertEquals(expectedField, assertIs<AppError.Validation>(failure).field)
            }
            assertEquals(1, env.transactions.storedRecords().size)
        }

    private inner class TestEnvironment(
        private val fixedId: String? = null,
    ) {
        val clock = MutableFakeClock(EpochMillis(1_000L))
        private var counter = 1
        val idGen =
            IdGenerator {
                fixedId ?: run {
                    val suffix = (counter++).toString().padStart(12, '0')
                    "40000000-0000-0000-0000-$suffix"
                }
            }

        val transactions = FakeTransactionRepository()
        val accounts =
            object : AccountReadRepository {
                private val data =
                    mapOf(
                        activeSelectableAccountId to activeSelectableAccount,
                        excludedFromTotalsAccountId to excludedFromTotalsAccount,
                        hiddenAccountId to hiddenAccount,
                        archivedAccountId to archivedAccount,
                    )

                override suspend fun get(id: AccountId): AppResult<Account?> = AppResult.Success(data[id])

                override suspend fun listByIds(ids: Set<AccountId>): AppResult<List<Account>> =
                    AppResult.Success(data.values.filter { it.id in ids })

                override suspend fun listByGroup(groupId: AccountGroupId): AppResult<List<Account>> =
                    AppResult.Success(data.values.filter { it.groupId == groupId })

                override suspend fun listAll(): AppResult<List<Account>> = AppResult.Success(data.values.toList())

                override suspend fun listActive(): AppResult<List<Account>> =
                    AppResult.Success(data.values.filter { it.isActive })

                override suspend fun listSelectable(): AppResult<List<Account>> =
                    AppResult.Success(data.values.filter { it.isSelectableForNewActivity })

                override suspend fun listIncludedInTotals(): AppResult<List<Account>> =
                    AppResult.Success(data.values.filter { it.includeInTotals })

                override suspend fun listArchived(): AppResult<List<Account>> =
                    AppResult.Success(data.values.filter { it.isArchived })
            }
        val currencies =
            object : CurrencyReadRepository {
                private val data = mapOf(inrId to inr, usdId to usd, archivedEurId to archivedEur)

                override suspend fun get(id: CurrencyId): AppResult<Currency?> = AppResult.Success(data[id])

                override suspend fun getByCode(code: CurrencyCode): AppResult<Currency?> =
                    AppResult.Success(data.values.firstOrNull { it.code == code })

                override suspend fun listActive(): AppResult<List<Currency>> =
                    AppResult.Success(data.values.filter { it.isActive })

                override suspend fun listAll(): AppResult<List<Currency>> = AppResult.Success(data.values.toList())
            }
        val categories =
            object : CategoryReadRepository {
                private val data =
                    mapOf(
                        activeIncomeCategoryId to activeIncomeCategory,
                        archivedIncomeCategoryId to archivedIncomeCategory,
                        hiddenIncomeCategoryId to hiddenIncomeCategory,
                        activeExpenseCategoryId to activeExpenseCategory,
                    )

                override suspend fun get(id: CategoryId): AppResult<Category?> = AppResult.Success(data[id])

                override suspend fun listRoots(
                    kind: CategoryKind,
                    includeArchived: Boolean,
                ): AppResult<List<Category>> =
                    AppResult.Success(
                        data.values.filter {
                            it.kind == kind && it.parentId == null && (includeArchived || it.isActive)
                        },
                    )

                override suspend fun listSelectableRoots(kind: CategoryKind): AppResult<List<Category>> =
                    AppResult.Success(
                        data.values.filter { it.kind == kind && it.parentId == null && it.isSelectableForNewActivity },
                    )

                override suspend fun listChildren(
                    parentId: CategoryId,
                    includeArchived: Boolean,
                ): AppResult<List<Category>> =
                    AppResult.Success(
                        data.values.filter {
                            it.parentId == parentId && (includeArchived || it.isActive)
                        },
                    )

                override suspend fun listSelectableChildren(parentId: CategoryId): AppResult<List<Category>> =
                    AppResult.Success(
                        data.values.filter { it.parentId == parentId && it.isSelectableForNewActivity },
                    )

                override suspend fun isReferenced(id: CategoryId): AppResult<Boolean> =
                    AppResult.Success(transactions.storedRecords().any { it.categoryId == id })
            }

        val balanceService = AccountBalanceService(accounts, currencies, transactions)
        val createIncome = CreateIncomeUseCase(transactions, accounts, currencies, categories, idGen, clock)
    }

    private class SpyTransactionPolicy : TransactionPolicy {
        val recordedKinds = mutableListOf<TransactionKind>()

        override fun validateAndDerive(
            kind: TransactionKind,
            enteredAmountMinor: Long,
            account: Account,
            category: Category?,
        ): AppResult<DerivedTransactionSemantics> {
            recordedKinds.add(kind)
            return CanonicalTransactionPolicy.validateAndDerive(
                kind = kind,
                enteredAmountMinor = enteredAmountMinor,
                account = account,
                category = category,
            )
        }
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

    private class FakeTransactionRepository : TransactionRepository {
        private val byId = linkedMapOf<TransactionId, TransactionRecord>()
        private val exchangeFacts = linkedMapOf<TransactionId, TransactionExchangeFact>()
        var nextInsertFailure: AppError? = null

        fun storedRecords(): List<TransactionRecord> = byId.values.toList()

        fun storedExchangeFacts(): Map<TransactionId, TransactionExchangeFact> = exchangeFacts.toMap()

        override suspend fun get(id: TransactionId): AppResult<TransactionRecord?> = AppResult.Success(byId[id])

        override suspend fun getExchangeFact(id: TransactionId): AppResult<TransactionExchangeFact?> =
            AppResult.Success(exchangeFacts[id])

        override suspend fun getWithExchangeFact(id: TransactionId): AppResult<PersistedCategorizedTransaction?> =
            AppResult.Success(byId[id]?.let { PersistedCategorizedTransaction(it, exchangeFacts[id]) })

        override suspend fun getOpeningBalanceByAccount(accountId: AccountId): AppResult<TransactionRecord?> =
            AppResult.Success(
                byId.values.firstOrNull {
                    it.accountId == accountId &&
                        it.kind == TransactionKind.OPENING_BALANCE &&
                        it.status == TransactionStatus.POSTED
                },
            )

        override suspend fun selectRawBalanceMinorForAccount(
            accountId: AccountId,
            asOfDate: HouseholdDate?,
        ): AppResult<Long> =
            AppResult.Success(
                byId.values
                    .filter {
                        it.accountId == accountId &&
                            it.status == TransactionStatus.POSTED &&
                            (asOfDate == null || it.financialDate <= asOfDate)
                    }.sumOf { it.accountDeltaMinor },
            )

        override suspend fun selectRawBalancesMinorForAccounts(
            accountIds: Set<AccountId>,
            asOfDate: HouseholdDate?,
        ): AppResult<Map<AccountId, Long>> =
            AppResult.Success(
                byId.values
                    .filter {
                        it.accountId in accountIds &&
                            it.status == TransactionStatus.POSTED &&
                            (asOfDate == null || it.financialDate <= asOfDate)
                    }.groupBy { it.accountId }
                    .mapValues { (_, records) -> records.sumOf { it.accountDeltaMinor } },
            )

        override suspend fun selectRawBalancesMinorForAllAccounts(
            asOfDate: HouseholdDate?,
        ): AppResult<Map<AccountId, Long>> =
            AppResult.Success(
                byId.values
                    .filter {
                        it.status == TransactionStatus.POSTED &&
                            (asOfDate == null || it.financialDate <= asOfDate)
                    }.groupBy { it.accountId }
                    .mapValues { (_, records) -> records.sumOf { it.accountDeltaMinor } },
            )

        override suspend fun insert(record: TransactionRecord): AppResult<Unit> =
            insertWithExchangeFact(record, exchangeFact = null)

        override suspend fun insertWithExchangeFact(
            record: TransactionRecord,
            exchangeFact: TransactionExchangeFact?,
        ): AppResult<Unit> {
            val forcedFailure = nextInsertFailure
            if (forcedFailure != null) {
                nextInsertFailure = null
                return AppResult.Failure(forcedFailure)
            }
            if (byId.containsKey(record.id)) {
                return AppResult.Failure(
                    AppError.Conflict(
                        reason = "duplicate_transaction_id",
                        message = "Duplicate transaction id '${record.id.value}'",
                    ),
                )
            }
            byId[record.id] = record
            if (exchangeFact != null) {
                exchangeFacts[record.id] = exchangeFact
            }
            return AppResult.Success(Unit)
        }

        override suspend fun update(record: TransactionRecord): AppResult<TransactionRecord> {
            byId[record.id] = record
            return AppResult.Success(record)
        }

        override suspend fun updateWithExchangeFact(
            record: TransactionRecord,
            exchangeFact: TransactionExchangeFact?,
        ): AppResult<PersistedCategorizedTransaction> {
            byId[record.id] = record
            if (exchangeFact != null) {
                exchangeFacts[record.id] = exchangeFact
            } else {
                exchangeFacts.remove(record.id)
            }
            return AppResult.Success(PersistedCategorizedTransaction(record, exchangeFact))
        }

        override suspend fun void(
            id: TransactionId,
            voidedAt: EpochMillis,
        ): AppResult<TransactionRecord> {
            val existing =
                byId[id]
                    ?: return AppResult.Failure(
                        AppError.NotFound(
                            entityKind = "Transaction",
                            identifier = id.value,
                        ),
                    )
            return when (val voided = existing.markVoided(voidedAt)) {
                is AppResult.Success -> {
                    byId[id] = voided.value
                    voided
                }

                is AppResult.Failure -> voided
            }
        }

        override suspend fun insertOpeningBalance(record: TransactionRecord): AppResult<Unit> = insert(record)

        override suspend fun updateOpeningBalancePreservingId(
            accountId: AccountId,
            expectedTransactionId: TransactionId?,
            financialDate: HouseholdDate,
            occurredAt: EpochMillis?,
            rawBookBalance: MoneyAmount,
            updatedAt: EpochMillis,
        ): AppResult<TransactionRecord> =
            AppResult.Failure(
                AppError.NotFound(
                    entityKind = "OpeningBalance",
                    identifier = expectedTransactionId?.value ?: accountId.value,
                ),
            )
    }
}
