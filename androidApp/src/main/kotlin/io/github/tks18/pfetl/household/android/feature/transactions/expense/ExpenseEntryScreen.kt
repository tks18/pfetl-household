package io.github.tks18.pfetl.household.android.feature.transactions.expense

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.accessibility.householdHeading
import io.github.tks18.pfetl.household.android.ui.accessibility.householdMinimumTouchTarget
import io.github.tks18.pfetl.household.android.ui.component.HouseholdEmptyState
import io.github.tks18.pfetl.household.android.ui.component.HouseholdErrorState
import io.github.tks18.pfetl.household.android.ui.component.HouseholdLoadingState
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdFieldValidation
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdMoneyField
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdMoneyFieldConfig
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdSelectorField
import io.github.tks18.pfetl.household.android.ui.presentation.MoneyParseErrorReason
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExpenseEntryScreen(
    uiState: ExpenseEntryUiState,
    onAction: (ExpenseEntryAction) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val scrolling = rememberScrollState()
    LaunchedEffect(uiState.formRevision) {
        if (uiState.formRevision > 0) scrolling.scrollTo(0)
    }
    Scaffold(
        modifier = modifier.fillMaxSize().testTag("expense_entry_screen"),
        contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.expense_entry_title),
                        style = HouseholdTheme.typographyRoles.screenTitle,
                        modifier = Modifier.householdHeading(),
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { onAction(ExpenseEntryAction.BackRequested) },
                        enabled = !uiState.isSaving,
                        modifier =
                            Modifier
                                .householdMinimumTouchTarget(dimensions.minTouchTarget)
                                .testTag("expense_entry_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.expense_entry_navigate_back),
                        )
                    }
                },
            )
        },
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
                        .widthIn(max = dimensions.expandedWorkspaceMaxWidth)
                        .fillMaxWidth()
                        .verticalScroll(scrolling)
                        .padding(horizontal = spacing.lg, vertical = spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                when {
                    uiState.options == null && uiState.isLoading ->
                        HouseholdLoadingState(message = stringResource(R.string.expense_entry_loading))

                    uiState.options == null && uiState.loadError != null ->
                        ExpenseLoadError(uiState.loadError, onAction)

                    uiState.options?.hasPrerequisites != true && !uiState.hasUnsavedChanges ->
                        HouseholdEmptyState(
                            title = stringResource(R.string.expense_entry_empty_title),
                            supportingText = stringResource(R.string.expense_entry_empty_body),
                            modifier = Modifier.testTag("expense_entry_empty_state"),
                        )

                    else -> ExpenseEntryForm(uiState, onAction)
                }
            }
        }
    }

    ExpenseEntryPickers(uiState, onAction)
    if (uiState.showDiscardConfirmation) {
        AlertDialog(
            onDismissRequest = { onAction(ExpenseEntryAction.KeepEditing) },
            title = {
                Text(
                    text = stringResource(R.string.expense_entry_discard_title),
                    modifier = Modifier.householdHeading(),
                )
            },
            text = { Text(stringResource(R.string.expense_entry_discard_body)) },
            confirmButton = {
                TextButton(
                    onClick = { onAction(ExpenseEntryAction.DiscardConfirmed) },
                    modifier = Modifier.testTag("expense_entry_discard_confirm"),
                ) {
                    Text(stringResource(R.string.expense_entry_discard))
                }
            },
            dismissButton = {
                TextButton(onClick = { onAction(ExpenseEntryAction.KeepEditing) }) {
                    Text(stringResource(R.string.expense_entry_keep_editing))
                }
            },
        )
    }
}

