package io.github.tks18.pfetl.household.feature.transactions.domain

import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.foundation.money.ExactArithmetic
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate

/**
 * Canonical immutable ledger transaction record.
 *
 * [enteredMinorUnits] captures the user/business entered amount in the transaction's financial meaning.
 * [accountDeltaMinor] stores the signed change applied to the owning [accountId] raw ledger balance
 * without classification-based sign rewrites.
 *
 * [categoryId] is physically nullable so historical migration can preserve unresolved source references
 * without fabricating fake categories, while [TransactionPolicy] strictly enforces required active
 * categories on user-created `INCOME` and `EXPENSE` records.
 */
data class TransactionRecord(
    val id: TransactionId,
    val kind: TransactionKind,
    val status: TransactionStatus,
    val financialDate: HouseholdDate,
    val occurredAt: EpochMillis? = null,
    val accountId: AccountId,
    val currencyId: CurrencyId,
    val categoryId: CategoryId? = null,
    val enteredMinorUnits: Long,
    val accountDeltaMinor: Long,
    val createdAt: EpochMillis,
    val updatedAt: EpochMillis,
    val voidedAt: EpochMillis? = null,
    val transferPairId: TransferPairId? = null,
) {
    val isFinanciallyActive: Boolean
        get() = status.isFinanciallyActive

    init {
        require(transferPairId == null || kind.isTransfer) { "Only transfer legs can reference a transfer pair." }
        require(updatedAt >= createdAt) {
            "Transaction updatedAt (${updatedAt.value}) must not precede createdAt (${createdAt.value})."
        }
        when (status) {
            TransactionStatus.POSTED ->
                require(voidedAt == null) {
                    "POSTED transaction must not carry a voidedAt timestamp."
                }

            TransactionStatus.VOIDED -> {
                val voidTimestamp =
                    requireNotNull(voidedAt) {
                        "VOIDED transaction must carry a voidedAt timestamp."
                    }
                require(voidTimestamp >= createdAt) {
                    "Transaction voidedAt (${voidTimestamp.value}) must not precede createdAt (${createdAt.value})."
                }
                require(updatedAt >= voidTimestamp) {
                    "Transaction updatedAt (${updatedAt.value}) must not precede voidedAt (${voidTimestamp.value})."
                }
            }
        }
        when (kind) {
            TransactionKind.INCOME -> {
                require(enteredMinorUnits != 0L) {
                    "INCOME enteredMinorUnits must be non-zero."
                }
                require(accountDeltaMinor == enteredMinorUnits) {
                    "INCOME accountDeltaMinor ($accountDeltaMinor) must equal enteredMinorUnits ($enteredMinorUnits)."
                }
            }

            TransactionKind.EXPENSE -> {
                require(enteredMinorUnits != 0L) {
                    "EXPENSE enteredMinorUnits must be non-zero."
                }
                require(enteredMinorUnits != Long.MIN_VALUE) {
                    "EXPENSE enteredMinorUnits cannot be Long.MIN_VALUE because negation overflows."
                }
                val expectedDelta = ExactArithmetic.negateExact(enteredMinorUnits)
                require(accountDeltaMinor == expectedDelta) {
                    "EXPENSE accountDeltaMinor ($accountDeltaMinor) must equal -enteredMinorUnits ($expectedDelta)."
                }
            }

            TransactionKind.TRANSFER_OUT -> {
                require(enteredMinorUnits > 0L) {
                    "TRANSFER_OUT enteredMinorUnits ($enteredMinorUnits) must be strictly positive."
                }
                val expectedDelta = ExactArithmetic.negateExact(enteredMinorUnits)
                require(accountDeltaMinor == expectedDelta) {
                    "TRANSFER_OUT accountDeltaMinor ($accountDeltaMinor) must equal -enteredMinorUnits ($expectedDelta)."
                }
                require(categoryId == null) {
                    "TRANSFER_OUT must not carry a categoryId."
                }
            }

            TransactionKind.TRANSFER_IN -> {
                require(enteredMinorUnits > 0L) {
                    "TRANSFER_IN enteredMinorUnits ($enteredMinorUnits) must be strictly positive."
                }
                require(accountDeltaMinor == enteredMinorUnits) {
                    "TRANSFER_IN accountDeltaMinor ($accountDeltaMinor) must equal enteredMinorUnits ($enteredMinorUnits)."
                }
                require(categoryId == null) {
                    "TRANSFER_IN must not carry a categoryId."
                }
            }

            TransactionKind.OPENING_BALANCE -> {
                require(enteredMinorUnits == accountDeltaMinor) {
                    "OPENING_BALANCE enteredMinorUnits ($enteredMinorUnits) " +
                        "must equal accountDeltaMinor ($accountDeltaMinor)."
                }
                require(categoryId == null) {
                    "OPENING_BALANCE must not carry a categoryId."
                }
            }
        }
    }

    /**
     * Non-destructively transitions this record to [TransactionStatus.VOIDED] while preserving
     * [id], [kind], [accountId], [categoryId], [enteredMinorUnits], [accountDeltaMinor], [financialDate],
     * and [createdAt].
     */
    fun markVoided(voidedAt: EpochMillis): AppResult<TransactionRecord> {
        if (status == TransactionStatus.VOIDED) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "status",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Transaction '${id.value}' is already VOIDED.",
                ),
            )
        }
        if (voidedAt < createdAt) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "voidedAt",
                    reason = ValidationReason.INVALID_STATE,
                    message = "Transaction voidedAt must not precede createdAt.",
                ),
            )
        }
        return AppResult.Success(
            copy(
                status = TransactionStatus.VOIDED,
                voidedAt = voidedAt,
                updatedAt = if (voidedAt > updatedAt) voidedAt else updatedAt,
            ),
        )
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
                    status = TransactionStatus.POSTED,
                    financialDate = financialDate,
                    occurredAt = occurredAt,
                    accountId = accountId,
                    currencyId = currencyId,
                    categoryId = null,
                    enteredMinorUnits = rawBookBalance.minorUnits,
                    accountDeltaMinor = rawBookBalance.minorUnits,
                    createdAt = createdAt,
                    updatedAt = updatedAt,
                    voidedAt = null,
                ),
            )
        }
    }
}
