package io.github.tks18.pfetl.household.feature.transactions.domain

import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.EpochMillis

/** The logical identity and ordered leg references of one ledger transfer. */
data class TransferPair(
    val id: TransferPairId,
    val outTransactionId: TransactionId,
    val inTransactionId: TransactionId,
    val createdAt: EpochMillis,
    val updatedAt: EpochMillis,
) {
    init {
        require(outTransactionId != inTransactionId) { "Transfer legs must use distinct transaction IDs." }
        require(id.value != outTransactionId.value && id.value != inTransactionId.value) {
            "The pair ID must differ from both leg IDs."
        }
        require(updatedAt >= createdAt) { "A transfer pair cannot be updated before it was created." }
    }

    internal fun validateLegs(
        outLeg: TransactionRecord,
        inLeg: TransactionRecord,
    ): AppResult<Unit> {
        val violation =
            when {
                outLeg.id != outTransactionId || inLeg.id != inTransactionId ->
                    "Transfer legs must match the pair's transaction IDs."

                outLeg.kind != TransactionKind.TRANSFER_OUT || inLeg.kind != TransactionKind.TRANSFER_IN ->
                    "The pair requires an outgoing leg followed by an incoming leg."

                outLeg.transferPairId != id || inLeg.transferPairId != id ->
                    "Both transfer legs must reference the pair."

                outLeg.status != TransactionStatus.POSTED || inLeg.status != TransactionStatus.POSTED ->
                    "Both transfer legs must be posted."

                outLeg.accountId == inLeg.accountId ->
                    "Source and destination accounts must differ."

                outLeg.currencyId != inLeg.currencyId ->
                    "A transfer pair currently requires the same currency on both legs."

                outLeg.enteredMinorUnits != inLeg.enteredMinorUnits ->
                    "Both legs must use the same entered amount."

                else -> return AppResult.Success(Unit)
            }
        return AppResult.Failure(
            AppError.Validation(
                field = "transferPair",
                reason = ValidationReason.INVALID_STATE,
                message = violation,
            ),
        )
    }
}

/** Both canonical legs, in outgoing then incoming order. */
data class PersistedTransfer(
    val pair: TransferPair,
    val outLeg: TransactionRecord,
    val inLeg: TransactionRecord,
)
