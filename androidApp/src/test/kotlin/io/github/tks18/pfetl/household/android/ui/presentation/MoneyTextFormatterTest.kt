package io.github.tks18.pfetl.household.android.ui.presentation

import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class MoneyTextFormatterTest {
    private val usd =
        CurrencyPresentationDescriptor(
            code = CurrencyCode.fromTrusted("USD"),
            decimalPlaces = 2,
            symbol = "$",
        )
    private val inr =
        CurrencyPresentationDescriptor(
            code = CurrencyCode.fromTrusted("INR"),
            decimalPlaces = 2,
            symbol = "₹",
        )
    private val jpy =
        CurrencyPresentationDescriptor(
            code = CurrencyCode.fromTrusted("JPY"),
            decimalPlaces = 0,
            symbol = "¥",
        )
    private val kwd =
        CurrencyPresentationDescriptor(
            code = CurrencyCode.fromTrusted("KWD"),
            decimalPlaces = 3,
            symbol = null,
        )

    @Test
    fun formatsZeroPositiveAndNegativeAmountsWithExactScale() {
        val zero =
            MoneyTextFormatter.format(
                amount = MoneyAmount.zero(usd.code),
                descriptor = usd,
                locale = Locale.US,
                signPolicy = SignDisplayPolicy.ALWAYS_EXPLICIT,
            )
        assertEquals("$0.00", zero.displayText)
        assertEquals("0.00 USD", zero.accessibilityText)

        val positive =
            MoneyTextFormatter.format(
                amount = MoneyAmount(minorUnits = 12_345L, currency = usd.code),
                descriptor = usd,
                locale = Locale.US,
            )
        assertEquals("$123.45", positive.displayText)
        assertEquals("123.45 USD", positive.accessibilityText)

        val positiveExplicit =
            MoneyTextFormatter.format(
                amount = MoneyAmount(minorUnits = 12_345L, currency = usd.code),
                descriptor = usd,
                locale = Locale.US,
                signPolicy = SignDisplayPolicy.ALWAYS_EXPLICIT,
            )
        assertEquals("+$123.45", positiveExplicit.displayText)
        assertEquals("plus 123.45 USD", positiveExplicit.accessibilityText)

        val negative =
            MoneyTextFormatter.format(
                amount = MoneyAmount(minorUnits = -12_345L, currency = usd.code),
                descriptor = usd,
                locale = Locale.US,
            )
        assertEquals("-$123.45", negative.displayText)
        assertEquals("minus 123.45 USD", negative.accessibilityText)
    }

    @Test
    fun formatsZeroTwoAndThreeDecimalCurrencies() {
        val jpyFormatted =
            MoneyTextFormatter.format(
                amount = MoneyAmount(minorUnits = 150_000L, currency = jpy.code),
                descriptor = jpy,
                locale = Locale.US,
            )
        assertEquals("¥150,000", jpyFormatted.displayText)
        assertEquals("150,000 JPY", jpyFormatted.accessibilityText)

        val inrFormatted =
            MoneyTextFormatter.format(
                amount = MoneyAmount(minorUnits = 250_050L, currency = inr.code),
                descriptor = inr,
                locale = Locale.US,
            )
        assertEquals("₹2,500.50", inrFormatted.displayText)
        assertEquals("2,500.50 INR", inrFormatted.accessibilityText)

        val kwdFormatted =
            MoneyTextFormatter.format(
                amount = MoneyAmount(minorUnits = -1_234_567L, currency = kwd.code),
                descriptor = kwd,
                locale = Locale.US,
            )
        assertEquals("-KWD 1,234.567", kwdFormatted.displayText)
        assertEquals("minus 1,234.567 KWD", kwdFormatted.accessibilityText)
    }

    @Test
    fun formatsLargeGroupedAmountsAcrossLocales() {
        val largeInr = MoneyAmount(minorUnits = 123_456_789L, currency = inr.code)

        val us =
            MoneyTextFormatter.format(
                amount = largeInr,
                descriptor = inr,
                locale = Locale.US,
                displayStyle = CurrencyDisplayStyle.CODE_ONLY,
            )
        assertEquals("INR 1,234,567.89", us.displayText)
        assertEquals("1,234,567.89 INR", us.accessibilityText)

        val india =
            MoneyTextFormatter.format(
                amount = largeInr,
                descriptor = inr,
                locale = Locale.forLanguageTag("en-IN"),
            )
        assertEquals("₹12,34,567.89", india.displayText)
        assertEquals("12,34,567.89 INR", india.accessibilityText)

        val germany =
            MoneyTextFormatter.format(
                amount = largeInr,
                descriptor = inr,
                locale = Locale.GERMANY,
                displayStyle = CurrencyDisplayStyle.CODE_ONLY,
            )
        assertEquals("INR 1.234.567,89", germany.displayText)
        assertEquals("1.234.567,89 INR", germany.accessibilityText)
    }

    @Test
    fun compactNotationAppliesOnlyWhenRequestedWhileAccessibilityRemainsFullPrecision() {
        val amount = MoneyAmount(minorUnits = -125_000_000L, currency = usd.code)

        val standard =
            MoneyTextFormatter.format(
                amount = amount,
                descriptor = usd,
                locale = Locale.US,
                notation = MoneyNotation.STANDARD,
            )
        assertEquals("-$1,250,000.00", standard.displayText)
        assertEquals("minus 1,250,000.00 USD", standard.accessibilityText)

        val compact =
            MoneyTextFormatter.format(
                amount = amount,
                descriptor = usd,
                locale = Locale.US,
                notation = MoneyNotation.COMPACT,
            )
        assertTrue(compact.displayText.startsWith("-$"))
        assertTrue(compact.displayText.endsWith("M"))
        assertFalse(compact.displayText.contains("1,250,000"))
        assertEquals("minus 1,250,000.00 USD", compact.accessibilityText)
    }

    @Test
    fun rejectsMismatchedCurrencyDescriptor() {
        assertThrows(IllegalArgumentException::class.java) {
            MoneyTextFormatter.format(
                amount = MoneyAmount(minorUnits = 100L, currency = usd.code),
                descriptor = inr,
                locale = Locale.US,
            )
        }
    }
}
