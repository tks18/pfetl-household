package io.github.tks18.pfetl.household.foundation

import io.github.tks18.pfetl.household.foundation.id.HouseholdId
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.id.nextCanonicalUuid
import io.github.tks18.pfetl.household.foundation.id.nextId
import io.github.tks18.pfetl.household.foundation.id.parseHouseholdId
import io.github.tks18.pfetl.household.foundation.id.trustedHouseholdId
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.ExactRoundingMode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.flatMap
import io.github.tks18.pfetl.household.foundation.result.fold
import io.github.tks18.pfetl.household.foundation.result.getOrNull
import io.github.tks18.pfetl.household.foundation.result.map
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.LocalWallTime
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import kotlin.jvm.JvmInline
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FoundationTypesTest {
    @Test
    fun typedIdsNormalizeLowercaseAndRoundTripThroughString() {
        val mixedCaseUuid = " 550E8400-E29B-41D4-A716-446655440000 "
        val expectedCanonical = "550e8400-e29b-41d4-a716-446655440000"

        val parsed = SampleEntityId.parse(mixedCaseUuid)
        val entityId = assertIs<AppResult.Success<SampleEntityId>>(parsed).value
        assertEquals(expectedCanonical, entityId.value)

        val reparsed = SampleEntityId.parse(entityId.value)
        assertEquals(entityId, assertIs<AppResult.Success<SampleEntityId>>(reparsed).value)
        assertEquals(entityId, SampleEntityId.fromTrusted(entityId.value))
    }

    @Test
    fun distinctTypedIdsWithSameUuidAreNotEqualAcrossEntityKinds() {
        val rawUuid = "550e8400-e29b-41d4-a716-446655440001"

        val first: HouseholdId = SampleEntityId.fromTrusted(rawUuid)
        val second: HouseholdId = AlternateEntityId.fromTrusted(rawUuid)

        assertNotEquals(first, second)
        assertEquals(2, setOf(first, second).size)
    }

    @Test
    fun invalidOrBlankUuidProducesStructuredValidationFailure() {
        val blank = SampleEntityId.parse("   ")
        val blankError = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(blank).error)
        assertEquals("sampleEntityId", blankError.field)
        assertEquals(ValidationReason.REQUIRED, blankError.reason)

        val malformed = SampleEntityId.parse("not-a-uuid")
        val malformedError = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(malformed).error)
        assertEquals("sampleEntityId", malformedError.field)
        assertEquals(ValidationReason.INVALID_FORMAT, malformedError.reason)

        assertFailsWith<IllegalArgumentException> {
            SampleEntityId.fromTrusted("550E8400-E29B-41D4-A716-446655440000")
        }
    }

    @Test
    fun deterministicIdGeneratorProducesSequentialCanonicalAndTypedIds() {
        val generator = SequentialFakeIdGenerator()

        assertEquals("00000000-0000-0000-0000-000000000001", generator.nextCanonicalUuid())
        assertEquals("00000000-0000-0000-0000-000000000002", generator.nextId(::SampleEntityId).value)
        assertEquals("00000000-0000-0000-0000-000000000003", generator.nextId(::AlternateEntityId).value)
    }

    @Test
    fun currencyCodeNormalizesUppercaseTrimsAndRejectsInvalidCodes() {
        val inr = assertIs<AppResult.Success<CurrencyCode>>(CurrencyCode.parse(" inr ")).value
        assertEquals("INR", inr.value)
        assertEquals("INR", inr.toString())
        assertEquals(CurrencyCode.fromTrusted("INR"), inr)

        val usd = CurrencyCode.fromTrusted("USD")
        assertTrue(inr < usd)

        val blankError =
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(CurrencyCode.parse("  ")).error)
        assertEquals("currencyCode", blankError.field)
        assertEquals(ValidationReason.REQUIRED, blankError.reason)

        listOf("IN", "USDX", "12A", "U$1", "€SD").forEach { invalid ->
            val failure = assertIs<AppResult.Failure>(CurrencyCode.parse(invalid))
            val error = assertIs<AppError.Validation>(failure.error)
            assertEquals("currencyCode", error.field)
            assertEquals(ValidationReason.INVALID_FORMAT, error.reason)
        }

        assertFailsWith<IllegalArgumentException> {
            CurrencyCode.fromTrusted("inr")
        }
    }

    @Test
    fun moneyAmountSupportsExactSameCurrencyArithmeticAndRejectsMismatchOrOverflow() {
        val inr = CurrencyCode.fromTrusted("INR")
        val usd = CurrencyCode.fromTrusted("USD")

        val zero = MoneyAmount.zero(inr)
        assertTrue(zero.isZero)
        assertFalse(zero.isPositive)
        assertFalse(zero.isNegative)

        val opening = MoneyAmount(minorUnits = 125_50L, currency = inr)
        val expense = MoneyAmount(minorUnits = -25_50L, currency = inr)
        val combined = opening + expense
        assertEquals(MoneyAmount(minorUnits = 100_00L, currency = inr), combined)
        assertEquals(MoneyAmount(minorUnits = 151_00L, currency = inr), opening - expense)
        assertEquals(MoneyAmount(minorUnits = 25_50L, currency = inr), expense.absExact())
        assertEquals(MoneyAmount(minorUnits = -125_50L, currency = inr), -opening)
        assertEquals(MoneyAmount(minorUnits = 376_50L, currency = inr), opening * 3L)
        assertTrue(opening > combined)

        val usdAmount = MoneyAmount(minorUnits = 100_00L, currency = usd)
        assertFailsWith<IllegalArgumentException> { opening + usdAmount }
        assertFailsWith<IllegalArgumentException> { opening - usdAmount }
        assertFailsWith<IllegalArgumentException> { opening.compareTo(usdAmount) }

        assertFailsWith<ArithmeticException> {
            MoneyAmount(Long.MAX_VALUE, inr) + MoneyAmount(1L, inr)
        }
        assertFailsWith<ArithmeticException> {
            MoneyAmount(Long.MIN_VALUE, inr) - MoneyAmount(1L, inr)
        }
        assertFailsWith<ArithmeticException> {
            -MoneyAmount(Long.MIN_VALUE, inr)
        }
        assertFailsWith<ArithmeticException> {
            MoneyAmount(Long.MAX_VALUE, inr) * 2L
        }
    }

    @Test
    fun exactRateParsesRoundTripsAndMultipliesDeterministically() {
        val rate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse(" 83.2500 ")).value
        assertEquals(832_500L, rate.unscaled)
        assertEquals(4, rate.scale)
        assertEquals("83.2500", rate.toDecimalString())

        val integerRate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("100")).value
        assertEquals(100L, integerRate.unscaled)
        assertEquals(0, integerRate.scale)
        assertEquals("100", integerRate.toDecimalString())

        val tinyRate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("0.0001")).value
        assertEquals(1L, tinyRate.unscaled)
        assertEquals(4, tinyRate.scale)
        assertEquals("0.0001", tinyRate.toDecimalString())

        assertEquals(
            ValidationReason.REQUIRED,
            assertIs<AppError.Validation>(assertIs<AppResult.Failure>(ExactRate.parse(" ")).error).reason,
        )
        listOf("-1.5", "+1.5", "1..5", ".5", "5.", "1.2a").forEach { bad ->
            assertEquals(
                ValidationReason.INVALID_FORMAT,
                assertIs<AppError.Validation>(assertIs<AppResult.Failure>(ExactRate.parse(bad)).error).reason,
            )
        }
        listOf("0", "0.00", "1.1234567890123", "99999999999999999999").forEach { outOfRange ->
            assertEquals(
                ValidationReason.OUT_OF_RANGE,
                assertIs<AppError.Validation>(assertIs<AppResult.Failure>(ExactRate.parse(outOfRange)).error).reason,
            )
        }

        // Classic binary float drift case: 100.00 * 1.005 = 100.50 exactly.
        val exactRate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("1.005")).value
        assertEquals(100_50L, exactRate.multiplyExact(100_00L, ExactRoundingMode.UNNECESSARY))

        // Rounding modes on exact tie (remainder == divisor / 2) and UP away from zero
        val halfRate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("0.5")).value
        assertEquals(53L, halfRate.multiplyExact(105L, ExactRoundingMode.HALF_UP))
        assertEquals(52L, halfRate.multiplyExact(105L, ExactRoundingMode.HALF_EVEN))
        assertEquals(54L, halfRate.multiplyExact(107L, ExactRoundingMode.HALF_EVEN))
        assertEquals(52L, halfRate.multiplyExact(105L, ExactRoundingMode.DOWN))
        assertEquals(53L, halfRate.multiplyExact(105L, ExactRoundingMode.UP))
        assertEquals(-53L, halfRate.multiplyExact(-105L, ExactRoundingMode.HALF_UP))
        assertEquals(-52L, halfRate.multiplyExact(-105L, ExactRoundingMode.DOWN))
        assertEquals(-53L, halfRate.multiplyExact(-105L, ExactRoundingMode.UP))
        val tinyFractionRate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("0.1")).value
        assertEquals(11L, tinyFractionRate.multiplyExact(101L, ExactRoundingMode.UP))
        assertEquals(-11L, tinyFractionRate.multiplyExact(-101L, ExactRoundingMode.UP))
        assertFailsWith<ArithmeticException> {
            halfRate.multiplyExact(105L, ExactRoundingMode.UNNECESSARY)
        }

        // High-precision 128-bit intermediate multiplication without overflow
        val twelveScaleRate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("1.234567890123")).value
        assertEquals(1_234_567_890_123_000L, twelveScaleRate.multiplyExact(1_000_000_000_000_000L))

        val doubleRate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("2")).value
        assertFailsWith<ArithmeticException> {
            doubleRate.multiplyExact(Long.MAX_VALUE)
        }
    }

    @Test
    fun fakeClockAdvancesDeterministicallyWhileFinancialDateRemainsTimezoneImmune() {
        val clock =
            FakeHouseholdClock(
                currentMillis = EpochMillis(1_735_689_600_000L),
                currentDate = HouseholdDate(2025, 1, 1),
                zoneId = TimeZoneId.fromTrusted("Asia/Kolkata"),
            )

        val recordedDate = clock.today()
        assertEquals("2025-01-01", recordedDate.toIsoString())
        assertEquals(EpochMillis(1_735_689_600_000L), clock.now())

        // Changing device zone or advancing UTC millis later does not rewrite historical financial date values.
        clock.advance(
            deltaMillis = 86_400_000L,
            newDate = HouseholdDate(2025, 1, 2),
            newZoneId = TimeZoneId.fromTrusted("America/New_York"),
        )

        assertEquals("2025-01-01", recordedDate.toIsoString())
        assertEquals(HouseholdDate(2025, 1, 2), clock.today())
        assertEquals("America/New_York", clock.currentZoneId().value)
        assertTrue(clock.now() > EpochMillis(1_735_689_600_000L))
    }

    @Test
    fun householdDateAndWallTimeValidateCalendarsAndRejectMalformedInputs() {
        val leapDate = assertIs<AppResult.Success<HouseholdDate>>(HouseholdDate.parse("2024-02-29")).value
        assertEquals("2024-02-29", leapDate.toIsoString())

        val nonLeapError =
            assertIs<AppError.Validation>(
                assertIs<AppResult.Failure>(HouseholdDate.parse("2025-02-29")).error,
            )
        assertEquals(ValidationReason.OUT_OF_RANGE, nonLeapError.reason)

        val signedDigitsError =
            assertIs<AppError.Validation>(
                assertIs<AppResult.Failure>(HouseholdDate.parse("2025-+1-01")).error,
            )
        assertEquals(ValidationReason.INVALID_FORMAT, signedDigitsError.reason)

        val wallTime = assertIs<AppResult.Success<LocalWallTime>>(LocalWallTime.parse("09:05")).value
        assertEquals("09:05:00", wallTime.toIsoString())

        val badTimeError =
            assertIs<AppError.Validation>(
                assertIs<AppResult.Failure>(LocalWallTime.parse("25:00:00")).error,
            )
        assertEquals(ValidationReason.OUT_OF_RANGE, badTimeError.reason)
    }

    @Test
    fun appResultCombinatorsAndExhaustiveErrorMatchingCoverEveryVariant() {
        val parsed =
            HouseholdDate
                .parse("2025-04-15")
                .map { date -> "${date.year}-${date.month}" }
                .flatMap { summary ->
                    TimeZoneId.parse("Asia/Kolkata").map { zone -> "$summary@${zone.value}" }
                }

        assertEquals("2025-4@Asia/Kolkata", parsed.getOrNull())

        val failed: AppResult<String> =
            HouseholdDate
                .parse("")
                .map { it.toIsoString() }
        assertNull(failed.getOrNull())
        assertEquals(
            "validation:date",
            failed.fold(
                onSuccess = { "unexpected" },
                onFailure = { error -> classifyError(error) },
            ),
        )

        val allErrors: List<AppError> =
            listOf(
                AppError.Validation("amount", ValidationReason.OUT_OF_RANGE, "Amount out of range."),
                AppError.NotFound("Account", "00000000-0000-0000-0000-000000000001"),
                AppError.Conflict("duplicate_transfer", "Transfer already exists."),
                AppError.PolicyViolation("opening_balance_immutable", "Opening balance cannot be deleted."),
                AppError.ReadOnlyViolation(),
                AppError.StorageFailure("insert_entry", "SQLite write failed."),
                AppError.SecurityFailure("keystore_locked", "Biometric unlock required."),
                AppError.PlatformFailure("saf_picker", "Document provider unavailable."),
                AppError.Unexpected("Unexpected invariant failure."),
            )

        assertEquals(
            listOf(
                "validation:amount",
                "not_found:Account",
                "conflict:duplicate_transfer",
                "policy:opening_balance_immutable",
                "read_only",
                "storage:insert_entry",
                "security:keystore_locked",
                "platform:saf_picker",
                "unexpected",
            ),
            allErrors.map(::classifyError),
        )
    }

    private fun classifyError(error: AppError): String =
        when (error) {
            is AppError.Validation -> "validation:${error.field}"
            is AppError.NotFound -> "not_found:${error.entityKind}"
            is AppError.Conflict -> "conflict:${error.reason}"
            is AppError.PolicyViolation -> "policy:${error.rule}"
            is AppError.ReadOnlyViolation -> "read_only"
            is AppError.StorageFailure -> "storage:${error.operation}"
            is AppError.SecurityFailure -> "security:${error.reason}"
            is AppError.PlatformFailure -> "platform:${error.capability}"
            is AppError.Unexpected -> "unexpected"
        }

    @JvmInline
    private value class SampleEntityId(
        override val value: String,
    ) : HouseholdId {
        companion object {
            fun parse(raw: String): AppResult<SampleEntityId> =
                parseHouseholdId(field = "sampleEntityId", raw = raw, wrap = ::SampleEntityId)

            fun fromTrusted(value: String): SampleEntityId =
                trustedHouseholdId(field = "sampleEntityId", value = value, wrap = ::SampleEntityId)
        }
    }

    @JvmInline
    private value class AlternateEntityId(
        override val value: String,
    ) : HouseholdId {
        companion object {
            fun fromTrusted(value: String): AlternateEntityId =
                trustedHouseholdId(field = "alternateEntityId", value = value, wrap = ::AlternateEntityId)
        }
    }

    private class SequentialFakeIdGenerator : IdGenerator {
        private var counter: Int = 0

        override fun nextUuidString(): String {
            counter += 1
            val suffix = counter.toString().padStart(12, '0')
            return "00000000-0000-0000-0000-$suffix"
        }
    }

    private class FakeHouseholdClock(
        private var currentMillis: EpochMillis,
        private var currentDate: HouseholdDate,
        private var zoneId: TimeZoneId,
    ) : HouseholdClock {
        override fun now(): EpochMillis = currentMillis

        override fun today(): HouseholdDate = currentDate

        override fun currentZoneId(): TimeZoneId = zoneId

        fun advance(
            deltaMillis: Long,
            newDate: HouseholdDate,
            newZoneId: TimeZoneId = zoneId,
        ) {
            currentMillis = EpochMillis(currentMillis.value + deltaMillis)
            currentDate = newDate
            zoneId = newZoneId
        }
    }
}
