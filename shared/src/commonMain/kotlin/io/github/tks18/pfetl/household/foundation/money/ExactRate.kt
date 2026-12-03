package io.github.tks18.pfetl.household.foundation.money

import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason

enum class ExactRoundingMode {
    UNNECESSARY,
    HALF_UP,
    HALF_EVEN,
    DOWN,
}

/**
 * Exact dimensionless scaled positive rate (`unscaled * 10^(-scale)`) using pure integer math
 * with no binary floating-point representation.
 */
data class ExactRate(
    val unscaled: Long,
    val scale: Int,
) {
    init {
        require(unscaled > 0L) { "ExactRate unscaled must be strictly positive." }
        require(scale in 0..MAX_SCALE) { "ExactRate scale must be in 0..$MAX_SCALE." }
    }

    fun toDecimalString(): String {
        val digits = unscaled.toString()
        if (scale == 0) {
            return digits
        }
        if (digits.length <= scale) {
            val zeros = "0".repeat(scale - digits.length)
            return "0.$zeros$digits"
        }
        val splitIndex = digits.length - scale
        return "${digits.substring(0, splitIndex)}.${digits.substring(splitIndex)}"
    }

    /**
     * Multiplies [amountMinorUnits] by this exact rate and divides by `10^scale` using 128-bit
     * pure integer arithmetic, applying [roundingMode] and rejecting `Long` overflow.
     */
    fun multiplyExact(
        amountMinorUnits: Long,
        roundingMode: ExactRoundingMode = ExactRoundingMode.HALF_UP,
    ): Long {
        if (amountMinorUnits == 0L) {
            return 0L
        }
        val isNegative = amountMinorUnits < 0L
        val absAmount: ULong =
            if (amountMinorUnits == Long.MIN_VALUE) {
                Long.MAX_VALUE.toULong() + 1uL
            } else {
                val positive = if (isNegative) -amountMinorUnits else amountMinorUnits
                positive.toULong()
            }
        val factor: ULong = unscaled.toULong()
        val divisor: ULong = pow10ULong(scale)

        val (prodHigh, prodLow) = multiply128(absAmount, factor)
        val (qHigh, qLow, remainder) = divide128By64(prodHigh, prodLow, divisor)

        val increment =
            when (roundingMode) {
                ExactRoundingMode.DOWN -> false
                ExactRoundingMode.UNNECESSARY -> {
                    if (remainder != 0uL) {
                        throw ArithmeticException(
                            "Rounding necessary when multiplying by ExactRate(${toDecimalString()}).",
                        )
                    }
                    false
                }

                ExactRoundingMode.HALF_UP -> (remainder shl 1) >= divisor
                ExactRoundingMode.HALF_EVEN -> {
                    val cmp = (remainder shl 1).compareTo(divisor)
                    cmp > 0 || (cmp == 0 && (qLow and 1uL) == 1uL)
                }
            }

        var finalHigh = qHigh
        var finalLow = qLow
        if (increment) {
            if (finalLow == ULong.MAX_VALUE) {
                finalHigh += 1uL
                finalLow = 0uL
            } else {
                finalLow += 1uL
            }
        }

        if (finalHigh != 0uL) {
            throw ArithmeticException("Long overflow multiplying $amountMinorUnits by ExactRate(${toDecimalString()}).")
        }
        if (!isNegative) {
            if (finalLow > Long.MAX_VALUE.toULong()) {
                throw ArithmeticException(
                    "Long overflow multiplying $amountMinorUnits by ExactRate(${toDecimalString()}).",
                )
            }
            return finalLow.toLong()
        }
        val minMagnitude = Long.MAX_VALUE.toULong() + 1uL
        if (finalLow > minMagnitude) {
            throw ArithmeticException("Long overflow multiplying $amountMinorUnits by ExactRate(${toDecimalString()}).")
        }
        return if (finalLow == minMagnitude) {
            Long.MIN_VALUE
        } else {
            -finalLow.toLong()
        }
    }

    companion object {
        const val MAX_SCALE: Int = 12

        fun parse(raw: String): AppResult<ExactRate> {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "exactRate",
                        reason = ValidationReason.REQUIRED,
                        message = "ExactRate must not be blank.",
                    ),
                )
            }
            if (trimmed.startsWith('+') || trimmed.startsWith('-')) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "exactRate",
                        reason = ValidationReason.INVALID_FORMAT,
                        message = "ExactRate must be an unsigned positive decimal string.",
                    ),
                )
            }
            val dotCount = trimmed.count { it == '.' }
            if (dotCount > 1) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "exactRate",
                        reason = ValidationReason.INVALID_FORMAT,
                        message = "ExactRate must contain at most one decimal point.",
                    ),
                )
            }
            val dotIndex = trimmed.indexOf('.')
            val wholePart = if (dotIndex == -1) trimmed else trimmed.substring(0, dotIndex)
            val fractionPart = if (dotIndex == -1) "" else trimmed.substring(dotIndex + 1)
            if (wholePart.isEmpty() || (dotIndex != -1 && fractionPart.isEmpty())) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "exactRate",
                        reason = ValidationReason.INVALID_FORMAT,
                        message = "ExactRate must provide digits around decimal separator.",
                    ),
                )
            }
            if (!wholePart.all(::isAsciiDigit) || !fractionPart.all(::isAsciiDigit)) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "exactRate",
                        reason = ValidationReason.INVALID_FORMAT,
                        message = "ExactRate must contain only ASCII digits and an optional decimal point.",
                    ),
                )
            }
            val scale = fractionPart.length
            if (scale > MAX_SCALE) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "exactRate",
                        reason = ValidationReason.OUT_OF_RANGE,
                        message = "ExactRate scale must not exceed $MAX_SCALE decimal places.",
                    ),
                )
            }
            val combinedDigits = wholePart + fractionPart
            val unscaled =
                combinedDigits.toLongOrNull()
                    ?: return AppResult.Failure(
                        AppError.Validation(
                            field = "exactRate",
                            reason = ValidationReason.OUT_OF_RANGE,
                            message = "ExactRate magnitude exceeds 64-bit integer precision.",
                        ),
                    )
            if (unscaled <= 0L) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "exactRate",
                        reason = ValidationReason.OUT_OF_RANGE,
                        message = "ExactRate must be greater than zero.",
                    ),
                )
            }
            return AppResult.Success(ExactRate(unscaled = unscaled, scale = scale))
        }

        private fun isAsciiDigit(ch: Char): Boolean = ch in '0'..'9'

        private fun pow10ULong(scale: Int): ULong {
            var result = 1uL
            repeat(scale) {
                result *= 10uL
            }
            return result
        }

        private fun multiply128(
            a: ULong,
            b: ULong,
        ): Pair<ULong, ULong> {
            val mask32 = 0xFFFF_FFFFuL
            val aLo = a and mask32
            val aHi = a shr 32
            val bLo = b and mask32
            val bHi = b shr 32

            val p0 = aLo * bLo
            val p1 = aLo * bHi
            val p2 = aHi * bLo
            val p3 = aHi * bHi

            val mid = (p0 shr 32) + (p1 and mask32) + (p2 and mask32)
            val low = (p0 and mask32) or (mid shl 32)
            val high = p3 + (p1 shr 32) + (p2 shr 32) + (mid shr 32)
            return high to low
        }

        private fun divide128By64(
            high: ULong,
            low: ULong,
            divisor: ULong,
        ): Triple<ULong, ULong, ULong> {
            var qHigh = 0uL
            var qLow = 0uL
            var remainder = 0uL

            for (bitIndex in 127 downTo 0) {
                val incomingBit =
                    if (bitIndex >= 64) {
                        (high shr (bitIndex - 64)) and 1uL
                    } else {
                        (low shr bitIndex) and 1uL
                    }
                remainder = (remainder shl 1) or incomingBit
                if (remainder >= divisor) {
                    remainder -= divisor
                    if (bitIndex >= 64) {
                        qHigh = qHigh or (1uL shl (bitIndex - 64))
                    } else {
                        qLow = qLow or (1uL shl bitIndex)
                    }
                }
            }
            return Triple(qHigh, qLow, remainder)
        }
    }
}
