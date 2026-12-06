package io.github.tks18.pfetl.household.android.feature.transactions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.accessibility.householdMinimumTouchTarget
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdFieldValidation
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdMoneyField
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdMoneyFieldConfig
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdSelectionSheet
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdSelectorField
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdTextField
import io.github.tks18.pfetl.household.android.ui.haptics.HapticIntent
import io.github.tks18.pfetl.household.android.ui.presentation.CurrencyPresentationDescriptor
import io.github.tks18.pfetl.household.android.ui.presentation.ExactMoneyInputParser
import io.github.tks18.pfetl.household.android.ui.presentation.ExactMoneyParseResult
import io.github.tks18.pfetl.household.android.ui.presentation.MoneyParseErrorReason
import io.github.tks18.pfetl.household.android.ui.presentation.MoneyTextFormatter
import io.github.tks18.pfetl.household.android.ui.presentation.RateTextFormatter
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.transactions.application.CategorizedAmountSpec
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import kotlinx.coroutines.flow.distinctUntilChanged

@Immutable
internal data class TransactionCurrencyOption(
    val id: CurrencyId,
    val code: CurrencyCode,
    val name: String,
    val symbol: String?,
    val decimalScale: Int,
)

internal fun Currency.toTransactionCurrencyOption(): TransactionCurrencyOption =
    TransactionCurrencyOption(
        id = id,
        code = code,
        name = name,
        symbol = symbol,
        decimalScale = decimalScale,
    )

internal fun List<Currency>.toTransactionCurrencyOptions(): List<TransactionCurrencyOption> =
    asSequence()
        .filter { it.isActive }
        .sortedWith(compareBy<Currency> { it.sortOrder }.thenBy { it.code.value })
        .map { it.toTransactionCurrencyOption() }
        .toList()

internal enum class TransactionFxInputMode {
    SETTLED_AMOUNT,
    EXCHANGE_RATE,
}

internal sealed interface TransactionFxSettledError {
    data object Required : TransactionFxSettledError

    data object InvalidFormat : TransactionFxSettledError

    data object ZeroNotAllowed : TransactionFxSettledError

    data class TooManyDecimals(
        val maxFractionDigits: Int,
        val currencyCode: CurrencyCode,
    ) : TransactionFxSettledError

    data object Overflow : TransactionFxSettledError

    data object SignMismatch : TransactionFxSettledError

    data object RateDerivationFailed : TransactionFxSettledError

    data class ApplicationMessage(
        val message: String,
    ) : TransactionFxSettledError
}

internal sealed interface TransactionFxRateError {
    data object Required : TransactionFxRateError

    data object InvalidFormat : TransactionFxRateError

    data object MustBePositive : TransactionFxRateError

    data object TooManyDecimals : TransactionFxRateError

    data object Overflow : TransactionFxRateError

    data object RoundsToZero : TransactionFxRateError

    data object ConversionOverflow : TransactionFxRateError

    data class ApplicationMessage(
        val message: String,
    ) : TransactionFxRateError
}

internal sealed interface TransactionFxPreview {
    data object AwaitingInput : TransactionFxPreview

    data object SignMismatch : TransactionFxPreview

    data object RoundsToZero : TransactionFxPreview

    data object ConversionOverflow : TransactionFxPreview

    data class SettledAmountReady(
        val foreignAmount: MoneyAmount,
        val accountAmount: MoneyAmount,
        val derivedRate: ExactRate,
    ) : TransactionFxPreview

    data class ExchangeRateReady(
        val foreignAmount: MoneyAmount,
        val accountAmount: MoneyAmount,
        val rate: ExactRate,
        val roundingDeltaMinor: Long,
    ) : TransactionFxPreview
}

internal sealed interface TransactionFxResolution {
    data class Resolved(
        val spec: CategorizedAmountSpec,
    ) : TransactionFxResolution

    data class Invalid(
        val settledError: TransactionFxSettledError? = null,
        val rateError: TransactionFxRateError? = null,
    ) : TransactionFxResolution
}

internal object TransactionForeignExchangeEvaluator {
    fun normalizeRateText(rawText: String): String = rawText.trim().replace(',', '.')

