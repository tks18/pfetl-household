package io.github.tks18.pfetl.household.android.feature.transactions.transfer

import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId

internal sealed interface TransferEntryEffect {
    data class SavedAndExit(
        val pairId: TransferPairId,
    ) : TransferEntryEffect

    data object SavedAndContinue : TransferEntryEffect

    data class DeletedAndExit(
        val pairId: TransferPairId,
    ) : TransferEntryEffect

    data object Exit : TransferEntryEffect

    data object Rejected : TransferEntryEffect
}
