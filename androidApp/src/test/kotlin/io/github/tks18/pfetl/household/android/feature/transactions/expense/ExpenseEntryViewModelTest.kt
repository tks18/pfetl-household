package io.github.tks18.pfetl.household.android.feature.transactions.expense

import io.github.tks18.pfetl.household.android.feature.transactions.TransactionCurrencyOption
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxInputMode
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxRateError
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxSettledError
import io.github.tks18.pfetl.household.android.ui.presentation.MoneyParseErrorReason
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.transactions.application.CategorizedAmountSpec
import io.github.tks18.pfetl.household.feature.transactions.application.CreateExpenseCommand
import io.github.tks18.pfetl.household.feature.transactions.application.CreatedTransaction
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.LocalWallTime
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
class ExpenseEntryViewModelTest {
    private val today = HouseholdDate(2026, 5, 12)
    private val date = HouseholdDate(2026, 5, 11)
    private val accountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001")
    private val usdAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000002")
    private val categoryId = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000001")
    private val transactionId = TransactionId.fromTrusted("50000000-0000-0000-0000-000000000001")
    private val inr = CurrencyCode.fromTrusted("INR")
    private val usd = CurrencyCode.fromTrusted("USD")
    private val inrOption =
        TransactionCurrencyOption(
            id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001"),
            code = inr,
            name = "Indian Rupee",
            symbol = "₹",
            decimalScale = 2,
        )
    private val usdOption =
        TransactionCurrencyOption(
            id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002"),
            code = usd,
            name = "US Dollar",
            symbol = "$",
            decimalScale = 2,
        )
    private val options =
        ExpenseEntryOptions(
            accounts = listOf(ExpenseAccountOption(accountId, "Wallet", inr, "₹", 2, includeInTotals = false)),
            categories = listOf(ExpenseCategoryOption(categoryId, "Groceries")),
        )
    private val multiCurrencyOptions =
        ExpenseEntryOptions(
            accounts =
                listOf(
                    ExpenseAccountOption(accountId, "Wallet", inr, "₹", 2, includeInTotals = false),
                    ExpenseAccountOption(usdAccountId, "USD Card", usd, "$", 2, includeInTotals = true),
                ),
            categories = listOf(ExpenseCategoryOption(categoryId, "Groceries")),
            currencies = listOf(inrOption, usdOption),
        )
    private val clock =
        object : HouseholdClock {
            override fun today(): HouseholdDate = today

            override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")

            override fun now(): EpochMillis = EpochMillis(1_778_544_000_000L)
        }

    @Test
    fun amount_meaning_is_derived_and_rebate_submits_a_signed_expense_command() {
        val calls = mutableListOf<CreateExpenseCommand>()
        val vm =
            viewModel { command ->
                calls += command
                AppResult.Success(CreatedTransaction(transactionId))
            }
        vm.selectDraft("25.00")
        assertEquals(ExpenseAmountMeaning.EXPENSE, vm.uiState.value.amountMeaning)

        vm.onAction(ExpenseEntryAction.AmountChanged("-25.00"))
        assertEquals(ExpenseAmountMeaning.REBATE_OR_CORRECTION, vm.uiState.value.amountMeaning)
        vm.onAction(ExpenseEntryAction.DateSelected(date))
        vm.onAction(ExpenseEntryAction.TimeSelected(LocalWallTime(8, 15)))
        vm.onAction(ExpenseEntryAction.Save)
        ShadowLooper.idleMainLooper()

        val command = calls.single()
        assertEquals(CategorizedAmountSpec.AccountCurrency(MoneyAmount(-2_500L, inr)), command.amountSpec)
        assertEquals(accountId, command.accountId)
        assertEquals(categoryId, command.categoryId)
        assertEquals(date, command.financialDate)
        assertEquals(1_778_487_300_000L, command.occurredAt?.value)
    }

    @Test
    fun zero_invalid_text_and_overflow_stay_inline_without_calling_create() {
        val vm = viewModel()
        val inputs =
            listOf(
                "0.00" to MoneyParseErrorReason.ZERO_NOT_ALLOWED,
                "1.2.3" to MoneyParseErrorReason.INVALID_FORMAT,
                "92233720368547758.08" to MoneyParseErrorReason.OVERFLOW,
            )
        for ((text, reason) in inputs) {
            vm.selectDraft(text)
            vm.onAction(ExpenseEntryAction.Save)
            assertEquals(reason, vm.uiState.value.amountError)
            assertFalse(vm.uiState.value.isSaving)
        }
    }

