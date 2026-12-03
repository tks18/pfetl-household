package io.github.tks18.pfetl.household.android.ui.presentation

import android.icu.text.NumberFormat
import android.icu.util.ULocale
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import java.math.BigDecimal
import java.util.Locale

/**
 * Canonical Android presentation formatter for [ExactRate] exchange rates without binary
 * floating-point precision loss.
 */
object RateTextFormatter {
    fun format(
        rate: ExactRate,
        locale: Locale = Locale.getDefault(),
        baseCurrency: CurrencyCode? = null,
        quoteCurrency: CurrencyCode? = null,
        trimTrailingZeros: Boolean = false,
        minFractionDigits: Int = 0,
    ): FormattedFinancialText {
        require((baseCurrency == null) == (quoteCurrency == null)) {
            "baseCurrency and quoteCurrency must both be provided or both omitted."
        }
        require(minFractionDigits in 0..ExactRate.MAX_SCALE) {
            "minFractionDigits must be in 0..${ExactRate.MAX_SCALE}, got $minFractionDigits."
        }

        val uLocale = ULocale.forLocale(locale)
        val rawDecimal = BigDecimal.valueOf(rate.unscaled, rate.scale)
        val effectiveMinDigits =
            if (trimTrailingZeros) {
                val strippedScale = rawDecimal.stripTrailingZeros().scale().coerceAtLeast(0)
                maxOf(minFractionDigits, minOf(strippedScale, rate.scale))
            } else {
                maxOf(minFractionDigits, rate.scale)
            }

        val formatter =
            NumberFormat.getNumberInstance(uLocale).apply {
                isGroupingUsed = true
                minimumFractionDigits = effectiveMinDigits
                maximumFractionDigits = rate.scale
            }
        val formattedRate = formatter.format(rawDecimal)

        return if (baseCurrency != null && quoteCurrency != null) {
            FormattedFinancialText(
                displayText = "1 ${baseCurrency.value} = $formattedRate ${quoteCurrency.value}",
                accessibilityText = "1 ${baseCurrency.value} equals $formattedRate ${quoteCurrency.value}",
            )
        } else {
            FormattedFinancialText(
                displayText = formattedRate,
                accessibilityText = formattedRate,
            )
        }
    }
}
