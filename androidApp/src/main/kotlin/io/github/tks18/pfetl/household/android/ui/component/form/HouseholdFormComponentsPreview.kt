package io.github.tks18.pfetl.household.android.ui.component.form

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.tks18.pfetl.household.android.ui.component.HouseholdListRow
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme

@Preview(name = "Form Fields Light", showBackground = true, widthDp = 380)
@Preview(
    name = "Form Fields Dark",
    showBackground = true,
    widthDp = 380,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Preview(name = "Form Fields 200% Font", showBackground = true, widthDp = 380, fontScale = 2.0f)
@Composable
private fun HouseholdFormFieldsPreview() {
    val validNameState = rememberTextFieldState(initialText = "Monthly supplies")
    val errorNameState = rememberTextFieldState(initialText = "")
    val disabledState = rememberTextFieldState(initialText = "Archived value")
    val readOnlyState = rememberTextFieldState(initialText = "Locked reference")
    val moneyState = rememberTextFieldState(initialText = "-1250.50")

    HouseholdTheme(dynamicColor = false) {
        val spacing = HouseholdTheme.spacing
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                HouseholdTextField(
                    state = validNameState,
                    label = "Valid text field",
                    validation = HouseholdFieldValidation.Valid(supportingText = "Helper copy stays calm"),
                    leadingContent = {
                        Icon(imageVector = Icons.Rounded.EditNote, contentDescription = null)
                    },
                )
                HouseholdTextField(
                    state = errorNameState,
                    label = "Error text field",
                    placeholder = "Required value",
                    validation = HouseholdFieldValidation.Error("Enter a label to continue."),
                )
                HouseholdMoneyField(
                    state = moneyState,
                    label = "Signed decimal shell",
                    config = HouseholdMoneyFieldConfig(currencySymbol = "₹", allowSign = true),
                    validation = HouseholdFieldValidation.Valid("Raw decimal text only"),
                )
                HouseholdSelectorField(
                    label = "Selector field",
                    selectedText = "Option A",
                    placeholder = "Choose option",
                    leadingContent = {
                        Icon(imageVector = Icons.Rounded.Tag, contentDescription = null)
                    },
                    validation = HouseholdFieldValidation.Valid("Opens modal sheet"),
                    onOpen = {},
                )
                HouseholdSelectorField(
                    label = "Selector error state",
                    selectedText = null,
                    placeholder = "Choose option",
                    validation = HouseholdFieldValidation.Error("Selection is required."),
                    onOpen = {},
                )
                HouseholdTextField(
                    state = disabledState,
                    label = "Disabled field",
                    enabled = false,
                )
                HouseholdTextField(
                    state = readOnlyState,
                    label = "Read-only field",
                    readOnly = true,
                    validation = HouseholdFieldValidation.Error("Suppressed when read-only"),
                )
            }
        }
    }
}

@Preview(name = "Selection Sheet Light", showBackground = true, widthDp = 380)
@Preview(
    name = "Selection Sheet Dark",
    showBackground = true,
    widthDp = 380,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun HouseholdSelectionSheetContentPreview() {
    HouseholdTheme(dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            HouseholdSelectionSheetContent(
                title = "Choose classification",
                subtitle = "Synthetic modal selection options",
                confirmLabel = "Confirm selection",
                onConfirm = {},
                onDismiss = {},
            ) {
                listOf("Option A", "Option B", "Option C").forEach { option ->
                    HouseholdListRow(
                        headline = option,
                        supportingText = "Synthetic sheet choice",
                        onClick = {},
                    )
                }
            }
        }
    }
}
