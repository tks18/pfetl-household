package io.github.tks18.pfetl.household.android.ui.presentation

import androidx.compose.runtime.Immutable
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode

/**
 * Presentation metadata describing how a currency should be rendered before the full currency
 * registry is introduced. Intentionally avoids hard-coding any default household currency.
 */
@Immutable
data class CurrencyPresentationDescriptor(
    val code: CurrencyCode,
    val decimalPlaces: Int,
    val symbol: String? = null,
) {
    init {
        require(decimalPlaces in 0..MAX_DECIMAL_PLACES) {
            "Currency decimalPlaces must be in 0..$MAX_DECIMAL_PLACES, got $decimalPlaces."
        }
    }

    val normalizedSymbol: String?
        get() = symbol?.trim()?.takeIf { it.isNotEmpty() }

    companion object {
        const val MAX_DECIMAL_PLACES: Int = 6
    }
}

enum class CurrencyDisplayStyle {
    SYMBOL_OR_CODE,
    CODE_ONLY,
}

enum class MoneyNotation {
    STANDARD,
    COMPACT,
}

enum class SignDisplayPolicy {
    NEGATIVE_ONLY,
    ALWAYS_EXPLICIT,
}

/**
 * Exact base-10 scaled percentage value (`unscaled * 10^(-scale)` in percent units, e.g.
 * `unscaled = 1250, scale = 2` represents `12.50%`), avoiding binary floating-point types.
 */
@Immutable
data class ScaledPercent(
    val unscaled: Long,
    val scale: Int,
) {
    init {
        require(scale in 0..MAX_SCALE) {
            "ScaledPercent scale must be in 0..$MAX_SCALE, got $scale."
        }
    }

    companion object {
        const val MAX_SCALE: Int = 6

        fun fromBasisPoints(basisPoints: Long): ScaledPercent =
            ScaledPercent(
                unscaled = basisPoints,
                scale = 2,
            )
    }
}

/**
 * Paired visual and accessibility financial text so compact visual rendering never sacrifices an
 * unambiguous full-precision spoken description.
 */
@Immutable
data class FormattedFinancialText(
    val displayText: String,
    val accessibilityText: String,
)
