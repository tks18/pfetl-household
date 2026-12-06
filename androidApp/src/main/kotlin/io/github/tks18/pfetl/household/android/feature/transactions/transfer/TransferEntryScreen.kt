package io.github.tks18.pfetl.household.android.feature.transactions.transfer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.South
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.feature.transactions.RateInputTransformation
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionEntryActions
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionEntryScaffold
import io.github.tks18.pfetl.household.android.feature.transactions.rememberSyncedTextFieldState
import io.github.tks18.pfetl.household.android.ui.accessibility.householdHeading
import io.github.tks18.pfetl.household.android.ui.accessibility.householdMinimumTouchTarget
import io.github.tks18.pfetl.household.android.ui.component.HouseholdEmptyState
import io.github.tks18.pfetl.household.android.ui.component.HouseholdErrorState
import io.github.tks18.pfetl.household.android.ui.component.HouseholdLoadingState
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdFieldValidation
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdMoneyField
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdMoneyFieldConfig
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdSelectorField
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdTextField
import io.github.tks18.pfetl.household.android.ui.haptics.HapticIntent
import io.github.tks18.pfetl.household.android.ui.presentation.CurrencyPresentationDescriptor
import io.github.tks18.pfetl.household.android.ui.presentation.MoneyTextFormatter
import io.github.tks18.pfetl.household.android.ui.presentation.RateTextFormatter
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TransferEntryScreen(
    uiState: TransferEntryUiState,
    onAction: (TransferEntryAction) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val scrolling = rememberScrollState()
    LaunchedEffect(uiState.formRevision) {
        if (uiState.formRevision > 0) scrolling.scrollTo(0)
    }

    TransactionEntryScaffold(
        title =
            stringResource(
                if (uiState.isEditMode) R.string.transfer_entry_edit_title else R.string.transfer_entry_title,
            ),
        backDescription = stringResource(R.string.transfer_entry_navigate_back),
        tag = "transfer_entry",
        isSaving = uiState.isSaving || uiState.isDeleting,
        onBack = { onAction(TransferEntryAction.BackRequested) },
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    ) { padding ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier =
                    Modifier
                        .widthIn(max = dimensions.transactionEntryMaxWidth)
                        .fillMaxWidth()
                        .verticalScroll(scrolling)
                        .padding(horizontal = spacing.lg, vertical = spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                when {
                    uiState.options == null && uiState.isLoading ->
                        HouseholdLoadingState(
                            message =
                                stringResource(
                                    if (uiState.isEditMode) {
                                        R.string.transfer_entry_edit_loading
                                    } else {
                                        R.string.transfer_entry_loading
                                    },
                                ),
                        )

                    uiState.options == null && uiState.loadError != null ->
                        TransferLoadError(uiState.loadError, uiState.isEditMode, onAction)

                    uiState.options?.hasPrerequisites != true && !uiState.hasUnsavedChanges ->
                        HouseholdEmptyState(
                            title = stringResource(R.string.transfer_entry_empty_title),
                            supportingText = stringResource(R.string.transfer_entry_empty_body),
                            modifier = Modifier.testTag("transfer_entry_empty_state"),
                        )

                    else -> TransferEntryForm(uiState, onAction)
                }
            }
        }
    }

    TransferEntryPickers(uiState, onAction)
    if (uiState.showDiscardConfirmation) {
        AlertDialog(
            onDismissRequest = { onAction(TransferEntryAction.KeepEditing) },
            title = {
                Text(
                    text =
                        stringResource(
                            if (uiState.isEditMode) {
                                R.string.transfer_entry_edit_discard_title
                            } else {
                                R.string.transfer_entry_discard_title
                            },
                        ),
                    modifier = Modifier.householdHeading(),
                )
            },
            text = {
                Text(
                    stringResource(
                        if (uiState.isEditMode) {
                            R.string.transfer_entry_edit_discard_body
                        } else {
                            R.string.transfer_entry_discard_body
                        },
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { onAction(TransferEntryAction.DiscardConfirmed) },
                    modifier = Modifier.testTag("transfer_entry_discard_confirm"),
                ) {
                    Text(stringResource(R.string.transfer_entry_discard))
                }
            },
            dismissButton = {
                TextButton(onClick = { onAction(TransferEntryAction.KeepEditing) }) {
                    Text(stringResource(R.string.transfer_entry_keep_editing))
                }
            },
        )
    }
    if (uiState.showDeleteConfirmation) {
        val sourceName = uiState.deleteDialogSourceName
        val destinationName = uiState.deleteDialogDestinationName
        val confirmationBody =
            if (!sourceName.isNullOrBlank() && !destinationName.isNullOrBlank()) {
                stringResource(
                    R.string.transfer_entry_delete_body_accounts,
                    sourceName,
                    destinationName,
                )
            } else {
                stringResource(R.string.transfer_entry_delete_body_generic)
            }
        AlertDialog(
            onDismissRequest = { onAction(TransferEntryAction.DeleteCancelled) },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.transfer_entry_delete_title),
                    modifier = Modifier.householdHeading(),
                )
            },
            text = {
                Text(text = confirmationBody)
            },
            confirmButton = {
                Button(
                    onClick = { onAction(TransferEntryAction.DeleteConfirmed) },
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                    modifier =
                        Modifier
                            .householdMinimumTouchTarget(dimensions.minTouchTarget)
                            .testTag("transfer_entry_delete_confirm"),
                ) {
                    Text(stringResource(R.string.transfer_entry_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onAction(TransferEntryAction.DeleteCancelled) },
                    modifier =
                        Modifier
                            .householdMinimumTouchTarget(dimensions.minTouchTarget)
                            .testTag("transfer_entry_delete_cancel"),
                ) {
                    Text(stringResource(R.string.transfer_entry_cancel))
                }
            },
        )
    }
}