    @Test
    fun double_save_is_ignored_and_feedback_waits_for_commit() =
        runBlocking {
            val commit = CompletableDeferred<AppResult<CreatedTransaction>>()
            val calls = mutableListOf<CreateExpenseCommand>()
            val vm =
                viewModel { command ->
                    calls += command
                    commit.await()
                }
            val effects = mutableListOf<ExpenseEntryEffect>()
            val collector = launch(start = CoroutineStart.UNDISPATCHED) { vm.effects.collect { effects.add(it) } }
            try {
                vm.selectDraft("-25.00")
                vm.onAction(ExpenseEntryAction.SaveAndContinue)
                vm.onAction(ExpenseEntryAction.Save)
                ShadowLooper.idleMainLooper()
                yield()

                assertEquals(1, calls.size)
                assertTrue(vm.uiState.value.isSaving)
                assertTrue(effects.isEmpty())

                commit.complete(AppResult.Success(CreatedTransaction(transactionId)))
                ShadowLooper.idleMainLooper()
                yield()

                assertEquals(listOf(ExpenseEntryEffect.SavedAndContinue), effects)
                assertEquals("", vm.uiState.value.amountText)
                assertEquals(accountId, vm.uiState.value.selectedAccountId)
                assertNull(vm.uiState.value.selectedCategoryId)
                assertFalse(vm.uiState.value.hasUnsavedChanges)
            } finally {
                collector.cancel()
            }
        }

    @Test
    fun failed_save_preserves_signed_draft_and_reenables_both_save_modes() =
        runBlocking {
            val failure = AppError.StorageFailure("transaction.insert", "Unable to save. Try again.")
            val commands = mutableListOf<CreateExpenseCommand>()
            val vm =
                viewModel { command ->
                    commands += command
                    AppResult.Failure(failure)
                }
            val effects = mutableListOf<ExpenseEntryEffect>()
            val collector = launch(start = CoroutineStart.UNDISPATCHED) { vm.effects.collect { effects.add(it) } }
            try {
                vm.selectDraft("-45.00")
                vm.onAction(ExpenseEntryAction.DateSelected(date))
                val time = LocalWallTime(17, 40)
                vm.onAction(ExpenseEntryAction.TimeSelected(time))
                vm.onAction(ExpenseEntryAction.Save)
                ShadowLooper.idleMainLooper()
                yield()

                val state = vm.uiState.value
                assertEquals("-45.00", state.amountText)
                assertEquals(accountId, state.selectedAccountId)
                assertEquals(categoryId, state.selectedCategoryId)
                assertEquals(date, state.financialDate)
                assertEquals(time, state.occurredTime)
                assertEquals(failure.message, state.submissionError)
                assertFalse(state.isSaving)
                assertEquals(listOf(ExpenseEntryEffect.Rejected), effects)
                vm.onAction(ExpenseEntryAction.SaveAndContinue)
                ShadowLooper.idleMainLooper()
                assertEquals(2, commands.size)
                assertEquals(commands[0], commands[1])
            } finally {
                collector.cancel()
            }
        }

    @Test
    fun stale_account_or_category_requires_reselection_without_substituting_a_default() {
        for (field in listOf("accountId", "categoryId")) {
            val vm =
                viewModel { _ ->
                    AppResult.Failure(AppError.Validation(field, ValidationReason.INVALID_STATE, "Archived."))
                }
            vm.selectDraft("-25.00")
            vm.onAction(ExpenseEntryAction.Save)
            ShadowLooper.idleMainLooper()

            val state = vm.uiState.value
            assertEquals("-25.00", state.amountText)
            if (field == "accountId") {
                assertNull(state.selectedAccountId)
                assertEquals(ExpenseSelectionError.UNAVAILABLE, state.accountError)
                assertEquals(categoryId, state.selectedCategoryId)
            } else {
                assertNull(state.selectedCategoryId)
                assertEquals(ExpenseSelectionError.UNAVAILABLE, state.categoryError)
                assertEquals(accountId, state.selectedAccountId)
            }
            assertTrue(state.hasUnsavedChanges)
        }
    }

