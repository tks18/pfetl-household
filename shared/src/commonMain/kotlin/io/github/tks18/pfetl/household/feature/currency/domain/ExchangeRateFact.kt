package io.github.tks18.pfetl.household.feature.currency.domain

import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.ExactRoundingMode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate

enum class ExchangeRateSource {
    MANUAL,
    MIGRATED,
    SYSTEM,
}

enum class RateDirection {
    DIRECT,
    INVERTED,
}

/**
 * Immutable historical exchange-rate fact obeying one fixed convention:
 * `1 baseCurrency = rate quoteCurrency`.
 */
data class ExchangeRateFact(
    val id: ExchangeRateId,
    val baseCurrencyId: CurrencyId,
    val quoteCurrencyId: CurrencyId,
    val effectiveDate: HouseholdDate,
    val rate: ExactRate,
    val source: ExchangeRateSource,
    val createdAt: EpochMillis,
) {
    init {
        require(baseCurrencyId != quoteCurrencyId) {
            "ExchangeRateFact baseCurrencyId and quoteCurrencyId must differ."
        }
    }

    companion object {
        fun create(
            id: ExchangeRateId,
            baseCurrencyId: CurrencyId,
            quoteCurrencyId: CurrencyId,
            effectiveDate: HouseholdDate,
            rate: ExactRate,
            source: ExchangeRateSource,
            createdAt: EpochMillis,
        ): AppResult<ExchangeRateFact> {
            if (baseCurrencyId == quoteCurrencyId) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "quoteCurrencyId",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Exchange rate base and quote currencies must differ.",
                    ),
                )
            }
            return AppResult.Success(
                ExchangeRateFact(
                    id = id,
                    baseCurrencyId = baseCurrencyId,
                    quoteCurrencyId = quoteCurrencyId,
                    effectiveDate = effectiveDate,
                    rate = rate,
                    source = source,
                    createdAt = createdAt,
                ),
            )
        }
    }
}

/**
 * Auditable currency conversion result retaining converted minor units, exact rate fact ID,
 * direction convention used, explicit rounding mode, and signed rounding delta in target minor units.
 */
data class MoneyConversion(
    val source: MoneyAmount,
    val target: MoneyAmount,
    val rateFactId: ExchangeRateId,
    val rateDirection: RateDirection,
    val roundingMode: ExactRoundingMode,
    val roundingDeltaMinor: Long,
) {
    init {
        require(source.currency != target.currency) {
            "MoneyConversion requires distinct source and target currencies."
        }
    }
}
