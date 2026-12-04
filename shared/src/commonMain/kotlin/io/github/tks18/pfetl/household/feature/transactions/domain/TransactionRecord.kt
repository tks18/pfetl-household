package io.github.tks18.pfetl.household.feature.transactions.domain

import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate

/**
 * Canonical immutable ledger transaction record skeleton.
 *
 * `accountDeltaMinor` stores the signed change in the owner's economic position for `accountId`
 * without classification-based sign rewrites. For `OPENING_BALANCE`, `enteredMinorUnits` and
 * `accountDeltaMinor` both equal the canonical raw book position at `financialDate`.
 */
data class TransactionRecord(
    val id: TransactionId,
    val kind: TransactionKind,
    val financialDate: HouseholdDate,
    val occurredAt: EpochMillis? = null,
    val accountId: AccountId,
    val currencyId: CurrencyId,
    val enteredMinorUnits: Long,
    val accountDeltaMinor: Long,
    val createdAt: EpochMillis,
    val updatedAt: EpochMillis,
) {
    init {
        require(updatedAt >= createdAt) {
            "Transaction updatedAt (${updatedAt.value}) must not precede createdAt (${createdAt.value})."
        }
        if (kind == TransactionKind.OPENING_BALANCE) {
            require(enteredMinorUnits == accountDeltaMinor) {
                "OPENING_BALANCE enteredMinorUnits ($enteredMinorUnits) must equal accountDeltaMinor ($accountDeltaMinor)."
            }
        }
    }

    companion object {
        fun createOpeningBalance(
            id: TransactionId,
            financialDate: HouseholdDate,
            occurredAt: EpochMillis? = null,
            accountId: AccountId,
            currencyId: CurrencyId,
            rawBookBalance: MoneyAmount,
            createdAt: EpochMillis,
            updatedAt: EpochMillis = createdAt,
        ): AppResult<TransactionRecord> {
            if (updatedAt < createdAt) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "updatedAt",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Transaction updatedAt must not precede createdAt.",
                    ),
                )
            }
            return AppResult.Success(
                TransactionRecord(
                    id = id,
                    kind = TransactionKind.OPENING_BALANCE,
                    financialDate = financialDate,
                    occurredAt = occurredAt,
                    accountId = accountId,
                    currencyId = currencyId,
                    enteredMinorUnits = rawBookBalance.minorUnits,
                    accountDeltaMinor = rawBookBalance.minorUnits,
                    createdAt = createdAt,
                    updatedAt = updatedAt,
                ),
            )
        }
    }
}
