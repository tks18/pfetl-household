package io.github.tks18.pfetl.household.foundation.result

/**
 * Explicit outcome container for operations that can fail in expected ways.
 *
 * Expected failures are modeled as data ([Failure]) rather than thrown exceptions so callers
 * must handle both success and error branches exhaustively at compile time.
 */
sealed interface AppResult<out T> {
    data class Success<out T>(
        val value: T,
    ) : AppResult<T>

    data class Failure(
        val error: AppError,
    ) : AppResult<Nothing>
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> =
    when (this) {
        is AppResult.Success -> AppResult.Success(transform(value))
        is AppResult.Failure -> this
    }

inline fun <T, R> AppResult<T>.flatMap(transform: (T) -> AppResult<R>): AppResult<R> =
    when (this) {
        is AppResult.Success -> transform(value)
        is AppResult.Failure -> this
    }

inline fun <T, R> AppResult<T>.fold(
    onSuccess: (T) -> R,
    onFailure: (AppError) -> R,
): R =
    when (this) {
        is AppResult.Success -> onSuccess(value)
        is AppResult.Failure -> onFailure(error)
    }

fun <T> AppResult<T>.getOrNull(): T? =
    when (this) {
        is AppResult.Success -> value
        is AppResult.Failure -> null
    }

enum class ValidationReason {
    REQUIRED,
    INVALID_FORMAT,
    OUT_OF_RANGE,
    INVALID_STATE,
}

/**
 * Closed error vocabulary for expected domain, application, persistence, and security failures.
 * Validation and failure messages must stay actionable without exposing private financial payloads.
 */
sealed interface AppError {
    val message: String

    data class Validation(
        val field: String,
        val reason: ValidationReason,
        override val message: String,
    ) : AppError

    data class NotFound(
        val entityKind: String,
        val identifier: String,
        override val message: String = "$entityKind could not be found.",
    ) : AppError

    data class Conflict(
        val reason: String,
        override val message: String,
    ) : AppError

    data class PolicyViolation(
        val rule: String,
        override val message: String,
    ) : AppError

    data class ReadOnlyViolation(
        override val message: String = "Mutation is not permitted in read-only desktop mode.",
    ) : AppError

    data class StorageFailure(
        val operation: String,
        override val message: String,
    ) : AppError

    data class SecurityFailure(
        val reason: String,
        override val message: String,
    ) : AppError

    data class PlatformFailure(
        val capability: String,
        override val message: String,
    ) : AppError

    data class Unexpected(
        override val message: String,
    ) : AppError
}
