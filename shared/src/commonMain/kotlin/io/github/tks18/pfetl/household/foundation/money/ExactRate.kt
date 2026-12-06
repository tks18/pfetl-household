package io.github.tks18.pfetl.household.foundation.money

import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason

enum class ExactRoundingMode {
    UNNECESSARY,
    HALF_UP,
    HALF_EVEN,
    DOWN,
    UP,
}

data class ExactConversionResult(
    val targetMinorUnits: Long,
    val roundingDeltaMinor: Long,
)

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
     * Multiplies [amountMinorUnits] by this exact rate and divides by `10^scale` using pure
     * integer arithmetic, applying [roundingMode] and rejecting `Long` overflow.
     */
    fun multiplyExact(
        amountMinorUnits: Long,
        roundingMode: ExactRoundingMode = ExactRoundingMode.HALF_UP,
    ): Long =
        convertMinorUnitsDirect(
            amountMinorUnits = amountMinorUnits,
            sourceScale = 0,
            targetScale = 0,
            roundingMode = roundingMode,
        ).targetMinorUnits

    /**
     * Converts [amountMinorUnits] in a currency with [sourceScale] (`0..6`) to a target currency
     * with [targetScale] (`0..6`) using this rate in the direct orientation (`1 source = rate target`).
     */
    fun convertMinorUnitsDirect(
        amountMinorUnits: Long,
        sourceScale: Int,
        targetScale: Int,
        roundingMode: ExactRoundingMode,
    ): ExactConversionResult {
        validateMoneyScale("sourceScale", sourceScale)
        validateMoneyScale("targetScale", targetScale)
        if (amountMinorUnits == 0L) {
            return ExactConversionResult(targetMinorUnits = 0L, roundingDeltaMinor = 0L)
        }

        val isNegative = amountMinorUnits < 0L
        val absAmount = unsignedAbs(amountMinorUnits)
        val netPow10 = targetScale - (sourceScale + scale)

        val (numerator, denominator) =
            if (netPow10 >= 0) {
                val n =
                    UInt256
                        .fromULong(absAmount)
                        .multiplyByULong(unscaled.toULong())
                        .multiplyByPow10(netPow10)
                n to UInt256.ONE
            } else {
                val n = UInt256.fromULong(absAmount).multiplyByULong(unscaled.toULong())
                val d = UInt256.pow10(-netPow10)
                n to d
            }

        return divideAndRoundToConversionResult(
            numerator = numerator,
            denominator = denominator,
            isNegative = isNegative,
            roundingMode = roundingMode,
            operationDescription = "direct conversion by ExactRate(${toDecimalString()})",
        )
    }

    /**
     * Converts [amountMinorUnits] in a quote currency with [sourceScale] (`0..6`) to a base currency
     * with [targetScale] (`0..6`) using this rate in the inverted orientation (`1 target = rate source`).
     */
    fun convertMinorUnitsInverted(
        amountMinorUnits: Long,
        sourceScale: Int,
        targetScale: Int,
        roundingMode: ExactRoundingMode,
    ): ExactConversionResult {
        validateMoneyScale("sourceScale", sourceScale)
        validateMoneyScale("targetScale", targetScale)
        if (amountMinorUnits == 0L) {
            return ExactConversionResult(targetMinorUnits = 0L, roundingDeltaMinor = 0L)
        }

        val isNegative = amountMinorUnits < 0L
        val absAmount = unsignedAbs(amountMinorUnits)
        val netPow10 = (scale + targetScale) - sourceScale

        val (numerator, denominator) =
            if (netPow10 >= 0) {
                val n = UInt256.fromULong(absAmount).multiplyByPow10(netPow10)
                val d = UInt256.fromULong(unscaled.toULong())
                n to d
            } else {
                val n = UInt256.fromULong(absAmount)
                val d = UInt256.fromULong(unscaled.toULong()).multiplyByPow10(-netPow10)
                n to d
            }

        return divideAndRoundToConversionResult(
            numerator = numerator,
            denominator = denominator,
            isNegative = isNegative,
            roundingMode = roundingMode,
            operationDescription = "inverted conversion by ExactRate(${toDecimalString()})",
        )
    }

    /**
     * Explicitly computes `1 / rate` rounded to [targetScale] (`0..12`) using [roundingMode].
     */
    fun invertExact(
        targetScale: Int,
        roundingMode: ExactRoundingMode,
    ): ExactRate {
        require(targetScale in 0..MAX_SCALE) {
            "targetScale must be in 0..$MAX_SCALE, got $targetScale."
        }
        val numerator = UInt256.pow10(scale + targetScale)
        val denominator = UInt256.fromULong(unscaled.toULong())
        val result =
            divideAndRoundToConversionResult(
                numerator = numerator,
                denominator = denominator,
                isNegative = false,
                roundingMode = roundingMode,
                operationDescription = "inversion of ExactRate(${toDecimalString()}) at scale $targetScale",
            )
        if (result.targetMinorUnits <= 0L) {
            throw ArithmeticException(
                "Inversion of ExactRate(${toDecimalString()}) rounded to zero at scale $targetScale.",
            )
        }
        return ExactRate(unscaled = result.targetMinorUnits, scale = targetScale)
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

        /**
         * Derives an [ExactRate] (`1 source = rate destination`) from positive [sourceMinorUnits]
         * (at [sourceScale]) and positive [destinationMinorUnits] (at [destinationScale]).
         *
         * Preserves the exact minimal terminating decimal when representable within `0..MAX_SCALE`;
         * otherwise rounds to the highest representable scale `<= MAX_SCALE` using [roundingMode].
         */
        fun deriveFromAmounts(
            sourceMinorUnits: Long,
            sourceScale: Int,
            destinationMinorUnits: Long,
            destinationScale: Int,
            roundingMode: ExactRoundingMode = ExactRoundingMode.HALF_UP,
        ): ExactRate {
            require(sourceMinorUnits > 0L) { "sourceMinorUnits must be strictly positive." }
            require(destinationMinorUnits > 0L) { "destinationMinorUnits must be strictly positive." }
            return deriveFromPositiveAmounts(
                sourceMinorUnits = sourceMinorUnits,
                sourceScale = sourceScale,
                destinationMinorUnits = destinationMinorUnits,
                destinationScale = destinationScale,
                roundingMode = roundingMode,
            )
        }

        /**
         * Derives an [ExactRate] (`1 source = rate destination`) from non-zero signed
         * [sourceMinorUnits] and [destinationMinorUnits] that share the same sign (for example,
         * positive purchases/income or negative rebates/deductions).
         */
        fun deriveFromSignedSameSignAmounts(
            sourceMinorUnits: Long,
            sourceScale: Int,
            destinationMinorUnits: Long,
            destinationScale: Int,
            roundingMode: ExactRoundingMode = ExactRoundingMode.HALF_UP,
        ): ExactRate {
            require(sourceMinorUnits != 0L) { "sourceMinorUnits must be non-zero." }
            require(destinationMinorUnits != 0L) { "destinationMinorUnits must be non-zero." }
            require(
                (sourceMinorUnits > 0L && destinationMinorUnits > 0L) ||
                    (sourceMinorUnits < 0L && destinationMinorUnits < 0L),
            ) {
                "sourceMinorUnits and destinationMinorUnits must share the same sign."
            }
            val positiveSource =
                if (sourceMinorUnits < 0L) ExactArithmetic.negateExact(sourceMinorUnits) else sourceMinorUnits
            val positiveDestination =
                if (destinationMinorUnits <
                    0L
                ) {
                    ExactArithmetic.negateExact(destinationMinorUnits)
                } else {
                    destinationMinorUnits
                }
            return deriveFromPositiveAmounts(
                sourceMinorUnits = positiveSource,
                sourceScale = sourceScale,
                destinationMinorUnits = positiveDestination,
                destinationScale = destinationScale,
                roundingMode = roundingMode,
            )
        }

        private fun deriveFromPositiveAmounts(
            sourceMinorUnits: Long,
            sourceScale: Int,
            destinationMinorUnits: Long,
            destinationScale: Int,
            roundingMode: ExactRoundingMode,
        ): ExactRate {
            validateMoneyScale("sourceScale", sourceScale)
            validateMoneyScale("destinationScale", destinationScale)

            fun fractionForScale(candidateScale: Int): Pair<UInt256, UInt256> {
                val exp = candidateScale + sourceScale - destinationScale
                return if (exp >= 0) {
                    UInt256.fromULong(destinationMinorUnits.toULong()).multiplyByPow10(exp) to
                        UInt256.fromULong(sourceMinorUnits.toULong())
                } else {
                    UInt256.fromULong(destinationMinorUnits.toULong()) to
                        UInt256.fromULong(sourceMinorUnits.toULong()).multiplyByPow10(-exp)
                }
            }

            // 1. Prefer an exact minimal terminating representation when one fits in 0..MAX_SCALE.
            for (candidateScale in 0..MAX_SCALE) {
                val (numerator, denominator) = fractionForScale(candidateScale)
                val (quotient, remainder) = UInt256.divide(numerator, denominator)
                if (remainder.isZero) {
                    val fitsLong =
                        quotient.w1 == 0uL &&
                            quotient.w2 == 0uL &&
                            quotient.w3 == 0uL &&
                            quotient.w0 <= Long.MAX_VALUE.toULong()
                    if (fitsLong && quotient.w0 > 0uL) {
                        return ExactRate(unscaled = quotient.w0.toLong(), scale = candidateScale)
                    }
                    if (candidateScale == 0) {
                        throw ArithmeticException("Long overflow deriving ExactRate from amounts.")
                    }
                }
            }

            // 2. Non-terminating (or scale > MAX_SCALE): select highest scale fitting in signed Long.
            for (candidateScale in MAX_SCALE downTo 0) {
                val (numerator, denominator) = fractionForScale(candidateScale)
                val conversion =
                    try {
                        divideAndRoundToConversionResult(
                            numerator = numerator,
                            denominator = denominator,
                            isNegative = false,
                            roundingMode = roundingMode,
                            operationDescription = "rate derivation at scale $candidateScale",
                        )
                    } catch (arithmetic: ArithmeticException) {
                        val message = arithmetic.message.orEmpty()
                        if (message.contains("Rounding necessary", ignoreCase = true) || candidateScale == 0) {
                            throw arithmetic
                        }
                        continue
                    }
                if (conversion.targetMinorUnits <= 0L) {
                    throw ArithmeticException(
                        "Derived ExactRate underflows to zero at scale $candidateScale.",
                    )
                }
                var unscaled = conversion.targetMinorUnits
                var finalScale = candidateScale
                while (finalScale > 0 && unscaled % 10L == 0L) {
                    unscaled /= 10L
                    finalScale--
                }
                return ExactRate(unscaled = unscaled, scale = finalScale)
            }

            throw ArithmeticException("Long overflow deriving ExactRate from amounts.")
        }

        private fun isAsciiDigit(ch: Char): Boolean = ch in '0'..'9'

        private fun validateMoneyScale(
            field: String,
            scale: Int,
        ) {
            require(scale in MoneyAmount.MIN_DECIMAL_SCALE..MoneyAmount.MAX_DECIMAL_SCALE) {
                "$field must be in ${MoneyAmount.MIN_DECIMAL_SCALE}..${MoneyAmount.MAX_DECIMAL_SCALE}, got $scale."
            }
        }

        private fun unsignedAbs(value: Long): ULong =
            if (value == Long.MIN_VALUE) {
                Long.MAX_VALUE.toULong() + 1uL
            } else if (value < 0L) {
                (-value).toULong()
            } else {
                value.toULong()
            }

        private fun divideAndRoundToConversionResult(
            numerator: UInt256,
            denominator: UInt256,
            isNegative: Boolean,
            roundingMode: ExactRoundingMode,
            operationDescription: String,
        ): ExactConversionResult {
            val (quotient, remainder) = UInt256.divide(numerator, denominator)
            val increment =
                when (roundingMode) {
                    ExactRoundingMode.DOWN -> false
                    ExactRoundingMode.UP -> !remainder.isZero
                    ExactRoundingMode.UNNECESSARY -> {
                        if (!remainder.isZero) {
                            throw ArithmeticException("Rounding necessary during $operationDescription.")
                        }
                        false
                    }

                    ExactRoundingMode.HALF_UP -> remainder.shl1() >= denominator
                    ExactRoundingMode.HALF_EVEN -> {
                        val cmp = remainder.shl1().compareTo(denominator)
                        cmp > 0 || (cmp == 0 && quotient.isOdd)
                    }
                }

            val finalMagnitude = if (increment) quotient.plusOne() else quotient
            val signedTarget = toSignedLong(finalMagnitude, isNegative, operationDescription)
            val roundingDeltaMinor =
                if (!increment) {
                    0L
                } else if (isNegative) {
                    -1L
                } else {
                    1L
                }
            return ExactConversionResult(
                targetMinorUnits = signedTarget,
                roundingDeltaMinor = roundingDeltaMinor,
            )
        }

        private fun toSignedLong(
            magnitude: UInt256,
            isNegative: Boolean,
            operationDescription: String,
        ): Long {
            if (magnitude.w1 != 0uL || magnitude.w2 != 0uL || magnitude.w3 != 0uL) {
                throw ArithmeticException("Long overflow during $operationDescription.")
            }
            val mag = magnitude.w0
            if (!isNegative) {
                if (mag > Long.MAX_VALUE.toULong()) {
                    throw ArithmeticException("Long overflow during $operationDescription.")
                }
                return mag.toLong()
            }
            val minMagnitude = Long.MAX_VALUE.toULong() + 1uL
            if (mag > minMagnitude) {
                throw ArithmeticException("Long overflow during $operationDescription.")
            }
            return if (mag == minMagnitude) {
                Long.MIN_VALUE
            } else {
                -mag.toLong()
            }
        }
    }
}