@Composable
private fun TransferEntryForm(
    state: TransferEntryUiState,
    onAction: (TransferEntryAction) -> Unit,
) {
    val enabled = !state.isSaving && !state.isDeleting && !state.isLoading
    val source = state.sourceAccount
    val destination = state.destinationAccount
    val fxFocusRequester = remember { FocusRequester() }
    val amountScale = source?.decimalScale ?: 2
    val currencySymbol = source?.let { it.currencySymbol ?: it.currencyCode.value }

    val amountFieldState =
        rememberSyncedTextFieldState(
            value = state.amountText,
            resetKey = state.formRevision,
            onValueChanged = { text -> onAction(TransferEntryAction.SourceAmountChanged(text)) },
        )

    state.loadError?.let { TransferLoadError(it, state.isEditMode, onAction) }
    state.submissionError?.let { TransferSubmissionError(it) }

    DirectionalAccountPairCard(
        state = state,
        enabled = enabled,
        onAction = onAction,
    )

    val amountValidation =
        when {
            state.amountError != null ->
                HouseholdFieldValidation.Error(resolveTransferAmountError(state.amountError))

            source != null ->
                HouseholdFieldValidation.Valid(
                    stringResource(
                        R.string.transfer_entry_amount_supporting_currency,
                        source.name,
                        source.currencyCode.value,
                    ),
                )

            else -> HouseholdFieldValidation.Valid()
        }

    HouseholdMoneyField(
        state = amountFieldState,
        label =
            if (state.isCrossCurrency) {
                stringResource(R.string.transfer_entry_source_amount_label)
            } else {
                stringResource(R.string.transfer_entry_amount_label)
            },
        placeholder = if (amountScale == 0) "0" else "0." + "0".repeat(amountScale),
        config =
            HouseholdMoneyFieldConfig(
                maxFractionDigits = amountScale,
                allowSign = false,
                currencySymbol = currencySymbol,
            ),
        validation = amountValidation,
        imeAction = if (state.isCrossCurrency) ImeAction.Next else ImeAction.Done,
        nextFocusRequester = if (state.isCrossCurrency) fxFocusRequester else null,
        enabled = enabled,
        showSignToggle = false,
        modifier = Modifier.testTag("transfer_entry_amount_field"),
    )

    AnimatedVisibility(
        visible = state.isCrossCurrency && source != null && destination != null,
    ) {
        if (source != null && destination != null) {
            TransferForeignExchangeCard(
                state = state,
                source = source,
                destination = destination,
                enabled = enabled,
                fxFocusRequester = fxFocusRequester,
                onAction = onAction,
            )
        }
    }

    TransferDateAndTimeFields(
        state = state,
        onAction = onAction,
        enabled = enabled,
    )

    val canSubmit = enabled && state.options?.hasPrerequisites == true && state.loadError == null
    TransactionEntryActions(
        saveLabel =
            stringResource(
                when {
                    state.isSaving -> R.string.transfer_entry_saving
                    state.isEditMode -> R.string.transfer_entry_save_changes
                    else -> R.string.transfer_entry_save
                },
            ),
        continueLabel = stringResource(R.string.transfer_entry_save_continue),
        tag = "transfer_entry",
        enabled = canSubmit,
        isSaving = state.isSaving,
        accent = MaterialTheme.colorScheme.primary,
        onAccent = MaterialTheme.colorScheme.onPrimary,
        onSave = {
            onAction(TransferEntryAction.SourceAmountChanged(amountFieldState.text.toString()))
            onAction(TransferEntryAction.Save)
        },
        onContinue = {
            onAction(TransferEntryAction.SourceAmountChanged(amountFieldState.text.toString()))
            onAction(TransferEntryAction.SaveAndContinue)
        },
        showContinue = !state.isEditMode,
    )

    if (state.canDelete) {
        val spacing = HouseholdTheme.spacing
        val dimensions = HouseholdTheme.dimensions
        val haptics = HouseholdTheme.haptics
        HorizontalDivider(
            modifier = Modifier.padding(top = spacing.xs),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        state.deletionError?.let { message ->
            val requester = remember { BringIntoViewRequester() }
            Box(Modifier.bringIntoViewRequester(requester)) {
                TransferSubmissionError(message)
            }
            LaunchedEffect(message) { requester.bringIntoView() }
        }
        OutlinedButton(
            onClick = {
                haptics.perform(HapticIntent.SELECTION)
                onAction(TransferEntryAction.DeleteRequested)
            },
            enabled = enabled,
            shape = MaterialTheme.shapes.medium,
            border =
                BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.error.copy(alpha = if (enabled) 0.5f else 0.2f),
                ),
            colors =
                ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .householdMinimumTouchTarget(dimensions.minTouchTarget)
                    .testTag("transfer_entry_delete_button"),
        ) {
            if (state.isDeleting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.error,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(imageVector = Icons.Rounded.DeleteOutline, contentDescription = null)
            }
            Spacer(modifier = Modifier.width(spacing.sm))
            Text(
                text =
                    stringResource(
                        if (state.isDeleting) {
                            R.string.transfer_entry_deleting
                        } else {
                            R.string.transfer_entry_delete_action
                        },
                    ),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DirectionalAccountPairCard(
    state: TransferEntryUiState,
    enabled: Boolean,
    onAction: (TransferEntryAction) -> Unit,
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val typographyRoles = HouseholdTheme.typographyRoles
    val haptics = HouseholdTheme.haptics
    val source = state.sourceAccount
    val destination = state.destinationAccount

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(width = 1.dp, color = MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("transfer_entry_pair_card"),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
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
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.transfer_entry_pair_header),
                        style = typographyRoles.rowTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                if (source != null && destination != null) {
                    val isFx = source.currencyCode != destination.currencyCode
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color =
                            if (isFx) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                        contentColor =
                            if (isFx) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                        modifier = Modifier.testTag("transfer_entry_pair_badge"),
                    ) {
                        Text(
                            text =
                                if (isFx) {
                                    stringResource(
                                        R.string.transfer_entry_pair_cross_currency,
                                        source.currencyCode.value,
                                        destination.currencyCode.value,
                                    )
                                } else {
                                    stringResource(
                                        R.string.transfer_entry_pair_same_currency,
                                        source.currencyCode.value,
                                    )
                                },
                            style = typographyRoles.caption,
                            modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
                        )
                    }
                }
            }

            HouseholdSelectorField(
                label = stringResource(R.string.transfer_entry_source_label),
                selectedText = source?.let { transferAccountLabel(it) },
                placeholder = stringResource(R.string.transfer_entry_choose_source),
                onOpen = { onAction(TransferEntryAction.OpenPicker(TransferEntryPicker.SOURCE_ACCOUNT)) },
                compact = true,
                leadingContent = {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                validation = resolveAccountValidation(state.sourceAccountError, source, isSource = true),
                enabled = enabled && state.options?.accounts?.isNotEmpty() == true,
                modifier = Modifier.testTag("transfer_entry_source_selector"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.South,
                            contentDescription = null,
                        )
                        Text(
                            text = stringResource(R.string.transfer_entry_direction_cue),
                            style = typographyRoles.caption,
                        )
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                FilledTonalIconButton(
                    onClick = {
                        haptics.perform(HapticIntent.SELECTION)
                        onAction(TransferEntryAction.SwapAccounts)
                    },
                    enabled = enabled && state.canSwapAccounts,
                    modifier =
                        Modifier
                            .householdMinimumTouchTarget(dimensions.minTouchTarget)
                            .testTag("transfer_entry_swap_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapVert,
                        contentDescription = stringResource(R.string.transfer_entry_swap_accounts),
                    )
                }
            }

            HouseholdSelectorField(
                label = stringResource(R.string.transfer_entry_destination_label),
                selectedText = destination?.let { transferAccountLabel(it) },
                placeholder = stringResource(R.string.transfer_entry_choose_destination),
                onOpen = { onAction(TransferEntryAction.OpenPicker(TransferEntryPicker.DESTINATION_ACCOUNT)) },
                compact = true,
                leadingContent = {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                },
                validation = resolveAccountValidation(state.destinationAccountError, destination, isSource = false),
                enabled = enabled && state.options?.accounts?.isNotEmpty() == true,
                modifier = Modifier.testTag("transfer_entry_destination_selector"),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransferForeignExchangeCard(
    state: TransferEntryUiState,
    source: TransferAccountOption,
    destination: TransferAccountOption,
    enabled: Boolean,
    fxFocusRequester: FocusRequester,
    onAction: (TransferEntryAction) -> Unit,
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val typographyRoles = HouseholdTheme.typographyRoles
    val haptics = HouseholdTheme.haptics

    val destinationFieldState =
        rememberSyncedTextFieldState(
            value = state.destinationAmountText,
            resetKey = state.formRevision,
            onValueChanged = { text -> onAction(TransferEntryAction.DestinationAmountChanged(text)) },
        )
    val rateFieldState =
        rememberSyncedTextFieldState(
            value = state.exchangeRateText,
            resetKey = state.formRevision,
            onValueChanged = { text -> onAction(TransferEntryAction.ExchangeRateChanged(text)) },
        )
    val rateInputTransformation = remember { RateInputTransformation() }

    val preview =
        remember(
            state.amountText,
            source,
            destination,
            state.fxInputMode,
            state.destinationAmountText,
            state.exchangeRateText,
        ) {
            TransferEntryEvaluator.evaluatePreview(
                sourceAmountText = state.amountText,
                sourceAccount = source,
                destinationAccount = destination,
                fxInputMode = state.fxInputMode,
                destinationAmountText = state.destinationAmountText,
                exchangeRateText = state.exchangeRateText,
            )
        }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(width = 1.dp, color = MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("transfer_entry_fx_card"),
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
                        text = stringResource(R.string.transfer_entry_fx_title),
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
                                source.currencyCode.value,
                                destination.currencyCode.value,
                            ),
                        style = typographyRoles.caption,
                        modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
                    )
                }
            }

            TransferSavedRateBanner(
                source = source,
                destination = destination,
                savedRateHint = state.savedRateHint,
                isRateLookupLoading = state.isRateLookupLoading,
                enabled = enabled,
                onApplySavedRate = {
                    haptics.perform(HapticIntent.SELECTION)
                    onAction(TransferEntryAction.ApplySavedRate)
                },
            )

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth().testTag("transfer_entry_fx_mode_row"),
            ) {
                TransferFxInputMode.entries.forEachIndexed { index, mode ->
                    val label =
                        when (mode) {
                            TransferFxInputMode.DESTINATION_AMOUNT ->
                                stringResource(R.string.transfer_entry_fx_mode_destination)

                            TransferFxInputMode.EXCHANGE_RATE ->
                                stringResource(R.string.transfer_entry_fx_mode_rate)
                        }
                    val modeTag =
                        when (mode) {
                            TransferFxInputMode.DESTINATION_AMOUNT -> "transfer_entry_fx_mode_destination"
                            TransferFxInputMode.EXCHANGE_RATE -> "transfer_entry_fx_mode_rate"
                        }
                    SegmentedButton(
                        selected = state.fxInputMode == mode,
                        onClick = {
                            if (state.fxInputMode != mode) {
                                haptics.perform(HapticIntent.SELECTION)
                                onAction(TransferEntryAction.FxInputModeSelected(mode))
                            }
                        },
                        enabled = enabled,
                        shape =
                            SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = TransferFxInputMode.entries.size,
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

            when (state.fxInputMode) {
                TransferFxInputMode.DESTINATION_AMOUNT -> {
                    val destPlaceholder =
                        if (destination.decimalScale <= 0) "0" else "0." + "0".repeat(destination.decimalScale)
                    HouseholdMoneyField(
                        state = destinationFieldState,
                        label =
                            stringResource(
                                R.string.transfer_entry_fx_destination_label,
                                destination.currencyCode.value,
                            ),
                        placeholder = destPlaceholder,
                        config =
                            HouseholdMoneyFieldConfig(
                                maxFractionDigits = destination.decimalScale,
                                allowSign = false,
                                currencySymbol = destination.currencySymbol ?: destination.currencyCode.value,
                            ),
                        validation = resolveTransferDestinationValidation(state.fxDestinationError, destination),
                        enabled = enabled,
                        imeAction = ImeAction.Done,
                        showSignToggle = false,
                        modifier =
                            Modifier
                                .focusRequester(fxFocusRequester)
                                .testTag("transfer_entry_fx_destination_field"),
                    )
                }

                TransferFxInputMode.EXCHANGE_RATE -> {
                    HouseholdTextField(
                        state = rateFieldState,
                        label = stringResource(R.string.transfer_entry_fx_rate_label),
                        placeholder = "1.00",
                        prefixText =
                            stringResource(
                                R.string.transfer_entry_fx_rate_prefix,
                                source.currencyCode.value,
                            ),
                        suffixText = destination.currencyCode.value,
                        textStyle = typographyRoles.tabularAmount,
                        validation = resolveTransferRateValidation(state.fxRateError),
                        enabled = enabled,
                        keyboardOptions =
                            KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done,
                            ),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        inputTransformation = rateInputTransformation,
                        modifier =
                            Modifier
                                .focusRequester(fxFocusRequester)
                                .testTag("transfer_entry_fx_rate_field"),
                    )
                }
            }

            TransferFxPreviewBanner(
                preview = preview,
                source = source,
                destination = destination,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransferSavedRateBanner(
    source: TransferAccountOption,
    destination: TransferAccountOption,
    savedRateHint: TransferSavedRateHint?,
    isRateLookupLoading: Boolean,
    enabled: Boolean,
    onApplySavedRate: () -> Unit,
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val typographyRoles = HouseholdTheme.typographyRoles
    when {
        isRateLookupLoading -> {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().testTag("transfer_entry_fx_rate_loading"),
            ) {
                Text(
                    text =
                        stringResource(
                            R.string.transfer_entry_fx_checking_rate,
                            source.currencyCode.value,
                            destination.currencyCode.value,
                        ),
                    style = typographyRoles.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                )
            }
        }

        savedRateHint != null -> {
            val formattedRate =
                remember(savedRateHint.rate, source.currencyCode, destination.currencyCode) {
                    RateTextFormatter.format(
                        rate = savedRateHint.rate,
                        baseCurrency = source.currencyCode,
                        quoteCurrency = destination.currencyCode,
                        trimTrailingZeros = true,
                    )
                }
            val effectiveLabel =
                remember(savedRateHint.effectiveDate) {
                    LocalDate
                        .of(
                            savedRateHint.effectiveDate.year,
                            savedRateHint.effectiveDate.month,
                            savedRateHint.effectiveDate.dayOfMonth,
                        ).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
                }
            val savedRateLabel =
                stringResource(
                    R.string.transfer_entry_fx_saved_rate_available,
                    effectiveLabel,
                    formattedRate.displayText,
                )
            val savedRateAccessibility =
                stringResource(
                    R.string.transfer_entry_fx_saved_rate_available,
                    effectiveLabel,
                    formattedRate.accessibilityText,
                )
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth().testTag("transfer_entry_fx_saved_rate_banner"),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.md, vertical = spacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = savedRateLabel,
                        style = typographyRoles.supportingText,
                        modifier =
                            Modifier
                                .align(Alignment.CenterVertically)
                                .padding(end = spacing.sm)
                                .semantics {
                                    contentDescription = savedRateAccessibility
                                },
                    )
                    SuggestionChip(
                        onClick = onApplySavedRate,
                        enabled = enabled,
                        label = { Text(stringResource(R.string.transfer_entry_fx_apply_rate)) },
                        modifier =
                            Modifier
                                .householdMinimumTouchTarget(dimensions.minTouchTarget)
                                .testTag("transfer_entry_fx_apply_saved_rate"),
                    )
                }
            }
        }

        else -> {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().testTag("transfer_entry_fx_no_saved_rate"),
            ) {
                Text(
                    text =
                        stringResource(
                            R.string.transfer_entry_fx_no_saved_rate,
                            source.currencyCode.value,
                            destination.currencyCode.value,
                        ),
                    style = typographyRoles.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                )
            }
        }
    }
}

