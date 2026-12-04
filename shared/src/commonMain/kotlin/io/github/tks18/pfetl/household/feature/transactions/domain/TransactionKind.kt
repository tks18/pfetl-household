package io.github.tks18.pfetl.household.feature.transactions.domain

/**
 * Canonical financial ledger record kind.
 *
 * Phase 022 freezes `OPENING_BALANCE` as a first-class ledger event that establishes starting
 * book position without ever counting as income, expense, or transfer.
 */
enum class TransactionKind {
    OPENING_BALANCE,
    ;

    val isIncome: Boolean
        get() = false

    val isExpense: Boolean
        get() = false

    val isTransfer: Boolean
        get() = false

    val isOpeningBalance: Boolean
        get() = this == OPENING_BALANCE

    val countsAsAnalyticsIncomeOrExpense: Boolean
        get() = false
}
