package io.github.tks18.pfetl.household.android.feature.transactions.expense

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionCurrencySelectorField
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionEntryActions
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionEntryCorrectionNotice
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionEntryScaffold
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionForeignExchangeCard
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
    TransactionEntryScaffold(
        title = stringResource(R.string.expense_entry_title),
        backDescription = stringResource(R.string.expense_entry_navigate_back),
        tag = "expense_entry",
        isSaving = uiState.isSaving,
        onBack = { onAction(ExpenseEntryAction.BackRequested) },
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
    val selectedCurrency = state.selectedCurrency
    val decimalScale = selectedCurrency?.decimalScale ?: account?.decimalScale ?: 2
    val currencySymbol =
        selectedCurrency?.let { it.symbol ?: it.code.value }
            ?: account?.let { it.currencySymbol ?: it.currencyCode.value }
    val field = key(state.formRevision) { rememberTextFieldState(initialText = state.amountText) }
    val latestText by rememberUpdatedState(state.amountText)
    val latestOnAction by rememberUpdatedState(onAction)
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect { text ->
            if (text != latestText) latestOnAction(ExpenseEntryAction.AmountChanged(text))
        }
    }

    state.loadError?.let { ExpenseLoadError(it, onAction) }
    state.submissionError?.let { ExpenseSubmissionError(it) }

    HouseholdMoneyField(
        state = field,
        label = stringResource(R.string.expense_entry_amount_label),
        placeholder = if (decimalScale == 0) "0" else "0." + "0".repeat(decimalScale),
        config =
            HouseholdMoneyFieldConfig(
                maxFractionDigits = decimalScale,
                allowSign = true,
                currencySymbol = currencySymbol,
            ),
        validation =
            state.amountError?.let { HouseholdFieldValidation.Error(expenseAmountError(it, decimalScale)) }
                ?: HouseholdFieldValidation.Valid(),
        imeAction = ImeAction.Done,
        enabled = enabled,
        modifier = Modifier.testTag("expense_entry_amount_field"),
    )

    if (state.amountMeaning == ExpenseAmountMeaning.REBATE_OR_CORRECTION) {
        TransactionEntryCorrectionNotice(
            title = stringResource(R.string.expense_entry_rebate),
            description = stringResource(R.string.expense_entry_rebate_help),
            modifier = Modifier.testTag("expense_entry_amount_meaning"),
        )
    }

    HouseholdSelectorField(
        label = stringResource(R.string.expense_entry_category_label),
        selectedText = category?.let { expenseCategoryLabel(it) },
        placeholder = stringResource(R.string.expense_entry_choose_category),
        onOpen = { onAction(ExpenseEntryAction.OpenPicker(ExpenseEntryPicker.CATEGORY)) },
        compact = true,
        leadingContent = { Icon(Icons.Rounded.Category, contentDescription = null) },
        validation = expenseSelectionValidation(state.categoryError, account = false),
        enabled = enabled && state.options?.categories?.isNotEmpty() == true,
        modifier = Modifier.testTag("expense_entry_category_selector"),
    )
    HouseholdSelectorField(
        label = stringResource(R.string.expense_entry_account_label),
        selectedText = account?.let { expenseAccountLabel(it) },
        placeholder = stringResource(R.string.expense_entry_choose_account),
        onOpen = { onAction(ExpenseEntryAction.OpenPicker(ExpenseEntryPicker.ACCOUNT)) },
        compact = true,
        leadingContent = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null) },
        validation =
            if (state.accountError == null && account?.includeInTotals == false) {
                HouseholdFieldValidation.Valid(stringResource(R.string.expense_entry_excluded_totals))
            } else {
                expenseSelectionValidation(state.accountError, account = true)
            },
        enabled = enabled && state.options?.accounts?.isNotEmpty() == true,
        modifier = Modifier.testTag("expense_entry_account_selector"),
    )
    if (state.showCurrencySelector) {
        TransactionCurrencySelectorField(
            selectedCurrency = selectedCurrency,
            accountCurrencyCode = account?.currencyCode,
            errorMessage = state.currencyError,
            enabled = enabled,
            tag = "expense_entry",
            onOpen = { onAction(ExpenseEntryAction.OpenPicker(ExpenseEntryPicker.CURRENCY)) },
        )
    }
    AnimatedVisibility(
        visible = state.isCrossCurrency && account != null && selectedCurrency != null,
    ) {
        if (account != null && selectedCurrency != null) {
            TransactionForeignExchangeCard(
                tag = "expense_entry",
                foreignAmountText = state.amountText,
                foreignCurrency = selectedCurrency,
                accountCurrencyCode = account.currencyCode,
                accountCurrencySymbol = account.currencySymbol,
                accountDecimalScale = account.decimalScale,
                fxInputMode = state.fxInputMode,
                settledAmountText = state.settledAmountText,
                exchangeRateText = state.exchangeRateText,
                settledError = state.fxSettledError,
                rateError = state.fxRateError,
                enabled = enabled,
                resetKey = state.formRevision,
                onModeSelected = { mode -> onAction(ExpenseEntryAction.FxInputModeSelected(mode)) },
                onSettledAmountChanged = { text -> onAction(ExpenseEntryAction.SettledAmountChanged(text)) },
                onExchangeRateChanged = { text -> onAction(ExpenseEntryAction.ExchangeRateChanged(text)) },
            )
        }
    }
    ExpenseDateAndTimeFields(state, onAction, enabled)

    val canSubmit = enabled && state.options?.hasPrerequisites == true && state.loadError == null
    val finance = HouseholdTheme.financeColors
    TransactionEntryActions(
        saveLabel = stringResource(if (state.isSaving) R.string.expense_entry_saving else R.string.expense_entry_save),
        continueLabel = stringResource(R.string.expense_entry_save_continue),
        tag = "expense_entry",
        enabled = canSubmit,
        isSaving = state.isSaving,
        accent = finance.expense,
        onAccent = finance.onExpense,
        onSave = {
            onAction(ExpenseEntryAction.AmountChanged(field.text.toString()))
            onAction(ExpenseEntryAction.Save)
        },
        onContinue = {
            onAction(ExpenseEntryAction.AmountChanged(field.text.toString()))
            onAction(ExpenseEntryAction.SaveAndContinue)
        },
    )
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
        compact = true,
        leadingContent = { Icon(Icons.Rounded.CalendarToday, contentDescription = null) },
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
            compact = true,
            leadingContent = { Icon(Icons.Rounded.Schedule, contentDescription = null) },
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
