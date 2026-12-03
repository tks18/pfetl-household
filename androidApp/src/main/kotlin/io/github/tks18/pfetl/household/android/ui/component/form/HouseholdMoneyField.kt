package io.github.tks18.pfetl.household.android.ui.component.form

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Exposure
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.accessibility.householdMinimumTouchTarget
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Presentation-only configuration for [HouseholdMoneyField].
 * Does not parse into [Double]/[Float] or convert into canonical domain minor units.
 */
@Immutable
data class HouseholdMoneyFieldConfig(
    val decimalSeparator: Char = resolveMoneyDecimalSeparator(),
    val maxFractionDigits: Int = 2,
    val allowSign: Boolean = true,
    val currencySymbol: String? = null,
) {
    init {
        require(maxFractionDigits >= 0) { "maxFractionDigits must be >= 0" }
    }
}

internal fun resolveMoneyDecimalSeparator(locale: Locale = Locale.getDefault()): Char {
    val separator = DecimalFormatSymbols.getInstance(locale).decimalSeparator
    return if (separator == ',' || separator == '.') separator else '.'
}

/**
 * Character-grammar [InputTransformation] for decimal/signed monetary text entry.
 * Preserves natural middle-of-string edits and rejects malformed edits via
 * [TextFieldBuffer.revertAllChanges] without binary floating-point parsing.
 */
internal class MoneyInputTransformation(
    private val decimalSeparator: Char,
    private val maxFractionDigits: Int,
    private val allowSign: Boolean,
) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val raw = asCharSequence().toString()
        if (raw.isEmpty()) {
            return
        }

        val normalized = normalizeAcceptedSeparators(raw = raw, targetSeparator = decimalSeparator)
        if (!isValidMoneyInputGrammar(
                text = normalized,
                decimalSeparator = decimalSeparator,
                maxFractionDigits = maxFractionDigits,
                allowSign = allowSign,
            )
        ) {
            revertAllChanges()
            return
        }

        if (normalized != raw) {
            val savedSelection = selection
            replace(0, length, normalized)
            selection =
                TextRange(
                    start = savedSelection.start.coerceIn(0, length),
                    end = savedSelection.end.coerceIn(0, length),
                )
        }
    }
}

private fun normalizeAcceptedSeparators(
    raw: String,
    targetSeparator: Char,
): String {
    if (targetSeparator != ',' && targetSeparator != '.') {
        return raw
    }
    val alternateSeparator = if (targetSeparator == ',') '.' else ','
    if (alternateSeparator !in raw || targetSeparator in raw) {
        return raw
    }
    return raw.replace(alternateSeparator, targetSeparator)
}

internal fun isValidMoneyInputGrammar(
    text: String,
    decimalSeparator: Char,
    maxFractionDigits: Int,
    allowSign: Boolean,
): Boolean {
    if (text.isEmpty()) {
        return true
    }

    var startIndex = 0
    if (text[0] == '-') {
        if (!allowSign) {
            return false
        }
        startIndex = 1
    }

    var seenSeparator = false
    var fractionDigits = 0
    for (index in startIndex until text.length) {
        val ch = text[index]
        when {
            ch in '0'..'9' -> {
                if (seenSeparator) {
                    fractionDigits += 1
                    if (fractionDigits > maxFractionDigits) {
                        return false
                    }
                }
            }

            ch == decimalSeparator -> {
                if (maxFractionDigits == 0 || seenSeparator) {
                    return false
                }
                seenSeparator = true
            }

            else -> return false
        }
    }
    return true
}

internal fun toggleMoneySign(state: TextFieldState) {
    state.edit {
        val current = asCharSequence().toString()
        val oldSelection = selection
        if (current.startsWith("-")) {
            replace(0, 1, "")
            selection =
                TextRange(
                    start = (oldSelection.start - 1).coerceIn(0, length),
                    end = (oldSelection.end - 1).coerceIn(0, length),
                )
        } else {
            replace(0, 0, "-")
            selection =
                TextRange(
                    start = (oldSelection.start + 1).coerceIn(0, length),
                    end = (oldSelection.end + 1).coerceIn(0, length),
                )
        }
    }
}

/**
 * Interaction shell for numeric/decimal/signed monetary text input.
 * Keeps raw editable text inside [TextFieldState] separate from domain minor-unit conversion.
 */
@Composable
internal fun HouseholdMoneyField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    config: HouseholdMoneyFieldConfig = HouseholdMoneyFieldConfig(),
    placeholder: String? = null,
    validation: HouseholdFieldValidation = HouseholdFieldValidation.Valid(),
    enabled: Boolean = true,
    readOnly: Boolean = false,
    imeAction: ImeAction = ImeAction.Next,
    nextFocusRequester: FocusRequester? = null,
    clearFocusOnDone: Boolean = true,
    onDone: (() -> Unit)? = null,
    onKeyboardAction: KeyboardActionHandler? = null,
    showSignToggle: Boolean = config.allowSign,
) {
    val dimensions = HouseholdTheme.dimensions
    val typographyRoles = HouseholdTheme.typographyRoles
    val inputTransformation =
        remember(config.decimalSeparator, config.maxFractionDigits, config.allowSign) {
            MoneyInputTransformation(
                decimalSeparator = config.decimalSeparator,
                maxFractionDigits = config.maxFractionDigits,
                allowSign = config.allowSign,
            )
        }

    val trailingToggle: (@Composable () -> Unit)? =
        if (showSignToggle && config.allowSign && enabled && !readOnly) {
            {
                val signStateDescription =
                    stringResource(
                        if (state.text.startsWith("-")) {
                            R.string.form_cd_sign_negative
                        } else {
                            R.string.form_cd_sign_positive
                        },
                    )
                IconButton(
                    onClick = { toggleMoneySign(state) },
                    modifier =
                        Modifier
                            .householdMinimumTouchTarget(dimensions.minTouchTarget)
                            .semantics { stateDescription = signStateDescription },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Exposure,
                        contentDescription = stringResource(R.string.form_cd_toggle_sign),
                    )
                }
            }
        } else {
            null
        }

    HouseholdTextField(
        state = state,
        label = label,
        modifier = modifier,
        placeholder = placeholder,
        validation = validation,
        enabled = enabled,
        readOnly = readOnly,
        trailingContent = trailingToggle,
        prefixText = config.currencySymbol,
        textStyle = typographyRoles.tabularAmount,
        keyboardOptions =
            KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = imeAction,
            ),
        nextFocusRequester = nextFocusRequester,
        clearFocusOnDone = clearFocusOnDone,
        onDone = onDone,
        onKeyboardAction = onKeyboardAction,
        lineLimits = TextFieldLineLimits.SingleLine,
        inputTransformation = inputTransformation,
    )
}
