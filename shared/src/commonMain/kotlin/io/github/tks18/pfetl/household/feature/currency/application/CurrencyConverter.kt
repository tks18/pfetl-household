package io.github.tks18.pfetl.household.feature.currency.application

import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.application.port.ExchangeRateReadRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateFact
import io.github.tks18.pfetl.household.feature.currency.domain.MoneyConversion
import io.github.tks18.pfetl.household.feature.currency.domain.RateDirection
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.ExactRoundingMode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate

/**
 * Shared exact FX conversion service.
 * Enforces explicit direction (`1 base = rate quote`), explicit rounding, and auditable provenance.
 */
class CurrencyConverter(
    private val currencies: CurrencyReadRepository,
    private val exchangeRates: ExchangeRateReadRepository,
) {
    /**
     * Explicitly inverts `1 base = rate quote` into `1 quote = invertedRate base` at [targetScale].
     */
    fun invert(
        fact: ExchangeRateFact,
        targetScale: Int,
        roundingMode: ExactRoundingMode,
    ): AppResult<ExactRate> {
        if (targetScale !in 0..ExactRate.MAX_SCALE) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "targetScale",
                    reason = ValidationReason.OUT_OF_RANGE,
                    message = "targetScale must be in 0..${ExactRate.MAX_SCALE}.",
                ),
            )
        }
        return try {
            AppResult.Success(fact.rate.invertExact(targetScale = targetScale, roundingMode = roundingMode))
        } catch (arithmetic: ArithmeticException) {
            AppResult.Failure(
                AppError.Validation(
                    field = "rate",
                    reason = ValidationReason.OUT_OF_RANGE,
                    message = arithmetic.message ?: "ExactRate inversion failed.",
                ),
            )
        }
    }

    /**
     * Converts [sourceMoney] from [sourceCurrency] to [targetCurrency] using an explicit [rateFact]
     * and [roundingMode]. Inversion is never silent: if [rateFact] is stored as `target -> source`,
     * the conversion records [RateDirection.INVERTED].
     */
    fun convert(
        sourceMoney: MoneyAmount,
        sourceCurrency: Currency,
        targetCurrency: Currency,
        rateFact: ExchangeRateFact,
        roundingMode: ExactRoundingMode,
    ): AppResult<MoneyConversion> {
        if (sourceMoney.currency != sourceCurrency.code) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "sourceMoney",
                    reason = ValidationReason.INVALID_STATE,
                    message =
                        "Source money currency '${sourceMoney.currency.value}' does not match " +
                            "'${sourceCurrency.code.value}'.",
                ),
            )
        }
        if (sourceCurrency.id == targetCurrency.id || sourceCurrency.code == targetCurrency.code) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "targetCurrencyId",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Cross-currency conversion requires distinct source and target currencies.",
                ),
            )
        }

        val direction =
            when {
                rateFact.baseCurrencyId == sourceCurrency.id && rateFact.quoteCurrencyId == targetCurrency.id ->
                    RateDirection.DIRECT

                rateFact.baseCurrencyId == targetCurrency.id && rateFact.quoteCurrencyId == sourceCurrency.id ->
                    RateDirection.INVERTED

                else ->
                    return AppResult.Failure(
                        AppError.Validation(
                            field = "rateFactId",
                            reason = ValidationReason.INVALID_STATE,
                            message = "Exchange rate fact '${rateFact.id.value}' does not match currency pair.",
                        ),
                    )
            }

        val conversionResult =
            try {
                when (direction) {
                    RateDirection.DIRECT ->
                        rateFact.rate.convertMinorUnitsDirect(
                            amountMinorUnits = sourceMoney.minorUnits,
                            sourceScale = sourceCurrency.decimalScale,
                            targetScale = targetCurrency.decimalScale,
                            roundingMode = roundingMode,
                        )

                    RateDirection.INVERTED ->
                        rateFact.rate.convertMinorUnitsInverted(
                            amountMinorUnits = sourceMoney.minorUnits,
                            sourceScale = sourceCurrency.decimalScale,
                            targetScale = targetCurrency.decimalScale,
                            roundingMode = roundingMode,
                        )
                }
            } catch (arithmetic: ArithmeticException) {
                val message = arithmetic.message ?: "Exact currency conversion overflowed."
                val reason =
                    if (message.contains("Rounding necessary", ignoreCase = true)) {
                        ValidationReason.INVALID_STATE
                    } else {
                        ValidationReason.OUT_OF_RANGE
                    }
                return AppResult.Failure(
                    AppError.Validation(
                        field = "sourceMoney",
                        reason = reason,
                        message = message,
                    ),
                )
            }

        return AppResult.Success(
            MoneyConversion(
                source = sourceMoney,
                target =
                    MoneyAmount(
                        minorUnits = conversionResult.targetMinorUnits,
                        currency = targetCurrency.code,
                    ),
                rateFactId = rateFact.id,
                rateDirection = direction,
                roundingMode = roundingMode,
                roundingDeltaMinor = conversionResult.roundingDeltaMinor,
            ),
        )
    }

    /**
     * Converts [sourceMoney] to [targetCurrencyId] using the deterministic latest eligible rate
     * on or before [asOfDate].
     *
     * By default [allowInverseFallback] is `false` so rate inversion cannot happen silently.
     */
    suspend fun convertWithLatestRate(
        sourceMoney: MoneyAmount,
        targetCurrencyId: CurrencyId,
        asOfDate: HouseholdDate,
        roundingMode: ExactRoundingMode,
        allowInverseFallback: Boolean = false,
    ): AppResult<MoneyConversion> {
        val sourceCurrency =
            when (val result = currencies.getByCode(sourceMoney.currency)) {
                is AppResult.Success ->
                    result.value
                        ?: return AppResult.Failure(
                            AppError.NotFound(
                                entityKind = "Currency",
                                identifier = sourceMoney.currency.value,
                            ),
                        )

                is AppResult.Failure -> return result
            }

        val targetCurrency =
            when (val result = currencies.get(targetCurrencyId)) {
                is AppResult.Success ->
                    result.value
                        ?: return AppResult.Failure(
                            AppError.NotFound(
                                entityKind = "Currency",
                                identifier = targetCurrencyId.value,
                            ),
                        )

                is AppResult.Failure -> return result
            }

        if (sourceCurrency.id == targetCurrency.id || sourceCurrency.code == targetCurrency.code) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "targetCurrencyId",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Cross-currency conversion requires distinct source and target currencies.",
                ),
            )
        }

        val directFact =
            when (
                val result =
                    exchangeRates.selectLatestEligible(
                        baseCurrencyId = sourceCurrency.id,
                        quoteCurrencyId = targetCurrency.id,
                        asOfDate = asOfDate,
                    )
            ) {
                is AppResult.Success -> result.value
                is AppResult.Failure -> return result
            }

        val selectedFact =
            if (directFact != null) {
                directFact
            } else if (!allowInverseFallback) {
                return AppResult.Failure(
                    AppError.NotFound(
                        entityKind = "ExchangeRateFact",
                        identifier =
                            "${sourceCurrency.code.value}->${targetCurrency.code.value}@${asOfDate.toIsoString()}",
                        message =
                            "No eligible direct exchange rate found for ${sourceCurrency.code.value} -> " +
                                "${targetCurrency.code.value} on or before ${asOfDate.toIsoString()}.",
                    ),
                )
            } else {
                when (
                    val inverseResult =
                        exchangeRates.selectLatestEligible(
                            baseCurrencyId = targetCurrency.id,
                            quoteCurrencyId = sourceCurrency.id,
                            asOfDate = asOfDate,
                        )
                ) {
                    is AppResult.Success ->
                        inverseResult.value
                            ?: return AppResult.Failure(
                                AppError.NotFound(
                                    entityKind = "ExchangeRateFact",
                                    identifier =
                                        "${sourceCurrency.code.value}<->${targetCurrency.code.value}" +
                                            "@${asOfDate.toIsoString()}",
                                    message =
                                        "No eligible exchange rate found for ${sourceCurrency.code.value} <-> " +
                                            "${targetCurrency.code.value} on or before ${asOfDate.toIsoString()}.",
                                ),
                            )

                    is AppResult.Failure -> return inverseResult
                }
            }

        return convert(
            sourceMoney = sourceMoney,
            sourceCurrency = sourceCurrency,
            targetCurrency = targetCurrency,
            rateFact = selectedFact,
            roundingMode = roundingMode,
        )
    }
}
