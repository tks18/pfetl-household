package io.github.tks18.pfetl.household.android.feature.transactions.income

import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxInputMode
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.LocalWallTime

internal sealed interface IncomeEntryAction {
    data object RetryLoad : IncomeEntryAction

    data class AmountChanged(
        val text: String,
    ) : IncomeEntryAction

    data object ToggleSign : IncomeEntryAction

    data object OpenCategorySheet : IncomeEntryAction

    data object DismissCategorySheet : IncomeEntryAction

    data class SelectCategory(
        val categoryId: CategoryId,
    ) : IncomeEntryAction

    data object OpenAccountSheet : IncomeEntryAction

    data object DismissAccountSheet : IncomeEntryAction

    data class SelectAccount(
        val accountId: AccountId,
    ) : IncomeEntryAction

    data object OpenCurrencySheet : IncomeEntryAction

    data object DismissCurrencySheet : IncomeEntryAction

    data class SelectCurrency(
        val currencyCode: CurrencyCode,
    ) : IncomeEntryAction

    data class SelectFxInputMode(
        val mode: TransactionFxInputMode,
    ) : IncomeEntryAction

    data class SettledAmountChanged(
        val text: String,
    ) : IncomeEntryAction

    data class ExchangeRateChanged(
        val text: String,
    ) : IncomeEntryAction

    data object OpenDatePicker : IncomeEntryAction

    data object DismissDatePicker : IncomeEntryAction

    data class SelectDate(
        val date: HouseholdDate,
    ) : IncomeEntryAction

    data object SelectToday : IncomeEntryAction

    data object SelectYesterday : IncomeEntryAction

    data object OpenTimePicker : IncomeEntryAction

    data object DismissTimePicker : IncomeEntryAction

    data class SelectTime(
        val time: LocalWallTime,
    ) : IncomeEntryAction

    data object ClearTime : IncomeEntryAction

    data object Save : IncomeEntryAction

    data object SaveAndContinue : IncomeEntryAction

    data object NavigateBackRequested : IncomeEntryAction

    data object ConfirmDiscard : IncomeEntryAction

    data object DismissDiscardDialog : IncomeEntryAction

    data object DismissSubmissionError : IncomeEntryAction
}
