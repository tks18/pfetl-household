package io.github.tks18.pfetl.household.android.feature.transactions.expense

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.TimePickerDisplayMode
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.accessibility.householdMinimumTouchTarget
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdSelectionSheet
import io.github.tks18.pfetl.household.android.ui.haptics.HapticIntent
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.LocalWallTime
import java.time.Instant
import java.time.ZoneOffset

@Composable
internal fun ExpenseEntryPickers(
    state: ExpenseEntryUiState,
    onAction: (ExpenseEntryAction) -> Unit,
) {
    val dismiss = { onAction(ExpenseEntryAction.DismissPicker) }
    val haptics = HouseholdTheme.haptics
    when (state.picker) {
        ExpenseEntryPicker.ACCOUNT ->
            HouseholdSelectionSheet(
                visible = true,
                title = stringResource(R.string.expense_entry_choose_account),
                onDismiss = dismiss,
            ) {
                state.options?.accounts.orEmpty().forEach { account ->
                    ExpensePickerOption(
                        title = expenseAccountLabel(account),
                        supporting =
                            if (account.includeInTotals) {
                                null
                            } else {
                                stringResource(R.string.expense_entry_excluded_totals)
                            },
                        selected = account.id == state.selectedAccountId,
                        onClick = {
                            haptics.perform(HapticIntent.SELECTION)
                            onAction(ExpenseEntryAction.AccountSelected(account.id))
                        },
                        modifier = Modifier.testTag("expense_account_option_${account.id.value}"),
                    )
                }
            }

        ExpenseEntryPicker.CATEGORY ->
            HouseholdSelectionSheet(
                visible = true,
                title = stringResource(R.string.expense_entry_choose_category),
                onDismiss = dismiss,
            ) {
                state.options?.categories.orEmpty().forEach { category ->
                    ExpensePickerOption(
                        title = category.name,
                        supporting = category.parentName,
                        selected = category.id == state.selectedCategoryId,
                        onClick = {
                            haptics.perform(HapticIntent.SELECTION)
                            onAction(ExpenseEntryAction.CategorySelected(category.id))
                        },
                        modifier = Modifier.testTag("expense_category_option_${category.id.value}"),
                    )
                }
            }

        ExpenseEntryPicker.DATE ->
            ExpenseDateDialog(state.financialDate, dismiss) { date ->
                haptics.perform(HapticIntent.SELECTION)
                onAction(ExpenseEntryAction.DateSelected(date))
            }

        ExpenseEntryPicker.TIME ->
            ExpenseTimeDialog(state.occurredTime, dismiss) { time ->
                haptics.perform(HapticIntent.SELECTION)
                onAction(ExpenseEntryAction.TimeSelected(time))
            }

        null -> Unit
    }
}

@Composable
internal fun expenseCategoryLabel(option: ExpenseCategoryOption): String =
    option.parentName?.let { stringResource(R.string.expense_entry_category_path, it, option.name) } ?: option.name

@Composable
internal fun expenseAccountLabel(option: ExpenseAccountOption): String =
    stringResource(R.string.expense_entry_account_display, option.name, option.currencyCode.value)

@Composable
private fun ExpensePickerOption(
    title: String,
    supporting: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HouseholdTheme.spacing
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .householdMinimumTouchTarget(HouseholdTheme.dimensions.minTouchTarget)
                .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
                .padding(horizontal = spacing.md, vertical = spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = HouseholdTheme.typographyRoles.rowTitle)
            if (supporting != null) {
                Text(
                    text = supporting,
                    style = HouseholdTheme.typographyRoles.supportingText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseDateDialog(
    date: HouseholdDate,
    onDismiss: () -> Unit,
    onSelected: (HouseholdDate) -> Unit,
) {
    val initialMillis =
        date
            .asLocalDate()
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
    val dateState =
        rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
            initialDisplayMode = if (LocalDensity.current.fontScale >= 1.5f) DisplayMode.Input else DisplayMode.Picker,
        )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = dateState.selectedDateMillis != null,
                onClick = {
                    dateState.selectedDateMillis?.let {
                        val selected =
                            Instant
                                .ofEpochMilli(it)
                                .atOffset(ZoneOffset.UTC)
                                .toLocalDate()
                                .asHouseholdDate()
                        onSelected(selected)
                    }
                },
            ) { Text(stringResource(R.string.expense_entry_apply)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.expense_entry_cancel)) }
        },
    ) {
        DatePicker(state = dateState)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseTimeDialog(
    time: LocalWallTime?,
    onDismiss: () -> Unit,
    onSelected: (LocalWallTime) -> Unit,
) {
    val timeState =
        rememberTimePickerState(
            initialHour = time?.hour ?: 9,
            initialMinute = time?.minute ?: 0,
            is24Hour = DateFormat.is24HourFormat(LocalContext.current),
        )
    val density = LocalDensity.current
    val heightPx = LocalWindowInfo.current.containerSize.height
    val heightDp = with(density) { heightPx.toDp() }
    val preferTextEntry = density.fontScale >= 1.5f || heightDp.value < 480f
    var displayMode by rememberSaveable {
        mutableStateOf(if (preferTextEntry) TimePickerDisplayMode.Input else TimePickerDisplayMode.Picker)
    }
    TimePickerDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.expense_entry_time)) },
        modeToggleButton = {
            TimePickerDialogDefaults.DisplayModeToggle(
                onDisplayModeChange = {
                    displayMode =
                        if (displayMode == TimePickerDisplayMode.Picker) {
                            TimePickerDisplayMode.Input
                        } else {
                            TimePickerDisplayMode.Picker
                        }
                },
                displayMode = displayMode,
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSelected(LocalWallTime(hour = timeState.hour, minute = timeState.minute)) },
            ) { Text(stringResource(R.string.expense_entry_apply)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.expense_entry_cancel)) }
        },
    ) {
        if (displayMode == TimePickerDisplayMode.Picker) {
            TimePicker(state = timeState)
        } else {
            TimeInput(state = timeState)
        }
    }
}
