package io.github.tks18.pfetl.household.android.ui.component.form

import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme

/**
 * Canonical PFETL outlined text input built on Material 3's stateful [TextFieldState] API.
 * Enforces unified validation presentation, read-only handling, and explicit IME progression.
 */
@Composable
internal fun HouseholdTextField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    validation: HouseholdFieldValidation = HouseholdFieldValidation.Valid(),
    enabled: Boolean = true,
    readOnly: Boolean = false,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    prefixText: String? = null,
    suffixText: String? = null,
    textStyle: TextStyle? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    nextFocusRequester: FocusRequester? = null,
    clearFocusOnDone: Boolean = true,
    onDone: (() -> Unit)? = null,
    onKeyboardAction: KeyboardActionHandler? = null,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.SingleLine,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
) {
    val dimensions = HouseholdTheme.dimensions
    val typographyRoles = HouseholdTheme.typographyRoles
    val focusManager = LocalFocusManager.current
    val effectiveIsError = validation.resolveIsError(readOnly = readOnly)
    val effectiveErrorMessage = validation.resolveErrorMessage(readOnly = readOnly)
    val supportingMessage = validation.resolveSupportingMessage(readOnly = readOnly)

    val resolvedKeyboardActionHandler =
        onKeyboardAction
            ?: KeyboardActionHandler { performDefaultAction ->
                when (keyboardOptions.imeAction) {
                    ImeAction.Next -> {
                        if (nextFocusRequester != null) {
                            nextFocusRequester.requestFocus()
                        } else {
                            performDefaultAction()
                        }
                    }

                    ImeAction.Done -> {
                        if (clearFocusOnDone) {
                            focusManager.clearFocus()
                        }
                        performDefaultAction()
                        onDone?.invoke()
                    }

                    else -> performDefaultAction()
                }
            }

    OutlinedTextField(
        state = state,
        modifier =
            modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = dimensions.minTouchTarget)
                .semantics {
                    if (effectiveIsError && effectiveErrorMessage != null) {
                        error(effectiveErrorMessage)
                    }
                },
        enabled = enabled,
        readOnly = readOnly,
        textStyle = textStyle ?: MaterialTheme.typography.bodyLarge,
        label = {
            Text(text = label)
        },
        placeholder =
            if (!placeholder.isNullOrBlank()) {
                {
                    Text(
                        text = placeholder,
                        style = typographyRoles.supportingText,
                    )
                }
            } else {
                null
            },
        leadingIcon = leadingContent,
        trailingIcon = trailingContent,
        prefix =
            if (!prefixText.isNullOrBlank()) {
                {
                    Text(
                        text = prefixText,
                        style = textStyle ?: typographyRoles.tabularAmount,
                    )
                }
            } else {
                null
            },
        suffix =
            if (!suffixText.isNullOrBlank()) {
                {
                    Text(
                        text = suffixText,
                        style = typographyRoles.supportingText,
                    )
                }
            } else {
                null
            },
        supportingText =
            if (!supportingMessage.isNullOrBlank()) {
                {
                    Text(
                        text = supportingMessage,
                        style = typographyRoles.caption,
                        modifier =
                            Modifier.semantics {
                                if (effectiveIsError && effectiveErrorMessage != null) {
                                    error(effectiveErrorMessage)
                                }
                            },
                    )
                }
            } else {
                null
            },
        isError = effectiveIsError,
        inputTransformation = inputTransformation,
        outputTransformation = outputTransformation,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = resolvedKeyboardActionHandler,
        lineLimits = lineLimits,
        shape = MaterialTheme.shapes.medium,
    )
}
