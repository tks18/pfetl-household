package io.github.tks18.pfetl.household.feature.accounts.domain

/**
 * Bounded financial mechanics of a household [Account].
 *
 * Independent from organizational [AccountGroup] membership and [AccountClassification].
 * Card-specific billing/linked-account profiles live in dedicated profile models introduced later.
 */
enum class AccountBehavior {
    STANDARD,
    CREDIT_CARD,
    DEBIT_CARD,
}
