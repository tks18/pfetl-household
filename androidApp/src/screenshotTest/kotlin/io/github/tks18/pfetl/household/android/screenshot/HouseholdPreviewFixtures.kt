package io.github.tks18.pfetl.household.android.screenshot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.accessibility.householdMinimumTouchTarget
import io.github.tks18.pfetl.household.android.ui.component.HouseholdEmptyState
import io.github.tks18.pfetl.household.android.ui.component.HouseholdErrorState
import io.github.tks18.pfetl.household.android.ui.component.HouseholdListRow
import io.github.tks18.pfetl.household.android.ui.component.HouseholdMetricTone
import io.github.tks18.pfetl.household.android.ui.component.HouseholdScreen
import io.github.tks18.pfetl.household.android.ui.component.HouseholdSectionHeader
import io.github.tks18.pfetl.household.android.ui.component.HouseholdSummaryMetric
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdFieldValidation
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdMoneyField
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdMoneyFieldConfig
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdSelectorField
import io.github.tks18.pfetl.household.android.ui.component.form.HouseholdTextField
import io.github.tks18.pfetl.household.android.ui.motion.ReducedMotionPolicy
import io.github.tks18.pfetl.household.android.ui.presentation.CurrencyPresentationDescriptor
import io.github.tks18.pfetl.household.android.ui.presentation.FormattedFinancialText
import io.github.tks18.pfetl.household.android.ui.presentation.MoneyTextFormatter
import io.github.tks18.pfetl.household.android.ui.presentation.SignDisplayPolicy
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.foundation.BootstrapMetadata
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.platform.contract.PlatformInfo
import io.github.tks18.pfetl.household.platform.contract.PlatformKind
import java.util.Locale

internal object HouseholdPreviewFixtures {
    private val inrDescriptor =
        CurrencyPresentationDescriptor(
            code = CurrencyCode.fromTrusted("INR"),
            decimalPlaces = 2,
            symbol = "₹",
        )

    val deterministicReducedMotionPolicy: ReducedMotionPolicy =
        ReducedMotionPolicy { true }

    fun bootstrapMetadata(): BootstrapMetadata =
        BootstrapMetadata.create(
            versionName = "0.1.0-dev",
            platform =
                PlatformInfo(
                    kind = PlatformKind.ANDROID,
                    runtimeLabel = "Android API 37",
                    isAuthoritativeWriter = true,
                ),
        )

    fun formatMoney(
        minorUnits: Long,
        signPolicy: SignDisplayPolicy = SignDisplayPolicy.NEGATIVE_ONLY,
    ): FormattedFinancialText =
        MoneyTextFormatter.format(
            amount = MoneyAmount(minorUnits = minorUnits, currency = inrDescriptor.code),
            descriptor = inrDescriptor,
            locale = Locale.US,
            signPolicy = signPolicy,
        )
}

@Composable
internal fun HouseholdGoldenSurface(content: @Composable () -> Unit) {
    HouseholdTheme(
        dynamicColor = false,
        reducedMotionPolicy = HouseholdPreviewFixtures.deterministicReducedMotionPolicy,
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            content = content,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FoundationComponentGalleryFixture() {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val neutral = HouseholdPreviewFixtures.formatMoney(minorUnits = 0L)
    val income =
        HouseholdPreviewFixtures.formatMoney(
            minorUnits = 85_000_00L,
            signPolicy = SignDisplayPolicy.ALWAYS_EXPLICIT,
        )
    val expense = HouseholdPreviewFixtures.formatMoney(minorUnits = -32_450_75L)
    val denseRowAmount = HouseholdPreviewFixtures.formatMoney(minorUnits = -14_250_00L)

    HouseholdScreen(
        title = "Component gallery",
        subtitle = "Synthetic display states verifying typography, surfaces, and contrast",
    ) {
        HouseholdSectionHeader(
            title = "Summary metrics",
            supportingText = "Neutral, income, and expense semantic presentation",
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            HouseholdSummaryMetric(
                label = "Neutral",
                value = neutral,
                tone = HouseholdMetricTone.NEUTRAL,
                modifier = Modifier.widthIn(min = dimensions.minTouchTarget * 3),
            )
            HouseholdSummaryMetric(
                label = "Income",
                value = income,
                tone = HouseholdMetricTone.INCOME,
                modifier = Modifier.widthIn(min = dimensions.minTouchTarget * 3),
            )
            HouseholdSummaryMetric(
                label = "Expense",
                value = expense,
                tone = HouseholdMetricTone.EXPENSE,
                modifier = Modifier.widthIn(min = dimensions.minTouchTarget * 3),
            )
        }

        HouseholdSectionHeader(
            title = "List rows",
            supportingText = "Simple and dense wrapping layouts",
        )
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            HouseholdListRow(
                headline = "Simple informational row",
                leadingContent = {
                    Icon(imageVector = Icons.Rounded.AccountBalance, contentDescription = null)
                },
            )
            HouseholdListRow(
                headline = "Monthly household supplies and recurring utilities summary",
                supportingText = "Synthetic sample row verifying multi-line wrapping and trailing badge clarity",
                leadingContent = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                        contentDescription = null,
                    )
                },
                trailingPrimary = denseRowAmount.displayText,
                trailingPrimaryAccessibilityText = denseRowAmount.accessibilityText,
                trailingSecondary = "Posted",
                trailingTone = HouseholdMetricTone.EXPENSE,
                showTrailingChevron = true,
                onClick = {},
            )
        }

        HouseholdSectionHeader(title = "Surface states")
        Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
            HouseholdEmptyState(
                title = "No synthetic entries",
                supportingText = "Items appear here once created in a feature workspace.",
                actionLabel = "Refresh view",
                onActionClick = {},
            )
            HouseholdErrorState(
                title = "Unable to load sample",
                message = "A synthetic error explanation with recovery action.",
                retryLabel = "Retry",
                onRetry = {},
            )
        }
    }
}

