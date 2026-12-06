package io.github.tks18.pfetl.household.feature.transactions.domain

import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.RateDirection
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.ExactRoundingMode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount

enum class TransactionExchangeDerivation {
    EXPLICIT_AMOUNTS,
    FOREIGN_AMOUNT_AND_RATE,
}

/**
 * Immutable historical exchange provenance owned by a cross-currency categorized
 * [TransactionRecord] (`INCOME` or `EXPENSE`).
 *
 * Canonical ledger accounting on [TransactionRecord] stays in the owning account's currency
 * ([accountAmount]). When the user pays or receives funds in another currency ([foreignAmount]),
 * this owned fact retains both the signed foreign-currency amount and exact settled rate:
 * `1 [foreignAmount.currency] = [exactRate] [accountAmount.currency]` ([RateDirection.DIRECT]).
 *
 * Persisted directly alongside the transaction so historical reconstruction never depends on
 * mutable global exchange-rate tables.
 */
data class TransactionExchangeFact(
    val transactionId: TransactionId,
    val foreignCurrencyId: CurrencyId,
    val accountCurrencyId: CurrencyId,
    val foreignAmount: MoneyAmount,
    val accountAmount: MoneyAmount,
    val exactRate: ExactRate,
    val rateDirection: RateDirection = RateDirection.DIRECT,
    val derivation: TransactionExchangeDerivation,
    val roundingMode: ExactRoundingMode,
    val roundingDeltaMinor: Long = 0L,
) {
    init {
        require(foreignCurrencyId != accountCurrencyId) {
            "Cross-currency transaction exchange fact requires distinct foreign and account currency IDs."
        }
        require(foreignAmount.currency != accountAmount.currency) {
            "Cross-currency transaction exchange fact requires distinct foreign and account currencies."
        }
        require(foreignAmount.minorUnits != 0L && foreignAmount.minorUnits != Long.MIN_VALUE) {
            "Transaction exchange fact foreignAmount must be non-zero and negatable."
        }
        require(accountAmount.minorUnits != 0L && accountAmount.minorUnits != Long.MIN_VALUE) {
            "Transaction exchange fact accountAmount must be non-zero and negatable."
        }
        require(
            (foreignAmount.minorUnits > 0L && accountAmount.minorUnits > 0L) ||
                (foreignAmount.minorUnits < 0L && accountAmount.minorUnits < 0L),
        ) {
            "Transaction exchange fact foreignAmount and accountAmount must share the same sign."
        }
        require(rateDirection == RateDirection.DIRECT) {
            "Transaction exchange fact must use DIRECT rateDirection (1 foreign currency = rate account currency)."
        }
    }
}

/**
 * Atomic persisted projection of a categorized ledger [TransactionRecord] and its optional
 * owned [TransactionExchangeFact].
 */
data class PersistedCategorizedTransaction(
    val record: TransactionRecord,
    val exchangeFact: TransactionExchangeFact? = null,
) {
    init {
        if (exchangeFact != null) {
            require(record.kind == TransactionKind.INCOME || record.kind == TransactionKind.EXPENSE) {
                "Only INCOME or EXPENSE transactions can own a TransactionExchangeFact."
            }
            require(exchangeFact.transactionId == record.id) {
                "TransactionExchangeFact transactionId must match owning record."
            }
            require(exchangeFact.accountCurrencyId == record.currencyId) {
                "TransactionExchangeFact accountCurrencyId must match owning record currencyId."
            }
            require(exchangeFact.accountAmount.minorUnits == record.enteredMinorUnits) {
                "TransactionExchangeFact accountAmount must match owning record enteredMinorUnits."
            }
        }
    }
}