    fun parseRate(rawText: String): Pair<ExactRate?, TransactionFxRateError?> {
        val normalized = normalizeRateText(rawText)
        if (normalized.isEmpty()) {
            return null to TransactionFxRateError.Required
        }
        return when (val parsed = ExactRate.parse(normalized)) {
            is AppResult.Success -> parsed.value to null
            is AppResult.Failure -> {
                val error = parsed.error as? AppError.Validation
                val mapped =
                    when {
                        error == null -> TransactionFxRateError.InvalidFormat
                        error.reason == ValidationReason.REQUIRED -> TransactionFxRateError.Required
                        error.reason == ValidationReason.OUT_OF_RANGE &&
                            error.message.contains("scale", ignoreCase = true) ->
                            TransactionFxRateError.TooManyDecimals

                        error.reason == ValidationReason.OUT_OF_RANGE &&
                            error.message.contains("greater than zero", ignoreCase = true) ->
                            TransactionFxRateError.MustBePositive

                        error.reason == ValidationReason.OUT_OF_RANGE -> TransactionFxRateError.Overflow
                        else -> TransactionFxRateError.InvalidFormat
                    }
                null to mapped
            }
        }
    }

    fun resolveCrossCurrency(
        foreignAmount: MoneyAmount?,
        foreignScale: Int,
        accountCurrencyCode: CurrencyCode,
        accountCurrencySymbol: String?,
        accountScale: Int,
        fxInputMode: TransactionFxInputMode,
        settledAmountText: String,
        exchangeRateText: String,
    ): TransactionFxResolution =
        when (fxInputMode) {
            TransactionFxInputMode.SETTLED_AMOUNT -> {
                when (
                    val parsedSettled =
                        ExactMoneyInputParser.parseNonZero(
                            rawText = settledAmountText,
                            currencyCode = accountCurrencyCode,
                            decimalScale = accountScale,
                        )
                ) {
                    is ExactMoneyParseResult.Invalid -> {
                        val settledError =
                            when (parsedSettled.reason) {
                                MoneyParseErrorReason.BLANK -> TransactionFxSettledError.Required
                                MoneyParseErrorReason.INVALID_FORMAT -> TransactionFxSettledError.InvalidFormat
                                MoneyParseErrorReason.ZERO_NOT_ALLOWED -> TransactionFxSettledError.ZeroNotAllowed
                                MoneyParseErrorReason.TOO_MANY_DECIMAL_PLACES ->
                                    TransactionFxSettledError.TooManyDecimals(
                                        maxFractionDigits = accountScale,
                                        currencyCode = accountCurrencyCode,
                                    )

                                MoneyParseErrorReason.OVERFLOW -> TransactionFxSettledError.Overflow
                            }
                        TransactionFxResolution.Invalid(settledError = settledError)
                    }

                    is ExactMoneyParseResult.Success -> {
                        val settled = parsedSettled.amount
                        if (foreignAmount == null) {
                            TransactionFxResolution.Invalid()
                        } else if (!shareSameSign(foreignAmount.minorUnits, settled.minorUnits)) {
                            TransactionFxResolution.Invalid(settledError = TransactionFxSettledError.SignMismatch)
                        } else {
                            try {
                                ExactRate.deriveFromSignedSameSignAmounts(
                                    sourceMinorUnits = foreignAmount.minorUnits,
                                    sourceScale = foreignScale,
                                    destinationMinorUnits = settled.minorUnits,
                                    destinationScale = accountScale,
                                    roundingMode = CategorizedAmountSpec.DEFAULT_CATEGORIZED_ROUNDING_MODE,
                                )
                                TransactionFxResolution.Resolved(
                                    CategorizedAmountSpec.ForeignCurrencyAmounts(
                                        foreignAmount = foreignAmount,
                                        accountAmount = settled,
                                    ),
                                )
                            } catch (_: ArithmeticException) {
                                TransactionFxResolution.Invalid(
                                    settledError = TransactionFxSettledError.RateDerivationFailed,
                                )
                            }
                        }
                    }
                }
            }

            TransactionFxInputMode.EXCHANGE_RATE -> {
                val (parsedRate, rateError) = parseRate(exchangeRateText)
                if (parsedRate == null) {
                    TransactionFxResolution.Invalid(rateError = rateError ?: TransactionFxRateError.InvalidFormat)
                } else if (foreignAmount == null) {
                    TransactionFxResolution.Invalid()
                } else {
                    try {
                        val conversion =
                            parsedRate.convertMinorUnitsDirect(
                                amountMinorUnits = foreignAmount.minorUnits,
                                sourceScale = foreignScale,
                                targetScale = accountScale,
                                roundingMode = CategorizedAmountSpec.DEFAULT_CATEGORIZED_ROUNDING_MODE,
                            )
                        if (conversion.targetMinorUnits == 0L || conversion.targetMinorUnits == Long.MIN_VALUE) {
                            TransactionFxResolution.Invalid(
                                rateError =
                                    if (conversion.targetMinorUnits == 0L) {
                                        TransactionFxRateError.RoundsToZero
                                    } else {
                                        TransactionFxRateError.ConversionOverflow
                                    },
                            )
                        } else {
                            TransactionFxResolution.Resolved(
                                CategorizedAmountSpec.ForeignCurrencyByRate(
                                    foreignAmount = foreignAmount,
                                    accountCurrency = accountCurrencyCode,
                                    rate = parsedRate,
                                ),
                            )
                        }
                    } catch (_: ArithmeticException) {
                        TransactionFxResolution.Invalid(rateError = TransactionFxRateError.ConversionOverflow)
                    }
                }
            }
        }

