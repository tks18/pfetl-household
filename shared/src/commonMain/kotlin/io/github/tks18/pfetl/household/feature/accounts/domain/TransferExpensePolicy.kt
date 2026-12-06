package io.github.tks18.pfetl.household.feature.accounts.domain

/** An account's explicitly declared purpose for transfer-expense reporting. */
enum class TransferExpensePurpose {
    SAVINGS,
    INVESTMENT,
    INSURANCE,
    LOAN,
    ;

    internal fun supports(
        classification: AccountClassification,
        behavior: AccountBehavior,
    ): Boolean =
        behavior == AccountBehavior.STANDARD &&
            classification == if (this == LOAN) AccountClassification.LIABILITY else AccountClassification.ASSET
}

/** Reporting opt-in for an explicitly eligible account purpose. */
data class TransferExpensePolicy(
    val purpose: TransferExpensePurpose,
    val enabled: Boolean,
)
