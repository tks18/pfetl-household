package io.github.tks18.pfetl.household.android.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import io.github.tks18.pfetl.household.android.ui.accessibility.buildAccessibilitySummary
import io.github.tks18.pfetl.household.android.ui.accessibility.householdMinimumTouchTarget
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme

/**
 * Reusable row primitive supporting informational (non-clickable) and actionable modes.
 * Click semantics are strictly omitted when [onClick] is null.
 */
@Composable
internal fun HouseholdListRow(
    headline: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingPrimary: String? = null,
    trailingPrimaryAccessibilityText: String? = null,
    trailingSecondary: String? = null,
    trailingTone: HouseholdMetricTone = HouseholdMetricTone.NEUTRAL,
    showTrailingChevron: Boolean = false,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val financeColors = HouseholdTheme.financeColors

    val trailingColor: Color =
        when (trailingTone) {
            HouseholdMetricTone.NEUTRAL -> MaterialTheme.colorScheme.onSurface
            HouseholdMetricTone.INCOME -> financeColors.income
            HouseholdMetricTone.EXPENSE -> financeColors.expense
            HouseholdMetricTone.WARNING -> financeColors.warning
        }

    val toneRoleDescription =
        if (!trailingPrimary.isNullOrBlank() && trailingTone != HouseholdMetricTone.NEUTRAL) {
            metricToneDescription(trailingTone)
        } else {
            null
        }
    val spokenTrailingPrimary = trailingPrimaryAccessibilityText ?: trailingPrimary
    val needsExplicitDescription =
        trailingPrimaryAccessibilityText != null || toneRoleDescription != null
    val mergedDescription =
        if (needsExplicitDescription) {
            buildAccessibilitySummary(
                headline,
                supportingText,
                toneRoleDescription,
                spokenTrailingPrimary,
                trailingSecondary,
            )
        } else {
            null
        }

    val content: @Composable () -> Unit = {
        HouseholdListRowContent(
            headline = headline,
            supportingText = supportingText,
            leadingContent = leadingContent,
            trailingPrimary = trailingPrimary,
            trailingSecondary = trailingSecondary,
            trailingTone = trailingTone,
            trailingColor = trailingColor,
            showTrailingChevron = showTrailingChevron,
            enabled = enabled,
            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.md),
        )
    }

    val containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    if (onClick != null) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = MaterialTheme.shapes.medium,
            color = containerColor,
            modifier =
                modifier
                    .fillMaxWidth()
                    .householdMinimumTouchTarget(dimensions.minTouchTarget)
                    .semantics(mergeDescendants = true) {
                        role = Role.Button
                        if (!onClickLabel.isNullOrBlank()) {
                            onClick(label = onClickLabel, action = null)
                        }
                        if (mergedDescription != null) {
                            contentDescription = mergedDescription
                        }
                    },
            content = content,
        )
    } else {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = containerColor,
            modifier =
                modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        if (mergedDescription != null) {
                            contentDescription = mergedDescription
                        }
                    },
            content = content,
        )
    }
}

@Composable
private fun HouseholdListRowContent(
    headline: String,
    supportingText: String?,
    leadingContent: (@Composable () -> Unit)?,
    trailingPrimary: String?,
    trailingSecondary: String?,
    trailingTone: HouseholdMetricTone,
    trailingColor: Color,
    showTrailingChevron: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val spacing = HouseholdTheme.spacing
    val typographyRoles = HouseholdTheme.typographyRoles
    val hasTrailingText = !trailingPrimary.isNullOrBlank() || !trailingSecondary.isNullOrBlank()
    val stackTrailing = hasTrailingText && LocalDensity.current.fontScale >= 1.5f
    val headlineColor =
        if (enabled) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    val secondaryTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingContent != null) {
            Box(contentAlignment = Alignment.Center) {
                leadingContent()
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(
                text = headline,
                style = typographyRoles.rowTitle,
                color = headlineColor,
            )
            if (!supportingText.isNullOrBlank()) {
                Text(
                    text = supportingText,
                    style = typographyRoles.supportingText,
                    color = secondaryTextColor,
                )
            }
            if (stackTrailing) {
                HouseholdListRowTrailingBlock(
                    trailingPrimary = trailingPrimary,
                    trailingSecondary = trailingSecondary,
                    trailingTone = trailingTone,
                    trailingColor = trailingColor,
                    horizontalAlignment = Alignment.Start,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.padding(top = spacing.xs),
                )
            }
        }

        if (hasTrailingText && !stackTrailing) {
            HouseholdListRowTrailingBlock(
                trailingPrimary = trailingPrimary,
                trailingSecondary = trailingSecondary,
                trailingTone = trailingTone,
                trailingColor = trailingColor,
                horizontalAlignment = Alignment.End,
                textAlign = TextAlign.End,
            )
        }

        if (showTrailingChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = secondaryTextColor,
            )
        }
    }
}

@Composable
private fun HouseholdListRowTrailingBlock(
    trailingPrimary: String?,
    trailingSecondary: String?,
    trailingTone: HouseholdMetricTone,
    trailingColor: Color,
    horizontalAlignment: Alignment.Horizontal,
    textAlign: TextAlign,
    modifier: Modifier = Modifier,
) {
    val spacing = HouseholdTheme.spacing
    val typographyRoles = HouseholdTheme.typographyRoles
    Column(
        modifier = modifier,
        horizontalAlignment = horizontalAlignment,
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        if (!trailingPrimary.isNullOrBlank()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (trailingTone != HouseholdMetricTone.NEUTRAL) {
                    Icon(
                        imageVector = metricToneIcon(trailingTone),
                        contentDescription = null,
                        tint = trailingColor,
                        modifier = Modifier.size(spacing.lg),
                    )
                }
                Text(
                    text = trailingPrimary,
                    style = typographyRoles.tabularAmount,
                    color = trailingColor,
                    textAlign = textAlign,
                )
            }
        }
        if (!trailingSecondary.isNullOrBlank()) {
            Text(
                text = trailingSecondary,
                style = typographyRoles.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = textAlign,
            )
        }
    }
}
