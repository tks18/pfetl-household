package io.github.tks18.pfetl.household.feature.currency.domain

import io.github.tks18.pfetl.household.feature.currency.application.CurrencyConverter
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.application.port.ExchangeRateReadRepository
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.ExactRoundingMode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class ExchangeRateAndConversionTest {
    private val usdId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
    private val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002")
    private val jpyId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000003")
    private val bhdId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000004")

    private val usd =
        Currency(
            id = usdId,
            code = CurrencyCode.fromTrusted("USD"),
            name = "US Dollar",
            symbol = "$",
            decimalScale = 2,
            symbolPosition = SymbolPosition.BEFORE,
            lifecycle = CurrencyLifecycle.ACTIVE,
            sortOrder = 1,
        )
    private val inr =
        Currency(
            id = inrId,
            code = CurrencyCode.fromTrusted("INR"),
            name = "Indian Rupee",
            symbol = "₹",
            decimalScale = 2,
            symbolPosition = SymbolPosition.BEFORE,
            lifecycle = CurrencyLifecycle.ACTIVE,
            sortOrder = 2,
        )
    private val jpy =
        Currency(
            id = jpyId,
            code = CurrencyCode.fromTrusted("JPY"),
            name = "Japanese Yen",
            symbol = "¥",
            decimalScale = 0,
            symbolPosition = SymbolPosition.BEFORE,
            lifecycle = CurrencyLifecycle.ACTIVE,
            sortOrder = 3,
        )
    private val bhd =
        Currency(
            id = bhdId,
            code = CurrencyCode.fromTrusted("BHD"),
            name = "Bahraini Dinar",
            symbol = "BD",
            decimalScale = 3,
            symbolPosition = SymbolPosition.AFTER,
            lifecycle = CurrencyLifecycle.ACTIVE,
            sortOrder = 4,
        )

    @Test
    fun rate_rejects_same_base_quote() {
        val rate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("86.58475")).value
        val result =
            ExchangeRateFact.create(
                id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000001"),
                baseCurrencyId = usdId,
                quoteCurrencyId = usdId,
                effectiveDate = HouseholdDate(2025, 1, 1),
                rate = rate,
                source = ExchangeRateSource.MANUAL,
                createdAt = EpochMillis(1_735_689_600_000L),
            )
        val error = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(result).error)
        assertEquals(ValidationReason.INVALID_STATE, error.reason)

        assertFailsWith<IllegalArgumentException> {
            ExchangeRateFact(
                id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000001"),
                baseCurrencyId = inrId,
                quoteCurrencyId = inrId,
                effectiveDate = HouseholdDate(2025, 1, 1),
                rate = rate,
                source = ExchangeRateSource.MANUAL,
                createdAt = EpochMillis(1_735_689_600_000L),
            )
        }
    }

    @Test
    fun rate_rejects_zero_or_negative() {
        listOf("0", "0.0000", "0.000000000000").forEach { zero ->
            val err = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(ExactRate.parse(zero)).error)
            assertEquals(ValidationReason.OUT_OF_RANGE, err.reason)
        }
        listOf("-1", "-86.58475").forEach { negative ->
            val err = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(ExactRate.parse(negative)).error)
            assertEquals(ValidationReason.INVALID_FORMAT, err.reason)
        }
        assertFailsWith<IllegalArgumentException> { ExactRate(unscaled = 0L, scale = 2) }
        assertFailsWith<IllegalArgumentException> { ExactRate(unscaled = -100L, scale = 2) }
    }

    @Test
    fun rate_round_trip_preserves_unscaled_and_scale() {
        val parsed = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("86.584750")).value
        assertEquals(8_658_475_0L / 10L * 10L, parsed.unscaled)
        assertEquals(8_658_4750L, parsed.unscaled)
        assertEquals(6, parsed.scale)
        assertEquals("86.584750", parsed.toDecimalString())

        val reparsed = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse(parsed.toDecimalString())).value
        assertEquals(parsed, reparsed)
    }

    @Test
    fun convert_exact_no_rounding_delta() {
        val rate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("86.58")).value
        val fact = sampleFact(idSuffix = "0001", base = usdId, quote = inrId, rate = rate)
        val converter =
            CurrencyConverter(
                currencies = FakeCurrencyReadRepo(listOf(usd, inr)),
                exchangeRates = FakeExchangeRateReadRepo(listOf(fact)),
            )

        val conversion =
            assertIs<AppResult.Success<MoneyConversion>>(
                converter.convert(
                    sourceMoney = MoneyAmount(minorUnits = 100_00L, currency = usd.code),
                    sourceCurrency = usd,
                    targetCurrency = inr,
                    rateFact = fact,
                    roundingMode = ExactRoundingMode.UNNECESSARY,
                ),
            ).value

        assertEquals(MoneyAmount(minorUnits = 865_800L, currency = inr.code), conversion.target)
        assertEquals(fact.id, conversion.rateFactId)
        assertEquals(RateDirection.DIRECT, conversion.rateDirection)
        assertEquals(ExactRoundingMode.UNNECESSARY, conversion.roundingMode)
        assertEquals(0L, conversion.roundingDeltaMinor)
    }

    @Test
    fun convert_fractional_target_uses_requested_rounding() {
        val converter = CurrencyConverter(FakeCurrencyReadRepo(listOf(usd, inr)), FakeExchangeRateReadRepo(emptyList()))

        // 1 USD = 86.58475 INR; $100.00 -> 8658.475 INR (865847.5 minor INR: exact tie at .5)
        val tieRate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("86.58475")).value
        val tieFact = sampleFact(idSuffix = "0002", base = usdId, quote = inrId, rate = tieRate)
        val sourceHundredUsd = MoneyAmount(minorUnits = 100_00L, currency = usd.code)

        val halfUp =
            assertIs<AppResult.Success<MoneyConversion>>(
                converter.convert(sourceHundredUsd, usd, inr, tieFact, ExactRoundingMode.HALF_UP),
            ).value
        assertEquals(865_848L, halfUp.target.minorUnits)
        assertEquals(1L, halfUp.roundingDeltaMinor)

        // 865847 is odd -> HALF_EVEN rounds to 865848
        val halfEven =
            assertIs<AppResult.Success<MoneyConversion>>(
                converter.convert(sourceHundredUsd, usd, inr, tieFact, ExactRoundingMode.HALF_EVEN),
            ).value
        assertEquals(865_848L, halfEven.target.minorUnits)
        assertEquals(1L, halfEven.roundingDeltaMinor)

        // $100.00 * 86.58465 = 865846.5 minor INR -> 865846 is even, so HALF_EVEN keeps 865846
        val evenTieRate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("86.58465")).value
        val evenTieFact = sampleFact(idSuffix = "0003", base = usdId, quote = inrId, rate = evenTieRate)
        val halfEvenStay =
            assertIs<AppResult.Success<MoneyConversion>>(
                converter.convert(sourceHundredUsd, usd, inr, evenTieFact, ExactRoundingMode.HALF_EVEN),
            ).value
        assertEquals(865_846L, halfEvenStay.target.minorUnits)
        assertEquals(0L, halfEvenStay.roundingDeltaMinor)

        val down =
            assertIs<AppResult.Success<MoneyConversion>>(
                converter.convert(sourceHundredUsd, usd, inr, tieFact, ExactRoundingMode.DOWN),
            ).value
        assertEquals(865_847L, down.target.minorUnits)
        assertEquals(0L, down.roundingDeltaMinor)

        val up =
            assertIs<AppResult.Success<MoneyConversion>>(
                converter.convert(sourceHundredUsd, usd, inr, tieFact, ExactRoundingMode.UP),
            ).value
        assertEquals(865_848L, up.target.minorUnits)
        assertEquals(1L, up.roundingDeltaMinor)

        // Negative amount tie rounds away from zero for HALF_UP/UP with delta = -1L
        val negativeHundredUsd = MoneyAmount(minorUnits = -100_00L, currency = usd.code)
        val negHalfUp =
            assertIs<AppResult.Success<MoneyConversion>>(
                converter.convert(negativeHundredUsd, usd, inr, tieFact, ExactRoundingMode.HALF_UP),
            ).value
        assertEquals(-865_848L, negHalfUp.target.minorUnits)
        assertEquals(-1L, negHalfUp.roundingDeltaMinor)

        val unnecessaryErr =
            assertIs<AppError.Validation>(
                assertIs<AppResult.Failure>(
                    converter.convert(sourceHundredUsd, usd, inr, tieFact, ExactRoundingMode.UNNECESSARY),
                ).error,
            )
        assertEquals(ValidationReason.INVALID_STATE, unnecessaryErr.reason)
    }

    @Test
    fun inverse_conversion_marks_inverted_direction() {
        runSynchronousSuspend {
            val usdToInrRate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("80.00")).value
            val usdToInrFact = sampleFact(idSuffix = "0010", base = usdId, quote = inrId, rate = usdToInrRate)
            val converter =
                CurrencyConverter(
                    currencies = FakeCurrencyReadRepo(listOf(usd, inr)),
                    exchangeRates = FakeExchangeRateReadRepo(listOf(usdToInrFact)),
                )

            // Silent inversion is forbidden by default in convertWithLatestRate
            val rejectedSilentInverse =
                converter.convertWithLatestRate(
                    sourceMoney = MoneyAmount(minorUnits = 8_000_00L, currency = inr.code),
                    targetCurrencyId = usd.id,
                    asOfDate = HouseholdDate(2025, 1, 15),
                    roundingMode = ExactRoundingMode.HALF_UP,
                )
            assertIs<AppError.NotFound>(assertIs<AppResult.Failure>(rejectedSilentInverse).error)

            // Explicit opt-in marks INVERTED direction
            val invertedWithOptIn =
                assertIs<AppResult.Success<MoneyConversion>>(
                    converter.convertWithLatestRate(
                        sourceMoney = MoneyAmount(minorUnits = 8_000_00L, currency = inr.code),
                        targetCurrencyId = usd.id,
                        asOfDate = HouseholdDate(2025, 1, 15),
                        roundingMode = ExactRoundingMode.UNNECESSARY,
                        allowInverseFallback = true,
                    ),
                ).value
            assertEquals(MoneyAmount(minorUnits = 100_00L, currency = usd.code), invertedWithOptIn.target)
            assertEquals(RateDirection.INVERTED, invertedWithOptIn.rateDirection)
            assertEquals(usdToInrFact.id, invertedWithOptIn.rateFactId)
            assertEquals(0L, invertedWithOptIn.roundingDeltaMinor)

            // Explicit invert(...) utility returns ExactRate 0.012500
            val explicitInverse =
                assertIs<AppResult.Success<ExactRate>>(
                    converter.invert(usdToInrFact, targetScale = 6, roundingMode = ExactRoundingMode.UNNECESSARY),
                ).value
            assertEquals(ExactRate(unscaled = 12_500L, scale = 6), explicitInverse)

            // Inversion rounding to zero at tiny scale fails cleanly
            val bigRateFact =
                sampleFact(
                    idSuffix = "0011",
                    base = usdId,
                    quote = inrId,
                    rate = ExactRate(unscaled = 10_000L, scale = 0),
                )
            val underflowInvert = converter.invert(bigRateFact, targetScale = 2, roundingMode = ExactRoundingMode.DOWN)
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(underflowInvert).error)
        }
    }

    @Test
    fun cross_currency_conversion_never_uses_double() {
        val converter =
            CurrencyConverter(
                currencies = FakeCurrencyReadRepo(listOf(usd, jpy, bhd)),
                exchangeRates = FakeExchangeRateReadRepo(emptyList()),
            )

        // Large integer value exceeding Double's 53-bit exact mantissa (2^53 = 9_007_199_254_740_992)
        // Rate = 1.000001 -> 9_007_199_254_741_000L * 1.000001 = 9_007_208_261_940_254.741 -> HALF_UP ...255
        val preciseRate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("1.000001")).value
        val largeFact = sampleFact(idSuffix = "0020", base = usdId, quote = inrId, rate = preciseRate)
        val largeSource = MoneyAmount(minorUnits = 9_007_199_254_741_000L, currency = usd.code)
        val largeResult =
            assertIs<AppResult.Success<MoneyConversion>>(
                converter.convert(largeSource, usd, inr, largeFact, ExactRoundingMode.HALF_UP),
            ).value
        assertEquals(9_007_208_261_940_255L, largeResult.target.minorUnits)
        assertEquals(1L, largeResult.roundingDeltaMinor)

        // Mixed scales: 1 USD (scale 2) = 152.50 JPY (scale 0) -> $100.00 (10_000) -> ¥15_250
        val usdToJpy =
            sampleFact(
                idSuffix = "0021",
                base = usdId,
                quote = jpyId,
                rate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("152.50")).value,
            )
        val jpyConversion =
            assertIs<AppResult.Success<MoneyConversion>>(
                converter.convert(
                    sourceMoney = MoneyAmount(100_00L, usd.code),
                    sourceCurrency = usd,
                    targetCurrency = jpy,
                    rateFact = usdToJpy,
                    roundingMode = ExactRoundingMode.UNNECESSARY,
                ),
            ).value
        assertEquals(MoneyAmount(15_250L, jpy.code), jpyConversion.target)

        // Mixed scales inverted: 1 BHD (scale 3) = 2.65 USD (scale 2) -> $530.00 (53_000) -> 200.000 BHD (200_000)
        val bhdToUsd =
            sampleFact(
                idSuffix = "0022",
                base = bhdId,
                quote = usdId,
                rate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("2.65")).value,
            )
        val bhdConversion =
            assertIs<AppResult.Success<MoneyConversion>>(
                converter.convert(
                    sourceMoney = MoneyAmount(530_00L, usd.code),
                    sourceCurrency = usd,
                    targetCurrency = bhd,
                    rateFact = bhdToUsd,
                    roundingMode = ExactRoundingMode.UNNECESSARY,
                ),
            ).value
        assertEquals(MoneyAmount(200_000L, bhd.code), bhdConversion.target)
        assertEquals(RateDirection.INVERTED, bhdConversion.rateDirection)
    }

    @Test
    fun conversion_overflow_fails_explicitly() {
        val fact =
            sampleFact(
                idSuffix = "0030",
                base = usdId,
                quote = inrId,
                rate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("2.00")).value,
            )
        val converter =
            CurrencyConverter(
                currencies = FakeCurrencyReadRepo(listOf(usd, inr)),
                exchangeRates = FakeExchangeRateReadRepo(listOf(fact)),
            )

        val positiveOverflow =
            converter.convert(
                sourceMoney = MoneyAmount(minorUnits = Long.MAX_VALUE, currency = usd.code),
                sourceCurrency = usd,
                targetCurrency = inr,
                rateFact = fact,
                roundingMode = ExactRoundingMode.HALF_UP,
            )
        val posErr = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(positiveOverflow).error)
        assertEquals(ValidationReason.OUT_OF_RANGE, posErr.reason)

        val negativeOverflow =
            converter.convert(
                sourceMoney = MoneyAmount(minorUnits = Long.MIN_VALUE, currency = usd.code),
                sourceCurrency = usd,
                targetCurrency = inr,
                rateFact = fact,
                roundingMode = ExactRoundingMode.HALF_UP,
            )
        val negErr = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(negativeOverflow).error)
        assertEquals(ValidationReason.OUT_OF_RANGE, negErr.reason)
    }

    @Test
    fun latest_rate_selection_deterministic_and_excludes_future_dates() {
        runSynchronousSuspend {
            val earlierFact =
                ExchangeRateFact(
                    id = ExchangeRateId.fromTrusted("20000000-0000-0000-0000-000000000001"),
                    baseCurrencyId = usdId,
                    quoteCurrencyId = inrId,
                    effectiveDate = HouseholdDate(2025, 1, 1),
                    rate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("86.00")).value,
                    source = ExchangeRateSource.MANUAL,
                    createdAt = EpochMillis(1_000L),
                )
            val sameDayOlder =
                ExchangeRateFact(
                    id = ExchangeRateId.fromTrusted("20000000-0000-0000-0000-000000000002"),
                    baseCurrencyId = usdId,
                    quoteCurrencyId = inrId,
                    effectiveDate = HouseholdDate(2025, 1, 10),
                    rate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("86.50")).value,
                    source = ExchangeRateSource.MIGRATED,
                    createdAt = EpochMillis(2_000L),
                )
            val sameDayNewer =
                ExchangeRateFact(
                    id = ExchangeRateId.fromTrusted("20000000-0000-0000-0000-000000000003"),
                    baseCurrencyId = usdId,
                    quoteCurrencyId = inrId,
                    effectiveDate = HouseholdDate(2025, 1, 10),
                    rate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("86.75")).value,
                    source = ExchangeRateSource.SYSTEM,
                    createdAt = EpochMillis(3_000L),
                )
            val futureFact =
                ExchangeRateFact(
                    id = ExchangeRateId.fromTrusted("20000000-0000-0000-0000-000000000004"),
                    baseCurrencyId = usdId,
                    quoteCurrencyId = inrId,
                    effectiveDate = HouseholdDate(2025, 2, 1),
                    rate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("88.00")).value,
                    source = ExchangeRateSource.MANUAL,
                    createdAt = EpochMillis(4_000L),
                )

            val converter =
                CurrencyConverter(
                    currencies = FakeCurrencyReadRepo(listOf(usd, inr)),
                    exchangeRates =
                        FakeExchangeRateReadRepo(
                            listOf(earlierFact, sameDayOlder, sameDayNewer, futureFact),
                        ),
                )

            // Past as-of before any rate -> NotFound
            val beforeAny =
                converter.convertWithLatestRate(
                    sourceMoney = MoneyAmount(100_00L, usd.code),
                    targetCurrencyId = inrId,
                    asOfDate = HouseholdDate(2024, 12, 31),
                    roundingMode = ExactRoundingMode.HALF_UP,
                )
            assertIs<AppError.NotFound>(assertIs<AppResult.Failure>(beforeAny).error)

            // Mid-month picks sameDayNewer (2025-01-10, created 3000) and ignores 2025-02-01 futureFact
            val jan15 =
                assertIs<AppResult.Success<MoneyConversion>>(
                    converter.convertWithLatestRate(
                        sourceMoney = MoneyAmount(100_00L, usd.code),
                        targetCurrencyId = inrId,
                        asOfDate = HouseholdDate(2025, 1, 15),
                        roundingMode = ExactRoundingMode.UNNECESSARY,
                    ),
                ).value
            assertEquals(sameDayNewer.id, jan15.rateFactId)
            assertEquals(MoneyAmount(867_500L, inr.code), jan15.target)
        }
    }

    private fun sampleFact(
        idSuffix: String,
        base: CurrencyId,
        quote: CurrencyId,
        rate: ExactRate,
    ): ExchangeRateFact =
        ExchangeRateFact(
            id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-00000000$idSuffix"),
            baseCurrencyId = base,
            quoteCurrencyId = quote,
            effectiveDate = HouseholdDate(2025, 1, 1),
            rate = rate,
            source = ExchangeRateSource.MANUAL,
            createdAt = EpochMillis(1_735_689_600_000L),
        )

    @Test
    fun derive_from_amounts_preserves_exact_decimals_and_rounds_non_terminating_deterministically() {
        val usdToInr =
            ExactRate.deriveFromAmounts(
                sourceMinorUnits = 10_000L,
                sourceScale = 2,
                destinationMinorUnits = 855_000L,
                destinationScale = 2,
                roundingMode = ExactRoundingMode.UNNECESSARY,
            )
        assertEquals("85.5", usdToInr.toDecimalString())

        val inrToUsd =
            ExactRate.deriveFromAmounts(
                sourceMinorUnits = 1_000_000L,
                sourceScale = 2,
                destinationMinorUnits = 12_000L,
                destinationScale = 2,
                roundingMode = ExactRoundingMode.UNNECESSARY,
            )
        assertEquals("0.012", inrToUsd.toDecimalString())

        val jpyToBhd =
            ExactRate.deriveFromAmounts(
                sourceMinorUnits = 10_000L,
                sourceScale = 0,
                destinationMinorUnits = 25_000L,
                destinationScale = 3,
                roundingMode = ExactRoundingMode.UNNECESSARY,
            )
        assertEquals("0.0025", jpyToBhd.toDecimalString())

        val nonTerminating =
            ExactRate.deriveFromAmounts(
                sourceMinorUnits = 855_000L,
                sourceScale = 2,
                destinationMinorUnits = 10_000L,
                destinationScale = 2,
                roundingMode = ExactRoundingMode.HALF_UP,
            )
        assertEquals("0.011695906433", nonTerminating.toDecimalString())

        assertFailsWith<ArithmeticException> {
            ExactRate.deriveFromAmounts(
                sourceMinorUnits = 855_000L,
                sourceScale = 2,
                destinationMinorUnits = 10_000L,
                destinationScale = 2,
                roundingMode = ExactRoundingMode.UNNECESSARY,
            )
        }
        assertFailsWith<ArithmeticException> {
            ExactRate.deriveFromAmounts(
                sourceMinorUnits = Long.MAX_VALUE,
                sourceScale = 0,
                destinationMinorUnits = 1L,
                destinationScale = 6,
                roundingMode = ExactRoundingMode.HALF_UP,
            )
        }
        assertFailsWith<ArithmeticException> {
            ExactRate.deriveFromAmounts(
                sourceMinorUnits = 1L,
                sourceScale = 6,
                destinationMinorUnits = Long.MAX_VALUE,
                destinationScale = 0,
                roundingMode = ExactRoundingMode.HALF_UP,
            )
        }
    }

    @Test
    fun derive_from_signed_same_sign_amounts_matches_magnitude_and_rejects_mismatched_signs() {
        val positiveRate =
            ExactRate.deriveFromSignedSameSignAmounts(
                sourceMinorUnits = 10_000L,
                sourceScale = 2,
                destinationMinorUnits = 855_000L,
                destinationScale = 2,
                roundingMode = ExactRoundingMode.HALF_UP,
            )
        val negativeRate =
            ExactRate.deriveFromSignedSameSignAmounts(
                sourceMinorUnits = -10_000L,
                sourceScale = 2,
                destinationMinorUnits = -855_000L,
                destinationScale = 2,
                roundingMode = ExactRoundingMode.HALF_UP,
            )
        assertEquals(positiveRate, negativeRate)
        assertEquals("85.5", negativeRate.toDecimalString())

        assertFailsWith<IllegalArgumentException> {
            ExactRate.deriveFromSignedSameSignAmounts(
                sourceMinorUnits = -10_000L,
                sourceScale = 2,
                destinationMinorUnits = 855_000L,
                destinationScale = 2,
            )
        }
        assertFailsWith<IllegalArgumentException> {
            ExactRate.deriveFromSignedSameSignAmounts(
                sourceMinorUnits = 0L,
                sourceScale = 2,
                destinationMinorUnits = 855_000L,
                destinationScale = 2,
            )
        }
        assertFailsWith<ArithmeticException> {
            ExactRate.deriveFromSignedSameSignAmounts(
                sourceMinorUnits = Long.MIN_VALUE,
                sourceScale = 2,
                destinationMinorUnits = -100L,
                destinationScale = 2,
            )
        }
        assertFailsWith<ArithmeticException> {
            ExactRate.deriveFromSignedSameSignAmounts(
                sourceMinorUnits = -300L,
                sourceScale = 2,
                destinationMinorUnits = -10_000L,
                destinationScale = 2,
                roundingMode = ExactRoundingMode.UNNECESSARY,
            )
        }
    }

    private class FakeCurrencyReadRepo(
        items: List<Currency>,
    ) : CurrencyReadRepository {
        private val byId = items.associateBy { it.id }
        private val byCode = items.associateBy { it.code }

        override suspend fun get(id: CurrencyId): AppResult<Currency?> = AppResult.Success(byId[id])

        override suspend fun getByCode(code: CurrencyCode): AppResult<Currency?> = AppResult.Success(byCode[code])

        override suspend fun listActive(): AppResult<List<Currency>> =
            AppResult.Success(byId.values.filter { it.isActive })

        override suspend fun listAll(): AppResult<List<Currency>> = AppResult.Success(byId.values.toList())
    }

    private class FakeExchangeRateReadRepo(
        private val facts: List<ExchangeRateFact>,
    ) : ExchangeRateReadRepository {
        override suspend fun get(id: ExchangeRateId): AppResult<ExchangeRateFact?> =
            AppResult.Success(facts.firstOrNull { it.id == id })

        override suspend fun selectLatestEligible(
            baseCurrencyId: CurrencyId,
            quoteCurrencyId: CurrencyId,
            asOfDate: HouseholdDate,
        ): AppResult<ExchangeRateFact?> {
            val selected =
                facts
                    .filter {
                        it.baseCurrencyId == baseCurrencyId &&
                            it.quoteCurrencyId == quoteCurrencyId &&
                            it.effectiveDate <= asOfDate
                    }.sortedWith(
                        compareByDescending<ExchangeRateFact> { it.effectiveDate }
                            .thenByDescending { it.createdAt }
                            .thenByDescending { it.id.value },
                    ).firstOrNull()
            return AppResult.Success(selected)
        }

        override suspend fun listForPair(
            baseCurrencyId: CurrencyId,
            quoteCurrencyId: CurrencyId,
            fromDate: HouseholdDate,
            toDate: HouseholdDate,
        ): AppResult<List<ExchangeRateFact>> =
            AppResult.Success(
                facts
                    .filter {
                        it.baseCurrencyId == baseCurrencyId &&
                            it.quoteCurrencyId == quoteCurrencyId &&
                            it.effectiveDate in fromDate..toDate
                    }.sortedWith(
                        compareByDescending<ExchangeRateFact> { it.effectiveDate }
                            .thenByDescending { it.createdAt }
                            .thenByDescending { it.id.value },
                    ),
            )
    }

    private fun runSynchronousSuspend(block: suspend () -> Unit) {
        var failure: Throwable? = null
        var completed = false
        block.startCoroutine(
            Continuation(EmptyCoroutineContext) { outcome ->
                completed = true
                failure = outcome.exceptionOrNull()
            },
        )
        check(completed) { "Expected synchronous test coroutine to complete immediately." }
        failure?.let { throw it }
    }
}