    fun evaluatePreview(
        foreignAmountText: String,
        foreignCurrency: TransactionCurrencyOption,
        accountCurrencyCode: CurrencyCode,
        accountScale: Int,
        fxInputMode: TransactionFxInputMode,
        settledAmountText: String,
        exchangeRateText: String,
    ): TransactionFxPreview {
        val foreignParsed =
            ExactMoneyInputParser.parseNonZero(
                rawText = foreignAmountText,
                currencyCode = foreignCurrency.code,
                decimalScale = foreignCurrency.decimalScale,
            ) as? ExactMoneyParseResult.Success
                ?: return TransactionFxPreview.AwaitingInput
        val foreign = foreignParsed.amount

        return when (fxInputMode) {
            TransactionFxInputMode.SETTLED_AMOUNT -> {
                val settledParsed =
                    ExactMoneyInputParser.parseNonZero(
                        rawText = settledAmountText,
                        currencyCode = accountCurrencyCode,
                        decimalScale = accountScale,
                    ) as? ExactMoneyParseResult.Success
                        ?: return TransactionFxPreview.AwaitingInput
                val settled = settledParsed.amount
                if (!shareSameSign(foreign.minorUnits, settled.minorUnits)) {
                    return TransactionFxPreview.SignMismatch
                }
                val rate =
                    try {
                        ExactRate.deriveFromSignedSameSignAmounts(
                            sourceMinorUnits = foreign.minorUnits,
                            sourceScale = foreignCurrency.decimalScale,
                            destinationMinorUnits = settled.minorUnits,
                            destinationScale = accountScale,
                            roundingMode = CategorizedAmountSpec.DEFAULT_CATEGORIZED_ROUNDING_MODE,
                        )
                    } catch (_: ArithmeticException) {
                        return TransactionFxPreview.ConversionOverflow
                    }
                TransactionFxPreview.SettledAmountReady(
                    foreignAmount = foreign,
                    accountAmount = settled,
                    derivedRate = rate,
                )
            }

            TransactionFxInputMode.EXCHANGE_RATE -> {
                val (rate, _) = parseRate(exchangeRateText)
                if (rate == null) {
                    return TransactionFxPreview.AwaitingInput
                }
                val conversion =
                    try {
                        rate.convertMinorUnitsDirect(
                            amountMinorUnits = foreign.minorUnits,
                            sourceScale = foreignCurrency.decimalScale,
                            targetScale = accountScale,
                            roundingMode = CategorizedAmountSpec.DEFAULT_CATEGORIZED_ROUNDING_MODE,
                        )
                    } catch (_: ArithmeticException) {
                        return TransactionFxPreview.ConversionOverflow
                    }
                if (conversion.targetMinorUnits == 0L) {
                    return TransactionFxPreview.RoundsToZero
                }
                if (conversion.targetMinorUnits == Long.MIN_VALUE) {
                    return TransactionFxPreview.ConversionOverflow
                }
                TransactionFxPreview.ExchangeRateReady(
                    foreignAmount = foreign,
                    accountAmount = MoneyAmount(conversion.targetMinorUnits, accountCurrencyCode),
                    rate = rate,
                    roundingDeltaMinor = conversion.roundingDeltaMinor,
                )
            }
        }
    }

