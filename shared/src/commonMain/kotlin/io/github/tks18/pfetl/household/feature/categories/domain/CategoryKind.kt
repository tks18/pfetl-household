package io.github.tks18.pfetl.household.feature.categories.domain

/**
 * Canonical classification kind for a [Category].
 *
 * Immutable after creation so historical income and expense classifications cannot be reinterpreted
 * by category edits. Phase 024 enables [INCOME] creation; Phase 025 enables [EXPENSE] creation
 * on the same aggregate without schema changes.
 */
enum class CategoryKind {
    INCOME,
    EXPENSE,
}