@Composable
private fun TransferFxPreviewBanner(
    preview: TransferFxPreview,
    source: TransferAccountOption,
    destination: TransferAccountOption,
) {
    val spacing = HouseholdTheme.spacing
    val typographyRoles = HouseholdTheme.typographyRoles
    val sourceDescriptor =
        remember(source) {
            CurrencyPresentationDescriptor(
                code = source.currencyCode,
                decimalPlaces = source.decimalScale,
                symbol = source.currencySymbol,
            )
        }
    val destinationDescriptor =
        remember(destination) {
            CurrencyPresentationDescriptor(
                code = destination.currencyCode,
                decimalPlaces = destination.decimalScale,
                symbol = destination.currencySymbol,
            )
        }

    val (primaryText, secondaryText, accessibilityText) =
        when (preview) {
            TransferFxPreview.AwaitingInput ->
                Triple(
                    stringResource(
                        R.string.transfer_entry_fx_awaiting_title,
                        source.currencyCode.value,
                        destination.currencyCode.value,
                    ),
                    stringResource(R.string.transfer_entry_fx_awaiting_body),
                    stringResource(
                        R.string.transfer_entry_fx_awaiting_title,
                        source.currencyCode.value,
                        destination.currencyCode.value,
                    ),
                )

            TransferFxPreview.RoundsToZero ->
                Triple(
                    stringResource(
                        R.string.transfer_entry_fx_rate_rounds_to_zero,
                        destination.currencyCode.value,
                    ),
                    null,
                    stringResource(
                        R.string.transfer_entry_fx_rate_rounds_to_zero,
                        destination.currencyCode.value,
                    ),
                )

            TransferFxPreview.ConversionOverflow ->
                Triple(
                    stringResource(R.string.transfer_entry_fx_rate_conversion_overflow),
                    null,
                    stringResource(R.string.transfer_entry_fx_rate_conversion_overflow),
                )

            is TransferFxPreview.DestinationAmountReady -> {
                val formattedRate =
                    RateTextFormatter.format(
                        rate = preview.derivedRate,
                        baseCurrency = source.currencyCode,
                        quoteCurrency = destination.currencyCode,
                        trimTrailingZeros = true,
                    )
                val formattedOut = MoneyTextFormatter.format(preview.sourceAmount, sourceDescriptor)
                val formattedIn = MoneyTextFormatter.format(preview.destinationAmount, destinationDescriptor)
                val primary =
                    stringResource(R.string.transfer_entry_fx_preview_rate, formattedRate.displayText)
                val secondary =
                    stringResource(
                        R.string.transfer_entry_fx_preview_legs,
                        formattedOut.displayText,
                        formattedIn.displayText,
                    )
                val a11y =
                    stringResource(R.string.transfer_entry_fx_preview_rate, formattedRate.accessibilityText) +
                        ". " +
                        stringResource(
                            R.string.transfer_entry_fx_preview_legs,
                            formattedOut.accessibilityText,
                            formattedIn.accessibilityText,
                        )
                Triple(primary, secondary, a11y)
            }

            is TransferFxPreview.ExchangeRateReady -> {
                val formattedOut = MoneyTextFormatter.format(preview.sourceAmount, sourceDescriptor)
                val formattedIn = MoneyTextFormatter.format(preview.destinationAmount, destinationDescriptor)
                val primary =
                    stringResource(R.string.transfer_entry_fx_preview_destination, formattedIn.displayText)
                val secondary =
                    if (preview.roundingDeltaMinor != 0L) {
                        stringResource(R.string.transfer_entry_fx_preview_rounded, formattedOut.displayText)
                    } else {
                        stringResource(R.string.transfer_entry_fx_preview_exact, formattedOut.displayText)
                    }
                val a11y =
                    stringResource(
                        R.string.transfer_entry_fx_preview_destination,
                        formattedIn.accessibilityText,
                    ) + ". " + secondary
                Triple(primary, secondary, a11y)
            }
        }

    val isWarning =
        preview is TransferFxPreview.RoundsToZero || preview is TransferFxPreview.ConversionOverflow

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
                .testTag("transfer_entry_fx_preview")
                .semantics(mergeDescendants = true) {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = accessibilityText
                },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(text = primaryText, style = typographyRoles.supportingText)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransferDateAndTimeFields(
    state: TransferEntryUiState,
    onAction: (TransferEntryAction) -> Unit,
    enabled: Boolean,
) {
    val spacing = HouseholdTheme.spacing
    val threshold = HouseholdTheme.dimensions.minTouchTarget
    val yesterdayLocal =
        LocalDate
            .of(state.today.year, state.today.month, state.today.dayOfMonth)
            .minusDays(1)
    val yesterday = HouseholdDate(yesterdayLocal.year, yesterdayLocal.monthValue, yesterdayLocal.dayOfMonth)

    HouseholdSelectorField(
        label = stringResource(R.string.transfer_entry_date),
        selectedText =
            LocalDate
                .of(state.financialDate.year, state.financialDate.month, state.financialDate.dayOfMonth)
                .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
        placeholder = stringResource(R.string.transfer_entry_date),
        onOpen = { onAction(TransferEntryAction.OpenPicker(TransferEntryPicker.DATE)) },
        compact = true,
        leadingContent = { Icon(Icons.Rounded.CalendarToday, contentDescription = null) },
        enabled = enabled,
        modifier = Modifier.testTag("transfer_entry_date_selector"),
    )

    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
        FilterChip(
            selected = state.financialDate == state.today,
            onClick = { onAction(TransferEntryAction.DateSelected(state.today)) },
            label = { Text(stringResource(R.string.transfer_entry_today)) },
            enabled = enabled,
            modifier = Modifier.householdMinimumTouchTarget(threshold),
        )
        FilterChip(
            selected = state.financialDate == yesterday,
            onClick = { onAction(TransferEntryAction.DateSelected(yesterday)) },
            label = { Text(stringResource(R.string.transfer_entry_yesterday)) },
            enabled = enabled,
            modifier = Modifier.householdMinimumTouchTarget(threshold),
        )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        HouseholdSelectorField(
            label = stringResource(R.string.transfer_entry_time),
            selectedText =
                state.occurredTime?.let { time ->
                    LocalTime.of(time.hour, time.minute).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
                },
            placeholder = stringResource(R.string.transfer_entry_no_time),
            onOpen = { onAction(TransferEntryAction.OpenPicker(TransferEntryPicker.TIME)) },
            compact = true,
            leadingContent = { Icon(Icons.Rounded.Schedule, contentDescription = null) },
            enabled = enabled,
            modifier = Modifier.weight(1f).testTag("transfer_entry_time_selector"),
        )
        if (state.occurredTime != null) {
            IconButton(
                onClick = { onAction(TransferEntryAction.TimeSelected(null)) },
                enabled = enabled,
                modifier = Modifier.householdMinimumTouchTarget(threshold),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Clear,
                    contentDescription = stringResource(R.string.transfer_entry_clear_time),
                )
            }
        }
    }
}

