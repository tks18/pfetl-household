package io.github.tks18.pfetl.household.android.ui.presentation

import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExactMoneyInputParserTest {
    private val inr = CurrencyCode.fromTrusted("INR")
    private val jpy = CurrencyCode.fromTrusted("JPY")
    private val bhd = CurrencyCode.fromTrusted("BHD")

    @Test
    fun parsesPositiveAndNegativeDecimalsExactlyWithoutFloatingPoint() {
        val positive = ExactMoneyInputParser.parseNonZero("1250.50", inr, decimalScale = 2)
        assertEquals(
            ExactMoneyParseResult.Success(MoneyAmount(125_050L, inr)),
            positive,
        )

        val negative = ExactMoneyInputParser.parseNonZero("-250.05", inr, decimalScale = 2)
        assertEquals(
            ExactMoneyParseResult.Success(MoneyAmount(-25_005L, inr)),
            negative,
        )

        val wholeNumber = ExactMoneyInputParser.parseNonZero("400", inr, decimalScale = 2)
        assertEquals(
            ExactMoneyParseResult.Success(MoneyAmount(40_000L, inr)),
            wholeNumber,
        )

        val leadingDot = ExactMoneyInputParser.parseNonZero("-.5", inr, decimalScale = 2)
        assertEquals(
            ExactMoneyParseResult.Success(MoneyAmount(-50L, inr)),
            leadingDot,
        )

        val commaDecimal = ExactMoneyInputParser.parseNonZero("42,75", inr, decimalScale = 2)
        assertEquals(
            ExactMoneyParseResult.Success(MoneyAmount(4_275L, inr)),
            commaDecimal,
        )
    }

    @Test
    fun supportsZeroAndThreeDecimalScaleCurrencies() {
        val jpyResult = ExactMoneyInputParser.parseNonZero("1500", jpy, decimalScale = 0)
        assertEquals(ExactMoneyParseResult.Success(MoneyAmount(1_500L, jpy)), jpyResult)

        val jpyWithDot = ExactMoneyInputParser.parseNonZero("1500.5", jpy, decimalScale = 0)
        assertEquals(
            ExactMoneyParseResult.Invalid(MoneyParseErrorReason.TOO_MANY_DECIMAL_PLACES),
            jpyWithDot,
        )

        val bhdResult = ExactMoneyInputParser.parseNonZero("12.345", bhd, decimalScale = 3)
        assertEquals(ExactMoneyParseResult.Success(MoneyAmount(12_345L, bhd)), bhdResult)
    }

    @Test
    fun rejectsBlankZeroInvalidFormatAndExcessDecimalPlaces() {
        assertEquals(
            ExactMoneyParseResult.Invalid(MoneyParseErrorReason.BLANK),
            ExactMoneyInputParser.parseNonZero("   ", inr, 2),
        )
        assertEquals(
            ExactMoneyParseResult.Invalid(MoneyParseErrorReason.ZERO_NOT_ALLOWED),
            ExactMoneyInputParser.parseNonZero("0", inr, 2),
        )
        assertEquals(
            ExactMoneyParseResult.Invalid(MoneyParseErrorReason.ZERO_NOT_ALLOWED),
            ExactMoneyInputParser.parseNonZero("-0.00", inr, 2),
        )
        assertEquals(
            ExactMoneyParseResult.Invalid(MoneyParseErrorReason.INVALID_FORMAT),
            ExactMoneyInputParser.parseNonZero("-", inr, 2),
        )
        assertEquals(
            ExactMoneyParseResult.Invalid(MoneyParseErrorReason.INVALID_FORMAT),
            ExactMoneyInputParser.parseNonZero("+10.00", inr, 2),
        )
        assertEquals(
            ExactMoneyParseResult.Invalid(MoneyParseErrorReason.INVALID_FORMAT),
            ExactMoneyInputParser.parseNonZero("12.3.4", inr, 2),
        )
        assertEquals(
            ExactMoneyParseResult.Invalid(MoneyParseErrorReason.TOO_MANY_DECIMAL_PLACES),
            ExactMoneyInputParser.parseNonZero("12.345", inr, 2),
        )
    }

    @Test
    fun reportsOverflowExplicitlyWithoutClampingAndHandlesLongBoundaries() {
        val maxExact = ExactMoneyInputParser.parseNonZero("92233720368547758.07", inr, 2)
        assertEquals(
            ExactMoneyParseResult.Success(MoneyAmount(Long.MAX_VALUE, inr)),
            maxExact,
        )

        val minExact = ExactMoneyInputParser.parseNonZero("-92233720368547758.08", inr, 2)
        assertEquals(
            ExactMoneyParseResult.Success(MoneyAmount(Long.MIN_VALUE, inr)),
            minExact,
        )

        val aboveMax = ExactMoneyInputParser.parseNonZero("92233720368547758.08", inr, 2)
        assertEquals(
            ExactMoneyParseResult.Invalid(MoneyParseErrorReason.OVERFLOW),
            aboveMax,
        )

        val belowMin = ExactMoneyInputParser.parseNonZero("-92233720368547758.09", inr, 2)
        assertEquals(
            ExactMoneyParseResult.Invalid(MoneyParseErrorReason.OVERFLOW),
            belowMin,
        )

        val hugeInput = ExactMoneyInputParser.parseNonZero("999999999999999999999", inr, 2)
        assertEquals(
            ExactMoneyParseResult.Invalid(MoneyParseErrorReason.OVERFLOW),
            hugeInput,
        )
    }

    @Test
    fun detectsNegativePrefixImmediately() {
        assertTrue(ExactMoneyInputParser.isNegativePrefix("-"))
        assertTrue(ExactMoneyInputParser.isNegativePrefix(" -12.00"))
        assertFalse(ExactMoneyInputParser.isNegativePrefix("12.00"))
        assertFalse(ExactMoneyInputParser.isNegativePrefix(""))
    }
}
