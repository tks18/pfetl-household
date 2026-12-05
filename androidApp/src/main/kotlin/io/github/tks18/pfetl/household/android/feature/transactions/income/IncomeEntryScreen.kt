package io.github.tks18.pfetl.household.android.feature.transactions.income

import android.content.res.Configuration
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.TimePickerDisplayMode
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.accessibility.householdHeading
import io.github.tks18.pfetl.household.android.ui.accessibility.householdMinimumTouchTarget
import io.github.tks18.pfetl.household.android.ui.component.HouseholdEmptyState
import io.github.tks18.pfetl.household.android.ui.component.HouseholdErrorState
import io.github.tks18.pfetl.household.android.ui.component.HouseholdListRow
import io.github.tks18.pfetl.household.android.ui.component.HouseholdLoadingState
import io.github.tks18.pfetl.household.android.ui.component.HouseholdMetricTone
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdFieldValidation
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdMoneyField
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdMoneyFieldConfig
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdSelectionSheet
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdSelectorField
import io.github.tks18.pfetl.household.android.ui.haptics.HapticIntent
import io.github.tks18.pfetl.household.android.ui.motion.HouseholdMotionRole
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.LocalWallTime
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun IncomeEntryScreen(
    uiState: IncomeEntryUiState,
    onAction: (IncomeEntryAction) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val typographyRoles = HouseholdTheme.typographyRoles
    val financeColors = HouseholdTheme.financeColors
    val haptics = HouseholdTheme.haptics

    Scaffold(
        modifier =
            modifier
                .fillMaxSize()
                .testTag("income_entry_screen"),
        contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.income_entry_title),
                        style = typographyRoles.screenTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            Modifier
                                .householdHeading()
                                .testTag("income_entry_title"),
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { onAction(IncomeEntryAction.NavigateBackRequested) },
                        enabled = !uiState.isSaving,
                        modifier =
                            Modifier
                                .householdMinimumTouchTarget(dimensions.minTouchTarget)
                                .testTag("income_entry_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.income_entry_cd_navigate_back),
                        )
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            val missingPrerequisites = uiState.missingPrerequisites
            when {
                uiState.isLoading -> {
                    Box(
                        modifier =
                            Modifier
                                .widthIn(max = dimensions.expandedWorkspaceMaxWidth)
                                .fillMaxSize()
                                .padding(spacing.lg)
                                .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center,
                    ) {
                        HouseholdLoadingState(
                            message = stringResource(R.string.income_entry_loading_message),
                            modifier = Modifier.testTag("income_entry_loading_state"),
                        )
                    }
                }

                uiState.loadError != null -> {
                    Box(
                        modifier =
                            Modifier
                                .widthIn(max = dimensions.expandedWorkspaceMaxWidth)
                                .fillMaxSize()
                                .padding(spacing.lg)
                                .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center,
                    ) {
                        HouseholdErrorState(
                            title = stringResource(R.string.income_entry_load_error_title),
                            message = uiState.loadError,
                            retryLabel = stringResource(R.string.income_entry_load_error_retry),
                            onRetry = { onAction(IncomeEntryAction.RetryLoad) },
                            modifier = Modifier.testTag("income_entry_error_state"),
                        )
                    }
                }

                missingPrerequisites != null -> {
                    val (emptyTitleRes, emptyBodyRes) =
                        when (missingPrerequisites) {
                            IncomeMissingPrerequisites.NO_ACCOUNTS_OR_CATEGORIES ->
                                R.string.income_entry_missing_both_title to
                                    R.string.income_entry_missing_both_body

                            IncomeMissingPrerequisites.NO_ACCOUNTS ->
                                R.string.income_entry_missing_account_title to
                                    R.string.income_entry_missing_account_body

                            IncomeMissingPrerequisites.NO_CATEGORIES ->
                                R.string.income_entry_missing_category_title to
                                    R.string.income_entry_missing_category_body
                        }
                    Box(
                        modifier =
                            Modifier
                                .widthIn(max = dimensions.expandedWorkspaceMaxWidth)
                                .fillMaxSize()
                                .padding(spacing.lg)
                                .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center,
                    ) {
                        HouseholdEmptyState(
                            title = stringResource(emptyTitleRes),
                            supportingText = stringResource(emptyBodyRes),
                            modifier = Modifier.testTag("income_entry_empty_state"),
                        )
                    }
                }

                else -> {
                    IncomeEntryFormBody(
                        uiState = uiState,
                        onAction = onAction,
                        modifier =
                            Modifier
                                .widthIn(max = dimensions.expandedWorkspaceMaxWidth)
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = spacing.lg, vertical = spacing.md),
                    )
                }
            }
        }
    }

    IncomeCategorySelectionSheet(
        visible = uiState.isCategorySheetVisible,
        categories = uiState.availableCategories,
        selectedCategoryId = uiState.selectedCategoryId,
        onSelect = { categoryId ->
            haptics.perform(HapticIntent.SELECTION)
            onAction(IncomeEntryAction.SelectCategory(categoryId))
        },
        onDismiss = { onAction(IncomeEntryAction.DismissCategorySheet) },
    )

    IncomeAccountSelectionSheet(
        visible = uiState.isAccountSheetVisible,
        accounts = uiState.availableAccounts,
        selectedAccountId = uiState.selectedAccountId,
        onSelect = { accountId ->
            haptics.perform(HapticIntent.SELECTION)
            onAction(IncomeEntryAction.SelectAccount(accountId))
        },
        onDismiss = { onAction(IncomeEntryAction.DismissAccountSheet) },
    )

    if (uiState.isDatePickerVisible) {
        val initialMillis = remember(uiState.financialDate) { householdDateToUtcMillis(uiState.financialDate) }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { onAction(IncomeEntryAction.DismissDatePicker) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedMillis = datePickerState.selectedDateMillis
                        if (selectedMillis != null) {
                            haptics.perform(HapticIntent.SELECTION)
                            onAction(IncomeEntryAction.SelectDate(utcMillisToHouseholdDate(selectedMillis)))
                        } else {
                            onAction(IncomeEntryAction.DismissDatePicker)
                        }
                    },
                    modifier = Modifier.testTag("income_entry_date_picker_confirm"),
                ) {
                    Text(text = stringResource(R.string.income_entry_date_picker_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onAction(IncomeEntryAction.DismissDatePicker) },
                    modifier = Modifier.testTag("income_entry_date_picker_dismiss"),
                ) {
                    Text(text = stringResource(R.string.income_entry_date_picker_dismiss))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (uiState.isTimePickerVisible) {
        val initialTime = uiState.occurredTime ?: LocalWallTime(hour = 9, minute = 0)
        val context = LocalContext.current
        val timePickerState =
            rememberTimePickerState(
                initialHour = initialTime.hour,
                initialMinute = initialTime.minute,
                is24Hour = DateFormat.is24HourFormat(context),
            )
        var displayMode by remember { mutableStateOf(TimePickerDisplayMode.Picker) }

        TimePickerDialog(
            onDismissRequest = { onAction(IncomeEntryAction.DismissTimePicker) },
            title = {
                Text(text = stringResource(R.string.income_entry_time_picker_title))
            },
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
                    onClick = {
                        haptics.perform(HapticIntent.SELECTION)
                        onAction(
                            IncomeEntryAction.SelectTime(
                                LocalWallTime(
                                    hour = timePickerState.hour,
                                    minute = timePickerState.minute,
                                ),
                            ),
                        )
                    },
                    modifier = Modifier.testTag("income_entry_time_picker_confirm"),
                ) {
                    Text(text = stringResource(R.string.income_entry_time_picker_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onAction(IncomeEntryAction.DismissTimePicker) },
                    modifier = Modifier.testTag("income_entry_time_picker_dismiss"),
                ) {
                    Text(text = stringResource(R.string.income_entry_time_picker_dismiss))
                }
            },
        ) {
            if (displayMode == TimePickerDisplayMode.Picker) {
                TimePicker(state = timePickerState)
            } else {
                TimeInput(state = timePickerState)
            }
        }
    }

    if (uiState.showDiscardConfirmation) {
        AlertDialog(
            onDismissRequest = { onAction(IncomeEntryAction.DismissDiscardDialog) },
            title = {
                Text(
                    text = stringResource(R.string.income_entry_discard_title),
                    modifier = Modifier.householdHeading(),
                )
            },
            text = {
                Text(text = stringResource(R.string.income_entry_discard_message))
            },
            confirmButton = {
                TextButton(
                    onClick = { onAction(IncomeEntryAction.ConfirmDiscard) },
                    modifier = Modifier.testTag("income_entry_discard_confirm_button"),
                ) {
                    Text(
                        text = stringResource(R.string.income_entry_discard_confirm),
                        color = financeColors.expense,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onAction(IncomeEntryAction.DismissDiscardDialog) },
                    modifier = Modifier.testTag("income_entry_discard_keep_button"),
                ) {
                    Text(text = stringResource(R.string.income_entry_discard_keep))
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IncomeEntryFormBody(
    uiState: IncomeEntryUiState,
    onAction: (IncomeEntryAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val typographyRoles = HouseholdTheme.typographyRoles
    val financeColors = HouseholdTheme.financeColors
    val motionScheme = HouseholdTheme.motion
    val haptics = HouseholdTheme.haptics

    val amountFieldState = rememberTextFieldState(initialText = uiState.amountText)
    val recentFieldEmissions = remember { mutableStateListOf<String>() }
    val latestUiAmount by rememberUpdatedState(uiState.amountText)
    val latestOnAction by rememberUpdatedState(onAction)

    LaunchedEffect(amountFieldState) {
        snapshotFlow { amountFieldState.text.toString() }
            .distinctUntilChanged()
            .collect { currentFieldText ->
                if (currentFieldText != latestUiAmount) {
                    if (recentFieldEmissions.size >= MAX_RECENT_EMISSIONS) {
                        recentFieldEmissions.removeAt(0)
                    }
                    recentFieldEmissions.add(currentFieldText)
                    latestOnAction(IncomeEntryAction.AmountChanged(currentFieldText))
                }
            }
    }

    LaunchedEffect(uiState.amountText) {
        val echoIndex = recentFieldEmissions.indexOf(uiState.amountText)
        if (echoIndex >= 0) {
            repeat(echoIndex + 1) {
                recentFieldEmissions.removeAt(0)
            }
        } else if (amountFieldState.text.toString() != uiState.amountText) {
            amountFieldState.setTextAndPlaceCursorAtEnd(uiState.amountText)
        }
    }

    val selectedAccount = uiState.selectedAccount
    val selectedCategory = uiState.selectedCategory

    val amountValidation = resolveAmountValidation(uiState.validation.amountError, selectedAccount)
    val categoryValidation = resolveCategoryValidation(uiState.validation.categoryError)
    val accountValidation = resolveAccountValidation(uiState.validation.accountError, selectedAccount)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        AnimatedContent(
            targetState = uiState.isCorrectionMode,
            transitionSpec = { motionScheme.stateChangeTransform(HouseholdMotionRole.EMPHASIZED) },
            label = "IncomeModeBannerTransition",
        ) { correctionMode ->
            val containerColor =
                if (correctionMode) {
                    financeColors.warningContainer
                } else {
                    financeColors.incomeContainer
                }
            val contentColor =
                if (correctionMode) {
                    financeColors.onWarningContainer
                } else {
                    financeColors.onIncomeContainer
                }
            val icon =
                if (correctionMode) {
                    Icons.Rounded.WarningAmber
                } else {
                    Icons.Rounded.ArrowUpward
                }
            val badgeText =
                stringResource(
                    if (correctionMode) {
                        R.string.income_entry_mode_correction_badge
                    } else {
                        R.string.income_entry_mode_normal_badge
                    },
                )
            val supportingText =
                stringResource(
                    if (correctionMode) {
                        R.string.income_entry_mode_correction_supporting
                    } else {
                        R.string.income_entry_mode_normal_supporting
                    },
                )

            Surface(
                shape = MaterialTheme.shapes.large,
                color = containerColor,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .testTag("income_entry_mode_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Text(
                            text = badgeText,
                            style = typographyRoles.rowTitle,
                            color = contentColor,
                        )
                        Text(
                            text = supportingText,
                            style = typographyRoles.caption,
                            color = contentColor,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = !uiState.submissionError.isNullOrBlank()) {
            val submissionMessage = uiState.submissionError.orEmpty()
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .testTag("income_entry_submission_error")
                        .semantics(mergeDescendants = true) {
                            liveRegion = LiveRegionMode.Assertive
                        },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Text(
                        text = submissionMessage,
                        style = typographyRoles.supportingText,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        ElevatedCard(
            shape = MaterialTheme.shapes.large,
            colors =
                CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                val decimalScale = selectedAccount?.decimalScale ?: DEFAULT_DECIMAL_SCALE
                val currencySymbol =
                    selectedAccount?.let { account ->
                        account.currencySymbol ?: account.currencyCode.value
                    }
                HouseholdMoneyField(
                    state = amountFieldState,
                    label = stringResource(R.string.income_entry_amount_label),
                    placeholder = formatAmountPlaceholder(decimalScale),
                    config =
                        HouseholdMoneyFieldConfig(
                            maxFractionDigits = decimalScale,
                            allowSign = true,
                            currencySymbol = currencySymbol,
                        ),
                    validation = amountValidation,
                    enabled = !uiState.isSaving,
                    imeAction = ImeAction.Done,
                    modifier = Modifier.testTag("income_entry_amount_field"),
                )
            }
        }

        val selectedCategoryLabel =
            selectedCategory?.let { category ->
                if (category.parentName != null) {
                    stringResource(
                        R.string.income_entry_category_parent_format,
                        category.parentName,
                        category.name,
                    )
                } else {
                    category.name
                }
            }

        HouseholdSelectorField(
            label = stringResource(R.string.income_entry_category_label),
            selectedText = selectedCategoryLabel,
            placeholder = stringResource(R.string.income_entry_category_placeholder),
            onOpen = { onAction(IncomeEntryAction.OpenCategorySheet) },
            leadingContent = {
                Icon(
                    imageVector = Icons.Rounded.Category,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            validation = categoryValidation,
            enabled = !uiState.isSaving,
            modifier = Modifier.testTag("income_entry_category_selector"),
        )

        val selectedAccountLabel =
            selectedAccount?.let { account ->
                stringResource(
                    R.string.income_entry_account_display_format,
                    account.name,
                    account.currencyCode.value,
                )
            }

        HouseholdSelectorField(
            label = stringResource(R.string.income_entry_account_label),
            selectedText = selectedAccountLabel,
            placeholder = stringResource(R.string.income_entry_account_placeholder),
            onOpen = { onAction(IncomeEntryAction.OpenAccountSheet) },
            leadingContent = {
                Icon(
                    imageVector = Icons.Rounded.AccountBalanceWallet,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            validation = accountValidation,
            enabled = !uiState.isSaving,
            modifier = Modifier.testTag("income_entry_account_selector"),
        )

        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            HouseholdSelectorField(
                label = stringResource(R.string.income_entry_date_label),
                selectedText = formatDisplayDate(uiState.financialDate),
                placeholder = stringResource(R.string.income_entry_date_placeholder),
                onOpen = { onAction(IncomeEntryAction.OpenDatePicker) },
                leadingContent = {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                validation =
                    HouseholdFieldValidation.Valid(
                        stringResource(
                            R.string.income_entry_date_supporting,
                            uiState.financialDate.toIsoString(),
                        ),
                    ),
                enabled = !uiState.isSaving,
                modifier = Modifier.testTag("income_entry_date_selector"),
            )

            val yesterdayDate = remember(uiState.todayDate) { previousHouseholdDate(uiState.todayDate) }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
                modifier = Modifier.padding(horizontal = spacing.xs),
            ) {
                val isTodaySelected = uiState.financialDate == uiState.todayDate
                val isYesterdaySelected = uiState.financialDate == yesterdayDate
                AssistChip(
                    onClick = {
                        haptics.perform(HapticIntent.SELECTION)
                        onAction(IncomeEntryAction.SelectToday)
                    },
                    enabled = !uiState.isSaving,
                    label = { Text(text = stringResource(R.string.income_entry_date_chip_today)) },
                    colors =
                        AssistChipDefaults.assistChipColors(
                            containerColor =
                                if (isTodaySelected) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                        ),
                    modifier =
                        Modifier
                            .householdMinimumTouchTarget(dimensions.minTouchTarget)
                            .testTag("income_entry_date_today_chip"),
                )
                AssistChip(
                    onClick = {
                        haptics.perform(HapticIntent.SELECTION)
                        onAction(IncomeEntryAction.SelectYesterday)
                    },
                    enabled = !uiState.isSaving,
                    label = { Text(text = stringResource(R.string.income_entry_date_chip_yesterday)) },
                    colors =
                        AssistChipDefaults.assistChipColors(
                            containerColor =
                                if (isYesterdaySelected) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                        ),
                    modifier =
                        Modifier
                            .householdMinimumTouchTarget(dimensions.minTouchTarget)
                            .testTag("income_entry_date_yesterday_chip"),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalAlignment = Alignment.Top,
        ) {
            HouseholdSelectorField(
                label = stringResource(R.string.income_entry_time_label),
                selectedText = uiState.occurredTime?.let(::formatDisplayTime),
                placeholder = stringResource(R.string.income_entry_time_placeholder),
                onOpen = { onAction(IncomeEntryAction.OpenTimePicker) },
                leadingContent = {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                validation =
                    HouseholdFieldValidation.Valid(
                        stringResource(R.string.income_entry_time_supporting),
                    ),
                enabled = !uiState.isSaving,
                modifier =
                    Modifier
                        .weight(1f)
                        .testTag("income_entry_time_selector"),
            )

            if (uiState.occurredTime != null) {
                IconButton(
                    onClick = {
                        haptics.perform(HapticIntent.SELECTION)
                        onAction(IncomeEntryAction.ClearTime)
                    },
                    enabled = !uiState.isSaving,
                    modifier =
                        Modifier
                            .padding(top = spacing.sm)
                            .householdMinimumTouchTarget(dimensions.minTouchTarget)
                            .testTag("income_entry_time_clear_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Clear,
                        contentDescription = stringResource(R.string.income_entry_time_clear_cd),
                    )
                }
            }
        }

        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.sm, bottom = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Button(
                onClick = { onAction(IncomeEntryAction.Save) },
                enabled = !uiState.isSaving,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .householdMinimumTouchTarget(dimensions.minTouchTarget)
                        .testTag("income_entry_save_button"),
            ) {
                if (uiState.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(spacing.sm))
                    Text(text = stringResource(R.string.income_entry_saving_cta))
                } else {
                    Text(text = stringResource(R.string.income_entry_save_cta))
                }
            }

            FilledTonalButton(
                onClick = { onAction(IncomeEntryAction.SaveAndContinue) },
                enabled = !uiState.isSaving,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .householdMinimumTouchTarget(dimensions.minTouchTarget)
                        .testTag("income_entry_save_and_continue_button"),
            ) {
                Text(text = stringResource(R.string.income_entry_save_and_continue_cta))
            }
        }
    }
}

@Composable
private fun IncomeCategorySelectionSheet(
    visible: Boolean,
    categories: List<IncomeCategoryOption>,
    selectedCategoryId: CategoryId?,
    onSelect: (CategoryId) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = HouseholdTheme.spacing
    HouseholdSelectionSheet(
        visible = visible,
        title = stringResource(R.string.income_entry_category_sheet_title),
        subtitle = stringResource(R.string.income_entry_category_sheet_subtitle),
        onDismiss = onDismiss,
    ) {
        categories.forEach { category ->
            val selected = category.id == selectedCategoryId
            val isChild = category.parentId != null
            HouseholdListRow(
                headline = category.name,
                supportingText =
                    category.parentName
                        ?: stringResource(R.string.income_entry_category_root_badge),
                leadingContent = {
                    Icon(
                        imageVector =
                            when {
                                selected -> Icons.Rounded.CheckCircle
                                isChild -> Icons.Rounded.SubdirectoryArrowRight
                                else -> Icons.Rounded.Category
                            },
                        contentDescription = null,
                        tint =
                            if (selected) {
                                HouseholdTheme.financeColors.income
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                },
                trailingPrimary =
                    if (selected) {
                        stringResource(R.string.income_entry_selected_option_badge)
                    } else {
                        null
                    },
                trailingTone =
                    if (selected) {
                        HouseholdMetricTone.INCOME
                    } else {
                        HouseholdMetricTone.NEUTRAL
                    },
                onClick = { onSelect(category.id) },
                modifier =
                    Modifier
                        .padding(start = if (isChild) spacing.md else 0.dp)
                        .testTag("income_category_option_${category.id.value}"),
            )
        }
    }
}

@Composable
private fun IncomeAccountSelectionSheet(
    visible: Boolean,
    accounts: List<IncomeAccountOption>,
    selectedAccountId: AccountId?,
    onSelect: (AccountId) -> Unit,
    onDismiss: () -> Unit,
) {
    HouseholdSelectionSheet(
        visible = visible,
        title = stringResource(R.string.income_entry_account_sheet_title),
        subtitle = stringResource(R.string.income_entry_account_sheet_subtitle),
        onDismiss = onDismiss,
    ) {
        accounts.forEach { account ->
            val selected = account.id == selectedAccountId
            val classificationLabel =
                account.classification.name
                    .lowercase()
                    .replaceFirstChar { it.uppercase() }
            val supporting =
                if (!account.includeInTotals) {
                    "$classificationLabel • ${stringResource(R.string.income_entry_account_excluded_totals_note)}"
                } else {
                    classificationLabel
                }
            HouseholdListRow(
                headline = account.name,
                supportingText = supporting,
                leadingContent = {
                    Icon(
                        imageVector =
                            if (selected) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.AccountBalanceWallet
                            },
                        contentDescription = null,
                        tint =
                            if (selected) {
                                HouseholdTheme.financeColors.income
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                },
                trailingPrimary = account.currencyCode.value,
                trailingSecondary =
                    if (selected) {
                        stringResource(R.string.income_entry_selected_option_badge)
                    } else {
                        null
                    },
                trailingTone =
                    if (selected) {
                        HouseholdMetricTone.INCOME
                    } else {
                        HouseholdMetricTone.NEUTRAL
                    },
                onClick = { onSelect(account.id) },
                modifier = Modifier.testTag("income_account_option_${account.id.value}"),
            )
        }
    }
}

@Composable
private fun resolveAmountValidation(
    error: IncomeAmountError?,
    selectedAccount: IncomeAccountOption?,
): HouseholdFieldValidation =
    when (error) {
        null -> {
            val supporting =
                if (selectedAccount != null) {
                    stringResource(
                        R.string.income_entry_amount_supporting_currency,
                        selectedAccount.currencyCode.value,
                    )
                } else {
                    stringResource(R.string.income_entry_amount_supporting_default)
                }
            HouseholdFieldValidation.Valid(supporting)
        }

        IncomeAmountError.Required ->
            HouseholdFieldValidation.Error(stringResource(R.string.income_entry_amount_error_required))

        IncomeAmountError.InvalidFormat ->
            HouseholdFieldValidation.Error(stringResource(R.string.income_entry_amount_error_format))

        IncomeAmountError.ZeroNotAllowed ->
            HouseholdFieldValidation.Error(stringResource(R.string.income_entry_amount_error_zero))

        is IncomeAmountError.TooManyDecimals ->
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

        IncomeAmountError.Overflow ->
            HouseholdFieldValidation.Error(stringResource(R.string.income_entry_amount_error_overflow))

        is IncomeAmountError.ApplicationMessage ->
            HouseholdFieldValidation.Error(error.message)
    }

@Composable
private fun resolveCategoryValidation(error: IncomeSelectionError?): HouseholdFieldValidation =
    when (error) {
        null ->
            HouseholdFieldValidation.Valid(
                stringResource(R.string.income_entry_category_supporting),
            )

        IncomeSelectionError.Required ->
            HouseholdFieldValidation.Error(stringResource(R.string.income_entry_category_error_required))

        is IncomeSelectionError.ApplicationMessage ->
            HouseholdFieldValidation.Error(error.message)
    }

@Composable
private fun resolveAccountValidation(
    error: IncomeSelectionError?,
    selectedAccount: IncomeAccountOption?,
): HouseholdFieldValidation =
    when (error) {
        null -> {
            val supporting =
                if (selectedAccount != null && !selectedAccount.includeInTotals) {
                    stringResource(R.string.income_entry_account_excluded_totals_note)
                } else {
                    stringResource(R.string.income_entry_account_supporting)
                }
            HouseholdFieldValidation.Valid(supporting)
        }

        IncomeSelectionError.Required ->
            HouseholdFieldValidation.Error(stringResource(R.string.income_entry_account_error_required))

        is IncomeSelectionError.ApplicationMessage ->
            HouseholdFieldValidation.Error(error.message)
    }

private fun formatAmountPlaceholder(decimalScale: Int): String =
    if (decimalScale <= 0) {
        "0"
    } else {
        "0." + "0".repeat(decimalScale)
    }

private fun formatDisplayDate(date: HouseholdDate): String {
    val localDate = LocalDate.of(date.year, date.month, date.dayOfMonth)
    return localDate.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
}

private fun formatDisplayTime(time: LocalWallTime): String {
    val localTime = LocalTime.of(time.hour, time.minute, time.second)
    return localTime.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
}

private fun previousHouseholdDate(date: HouseholdDate): HouseholdDate {
    val previous = LocalDate.of(date.year, date.month, date.dayOfMonth).minusDays(1)
    return HouseholdDate(
        year = previous.year,
        month = previous.monthValue,
        dayOfMonth = previous.dayOfMonth,
    )
}

internal fun householdDateToUtcMillis(date: HouseholdDate): Long =
    LocalDate
        .of(date.year, date.month, date.dayOfMonth)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()

internal fun utcMillisToHouseholdDate(epochMillis: Long): HouseholdDate {
    val localDate = Instant.ofEpochMilli(epochMillis).atZone(ZoneOffset.UTC).toLocalDate()
    return HouseholdDate(
        year = localDate.year,
        month = localDate.monthValue,
        dayOfMonth = localDate.dayOfMonth,
    )
}

private fun samplePreviewAccounts(): List<IncomeAccountOption> =
    listOf(
        IncomeAccountOption(
            id = AccountId.fromTrusted("acc-salary"),
            name = "Primary Household Checking",
            currencyId = CurrencyId.fromTrusted("cur-inr"),
            currencyCode = CurrencyCode.fromTrusted("INR"),
            currencySymbol = "₹",
            decimalScale = 2,
            classification = AccountClassification.ASSET,
            includeInTotals = true,
        ),
        IncomeAccountOption(
            id = AccountId.fromTrusted("acc-savings"),
            name = "Emergency Reserve Cash",
            currencyId = CurrencyId.fromTrusted("cur-inr"),
            currencyCode = CurrencyCode.fromTrusted("INR"),
            currencySymbol = "₹",
            decimalScale = 2,
            classification = AccountClassification.ASSET,
            includeInTotals = false,
        ),
    )

private fun samplePreviewCategories(): List<IncomeCategoryOption> =
    listOf(
        IncomeCategoryOption(
            id = CategoryId.fromTrusted("cat-salary"),
            name = "Monthly Salary",
            parentId = null,
            parentName = null,
        ),
        IncomeCategoryOption(
            id = CategoryId.fromTrusted("cat-bonus"),
            name = "Annual Performance Bonus",
            parentId = CategoryId.fromTrusted("cat-salary"),
            parentName = "Monthly Salary",
        ),
    )

@Preview(name = "Income Entry Empty Light", showBackground = true, widthDp = 360, heightDp = 820)
@Composable
private fun IncomeEntryEmptyPreview() {
    val today = HouseholdDate(2026, 5, 12)
    HouseholdTheme(dynamicColor = false) {
        IncomeEntryScreen(
            uiState =
                IncomeEntryUiState(
                    isLoading = false,
                    financialDate = today,
                    todayDate = today,
                    baselineDate = today,
                    availableAccounts = samplePreviewAccounts(),
                    availableCategories = samplePreviewCategories(),
                ),
            onAction = {},
        )
    }
}

@Preview(name = "Income Entry Valid Light", showBackground = true, widthDp = 360, heightDp = 820)
@Preview(
    name = "Income Entry Valid Dark",
    showBackground = true,
    widthDp = 360,
    heightDp = 820,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Preview(
    name = "Income Entry 200% Font",
    showBackground = true,
    widthDp = 360,
    heightDp = 1200,
    fontScale = 2.0f,
)
@Composable
private fun IncomeEntryValidPreview() {
    val today = HouseholdDate(2026, 5, 12)
    val accounts = samplePreviewAccounts()
    val categories = samplePreviewCategories()
    HouseholdTheme(dynamicColor = false) {
        IncomeEntryScreen(
            uiState =
                IncomeEntryUiState(
                    amountText = "48500.00",
                    selectedAccountId = accounts.first().id,
                    selectedCategoryId = categories.last().id,
                    financialDate = today,
                    occurredTime = LocalWallTime(9, 30),
                    isLoading = false,
                    todayDate = today,
                    baselineDate = today,
                    availableAccounts = accounts,
                    availableCategories = categories,
                ),
            onAction = {},
        )
    }
}

@Preview(name = "Income Entry Correction & Errors", showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun IncomeEntryCorrectionErrorPreview() {
    val today = HouseholdDate(2026, 5, 12)
    HouseholdTheme(dynamicColor = false) {
        IncomeEntryScreen(
            uiState =
                IncomeEntryUiState(
                    amountText = "-250.00",
                    financialDate = today,
                    todayDate = today,
                    baselineDate = today,
                    isLoading = false,
                    availableAccounts = samplePreviewAccounts(),
                    availableCategories = samplePreviewCategories(),
                    validation =
                        IncomeEntryValidation(
                            accountError = IncomeSelectionError.Required,
                            categoryError = IncomeSelectionError.Required,
                        ),
                    submissionError = "Archived account cannot be used for new financial activity.",
                ),
            onAction = {},
        )
    }
}

private const val DEFAULT_DECIMAL_SCALE: Int = 2
private const val MAX_RECENT_EMISSIONS: Int = 16
