package io.github.tks18.pfetl.household.feature.transactions.domain

import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.RateDirection
import io.github.tks18.pfetl.household.foundation.id.IdGenerator
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.ExactRoundingMode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class TransferPairTest {
    private val pairId = TransferPairId.fromTrusted("50000000-0000-0000-0000-000000000001")
    private val otherPairId = TransferPairId.fromTrusted("50000000-0000-0000-0000-000000000002")
    private val outId = TransactionId.fromTrusted("60000000-0000-0000-0000-000000000001")
    private val inId = TransactionId.fromTrusted("60000000-0000-0000-0000-000000000002")
    private val sourceAccountId = AccountId.fromTrusted("20000000-0000-0000-0000-000000000001")
    private val destinationAccountId = AccountId.fromTrusted("20000000-0000-0000-0000-000000000002")
    private val inrId = CurrencyId.fromTrusted("30000000-0000-0000-0000-000000000001")
    private val usdId = CurrencyId.fromTrusted("30000000-0000-0000-0000-000000000002")
    private val inr = CurrencyCode.fromTrusted("INR")
    private val usd = CurrencyCode.fromTrusted("USD")
    private val now = EpochMillis(1_000L)
    private val date = HouseholdDate(2026, 2, 14)

    @Test
    fun stable_pair_identity_uses_injected_canonical_id() {
        val generator = IdGenerator { pairId.value }
        val pair = TransferPair(generator.nextTransferPairId(), outId, inId, now, now)

        assertEquals(pairId, pair.id)
        assertEquals(outId, pair.outTransactionId)
        assertEquals(inId, pair.inTransactionId)
    }

    @Test
    fun pair_and_both_legs_require_three_distinct_identities() {
        assertFailsWith<IllegalArgumentException> { TransferPair(pairId, outId, outId, now, now) }
        assertFailsWith<IllegalArgumentException> {
            TransferPair(TransferPairId.fromTrusted(outId.value), outId, inId, now, now)
        }
        assertFailsWith<IllegalArgumentException> {
            TransferPair(TransferPairId.fromTrusted(inId.value), outId, inId, now, now)
        }
    }

    @Test
    fun update_timestamp_cannot_precede_creation() {
        assertFailsWith<IllegalArgumentException> { TransferPair(pairId, outId, inId, now, EpochMillis(999L)) }
    }

    @Test
    fun exchange_fact_invariants_and_leg_validation() {
        val rate = assertIs<AppResult.Success<ExactRate>>(ExactRate.parse("85.50")).value
        val fact =
            TransferExchangeFact(
                transferPairId = pairId,
                sourceCurrencyId = usdId,
                destinationCurrencyId = inrId,
                sourceAmount = MoneyAmount(10_000L, usd),
                destinationAmount = MoneyAmount(855_000L, inr),
                exactRate = rate,
                rateDirection = RateDirection.DIRECT,
                derivation = TransferExchangeDerivation.SOURCE_AMOUNT_AND_RATE,
                roundingMode = ExactRoundingMode.HALF_UP,
                roundingDeltaMinor = 0L,
            )

        assertFailsWith<IllegalArgumentException> {
            fact.copy(sourceCurrencyId = inrId, destinationCurrencyId = inrId)
        }
        assertFailsWith<IllegalArgumentException> {
            fact.copy(sourceAmount = MoneyAmount(10_000L, inr), destinationAmount = MoneyAmount(855_000L, inr))
        }
        assertFailsWith<IllegalArgumentException> {
            fact.copy(sourceAmount = MoneyAmount(0L, usd))
        }
        assertFailsWith<IllegalArgumentException> {
            fact.copy(destinationAmount = MoneyAmount(-1L, inr))
        }
        assertFailsWith<IllegalArgumentException> {
            fact.copy(rateDirection = RateDirection.INVERTED)
        }
        assertFailsWith<IllegalArgumentException> {
            TransferPair(pairId, outId, inId, now, now, fact.copy(transferPairId = otherPairId))
        }

        val outUsd =
            TransactionRecord(
                id = outId,
                kind = TransactionKind.TRANSFER_OUT,
                status = TransactionStatus.POSTED,
                financialDate = date,
                accountId = sourceAccountId,
                currencyId = usdId,
                enteredMinorUnits = 10_000L,
                accountDeltaMinor = -10_000L,
                createdAt = now,
                updatedAt = now,
                transferPairId = pairId,
            )
        val inInr =
            TransactionRecord(
                id = inId,
                kind = TransactionKind.TRANSFER_IN,
                status = TransactionStatus.POSTED,
                financialDate = date,
                accountId = destinationAccountId,
                currencyId = inrId,
                enteredMinorUnits = 855_000L,
                accountDeltaMinor = 855_000L,
                createdAt = now,
                updatedAt = now,
                transferPairId = pairId,
            )

        val crossPair = TransferPair(pairId, outId, inId, now, now, fact)
        assertIs<AppResult.Success<Unit>>(crossPair.validateLegs(outUsd, inInr))
        val mismatchedAmountIn = inInr.copy(enteredMinorUnits = 855_001L, accountDeltaMinor = 855_001L)
        assertIs<AppResult.Failure>(crossPair.validateLegs(outUsd, mismatchedAmountIn))
        assertIs<AppResult.Failure>(TransferPair(pairId, outId, inId, now, now, null).validateLegs(outUsd, inInr))

        val inUsdSameCurrency =
            inInr.copy(currencyId = usdId, enteredMinorUnits = 10_000L, accountDeltaMinor = 10_000L)
        assertIs<AppResult.Success<Unit>>(
            TransferPair(pairId, outId, inId, now, now, null).validateLegs(outUsd, inUsdSameCurrency),
        )
        assertIs<AppResult.Failure>(crossPair.validateLegs(outUsd, inUsdSameCurrency))

        val voidTime = EpochMillis(2_000L)
        val voidOut = assertIs<AppResult.Success<TransactionRecord>>(outUsd.markVoided(voidTime)).value
        val voidIn = assertIs<AppResult.Success<TransactionRecord>>(inInr.markVoided(voidTime)).value
        assertIs<AppResult.Failure>(crossPair.validateLegs(voidOut, inInr, allowVoided = true))
        assertIs<AppResult.Failure>(crossPair.validateLegs(voidOut, voidIn, allowVoided = false))
        assertIs<AppResult.Success<Unit>>(crossPair.validateLegs(voidOut, voidIn, allowVoided = true))
        val persistedVoided = PersistedTransfer(crossPair, voidOut, voidIn)
        assertEquals(TransactionStatus.VOIDED, persistedVoided.status)
        assertEquals(true, persistedVoided.isVoided)
        assertEquals(voidTime, persistedVoided.voidedAt)
    }
}
