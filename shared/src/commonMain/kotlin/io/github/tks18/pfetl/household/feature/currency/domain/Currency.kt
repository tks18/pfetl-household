package io.github.tks18.pfetl.household.feature.currency.domain

import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason

enum class SymbolPosition {
    BEFORE,
    AFTER,
}

enum class CurrencyLifecycle {
    ACTIVE,
    ARCHIVED,
}

/**
 * Canonical household currency aggregate defining currency identity, display metadata,
 * explicit minor-unit decimal scale (`0..6`), and archival lifecycle.
 *
 * Intentionally excludes exchange rates, base/main currency preference flags,
 * locale identifiers, and migration provenance.
 */
data class Currency(
    val id: CurrencyId,
    val code: CurrencyCode,
    val name: String,
    val symbol: String?,
    val decimalScale: Int,
    val symbolPosition: SymbolPosition,
    val lifecycle: CurrencyLifecycle,
    val sortOrder: Int,
) {
    init {
        require(name.isNotBlank() && name == name.trim()) {
            "Currency name must be non-blank and trimmed."
        }
        require(symbol == null || (symbol.isNotBlank() && symbol == symbol.trim())) {
            "Currency symbol must be null or a non-blank trimmed string."
        }
        require(decimalScale in MIN_DECIMAL_SCALE..MAX_DECIMAL_SCALE) {
            "Currency decimalScale must be in $MIN_DECIMAL_SCALE..$MAX_DECIMAL_SCALE, got $decimalScale."
        }
    }

    val isActive: Boolean
        get() = lifecycle == CurrencyLifecycle.ACTIVE

    fun formatCanonicalDecimal(amount: MoneyAmount): String {
        require(amount.currency == code) {
            "Cannot format MoneyAmount(${amount.currency.value}) with Currency(${code.value})."
        }
        return amount.formatCanonicalDecimal(decimalScale)
    }

    companion object {
        const val MIN_DECIMAL_SCALE: Int = MoneyAmount.MIN_DECIMAL_SCALE
        const val MAX_DECIMAL_SCALE: Int = MoneyAmount.MAX_DECIMAL_SCALE

        fun create(
            id: CurrencyId,
            code: CurrencyCode,
            name: String,
            symbol: String? = null,
            decimalScale: Int,
            symbolPosition: SymbolPosition = SymbolPosition.BEFORE,
            lifecycle: CurrencyLifecycle = CurrencyLifecycle.ACTIVE,
            sortOrder: Int = 0,
        ): AppResult<Currency> {
            val normalizedName = name.trim()
            if (normalizedName.isEmpty()) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "name",
                        reason = ValidationReason.REQUIRED,
                        message = "Currency name must not be blank.",
                    ),
                )
            }
            if (decimalScale !in MIN_DECIMAL_SCALE..MAX_DECIMAL_SCALE) {
                return AppResult.Failure(
                    AppError.Validation(
                        field = "decimalScale",
                        reason = ValidationReason.OUT_OF_RANGE,
                        message = "Currency decimalScale must be in $MIN_DECIMAL_SCALE..$MAX_DECIMAL_SCALE.",
                    ),
                )
            }
            val normalizedSymbol = symbol?.trim()?.takeIf { it.isNotEmpty() }
            return AppResult.Success(
                Currency(
                    id = id,
                    code = code,
                    name = normalizedName,
                    symbol = normalizedSymbol,
                    decimalScale = decimalScale,
                    symbolPosition = symbolPosition,
                    lifecycle = lifecycle,
                    sortOrder = sortOrder,
                ),
            )
        }
    }
}