@Composable
private fun TransferLoadError(
    error: String,
    isEditMode: Boolean,
    onAction: (TransferEntryAction) -> Unit,
) {
    HouseholdErrorState(
        title =
            stringResource(
                if (isEditMode) R.string.transfer_entry_edit_load_failed else R.string.transfer_entry_load_failed,
            ),
        message = error,
        retryLabel = stringResource(R.string.transfer_entry_retry),
        onRetry = { onAction(TransferEntryAction.RetryLoad) },
    )
}

@Composable
private fun TransferSubmissionError(message: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("transfer_entry_submission_error")
                .semantics { liveRegion = LiveRegionMode.Assertive },
    ) {
        Text(text = message, modifier = Modifier.padding(HouseholdTheme.spacing.lg))
    }
}

@Composable
private fun resolveAccountValidation(
    error: TransferAccountError?,
    account: TransferAccountOption?,
    isSource: Boolean,
): HouseholdFieldValidation =
    when (error) {
        TransferAccountError.Required ->
            HouseholdFieldValidation.Error(
                stringResource(
                    if (isSource) {
                        R.string.transfer_entry_source_required
                    } else {
                        R.string.transfer_entry_destination_required
                    },
                ),
            )

        TransferAccountError.SameAsSource ->
            HouseholdFieldValidation.Error(stringResource(R.string.transfer_entry_destination_same_as_source))

        TransferAccountError.Unavailable ->
            HouseholdFieldValidation.Error(stringResource(R.string.transfer_entry_account_stale))

        is TransferAccountError.ApplicationMessage ->
            HouseholdFieldValidation.Error(error.message)

        null ->
            if (account != null) {
                val formattedBalance = rememberTransferBalanceText(account)
                val supporting =
                    if (account.includeInTotals) {
                        stringResource(R.string.transfer_entry_account_balance, formattedBalance.displayText)
                    } else {
                        stringResource(
                            R.string.transfer_entry_account_balance_excluded,
                            formattedBalance.displayText,
                        )
                    }
                HouseholdFieldValidation.Valid(supporting)
            } else {
                HouseholdFieldValidation.Valid()
            }
    }