    private fun shareSameSign(
        first: Long,
        second: Long,
    ): Boolean = (first > 0L && second > 0L) || (first < 0L && second < 0L)
}

internal class RateInputTransformation : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val raw = asCharSequence().toString()
        if (raw.isEmpty()) {
            return
        }
        val normalized = raw.replace(',', '.')
        if (!isValidRateGrammar(normalized)) {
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

    private fun isValidRateGrammar(text: String): Boolean {
        var seenDot = false
        var fractionDigits = 0
        for (ch in text) {
            when {
                ch in '0'..'9' -> {
                    if (seenDot) {
                        fractionDigits += 1
                        if (fractionDigits > ExactRate.MAX_SCALE) {
                            return false
                        }
                    }
                }

                ch == '.' -> {
                    if (seenDot) {
                        return false
                    }
                    seenDot = true
                }

                else -> return false
            }
        }
        return true
    }
}

@Composable
internal fun rememberSyncedTextFieldState(
    value: String,
    resetKey: Any? = Unit,
    onValueChanged: (String) -> Unit,
): TextFieldState {
    val fieldState = remember(resetKey) { TextFieldState(initialText = value) }
    val recentEmissions = remember(resetKey) { mutableStateListOf<String>() }
    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onValueChanged)

    LaunchedEffect(fieldState) {
        snapshotFlow { fieldState.text.toString() }
            .distinctUntilChanged()
            .collect { current ->
                if (current != latestValue) {
                    if (recentEmissions.size >= MAX_SYNC_EMISSIONS) {
                        recentEmissions.removeAt(0)
                    }
                    recentEmissions.add(current)
                    latestOnChange(current)
                }
            }
    }

    LaunchedEffect(value, fieldState) {
        val echoIndex = recentEmissions.indexOf(value)
        if (echoIndex >= 0) {
            repeat(echoIndex + 1) {
                recentEmissions.removeAt(0)
            }
        } else if (fieldState.text.toString() != value) {
            fieldState.setTextAndPlaceCursorAtEnd(value)
        }
    }

    return fieldState
}

