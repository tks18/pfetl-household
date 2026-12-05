package io.github.tks18.pfetl.household.feature.transactions.application.port

import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedTransfer
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPair
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.result.AppResult

/** Persistence boundary for complete transfer pairs. */
interface TransferRepository {
    suspend fun insertPair(
        pair: TransferPair,
        outLeg: TransactionRecord,
        inLeg: TransactionRecord,
    ): AppResult<Unit>

    suspend fun getPair(id: TransferPairId): AppResult<PersistedTransfer?>
}
