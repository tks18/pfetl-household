package io.github.tks18.pfetl.household.android.ui.component

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.tks18.pfetl.household.android.ui.presentation.CurrencyPresentationDescriptor
import io.github.tks18.pfetl.household.android.ui.presentation.MoneyTextFormatter
import io.github.tks18.pfetl.household.android.ui.presentation.PercentTextFormatter
import io.github.tks18.pfetl.household.android.ui.presentation.ScaledPercent
import io.github.tks18.pfetl.household.android.ui.presentation.SignDisplayPolicy
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import java.util.Locale

@Preview(name = "List Rows Light", showBackground = true, widthDp = 360)
@Preview(name = "List Rows Dark", showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "List Rows 200% Font", showBackground = true, widthDp = 360, fontScale = 2.0f)
@Composable
private fun HouseholdListRowPreview() {
    val inr =
        CurrencyPresentationDescriptor(
            code = CurrencyCode.fromTrusted("INR"),
            decimalPlaces = 2,
            symbol = "₹",
        )
    val amount =
        MoneyTextFormatter.format(
            amount = MoneyAmount(minorUnits = -14_250_00L, currency = inr.code),
            descriptor = inr,
            locale = Locale.US,
        )
    HouseholdTheme(dynamicColor = false) {
        val spacing = HouseholdTheme.spacing
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                HouseholdListRow(
                    headline = "Plain informational row",
                )
                HouseholdListRow(
                    headline = "Row with supporting text",
                    supportingText = "Additional guidance displayed calmly below headline.",
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalance,
                            contentDescription = null,
                        )
                    },
                )
                HouseholdListRow(
                    headline = "Monthly groceries summary",
                    supportingText = "Household account • Verified",
                    leadingContent = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                            contentDescription = null,
                        )
                    },
                    trailingPrimary = amount.displayText,
                    trailingPrimaryAccessibilityText = amount.accessibilityText,
                    trailingSecondary = "Posted",
                    trailingTone = HouseholdMetricTone.EXPENSE,
                    showTrailingChevron = true,
                    onClick = {},
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Preview(name = "Summary Metrics Light", showBackground = true, widthDp = 400)
@Preview(
    name = "Summary Metrics Dark",
    showBackground = true,
    widthDp = 400,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun HouseholdSummaryMetricPreview() {
    val inr =
        CurrencyPresentationDescriptor(
            code = CurrencyCode.fromTrusted("INR"),
            decimalPlaces = 2,
            symbol = "₹",
        )
    val neutral =
        MoneyTextFormatter.format(
            amount = MoneyAmount(minorUnits = 0L, currency = inr.code),
            descriptor = inr,
            locale = Locale.US,
        )
    val income =
        MoneyTextFormatter.format(
            amount = MoneyAmount(minorUnits = 85_000_00L, currency = inr.code),
            descriptor = inr,
            locale = Locale.US,
            signPolicy = SignDisplayPolicy.ALWAYS_EXPLICIT,
        )
    val expense =
        MoneyTextFormatter.format(
            amount = MoneyAmount(minorUnits = -32_450_75L, currency = inr.code),
            descriptor = inr,
            locale = Locale.US,
        )
    val warning =
        PercentTextFormatter.format(
            percent = ScaledPercent(unscaled = 9150L, scale = 2),
            locale = Locale.US,
        )

    HouseholdTheme(dynamicColor = false) {
        val spacing = HouseholdTheme.spacing
        Surface(color = MaterialTheme.colorScheme.background) {
            FlowRow(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                HouseholdSummaryMetric(
                    label = "Neutral",
                    value = neutral,
                    tone = HouseholdMetricTone.NEUTRAL,
                    modifier = Modifier.widthIn(min = HouseholdTheme.dimensions.minTouchTarget * 3),
                )
                HouseholdSummaryMetric(
                    label = "Income",
                    value = income,
                    tone = HouseholdMetricTone.INCOME,
                    modifier = Modifier.widthIn(min = HouseholdTheme.dimensions.minTouchTarget * 3),
                )
                HouseholdSummaryMetric(
                    label = "Expense",
                    value = expense,
                    tone = HouseholdMetricTone.EXPENSE,
                    modifier = Modifier.widthIn(min = HouseholdTheme.dimensions.minTouchTarget * 3),
                )
                HouseholdSummaryMetric(
                    label = "Budget used",
                    value = warning,
                    tone = HouseholdMetricTone.WARNING,
                    supportingText = "Approaching threshold",
                    modifier = Modifier.widthIn(min = HouseholdTheme.dimensions.minTouchTarget * 3),
                )
            }
        }
    }
}

@Preview(name = "Surface States Light", showBackground = true, widthDp = 360)
@Preview(
    name = "Surface States Dark",
    showBackground = true,
    widthDp = 360,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun HouseholdSurfaceStatesPreview() {
    HouseholdTheme(dynamicColor = false) {
        val spacing = HouseholdTheme.spacing
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.lg),
            ) {
                HouseholdLoadingState(message = "Preparing household workspace…")
                HouseholdEmptyState(
                    title = "No items recorded yet",
                    supportingText = "Entries for this section will appear once created.",
                    actionLabel = "Refresh view",
                    onActionClick = {},
                )
                HouseholdErrorState(
                    title = "Unable to load workspace",
                    message = "Something interrupted loading. Please try again.",
                    retryLabel = "Retry",
                    onRetry = {},
                )
                HouseholdUnavailableState(
                    title = "Planned workspace",
                    supportingText = "This capability unlocks in a subsequent milestone.",
                    statusLabel = "Planned",
                )
            }
        }
    }
}

@Preview(name = "Screen Compact Light", showBackground = true, widthDp = 360, heightDp = 640)
@Preview(
    name = "Screen Wide Dark",
    showBackground = true,
    widthDp = 840,
    heightDp = 640,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun HouseholdScreenCompositionPreview() {
    HouseholdTheme(dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            HouseholdScreen(
                title = "Workspace overview",
                subtitle = "Shared page framing with section header and list rows",
            ) {
                HouseholdSectionHeader(
                    title = "Operations",
                    supportingText = "Typography-led separation without extra card nesting",
                    actionLabel = "Inspect",
                    onActionClick = {},
                )
                HouseholdListRow(
                    headline = "Device preferences",
                    supportingText = "System theme and reduced motion active",
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                        )
                    },
                    showTrailingChevron = true,
                    onClick = {},
                )
                HouseholdSummaryMetric(
                    label = "Active checks",
                    valueText = "4 ready",
                    tone = HouseholdMetricTone.NEUTRAL,
                    supportingText = "Verified component primitives",
                )
            }
        }
    }
}
