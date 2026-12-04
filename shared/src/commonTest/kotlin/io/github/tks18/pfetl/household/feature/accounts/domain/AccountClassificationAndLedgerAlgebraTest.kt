package io.github.tks18.pfetl.household.feature.accounts.domain

import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AccountClassificationAndLedgerAlgebraTest {
    @Test
    fun compatibility_matrix_allows_four_canonical_combinations_and_rejects_two() {
        assertTrue(AccountFinancialProfile.isAllowed(AccountClassification.ASSET, AccountBehavior.STANDARD))
        assertTrue(AccountFinancialProfile.isAllowed(AccountClassification.LIABILITY, AccountBehavior.STANDARD))
        assertTrue(AccountFinancialProfile.isAllowed(AccountClassification.LIABILITY, AccountBehavior.CREDIT_CARD))
        assertTrue(AccountFinancialProfile.isAllowed(AccountClassification.ASSET, AccountBehavior.DEBIT_CARD))

        assertFalse(AccountFinancialProfile.isAllowed(AccountClassification.ASSET, AccountBehavior.CREDIT_CARD))
        assertFalse(AccountFinancialProfile.isAllowed(AccountClassification.LIABILITY, AccountBehavior.DEBIT_CARD))

        val allowedPairs =
            listOf(
                AccountClassification.ASSET to AccountBehavior.STANDARD,
                AccountClassification.LIABILITY to AccountBehavior.STANDARD,
                AccountClassification.LIABILITY to AccountBehavior.CREDIT_CARD,
                AccountClassification.ASSET to AccountBehavior.DEBIT_CARD,
            )
        for ((classification, behavior) in allowedPairs) {
            val profile =
                assertIs<AppResult.Success<AccountFinancialProfile>>(
                    AccountFinancialProfile.create(classification, behavior),
                ).value
            assertEquals(classification, profile.classification)
            assertEquals(behavior, profile.behavior)
        }

        val assetCreditError =
            assertIs<AppError.Validation>(
                assertIs<AppResult.Failure>(
                    AccountFinancialProfile.create(AccountClassification.ASSET, AccountBehavior.CREDIT_CARD),
                ).error,
            )
        assertEquals("behavior", assetCreditError.field)
        assertEquals(ValidationReason.INVALID_STATE, assetCreditError.reason)

        val liabilityDebitError =
            assertIs<AppError.Validation>(
                assertIs<AppResult.Failure>(
                    AccountFinancialProfile.create(AccountClassification.LIABILITY, AccountBehavior.DEBIT_CARD),
                ).error,
            )
        assertEquals("behavior", liabilityDebitError.field)
        assertEquals(ValidationReason.INVALID_STATE, liabilityDebitError.reason)

        assertFailsWith<IllegalArgumentException> {
            AccountFinancialProfile(AccountClassification.ASSET, AccountBehavior.CREDIT_CARD)
        }
        assertFailsWith<IllegalArgumentException> {
            AccountFinancialProfile(AccountClassification.LIABILITY, AccountBehavior.DEBIT_CARD)
        }

        assertIs<AppError.Validation>(
            assertIs<AppResult.Failure>(AccountFinancialProfile.parse("UNKNOWN", "STANDARD")).error,
        )
        assertIs<AppError.Validation>(
            assertIs<AppResult.Failure>(AccountFinancialProfile.parse("ASSET", "LOAN")).error,
        )
        assertIs<AppError.Validation>(
            assertIs<AppResult.Failure>(AccountFinancialProfile.parse("ASSET", "CREDIT_CARD")).error,
        )
    }

    @Test
    fun asset_income_delta_improves_position() {
        val deltas = listOf(100_00L)
        val projection =
            assertIs<AccountLedgerProjection.Asset>(
                AccountLedgerSemantics.projectFromDeltas(AccountClassification.ASSET, deltas),
            )
        assertEquals(100_00L, projection.rawBalanceMinor)
        assertEquals(100_00L, projection.positionAmountMinor)
        assertEquals(100_00L, projection.netWorthContributionMinor)
    }

    @Test
    fun asset_expense_delta_reduces_position() {
        val deltas = listOf(500_00L, -100_00L)
        val projection =
            assertIs<AccountLedgerProjection.Asset>(
                AccountLedgerSemantics.projectFromDeltas(AccountClassification.ASSET, deltas),
            )
        assertEquals(400_00L, projection.rawBalanceMinor)
        assertEquals(400_00L, projection.positionAmountMinor)
        assertEquals(400_00L, projection.netWorthContributionMinor)
    }

    @Test
    fun liability_purchase_delta_is_negative() {
        val purchaseDeltaMinor = -100_00L
        val feeDeltaMinor = -10_00L
        val projection =
            assertIs<AccountLedgerProjection.Liability>(
                AccountLedgerSemantics.projectFromDeltas(
                    AccountClassification.LIABILITY,
                    listOf(purchaseDeltaMinor, feeDeltaMinor),
                ),
            )
        assertEquals(-110_00L, projection.rawBalanceMinor)
        assertEquals(110_00L, projection.signedOutstandingMinor)
        assertFalse(projection.isCreditBalance)
        assertEquals(-110_00L, projection.netWorthContributionMinor)
    }

    @Test
    fun liability_payment_delta_is_positive() {
        val deltas = listOf(-100_00L, 40_00L, 15_00L)
        val projection =
            assertIs<AccountLedgerProjection.Liability>(
                AccountLedgerSemantics.projectFromDeltas(AccountClassification.LIABILITY, deltas),
            )
        assertEquals(-45_00L, projection.rawBalanceMinor)
        assertEquals(45_00L, projection.signedOutstandingMinor)
        assertEquals(-45_00L, projection.netWorthContributionMinor)
    }

    @Test
    fun liability_raw_minus_5000_projects_outstanding_plus_5000() {
        val projection =
            assertIs<AccountLedgerProjection.Liability>(
                AccountLedgerSemantics.project(AccountClassification.LIABILITY, rawBalanceMinor = -5000L),
            )
        assertEquals(-5000L, projection.rawBalanceMinor)
        assertEquals(5000L, projection.signedOutstandingMinor)
        assertFalse(projection.isCreditBalance)
        assertEquals(-5000L, projection.netWorthContributionMinor)
    }

    @Test
    fun liability_raw_plus_300_projects_signed_outstanding_minus_300() {
        val projection =
            assertIs<AccountLedgerProjection.Liability>(
                AccountLedgerSemantics.project(AccountClassification.LIABILITY, rawBalanceMinor = 300L),
            )
        assertEquals(300L, projection.rawBalanceMinor)
        assertEquals(-300L, projection.signedOutstandingMinor)
        assertTrue(projection.isCreditBalance)
        assertEquals(300L, projection.netWorthContributionMinor)
    }

    @Test
    fun net_worth_contribution_always_equals_raw_balance() {
        val samples = listOf(-10_000L, -5_000L, -1L, 0L, 1L, 300L, 250_000L)
        for (raw in samples) {
            val assetProjection = AccountLedgerSemantics.project(AccountClassification.ASSET, raw)
            val liabilityProjection = AccountLedgerSemantics.project(AccountClassification.LIABILITY, raw)
            assertEquals(raw, assetProjection.netWorthContributionMinor)
            assertEquals(raw, liabilityProjection.netWorthContributionMinor)
        }
    }

    @Test
    fun classification_projection_does_not_mutate_raw_balance() {
        val rawDeltas = listOf(-6000L, 1000L)
        val summed = AccountLedgerSemantics.sumDeltasMinor(rawDeltas)
        assertEquals(-5000L, summed)

        val asAsset = AccountLedgerSemantics.project(AccountClassification.ASSET, summed)
        val asLiability = AccountLedgerSemantics.project(AccountClassification.LIABILITY, summed)

        assertEquals(summed, asAsset.rawBalanceMinor)
        assertEquals(summed, asLiability.rawBalanceMinor)
        assertEquals(-5000L, asAsset.netWorthContributionMinor)
        assertEquals(-5000L, asLiability.netWorthContributionMinor)
    }

    @Test
    fun ledger_math_fails_visibly_on_long_overflow() {
        assertFailsWith<ArithmeticException> {
            AccountLedgerSemantics.sumDeltasMinor(listOf(Long.MAX_VALUE, 1L))
        }
        assertFailsWith<ArithmeticException> {
            AccountLedgerSemantics.project(AccountClassification.LIABILITY, Long.MIN_VALUE)
        }
    }
}
