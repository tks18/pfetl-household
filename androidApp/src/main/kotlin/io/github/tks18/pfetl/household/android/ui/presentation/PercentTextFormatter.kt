package io.github.tks18.pfetl.household.android.ui.presentation

import android.icu.text.DecimalFormatSymbols
import android.icu.text.NumberFormat
import android.icu.util.ULocale
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/**
 * Canonical Android presentation formatter for [ScaledPercent] values using exact decimal scaling.
 */
object PercentTextFormatter {
    fun format(
        percent: ScaledPercent,
        locale: Locale = Locale.getDefault(),
        fractionDigits: Int = percent.scale,
        signPolicy: SignDisplayPolicy = SignDisplayPolicy.NEGATIVE_ONLY,
    ): FormattedFinancialText {
        require(fractionDigits in 0..ScaledPercent.MAX_SCALE) {
            "fractionDigits must be in 0..${ScaledPercent.MAX_SCALE}, got $fractionDigits."
        }

        val uLocale = ULocale.forLocale(locale)
        val rawDecimal = BigDecimal.valueOf(percent.unscaled, percent.scale)
        val scaledAbs = rawDecimal.abs().setScale(fractionDigits, RoundingMode.HALF_UP)

        val isNegative = percent.unscaled < 0L
        val isPositive = percent.unscaled > 0L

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

        val numberFormatter =
            NumberFormat.getNumberInstance(uLocale).apply {
                isGroupingUsed = true
                minimumFractionDigits = fractionDigits
                maximumFractionDigits = fractionDigits
            }
        val formattedNumber = numberFormatter.format(scaledAbs)
        val percentSymbol = DecimalFormatSymbols.getInstance(uLocale).percentString

        return FormattedFinancialText(
            displayText = "$signPrefix$formattedNumber$percentSymbol",
            accessibilityText = "$accessibilitySignPrefix$formattedNumber percent",
        )
    }
}
