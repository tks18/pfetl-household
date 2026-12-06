package io.github.tks18.pfetl.household.android.feature.transactions.transfer

import io.github.tks18.pfetl.household.android.feature.transactions.TransactionForeignExchangeEvaluator
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxRateError
import io.github.tks18.pfetl.household.android.ui.presentation.ExactMoneyInputParser
import io.github.tks18.pfetl.household.android.ui.presentation.ExactMoneyParseResult
import io.github.tks18.pfetl.household.android.ui.presentation.MoneyParseErrorReason
import io.github.tks18.pfetl.household.feature.transactions.application.TransferAmountSpec
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount

internal sealed interface TransferSourceAmountParse {
    data class Valid(
        val amount: MoneyAmount,
    ) : TransferSourceAmountParse

    data class Invalid(
        val error: TransferAmountError,
    ) : TransferSourceAmountParse
}

internal sealed interface TransferFxResolution {
    data class Resolved(
        val spec: TransferAmountSpec,
    ) : TransferFxResolution

    data class Invalid(
        val destinationError: TransferFxDestinationError? = null,
        val rateError: TransferFxRateError? = null,
    ) : TransferFxResolution
}

internal sealed interface TransferFxPreview {
    data object AwaitingInput : TransferFxPreview

    data object RoundsToZero : TransferFxPreview

    data object ConversionOverflow : TransferFxPreview

    data class DestinationAmountReady(
        val sourceAmount: MoneyAmount,
        val destinationAmount: MoneyAmount,
        val derivedRate: ExactRate,
    ) : TransferFxPreview

    data class ExchangeRateReady(
        val sourceAmount: MoneyAmount,
        val destinationAmount: MoneyAmount,
        val rate: ExactRate,
        val roundingDeltaMinor: Long,
    ) : TransferFxPreview
}

internal object TransferEntryEvaluator {
    fun parsePositiveSourceAmount(
        rawText: String,
        currencyCode: CurrencyCode,
        decimalScale: Int,
    ): TransferSourceAmountParse =
        when (
            val parsed =
                ExactMoneyInputParser.parseNonZero(
                    rawText = rawText,
                    currencyCode = currencyCode,
                    decimalScale = decimalScale,
                )
        ) {
            is ExactMoneyParseResult.Invalid -> {
                val mapped =
                    when (parsed.reason) {
                        MoneyParseErrorReason.BLANK -> TransferAmountError.Required
                        MoneyParseErrorReason.INVALID_FORMAT -> TransferAmountError.InvalidFormat
                        MoneyParseErrorReason.ZERO_NOT_ALLOWED -> TransferAmountError.MustBePositive
                        MoneyParseErrorReason.TOO_MANY_DECIMAL_PLACES ->
                            TransferAmountError.TooManyDecimals(decimalScale, currencyCode)

                        MoneyParseErrorReason.OVERFLOW -> TransferAmountError.Overflow
                    }
                TransferSourceAmountParse.Invalid(mapped)
            }

            is ExactMoneyParseResult.Success ->
                if (parsed.amount.minorUnits <= 0L) {
                    TransferSourceAmountParse.Invalid(TransferAmountError.MustBePositive)
                } else {
                    TransferSourceAmountParse.Valid(parsed.amount)
                }
        }

