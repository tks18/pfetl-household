package io.github.tks18.pfetl.household.android.feature.transactions.income

import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId

internal sealed interface IncomeEntryEffect {
    data class NavigateBackAfterSave(
        val transactionId: TransactionId,
    ) : IncomeEntryEffect

    data class SavedAndReadyForNext(
        val transactionId: TransactionId,
    ) : IncomeEntryEffect

    data object DiscardAndNavigateBack : IncomeEntryEffect

    data object TriggerRejectionFeedback : IncomeEntryEffect
}
