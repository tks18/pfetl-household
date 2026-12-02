package io.github.tks18.pfetl.household.foundation

import io.github.tks18.pfetl.household.foundation.id.AccountId
import io.github.tks18.pfetl.household.foundation.id.AutomationRuleId
import io.github.tks18.pfetl.household.foundation.id.BudgetId
import io.github.tks18.pfetl.household.foundation.id.CategoryId
import io.github.tks18.pfetl.household.foundation.id.EvidenceItemId
import io.github.tks18.pfetl.household.foundation.id.EvidencePayloadId
import io.github.tks18.pfetl.household.foundation.id.HouseholdId
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.id.TransactionId
import io.github.tks18.pfetl.household.foundation.id.TransferPairId
import io.github.tks18.pfetl.household.foundation.id.nextAccountId
import io.github.tks18.pfetl.household.foundation.id.nextAutomationRuleId
import io.github.tks18.pfetl.household.foundation.id.nextBudgetId
import io.github.tks18.pfetl.household.foundation.id.nextCategoryId
import io.github.tks18.pfetl.household.foundation.id.nextEvidenceItemId
import io.github.tks18.pfetl.household.foundation.id.nextEvidencePayloadId
import io.github.tks18.pfetl.household.foundation.id.nextTransactionId
import io.github.tks18.pfetl.household.foundation.id.nextTransferPairId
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FoundationTypesTest {
    @Test
    fun typedIdsNormalizeLowercaseAndRoundTripThroughString() {
        val mixedCaseUuid = " 550E8400-E29B-41D4-A716-446655440000 "
        val expectedCanonical = "550e8400-e29b-41d4-a716-446655440000"

        val parsedAccount = AccountId.parse(mixedCaseUuid)
        val accountId = assertIs<AppResult.Success<AccountId>>(parsedAccount).value
        assertEquals(expectedCanonical, accountId.value)

        val reparsed = AccountId.parse(accountId.value)
        assertEquals(accountId, assertIs<AppResult.Success<AccountId>>(reparsed).value)
        assertEquals(accountId, AccountId.fromTrusted(accountId.value))
    }

    @Test
    fun distinctTypedIdsWithSameUuidAreNotEqualAcrossEntityKinds() {
        val rawUuid = "550e8400-e29b-41d4-a716-446655440001"

        val accountId: HouseholdId = AccountId.fromTrusted(rawUuid)
        val categoryId: HouseholdId = CategoryId.fromTrusted(rawUuid)
        val transactionId: HouseholdId = TransactionId.fromTrusted(rawUuid)
        val transferPairId: HouseholdId = TransferPairId.fromTrusted(rawUuid)
        val evidenceItemId: HouseholdId = EvidenceItemId.fromTrusted(rawUuid)
        val evidencePayloadId: HouseholdId = EvidencePayloadId.fromTrusted(rawUuid)
        val budgetId: HouseholdId = BudgetId.fromTrusted(rawUuid)
        val ruleId: HouseholdId = AutomationRuleId.fromTrusted(rawUuid)

        assertNotEquals(accountId, categoryId)
        assertNotEquals(transactionId, transferPairId)
        assertNotEquals(evidenceItemId, evidencePayloadId)
        assertNotEquals(budgetId, ruleId)
        assertEquals(
            8,
            setOf(
                accountId,
                categoryId,
                transactionId,
                transferPairId,
                evidenceItemId,
                evidencePayloadId,
                budgetId,
                ruleId,
            ).size,
        )
    }

    @Test
    fun invalidOrBlankUuidProducesStructuredValidationFailure() {
        val blank = TransactionId.parse("   ")
        val blankError = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(blank).error)
        assertEquals("transactionId", blankError.field)
        assertEquals(ValidationReason.REQUIRED, blankError.reason)

        val malformed = CategoryId.parse("not-a-uuid")
        val malformedError = assertIs<AppError.Validation>(assertIs<AppResult.Failure>(malformed).error)
        assertEquals("categoryId", malformedError.field)
        assertEquals(ValidationReason.INVALID_FORMAT, malformedError.reason)

        assertFailsWith<IllegalArgumentException> {
            AccountId.fromTrusted("550E8400-E29B-41D4-A716-446655440000")
        }
    }

    @Test
    fun deterministicIdGeneratorProducesSequentialTypedIds() {
        val generator = SequentialFakeIdGenerator()

        assertEquals("00000000-0000-0000-0000-000000000001", generator.nextAccountId().value)
        assertEquals("00000000-0000-0000-0000-000000000002", generator.nextCategoryId().value)
        assertEquals("00000000-0000-0000-0000-000000000003", generator.nextTransactionId().value)
        assertEquals("00000000-0000-0000-0000-000000000004", generator.nextTransferPairId().value)
        assertEquals("00000000-0000-0000-0000-000000000005", generator.nextEvidenceItemId().value)
        assertEquals("00000000-0000-0000-0000-000000000006", generator.nextEvidencePayloadId().value)
        assertEquals("00000000-0000-0000-0000-000000000007", generator.nextBudgetId().value)
        assertEquals("00000000-0000-0000-0000-000000000008", generator.nextAutomationRuleId().value)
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
