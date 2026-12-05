package io.github.tks18.pfetl.household.feature.transactions.domain

/**
 * Non-destructive ledger lifecycle status for a [TransactionRecord].
 *
 * `POSTED` rows participate in account balances and analytics.
 * `VOIDED` rows remain durably retained for historical audit and are excluded from active balances.
 */
enum class TransactionStatus {
    POSTED,
    VOIDED,
    ;

    val isPosted: Boolean
        get() = this == POSTED

    val isVoided: Boolean
        get() = this == VOIDED

    val isFinanciallyActive: Boolean
        get() = this == POSTED
}
