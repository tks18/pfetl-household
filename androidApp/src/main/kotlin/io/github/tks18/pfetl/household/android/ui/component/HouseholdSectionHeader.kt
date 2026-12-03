package io.github.tks18.pfetl.household.android.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.tks18.pfetl.household.android.ui.accessibility.householdHeading
import io.github.tks18.pfetl.household.android.ui.accessibility.householdMinimumTouchTarget
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme

/**
 * Typography-driven section separator with an optional single trailing text action.
 */
@Composable
internal fun HouseholdSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    val spacing = HouseholdTheme.spacing
    val dimensions = HouseholdTheme.dimensions
    val typographyRoles = HouseholdTheme.typographyRoles
    val hasAction = !actionLabel.isNullOrBlank() && onActionClick != null

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .then(
                    if (hasAction) {
                        Modifier.householdMinimumTouchTarget(dimensions.minTouchTarget)
                    } else {
                        Modifier
                    },
                ),
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(
                text = title,
                style = typographyRoles.sectionHeading,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.householdHeading(),
            )
            if (!supportingText.isNullOrBlank()) {
                Text(
                    text = supportingText,
                    style = typographyRoles.supportingText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (hasAction) {
            TextButton(
                onClick = onActionClick,
                modifier = Modifier.householdMinimumTouchTarget(dimensions.minTouchTarget),
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