@Composable
internal fun TransactionCurrencySelectorField(
    selectedCurrency: TransactionCurrencyOption?,
    accountCurrencyCode: CurrencyCode?,
    errorMessage: String?,
    enabled: Boolean,
    tag: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isCrossCurrency =
        selectedCurrency != null &&
            accountCurrencyCode != null &&
            selectedCurrency.code != accountCurrencyCode

    val selectedLabel =
        selectedCurrency?.let { currency ->
            val symbol = currency.symbol?.trim()?.takeIf { it.isNotEmpty() }
            if (symbol != null) {
                stringResource(
                    R.string.transaction_entry_currency_display_with_symbol,
                    currency.code.value,
                    currency.name,
                    symbol,
                )
            } else {
                stringResource(
                    R.string.transaction_entry_currency_display_no_symbol,
                    currency.code.value,
                    currency.name,
                )
            }
        }

    val validation =
        when {
            errorMessage != null -> HouseholdFieldValidation.Error(errorMessage)
            isCrossCurrency ->
                HouseholdFieldValidation.Valid(
                    stringResource(R.string.transaction_entry_fx_settles_in, accountCurrencyCode!!.value),
                )

            else -> HouseholdFieldValidation.Valid()
        }

    HouseholdSelectorField(
        label = stringResource(R.string.transaction_entry_currency_label),
        selectedText = selectedLabel,
        placeholder = stringResource(R.string.transaction_entry_currency_placeholder),
        onOpen = onOpen,
        compact = true,
        leadingContent = {
            Icon(
                imageVector = Icons.Rounded.CurrencyExchange,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        validation = validation,
        enabled = enabled,
        modifier = modifier.testTag("${tag}_currency_selector"),
    )
}

@Composable
internal fun TransactionCurrencySelectionSheet(
    visible: Boolean,
    currencies: List<TransactionCurrencyOption>,
    selectedCurrencyCode: CurrencyCode?,
    accountCurrencyCode: CurrencyCode?,
    tag: String,
    onSelect: (CurrencyCode) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = HouseholdTheme.haptics
    HouseholdSelectionSheet(
        visible = visible,
        title = stringResource(R.string.transaction_entry_currency_sheet_title),
        subtitle = stringResource(R.string.transaction_entry_currency_sheet_subtitle),
        onDismiss = onDismiss,
    ) {
        currencies.forEach { currency ->
            val symbol = currency.symbol?.trim()?.takeIf { it.isNotEmpty() }
            val title =
                if (symbol != null) {
                    stringResource(
                        R.string.transaction_entry_currency_display_with_symbol,
                        currency.code.value,
                        currency.name,
                        symbol,
                    )
                } else {
                    stringResource(
                        R.string.transaction_entry_currency_display_no_symbol,
                        currency.code.value,
                        currency.name,
                    )
                }
            val supporting =
                if (accountCurrencyCode != null && currency.code == accountCurrencyCode) {
                    stringResource(R.string.transaction_entry_currency_account_default)
                } else {
                    null
                }
            TransactionPickerOption(
                title = title,
                supporting = supporting,
                selected = currency.code == selectedCurrencyCode,
                onClick = {
                    haptics.perform(HapticIntent.SELECTION)
                    onSelect(currency.code)
                },
                modifier = Modifier.testTag("${tag}_currency_option_${currency.code.value}"),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TransactionForeignExchangeCard(
    tag: String,
    foreignAmountText: String,
    foreignCurrency: TransactionCurrencyOption,
    accountCurrencyCode: CurrencyCode,
    accountCurrencySymbol: String?,
    accountDecimalScale: Int,
    fxInputMode: TransactionFxInputMode,
    settledAmountText: String,
    exchangeRateText: String,
    settledError: TransactionFxSettledError?,
    rateError: TransactionFxRateError?,
    enabled: Boolean,
    resetKey: Any? = Unit,
    onModeSelected: (TransactionFxInputMode) -> Unit,
    onSettledAmountChanged: (String) -> Unit,
    onExchangeRateChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val typographyRoles = HouseholdTheme.typographyRoles
    val haptics = HouseholdTheme.haptics

    val settledFieldState =
        rememberSyncedTextFieldState(
            value = settledAmountText,
            resetKey = resetKey,
            onValueChanged = onSettledAmountChanged,
        )
    val rateFieldState =
        rememberSyncedTextFieldState(
            value = exchangeRateText,
            resetKey = resetKey,
            onValueChanged = onExchangeRateChanged,
        )
    val rateInputTransformation = remember { RateInputTransformation() }

    val preview =
        remember(
            foreignAmountText,
            foreignCurrency,
            accountCurrencyCode,
            accountDecimalScale,
            fxInputMode,
            settledAmountText,
            exchangeRateText,
        ) {
            TransactionForeignExchangeEvaluator.evaluatePreview(
                foreignAmountText = foreignAmountText,
                foreignCurrency = foreignCurrency,
                accountCurrencyCode = accountCurrencyCode,
                accountScale = accountDecimalScale,
                fxInputMode = fxInputMode,
                settledAmountText = settledAmountText,
                exchangeRateText = exchangeRateText,
            )
        }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(width = 1.dp, color = MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth().testTag("${tag}_fx_card"),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CurrencyExchange,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.transaction_entry_fx_title),
                        style = typographyRoles.rowTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Text(
                        text =
                            stringResource(
                                R.string.transaction_entry_fx_pair_badge,
                                foreignCurrency.code.value,
                                accountCurrencyCode.value,
                            ),
                        style = typographyRoles.caption,
                        modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
                    )
                }
            }

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth().testTag("${tag}_fx_mode_row"),
            ) {
                TransactionFxInputMode.entries.forEachIndexed { index, mode ->
                    val label =
                        when (mode) {
                            TransactionFxInputMode.SETTLED_AMOUNT ->
                                stringResource(R.string.transaction_entry_fx_mode_settled)

                            TransactionFxInputMode.EXCHANGE_RATE ->
                                stringResource(R.string.transaction_entry_fx_mode_rate)
                        }
                    val modeTag =
                        when (mode) {
                            TransactionFxInputMode.SETTLED_AMOUNT -> "${tag}_fx_mode_settled"
                            TransactionFxInputMode.EXCHANGE_RATE -> "${tag}_fx_mode_rate"
                        }
                    SegmentedButton(
                        selected = fxInputMode == mode,
                        onClick = {
                            if (fxInputMode != mode) {
                                haptics.perform(HapticIntent.SELECTION)
                                onModeSelected(mode)
                            }
                        },
                        enabled = enabled,
                        shape =
                            SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = TransactionFxInputMode.entries.size,
                            ),
                        modifier =
                            Modifier
                                .weight(1f)
                                .householdMinimumTouchTarget(dimensions.minTouchTarget)
                                .testTag(modeTag),
                    ) {
                        Text(
                            text = label,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            when (fxInputMode) {
                TransactionFxInputMode.SETTLED_AMOUNT -> {
                    val settledPlaceholder =
                        if (accountDecimalScale <= 0) "0" else "0." + "0".repeat(accountDecimalScale)
                    HouseholdMoneyField(
                        state = settledFieldState,
                        label =
                            stringResource(
                                R.string.transaction_entry_fx_settled_label,
                                accountCurrencyCode.value,
                            ),
                        placeholder = settledPlaceholder,
                        config =
                            HouseholdMoneyFieldConfig(
                                maxFractionDigits = accountDecimalScale,
                                allowSign = true,
                                currencySymbol = accountCurrencySymbol ?: accountCurrencyCode.value,
                            ),
                        validation = resolveSettledValidation(settledError),
                        enabled = enabled,
                        imeAction = ImeAction.Done,
                        modifier = Modifier.testTag("${tag}_fx_settled_field"),
                    )
                }

                TransactionFxInputMode.EXCHANGE_RATE -> {
                    HouseholdTextField(
                        state = rateFieldState,
                        label = stringResource(R.string.transaction_entry_fx_rate_label),
                        placeholder = "1.00",
                        prefixText =
                            stringResource(
                                R.string.transaction_entry_fx_rate_prefix,
                                foreignCurrency.code.value,
                            ),
                        suffixText = accountCurrencyCode.value,
                        textStyle = typographyRoles.tabularAmount,
                        validation = resolveRateValidation(rateError),
                        enabled = enabled,
                        keyboardOptions =
                            KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done,
                            ),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        inputTransformation = rateInputTransformation,
                        modifier = Modifier.testTag("${tag}_fx_rate_field"),
                    )
                }
            }

            TransactionFxPreviewBanner(
                tag = tag,
                preview = preview,
                foreignCurrency = foreignCurrency,
                accountCurrencyCode = accountCurrencyCode,
                accountCurrencySymbol = accountCurrencySymbol,
                accountDecimalScale = accountDecimalScale,
            )
        }
    }
}

@Composable
private fun TransactionFxPreviewBanner(
    tag: String,
    preview: TransactionFxPreview,
    foreignCurrency: TransactionCurrencyOption,
    accountCurrencyCode: CurrencyCode,
    accountCurrencySymbol: String?,
    accountDecimalScale: Int,
) {
    val spacing = HouseholdTheme.spacing
    val typographyRoles = HouseholdTheme.typographyRoles
    val foreignDescriptor =
        remember(foreignCurrency) {
            CurrencyPresentationDescriptor(
                code = foreignCurrency.code,
                decimalPlaces = foreignCurrency.decimalScale,
                symbol = foreignCurrency.symbol,
            )
        }
    val accountDescriptor =
        remember(accountCurrencyCode, accountDecimalScale, accountCurrencySymbol) {
            CurrencyPresentationDescriptor(
                code = accountCurrencyCode,
                decimalPlaces = accountDecimalScale,
                symbol = accountCurrencySymbol,
            )
        }

    val (primaryText, secondaryText, accessibilityText) =
        when (preview) {
            TransactionFxPreview.AwaitingInput ->
                Triple(
                    stringResource(
                        R.string.transaction_entry_fx_awaiting_title,
                        foreignCurrency.code.value,
                        accountCurrencyCode.value,
                    ),
                    stringResource(R.string.transaction_entry_fx_awaiting_body),
                    stringResource(
                        R.string.transaction_entry_fx_awaiting_title,
                        foreignCurrency.code.value,
                        accountCurrencyCode.value,
                    ),
                )

            TransactionFxPreview.SignMismatch ->
                Triple(
                    stringResource(R.string.transaction_entry_fx_settled_error_sign_mismatch),
                    null,
                    stringResource(R.string.transaction_entry_fx_settled_error_sign_mismatch),
                )

            TransactionFxPreview.RoundsToZero ->
                Triple(
                    stringResource(
                        R.string.transaction_entry_fx_rate_error_rounds_to_zero,
                        accountCurrencyCode.value,
                    ),
                    null,
                    stringResource(
                        R.string.transaction_entry_fx_rate_error_rounds_to_zero,
                        accountCurrencyCode.value,
                    ),
                )

            TransactionFxPreview.ConversionOverflow ->
                Triple(
                    stringResource(R.string.transaction_entry_fx_rate_error_conversion_overflow),
                    null,
                    stringResource(R.string.transaction_entry_fx_rate_error_conversion_overflow),
                )

            is TransactionFxPreview.SettledAmountReady -> {
                val formattedRate =
                    RateTextFormatter.format(
                        rate = preview.derivedRate,
                        baseCurrency = foreignCurrency.code,
                        quoteCurrency = accountCurrencyCode,
                        trimTrailingZeros = true,
                    )
                val formattedForeign =
                    MoneyTextFormatter.format(preview.foreignAmount, foreignDescriptor)
                val formattedAccount =
                    MoneyTextFormatter.format(preview.accountAmount, accountDescriptor)
                val primary =
                    stringResource(R.string.transaction_entry_fx_preview_rate, formattedRate.displayText)
                val secondary =
                    stringResource(
                        R.string.transaction_entry_fx_preview_provenance,
                        formattedAccount.displayText,
                        formattedForeign.displayText,
                    )
                val a11y =
                    stringResource(R.string.transaction_entry_fx_preview_rate, formattedRate.accessibilityText) +
                        ". " +
                        stringResource(
                            R.string.transaction_entry_fx_preview_provenance,
                            formattedAccount.accessibilityText,
                            formattedForeign.accessibilityText,
                        )
                Triple(primary, secondary, a11y)
            }

            is TransactionFxPreview.ExchangeRateReady -> {
                val formattedForeign =
                    MoneyTextFormatter.format(preview.foreignAmount, foreignDescriptor)
                val formattedAccount =
                    MoneyTextFormatter.format(preview.accountAmount, accountDescriptor)
                val primary =
                    stringResource(
                        R.string.transaction_entry_fx_preview_settled,
                        accountCurrencyCode.value,
                        formattedAccount.displayText,
                    )
                val secondary =
                    if (preview.roundingDeltaMinor != 0L) {
                        stringResource(
                            R.string.transaction_entry_fx_preview_rounded,
                            formattedForeign.displayText,
                        )
                    } else {
                        stringResource(
                            R.string.transaction_entry_fx_preview_exact,
                            formattedForeign.displayText,
                        )
                    }
                val a11y =
                    stringResource(
                        R.string.transaction_entry_fx_preview_settled,
                        accountCurrencyCode.value,
                        formattedAccount.accessibilityText,
                    ) + ". " + secondary
                Triple(primary, secondary, a11y)
            }
        }

    val isWarning =
        preview is TransactionFxPreview.SignMismatch ||
            preview is TransactionFxPreview.RoundsToZero ||
            preview is TransactionFxPreview.ConversionOverflow

    AnimatedVisibility(visible = true) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color =
                if (isWarning) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
            contentColor =
                if (isWarning) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag("${tag}_fx_preview")
                    .semantics(mergeDescendants = true) {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = accessibilityText
                    },
        ) {
            Column(
                modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = primaryText,
                    style = typographyRoles.supportingText,
                )
                if (secondaryText != null) {
                    Text(
                        text = secondaryText,
                        style = typographyRoles.caption,
                        color =
                            if (isWarning) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun resolveSettledValidation(error: TransactionFxSettledError?): HouseholdFieldValidation =
    when (error) {
        null -> HouseholdFieldValidation.Valid()
        TransactionFxSettledError.Required ->
            HouseholdFieldValidation.Error(stringResource(R.string.transaction_entry_fx_settled_error_required))

        TransactionFxSettledError.InvalidFormat ->
            HouseholdFieldValidation.Error(stringResource(R.string.transaction_entry_fx_settled_error_format))

        TransactionFxSettledError.ZeroNotAllowed ->
            HouseholdFieldValidation.Error(stringResource(R.string.transaction_entry_fx_settled_error_zero))

        is TransactionFxSettledError.TooManyDecimals ->
            HouseholdFieldValidation.Error(
                if (error.maxFractionDigits == 0) {
                    stringResource(
                        R.string.income_entry_amount_error_decimals_no_fraction,
                        error.currencyCode.value,
                    )
                } else {
                    stringResource(
                        R.string.income_entry_amount_error_decimals,
                        error.maxFractionDigits,
                        error.currencyCode.value,
                    )
                },
            )

        TransactionFxSettledError.Overflow ->
            HouseholdFieldValidation.Error(stringResource(R.string.transaction_entry_fx_settled_error_overflow))

        TransactionFxSettledError.SignMismatch ->
            HouseholdFieldValidation.Error(
                stringResource(R.string.transaction_entry_fx_settled_error_sign_mismatch),
            )

        TransactionFxSettledError.RateDerivationFailed ->
            HouseholdFieldValidation.Error(stringResource(R.string.transaction_entry_fx_settled_error_rate_failed))

        is TransactionFxSettledError.ApplicationMessage ->
            HouseholdFieldValidation.Error(error.message)
    }

@Composable
private fun resolveRateValidation(error: TransactionFxRateError?): HouseholdFieldValidation =
    when (error) {
        null -> HouseholdFieldValidation.Valid()
        TransactionFxRateError.Required ->
            HouseholdFieldValidation.Error(stringResource(R.string.transaction_entry_fx_rate_error_required))

        TransactionFxRateError.InvalidFormat ->
            HouseholdFieldValidation.Error(stringResource(R.string.transaction_entry_fx_rate_error_format))

        TransactionFxRateError.MustBePositive ->
            HouseholdFieldValidation.Error(stringResource(R.string.transaction_entry_fx_rate_error_positive))

        TransactionFxRateError.TooManyDecimals ->
            HouseholdFieldValidation.Error(
                stringResource(R.string.transaction_entry_fx_rate_error_scale, ExactRate.MAX_SCALE),
            )

        TransactionFxRateError.Overflow ->
            HouseholdFieldValidation.Error(stringResource(R.string.transaction_entry_fx_rate_error_overflow))

        TransactionFxRateError.RoundsToZero ->
            HouseholdFieldValidation.Error(stringResource(R.string.transaction_entry_fx_rate_error_generic_zero))

        TransactionFxRateError.ConversionOverflow ->
            HouseholdFieldValidation.Error(
                stringResource(R.string.transaction_entry_fx_rate_error_conversion_overflow),
            )

        is TransactionFxRateError.ApplicationMessage ->
            HouseholdFieldValidation.Error(error.message)
    }

private const val MAX_SYNC_EMISSIONS: Int = 16