@Composable
private fun ExpenseEntryForm(
    state: ExpenseEntryUiState,
    onAction: (ExpenseEntryAction) -> Unit,
) {
    val enabled = !state.isSaving && !state.isLoading
    val account = state.selectedAccount
    val category = state.selectedCategory
    val decimalScale = account?.decimalScale ?: 2
    val threshold = HouseholdTheme.dimensions.minTouchTarget
    val field = key(state.formRevision) { rememberTextFieldState(initialText = state.amountText) }
    val latestText by rememberUpdatedState(state.amountText)
    val latestOnAction by rememberUpdatedState(onAction)
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect { text ->
            if (text != latestText) latestOnAction(ExpenseEntryAction.AmountChanged(text))
        }
    }

    ExpenseMeaningBanner(state.amountMeaning)
    state.loadError?.let { ExpenseLoadError(it, onAction) }
    state.submissionError?.let { ExpenseSubmissionError(it) }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        HouseholdMoneyField(
            state = field,
            label = stringResource(R.string.expense_entry_amount_label),
            placeholder = if (decimalScale == 0) "0" else "0." + "0".repeat(decimalScale),
            config =
                HouseholdMoneyFieldConfig(
                    maxFractionDigits = decimalScale,
                    allowSign = true,
                    currencySymbol = account?.let { it.currencySymbol ?: it.currencyCode.value },
                ),
            validation =
                state.amountError?.let { HouseholdFieldValidation.Error(expenseAmountError(it, decimalScale)) }
                    ?: HouseholdFieldValidation.Valid(),
            imeAction = ImeAction.Done,
            enabled = enabled,
            modifier = Modifier.padding(HouseholdTheme.spacing.lg).testTag("expense_entry_amount_field"),
        )
    }

    HouseholdSelectorField(
        label = stringResource(R.string.expense_entry_category_label),
        selectedText = category?.let { expenseCategoryLabel(it) },
        placeholder = stringResource(R.string.expense_entry_choose_category),
        onOpen = { onAction(ExpenseEntryAction.OpenPicker(ExpenseEntryPicker.CATEGORY)) },
        validation = expenseSelectionValidation(state.categoryError, account = false),
        enabled = enabled && state.options?.categories?.isNotEmpty() == true,
        modifier = Modifier.testTag("expense_entry_category_selector"),
    )
    HouseholdSelectorField(
        label = stringResource(R.string.expense_entry_account_label),
        selectedText = account?.let { expenseAccountLabel(it) },
        placeholder = stringResource(R.string.expense_entry_choose_account),
        onOpen = { onAction(ExpenseEntryAction.OpenPicker(ExpenseEntryPicker.ACCOUNT)) },
        validation =
            if (state.accountError == null && account?.includeInTotals == false) {
                HouseholdFieldValidation.Valid(stringResource(R.string.expense_entry_excluded_totals))
            } else {
                expenseSelectionValidation(state.accountError, account = true)
            },
        enabled = enabled && state.options?.accounts?.isNotEmpty() == true,
        modifier = Modifier.testTag("expense_entry_account_selector"),
    )
    ExpenseDateAndTimeFields(state, onAction, enabled)

    val canSubmit = enabled && state.options?.hasPrerequisites == true && state.loadError == null
    Button(
        onClick = {
            onAction(ExpenseEntryAction.AmountChanged(field.text.toString()))
            onAction(ExpenseEntryAction.Save)
        },
        enabled = canSubmit,
        modifier =
            Modifier
                .fillMaxWidth()
                .householdMinimumTouchTarget(threshold)
                .testTag("expense_entry_save_button"),
    ) {
        if (state.isSaving) {
            CircularProgressIndicator(
                modifier = Modifier.padding(end = HouseholdTheme.spacing.sm).size(18.dp),
                strokeWidth = 2.dp,
            )
        }
        Text(stringResource(if (state.isSaving) R.string.expense_entry_saving else R.string.expense_entry_save))
    }
    FilledTonalButton(
        onClick = {
            onAction(ExpenseEntryAction.AmountChanged(field.text.toString()))
            onAction(ExpenseEntryAction.SaveAndContinue)
        },
        enabled = canSubmit,
        modifier =
            Modifier
                .fillMaxWidth()
                .householdMinimumTouchTarget(threshold)
                .testTag("expense_entry_save_and_continue_button"),
    ) {
        Text(stringResource(R.string.expense_entry_save_continue))
    }
}

