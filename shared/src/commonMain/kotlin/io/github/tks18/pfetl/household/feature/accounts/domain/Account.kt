package io.github.tks18.pfetl.household.feature.accounts.domain

import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.map
import io.github.tks18.pfetl.household.foundation.time.EpochMillis

/**
 * Base canonical identity, organizational grouping, and currency denomination for a household account.
 *
 * Financial classification, behavior, visibility/totals policy, opening balance, and card profiles
 * are deliberately excluded from this phase and arrive in subsequent phases.
 */
data class Account(
    val id: AccountId,
    val name: String,
    val groupId: AccountGroupId,
    val currencyId: CurrencyId,
    val sortOrder: Int,
    val createdAt: EpochMillis,
    val updatedAt: EpochMillis,
) {
    init {
        require(isValidCanonicalDisplayName(name)) {
            "Account name must be trimmed, free of control characters, and 1..$MAX_NAME_LENGTH chars."
        }
        require(updatedAt >= createdAt) {
            "Account updatedAt (${updatedAt.value}) must not precede createdAt (${createdAt.value})."
        }
    }

    val normalizedName: String
        get() = normalizeComparisonKey(name)

    companion object {
        const val MAX_NAME_LENGTH: Int = 60
        private val WHITESPACE_RUN_REGEX: Regex = Regex("\\s+")

        fun normalizeDisplayName(raw: String): AppResult<String> {
            if (raw.any { ch -> ch.isISOControl() && ch != '\t' }) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "name",
                        reason = ValidationReason.INVALID_FORMAT,
                        message = "Account name must not contain control characters.",
                    ),
                )
            }
            val collapsed = raw.trim().replace(WHITESPACE_RUN_REGEX, " ")
            if (collapsed.isEmpty()) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "name",
                        reason = ValidationReason.REQUIRED,
                        message = "Account name must not be blank.",
                    ),
                )
            }
            if (collapsed.length > MAX_NAME_LENGTH) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "name",
                        reason = ValidationReason.OUT_OF_RANGE,
                        message = "Account name must not exceed $MAX_NAME_LENGTH characters.",
                    ),
                )
            }
            return AppResult.Success(collapsed)
        }

        fun normalizeComparisonKey(canonicalDisplayName: String): String =
            canonicalDisplayName.trim().replace(WHITESPACE_RUN_REGEX, " ").lowercase()

        fun create(
            id: AccountId,
            name: String,
            groupId: AccountGroupId,
            currencyId: CurrencyId,
            sortOrder: Int = 0,
            createdAt: EpochMillis,
            updatedAt: EpochMillis = createdAt,
        ): AppResult<Account> {
            if (updatedAt < createdAt) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "updatedAt",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Account updatedAt must not precede createdAt.",
                    ),
                )
            }
            return normalizeDisplayName(name).map { canonicalName ->
                Account(
                    id = id,
                    name = canonicalName,
                    groupId = groupId,
                    currencyId = currencyId,
                    sortOrder = sortOrder,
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
