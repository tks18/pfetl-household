package io.github.tks18.pfetl.household.foundation.money

import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import kotlin.jvm.JvmInline

/**
 * Validated uppercase 3-letter ISO-style currency code (for example `INR` or `USD`).
 * Never hard-codes a household default currency inside the type.
 */
@JvmInline
value class CurrencyCode private constructor(
    val value: String,
) : Comparable<CurrencyCode> {
    override fun compareTo(other: CurrencyCode): Int = value.compareTo(other.value)

    override fun toString(): String = value

    companion object {
        private const val CODE_LENGTH: Int = 3

        fun parse(raw: String): AppResult<CurrencyCode> {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "currencyCode",
                        reason = ValidationReason.REQUIRED,
                        message = "Currency code must not be blank.",
                    ),
                )
            }
            if (trimmed.length != CODE_LENGTH || !trimmed.all(::isAsciiLetter)) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "currencyCode",
                        reason = ValidationReason.INVALID_FORMAT,
                        message = "Currency code must consist of exactly $CODE_LENGTH ASCII letters.",
                    ),
                )
            }
            return AppResult.Success(CurrencyCode(trimmed.uppercase()))
        }

        fun fromTrusted(value: String): CurrencyCode {
            require(value.length == CODE_LENGTH && value.all { ch -> ch in 'A'..'Z' }) {
                "Currency code must already be $CODE_LENGTH uppercase ASCII letters."
            }
            return CurrencyCode(value)
        }

        private fun isAsciiLetter(ch: Char): Boolean = ch in 'a'..'z' || ch in 'A'..'Z'
    }
}