@Composable
private fun resolveTransferAmountError(error: TransferAmountError): String =
    when (error) {
        TransferAmountError.Required -> stringResource(R.string.transfer_entry_amount_required)
        TransferAmountError.InvalidFormat -> stringResource(R.string.transfer_entry_amount_invalid)
        TransferAmountError.MustBePositive -> stringResource(R.string.transfer_entry_amount_positive)
        is TransferAmountError.TooManyDecimals ->
            if (error.maxFractionDigits == 0) {
                stringResource(R.string.transfer_entry_amount_scale_whole, error.currencyCode.value)
            } else {
                stringResource(
                    R.string.transfer_entry_amount_scale,
                    error.maxFractionDigits,
                    error.currencyCode.value,
                )
            }

        TransferAmountError.Overflow -> stringResource(R.string.transfer_entry_amount_overflow)
        is TransferAmountError.ApplicationMessage -> error.message
    }

@Composable
private fun resolveTransferDestinationValidation(
    error: TransferFxDestinationError?,
    destination: TransferAccountOption,
): HouseholdFieldValidation =
    when (error) {
        null ->
            HouseholdFieldValidation.Valid(
                stringResource(R.string.transfer_entry_fx_destination_supporting, destination.name),
            )

        TransferFxDestinationError.Required ->
            HouseholdFieldValidation.Error(stringResource(R.string.transfer_entry_fx_destination_required))

        TransferFxDestinationError.InvalidFormat ->
            HouseholdFieldValidation.Error(stringResource(R.string.transfer_entry_fx_destination_format))

        TransferFxDestinationError.MustBePositive ->
            HouseholdFieldValidation.Error(stringResource(R.string.transfer_entry_fx_destination_positive))

        is TransferFxDestinationError.TooManyDecimals ->
            HouseholdFieldValidation.Error(
                if (error.maxFractionDigits == 0) {
                    stringResource(R.string.transfer_entry_amount_scale_whole, error.currencyCode.value)
                } else {
                    stringResource(
                        R.string.transfer_entry_amount_scale,
                        error.maxFractionDigits,
                        error.currencyCode.value,
                    )
                },
            )

        TransferFxDestinationError.Overflow ->
            HouseholdFieldValidation.Error(stringResource(R.string.transfer_entry_fx_destination_overflow))

        TransferFxDestinationError.RateDerivationFailed ->
            HouseholdFieldValidation.Error(stringResource(R.string.transfer_entry_fx_destination_rate_failed))

        is TransferFxDestinationError.ApplicationMessage ->
            HouseholdFieldValidation.Error(error.message)
    }

