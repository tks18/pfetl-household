package io.github.tks18.pfetl.household.feature.tags.domain

import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.map
import io.github.tks18.pfetl.household.foundation.time.EpochMillis

/**
 * Historical lifecycle state for a [Tag].
 * Archived tags remain readable by [TagId] for historical transaction interpretation.
 */
enum class TagLifecycle {
    ACTIVE,
    ARCHIVED,
}

/**
 * Orthogonal, user-defined label attachable many-to-many to ledger transactions.
 *
 * Tags deliberately carry no category classification kind, account ownership, monetary amount,
 * financial delta, or parent hierarchy. Many-to-many transaction linkage (`transaction_tag`)
 * references the canonical `transaction_record` primary key; write-side tagging operations
 * arrive with user transaction entry phases.
 */
data class Tag(
    val id: TagId,
    val name: String,
    val sortOrder: Int,
    val lifecycle: TagLifecycle,
    val visibleInSelectors: Boolean,
    val createdAt: EpochMillis,
    val updatedAt: EpochMillis,
) {
    init {
        require(isValidCanonicalDisplayName(name)) {
            "Tag name must be trimmed, free of control characters, and 1..$MAX_NAME_LENGTH chars."
        }
        require(sortOrder >= 0) {
            "Tag sortOrder ($sortOrder) must be >= 0."
        }
        require(updatedAt >= createdAt) {
            "Tag updatedAt (${updatedAt.value}) must not precede createdAt (${createdAt.value})."
        }
    }

    val normalizedName: String
        get() = normalizeComparisonKey(name)

    val isActive: Boolean
        get() = lifecycle == TagLifecycle.ACTIVE

    val isArchived: Boolean
        get() = lifecycle == TagLifecycle.ARCHIVED

    val isSelectableForNewActivity: Boolean
        get() = isActive && visibleInSelectors

    fun requireActiveForNewActivity(field: String = "tagId"): AppResult<Tag> {
        if (!isActive) {
            return AppResult.Failure(
                AppError.Validation(
                    field = field,
                    reason = ValidationReason.INVALID_STATE,
                    message = "Archived tag '${id.value}' cannot be attached to new transactions.",
                ),
            )
        }
        return AppResult.Success(this)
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
                        message = "Tag name must not contain control characters.",
                    ),
                )
            }
            val collapsed = raw.trim().replace(WHITESPACE_RUN_REGEX, " ")
            if (collapsed.isEmpty()) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "name",
                        reason = ValidationReason.REQUIRED,
                        message = "Tag name must not be blank.",
                    ),
                )
            }
            if (collapsed.length > MAX_NAME_LENGTH) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "name",
                        reason = ValidationReason.OUT_OF_RANGE,
                        message = "Tag name must not exceed $MAX_NAME_LENGTH characters.",
                    ),
                )
            }
            return AppResult.Success(collapsed)
        }

        fun normalizeComparisonKey(canonicalDisplayName: String): String =
            canonicalDisplayName.trim().replace(WHITESPACE_RUN_REGEX, " ").lowercase()

        fun create(
            id: TagId,
            name: String,
            sortOrder: Int = 0,
            lifecycle: TagLifecycle = TagLifecycle.ACTIVE,
            visibleInSelectors: Boolean = true,
            createdAt: EpochMillis,
            updatedAt: EpochMillis = createdAt,
        ): AppResult<Tag> {
            if (sortOrder < 0) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "sortOrder",
                        reason = ValidationReason.OUT_OF_RANGE,
                        message = "Tag sortOrder must be non-negative.",
                    ),
                )
            }
            if (updatedAt < createdAt) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "updatedAt",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Tag updatedAt must not precede createdAt.",
                    ),
                )
            }
            return normalizeDisplayName(name).map { canonicalName ->
                Tag(
                    id = id,
                    name = canonicalName,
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
