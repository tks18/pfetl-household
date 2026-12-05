package io.github.tks18.pfetl.household.android.feature.transactions.expense

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.tks18.pfetl.household.android.ui.presentation.ExactMoneyInputParser
import io.github.tks18.pfetl.household.android.ui.presentation.ExactMoneyParseResult
import io.github.tks18.pfetl.household.android.ui.presentation.MoneyParseErrorReason
import io.github.tks18.pfetl.household.feature.transactions.application.CreateExpenseCommand
import io.github.tks18.pfetl.household.feature.transactions.application.CreatedTransaction
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.ZoneId

internal class ExpenseEntryViewModel(
    private val loadOptions: suspend () -> AppResult<ExpenseEntryOptions>,
    private val createExpense: suspend (CreateExpenseCommand) -> AppResult<CreatedTransaction>,
    private val clock: HouseholdClock,
) : ViewModel() {
    private val state = MutableStateFlow(ExpenseEntryUiState(financialDate = clock.today(), isLoading = false))
    val uiState = state.asStateFlow()

    private val effectChannel = Channel<ExpenseEntryEffect>(Channel.BUFFERED)
    val effects = effectChannel.receiveAsFlow()
    private var exited = false

    init {
        reloadOptions()
    }

    fun onAction(action: ExpenseEntryAction) {
        val current = state.value
        if (exited || current.isSaving) return
        when (action) {
            is ExpenseEntryAction.AmountChanged ->
                if (action.text != current.amountText) {
                    state.value = current.copy(amountText = action.text, amountError = null, submissionError = null)
                }

            is ExpenseEntryAction.OpenPicker -> state.value = current.copy(picker = action.picker)
            is ExpenseEntryAction.AccountSelected ->
                if (current.options?.accounts?.any { it.id == action.id } == true) {
                    state.value =
                        current.copy(
                            selectedAccountId = action.id,
                            picker = null,
                            accountError = null,
                            amountError = null,
                            submissionError = null,
                        )
                }

            is ExpenseEntryAction.CategorySelected ->
                if (current.options?.categories?.any { it.id == action.id } == true) {
                    state.value =
                        current.copy(
                            selectedCategoryId = action.id,
                            picker = null,
                            categoryError = null,
                            submissionError = null,
                        )
                }

            is ExpenseEntryAction.DateSelected ->
                state.value = current.copy(financialDate = action.date, picker = null, submissionError = null)

            is ExpenseEntryAction.TimeSelected ->
                state.value = current.copy(occurredTime = action.time, picker = null, submissionError = null)

            ExpenseEntryAction.DismissPicker -> state.value = current.copy(picker = null)
            ExpenseEntryAction.RetryLoad -> reloadOptions()
            ExpenseEntryAction.Save -> submit(continueAfterSave = false)
            ExpenseEntryAction.SaveAndContinue -> submit(continueAfterSave = true)
            ExpenseEntryAction.BackRequested ->
                when {
                    current.picker != null -> state.value = current.copy(picker = null)
                    current.hasUnsavedChanges -> state.value = current.copy(showDiscardConfirmation = true)
                    else -> exit()
                }

            ExpenseEntryAction.DiscardConfirmed -> if (current.showDiscardConfirmation) exit()
            ExpenseEntryAction.KeepEditing -> state.value = current.copy(showDiscardConfirmation = false)
        }
    }

    private fun reloadOptions() {
        if (state.value.isLoading) return
        state.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            when (val result = loadOptions()) {
                is AppResult.Failure -> state.update { it.copy(isLoading = false, loadError = result.error.message) }
                is AppResult.Success -> state.update { it.withOptions(result.value) }
            }
        }
    }

    private fun ExpenseEntryUiState.withOptions(loaded: ExpenseEntryOptions): ExpenseEntryUiState {
        val accountUnavailable = selectedAccountId != null && loaded.accounts.none { it.id == selectedAccountId }
        val categoryUnavailable = selectedCategoryId != null && loaded.categories.none { it.id == selectedCategoryId }
        return copy(
            isLoading = false,
            options = loaded,
            selectedAccountId = selectedAccountId.takeUnless { accountUnavailable },
            selectedCategoryId = selectedCategoryId.takeUnless { categoryUnavailable },
            accountError = if (accountUnavailable) ExpenseSelectionError.UNAVAILABLE else accountError,
            categoryError = if (categoryUnavailable) ExpenseSelectionError.UNAVAILABLE else categoryError,
        )
    }

    private fun submit(continueAfterSave: Boolean) {
        val current = state.value
        if (current.isLoading || current.loadError != null || current.options?.hasPrerequisites != true) return

        val account = current.selectedAccount
        val category = current.selectedCategory
        val amount =
            ExactMoneyInputParser.parseNonZero(
                rawText = current.amountText,
                currencyCode = account?.currencyCode ?: fallbackCurrency,
                decimalScale = account?.decimalScale ?: FALLBACK_SCALE,
            )
        if (account == null || category == null || amount is ExactMoneyParseResult.Invalid) {
            state.value =
                current.copy(
                    amountError = (amount as? ExactMoneyParseResult.Invalid)?.reason,
                    accountError = current.accountError ?: ExpenseSelectionError.REQUIRED.takeIf { account == null },
                    categoryError = current.categoryError ?: ExpenseSelectionError.REQUIRED.takeIf { category == null },
                    submissionError = null,
                )
            effectChannel.trySend(ExpenseEntryEffect.Rejected)
            return
        }
        val command =
            CreateExpenseCommand(
                accountId = account.id,
                categoryId = category.id,
                amount = (amount as ExactMoneyParseResult.Success).amount,
                financialDate = current.financialDate,
                occurredAt =
                    current.occurredTime?.let { time ->
                        val instant =
                            current.financialDate
                                .asLocalDate()
                                .atTime(time.hour, time.minute)
                                .atZone(ZoneId.of(clock.currentZoneId().value))
                                .toInstant()
                        EpochMillis(instant.toEpochMilli())
                    },
            )
        state.value = current.copy(isSaving = true, picker = null, submissionError = null)
        viewModelScope.launch {
            when (val result = createExpense(command)) {
                is AppResult.Failure -> rejectSubmission(result.error)
                is AppResult.Success -> {
                    if (continueAfterSave) {
                        state.value =
                            current.copy(
                                amountText = "",
                                selectedCategoryId = null,
                                occurredTime = null,
                                picker = null,
                                submissionError = null,
                                amountError = null,
                                accountError = null,
                                categoryError = null,
                                baselineAccountId = account.id,
                                baselineDate = current.financialDate,
                                formRevision = current.formRevision + 1,
                            )
                        effectChannel.trySend(ExpenseEntryEffect.SavedAndContinue)
                    } else {
                        exited = true
                        state.update { it.copy(isSaving = false) }
                        effectChannel.trySend(ExpenseEntryEffect.SavedAndExit(result.value.transactionId))
                    }
                }
            }
        }
    }

    private fun rejectSubmission(error: AppError) {
        val staleField =
            when (error) {
                is AppError.NotFound ->
                    when (error.entityKind) {
                        "Account", "Currency" -> "accountId"
                        "Category" -> "categoryId"
                        else -> null
                    }

                is AppError.Validation -> error.field
                else -> null
            }
        val staleAccount = staleField == "accountId"
        val staleCategory = staleField == "categoryId"
        state.update { current ->
            current.copy(
                isSaving = false,
                submissionError = error.message,
                selectedAccountId = current.selectedAccountId.takeUnless { staleAccount },
                selectedCategoryId = current.selectedCategoryId.takeUnless { staleCategory },
                accountError = ExpenseSelectionError.UNAVAILABLE.takeIf { staleAccount },
                categoryError = ExpenseSelectionError.UNAVAILABLE.takeIf { staleCategory },
                amountError = MoneyParseErrorReason.OVERFLOW.takeIf { staleField == "enteredAmountMinor" },
            )
        }
        effectChannel.trySend(ExpenseEntryEffect.Rejected)
        if (staleAccount || staleCategory) reloadOptions()
    }

    private fun exit() {
        exited = true
        effectChannel.trySend(ExpenseEntryEffect.Exit)
    }

    class Factory(
        private val loadOptions: suspend () -> AppResult<ExpenseEntryOptions>,
        private val createExpense: suspend (CreateExpenseCommand) -> AppResult<CreatedTransaction>,
        private val clock: HouseholdClock,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            requireNotNull(modelClass.cast(ExpenseEntryViewModel(loadOptions, createExpense, clock)))
    }

    private companion object {
        const val FALLBACK_SCALE = 2
        val fallbackCurrency = CurrencyCode.fromTrusted("XXX")
    }
}
