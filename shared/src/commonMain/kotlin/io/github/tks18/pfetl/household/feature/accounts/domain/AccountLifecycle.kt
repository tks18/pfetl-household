package io.github.tks18.pfetl.household.feature.accounts.domain

/**
 * Historical lifecycle state of a household [Account].
 *
 * Independent from selector visibility (`visibleInSelectors`) and overview totals
 * inclusion (`includeInTotals`). Archiving preserves historical identity, direct reads,
 * and historical ledger records while blocking new financial activity.
 */
enum class AccountLifecycle {
    ACTIVE,
    ARCHIVED,
}
