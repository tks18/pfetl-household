package io.github.tks18.pfetl.household.feature.transactions.domain

import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.RateDirection
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.ExactRoundingMode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class TransactionExchangeFactTest {
    private val txId = TransactionId.fromTrusted("40000000-0000-0000-0000-000000000001")
    private val accountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001")
    private val categoryId = CategoryId.fromTrusted("50000000-0000-0000-0000-000000000001")
    private val usdId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002")
    private val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
    private val usdCode = CurrencyCode.fromTrusted("USD")
    private val inrCode = CurrencyCode.fromTrusted("INR")
    private val sampleRate = ExactRate(85_500_000L, 6)
    private val now = EpochMillis(1_000L)

    @Test
    fun accepts_positive_and_negative_same_sign_facts() {
        val positive =
            TransactionExchangeFact(
                transactionId = txId,
                foreignCurrencyId = usdId,
                accountCurrencyId = inrId,
                foreignAmount = MoneyAmount(1_000L, usdCode),
                accountAmount = MoneyAmount(85_500L, inrCode),
                exactRate = sampleRate,
                derivation = TransactionExchangeDerivation.EXPLICIT_AMOUNTS,
                roundingMode = ExactRoundingMode.HALF_UP,
            )
        assertEquals(RateDirection.DIRECT, positive.rateDirection)

        val negative =
            TransactionExchangeFact(
                transactionId = txId,
                foreignCurrencyId = usdId,
                accountCurrencyId = inrId,
                foreignAmount = MoneyAmount(-1_000L, usdCode),
                accountAmount = MoneyAmount(-85_500L, inrCode),
                exactRate = sampleRate,
                derivation = TransactionExchangeDerivation.FOREIGN_AMOUNT_AND_RATE,
                roundingMode = ExactRoundingMode.HALF_UP,
            )
        assertEquals(-1_000L, negative.foreignAmount.minorUnits)
        assertEquals(-85_500L, negative.accountAmount.minorUnits)
    }

    @Test
    fun rejects_same_currency_opposite_sign_zero_min_long_and_inverse_direction() {
        assertFailsWith<IllegalArgumentException> {
            TransactionExchangeFact(
                transactionId = txId,
                foreignCurrencyId = inrId,
                accountCurrencyId = inrId,
                foreignAmount = MoneyAmount(1_000L, usdCode),
                accountAmount = MoneyAmount(85_500L, inrCode),
                exactRate = sampleRate,
                derivation = TransactionExchangeDerivation.EXPLICIT_AMOUNTS,
                roundingMode = ExactRoundingMode.HALF_UP,
            )
        }
        assertFailsWith<IllegalArgumentException> {
            TransactionExchangeFact(
                transactionId = txId,
                foreignCurrencyId = usdId,
                accountCurrencyId = inrId,
                foreignAmount = MoneyAmount(1_000L, inrCode),
                accountAmount = MoneyAmount(85_500L, inrCode),
                exactRate = sampleRate,
                derivation = TransactionExchangeDerivation.EXPLICIT_AMOUNTS,
                roundingMode = ExactRoundingMode.HALF_UP,
            )
        }
        assertFailsWith<IllegalArgumentException> {
            TransactionExchangeFact(
                transactionId = txId,
                foreignCurrencyId = usdId,
                accountCurrencyId = inrId,
                foreignAmount = MoneyAmount(1_000L, usdCode),
                accountAmount = MoneyAmount(-85_500L, inrCode),
                exactRate = sampleRate,
                derivation = TransactionExchangeDerivation.EXPLICIT_AMOUNTS,
                roundingMode = ExactRoundingMode.HALF_UP,
            )
        }
        assertFailsWith<IllegalArgumentException> {
            TransactionExchangeFact(
                transactionId = txId,
                foreignCurrencyId = usdId,
                accountCurrencyId = inrId,
                foreignAmount = MoneyAmount(0L, usdCode),
                accountAmount = MoneyAmount(85_500L, inrCode),
                exactRate = sampleRate,
                derivation = TransactionExchangeDerivation.EXPLICIT_AMOUNTS,
                roundingMode = ExactRoundingMode.HALF_UP,
            )
        }
        assertFailsWith<IllegalArgumentException> {
            TransactionExchangeFact(
                transactionId = txId,
                foreignCurrencyId = usdId,
                accountCurrencyId = inrId,
                foreignAmount = MoneyAmount(Long.MIN_VALUE, usdCode),
                accountAmount = MoneyAmount(-85_500L, inrCode),
                exactRate = sampleRate,
                derivation = TransactionExchangeDerivation.EXPLICIT_AMOUNTS,
                roundingMode = ExactRoundingMode.HALF_UP,
            )
        }
        assertFailsWith<IllegalArgumentException> {
            TransactionExchangeFact(
                transactionId = txId,
                foreignCurrencyId = usdId,
                accountCurrencyId = inrId,
                foreignAmount = MoneyAmount(1_000L, usdCode),
                accountAmount = MoneyAmount(85_500L, inrCode),
                exactRate = sampleRate,
                rateDirection = RateDirection.INVERTED,
                derivation = TransactionExchangeDerivation.EXPLICIT_AMOUNTS,
                roundingMode = ExactRoundingMode.HALF_UP,
            )
        }
    }

    @Test
    fun persisted_categorized_transaction_enforces_ownership_and_amount_consistency() {
        val expenseRecord =
            TransactionRecord(
                id = txId,
                kind = TransactionKind.EXPENSE,
                status = TransactionStatus.POSTED,
                financialDate = HouseholdDate(2025, 2, 1),
                accountId = accountId,
                currencyId = inrId,
                categoryId = categoryId,
                enteredMinorUnits = 85_500L,
                accountDeltaMinor = -85_500L,
                createdAt = now,
                updatedAt = now,
            )
        val fact =
            TransactionExchangeFact(
                transactionId = txId,
                foreignCurrencyId = usdId,
                accountCurrencyId = inrId,
                foreignAmount = MoneyAmount(1_000L, usdCode),
                accountAmount = MoneyAmount(85_500L, inrCode),
                exactRate = sampleRate,
                derivation = TransactionExchangeDerivation.EXPLICIT_AMOUNTS,
                roundingMode = ExactRoundingMode.HALF_UP,
            )

        assertNull(PersistedCategorizedTransaction(expenseRecord).exchangeFact)
        assertEquals(fact, PersistedCategorizedTransaction(expenseRecord, fact).exchangeFact)

        assertFailsWith<IllegalArgumentException> {
            PersistedCategorizedTransaction(
                record =
                    expenseRecord.copy(
                        kind = TransactionKind.OPENING_BALANCE,
                        categoryId = null,
                        accountDeltaMinor = 85_500L,
                    ),
                exchangeFact = fact,
            )
        }
        assertFailsWith<IllegalArgumentException> {
            PersistedCategorizedTransaction(
                record = expenseRecord.copy(id = TransactionId.fromTrusted("40000000-0000-0000-0000-000000000002")),
                exchangeFact = fact,
            )
        }
        assertFailsWith<IllegalArgumentException> {
            PersistedCategorizedTransaction(
                record = expenseRecord.copy(currencyId = usdId),
                exchangeFact = fact,
            )
        }
        assertFailsWith<IllegalArgumentException> {
            PersistedCategorizedTransaction(
                record = expenseRecord.copy(enteredMinorUnits = 85_501L, accountDeltaMinor = -85_501L),
                exchangeFact = fact,
            )
        }
    }
}