    @Test
    fun dirty_back_prompts_and_clean_back_exits() =
        runBlocking {
            val dirty = viewModel()
            dirty.onAction(ExpenseEntryAction.AmountChanged("-3"))
            dirty.onAction(ExpenseEntryAction.BackRequested)
            assertTrue(dirty.uiState.value.showDiscardConfirmation)
            dirty.onAction(ExpenseEntryAction.KeepEditing)
            assertFalse(dirty.uiState.value.showDiscardConfirmation)
            assertEquals("-3", dirty.uiState.value.amountText)

            val clean = viewModel()
            val effects = mutableListOf<ExpenseEntryEffect>()
            val collector = launch(start = CoroutineStart.UNDISPATCHED) { clean.effects.collect { effects.add(it) } }
            try {
                clean.onAction(ExpenseEntryAction.BackRequested)
                yield()
                assertFalse(clean.uiState.value.showDiscardConfirmation)
                assertEquals(listOf(ExpenseEntryEffect.Exit), effects)
            } finally {
                collector.cancel()
            }
        }

    @Test
    fun currency_selector_visibility_and_account_auto_follow_with_override() {
        val singleVm = viewModel(entryOptions = options)
        assertFalse(singleVm.uiState.value.showCurrencySelector)

        val multiVm = viewModel(entryOptions = multiCurrencyOptions)
        assertTrue(multiVm.uiState.value.showCurrencySelector)

        multiVm.onAction(ExpenseEntryAction.AccountSelected(accountId))
        assertEquals(inr, multiVm.uiState.value.effectiveCurrencyCode)
        assertFalse(multiVm.uiState.value.isCrossCurrency)

        multiVm.onAction(ExpenseEntryAction.CurrencySelected(usd))
        assertTrue(multiVm.uiState.value.isCrossCurrency)
        assertTrue(multiVm.uiState.value.currencyOverriddenByUser)
        multiVm.onAction(ExpenseEntryAction.SettledAmountChanged("4275.00"))

        // Selecting a USD account aligns with USD currency, ending cross-currency mode and clearing FX fields.
        multiVm.onAction(ExpenseEntryAction.AccountSelected(usdAccountId))
        assertEquals(usd, multiVm.uiState.value.effectiveCurrencyCode)
        assertFalse(multiVm.uiState.value.isCrossCurrency)
        assertFalse(multiVm.uiState.value.currencyOverriddenByUser)
        assertEquals("", multiVm.uiState.value.settledAmountText)
    }

    @Test
    fun cross_currency_settled_amount_submits_foreign_amounts_including_rebates() {
        val calls = mutableListOf<CreateExpenseCommand>()
        val vm =
            viewModel(entryOptions = multiCurrencyOptions) { command ->
                calls += command
                AppResult.Success(CreatedTransaction(transactionId))
            }

        vm.selectDraft("50.00")
        vm.onAction(ExpenseEntryAction.CurrencySelected(usd))
        vm.onAction(ExpenseEntryAction.SettledAmountChanged("4275.00"))
        vm.onAction(ExpenseEntryAction.SaveAndContinue)
        ShadowLooper.idleMainLooper()

        assertEquals(
            CategorizedAmountSpec.ForeignCurrencyAmounts(
                foreignAmount = MoneyAmount(5_000L, usd),
                accountAmount = MoneyAmount(427_500L, inr),
            ),
            calls.single().amountSpec,
        )
        assertEquals(inr, vm.uiState.value.effectiveCurrencyCode)
        assertFalse(vm.uiState.value.isCrossCurrency)
        assertEquals("", vm.uiState.value.settledAmountText)

        // Negative cross-currency rebate.
        vm.onAction(ExpenseEntryAction.CategorySelected(categoryId))
        vm.onAction(ExpenseEntryAction.CurrencySelected(usd))
        vm.onAction(ExpenseEntryAction.AmountChanged("-10.00"))
        vm.onAction(ExpenseEntryAction.SettledAmountChanged("-855.00"))
        vm.onAction(ExpenseEntryAction.Save)
        ShadowLooper.idleMainLooper()

        assertEquals(2, calls.size)
        assertEquals(
            CategorizedAmountSpec.ForeignCurrencyAmounts(
                foreignAmount = MoneyAmount(-1_000L, usd),
                accountAmount = MoneyAmount(-85_500L, inr),
            ),
            calls[1].amountSpec,
        )
    }

