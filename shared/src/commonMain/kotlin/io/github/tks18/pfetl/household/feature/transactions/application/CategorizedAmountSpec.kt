package io.github.tks18.pfetl.household.feature.transactions.application

import io.github.tks18.pfetl.household.feature.currency.domain.RateDirection
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.ExactRoundingMode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount

/**
 * Discriminated specification of a categorized transaction (`INCOME` or `EXPENSE`) amount and
 * optional cross-currency FX provenance.
 *
 * Canonical ledger accounting stays denominated in the owning account's currency. When the user
 * receives income or incurs an expense in another currency, either [ForeignCurrencyAmounts] or
 * [ForeignCurrencyByRate] preserves both the signed foreign amount and settled account-currency
 * amount alongside an immutable `TransactionExchangeFact`.
 */
sealed interface CategorizedAmountSpec {
    /** Same-currency transaction entered directly in the owning account's currency. */
    data class AccountCurrency(
        val amount: MoneyAmount,
    ) : CategorizedAmountSpec

    /**
     * Cross-currency transaction established by explicit signed [foreignAmount] and signed
     * [accountAmount] (settled in the owning account's currency). Both amounts must be non-zero
     * and share the same sign.
     */
    data class ForeignCurrencyAmounts(
        val foreignAmount: MoneyAmount,
        val accountAmount: MoneyAmount,
        val rateRoundingMode: ExactRoundingMode = DEFAULT_CATEGORIZED_ROUNDING_MODE,
    ) : CategorizedAmountSpec

    /**
     * Cross-currency transaction established by signed [foreignAmount] and an explicit directional
     * [rate] (`1 [rateBaseCurrency] = rate [rateQuoteCurrency]`), converting to [accountCurrency]
     * minor units using [roundingMode].
     */
    data class ForeignCurrencyByRate(
        val foreignAmount: MoneyAmount,
        val accountCurrency: CurrencyCode,
        val rate: ExactRate,
        val rateBaseCurrency: CurrencyCode = foreignAmount.currency,
        val rateQuoteCurrency: CurrencyCode = accountCurrency,
        val rateDirection: RateDirection = RateDirection.DIRECT,
        val roundingMode: ExactRoundingMode = DEFAULT_CATEGORIZED_ROUNDING_MODE,
    ) : CategorizedAmountSpec

    companion object {
        val DEFAULT_CATEGORIZED_ROUNDING_MODE: ExactRoundingMode = ExactRoundingMode.HALF_UP
    }
}