@Composable
private fun resolveTransferRateValidation(error: TransferFxRateError?): HouseholdFieldValidation =
    when (error) {
        null -> HouseholdFieldValidation.Valid()
        TransferFxRateError.Required ->
            HouseholdFieldValidation.Error(stringResource(R.string.transaction_entry_fx_rate_error_required))

        TransferFxRateError.InvalidFormat ->
            HouseholdFieldValidation.Error(stringResource(R.string.transaction_entry_fx_rate_error_format))

        TransferFxRateError.MustBePositive ->
            HouseholdFieldValidation.Error(stringResource(R.string.transaction_entry_fx_rate_error_positive))

        TransferFxRateError.TooManyDecimals ->
            HouseholdFieldValidation.Error(
                stringResource(R.string.transaction_entry_fx_rate_error_scale, ExactRate.MAX_SCALE),
            )

        TransferFxRateError.Overflow ->
            HouseholdFieldValidation.Error(stringResource(R.string.transaction_entry_fx_rate_error_overflow))

        TransferFxRateError.RoundsToZero ->
            HouseholdFieldValidation.Error(stringResource(R.string.transaction_entry_fx_rate_error_generic_zero))

        TransferFxRateError.ConversionOverflow ->
            HouseholdFieldValidation.Error(
                stringResource(R.string.transfer_entry_fx_rate_conversion_overflow),
            )

        is TransferFxRateError.ApplicationMessage ->
            HouseholdFieldValidation.Error(error.message)
    }
