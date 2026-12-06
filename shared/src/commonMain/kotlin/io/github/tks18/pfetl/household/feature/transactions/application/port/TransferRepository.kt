package io.github.tks18.pfetl.household.feature.transactions.application.port

import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedTransfer
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPair
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis

/** Persistence boundary for complete transfer pairs. */
interface TransferRepository {
    suspend fun insertPair(
        pair: TransferPair,
        outLeg: TransactionRecord,
        inLeg: TransactionRecord,
        fee: TransactionRecord? = null,
    ): AppResult<Unit>

    suspend fun replacePair(
        pair: TransferPair,
        outLeg: TransactionRecord,
        inLeg: TransactionRecord,
        expectedUpdatedAt: EpochMillis? = null,
        fee: TransactionRecord? = null,
    ): AppResult<PersistedTransfer>

    suspend fun voidPair(
        id: TransferPairId,
        voidedAt: EpochMillis,
        expectedUpdatedAt: EpochMillis? = null,
    ): AppResult<PersistedTransfer>

    suspend fun getPair(id: TransferPairId): AppResult<PersistedTransfer?>
}
