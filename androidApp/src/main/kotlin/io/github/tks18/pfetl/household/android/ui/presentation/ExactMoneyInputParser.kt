package io.github.tks18.pfetl.household.android.ui.presentation

import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount

internal enum class MoneyParseErrorReason {
    BLANK,
    INVALID_FORMAT,
    TOO_MANY_DECIMAL_PLACES,
    ZERO_NOT_ALLOWED,
    OVERFLOW,
}

internal sealed interface ExactMoneyParseResult {
    data class Success(
        val amount: MoneyAmount,
    ) : ExactMoneyParseResult

    data class Invalid(
        val reason: MoneyParseErrorReason,
    ) : ExactMoneyParseResult
}

/**
 * Pure exact decimal-string parser converting user-entered monetary text into canonical integer
 * minor units ([MoneyAmount]) with zero binary floating-point usage and explicit overflow failure.
 */
internal object ExactMoneyInputParser {
    fun isNegativePrefix(rawText: String): Boolean = rawText.trimStart().startsWith("-")

    fun parseNonZero(
        rawText: String,
        currencyCode: CurrencyCode,
        decimalScale: Int,
    ): ExactMoneyParseResult {
        require(decimalScale in MoneyAmount.MIN_DECIMAL_SCALE..MoneyAmount.MAX_DECIMAL_SCALE) {
            "decimalScale must be in ${MoneyAmount.MIN_DECIMAL_SCALE}..${MoneyAmount.MAX_DECIMAL_SCALE}, got $decimalScale."
        }

        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return ExactMoneyParseResult.Invalid(MoneyParseErrorReason.BLANK)
        }

        val isNegative = trimmed.startsWith("-")
        val unsignedText =
            when {
                isNegative -> trimmed.substring(1)
                trimmed.startsWith("+") -> return ExactMoneyParseResult.Invalid(MoneyParseErrorReason.INVALID_FORMAT)
                else -> trimmed
            }
        if (unsignedText.isEmpty()) {
            return ExactMoneyParseResult.Invalid(MoneyParseErrorReason.INVALID_FORMAT)
        }

        val dotIndex = unsignedText.indexOf('.')
        val commaIndex = unsignedText.indexOf(',')
        if (dotIndex >= 0 && commaIndex >= 0) {
            return ExactMoneyParseResult.Invalid(MoneyParseErrorReason.INVALID_FORMAT)
        }
        val separatorIndex = if (dotIndex >= 0) dotIndex else commaIndex

        val wholePart: String
        val fractionPart: String
        if (separatorIndex < 0) {
            wholePart = unsignedText
            fractionPart = ""
        } else {
            val secondSeparator = unsignedText.indexOf(unsignedText[separatorIndex], startIndex = separatorIndex + 1)
            if (secondSeparator >= 0) {
                return ExactMoneyParseResult.Invalid(MoneyParseErrorReason.INVALID_FORMAT)
            }
            wholePart = unsignedText.substring(0, separatorIndex)
            fractionPart = unsignedText.substring(separatorIndex + 1)
        }

        if (wholePart.isEmpty() && fractionPart.isEmpty()) {
            return ExactMoneyParseResult.Invalid(MoneyParseErrorReason.INVALID_FORMAT)
        }
        if (!wholePart.all { it in '0'..'9' } || !fractionPart.all { it in '0'..'9' }) {
            return ExactMoneyParseResult.Invalid(MoneyParseErrorReason.INVALID_FORMAT)
        }
        if (separatorIndex >= 0 && decimalScale == 0 && fractionPart.isNotEmpty()) {
            return ExactMoneyParseResult.Invalid(MoneyParseErrorReason.TOO_MANY_DECIMAL_PLACES)
        }
        if (separatorIndex >= 0 && decimalScale == 0 && fractionPart.isEmpty()) {
            return ExactMoneyParseResult.Invalid(MoneyParseErrorReason.TOO_MANY_DECIMAL_PLACES)
        }
        if (fractionPart.length > decimalScale) {
            return ExactMoneyParseResult.Invalid(MoneyParseErrorReason.TOO_MANY_DECIMAL_PLACES)
        }

        val paddedFraction = fractionPart.padEnd(decimalScale, '0')
        val wholeDigits = wholePart.ifEmpty { "0" }

        var accumulatedMinor = 0L
        if (isNegative) {
            for (ch in wholeDigits) {
                val digit = (ch - '0').toLong()
                accumulatedMinor =
                    try {
                        multiplyByTenAndSubtractDigit(accumulatedMinor, digit)
                    } catch (_: ArithmeticException) {
                        return ExactMoneyParseResult.Invalid(MoneyParseErrorReason.OVERFLOW)
                    }
            }
            for (ch in paddedFraction) {
                val digit = (ch - '0').toLong()
                accumulatedMinor =
                    try {
                        multiplyByTenAndSubtractDigit(accumulatedMinor, digit)
                    } catch (_: ArithmeticException) {
                        return ExactMoneyParseResult.Invalid(MoneyParseErrorReason.OVERFLOW)
                    }
            }
        } else {
            for (ch in wholeDigits) {
                val digit = (ch - '0').toLong()
                accumulatedMinor =
                    try {
                        multiplyByTenAndAddDigit(accumulatedMinor, digit)
                    } catch (_: ArithmeticException) {
                        return ExactMoneyParseResult.Invalid(MoneyParseErrorReason.OVERFLOW)
                    }
            }
            for (ch in paddedFraction) {
                val digit = (ch - '0').toLong()
                accumulatedMinor =
                    try {
                        multiplyByTenAndAddDigit(accumulatedMinor, digit)
                    } catch (_: ArithmeticException) {
                        return ExactMoneyParseResult.Invalid(MoneyParseErrorReason.OVERFLOW)
                    }
            }
        }

        if (accumulatedMinor == 0L) {
            return ExactMoneyParseResult.Invalid(MoneyParseErrorReason.ZERO_NOT_ALLOWED)
        }

        return ExactMoneyParseResult.Success(
            MoneyAmount(
                minorUnits = accumulatedMinor,
                currency = currencyCode,
            ),
        )
    }

    private fun multiplyByTenAndAddDigit(
        current: Long,
        digit: Long,
    ): Long {
        if (current > (Long.MAX_VALUE - digit) / 10L) {
            throw ArithmeticException("Long overflow")
        }
        return current * 10L + digit
    }

    private fun multiplyByTenAndSubtractDigit(
        current: Long,
        digit: Long,
    ): Long {
        if (current < (Long.MIN_VALUE + digit) / 10L) {
            throw ArithmeticException("Long underflow")
        }
        return current * 10L - digit
    }
}
