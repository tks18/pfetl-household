package io.github.tks18.pfetl.household.feature.transactions.domain

/**
 * Canonical financial ledger record vocabulary.
 *
 * Rebates, card purchases/payments, installments, and automated postings are semantics/provenance
 * around these five canonical kinds rather than separate enum values.
 */
enum class TransactionKind {
    INCOME,
    EXPENSE,
    TRANSFER_OUT,
    TRANSFER_IN,
    OPENING_BALANCE,
    ;

    val isIncome: Boolean
        get() = this == INCOME

    val isExpense: Boolean
        get() = this == EXPENSE

    val isTransfer: Boolean
        get() = this == TRANSFER_OUT || this == TRANSFER_IN

    val isOpeningBalance: Boolean
        get() = this == OPENING_BALANCE

    val requiresCategory: Boolean
        get() = this == INCOME || this == EXPENSE

    val countsAsAnalyticsIncomeOrExpense: Boolean
        get() = this == INCOME || this == EXPENSE
}
