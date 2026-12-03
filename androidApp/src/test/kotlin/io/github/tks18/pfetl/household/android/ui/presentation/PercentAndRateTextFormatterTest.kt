package io.github.tks18.pfetl.household.android.ui.presentation

import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class PercentAndRateTextFormatterTest {
    @Test
    fun percentFormatterHandlesZeroPositiveNegativeAndLocales() {
        val zero =
            PercentTextFormatter.format(
                percent = ScaledPercent(unscaled = 0L, scale = 1),
                locale = Locale.US,
                signPolicy = SignDisplayPolicy.ALWAYS_EXPLICIT,
            )
        assertEquals("0.0%", zero.displayText)
        assertEquals("0.0 percent", zero.accessibilityText)

        val positive =
            PercentTextFormatter.format(
                percent = ScaledPercent.fromBasisPoints(1_250L),
                locale = Locale.US,
                signPolicy = SignDisplayPolicy.ALWAYS_EXPLICIT,
            )
        assertEquals("+12.50%", positive.displayText)
        assertEquals("plus 12.50 percent", positive.accessibilityText)

        val negativeGerman =
            PercentTextFormatter.format(
                percent = ScaledPercent(unscaled = -425L, scale = 1),
                locale = Locale.GERMANY,
            )
        assertEquals("-42,5%", negativeGerman.displayText)
        assertEquals("minus 42,5 percent", negativeGerman.accessibilityText)
    }

    @Test
    fun rateFormatterPreservesExactScaleAndFormatsCurrencyPairs() {
        val usd = CurrencyCode.fromTrusted("USD")
        val inr = CurrencyCode.fromTrusted("INR")
        val exactRate = ExactRate(unscaled = 842_500L, scale = 4)

        val fullPrecision =
            RateTextFormatter.format(
                rate = exactRate,
                locale = Locale.US,
                baseCurrency = usd,
                quoteCurrency = inr,
            )
        assertEquals("1 USD = 84.2500 INR", fullPrecision.displayText)
        assertEquals("1 USD equals 84.2500 INR", fullPrecision.accessibilityText)

        val trimmedGerman =
            RateTextFormatter.format(
                rate = exactRate,
                locale = Locale.GERMANY,
                trimTrailingZeros = true,
                minFractionDigits = 2,
            )
        assertEquals("84,25", trimmedGerman.displayText)
        assertEquals("84,25", trimmedGerman.accessibilityText)

        val groupedLargeRate =
            RateTextFormatter.format(
                rate = ExactRate(unscaled = 12_345_678L, scale = 3),
                locale = Locale.US,
            )
        assertEquals("12,345.678", groupedLargeRate.displayText)
    }
}
