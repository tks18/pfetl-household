package io.github.tks18.pfetl.household.android.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.text.style.TextAlign
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.accessibility.householdHeading
import io.github.tks18.pfetl.household.android.ui.accessibility.householdMinimumTouchTarget
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme

/**
 * Explicit loading state without fake skeleton financial rows.
 */
@Composable
internal fun HouseholdLoadingState(
    message: String? = null,
    modifier: Modifier = Modifier,
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val typographyRoles = HouseholdTheme.typographyRoles

    Surface(
        modifier =
            modifier
                .widthIn(max = dimensions.placeholderCardMaxWidth)
                .fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        val defaultLoadingDescription = stringResource(R.string.loading_default_message)
        Column(
            modifier = Modifier.padding(spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier =
                    if (message.isNullOrBlank()) {
                        Modifier.semantics { contentDescription = defaultLoadingDescription }
                    } else {
                        Modifier
                    },
            )
            if (!message.isNullOrBlank()) {
                Text(
                    text = message,
                    style = typographyRoles.supportingText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Explicit empty state used when loading succeeded with zero items.
 */
@Composable
internal fun HouseholdEmptyState(
    title: String,
    supportingText: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Inbox,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    HouseholdMessageStateSurface(
        icon = icon,
        iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
        badgeText = null,
        badgeContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        badgeTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = title,
        body = supportingText,
        actionLabel = actionLabel,
        onActionClick = onActionClick,
        modifier = modifier,
    )
}

/**
 * Explicit error state used when an operation failed and needs user-facing recovery or explanation.
 */
@Composable
internal fun HouseholdErrorState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.ErrorOutline,
    retryLabel: String? = null,
    onRetry: (() -> Unit)? = null,
) {
    HouseholdMessageStateSurface(
        icon = icon,
        iconContainerColor = MaterialTheme.colorScheme.errorContainer,
        iconTint = MaterialTheme.colorScheme.onErrorContainer,
        badgeText = null,
        badgeContainerColor = MaterialTheme.colorScheme.errorContainer,
        badgeTextColor = MaterialTheme.colorScheme.onErrorContainer,
        title = title,
        body = message,
        actionLabel = retryLabel,
        onActionClick = onRetry,
        modifier = modifier,
    )
}

/**
 * Explicit unavailable / disabled state used when a known capability awaits prerequisite setup or
 * future milestone wiring. Visually distinct from loading, empty, and error states.
 */
@Composable
internal fun HouseholdUnavailableState(
    title: String,
    supportingText: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.HourglassEmpty,
    statusLabel: String? = null,
) {
    val financeColors = HouseholdTheme.financeColors
    HouseholdMessageStateSurface(
        icon = icon,
        iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
        badgeText = statusLabel,
        badgeContainerColor = financeColors.neutralContainer,
        badgeTextColor = financeColors.onNeutralContainer,
        title = title,
        body = supportingText,
        actionLabel = null,
        onActionClick = null,
        modifier = modifier,
    )
}

@Composable
private fun HouseholdMessageStateSurface(
    icon: ImageVector,
    iconContainerColor: Color,
    iconTint: Color,
    badgeText: String?,
    badgeContainerColor: Color,
    badgeTextColor: Color,
    title: String,
    body: String,
    actionLabel: String?,
    onActionClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val typographyRoles = HouseholdTheme.typographyRoles
    val hasAction = !actionLabel.isNullOrBlank() && onActionClick != null

    Surface(
        modifier =
            modifier
                .widthIn(max = dimensions.placeholderCardMaxWidth)
                .fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(spacing.xl),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            Surface(
                modifier = Modifier.size(dimensions.heroIconContainerSize),
                shape = MaterialTheme.shapes.medium,
                color = iconContainerColor,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                    )
                }
            }

            if (!badgeText.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = badgeContainerColor,
                ) {
                    Text(
                        text = badgeText,
                        style = typographyRoles.caption,
                        color = badgeTextColor,
                        modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.xs),
                    )
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.householdHeading(),
            )

            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (hasAction) {
                FilledTonalButton(
                    onClick = onActionClick,
                    modifier = Modifier.householdMinimumTouchTarget(dimensions.minTouchTarget),
                ) {
                    Text(text = actionLabel)
                }
            }
        }
    }
}
