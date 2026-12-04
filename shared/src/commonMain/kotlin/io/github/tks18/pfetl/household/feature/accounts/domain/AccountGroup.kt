package io.github.tks18.pfetl.household.feature.accounts.domain

import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.map
import io.github.tks18.pfetl.household.foundation.time.EpochMillis

enum class AccountGroupLifecycle {
    ACTIVE,
    ARCHIVED,
}

/**
 * Organizational grouping for household accounts.
 *
 * AccountGroup answers only where an account is organized and in what presentation order.
 * It deliberately carries no asset/liability classification, card behavior, currency, or balances.
 */
data class AccountGroup(
    val id: AccountGroupId,
    val name: String,
    val sortOrder: Int,
    val lifecycle: AccountGroupLifecycle,
    val createdAt: EpochMillis,
    val updatedAt: EpochMillis,
) {
    init {
        require(isValidCanonicalDisplayName(name)) {
            "AccountGroup name must be trimmed, free of control characters, and 1..$MAX_NAME_LENGTH chars."
        }
        require(updatedAt >= createdAt) {
            "AccountGroup updatedAt (${updatedAt.value}) must not precede createdAt (${createdAt.value})."
        }
    }

    val normalizedName: String
        get() = normalizeComparisonKey(name)

    val isActive: Boolean
        get() = lifecycle == AccountGroupLifecycle.ACTIVE

    companion object {
        const val MAX_NAME_LENGTH: Int = 60
        private val WHITESPACE_RUN_REGEX: Regex = Regex("\\s+")

        fun normalizeDisplayName(raw: String): AppResult<String> {
            if (raw.any { ch -> ch.isISOControl() && ch != '\t' }) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "name",
                        reason = ValidationReason.INVALID_FORMAT,
                        message = "Account group name must not contain control characters.",
                    ),
                )
            }
            val collapsed = raw.trim().replace(WHITESPACE_RUN_REGEX, " ")
            if (collapsed.isEmpty()) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "name",
                        reason = ValidationReason.REQUIRED,
                        message = "Account group name must not be blank.",
                    ),
                )
            }
            if (collapsed.length > MAX_NAME_LENGTH) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "name",
                        reason = ValidationReason.OUT_OF_RANGE,
                        message = "Account group name must not exceed $MAX_NAME_LENGTH characters.",
                    ),
                )
            }
            return AppResult.Success(collapsed)
        }

        fun normalizeComparisonKey(canonicalDisplayName: String): String =
            canonicalDisplayName.trim().replace(WHITESPACE_RUN_REGEX, " ").lowercase()

        fun create(
            id: AccountGroupId,
            name: String,
            sortOrder: Int = 0,
            lifecycle: AccountGroupLifecycle = AccountGroupLifecycle.ACTIVE,
            createdAt: EpochMillis,
            updatedAt: EpochMillis = createdAt,
        ): AppResult<AccountGroup> {
            if (updatedAt < createdAt) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "updatedAt",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Account group updatedAt must not precede createdAt.",
                    ),
                )
            }
            return normalizeDisplayName(name).map { canonicalName ->
                AccountGroup(
                    id = id,
                    name = canonicalName,
                    sortOrder = sortOrder,
                    lifecycle = lifecycle,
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
