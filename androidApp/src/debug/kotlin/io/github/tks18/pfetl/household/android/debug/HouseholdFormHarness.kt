package io.github.tks18.pfetl.household.android.debug

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.component.HouseholdListRow
import io.github.tks18.pfetl.household.android.ui.component.HouseholdScreen
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdFieldValidation
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdMoneyField
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdMoneyFieldConfig
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdSelectionSheet
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdSelectorField
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdTextField
import io.github.tks18.pfetl.household.android.ui.haptics.HapticIntent
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme

private val SYNTHETIC_SELECTOR_OPTIONS = listOf("Option A", "Option B", "Option C", "Option D")

/**
 * Debug-only activity used exclusively for on-device manual QA of form, selector, bottom-sheet,
 * and IME standards without exposing the synthetic harness in production navigation.
 */
class FormHarnessDebugActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        super.onCreate(savedInstanceState)

        setContent {
            HouseholdTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    HouseholdFormHarness(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .systemBarsPadding()
                                .imePadding(),
                    )
                }
            }
        }
    }
}

/**
 * Synthetic form harness verifying focus progression, signed/decimal money entry, modal sheet
 * selection, validation errors, state preservation, and 200% font scaling.
 */
@Composable
internal fun HouseholdFormHarness(
    modifier: Modifier = Modifier,
    moneyConfig: HouseholdMoneyFieldConfig = HouseholdMoneyFieldConfig(allowSign = true),
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val haptics = HouseholdTheme.haptics

    val nameState = rememberTextFieldState()
    val amountState = rememberTextFieldState()
    val notesState = rememberTextFieldState()

    var selectedOption by rememberSaveable { mutableStateOf<String?>(null) }
    var sheetVisible by rememberSaveable { mutableStateOf(false) }
    var validationRequested by rememberSaveable { mutableStateOf(false) }
    var lastSubmitResult by rememberSaveable { mutableStateOf<Boolean?>(null) }

    val nameFocusRequester = remember { FocusRequester() }
    val amountFocusRequester = remember { FocusRequester() }
    val notesFocusRequester = remember { FocusRequester() }

    val nameMissing = nameState.text.isBlank()
    val amountText = amountState.text.toString()
    val amountMissing = amountText.isBlank() || amountText == "-"
    val selectorMissing = selectedOption == null

    val nameValidation =
        if (validationRequested && nameMissing) {
            HouseholdFieldValidation.Error(stringResource(R.string.form_harness_name_error))
        } else {
            HouseholdFieldValidation.Valid(stringResource(R.string.form_harness_name_supporting))
        }
    val amountValidation =
        if (validationRequested && amountMissing) {
            HouseholdFieldValidation.Error(stringResource(R.string.form_harness_amount_error))
        } else {
            HouseholdFieldValidation.Valid(stringResource(R.string.form_harness_amount_supporting))
        }
    val selectorValidation =
        if (validationRequested && selectorMissing) {
            HouseholdFieldValidation.Error(stringResource(R.string.form_harness_selector_error))
        } else {
            HouseholdFieldValidation.Valid(stringResource(R.string.form_harness_selector_supporting))
        }

    HouseholdScreen(
        title = stringResource(R.string.form_harness_title),
        subtitle = stringResource(R.string.form_harness_subtitle),
        modifier = modifier,
    ) {
        HouseholdTextField(
            state = nameState,
            label = stringResource(R.string.form_harness_name_label),
            placeholder = stringResource(R.string.form_harness_name_placeholder),
            validation = nameValidation,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            nextFocusRequester = amountFocusRequester,
            modifier =
                Modifier
                    .focusRequester(nameFocusRequester)
                    .testTag("harness_name_field"),
        )

        HouseholdMoneyField(
            state = amountState,
            label = stringResource(R.string.form_harness_amount_label),
            config = moneyConfig,
            placeholder = stringResource(R.string.form_harness_amount_placeholder),
            validation = amountValidation,
            imeAction = ImeAction.Next,
            nextFocusRequester = notesFocusRequester,
            modifier =
                Modifier
                    .focusRequester(amountFocusRequester)
                    .testTag("harness_amount_field"),
        )

        HouseholdSelectorField(
            label = stringResource(R.string.form_harness_selector_label),
            selectedText = selectedOption,
            placeholder = stringResource(R.string.form_harness_selector_placeholder),
            leadingContent = {
                Icon(imageVector = Icons.Rounded.Tag, contentDescription = null)
            },
            validation = selectorValidation,
            onOpen = { sheetVisible = true },
            modifier = Modifier.testTag("harness_selector_field"),
        )

        HouseholdTextField(
            state = notesState,
            label = stringResource(R.string.form_harness_notes_label),
            placeholder = stringResource(R.string.form_harness_notes_placeholder),
            validation = HouseholdFieldValidation.Valid(stringResource(R.string.form_harness_notes_supporting)),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier =
                Modifier
                    .focusRequester(notesFocusRequester)
                    .testTag("harness_notes_field"),
        )

        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Button(
                onClick = {
                    validationRequested = true
                    val isValid = !nameMissing && !amountMissing && !selectorMissing
                    lastSubmitResult = isValid
                    haptics.perform(
                        if (isValid) HapticIntent.CONFIRMATION else HapticIntent.REJECTION,
                    )
                },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = dimensions.minTouchTarget)
                        .testTag("harness_primary_action"),
            ) {
                Text(text = stringResource(R.string.form_harness_primary_action))
            }

            if (lastSubmitResult != null) {
                val statusText =
                    if (lastSubmitResult == true) {
                        stringResource(R.string.form_harness_status_valid)
                    } else {
                        stringResource(R.string.form_harness_status_invalid)
                    }
                val statusColor =
                    if (lastSubmitResult == true) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                Text(
                    text = statusText,
                    style = HouseholdTheme.typographyRoles.supportingText,
                    color = statusColor,
                    modifier =
                        Modifier
                            .padding(top = spacing.xs)
                            .testTag("harness_submit_status"),
                )
            }
        }
    }

    HouseholdSelectionSheet(
        visible = sheetVisible,
        title = stringResource(R.string.form_harness_sheet_title),
        subtitle = stringResource(R.string.form_harness_sheet_subtitle),
        onDismiss = { sheetVisible = false },
        modifier = Modifier.testTag("harness_selection_sheet"),
    ) {
        SYNTHETIC_SELECTOR_OPTIONS.forEach { option ->
            val isSelected = selectedOption == option
            HouseholdListRow(
                headline = option,
                supportingText =
                    if (isSelected) {
                        stringResource(R.string.form_harness_option_selected)
                    } else {
                        null
                    },
                leadingContent =
                    if (isSelected) {
                        {
                            Icon(imageVector = Icons.Rounded.Check, contentDescription = null)
                        }
                    } else {
                        null
                    },
                onClick = {
                    selectedOption = option
                    sheetVisible = false
                    haptics.perform(HapticIntent.SELECTION)
                },
                modifier = Modifier.testTag("harness_option_$option"),
            )
        }
    }
}

@Preview(name = "Harness Compact Light", showBackground = true, widthDp = 360, heightDp = 640)
@Preview(
    name = "Harness Wide Dark",
    showBackground = true,
    widthDp = 840,
    heightDp = 640,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Preview(name = "Harness 200% Font", showBackground = true, widthDp = 360, fontScale = 2.0f)
@Composable
private fun HouseholdFormHarnessPreview() {
    HouseholdTheme(dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            HouseholdFormHarness()
        }
    }
}
