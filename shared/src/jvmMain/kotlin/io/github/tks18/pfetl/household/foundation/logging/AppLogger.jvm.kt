package io.github.tks18.pfetl.household.foundation.logging

import java.lang.System.Logger

actual fun platformAppLogger(minLevel: LogLevel): AppLogger = JvmAppLogger(minLevel = minLevel)

internal class JvmAppLogger(
    override val minLevel: LogLevel,
) : AppLogger {
    override fun log(
        level: LogLevel,
        tag: LogTag,
        message: String,
        fields: List<SafeLogField>,
        throwable: Throwable?,
    ) {
        if (level.ordinal < minLevel.ordinal) {
            return
        }
        val formatted = LogRedactor.formatMessage(message, fields)
        val systemLogger = System.getLogger(tag.value)
        val mappedLevel =
            when (level) {
                LogLevel.DEBUG -> Logger.Level.DEBUG
                LogLevel.INFO -> Logger.Level.INFO
                LogLevel.WARN -> Logger.Level.WARNING
                LogLevel.ERROR -> Logger.Level.ERROR
            }
        if (throwable != null) {
            systemLogger.log(mappedLevel, formatted, throwable)
        } else {
            systemLogger.log(mappedLevel, formatted)
        }
    }
}
