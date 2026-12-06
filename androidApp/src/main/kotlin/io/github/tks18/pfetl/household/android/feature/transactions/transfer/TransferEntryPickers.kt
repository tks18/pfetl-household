package io.github.tks18.pfetl.household.android.feature.transactions.transfer

import android.text.format.DateFormat
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionPickerOption
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdSelectionSheet
import io.github.tks18.pfetl.household.android.ui.haptics.HapticIntent
import io.github.tks18.pfetl.household.android.ui.presentation.CurrencyPresentationDescriptor
import io.github.tks18.pfetl.household.android.ui.presentation.MoneyTextFormatter
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.LocalWallTime
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
internal fun TransferEntryPickers(
    state: TransferEntryUiState,
    onAction: (TransferEntryAction) -> Unit,
) {
    val dismiss = { onAction(TransferEntryAction.DismissPicker) }
    val haptics = HouseholdTheme.haptics
    when (state.picker) {
        TransferEntryPicker.SOURCE_ACCOUNT ->
            HouseholdSelectionSheet(
                visible = true,
                title = stringResource(R.string.transfer_entry_source_sheet_title),
                subtitle = stringResource(R.string.transfer_entry_source_sheet_subtitle),
                onDismiss = dismiss,
            ) {
                state.options?.accounts.orEmpty().forEach { account ->
                    TransferAccountPickerOption(
                        account = account,
                        selected = account.id == state.selectedSourceAccountId,
                        tagPrefix = "transfer_source_account_option",
                        onClick = {
                            haptics.perform(HapticIntent.SELECTION)
                            onAction(TransferEntryAction.SourceAccountSelected(account.id))
                        },
                    )
                }
            }

        TransferEntryPicker.DESTINATION_ACCOUNT ->
            HouseholdSelectionSheet(
                visible = true,
                title = stringResource(R.string.transfer_entry_destination_sheet_title),
                subtitle = stringResource(R.string.transfer_entry_destination_sheet_subtitle),
                onDismiss = dismiss,
            ) {
                val candidates = state.destinationCandidates
                if (candidates.isEmpty()) {
                    Text(
                        text = stringResource(R.string.transfer_entry_destination_sheet_empty),
                        style = HouseholdTheme.typographyRoles.supportingText,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = HouseholdTheme.spacing.md),
                    )
                } else {
                    candidates.forEach { account ->
                        TransferAccountPickerOption(
                            account = account,
                            selected = account.id == state.selectedDestinationAccountId,
                            tagPrefix = "transfer_destination_account_option",
                            onClick = {
                                haptics.perform(HapticIntent.SELECTION)
                                onAction(TransferEntryAction.DestinationAccountSelected(account.id))
                            },
                        )
                    }
                }
            }

        TransferEntryPicker.DATE ->
            TransferDateDialog(state.financialDate, dismiss) { date ->
                haptics.perform(HapticIntent.SELECTION)
                onAction(TransferEntryAction.DateSelected(date))
            }

        TransferEntryPicker.TIME ->
            TransferTimeDialog(state.occurredTime, dismiss) { time ->
                haptics.perform(HapticIntent.SELECTION)
                onAction(TransferEntryAction.TimeSelected(time))
            }

        null -> Unit
    }
}

@Composable
private fun TransferAccountPickerOption(
    account: TransferAccountOption,
    selected: Boolean,
    tagPrefix: String,
    onClick: () -> Unit,
) {
    val formattedBalance = rememberTransferBalanceText(account)
    val title = transferAccountLabel(account)
    val supporting =
        if (account.includeInTotals) {
            stringResource(R.string.transfer_entry_account_balance, formattedBalance.displayText)
        } else {
            stringResource(R.string.transfer_entry_account_balance_excluded, formattedBalance.displayText)
        }
    val spokenSummary =
        if (account.includeInTotals) {
            "$title, ${stringResource(R.string.transfer_entry_account_balance, formattedBalance.accessibilityText)}"
        } else {
            "$title, ${
                stringResource(
                    R.string.transfer_entry_account_balance_excluded,
                    formattedBalance.accessibilityText,
                )
            }"
        }
    TransactionPickerOption(
        title = title,
        supporting = supporting,
        selected = selected,
        onClick = onClick,
        modifier =
            Modifier
                .testTag("${tagPrefix}_${account.id.value}")
                .semantics { contentDescription = spokenSummary },
    )
}

@Composable
internal fun transferAccountLabel(option: TransferAccountOption): String =
    stringResource(R.string.transfer_entry_account_display, option.name, option.currencyCode.value)

@Composable
internal fun rememberTransferBalanceText(option: TransferAccountOption) =
    remember(option.rawBalance, option.decimalScale, option.currencySymbol) {
        MoneyTextFormatter.format(
            amount = option.rawBalance,
            descriptor =
                CurrencyPresentationDescriptor(
                    code = option.currencyCode,
                    decimalPlaces = option.decimalScale,
                    symbol = option.currencySymbol,
                ),
        )
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransferDateDialog(
    date: HouseholdDate,
    onDismiss: () -> Unit,
    onSelected: (HouseholdDate) -> Unit,
) {
    val initialMillis =
        LocalDate
            .of(date.year, date.month, date.dayOfMonth)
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
                    dateState.selectedDateMillis?.let { millis ->
                        val local =
                            Instant
                                .ofEpochMilli(millis)
                                .atOffset(ZoneOffset.UTC)
                                .toLocalDate()
                        onSelected(HouseholdDate(local.year, local.monthValue, local.dayOfMonth))
                    }
                },
            ) { Text(stringResource(R.string.transfer_entry_apply)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.transfer_entry_cancel)) }
        },
    ) {
        DatePicker(state = dateState)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransferTimeDialog(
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
    var useTextEntry by rememberSaveable { mutableStateOf(preferTextEntry) }
    val displayMode = if (useTextEntry) TimePickerDisplayMode.Input else TimePickerDisplayMode.Picker
    TimePickerDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.transfer_entry_time)) },
        modeToggleButton = {
            TimePickerDialogDefaults.DisplayModeToggle(
                onDisplayModeChange = { useTextEntry = !useTextEntry },
                displayMode = displayMode,
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSelected(LocalWallTime(hour = timeState.hour, minute = timeState.minute)) },
            ) { Text(stringResource(R.string.transfer_entry_apply)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.transfer_entry_cancel)) }
        },
    ) {
        if (useTextEntry) {
            TimeInput(state = timeState)
        } else {
            TimePicker(state = timeState)
        }
    }
}
