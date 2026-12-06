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
    val exchangeFact: TransferExchangeFact? = null,
    val feeTransactionId: TransactionId? = null,
) {
    init {
        require(outTransactionId != inTransactionId) { "Transfer legs must use distinct transaction IDs." }
        require(id.value != outTransactionId.value && id.value != inTransactionId.value) {
            "The pair ID must differ from both leg IDs."
        }
        require(updatedAt >= createdAt) { "A transfer pair cannot be updated before it was created." }
        require(exchangeFact == null || exchangeFact.transferPairId == id) {
            "Transfer exchange fact must reference the owning transfer pair."
        }
    }

    internal fun validateFee(
        outLeg: TransactionRecord,
        inLeg: TransactionRecord,
        fee: TransactionRecord?,
    ): AppResult<Unit> {
        val valid =
            if (fee == null) {
                feeTransactionId == null
            } else {
                fee.id == feeTransactionId &&
                    fee.id != outTransactionId &&
                    fee.id != inTransactionId &&
                    fee.id.value != id.value &&
                    fee.kind == TransactionKind.EXPENSE &&
                    fee.enteredMinorUnits > 0 &&
                    fee.categoryId != null &&
                    fee.status == outLeg.status &&
                    fee.financialDate == outLeg.financialDate &&
                    fee.financialDate == inLeg.financialDate
            }
        return if (valid) {
            AppResult.Success(Unit)
        } else {
            AppResult.Failure(
                AppError.Validation(
                    field = "fee",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Transfer fee must be a positive expense matching its pair's date and lifecycle.",
                ),
            )
        }
    }

    internal fun validateLegs(
        outLeg: TransactionRecord,
        inLeg: TransactionRecord,
        allowVoided: Boolean = false,
    ): AppResult<Unit> {
        val violation =
            when {
                outLeg.id != outTransactionId || inLeg.id != inTransactionId ->
                    "Transfer legs must match the pair's transaction IDs."

                outLeg.kind != TransactionKind.TRANSFER_OUT || inLeg.kind != TransactionKind.TRANSFER_IN ->
                    "The pair requires an outgoing leg followed by an incoming leg."

                outLeg.transferPairId != id || inLeg.transferPairId != id ->
                    "Both transfer legs must reference the pair."

                outLeg.status != inLeg.status ->
                    "Both transfer legs must share the same lifecycle status."

                !allowVoided && outLeg.status != TransactionStatus.POSTED ->
                    "Both transfer legs must be posted."

                outLeg.accountId == inLeg.accountId ->
                    "Source and destination accounts must differ."

                outLeg.currencyId == inLeg.currencyId ->
                    when {
                        exchangeFact != null ->
                            "A same-currency transfer pair must not carry a cross-currency exchange fact."

                        outLeg.enteredMinorUnits != inLeg.enteredMinorUnits ->
                            "Both legs must use the same entered amount."

                        else -> return AppResult.Success(Unit)
                    }

                else -> {
                    val fact = exchangeFact
                    when {
                        fact == null ->
                            "A cross-currency transfer pair requires an explicit exchange fact."

                        fact.transferPairId != id ->
                            "Exchange fact transferPairId must match the pair."

                        fact.sourceCurrencyId != outLeg.currencyId ||
                            fact.destinationCurrencyId != inLeg.currencyId ->
                            "Exchange fact currencies must match outgoing and incoming leg currencies."

                        fact.sourceAmount.minorUnits != outLeg.enteredMinorUnits ||
                            fact.destinationAmount.minorUnits != inLeg.enteredMinorUnits ->
                            "Exchange fact amounts must match outgoing and incoming leg entered amounts."

                        else -> return AppResult.Success(Unit)
                    }
                }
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
    val fee: TransactionRecord? = null,
    val removedFees: List<TransactionRecord> = emptyList(),
) {
    val status: TransactionStatus
        get() = outLeg.status

    val isVoided: Boolean
        get() = outLeg.status == TransactionStatus.VOIDED && inLeg.status == TransactionStatus.VOIDED

    val voidedAt: EpochMillis?
        get() = outLeg.voidedAt

    val exchangeFact: TransferExchangeFact?
        get() = pair.exchangeFact
}