@Composable
internal fun SyntheticFormFixture(showValidationErrors: Boolean) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions

    val nameState = rememberTextFieldState(initialText = if (showValidationErrors) "" else "Monthly supplies")
    val amountState = rememberTextFieldState(initialText = if (showValidationErrors) "-" else "1250.50")
    val notesState = rememberTextFieldState(initialText = if (showValidationErrors) "" else "Sample note")
    val selectedOption = if (showValidationErrors) null else "Option B"

    val nameValidation =
        if (showValidationErrors) {
            HouseholdFieldValidation.Error(stringResource(R.string.form_harness_name_error))
        } else {
            HouseholdFieldValidation.Valid(stringResource(R.string.form_harness_name_supporting))
        }
    val amountValidation =
        if (showValidationErrors) {
            HouseholdFieldValidation.Error(stringResource(R.string.form_harness_amount_error))
        } else {
            HouseholdFieldValidation.Valid(stringResource(R.string.form_harness_amount_supporting))
        }
    val selectorValidation =
        if (showValidationErrors) {
            HouseholdFieldValidation.Error(stringResource(R.string.form_harness_selector_error))
        } else {
            HouseholdFieldValidation.Valid(stringResource(R.string.form_harness_selector_supporting))
        }

    HouseholdScreen(
        title = stringResource(R.string.form_harness_title),
        subtitle = stringResource(R.string.form_harness_subtitle),
    ) {
        HouseholdTextField(
            state = nameState,
            label = stringResource(R.string.form_harness_name_label),
            placeholder = stringResource(R.string.form_harness_name_placeholder),
            validation = nameValidation,
            leadingContent = {
                Icon(imageVector = Icons.Rounded.EditNote, contentDescription = null)
            },
        )
        HouseholdMoneyField(
            state = amountState,
            label = stringResource(R.string.form_harness_amount_label),
            config = HouseholdMoneyFieldConfig(currencySymbol = "₹", allowSign = true),
            placeholder = stringResource(R.string.form_harness_amount_placeholder),
            validation = amountValidation,
        )
        HouseholdSelectorField(
            label = stringResource(R.string.form_harness_selector_label),
            selectedText = selectedOption,
            placeholder = stringResource(R.string.form_harness_selector_placeholder),
            leadingContent = {
                Icon(imageVector = Icons.Rounded.Tag, contentDescription = null)
            },
            validation = selectorValidation,
            onOpen = {},
        )
        HouseholdTextField(
            state = notesState,
            label = stringResource(R.string.form_harness_notes_label),
            placeholder = stringResource(R.string.form_harness_notes_placeholder),
            validation = HouseholdFieldValidation.Valid(stringResource(R.string.form_harness_notes_supporting)),
        )
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            Button(
                onClick = {},
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .householdMinimumTouchTarget(dimensions.minTouchTarget),
            ) {
                Text(text = stringResource(R.string.form_harness_primary_action))
            }
            if (showValidationErrors) {
                Text(
                    text = stringResource(R.string.form_harness_status_invalid),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
internal fun LargeFontResilienceFixture() {
    val spacing = HouseholdTheme.spacing
    val largeHero =
        HouseholdPreviewFixtures.formatMoney(
            minorUnits = 125_450_25L,
            signPolicy = SignDisplayPolicy.ALWAYS_EXPLICIT,
        )
    val rowExpense = HouseholdPreviewFixtures.formatMoney(minorUnits = -14_250_00L)

    HouseholdScreen(
        title = "Large text check",
        subtitle = "200% font scale without digit clipping",
    ) {
        HouseholdSummaryMetric(
            label = "Sample net inflow",
            value = largeHero,
            tone = HouseholdMetricTone.INCOME,
            supportingText = "Grouped digits remain unclipped",
        )
        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            HouseholdListRow(
                headline = "Monthly groceries summary",
                supportingText = "Synthetic verified entry",
                trailingPrimary = rowExpense.displayText,
                trailingPrimaryAccessibilityText = rowExpense.accessibilityText,
                trailingSecondary = "Posted",
                trailingTone = HouseholdMetricTone.EXPENSE,
                showTrailingChevron = true,
                onClick = {},
            )
            HouseholdErrorState(
                title = "Retry state",
                message = "Action button grows smoothly at 200% font.",
                retryLabel = "Retry",
                onRetry = {},
            )
        }
    }
}
