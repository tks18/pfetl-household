package io.github.tks18.pfetl.household.feature.accounts.domain

/**
 * Financial position classification of a household [Account].
 *
 * Independent from organizational [AccountGroup] membership and bounded [AccountBehavior].
 * Classification controls read-time position/outstanding projections without ever altering
 * the stored signed ledger coordinate (`account_delta_minor`).
 */
enum class AccountClassification {
    ASSET,
    LIABILITY,
}
