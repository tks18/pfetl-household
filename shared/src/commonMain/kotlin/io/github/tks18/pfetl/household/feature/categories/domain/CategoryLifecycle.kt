package io.github.tks18.pfetl.household.feature.categories.domain

/**
 * Historical lifecycle state for a [Category].
 * Archived categories remain readable by ID for historical transaction interpretation.
 */
enum class CategoryLifecycle {
    ACTIVE,
    ARCHIVED,
}
