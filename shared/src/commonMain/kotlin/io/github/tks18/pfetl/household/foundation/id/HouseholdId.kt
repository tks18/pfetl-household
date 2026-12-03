package io.github.tks18.pfetl.household.foundation.id

import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.result.flatMap

/**
 * Reusable contract for strongly typed, UUID-backed business identifiers.
 * Future domain packages define their own `@JvmInline value class` types implementing
 * [HouseholdId]; SQLite integer row IDs must never be exposed as domain identities.
 */
interface HouseholdId {
    val value: String
}

object UuidFormat {
    private const val CANONICAL_LENGTH: Int = 36

    fun parseCanonical(
        field: String,
        raw: String,
    ): AppResult<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return AppResult.Failure(
                AppError.Validation(
                    field = field,
                    reason = ValidationReason.REQUIRED,
                    message = "$field must not be blank.",
                ),
            )
        }
        if (!isValidUuidText(trimmed)) {
            return AppResult.Failure(
                AppError.Validation(
                    field = field,
                    reason = ValidationReason.INVALID_FORMAT,
                    message = "$field must be a valid canonical UUID.",
                ),
            )
        }
        return AppResult.Success(trimmed.lowercase())
    }

    fun isCanonicalLowercase(value: String): Boolean = isValidUuidText(value) && value == value.lowercase()

    private fun isValidUuidText(candidate: String): Boolean {
        if (candidate.length != CANONICAL_LENGTH) {
            return false
        }
        for (index in candidate.indices) {
            val ch = candidate[index]
            val expectsHyphen = index == 8 || index == 13 || index == 18 || index == 23
            if (expectsHyphen) {
                if (ch != '-') return false
            } else if (!isHexDigit(ch)) {
                return false
            }
        }
        return true
    }

    private fun isHexDigit(ch: Char): Boolean = ch in '0'..'9' || ch in 'a'..'f' || ch in 'A'..'F'
}

inline fun <T : HouseholdId> parseHouseholdId(
    field: String,
    raw: String,
    wrap: (String) -> T,
): AppResult<T> = UuidFormat.parseCanonical(field, raw).flatMap { normalized -> AppResult.Success(wrap(normalized)) }

inline fun <T : HouseholdId> trustedHouseholdId(
    field: String,
    value: String,
    wrap: (String) -> T,
): T {
    require(UuidFormat.isCanonicalLowercase(value)) {
        "$field must already be a normalized lowercase canonical UUID."
    }
    return wrap(value)
}
