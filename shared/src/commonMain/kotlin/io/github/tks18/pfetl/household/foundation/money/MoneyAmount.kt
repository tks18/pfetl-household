package io.github.tks18.pfetl.household.foundation.money

/**
 * Canonical exact monetary value represented strictly in integer minor units plus [CurrencyCode].
 * Binary floating-point types (`Double`/`Float`) are forbidden in canonical money arithmetic.
 * Display formatting belongs exclusively to presentation layers.
 */
data class MoneyAmount(
    val minorUnits: Long,
    val currency: CurrencyCode,
) : Comparable<MoneyAmount> {
    val isZero: Boolean
        get() = minorUnits == 0L

    val isPositive: Boolean
        get() = minorUnits > 0L

    val isNegative: Boolean
        get() = minorUnits < 0L

    operator fun plus(other: MoneyAmount): MoneyAmount {
        requireSameCurrency(other, "add")
        return MoneyAmount(
            minorUnits = ExactArithmetic.addExact(minorUnits, other.minorUnits),
            currency = currency,
        )
    }

    operator fun minus(other: MoneyAmount): MoneyAmount {
        requireSameCurrency(other, "subtract")
        return MoneyAmount(
            minorUnits = ExactArithmetic.subtractExact(minorUnits, other.minorUnits),
            currency = currency,
        )
    }

    operator fun unaryMinus(): MoneyAmount = negateExact()

    fun negate(): MoneyAmount = negateExact()

    fun negateExact(): MoneyAmount =
        MoneyAmount(
            minorUnits = ExactArithmetic.negateExact(minorUnits),
            currency = currency,
        )

    fun absoluteValue(): MoneyAmount = absExact()

    fun absExact(): MoneyAmount = if (minorUnits < 0L) negateExact() else this

    operator fun times(factor: Long): MoneyAmount =
        MoneyAmount(
            minorUnits = ExactArithmetic.multiplyExact(minorUnits, factor),
            currency = currency,
        )

    fun formatCanonicalDecimal(decimalScale: Int): String = formatCanonicalDecimal(minorUnits, decimalScale)

    override fun compareTo(other: MoneyAmount): Int {
        requireSameCurrency(other, "compare")
        return minorUnits.compareTo(other.minorUnits)
    }

    private fun requireSameCurrency(
        other: MoneyAmount,
        operation: String,
    ) {
        require(currency == other.currency) {
            "Cannot $operation MoneyAmount values with mismatched currencies: ${currency.value} vs ${other.currency.value}."
        }
    }

    companion object {
        const val MIN_DECIMAL_SCALE: Int = 0
        const val MAX_DECIMAL_SCALE: Int = 6

        fun zero(currency: CurrencyCode): MoneyAmount = MoneyAmount(minorUnits = 0L, currency = currency)

        fun formatCanonicalDecimal(
            minorUnits: Long,
            decimalScale: Int,
        ): String {
            require(decimalScale in MIN_DECIMAL_SCALE..MAX_DECIMAL_SCALE) {
                "decimalScale must be in $MIN_DECIMAL_SCALE..$MAX_DECIMAL_SCALE, got $decimalScale."
            }
            if (minorUnits == 0L) {
                return if (decimalScale == 0) "0" else "0.${"0".repeat(decimalScale)}"
            }
            val isNegative = minorUnits < 0L
            val absUnits: ULong =
                if (minorUnits == Long.MIN_VALUE) {
                    Long.MAX_VALUE.toULong() + 1uL
                } else {
                    val positive = if (isNegative) -minorUnits else minorUnits
                    positive.toULong()
                }
            val digits = absUnits.toString()
            val unsignedText =
                when {
                    decimalScale == 0 -> digits
                    digits.length <= decimalScale -> "0.${"0".repeat(decimalScale - digits.length)}$digits"
                    else -> {
                        val splitIndex = digits.length - decimalScale
                        "${digits.substring(0, splitIndex)}.${digits.substring(splitIndex)}"
                    }
                }
            return if (isNegative) "-$unsignedText" else unsignedText
        }
    }
}

internal object ExactArithmetic {
    fun addExact(
        a: Long,
        b: Long,
    ): Long {
        val result = a + b
        if (((a xor result) and (b xor result)) < 0L) {
            throw ArithmeticException("Long overflow in addition: $a + $b")
        }
        return result
    }

    fun subtractExact(
        a: Long,
        b: Long,
    ): Long {
        val result = a - b
        if (((a xor b) and (a xor result)) < 0L) {
            throw ArithmeticException("Long overflow in subtraction: $a - $b")
        }
        return result
    }

    fun negateExact(value: Long): Long {
        if (value == Long.MIN_VALUE) {
            throw ArithmeticException("Long overflow negating Long.MIN_VALUE")
        }
        return -value
    }

    fun multiplyExact(
        a: Long,
        b: Long,
    ): Long {
        val result = a * b
        val absA = unsignedAbs(a)
        val absB = unsignedAbs(b)
        if (((absA or absB) ushr 31) != 0L) {
            if ((b != 0L && result / b != a) || (a == Long.MIN_VALUE && b == -1L)) {
                throw ArithmeticException("Long overflow in multiplication: $a * $b")
            }
        }
        return result
    }

    private fun unsignedAbs(value: Long): Long = if (value < 0L) -value else value
}
