package io.github.tks18.pfetl.household.foundation.time

import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import kotlin.jvm.JvmInline

/**
 * UTC epoch milliseconds timestamp. Kept distinct from [HouseholdDate] so device timezone shifts
 * never silently move a historical transaction to a different financial day.
 */
@JvmInline
value class EpochMillis(
    val value: Long,
) : Comparable<EpochMillis> {
    override fun compareTo(other: EpochMillis): Int = value.compareTo(other.value)
}

/**
 * IANA timezone identifier (e.g., "Asia/Kolkata") captured when wall-clock time is recorded.
 */
@JvmInline
value class TimeZoneId private constructor(
    val value: String,
) {
    companion object {
        fun parse(raw: String): AppResult<TimeZoneId> {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "timeZoneId",
                        reason = ValidationReason.REQUIRED,
                        message = "timeZoneId must not be blank.",
                    ),
                )
            }
            if (trimmed.any { it.isWhitespace() }) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "timeZoneId",
                        reason = ValidationReason.INVALID_FORMAT,
                        message = "timeZoneId must not contain whitespace.",
                    ),
                )
            }
            return AppResult.Success(TimeZoneId(trimmed))
        }

        fun fromTrusted(value: String): TimeZoneId {
            require(value.isNotBlank() && value == value.trim() && value.none { it.isWhitespace() }) {
                "timeZoneId must be a valid non-blank identifier."
            }
            return TimeZoneId(value)
        }
    }
}

/**
 * Pure, timezone-immune ISO-8601 calendar date (`YYYY-MM-DD`) representing a financial date.
 */
data class HouseholdDate(
    val year: Int,
    val month: Int,
    val dayOfMonth: Int,
) : Comparable<HouseholdDate> {
    init {
        require(year in MIN_YEAR..MAX_YEAR) { "year must be in $MIN_YEAR..$MAX_YEAR" }
        require(month in 1..MONTHS_IN_YEAR) { "month must be in 1..12" }
        val maxDay = daysInMonth(year, month)
        require(dayOfMonth in 1..maxDay) {
            "dayOfMonth must be in 1..$maxDay for $year-${padTwoDigits(month)}"
        }
    }

    fun toIsoString(): String = "${padFourDigits(year)}-${padTwoDigits(month)}-${padTwoDigits(dayOfMonth)}"

    override fun compareTo(other: HouseholdDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return dayOfMonth.compareTo(other.dayOfMonth)
    }

    companion object {
        private const val MIN_YEAR: Int = 1900
        private const val MAX_YEAR: Int = 2200
        private const val MONTHS_IN_YEAR: Int = 12
        private const val ISO_DATE_LENGTH: Int = 10

        fun parse(raw: String): AppResult<HouseholdDate> {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "date",
                        reason = ValidationReason.REQUIRED,
                        message = "Financial date must not be blank.",
                    ),
                )
            }
            if (trimmed.length != ISO_DATE_LENGTH || trimmed[4] != '-' || trimmed[7] != '-') {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "date",
                        reason = ValidationReason.INVALID_FORMAT,
                        message = "Financial date must use YYYY-MM-DD format.",
                    ),
                )
            }
            val yearText = trimmed.substring(0, 4)
            val monthText = trimmed.substring(5, 7)
            val dayText = trimmed.substring(8, 10)
            if (!isAllAsciiDigits(yearText) || !isAllAsciiDigits(monthText) || !isAllAsciiDigits(dayText)) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "date",
                        reason = ValidationReason.INVALID_FORMAT,
                        message = "Financial date must use YYYY-MM-DD format.",
                    ),
                )
            }
            val parsedYear = yearText.toInt()
            val parsedMonth = monthText.toInt()
            val parsedDay = dayText.toInt()
            if (parsedYear !in MIN_YEAR..MAX_YEAR || parsedMonth !in 1..MONTHS_IN_YEAR) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "date",
                        reason = ValidationReason.OUT_OF_RANGE,
                        message = "Financial date year or month is out of supported range.",
                    ),
                )
            }
            val maxDay = daysInMonth(parsedYear, parsedMonth)
            if (parsedDay !in 1..maxDay) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "date",
                        reason = ValidationReason.OUT_OF_RANGE,
                        message = "Day of month is invalid for the specified month and year.",
                    ),
                )
            }
            return AppResult.Success(HouseholdDate(parsedYear, parsedMonth, parsedDay))
        }

        fun isLeapYear(year: Int): Boolean = (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

        fun daysInMonth(
            year: Int,
            month: Int,
        ): Int =
            when (month) {
                1, 3, 5, 7, 8, 10, 12 -> 31
                4, 6, 9, 11 -> 30
                2 -> if (isLeapYear(year)) 29 else 28
                else -> throw IllegalArgumentException("month must be in 1..12")
            }
    }
}

/**
 * Optional local wall-clock time (`HH:MM` or `HH:MM:SS`) stored independently from [HouseholdDate].
 */
data class LocalWallTime(
    val hour: Int,
    val minute: Int,
    val second: Int = 0,
) : Comparable<LocalWallTime> {
    init {
        require(hour in 0..MAX_HOUR) { "hour must be in 0..23" }
        require(minute in 0..MAX_MINUTE_OR_SECOND) { "minute must be in 0..59" }
        require(second in 0..MAX_MINUTE_OR_SECOND) { "second must be in 0..59" }
    }

    fun toIsoString(): String = "${padTwoDigits(hour)}:${padTwoDigits(minute)}:${padTwoDigits(second)}"

    override fun compareTo(other: LocalWallTime): Int {
        if (hour != other.hour) return hour.compareTo(other.hour)
        if (minute != other.minute) return minute.compareTo(other.minute)
        return second.compareTo(other.second)
    }

    companion object {
        private const val MAX_HOUR: Int = 23
        private const val MAX_MINUTE_OR_SECOND: Int = 59

        fun parse(raw: String): AppResult<LocalWallTime> {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "time",
                        reason = ValidationReason.REQUIRED,
                        message = "Local wall time must not be blank.",
                    ),
                )
            }
            val parts = trimmed.split(':')
            if (parts.size !in 2..3 || parts.any { it.length != 2 || !isAllAsciiDigits(it) }) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "time",
                        reason = ValidationReason.INVALID_FORMAT,
                        message = "Local wall time must use HH:MM or HH:MM:SS format.",
                    ),
                )
            }
            val parsedHour = parts[0].toInt()
            val parsedMinute = parts[1].toInt()
            val parsedSecond = if (parts.size == 3) parts[2].toInt() else 0
            if (
                parsedHour !in 0..MAX_HOUR ||
                parsedMinute !in 0..MAX_MINUTE_OR_SECOND ||
                parsedSecond !in 0..MAX_MINUTE_OR_SECOND
            ) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "time",
                        reason = ValidationReason.OUT_OF_RANGE,
                        message = "Local wall time components are out of range.",
                    ),
                )
            }
            return AppResult.Success(LocalWallTime(parsedHour, parsedMinute, parsedSecond))
        }
    }
}

/**
 * Injectable time source for domain and application logic.
 * Production code receives a platform-backed clock; tests inject deterministic test doubles.
 */
interface HouseholdClock {
    fun now(): EpochMillis

    fun today(): HouseholdDate

    fun currentZoneId(): TimeZoneId
}

private fun isAllAsciiDigits(text: String): Boolean = text.all { ch -> ch in '0'..'9' }

private fun padTwoDigits(value: Int): String = value.toString().padStart(2, '0')

private fun padFourDigits(value: Int): String = value.toString().padStart(4, '0')