@Composable
private fun ExpenseMeaningBanner(meaning: ExpenseAmountMeaning) {
    val rebate = meaning == ExpenseAmountMeaning.REBATE_OR_CORRECTION
    val finance = HouseholdTheme.financeColors
    val foreground = if (rebate) finance.onWarningContainer else finance.onExpenseContainer
    val spacing = HouseholdTheme.spacing
    Surface(
        color = if (rebate) finance.warningContainer else finance.expenseContainer,
        contentColor = foreground,
        shape = MaterialTheme.shapes.large,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("expense_entry_amount_meaning")
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            modifier = Modifier.padding(spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (rebate) Icons.Rounded.Replay else Icons.Rounded.ArrowDownward,
                contentDescription = null,
            )
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs), modifier = Modifier.weight(1f)) {
                Text(
                    text =
                        stringResource(
                            if (rebate) R.string.expense_entry_rebate else R.string.expense_entry_expense,
                        ),
                    style = HouseholdTheme.typographyRoles.rowTitle,
                )
                Text(
                    text =
                        stringResource(
                            if (rebate) R.string.expense_entry_rebate_help else R.string.expense_entry_expense_help,
                        ),
                    style = HouseholdTheme.typographyRoles.supportingText,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpenseDateAndTimeFields(
    state: ExpenseEntryUiState,
    onAction: (ExpenseEntryAction) -> Unit,
    enabled: Boolean,
) {
    val spacing = HouseholdTheme.spacing
    val threshold = HouseholdTheme.dimensions.minTouchTarget
    val yesterday =
        state.today
            .asLocalDate()
            .minusDays(1)
            .asHouseholdDate()
    HouseholdSelectorField(
        label = stringResource(R.string.expense_entry_date),
        selectedText =
            state.financialDate
                .asLocalDate()
                .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
        placeholder = stringResource(R.string.expense_entry_date),
        onOpen = { onAction(ExpenseEntryAction.OpenPicker(ExpenseEntryPicker.DATE)) },
        enabled = enabled,
        modifier = Modifier.testTag("expense_entry_date_selector"),
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
        FilterChip(
            selected = state.financialDate == state.today,
            onClick = { onAction(ExpenseEntryAction.DateSelected(state.today)) },
            label = { Text(stringResource(R.string.expense_entry_today)) },
            enabled = enabled,
            modifier = Modifier.householdMinimumTouchTarget(threshold),
        )
        FilterChip(
            selected = state.financialDate == yesterday,
            onClick = { onAction(ExpenseEntryAction.DateSelected(yesterday)) },
            label = { Text(stringResource(R.string.expense_entry_yesterday)) },
            enabled = enabled,
            modifier = Modifier.householdMinimumTouchTarget(threshold),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        HouseholdSelectorField(
            label = stringResource(R.string.expense_entry_time),
            selectedText =
                state.occurredTime?.let { time ->
                    LocalTime.of(time.hour, time.minute).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
                },
            placeholder = stringResource(R.string.expense_entry_no_time),
            onOpen = { onAction(ExpenseEntryAction.OpenPicker(ExpenseEntryPicker.TIME)) },
            enabled = enabled,
            modifier = Modifier.weight(1f).testTag("expense_entry_time_selector"),
        )
        if (state.occurredTime != null) {
            IconButton(onClick = { onAction(ExpenseEntryAction.TimeSelected(null)) }, enabled = enabled) {
                Icon(
                    imageVector = Icons.Rounded.Clear,
                    contentDescription = stringResource(R.string.expense_entry_clear_time),
                )
            }
        }
    }
}

@Composable
private fun ExpenseLoadError(
    error: String,
    onAction: (ExpenseEntryAction) -> Unit,
) {
    HouseholdErrorState(
        title = stringResource(R.string.expense_entry_load_failed),
        message = error,
        retryLabel = stringResource(R.string.expense_entry_retry),
        onRetry = { onAction(ExpenseEntryAction.RetryLoad) },
    )
}

@Composable
private fun ExpenseSubmissionError(message: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("expense_entry_submission_error")
                .semantics { liveRegion = LiveRegionMode.Assertive },
    ) {
        Text(text = message, modifier = Modifier.padding(HouseholdTheme.spacing.lg))
    }
}

@Composable
private fun expenseAmountError(
    reason: MoneyParseErrorReason,
    decimalScale: Int,
): String =
    when (reason) {
        MoneyParseErrorReason.BLANK -> stringResource(R.string.expense_entry_amount_required)
        MoneyParseErrorReason.INVALID_FORMAT -> stringResource(R.string.expense_entry_amount_invalid)
        MoneyParseErrorReason.TOO_MANY_DECIMAL_PLACES ->
            stringResource(R.string.expense_entry_amount_scale, decimalScale)
        MoneyParseErrorReason.ZERO_NOT_ALLOWED -> stringResource(R.string.expense_entry_amount_zero)
        MoneyParseErrorReason.OVERFLOW -> stringResource(R.string.expense_entry_amount_overflow)
    }

@Composable
private fun expenseSelectionValidation(
    error: ExpenseSelectionError?,
    account: Boolean,
): HouseholdFieldValidation =
    when (error) {
        null -> HouseholdFieldValidation.Valid()
        ExpenseSelectionError.REQUIRED ->
            HouseholdFieldValidation.Error(
                stringResource(
                    if (account) {
                        R.string.expense_entry_account_required
                    } else {
                        R.string.expense_entry_category_required
                    },
                ),
            )

        ExpenseSelectionError.UNAVAILABLE ->
            HouseholdFieldValidation.Error(
                stringResource(
                    if (account) {
                        R.string.expense_entry_account_stale
                    } else {
                        R.string.expense_entry_category_stale
                    },
                ),
            )
    }
