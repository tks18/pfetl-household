package io.github.tks18.pfetl.household.feature.categories.domain

import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.flatMap
import io.github.tks18.pfetl.household.foundation.result.map
import io.github.tks18.pfetl.household.foundation.time.EpochMillis

/**
 * Canonical classification category supporting a bounded two-level B1 hierarchy (root + child).
 *
 * [CategoryId] is historical financial identity: renaming, re-parenting, hiding from selectors,
 * or archiving never rewrites existing transaction history or alters [id] or [kind].
 */
data class Category(
    val id: CategoryId,
    val kind: CategoryKind,
    val name: String,
    val parentId: CategoryId?,
    val sortOrder: Int,
    val lifecycle: CategoryLifecycle,
    val visibleInSelectors: Boolean,
    val createdAt: EpochMillis,
    val updatedAt: EpochMillis,
) {
    init {
        require(isValidCanonicalDisplayName(name)) {
            "Category name must be trimmed, free of control characters, and 1..$MAX_NAME_LENGTH chars."
        }
        require(sortOrder >= 0) {
            "Category sortOrder ($sortOrder) must be >= 0."
        }
        require(parentId != id) {
            "Category '${id.value}' cannot be its own parent."
        }
        require(updatedAt >= createdAt) {
            "Category updatedAt (${updatedAt.value}) must not precede createdAt (${createdAt.value})."
        }
    }

    val normalizedName: String
        get() = normalizeComparisonKey(name)

    val isRoot: Boolean
        get() = parentId == null

    val isChild: Boolean
        get() = parentId != null

    val isActive: Boolean
        get() = lifecycle == CategoryLifecycle.ACTIVE

    val isArchived: Boolean
        get() = lifecycle == CategoryLifecycle.ARCHIVED

    val isSelectableForNewActivity: Boolean
        get() = isActive && visibleInSelectors

    fun requireActiveForNewActivity(
        expectedKind: CategoryKind,
        field: String = "categoryId",
    ): AppResult<Category> {
        if (kind != expectedKind) {
            return AppResult.Failure(
                AppError.Validation(
                    field = field,
                    reason = ValidationReason.INVALID_STATE,
                    message =
                        "Category '${id.value}' has kind ${kind.name}; expected ${expectedKind.name}.",
                ),
            )
        }
        if (!isActive) {
            return AppResult.Failure(
                AppError.Validation(
                    field = field,
                    reason = ValidationReason.INVALID_STATE,
                    message = "Archived category '${id.value}' cannot be used for new transactions.",
                ),
            )
        }
        return AppResult.Success(this)
    }

    /**
     * Enforces kind, lifecycle, and selector visibility for new user-created transaction entries.
     */
    fun requireSelectableForNewUserEntry(
        expectedKind: CategoryKind,
        field: String = "categoryId",
    ): AppResult<Category> =
        requireActiveForNewActivity(expectedKind = expectedKind, field = field).flatMap { activeCategory ->
            if (activeCategory.visibleInSelectors) {
                AppResult.Success(activeCategory)
            } else {
                AppResult.Failure(
                    AppError.Validation(
                        field = field,
                        reason = ValidationReason.INVALID_STATE,
                        message =
                            "Hidden category '${id.value}' is not visible in selectors for new transactions.",
                    ),
                )
            }
        }

    companion object {
        const val MAX_NAME_LENGTH: Int = 60
        private val WHITESPACE_RUN_REGEX: Regex = Regex("\\s+")

        fun normalizeDisplayName(raw: String): AppResult<String> {
            if (raw.any { ch -> ch.isISOControl() && ch != '\t' }) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "name",
                        reason = ValidationReason.INVALID_FORMAT,
                        message = "Category name must not contain control characters.",
                    ),
                )
            }
            val collapsed = raw.trim().replace(WHITESPACE_RUN_REGEX, " ")
            if (collapsed.isEmpty()) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "name",
                        reason = ValidationReason.REQUIRED,
                        message = "Category name must not be blank.",
                    ),
                )
            }
            if (collapsed.length > MAX_NAME_LENGTH) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "name",
                        reason = ValidationReason.OUT_OF_RANGE,
                        message = "Category name must not exceed $MAX_NAME_LENGTH characters.",
                    ),
                )
            }
            return AppResult.Success(collapsed)
        }

        fun normalizeComparisonKey(canonicalDisplayName: String): String =
            canonicalDisplayName.trim().replace(WHITESPACE_RUN_REGEX, " ").lowercase()

        fun create(
            id: CategoryId,
            kind: CategoryKind,
            name: String,
            parentId: CategoryId? = null,
            sortOrder: Int = 0,
            lifecycle: CategoryLifecycle = CategoryLifecycle.ACTIVE,
            visibleInSelectors: Boolean = true,
            createdAt: EpochMillis,
            updatedAt: EpochMillis = createdAt,
        ): AppResult<Category> {
            if (sortOrder < 0) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "sortOrder",
                        reason = ValidationReason.OUT_OF_RANGE,
                        message = "Category sortOrder must be non-negative.",
                    ),
                )
            }
            if (parentId == id) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "parentId",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Category cannot reference itself as parent.",
                    ),
                )
            }
            if (updatedAt < createdAt) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "updatedAt",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Category updatedAt must not precede createdAt.",
                    ),
                )
            }
            return normalizeDisplayName(name).map { canonicalName ->
                Category(
                    id = id,
                    kind = kind,
                    name = canonicalName,
                    parentId = parentId,
                    sortOrder = sortOrder,
                    lifecycle = lifecycle,
                    visibleInSelectors = visibleInSelectors,
                    createdAt = createdAt,
                    updatedAt = updatedAt,
                )
            }
        }

        private fun isValidCanonicalDisplayName(candidate: String): Boolean {
            if (candidate.isEmpty() || candidate.length > MAX_NAME_LENGTH) {
                return false
            }
            if (candidate != candidate.trim()) {
                return false
            }
            if (candidate.any { ch -> ch.isISOControl() }) {
                return false
            }
            return candidate == candidate.replace(WHITESPACE_RUN_REGEX, " ")
        }
    }
}
