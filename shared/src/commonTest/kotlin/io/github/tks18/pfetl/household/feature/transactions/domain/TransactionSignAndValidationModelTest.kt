package io.github.tks18.pfetl.household.feature.transactions.domain

import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLedgerProjection
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLedgerSemantics
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLifecycle
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TransactionSignAndValidationModelTest {
    private val groupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001")
    private val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
    private val usdId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002")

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

    private val assetAccount =
        Account(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001"),
            name = "Household Cash",
            groupId = groupId,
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
    private val liabilityAccount =
        Account(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000002"),
            name = "Rewards Credit Card",
            groupId = groupId,
            currencyId = inrId,
            classification = AccountClassification.LIABILITY,
            behavior = AccountBehavior.CREDIT_CARD,
            sortOrder = 1,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val archivedAccount =
        Account(
            id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000003"),
            name = "Closed Card",
            groupId = groupId,
            currencyId = inrId,
            classification = AccountClassification.LIABILITY,
            behavior = AccountBehavior.CREDIT_CARD,
            sortOrder = 2,
            lifecycle = AccountLifecycle.ARCHIVED,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(600L),
        )

    private val incomeCategory =
        Category(
            id = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000001"),
            kind = CategoryKind.INCOME,
            name = "Salary",
            parentId = null,
            sortOrder = 0,
            lifecycle = CategoryLifecycle.ACTIVE,
            visibleInSelectors = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val incomeChildCategory =
        Category(
            id = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000002"),
            kind = CategoryKind.INCOME,
            name = "Tax Withheld Adjustment",
            parentId = incomeCategory.id,
            sortOrder = 0,
            lifecycle = CategoryLifecycle.ACTIVE,
            visibleInSelectors = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val expenseCategory =
        Category(
            id = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000003"),
            kind = CategoryKind.EXPENSE,
            name = "Groceries",
            parentId = null,
            sortOrder = 0,
            lifecycle = CategoryLifecycle.ACTIVE,
            visibleInSelectors = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(500L),
        )
    private val archivedExpenseCategory =
        Category(
            id = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000004"),
            kind = CategoryKind.EXPENSE,
            name = "Old Subscriptions",
            parentId = null,
            sortOrder = 1,
            lifecycle = CategoryLifecycle.ARCHIVED,
            visibleInSelectors = true,
            createdAt = EpochMillis(500L),
            updatedAt = EpochMillis(600L),
        )

    private val policy: TransactionPolicy = CanonicalTransactionPolicy

    @Test
    fun canonical_vocabulary_and_helpers_match_frozen_contract() {
        assertEquals(
            listOf(
                TransactionKind.INCOME,
                TransactionKind.EXPENSE,
                TransactionKind.TRANSFER_OUT,
                TransactionKind.TRANSFER_IN,
                TransactionKind.OPENING_BALANCE,
            ),
            TransactionKind.entries,
        )
        assertEquals(listOf(TransactionStatus.POSTED, TransactionStatus.VOIDED), TransactionStatus.entries)
        assertTrue(TransactionStatus.POSTED.isPosted)
        assertTrue(TransactionStatus.POSTED.isFinanciallyActive)
        assertFalse(TransactionStatus.VOIDED.isFinanciallyActive)
        assertTrue(TransactionStatus.VOIDED.isVoided)
        assertTrue(TransactionKind.INCOME.requiresCategory)
        assertTrue(TransactionKind.EXPENSE.requiresCategory)
        assertFalse(TransactionKind.TRANSFER_OUT.requiresCategory)
        assertFalse(TransactionKind.TRANSFER_IN.requiresCategory)
        assertFalse(TransactionKind.OPENING_BALANCE.requiresCategory)
    }

    @Test
    fun income_signed_amount_derives_same_signed_delta() {
        val positiveIncome =
            assertIs<AppResult.Success<DerivedTransactionSemantics>>(
                policy.validateAndDerive(
                    kind = TransactionKind.INCOME,
                    enteredAmountMinor = 100L,
                    account = assetAccount,
                    category = incomeCategory,
                ),
            ).value
        assertEquals(100L, positiveIncome.accountDeltaMinor)

        // Signed income-side deduction/correction preserves CategoryKind.INCOME and signed delta
        val correctionIncome =
            assertIs<AppResult.Success<DerivedTransactionSemantics>>(
                policy.validateAndDerive(
                    kind = TransactionKind.INCOME,
                    enteredAmountMinor = -25L,
                    account = assetAccount,
                    category = incomeChildCategory,
                ),
            ).value
        assertEquals(-25L, correctionIncome.accountDeltaMinor)
    }

    @Test
    fun income_zero_rejected() {
        val result =
            policy.validateAndDerive(
                kind = TransactionKind.INCOME,
                enteredAmountMinor = 0L,
                account = assetAccount,
                category = incomeCategory,
            )
        val err = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
        assertEquals("enteredAmountMinor", err.field)
        assertEquals(ValidationReason.OUT_OF_RANGE, err.reason)

        assertFailsWith<IllegalArgumentException> {
            sampleRecord(
                kind = TransactionKind.INCOME,
                categoryId = incomeCategory.id,
                enteredMinorUnits = 0L,
                accountDeltaMinor = 0L,
            )
        }
    }

    @Test
    fun expense_positive_derives_negative_delta() {
        val result =
            assertIs<AppResult.Success<DerivedTransactionSemantics>>(
                policy.validateAndDerive(
                    kind = TransactionKind.EXPENSE,
                    enteredAmountMinor = 250L,
                    account = assetAccount,
                    category = expenseCategory,
                ),
            ).value
        assertEquals(-250L, result.accountDeltaMinor)
    }

    @Test
    fun expense_negative_derives_positive_delta() {
        val result =
            assertIs<AppResult.Success<DerivedTransactionSemantics>>(
                policy.validateAndDerive(
                    kind = TransactionKind.EXPENSE,
                    enteredAmountMinor = -500L,
                    account = assetAccount,
                    category = expenseCategory,
                ),
            ).value
        assertEquals(500L, result.accountDeltaMinor)
    }

    @Test
    fun expense_zero_rejected() {
        val result =
            policy.validateAndDerive(
                kind = TransactionKind.EXPENSE,
                enteredAmountMinor = 0L,
                account = assetAccount,
                category = expenseCategory,
            )
        val err = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
        assertEquals("enteredAmountMinor", err.field)
        assertEquals(ValidationReason.OUT_OF_RANGE, err.reason)

        assertFailsWith<IllegalArgumentException> {
            sampleRecord(
                kind = TransactionKind.EXPENSE,
                categoryId = expenseCategory.id,
                enteredMinorUnits = 0L,
                accountDeltaMinor = 0L,
            )
        }
    }

    @Test
    fun expense_long_min_value_rejected() {
        val result =
            policy.validateAndDerive(
                kind = TransactionKind.EXPENSE,
                enteredAmountMinor = Long.MIN_VALUE,
                account = assetAccount,
                category = expenseCategory,
            )
        val err = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
        assertEquals("enteredAmountMinor", err.field)
        assertEquals(ValidationReason.OUT_OF_RANGE, err.reason)

        assertFailsWith<IllegalArgumentException> {
            sampleRecord(
                kind = TransactionKind.EXPENSE,
                categoryId = expenseCategory.id,
                enteredMinorUnits = Long.MIN_VALUE,
                accountDeltaMinor = Long.MIN_VALUE,
            )
        }
    }

    @Test
    fun transfer_out_positive_derives_negative_delta_and_rejects_non_positive() {
        val ok =
            assertIs<AppResult.Success<DerivedTransactionSemantics>>(
                policy.validateAndDerive(
                    kind = TransactionKind.TRANSFER_OUT,
                    enteredAmountMinor = 1_500L,
                    account = assetAccount,
                    category = null,
                ),
            ).value
        assertEquals(-1_500L, ok.accountDeltaMinor)

        for (bad in listOf(0L, -1L, Long.MIN_VALUE)) {
            val res =
                policy.validateAndDerive(
                    kind = TransactionKind.TRANSFER_OUT,
                    enteredAmountMinor = bad,
                    account = assetAccount,
                    category = null,
                )
            val err = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(res).error)
            assertEquals("enteredAmountMinor", err.field)
            assertEquals(ValidationReason.OUT_OF_RANGE, err.reason)
        }
    }

    @Test
    fun transfer_in_positive_derives_positive_delta_and_rejects_non_positive() {
        val ok =
            assertIs<AppResult.Success<DerivedTransactionSemantics>>(
                policy.validateAndDerive(
                    kind = TransactionKind.TRANSFER_IN,
                    enteredAmountMinor = 1_500L,
                    account = liabilityAccount,
                    category = null,
                ),
            ).value
        assertEquals(1_500L, ok.accountDeltaMinor)

        for (bad in listOf(0L, -1L, Long.MIN_VALUE)) {
            val res =
                policy.validateAndDerive(
                    kind = TransactionKind.TRANSFER_IN,
                    enteredAmountMinor = bad,
                    account = liabilityAccount,
                    category = null,
                )
            val err = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(res).error)
            assertEquals("enteredAmountMinor", err.field)
            assertEquals(ValidationReason.OUT_OF_RANGE, err.reason)
        }
    }

    @Test
    fun opening_balance_delta_equals_entered() {
        for (entered in listOf(10_000L, -5_000L, 0L, Long.MIN_VALUE)) {
            val derived =
                assertIs<AppResult.Success<DerivedTransactionSemantics>>(
                    policy.validateAndDerive(
                        kind = TransactionKind.OPENING_BALANCE,
                        enteredAmountMinor = entered,
                        account = liabilityAccount,
                        category = null,
                    ),
                ).value
            assertEquals(entered, derived.accountDeltaMinor)
        }
    }

    @Test
    fun income_requires_income_category() {
        val missing =
            policy.validateAndDerive(
                kind = TransactionKind.INCOME,
                enteredAmountMinor = 1_000L,
                account = assetAccount,
                category = null,
            )
        val err = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(missing).error)
        assertEquals("categoryId", err.field)
        assertEquals(ValidationReason.REQUIRED, err.reason)

        assertIs<AppResult.Success<DerivedTransactionSemantics>>(
            policy.validateAndDerive(
                kind = TransactionKind.INCOME,
                enteredAmountMinor = 1_000L,
                account = assetAccount,
                category = incomeCategory,
            ),
        )
    }

    @Test
    fun expense_requires_expense_category() {
        val missing =
            policy.validateAndDerive(
                kind = TransactionKind.EXPENSE,
                enteredAmountMinor = 1_000L,
                account = assetAccount,
                category = null,
            )
        val err = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(missing).error)
        assertEquals("categoryId", err.field)
        assertEquals(ValidationReason.REQUIRED, err.reason)

        assertIs<AppResult.Success<DerivedTransactionSemantics>>(
            policy.validateAndDerive(
                kind = TransactionKind.EXPENSE,
                enteredAmountMinor = 1_000L,
                account = assetAccount,
                category = expenseCategory,
            ),
        )
    }

    @Test
    fun income_with_expense_category_rejected() {
        val result =
            policy.validateAndDerive(
                kind = TransactionKind.INCOME,
                enteredAmountMinor = 1_000L,
                account = assetAccount,
                category = expenseCategory,
            )
        val err = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
        assertEquals("categoryId", err.field)
        assertEquals(ValidationReason.INVALID_STATE, err.reason)
    }

    @Test
    fun expense_with_income_category_rejected() {
        val result =
            policy.validateAndDerive(
                kind = TransactionKind.EXPENSE,
                enteredAmountMinor = 1_000L,
                account = assetAccount,
                category = incomeCategory,
            )
        val err = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
        assertEquals("categoryId", err.field)
        assertEquals(ValidationReason.INVALID_STATE, err.reason)
    }

    @Test
    fun transfer_with_category_rejected() {
        for (kind in listOf(TransactionKind.TRANSFER_OUT, TransactionKind.TRANSFER_IN)) {
            val result =
                policy.validateAndDerive(
                    kind = kind,
                    enteredAmountMinor = 1_000L,
                    account = assetAccount,
                    category = expenseCategory,
                )
            val err = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
            assertEquals("categoryId", err.field)
            assertEquals(ValidationReason.INVALID_STATE, err.reason)
        }
    }

    @Test
    fun opening_balance_with_category_rejected() {
        val result =
            policy.validateAndDerive(
                kind = TransactionKind.OPENING_BALANCE,
                enteredAmountMinor = 1_000L,
                account = assetAccount,
                category = incomeCategory,
            )
        val err = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
        assertEquals("categoryId", err.field)
        assertEquals(ValidationReason.INVALID_STATE, err.reason)
    }

    @Test
    fun archived_account_archived_category_and_currency_mismatch_rejected() {
        val archivedAccRes =
            policy.validateAndDerive(
                kind = TransactionKind.EXPENSE,
                enteredAmountMinor = 500L,
                account = archivedAccount,
                category = expenseCategory,
            )
        assertEquals(
            "accountId",
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(archivedAccRes).error).field,
        )

        val archivedCatRes =
            policy.validateAndDerive(
                kind = TransactionKind.EXPENSE,
                enteredAmountMinor = 500L,
                account = assetAccount,
                category = archivedExpenseCategory,
            )
        assertEquals(
            "categoryId",
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(archivedCatRes).error).field,
        )

        val wrongAccountCurrency =
            policy.validateAndDerive(
                kind = TransactionKind.EXPENSE,
                enteredAmount = MoneyAmount(500L, usd.code),
                account = assetAccount,
                accountCurrency = usd,
                category = expenseCategory,
            )
        assertEquals(
            "currencyId",
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(wrongAccountCurrency).error).field,
        )

        val wrongAmountCurrency =
            policy.validateAndDerive(
                kind = TransactionKind.EXPENSE,
                enteredAmount = MoneyAmount(500L, usd.code),
                account = assetAccount,
                accountCurrency = inr,
                category = expenseCategory,
            )
        assertEquals(
            "enteredAmount",
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(wrongAmountCurrency).error).field,
        )

        val okWithCurrency =
            assertIs<AppResult.Success<DerivedTransactionSemantics>>(
                policy.validateAndDerive(
                    kind = TransactionKind.EXPENSE,
                    enteredAmount = MoneyAmount(500L, inr.code),
                    account = liabilityAccount,
                    accountCurrency = inr,
                    category = expenseCategory,
                ),
            ).value
        assertEquals(-500L, okWithCurrency.accountDeltaMinor)
    }

    @Test
    fun asset_and_liability_use_same_expense_delta_formula() {
        val assetPurchase =
            assertIs<AppResult.Success<DerivedTransactionSemantics>>(
                policy.validateAndDerive(
                    kind = TransactionKind.EXPENSE,
                    enteredAmount = MoneyAmount(5_000L, inr.code),
                    account = assetAccount,
                    accountCurrency = inr,
                    category = expenseCategory,
                ),
            ).value
        val cardPurchase =
            assertIs<AppResult.Success<DerivedTransactionSemantics>>(
                policy.validateAndDerive(
                    kind = TransactionKind.EXPENSE,
                    enteredAmount = MoneyAmount(5_000L, inr.code),
                    account = liabilityAccount,
                    accountCurrency = inr,
                    category = expenseCategory,
                ),
            ).value
        assertEquals(-5_000L, assetPurchase.accountDeltaMinor)
        assertEquals(-5_000L, cardPurchase.accountDeltaMinor)

        val assetRebate =
            assertIs<AppResult.Success<DerivedTransactionSemantics>>(
                policy.validateAndDerive(
                    kind = TransactionKind.EXPENSE,
                    enteredAmount = MoneyAmount(-500L, inr.code),
                    account = assetAccount,
                    accountCurrency = inr,
                    category = expenseCategory,
                ),
            ).value
        val cardRebate =
            assertIs<AppResult.Success<DerivedTransactionSemantics>>(
                policy.validateAndDerive(
                    kind = TransactionKind.EXPENSE,
                    enteredAmount = MoneyAmount(-500L, inr.code),
                    account = liabilityAccount,
                    accountCurrency = inr,
                    category = expenseCategory,
                ),
            ).value
        assertEquals(500L, assetRebate.accountDeltaMinor)
        assertEquals(500L, cardRebate.accountDeltaMinor)

        // Phase 020 math derives liability outstanding from raw ledger sum without kind/sign flips
        val cardOutstandingAfterPurchase =
            assertIs<AccountLedgerProjection.Liability>(
                AccountLedgerSemantics.project(AccountClassification.LIABILITY, cardPurchase.accountDeltaMinor),
            )
        assertEquals(5_000L, cardOutstandingAfterPurchase.signedOutstandingMinor)
        assertEquals(-5_000L, cardOutstandingAfterPurchase.netWorthContributionMinor)

        val cardOutstandingAfterRebate =
            assertIs<AccountLedgerProjection.Liability>(
                AccountLedgerSemantics.project(
                    AccountClassification.LIABILITY,
                    cardPurchase.accountDeltaMinor + cardRebate.accountDeltaMinor,
                ),
            )
        assertEquals(4_500L, cardOutstandingAfterRebate.signedOutstandingMinor)
        assertEquals(-4_500L, cardOutstandingAfterRebate.netWorthContributionMinor)
    }

    @Test
    fun mark_voided_preserves_identity_and_financial_fields_and_historical_null_category_seam_allowed() {
        val posted =
            sampleRecord(
                kind = TransactionKind.EXPENSE,
                categoryId = expenseCategory.id,
                enteredMinorUnits = 250L,
                accountDeltaMinor = -250L,
            )
        assertTrue(posted.isFinanciallyActive)
        assertNull(posted.voidedAt)

        val earlyVoid = posted.markVoided(EpochMillis(900L))
        assertEquals(
            "voidedAt",
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(earlyVoid).error).field,
        )

        val voided =
            assertIs<AppResult.Success<TransactionRecord>>(posted.markVoided(EpochMillis(2_500L))).value
        assertEquals(TransactionStatus.VOIDED, voided.status)
        assertFalse(voided.isFinanciallyActive)
        assertEquals(posted.id, voided.id)
        assertEquals(posted.kind, voided.kind)
        assertEquals(posted.accountId, voided.accountId)
        assertEquals(posted.categoryId, voided.categoryId)
        assertEquals(posted.enteredMinorUnits, voided.enteredMinorUnits)
        assertEquals(posted.accountDeltaMinor, voided.accountDeltaMinor)
        assertEquals(posted.financialDate, voided.financialDate)
        assertEquals(posted.createdAt, voided.createdAt)
        assertEquals(EpochMillis(2_500L), voided.voidedAt)
        assertEquals(EpochMillis(2_500L), voided.updatedAt)

        val doubleVoid = voided.markVoided(EpochMillis(3_000L))
        assertEquals(
            "status",
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(doubleVoid).error).field,
        )

        // Historical migration seam permits null categoryId on INCOME/EXPENSE TransactionRecord instances
        val historicalUnresolvedExpense =
            sampleRecord(
                kind = TransactionKind.EXPENSE,
                categoryId = null,
                enteredMinorUnits = 400L,
                accountDeltaMinor = -400L,
            )
        assertNull(historicalUnresolvedExpense.categoryId)
    }

    private fun sampleRecord(
        kind: TransactionKind,
        categoryId: CategoryId?,
        enteredMinorUnits: Long,
        accountDeltaMinor: Long,
    ): TransactionRecord =
        TransactionRecord(
            id = TransactionId.fromTrusted("40000000-0000-0000-0000-000000000001"),
            kind = kind,
            status = TransactionStatus.POSTED,
            financialDate = HouseholdDate(2025, 1, 10),
            occurredAt = null,
            accountId = assetAccount.id,
            currencyId = inr.id,
            categoryId = categoryId,
            enteredMinorUnits = enteredMinorUnits,
            accountDeltaMinor = accountDeltaMinor,
            createdAt = EpochMillis(1_000L),
            updatedAt = EpochMillis(1_000L),
            voidedAt = null,
        )
}