    fun resolveCrossCurrency(
        sourceAmount: MoneyAmount?,
        sourceScale: Int,
        destinationCurrencyCode: CurrencyCode,
        destinationScale: Int,
        fxInputMode: TransferFxInputMode,
        destinationAmountText: String,
        exchangeRateText: String,
    ): TransferFxResolution =
        when (fxInputMode) {
            TransferFxInputMode.DESTINATION_AMOUNT -> {
                when (
                    val parsedDestination =
                        ExactMoneyInputParser.parseNonZero(
                            rawText = destinationAmountText,
                            currencyCode = destinationCurrencyCode,
                            decimalScale = destinationScale,
                        )
                ) {
                    is ExactMoneyParseResult.Invalid -> {
                        val mapped =
                            when (parsedDestination.reason) {
                                MoneyParseErrorReason.BLANK -> TransferFxDestinationError.Required
                                MoneyParseErrorReason.INVALID_FORMAT -> TransferFxDestinationError.InvalidFormat
                                MoneyParseErrorReason.ZERO_NOT_ALLOWED -> TransferFxDestinationError.MustBePositive
                                MoneyParseErrorReason.TOO_MANY_DECIMAL_PLACES ->
                                    TransferFxDestinationError.TooManyDecimals(
                                        maxFractionDigits = destinationScale,
                                        currencyCode = destinationCurrencyCode,
                                    )

                                MoneyParseErrorReason.OVERFLOW -> TransferFxDestinationError.Overflow
                            }
                        TransferFxResolution.Invalid(destinationError = mapped)
                    }

                    is ExactMoneyParseResult.Success -> {
                        val destinationAmount = parsedDestination.amount
                        if (destinationAmount.minorUnits <= 0L) {
                            TransferFxResolution.Invalid(
                                destinationError = TransferFxDestinationError.MustBePositive,
                            )
                        } else if (sourceAmount == null) {
                            TransferFxResolution.Invalid()
                        } else {
                            try {
                                ExactRate.deriveFromAmounts(
                                    sourceMinorUnits = sourceAmount.minorUnits,
                                    sourceScale = sourceScale,
                                    destinationMinorUnits = destinationAmount.minorUnits,
                                    destinationScale = destinationScale,
                                    roundingMode = TransferAmountSpec.DEFAULT_TRANSFER_ROUNDING_MODE,
                                )
                                TransferFxResolution.Resolved(
                                    TransferAmountSpec.CrossCurrencyAmounts(
                                        sourceAmount = sourceAmount,
                                        destinationAmount = destinationAmount,
                                    ),
                                )
                            } catch (_: ArithmeticException) {
                                TransferFxResolution.Invalid(
                                    destinationError = TransferFxDestinationError.RateDerivationFailed,
                                )
                            }
                        }
                    }
                }
            }

            TransferFxInputMode.EXCHANGE_RATE -> {
                val (parsedRate, rawRateError) = TransactionForeignExchangeEvaluator.parseRate(exchangeRateText)
                val mappedRateError = rawRateError?.toTransferFxRateError()
                if (parsedRate == null) {
                    TransferFxResolution.Invalid(
                        rateError = mappedRateError ?: TransferFxRateError.InvalidFormat,
                    )
                } else if (sourceAmount == null) {
                    TransferFxResolution.Invalid()
                } else {
                    try {
                        val conversion =
                            parsedRate.convertMinorUnitsDirect(
                                amountMinorUnits = sourceAmount.minorUnits,
                                sourceScale = sourceScale,
                                targetScale = destinationScale,
                                roundingMode = TransferAmountSpec.DEFAULT_TRANSFER_ROUNDING_MODE,
                            )
                        if (conversion.targetMinorUnits <= 0L) {
                            TransferFxResolution.Invalid(
                                rateError =
                                    if (conversion.targetMinorUnits == 0L) {
                                        TransferFxRateError.RoundsToZero
                                    } else {
                                        TransferFxRateError.ConversionOverflow
                                    },
                            )
                        } else {
                            TransferFxResolution.Resolved(
                                TransferAmountSpec.CrossCurrencyByRate(
                                    sourceAmount = sourceAmount,
                                    destinationCurrency = destinationCurrencyCode,
                                    rate = parsedRate,
                                ),
                            )
                        }
                    } catch (_: ArithmeticException) {
                        TransferFxResolution.Invalid(rateError = TransferFxRateError.ConversionOverflow)
                    }
                }
            }
        }

