package io.github.tks18.pfetl.household.feature.transactions.application

import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.currency.domain.RateDirection
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferExchangeFact
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPair
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.ExactRoundingMode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate

/**
 * Discriminated specification of transfer amounts and optional cross-currency FX provenance.
 */
sealed interface TransferAmountSpec {
    /**
     * Same-currency transfer between two accounts sharing one currency.
     */
    data class SameCurrency(
        val amount: MoneyAmount,
    ) : TransferAmountSpec

    /**
     * Cross-currency transfer established by explicit [sourceAmount] and [destinationAmount].
     * The canonical exact rate (`1 source currency = rate destination currency`) is derived for
     * provenance using [rateRoundingMode] when the ratio does not terminate within `ExactRate.MAX_SCALE`.
     */
    data class CrossCurrencyAmounts(
        val sourceAmount: MoneyAmount,
        val destinationAmount: MoneyAmount,
        val rateRoundingMode: ExactRoundingMode = DEFAULT_TRANSFER_ROUNDING_MODE,
    ) : TransferAmountSpec

    /**
     * Cross-currency transfer established by [sourceAmount] and an explicit directional [rate]
     * (`1 [rateBaseCurrency] = rate [rateQuoteCurrency]`), converting to [destinationCurrency]
     * minor units using [roundingMode].
     */
    data class CrossCurrencyByRate(
        val sourceAmount: MoneyAmount,
        val destinationCurrency: CurrencyCode,
        val rate: ExactRate,
        val rateBaseCurrency: CurrencyCode = sourceAmount.currency,
        val rateQuoteCurrency: CurrencyCode = destinationCurrency,
        val rateDirection: RateDirection = RateDirection.DIRECT,
        val roundingMode: ExactRoundingMode = DEFAULT_TRANSFER_ROUNDING_MODE,
    ) : TransferAmountSpec

    companion object {
        val DEFAULT_TRANSFER_ROUNDING_MODE: ExactRoundingMode = ExactRoundingMode.HALF_UP
    }
}

/** A positive expense denominated in the fee-paying account's currency. */
data class TransferFeeSpec(
    val accountId: AccountId,
    val categoryId: CategoryId,
    val amount: MoneyAmount,
)

sealed interface TransferFeeChange {
    data object Keep : TransferFeeChange

    data object Remove : TransferFeeChange

    data class Set(
        val fee: TransferFeeSpec,
    ) : TransferFeeChange
}

/**
 * Explicit command to create an atomic same-currency or cross-currency transfer between two
 * active accounts.
 *
 * Direction is expressed strictly by [sourceAccountId] -> [destinationAccountId].
 */
data class CreateTransferCommand(
    val sourceAccountId: AccountId,
    val destinationAccountId: AccountId,
    val amountSpec: TransferAmountSpec,
    val financialDate: HouseholdDate,
    val occurredAt: EpochMillis? = null,
    val fee: TransferFeeSpec? = null,
)

/**
 * Created logical transfer identity and canonical leg records returned only after atomic
 * persistence commits.
 */
data class CreatedTransfer(
    val pair: TransferPair,
    val outLeg: TransactionRecord,
    val inLeg: TransactionRecord,
    val fee: TransactionRecord? = null,
) {
    val transferPairId: TransferPairId
        get() = pair.id

    val outTransactionId: TransactionId
        get() = outLeg.id

    val inTransactionId: TransactionId
        get() = inLeg.id

    val exchangeFact: TransferExchangeFact?
        get() = pair.exchangeFact

    val createdAt: EpochMillis
        get() = pair.createdAt
}

/**
 * Explicit command to atomically replace the content of an existing logical transfer while
 * preserving [transferPairId] and both leg `TransactionId` values.
 *
 * When [expectedUpdatedAt] is provided, persistence rejects stale edits if the transfer changed
 * since it was loaded.
 */
data class UpdateTransferCommand(
    val transferPairId: TransferPairId,
    val sourceAccountId: AccountId,
    val destinationAccountId: AccountId,
    val amountSpec: TransferAmountSpec,
    val financialDate: HouseholdDate,
    val occurredAt: EpochMillis? = null,
    val expectedUpdatedAt: EpochMillis? = null,
    val feeChange: TransferFeeChange = TransferFeeChange.Keep,
)

/**
 * Updated logical transfer aggregate returned only after atomic replacement commits.
 */
data class UpdatedTransfer(
    val pair: TransferPair,
    val outLeg: TransactionRecord,
    val inLeg: TransactionRecord,
    val fee: TransactionRecord? = null,
) {
    val transferPairId: TransferPairId
        get() = pair.id

    val outTransactionId: TransactionId
        get() = outLeg.id

    val inTransactionId: TransactionId
        get() = inLeg.id

    val exchangeFact: TransferExchangeFact?
        get() = pair.exchangeFact

    val createdAt: EpochMillis
        get() = pair.createdAt

    val updatedAt: EpochMillis
        get() = pair.updatedAt
}

/**
 * Explicit command to logically void an existing transfer aggregate (`POSTED -> VOIDED`) while
 * retaining pair identity, both leg records, and any owned exchange fact for historical audit.
 *
 * When [expectedUpdatedAt] is provided, persistence rejects stale deletions if the transfer
 * changed since it was loaded.
 */
data class DeleteTransferCommand(
    val transferPairId: TransferPairId,
    val expectedUpdatedAt: EpochMillis? = null,
)

/**
 * Voided logical transfer aggregate returned only after atomic status transition commits.
 */
data class DeletedTransfer(
    val pair: TransferPair,
    val outLeg: TransactionRecord,
    val inLeg: TransactionRecord,
    val fee: TransactionRecord? = null,
) {
    val transferPairId: TransferPairId
        get() = pair.id

    val outTransactionId: TransactionId
        get() = outLeg.id

    val inTransactionId: TransactionId
        get() = inLeg.id

    val exchangeFact: TransferExchangeFact?
        get() = pair.exchangeFact

    val voidedAt: EpochMillis
        get() = requireNotNull(outLeg.voidedAt)
}
