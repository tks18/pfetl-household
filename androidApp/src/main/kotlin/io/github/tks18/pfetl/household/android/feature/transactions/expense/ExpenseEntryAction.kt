package io.github.tks18.pfetl.household.android.feature.transactions.expense

import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxInputMode
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.LocalWallTime

internal sealed interface ExpenseEntryAction {
    data class AmountChanged(
        val text: String,
    ) : ExpenseEntryAction

    data class OpenPicker(
        val picker: ExpenseEntryPicker,
    ) : ExpenseEntryAction

    data class AccountSelected(
        val id: AccountId,
    ) : ExpenseEntryAction

    data class CategorySelected(
        val id: CategoryId,
    ) : ExpenseEntryAction

    data class CurrencySelected(
        val currencyCode: CurrencyCode,
    ) : ExpenseEntryAction

    data class FxInputModeSelected(
        val mode: TransactionFxInputMode,
    ) : ExpenseEntryAction

    data class SettledAmountChanged(
        val text: String,
    ) : ExpenseEntryAction

    data class ExchangeRateChanged(
        val text: String,
    ) : ExpenseEntryAction

    data class DateSelected(
        val date: HouseholdDate,
    ) : ExpenseEntryAction

    data class TimeSelected(
        val time: LocalWallTime?,
    ) : ExpenseEntryAction

    data object DismissPicker : ExpenseEntryAction

    data object RetryLoad : ExpenseEntryAction

    data object Save : ExpenseEntryAction

    data object SaveAndContinue : ExpenseEntryAction

    data object BackRequested : ExpenseEntryAction

    data object DiscardConfirmed : ExpenseEntryAction

    data object KeepEditing : ExpenseEntryAction
}

internal sealed interface ExpenseEntryEffect {
    data class SavedAndExit(
        val id: TransactionId,
    ) : ExpenseEntryEffect

    data object SavedAndContinue : ExpenseEntryEffect

    data object Exit : ExpenseEntryEffect

    data object Rejected : ExpenseEntryEffect
}