private class UInt256(
    val w0: ULong,
    val w1: ULong,
    val w2: ULong,
    val w3: ULong,
) : Comparable<UInt256> {
    val isZero: Boolean
        get() = w0 == 0uL && w1 == 0uL && w2 == 0uL && w3 == 0uL

    val isOdd: Boolean
        get() = (w0 and 1uL) == 1uL

    override fun compareTo(other: UInt256): Int {
        if (w3 != other.w3) return w3.compareTo(other.w3)
        if (w2 != other.w2) return w2.compareTo(other.w2)
        if (w1 != other.w1) return w1.compareTo(other.w1)
        return w0.compareTo(other.w0)
    }

    fun plusOne(): UInt256 {
        val n0 = w0 + 1uL
        val c0 = if (n0 == 0uL) 1uL else 0uL
        val n1 = w1 + c0
        val c1 = if (c0 != 0uL && n1 == 0uL) 1uL else 0uL
        val n2 = w2 + c1
        val c2 = if (c1 != 0uL && n2 == 0uL) 1uL else 0uL
        val n3 = w3 + c2
        if (c2 != 0uL && n3 == 0uL) {
            throw ArithmeticException("256-bit unsigned integer overflow.")
        }
        return UInt256(n0, n1, n2, n3)
    }

    operator fun minus(other: UInt256): UInt256 {
        val (d0, b0) = subWord(w0, other.w0, 0uL)
        val (d1, b1) = subWord(w1, other.w1, b0)
        val (d2, b2) = subWord(w2, other.w2, b1)
        val (d3, b3) = subWord(w3, other.w3, b2)
        if (b3 != 0uL) {
            throw ArithmeticException("256-bit unsigned integer underflow.")
        }
        return UInt256(d0, d1, d2, d3)
    }

    fun shl1(): UInt256 = shl1WithBit(0uL)

    fun shl1WithBit(bit: ULong): UInt256 {
        if ((w3 shr 63) != 0uL) {
            throw ArithmeticException("256-bit unsigned integer shift overflow.")
        }
        return UInt256(
            w0 = (w0 shl 1) or bit,
            w1 = (w1 shl 1) or (w0 shr 63),
            w2 = (w2 shl 1) or (w1 shr 63),
            w3 = (w3 shl 1) or (w2 shr 63),
        )
    }

    fun multiplyByULong(factor: ULong): UInt256 {
        if (factor == 0uL || isZero) {
            return ZERO
        }
        val (hi0, lo0) = multiply128(w0, factor)
        val (hi1, lo1) = multiply128(w1, factor)
        val (hi2, lo2) = multiply128(w2, factor)
        val (hi3, lo3) = multiply128(w3, factor)

        val r0 = lo0
        val (r1, c1) = addWord(lo1, hi0, 0uL)
        val (r2, c2) = addWord(lo2, hi1, c1)
        val (r3, c3) = addWord(lo3, hi2, c2)
        if (hi3 != 0uL || c3 != 0uL) {
            throw ArithmeticException("256-bit unsigned integer multiplication overflow.")
        }
        return UInt256(r0, r1, r2, r3)
    }

    fun multiplyByPow10(exponent: Int): UInt256 {
        var result = this
        repeat(exponent) {
            result = result.multiplyByULong(10uL)
        }
        return result
    }

    private fun bitAt(index: Int): ULong {
        val limb =
            when (index ushr 6) {
                0 -> w0
                1 -> w1
                2 -> w2
                else -> w3
            }
        return (limb shr (index and 63)) and 1uL
    }

    companion object {
        val ZERO: UInt256 = UInt256(0uL, 0uL, 0uL, 0uL)
        val ONE: UInt256 = UInt256(1uL, 0uL, 0uL, 0uL)

        fun fromULong(value: ULong): UInt256 = UInt256(value, 0uL, 0uL, 0uL)

        fun pow10(exponent: Int): UInt256 = ONE.multiplyByPow10(exponent)

        fun divide(
            numerator: UInt256,
            denominator: UInt256,
        ): Pair<UInt256, UInt256> {
            require(!denominator.isZero) { "Division by zero." }
            if (numerator < denominator) {
                return ZERO to numerator
            }
            if (denominator == ONE) {
                return numerator to ZERO
            }
            var q0 = 0uL
            var q1 = 0uL
            var q2 = 0uL
            var q3 = 0uL
            var remainder = ZERO
            for (bitIndex in 255 downTo 0) {
                remainder = remainder.shl1WithBit(numerator.bitAt(bitIndex))
                if (remainder >= denominator) {
                    remainder -= denominator
                    when (bitIndex ushr 6) {
                        0 -> q0 = q0 or (1uL shl (bitIndex and 63))
                        1 -> q1 = q1 or (1uL shl (bitIndex and 63))
                        2 -> q2 = q2 or (1uL shl (bitIndex and 63))
                        else -> q3 = q3 or (1uL shl (bitIndex and 63))
                    }
                }
            }
            return UInt256(q0, q1, q2, q3) to remainder
        }

        private fun addWord(
            a: ULong,
            b: ULong,
            carryIn: ULong,
        ): Pair<ULong, ULong> {
            val s1 = a + b
            val c1 = if (s1 < a) 1uL else 0uL
            val s2 = s1 + carryIn
            val c2 = if (s2 < s1) 1uL else 0uL
            return s2 to (c1 + c2)
        }

        private fun subWord(
            a: ULong,
            b: ULong,
            borrowIn: ULong,
        ): Pair<ULong, ULong> {
            val b1 = if (a < b) 1uL else 0uL
            val d1 = a - b
            val b2 = if (d1 < borrowIn) 1uL else 0uL
            val d2 = d1 - borrowIn
            return d2 to (b1 + b2)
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
    }
}
