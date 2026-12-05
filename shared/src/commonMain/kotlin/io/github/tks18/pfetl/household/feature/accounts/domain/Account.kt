package io.github.tks18.pfetl.household.feature.accounts.domain

import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.flatMap
import io.github.tks18.pfetl.household.foundation.result.map
import io.github.tks18.pfetl.household.foundation.time.EpochMillis

/**
 * Canonical identity, organizational grouping, currency denomination, financial classification,
 * bounded behavior, and independent presentation/lifecycle policies for a household account.
 *
 * Opening balance and card-specific billing/linked profiles arrive in subsequent phases.
 */
data class Account(
    val id: AccountId,
    val name: String,
    val groupId: AccountGroupId,
    val currencyId: CurrencyId,
    val classification: AccountClassification,
    val behavior: AccountBehavior,
    val sortOrder: Int,
    val lifecycle: AccountLifecycle,
    val visibleInSelectors: Boolean,
    val includeInTotals: Boolean,
    val createdAt: EpochMillis,
    val updatedAt: EpochMillis,
) {
    init {
        require(isValidCanonicalDisplayName(name)) {
            "Account name must be trimmed, free of control characters, and 1..$MAX_NAME_LENGTH chars."
        }
        require(AccountFinancialProfile.isAllowed(classification, behavior)) {
            "Account classification ${classification.name} is incompatible with behavior ${behavior.name}."
        }
        require(updatedAt >= createdAt) {
            "Account updatedAt (${updatedAt.value}) must not precede createdAt (${createdAt.value})."
        }
    }

    val normalizedName: String
        get() = normalizeComparisonKey(name)

    val financialProfile: AccountFinancialProfile
        get() = AccountFinancialProfile(classification = classification, behavior = behavior)

    val isActive: Boolean
        get() = lifecycle == AccountLifecycle.ACTIVE

    val isArchived: Boolean
        get() = lifecycle == AccountLifecycle.ARCHIVED

    val isSelectableForNewActivity: Boolean
        get() = isActive && visibleInSelectors

    /**
     * Enforces the historical lifecycle contract for Phase 022+ financial mutations (opening balance,
     * income, expense, transfer). Visibility and include-in-totals flags never block mutation eligibility.
     */
    fun requireActiveForNewFinancialActivity(field: String = "accountId"): AppResult<Account> =
        if (isActive) {
            AppResult.Success(this)
        } else {
            AppResult.Failure(
                AppError.Validation(
                    field = field,
                    reason = ValidationReason.INVALID_STATE,
                    message = "Archived account '${id.value}' cannot be used for new financial activity.",
                ),
            )
        }

    /**
     * Enforces selector eligibility for new user-created transaction entries (e.g., income, expense).
     * Requires both [AccountLifecycle.ACTIVE] and [visibleInSelectors]; [includeInTotals] never blocks
     * transaction creation.
     */
    fun requireSelectableForNewUserEntry(field: String = "accountId"): AppResult<Account> =
        when {
            !isActive ->
                AppResult.Failure(
                    AppError.Validation(
                        field = field,
                        reason = ValidationReason.INVALID_STATE,
                        message = "Archived account '${id.value}' cannot be used for new financial activity.",
                    ),
                )

            !visibleInSelectors ->
                AppResult.Failure(
                    AppError.Validation(
                        field = field,
                        reason = ValidationReason.INVALID_STATE,
                        message =
                            "Hidden account '${id.value}' is not visible in selectors for new transactions.",
                    ),
                )

            else -> AppResult.Success(this)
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
            classification: AccountClassification,
            behavior: AccountBehavior,
            sortOrder: Int = 0,
            lifecycle: AccountLifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors: Boolean = true,
            includeInTotals: Boolean = true,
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
            return AccountFinancialProfile
                .create(classification = classification, behavior = behavior)
                .flatMap { profile ->
                    normalizeDisplayName(name).map { canonicalName ->
                        Account(
                            id = id,
                            name = canonicalName,
                            groupId = groupId,
                            currencyId = currencyId,
                            classification = profile.classification,
                            behavior = profile.behavior,
                            sortOrder = sortOrder,
                            lifecycle = lifecycle,
                            visibleInSelectors = visibleInSelectors,
                            includeInTotals = includeInTotals,
                            createdAt = createdAt,
                            updatedAt = updatedAt,
                        )
                    }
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
