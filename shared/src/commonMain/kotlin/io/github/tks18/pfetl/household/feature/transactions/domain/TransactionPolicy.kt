package io.github.tks18.pfetl.household.feature.transactions.domain

import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.foundation.money.ExactArithmetic
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.flatMap

/**
 * Pure domain output of [TransactionPolicy.validateAndDerive].
 * Captures the canonical signed delta applied to the owning account ledger.
 */
data class DerivedTransactionSemantics(
    val accountDeltaMinor: Long,
)

/**
 * Authoritative pure policy validating transaction kind, category, lifecycle, and sign rules
 * and deriving `accountDeltaMinor` using checked integer arithmetic.
 *
 * UI and application services must delegate sign derivation here rather than computing deltas
 * independently or flipping signs by account classification.
 */
interface TransactionPolicy {
    fun validateAndDerive(
        kind: TransactionKind,
        enteredAmountMinor: Long,
        account: Account,
        category: Category?,
    ): AppResult<DerivedTransactionSemantics>

    fun validateAndDerive(
        kind: TransactionKind,
        enteredAmount: MoneyAmount,
        account: Account,
        accountCurrency: Currency,
        category: Category?,
    ): AppResult<DerivedTransactionSemantics> {
        if (account.currencyId != accountCurrency.id) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "currencyId",
                    reason = ValidationReason.INVALID_STATE,
                    message =
                        "Provided currency '${accountCurrency.id.value}' does not match " +
                            "account currency '${account.currencyId.value}'.",
                ),
            )
        }
        if (enteredAmount.currency != accountCurrency.code) {
            return AppResult.Failure(
                AppError.Validation(
                    field = "enteredAmount",
                    reason = ValidationReason.INVALID_STATE,
                    message =
                        "Transaction currency '${enteredAmount.currency.value}' does not match " +
                            "account currency '${accountCurrency.code.value}'.",
                ),
            )
        }
        return validateAndDerive(
            kind = kind,
            enteredAmountMinor = enteredAmount.minorUnits,
            account = account,
            category = category,
        )
    }
}

/**
 * Default canonical implementation of [TransactionPolicy] enforcing the Phase 027 sign matrix
 * and category-kind rules without repository side effects.
 */
object CanonicalTransactionPolicy : TransactionPolicy {
    override fun validateAndDerive(
        kind: TransactionKind,
        enteredAmountMinor: Long,
        account: Account,
        category: Category?,
    ): AppResult<DerivedTransactionSemantics> =
        account
            .requireActiveForNewFinancialActivity(field = "accountId")
            .flatMap { validateCategory(kind = kind, category = category) }
            .flatMap { deriveSignedDelta(kind = kind, enteredAmountMinor = enteredAmountMinor) }

    private fun validateCategory(
        kind: TransactionKind,
        category: Category?,
    ): AppResult<Unit> =
        when (kind) {
            TransactionKind.INCOME ->
                if (category == null) {
                    AppResult.Failure(
                        AppError.Validation(
                            field = "categoryId",
                            reason = ValidationReason.REQUIRED,
                            message = "INCOME transactions require an active INCOME category.",
                        ),
                    )
                } else {
                    category
                        .requireActiveForNewActivity(expectedKind = CategoryKind.INCOME, field = "categoryId")
                        .flatMap { AppResult.Success(Unit) }
                }

            TransactionKind.EXPENSE ->
                if (category == null) {
                    AppResult.Failure(
                        AppError.Validation(
                            field = "categoryId",
                            reason = ValidationReason.REQUIRED,
                            message = "EXPENSE transactions require an active EXPENSE category.",
                        ),
                    )
                } else {
                    category
                        .requireActiveForNewActivity(expectedKind = CategoryKind.EXPENSE, field = "categoryId")
                        .flatMap { AppResult.Success(Unit) }
                }

            TransactionKind.TRANSFER_OUT,
            TransactionKind.TRANSFER_IN,
            TransactionKind.OPENING_BALANCE,
            ->
                if (category != null) {
                    AppResult.Failure(
                        AppError.Validation(
                            field = "categoryId",
                            reason = ValidationReason.INVALID_STATE,
                            message = "${kind.name} transactions must not specify a category.",
                        ),
                    )
                } else {
                    AppResult.Success(Unit)
                }
        }

    private fun deriveSignedDelta(
        kind: TransactionKind,
        enteredAmountMinor: Long,
    ): AppResult<DerivedTransactionSemantics> =
        when (kind) {
            TransactionKind.INCOME -> {
                if (enteredAmountMinor == 0L) {
                    AppResult.Failure(
                        AppError.Validation(
                            field = "enteredAmountMinor",
                            reason = ValidationReason.OUT_OF_RANGE,
                            message = "INCOME entered amount must be non-zero.",
                        ),
                    )
                } else {
                    AppResult.Success(DerivedTransactionSemantics(accountDeltaMinor = enteredAmountMinor))
                }
            }

            TransactionKind.EXPENSE -> {
                when (enteredAmountMinor) {
                    0L ->
                        AppResult.Failure(
                            AppError.Validation(
                                field = "enteredAmountMinor",
                                reason = ValidationReason.OUT_OF_RANGE,
                                message = "EXPENSE entered amount must be non-zero.",
                            ),
                        )

                    Long.MIN_VALUE ->
                        AppResult.Failure(
                            AppError.Validation(
                                field = "enteredAmountMinor",
                                reason = ValidationReason.OUT_OF_RANGE,
                                message = "EXPENSE entered amount Long.MIN_VALUE overflows negation.",
                            ),
                        )

                    else ->
                        AppResult.Success(
                            DerivedTransactionSemantics(
                                accountDeltaMinor = ExactArithmetic.negateExact(enteredAmountMinor),
                            ),
                        )
                }
            }

            TransactionKind.TRANSFER_OUT -> {
                if (enteredAmountMinor <= 0L) {
                    AppResult.Failure(
                        AppError.Validation(
                            field = "enteredAmountMinor",
                            reason = ValidationReason.OUT_OF_RANGE,
                            message = "TRANSFER_OUT entered amount must be strictly positive.",
                        ),
                    )
                } else {
                    AppResult.Success(
                        DerivedTransactionSemantics(
                            accountDeltaMinor = ExactArithmetic.negateExact(enteredAmountMinor),
                        ),
                    )
                }
            }

            TransactionKind.TRANSFER_IN -> {
                if (enteredAmountMinor <= 0L) {
                    AppResult.Failure(
                        AppError.Validation(
                            field = "enteredAmountMinor",
                            reason = ValidationReason.OUT_OF_RANGE,
                            message = "TRANSFER_IN entered amount must be strictly positive.",
                        ),
                    )
                } else {
                    AppResult.Success(DerivedTransactionSemantics(accountDeltaMinor = enteredAmountMinor))
                }
            }

            TransactionKind.OPENING_BALANCE ->
                AppResult.Success(DerivedTransactionSemantics(accountDeltaMinor = enteredAmountMinor))
        }
}
