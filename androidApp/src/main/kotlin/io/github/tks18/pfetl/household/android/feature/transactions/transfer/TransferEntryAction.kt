package io.github.tks18.pfetl.household.android.feature.transactions.transfer

import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.LocalWallTime

internal sealed interface TransferEntryAction {
    data class SourceAmountChanged(
        val text: String,
    ) : TransferEntryAction

    data class OpenPicker(
        val picker: TransferEntryPicker,
    ) : TransferEntryAction

    data class SourceAccountSelected(
        val id: AccountId,
    ) : TransferEntryAction

    data class DestinationAccountSelected(
        val id: AccountId,
    ) : TransferEntryAction

    data object SwapAccounts : TransferEntryAction

    data class FxInputModeSelected(
        val mode: TransferFxInputMode,
    ) : TransferEntryAction

    data class DestinationAmountChanged(
        val text: String,
    ) : TransferEntryAction

    data class ExchangeRateChanged(
        val text: String,
    ) : TransferEntryAction

    data object ApplySavedRate : TransferEntryAction

    data class DateSelected(
        val date: HouseholdDate,
    ) : TransferEntryAction

    data class TimeSelected(
        val time: LocalWallTime?,
    ) : TransferEntryAction

    data object DismissPicker : TransferEntryAction

    data object RetryLoad : TransferEntryAction

    data object Save : TransferEntryAction

    data object SaveAndContinue : TransferEntryAction

    data object BackRequested : TransferEntryAction

    data object DiscardConfirmed : TransferEntryAction

    data object KeepEditing : TransferEntryAction

    data object DeleteRequested : TransferEntryAction

    data object DeleteConfirmed : TransferEntryAction

    data object DeleteCancelled : TransferEntryAction
}
