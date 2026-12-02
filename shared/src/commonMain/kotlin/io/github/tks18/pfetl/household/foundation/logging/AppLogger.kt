package io.github.tks18.pfetl.household.foundation.logging

import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import kotlin.jvm.JvmInline

enum class LogLevel {
    DEBUG,
    INFO,
    WARN,
    ERROR,
}

@JvmInline
value class LogTag private constructor(
    val value: String,
) {
    companion object {
        private const val MAX_LENGTH: Int = 40

        fun parse(raw: String): AppResult<LogTag> {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "logTag",
                        reason = ValidationReason.REQUIRED,
                        message = "logTag must not be blank.",
                    ),
                )
            }
            if (trimmed.length > MAX_LENGTH || trimmed.any { it.isWhitespace() }) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "logTag",
                        reason = ValidationReason.INVALID_FORMAT,
                        message = "logTag must be at most $MAX_LENGTH characters without whitespace.",
                    ),
                )
            }
            return AppResult.Success(LogTag(trimmed))
        }

        fun fromTrusted(value: String): LogTag {
            require(value.isNotBlank() && value.length <= MAX_LENGTH && value.none { it.isWhitespace() }) {
                "logTag must be a valid non-blank tag up to $MAX_LENGTH characters."
            }
            return LogTag(value)
        }
    }
}

/**
 * Typed structured log field. Automatically redacts sensitive financial/security field keys
 * so private payloads are not written into logs by default.
 */
@ConsistentCopyVisibility
data class SafeLogField private constructor(
    val key: String,
    val value: String,
) {
    companion object {
        fun of(
            key: String,
            value: String,
        ): SafeLogField {
            val trimmedKey = key.trim()
            require(trimmedKey.isNotEmpty()) { "Log field key must not be blank." }
            val safeValue =
                if (LogRedactor.isSensitiveKey(trimmedKey)) {
                    LogRedactor.REDACTED_VALUE
                } else {
                    value
                }
            return SafeLogField(key = trimmedKey, value = safeValue)
        }
    }
}

internal object LogRedactor {
    const val REDACTED_VALUE: String = "[REDACTED]"

    private val sensitiveTokens: Set<String> =
        setOf(
            "pin",
            "passphrase",
            "password",
            "secret",
            "token",
            "payee",
            "memo",
            "description",
            "note",
            "accountname",
            "evidencebytes",
            "amount",
        )

    fun isSensitiveKey(key: String): Boolean {
        val compact = key.lowercase().filter { ch -> ch.isLetterOrDigit() }
        if (compact in sensitiveTokens) {
            return true
        }
        val words = splitIdentifierTokens(key)
        return words.any { token -> token in sensitiveTokens }
    }

    fun formatMessage(
        message: String,
        fields: List<SafeLogField>,
    ): String {
        if (fields.isEmpty()) {
            return message
        }
        val renderedFields =
            fields.joinToString(separator = ", ") { (key, value) ->
                val sanitizedValue =
                    if (isSensitiveKey(key)) {
                        REDACTED_VALUE
                    } else {
                        value
                    }
                "$key=$sanitizedValue"
            }
        return "$message [$renderedFields]"
    }

    private fun splitIdentifierTokens(key: String): List<String> {
        val tokens = mutableListOf<String>()
        val current = StringBuilder()
        for (ch in key) {
            if (!ch.isLetterOrDigit()) {
                if (current.isNotEmpty()) {
                    tokens.add(current.toString().lowercase())
                    current.clear()
                }
            } else if (ch.isUpperCase() && current.isNotEmpty()) {
                tokens.add(current.toString().lowercase())
                current.clear()
                current.append(ch)
            } else {
                current.append(ch)
            }
        }
        if (current.isNotEmpty()) {
            tokens.add(current.toString().lowercase())
        }
        return tokens
    }
}

interface AppLogger {
    val minLevel: LogLevel

    fun log(
        level: LogLevel,
        tag: LogTag,
        message: String,
        fields: List<SafeLogField> = emptyList(),
        throwable: Throwable? = null,
    )
}

fun AppLogger.debug(
    tag: LogTag,
    message: String,
    fields: List<SafeLogField> = emptyList(),
) {
    if (LogLevel.DEBUG.ordinal >= minLevel.ordinal) {
        log(LogLevel.DEBUG, tag, message, fields)
    }
}

fun AppLogger.info(
    tag: LogTag,
    message: String,
    fields: List<SafeLogField> = emptyList(),
) {
    if (LogLevel.INFO.ordinal >= minLevel.ordinal) {
        log(LogLevel.INFO, tag, message, fields)
    }
}

fun AppLogger.warn(
    tag: LogTag,
    message: String,
    fields: List<SafeLogField> = emptyList(),
    throwable: Throwable? = null,
) {
    if (LogLevel.WARN.ordinal >= minLevel.ordinal) {
        log(LogLevel.WARN, tag, message, fields, throwable)
    }
}

fun AppLogger.error(
    tag: LogTag,
    message: String,
    fields: List<SafeLogField> = emptyList(),
    throwable: Throwable? = null,
) {
    if (LogLevel.ERROR.ordinal >= minLevel.ordinal) {
        log(LogLevel.ERROR, tag, message, fields, throwable)
    }
}

object NoOpAppLogger : AppLogger {
    override val minLevel: LogLevel = LogLevel.ERROR

    override fun log(
        level: LogLevel,
        tag: LogTag,
        message: String,
        fields: List<SafeLogField>,
        throwable: Throwable?,
    ) = Unit
}

expect fun platformAppLogger(minLevel: LogLevel = LogLevel.INFO): AppLogger
