package io.github.tks18.pfetl.household.foundation.logging

import android.util.Log

actual fun platformAppLogger(minLevel: LogLevel): AppLogger = AndroidAppLogger(minLevel = minLevel)

internal class AndroidAppLogger(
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
        when (level) {
            LogLevel.DEBUG -> Log.d(tag.value, formatted)
            LogLevel.INFO -> Log.i(tag.value, formatted)
            LogLevel.WARN ->
                if (throwable != null) {
                    Log.w(tag.value, formatted, throwable)
                } else {
                    Log.w(tag.value, formatted)
                }

            LogLevel.ERROR ->
                if (throwable != null) {
                    Log.e(tag.value, formatted, throwable)
                } else {
                    Log.e(tag.value, formatted)
                }
        }
    }
}
