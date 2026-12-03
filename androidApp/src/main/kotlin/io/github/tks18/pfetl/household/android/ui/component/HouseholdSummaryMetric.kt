package io.github.tks18.pfetl.household.android.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.presentation.FormattedFinancialText
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme

internal enum class HouseholdMetricTone {
    NEUTRAL,
    INCOME,
    EXPENSE,
    WARNING,
}

internal enum class HouseholdMetricEmphasis {
    STANDARD,
    HERO,
}

/**
 * Displays a single pre-formatted financial or operational metric paired with semantic icon and
 * accessibility role context so state is never conveyed by color alone.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HouseholdSummaryMetric(
    label: String,
    value: FormattedFinancialText,
    modifier: Modifier = Modifier,
    tone: HouseholdMetricTone = HouseholdMetricTone.NEUTRAL,
    emphasis: HouseholdMetricEmphasis = HouseholdMetricEmphasis.STANDARD,
    supportingText: String? = null,
    badgeText: String? = null,
) {
    val spacing = HouseholdTheme.spacing
    val typographyRoles = HouseholdTheme.typographyRoles
    val (containerColor, contentColor, accentColor) = resolveMetricPalette(tone)
    val roleDescription = metricToneDescription(tone)
    val accessibilityDescription =
        buildList {
            add(label)
            add(roleDescription)
            add(value.accessibilityText)
            if (!badgeText.isNullOrBlank()) {
                add(badgeText)
            }
            if (!supportingText.isNullOrBlank()) {
                add(supportingText)
            }
        }.joinToString(separator = ", ")

    Surface(
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        modifier =
            modifier.semantics(mergeDescendants = true) {
                contentDescription = accessibilityDescription
            },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = metricToneIcon(tone),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(spacing.lg),
                    )
                    Text(
                        text = label,
                        style = typographyRoles.caption,
                        color = contentColor,
                    )
                }
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Text(
                            text = badgeText,
                            style = typographyRoles.caption,
                            color = contentColor,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
                        )
                    }
                }
            }

            Text(
                text = value.displayText,
                style =
                    when (emphasis) {
                        HouseholdMetricEmphasis.STANDARD -> typographyRoles.standardAmount
                        HouseholdMetricEmphasis.HERO -> typographyRoles.heroAmount
                    },
                color = contentColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (!supportingText.isNullOrBlank()) {
                Text(
                    text = supportingText,
                    style = typographyRoles.supportingText,
                    color = contentColor,
                )
            }
        }
    }
}

@Composable
internal fun HouseholdSummaryMetric(
    label: String,
    valueText: String,
    modifier: Modifier = Modifier,
    valueAccessibilityText: String = valueText,
    tone: HouseholdMetricTone = HouseholdMetricTone.NEUTRAL,
    emphasis: HouseholdMetricEmphasis = HouseholdMetricEmphasis.STANDARD,
    supportingText: String? = null,
    badgeText: String? = null,
) {
    HouseholdSummaryMetric(
        label = label,
        value =
            FormattedFinancialText(
                displayText = valueText,
                accessibilityText = valueAccessibilityText,
            ),
        modifier = modifier,
        tone = tone,
        emphasis = emphasis,
        supportingText = supportingText,
        badgeText = badgeText,
    )
}

@Composable
internal fun metricToneDescription(tone: HouseholdMetricTone): String =
    when (tone) {
        HouseholdMetricTone.NEUTRAL -> stringResource(R.string.cd_finance_role_neutral)
        HouseholdMetricTone.INCOME -> stringResource(R.string.cd_finance_role_income)
        HouseholdMetricTone.EXPENSE -> stringResource(R.string.cd_finance_role_expense)
        HouseholdMetricTone.WARNING -> stringResource(R.string.cd_finance_role_warning)
    }

internal fun metricToneIcon(tone: HouseholdMetricTone): ImageVector =
    when (tone) {
        HouseholdMetricTone.NEUTRAL -> Icons.Rounded.HorizontalRule
        HouseholdMetricTone.INCOME -> Icons.Rounded.ArrowUpward
        HouseholdMetricTone.EXPENSE -> Icons.Rounded.ArrowDownward
        HouseholdMetricTone.WARNING -> Icons.Rounded.WarningAmber
    }

@Composable
private fun resolveMetricPalette(tone: HouseholdMetricTone): Triple<Color, Color, Color> {
    val financeColors = HouseholdTheme.financeColors
    return when (tone) {
        HouseholdMetricTone.NEUTRAL -> {
            Triple(
                financeColors.neutralContainer,
                financeColors.onNeutralContainer,
                financeColors.neutral,
            )
        }

        HouseholdMetricTone.INCOME -> {
            Triple(
                financeColors.incomeContainer,
                financeColors.onIncomeContainer,
                financeColors.income,
            )
        }

        HouseholdMetricTone.EXPENSE -> {
            Triple(
                financeColors.expenseContainer,
                financeColors.onExpenseContainer,
                financeColors.expense,
            )
        }

        HouseholdMetricTone.WARNING -> {
            Triple(
                financeColors.warningContainer,
                financeColors.onWarningContainer,
                financeColors.warning,
            )
        }
    }
}
