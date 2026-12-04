package io.github.tks18.pfetl.household.feature.currency.domain

import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CurrencyAndMoneyDomainTest {
    @Test
    fun currency_code_normalizes_uppercase() {
        val parsed = assertIs<AppResult.Success<CurrencyCode>>(CurrencyCode.parse("  inr \t")).value
        assertEquals("INR", parsed.value)

        val usd = assertIs<AppResult.Success<CurrencyCode>>(CurrencyCode.parse("Usd")).value
        assertEquals("USD", usd.value)
        assertTrue(parsed < usd)
    }

    @Test
    fun currency_code_blank_rejected() {
        listOf("", "   ", "\t\n").forEach { blank ->
            val failure = assertIs<AppResult.Failure>(CurrencyCode.parse(blank))
            val error = assertIs<AppError.Validation>(failure.error)
            assertEquals("currencyCode", error.field)
            assertEquals(ValidationReason.REQUIRED, error.reason)
        }
    }

    @Test
    fun currency_scale_below_zero_rejected() {
        val id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
        val inr = CurrencyCode.fromTrusted("INR")

        val result =
            Currency.create(
                id = id,
                code = inr,
                name = "Indian Rupee",
                symbol = "₹",
                decimalScale = -1,
            )
        val error = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
        assertEquals("decimalScale", error.field)
        assertEquals(ValidationReason.OUT_OF_RANGE, error.reason)

        assertFailsWith<IllegalArgumentException> {
            Currency(
                id = id,
                code = inr,
                name = "Indian Rupee",
                symbol = "₹",
                decimalScale = -1,
                symbolPosition = SymbolPosition.BEFORE,
                lifecycle = CurrencyLifecycle.ACTIVE,
                sortOrder = 1,
            )
        }
    }

    @Test
    fun currency_scale_above_six_rejected() {
        val id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
        val inr = CurrencyCode.fromTrusted("INR")

        val result =
            Currency.create(
                id = id,
                code = inr,
                name = "Indian Rupee",
                symbol = "₹",
                decimalScale = 7,
            )
        val error = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
        assertEquals("decimalScale", error.field)
        assertEquals(ValidationReason.OUT_OF_RANGE, error.reason)

        assertFailsWith<IllegalArgumentException> {
            Currency(
                id = id,
                code = inr,
                name = "Indian Rupee",
                symbol = "₹",
                decimalScale = 7,
                symbolPosition = SymbolPosition.BEFORE,
                lifecycle = CurrencyLifecycle.ACTIVE,
                sortOrder = 1,
            )
        }
    }

    @Test
    fun money_same_currency_add_exact() {
        val inr = CurrencyCode.fromTrusted("INR")
        val a = MoneyAmount(minorUnits = 123_45L, currency = inr)
        val b = MoneyAmount(minorUnits = 67_55L, currency = inr)
        assertEquals(MoneyAmount(minorUnits = 191_00L, currency = inr), a + b)
    }

    @Test
    fun money_same_currency_subtract_exact() {
        val inr = CurrencyCode.fromTrusted("INR")
        val a = MoneyAmount(minorUnits = 123_45L, currency = inr)
        val b = MoneyAmount(minorUnits = 200_00L, currency = inr)
        assertEquals(MoneyAmount(minorUnits = -76_55L, currency = inr), a - b)
    }

    @Test
    fun money_cross_currency_add_rejected() {
        val inr = MoneyAmount(minorUnits = 100_00L, currency = CurrencyCode.fromTrusted("INR"))
        val usd = MoneyAmount(minorUnits = 100_00L, currency = CurrencyCode.fromTrusted("USD"))

        assertFailsWith<IllegalArgumentException> { inr + usd }
        assertFailsWith<IllegalArgumentException> { inr - usd }
        assertFailsWith<IllegalArgumentException> { inr.compareTo(usd) }
    }

    @Test
    fun money_negate_long_min_rejected() {
        val inr = CurrencyCode.fromTrusted("INR")
        val minAmount = MoneyAmount(minorUnits = Long.MIN_VALUE, currency = inr)

        assertFailsWith<ArithmeticException> { minAmount.negate() }
        assertFailsWith<ArithmeticException> { minAmount.negateExact() }
        assertFailsWith<ArithmeticException> { -minAmount }
        assertFailsWith<ArithmeticException> { minAmount.absoluteValue() }
        assertFailsWith<ArithmeticException> { minAmount.absExact() }

        val negative = MoneyAmount(minorUnits = -42_50L, currency = inr)
        assertEquals(MoneyAmount(minorUnits = 42_50L, currency = inr), negative.negate())
        assertEquals(MoneyAmount(minorUnits = 42_50L, currency = inr), negative.absoluteValue())
    }

    @Test
    fun money_overflow_add_rejected() {
        val inr = CurrencyCode.fromTrusted("INR")

        assertFailsWith<ArithmeticException> {
            MoneyAmount(minorUnits = Long.MAX_VALUE, currency = inr) + MoneyAmount(minorUnits = 1L, currency = inr)
        }
        assertFailsWith<ArithmeticException> {
            MoneyAmount(minorUnits = Long.MIN_VALUE, currency = inr) + MoneyAmount(minorUnits = -1L, currency = inr)
        }
        assertFailsWith<ArithmeticException> {
            MoneyAmount(minorUnits = Long.MIN_VALUE, currency = inr) - MoneyAmount(minorUnits = 1L, currency = inr)
        }
        assertFailsWith<ArithmeticException> {
            MoneyAmount(minorUnits = Long.MAX_VALUE, currency = inr) * 2L
        }
    }

    @Test
    fun zero_retains_currency() {
        val inr = CurrencyCode.fromTrusted("INR")
        val usd = CurrencyCode.fromTrusted("USD")

        val zeroInr = MoneyAmount.zero(inr)
        val zeroUsd = MoneyAmount.zero(usd)

        assertTrue(zeroInr.isZero)
        assertEquals(inr, zeroInr.currency)
        assertEquals(usd, zeroUsd.currency)
        assertFalse(zeroInr == zeroUsd)
        assertEquals(MoneyAmount(minorUnits = 500L, currency = inr), zeroInr + MoneyAmount(500L, inr))
        assertFailsWith<IllegalArgumentException> { zeroInr + zeroUsd }
    }

    @Test
    fun currency_id_and_aggregate_validate_metadata_and_canonical_decimal_rendering() {
        val generator = IdGenerator { "550E8400-E29B-41D4-A716-446655440010" }
        val generatedId = generator.nextCurrencyId()
        assertEquals("550e8400-e29b-41d4-a716-446655440010", generatedId.value)

        val invalidId = CurrencyId.parse("bad-id")
        assertIs<AppResult.Failure>(invalidId)

        val inrCode = CurrencyCode.fromTrusted("INR")
        val blankName =
            Currency.create(
                id = generatedId,
                code = inrCode,
                name = "   ",
                symbol = "₹",
                decimalScale = 2,
            )
        val nameError = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(blankName).error)
        assertEquals(ValidationReason.REQUIRED, nameError.reason)

        val inr =
            assertIs<AppResult.Success<Currency>>(
                Currency.create(
                    id = generatedId,
                    code = inrCode,
                    name = "  Indian Rupee  ",
                    symbol = "   ",
                    decimalScale = 2,
                    symbolPosition = SymbolPosition.BEFORE,
                    lifecycle = CurrencyLifecycle.ACTIVE,
                    sortOrder = 1,
                ),
            ).value
        assertEquals("Indian Rupee", inr.name)
        assertNull(inr.symbol)
        assertTrue(inr.isActive)

        assertEquals("123.45", inr.formatCanonicalDecimal(MoneyAmount(123_45L, inrCode)))
        assertEquals("-0.05", inr.formatCanonicalDecimal(MoneyAmount(-5L, inrCode)))
        assertEquals("0.00", inr.formatCanonicalDecimal(MoneyAmount.zero(inrCode)))
        assertEquals(
            "-92233720368547758.08",
            inr.formatCanonicalDecimal(MoneyAmount(Long.MIN_VALUE, inrCode)),
        )

        val jpyCode = CurrencyCode.fromTrusted("JPY")
        assertEquals("1500", MoneyAmount(1500L, jpyCode).formatCanonicalDecimal(0))
        assertEquals("0", MoneyAmount.zero(jpyCode).formatCanonicalDecimal(0))

        assertFailsWith<IllegalArgumentException> {
            inr.formatCanonicalDecimal(MoneyAmount(100L, jpyCode))
        }
        assertFailsWith<IllegalArgumentException> {
            MoneyAmount(100L, inrCode).formatCanonicalDecimal(7)
        }
    }
}
