package io.github.tks18.pfetl.household.feature.transactions.domain

import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.RateDirection
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.ExactRoundingMode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount

enum class TransferExchangeDerivation {
    EXPLICIT_AMOUNTS,
    SOURCE_AMOUNT_AND_RATE,
}

/**
 * Immutable historical exchange provenance owned by a cross-currency [TransferPair].
 *
 * Uses the canonical transfer direction convention:
 * `1 [sourceAmount.currency] = [exactRate] [destinationAmount.currency]` ([RateDirection.DIRECT]).
 *
 * Persisted directly alongside the pair so historical reconstruction never depends on mutable
 * global exchange-rate tables.
 */
data class TransferExchangeFact(
    val transferPairId: TransferPairId,
    val sourceCurrencyId: CurrencyId,
    val destinationCurrencyId: CurrencyId,
    val sourceAmount: MoneyAmount,
    val destinationAmount: MoneyAmount,
    val exactRate: ExactRate,
    val rateDirection: RateDirection = RateDirection.DIRECT,
    val derivation: TransferExchangeDerivation,
    val roundingMode: ExactRoundingMode,
    val roundingDeltaMinor: Long = 0L,
) {
    init {
        require(sourceCurrencyId != destinationCurrencyId) {
            "Cross-currency transfer exchange fact requires distinct source and destination currency IDs."
        }
        require(sourceAmount.currency != destinationAmount.currency) {
            "Cross-currency transfer exchange fact requires distinct source and destination currencies."
        }
        require(sourceAmount.minorUnits > 0L) {
            "Transfer exchange fact sourceAmount must be strictly positive."
        }
        require(destinationAmount.minorUnits > 0L) {
            "Transfer exchange fact destinationAmount must be strictly positive."
        }
        require(rateDirection == RateDirection.DIRECT) {
            "Transfer exchange fact must use DIRECT rateDirection (1 source currency = rate destination currency)."
        }
    }
}