    fun evaluatePreview(
        sourceAmountText: String,
        sourceAccount: TransferAccountOption,
        destinationAccount: TransferAccountOption,
        fxInputMode: TransferFxInputMode,
        destinationAmountText: String,
        exchangeRateText: String,
    ): TransferFxPreview {
        val sourceParsed =
            parsePositiveSourceAmount(
                rawText = sourceAmountText,
                currencyCode = sourceAccount.currencyCode,
                decimalScale = sourceAccount.decimalScale,
            ) as? TransferSourceAmountParse.Valid
                ?: return TransferFxPreview.AwaitingInput
        val sourceAmount = sourceParsed.amount

        return when (fxInputMode) {
            TransferFxInputMode.DESTINATION_AMOUNT -> {
                val destinationParsed =
                    ExactMoneyInputParser.parseNonZero(
                        rawText = destinationAmountText,
                        currencyCode = destinationAccount.currencyCode,
                        decimalScale = destinationAccount.decimalScale,
                    ) as? ExactMoneyParseResult.Success
                        ?: return TransferFxPreview.AwaitingInput
                val destinationAmount = destinationParsed.amount
                if (destinationAmount.minorUnits <= 0L) {
                    return TransferFxPreview.AwaitingInput
                }
                val rate =
                    try {
                        ExactRate.deriveFromAmounts(
                            sourceMinorUnits = sourceAmount.minorUnits,
                            sourceScale = sourceAccount.decimalScale,
                            destinationMinorUnits = destinationAmount.minorUnits,
                            destinationScale = destinationAccount.decimalScale,
                            roundingMode = TransferAmountSpec.DEFAULT_TRANSFER_ROUNDING_MODE,
                        )
                    } catch (_: ArithmeticException) {
                        return TransferFxPreview.ConversionOverflow
                    }
                TransferFxPreview.DestinationAmountReady(
                    sourceAmount = sourceAmount,
                    destinationAmount = destinationAmount,
                    derivedRate = rate,
                )
            }

            TransferFxInputMode.EXCHANGE_RATE -> {
                val (rate, _) = TransactionForeignExchangeEvaluator.parseRate(exchangeRateText)
                if (rate == null) {
                    return TransferFxPreview.AwaitingInput
                }
                val conversion =
                    try {
                        rate.convertMinorUnitsDirect(
                            amountMinorUnits = sourceAmount.minorUnits,
                            sourceScale = sourceAccount.decimalScale,
                            targetScale = destinationAccount.decimalScale,
                            roundingMode = TransferAmountSpec.DEFAULT_TRANSFER_ROUNDING_MODE,
                        )
                    } catch (_: ArithmeticException) {
                        return TransferFxPreview.ConversionOverflow
                    }
                if (conversion.targetMinorUnits <= 0L) {
                    return TransferFxPreview.RoundsToZero
                }
                TransferFxPreview.ExchangeRateReady(
                    sourceAmount = sourceAmount,
                    destinationAmount = MoneyAmount(conversion.targetMinorUnits, destinationAccount.currencyCode),
                    rate = rate,
                    roundingDeltaMinor = conversion.roundingDeltaMinor,
                )
            }
        }
    }

    fun formatRatePlainText(rate: ExactRate): String {
        val raw =
            java.math.BigDecimal
                .valueOf(rate.unscaled, rate.scale)
                .stripTrailingZeros()
                .toPlainString()
        return raw
    }

    fun formatMinorUnitsPlainText(
        minorUnits: Long,
        decimalScale: Int,
    ): String =
        java.math.BigDecimal
            .valueOf(minorUnits, decimalScale)
            .toPlainString()
}

private fun TransactionFxRateError.toTransferFxRateError(): TransferFxRateError =
    when (this) {
        TransactionFxRateError.Required -> TransferFxRateError.Required
        TransactionFxRateError.InvalidFormat -> TransferFxRateError.InvalidFormat
        TransactionFxRateError.MustBePositive -> TransferFxRateError.MustBePositive
        TransactionFxRateError.TooManyDecimals -> TransferFxRateError.TooManyDecimals
        TransactionFxRateError.Overflow -> TransferFxRateError.Overflow
        TransactionFxRateError.RoundsToZero -> TransferFxRateError.RoundsToZero
        TransactionFxRateError.ConversionOverflow -> TransferFxRateError.ConversionOverflow
        is TransactionFxRateError.ApplicationMessage -> TransferFxRateError.ApplicationMessage(message)
    }