    @Test
    fun cross_currency_exchange_rate_submits_foreign_by_rate_and_validates_errors() {
        val calls = mutableListOf<CreateExpenseCommand>()
        val vm =
            viewModel(entryOptions = multiCurrencyOptions) { command ->
                calls += command
                AppResult.Success(CreatedTransaction(transactionId))
            }

        vm.selectDraft("50.00")
        vm.onAction(ExpenseEntryAction.CurrencySelected(usd))
        vm.onAction(ExpenseEntryAction.SettledAmountChanged("-4275.00"))
        vm.onAction(ExpenseEntryAction.Save)
        ShadowLooper.idleMainLooper()
        assertEquals(TransactionFxSettledError.SignMismatch, vm.uiState.value.fxSettledError)
        assertTrue(calls.isEmpty())

        vm.onAction(ExpenseEntryAction.FxInputModeSelected(TransactionFxInputMode.EXCHANGE_RATE))
        vm.onAction(ExpenseEntryAction.AmountChanged("0.01"))
        vm.onAction(ExpenseEntryAction.ExchangeRateChanged("0.0001"))
        vm.onAction(ExpenseEntryAction.Save)
        ShadowLooper.idleMainLooper()
        assertEquals(TransactionFxRateError.RoundsToZero, vm.uiState.value.fxRateError)
        assertTrue(calls.isEmpty())

        vm.onAction(ExpenseEntryAction.AmountChanged("20.00"))
        vm.onAction(ExpenseEntryAction.ExchangeRateChanged("85.25"))
        vm.onAction(ExpenseEntryAction.Save)
        ShadowLooper.idleMainLooper()

        val expectedRate = (ExactRate.parse("85.25") as AppResult.Success).value
        assertEquals(
            CategorizedAmountSpec.ForeignCurrencyByRate(
                foreignAmount = MoneyAmount(2_000L, usd),
                accountCurrency = inr,
                rate = expectedRate,
            ),
            calls.single().amountSpec,
        )
    }

    @Test
    fun cross_currency_failed_save_preserves_fx_draft() {
        val vm =
            viewModel(entryOptions = multiCurrencyOptions) {
                AppResult.Failure(AppError.StorageFailure("transaction.insert", "Failed to save."))
            }

        vm.selectDraft("20.00")
        vm.onAction(ExpenseEntryAction.CurrencySelected(usd))
        vm.onAction(ExpenseEntryAction.FxInputModeSelected(TransactionFxInputMode.EXCHANGE_RATE))
        vm.onAction(ExpenseEntryAction.ExchangeRateChanged("85.25"))
        vm.onAction(ExpenseEntryAction.Save)
        ShadowLooper.idleMainLooper()

        val state = vm.uiState.value
        assertFalse(state.isSaving)
        assertEquals(usd, state.selectedCurrencyCode)
        assertTrue(state.isCrossCurrency)
        assertEquals(TransactionFxInputMode.EXCHANGE_RATE, state.fxInputMode)
        assertEquals("20.00", state.amountText)
        assertEquals("85.25", state.exchangeRateText)
        assertEquals("Failed to save.", state.submissionError)
    }

    private fun viewModel(
        entryOptions: ExpenseEntryOptions = options,
        save: suspend (CreateExpenseCommand) -> AppResult<CreatedTransaction> = { error("Unexpected expense write") },
    ): ExpenseEntryViewModel =
        ExpenseEntryViewModel(loadOptions = { AppResult.Success(entryOptions) }, createExpense = save, clock = clock)
            .also { ShadowLooper.idleMainLooper() }

    private fun ExpenseEntryViewModel.selectDraft(amount: String) {
        onAction(ExpenseEntryAction.AmountChanged(amount))
        onAction(ExpenseEntryAction.AccountSelected(accountId))
        onAction(ExpenseEntryAction.CategorySelected(categoryId))
    }
}
