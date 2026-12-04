package io.github.tks18.pfetl.household.feature.accounts.domain

import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason

/**
 * Single canonical compatibility validator and value pair for ([AccountClassification], [AccountBehavior]).
 *
 * Frozen B1 compatibility matrix:
 * - `ASSET + STANDARD` -> allowed
 * - `LIABILITY + STANDARD` -> allowed
 * - `LIABILITY + CREDIT_CARD` -> allowed
 * - `ASSET + DEBIT_CARD` -> allowed
 * - `ASSET + CREDIT_CARD` -> rejected
 * - `LIABILITY + DEBIT_CARD` -> rejected
 */
data class AccountFinancialProfile(
    val classification: AccountClassification,
    val behavior: AccountBehavior,
) {
    init {
        require(isAllowed(classification, behavior)) {
            incompatibleMessage(classification, behavior)
        }
    }

    companion object {
        fun isAllowed(
            classification: AccountClassification,
            behavior: AccountBehavior,
        ): Boolean =
            when (classification) {
                AccountClassification.ASSET ->
                    behavior == AccountBehavior.STANDARD || behavior == AccountBehavior.DEBIT_CARD

                AccountClassification.LIABILITY ->
                    behavior == AccountBehavior.STANDARD || behavior == AccountBehavior.CREDIT_CARD
            }

        fun create(
            classification: AccountClassification,
            behavior: AccountBehavior,
        ): AppResult<AccountFinancialProfile> =
            if (isAllowed(classification, behavior)) {
                AppResult.Success(
                    AccountFinancialProfile(
                        classification = classification,
                        behavior = behavior,
                    ),
                )
            } else {
                AppResult.Failure(
                    AppError.Validation(
                        field = "behavior",
                        reason = ValidationReason.INVALID_STATE,
                        message = incompatibleMessage(classification, behavior),
                    ),
                )
            }

        fun parse(
            rawClassification: String,
            rawBehavior: String,
        ): AppResult<AccountFinancialProfile> {
            val parsedClassification =
                AccountClassification.entries.firstOrNull { entry -> entry.name == rawClassification }
                    ?: return AppResult.Failure(
                        AppError.Validation(
                            field = "classification",
                            reason = ValidationReason.INVALID_FORMAT,
                            message = "Unsupported AccountClassification '$rawClassification'.",
                        ),
                    )
            val parsedBehavior =
                AccountBehavior.entries.firstOrNull { entry -> entry.name == rawBehavior }
                    ?: return AppResult.Failure(
                        AppError.Validation(
                            field = "behavior",
                            reason = ValidationReason.INVALID_FORMAT,
                            message = "Unsupported AccountBehavior '$rawBehavior'.",
                        ),
                    )
            return create(
                classification = parsedClassification,
                behavior = parsedBehavior,
            )
        }

        private fun incompatibleMessage(
            classification: AccountClassification,
            behavior: AccountBehavior,
        ): String = "Account classification ${classification.name} is incompatible with behavior ${behavior.name}."
    }
}
