package io.github.tks18.pfetl.household.android.ui.presentation

import android.icu.text.CompactDecimalFormat
import android.icu.text.NumberFormat
import android.icu.util.ULocale
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import java.math.BigDecimal
import java.util.Locale

/**
 * Canonical Android presentation formatter for [MoneyAmount].
 * Formats the exact minor-unit value it receives without performing financial classification,
 * accounting sign inference, or binary floating-point conversion.
 */
object MoneyTextFormatter {
    fun format(
        amount: MoneyAmount,
        descriptor: CurrencyPresentationDescriptor,
        locale: Locale = Locale.getDefault(),
        displayStyle: CurrencyDisplayStyle = CurrencyDisplayStyle.SYMBOL_OR_CODE,
        notation: MoneyNotation = MoneyNotation.STANDARD,
        signPolicy: SignDisplayPolicy = SignDisplayPolicy.NEGATIVE_ONLY,
    ): FormattedFinancialText {
        require(amount.currency == descriptor.code) {
            "MoneyAmount currency ${amount.currency.value} does not match descriptor ${descriptor.code.value}."
        }

        val uLocale = ULocale.forLocale(locale)
        val absDecimal = BigDecimal.valueOf(amount.minorUnits, descriptor.decimalPlaces).abs()
        val isNegative = amount.minorUnits < 0L
        val isPositive = amount.minorUnits > 0L

        val signPrefix =
            when {
                isNegative -> "-"
                isPositive && signPolicy == SignDisplayPolicy.ALWAYS_EXPLICIT -> "+"
                else -> ""
            }
        val accessibilitySignPrefix =
            when {
                isNegative -> "minus "
                isPositive && signPolicy == SignDisplayPolicy.ALWAYS_EXPLICIT -> "plus "
                else -> ""
            }

        val fullFormattedNumber = formatStandardDecimal(absDecimal, descriptor.decimalPlaces, uLocale)
        val displayFormattedNumber =
            when (notation) {
                MoneyNotation.STANDARD -> fullFormattedNumber
                MoneyNotation.COMPACT -> formatCompactDecimal(absDecimal, descriptor.decimalPlaces, uLocale)
            }

        val currencyPrefix =
            when (displayStyle) {
                CurrencyDisplayStyle.SYMBOL_OR_CODE -> {
                    descriptor.normalizedSymbol ?: "${descriptor.code.value} "
                }

                CurrencyDisplayStyle.CODE_ONLY -> "${descriptor.code.value} "
            }

        val displayText = "$signPrefix$currencyPrefix$displayFormattedNumber"
        val accessibilityText = "$accessibilitySignPrefix$fullFormattedNumber ${descriptor.code.value}"
        return FormattedFinancialText(
            displayText = displayText,
            accessibilityText = accessibilityText,
        )
    }

    private fun formatStandardDecimal(
        absDecimal: BigDecimal,
        decimalPlaces: Int,
        uLocale: ULocale,
    ): String {
        val formatter =
            NumberFormat.getNumberInstance(uLocale).apply {
                isGroupingUsed = true
                minimumFractionDigits = decimalPlaces
                maximumFractionDigits = decimalPlaces
            }
        return formatter.format(absDecimal)
    }

    private fun formatCompactDecimal(
        absDecimal: BigDecimal,
        decimalPlaces: Int,
        uLocale: ULocale,
    ): String {
        if (absDecimal < COMPACT_THRESHOLD) {
            return formatStandardDecimal(absDecimal, decimalPlaces, uLocale)
        }
        val compactFormatter =
            CompactDecimalFormat
                .getInstance(uLocale, CompactDecimalFormat.CompactStyle.SHORT)
                .apply {
                    isGroupingUsed = true
                    maximumFractionDigits = minOf(MAX_COMPACT_FRACTION_DIGITS, decimalPlaces.coerceAtLeast(1))
                    minimumFractionDigits = 0
                }
        return compactFormatter.format(absDecimal)
    }

    private val COMPACT_THRESHOLD: BigDecimal = BigDecimal.valueOf(1_000L)
    private const val MAX_COMPACT_FRACTION_DIGITS: Int = 2
}
