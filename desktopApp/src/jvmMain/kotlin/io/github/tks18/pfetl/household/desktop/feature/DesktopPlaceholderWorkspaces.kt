package io.github.tks18.pfetl.household.desktop.feature

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tks18.pfetl.household.desktop.navigation.DesktopDestination
import io.github.tks18.pfetl.household.desktop.ui.theme.DesktopTheme
import io.github.tks18.pfetl.household.foundation.BootstrapMetadata

@Composable
internal fun DesktopWorkspaceSurface(
    destination: DesktopDestination,
    metadata: BootstrapMetadata,
    isWideWorkspace: Boolean,
    showReadOnlyDetails: Boolean,
    modifier: Modifier = Modifier,
) {
    val spacing = DesktopTheme.spacing

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("desktop_workspace_${destination.name}"),
        verticalArrangement = Arrangement.spacedBy(spacing.xl),
    ) {
        if (showReadOnlyDetails) {
            ReadOnlyCompanionExplanationCard(metadata = metadata)
        }

        if (isWideWorkspace) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xl),
                verticalAlignment = Alignment.Top,
            ) {
                WorkspaceStatusCard(
                    destination = destination,
                    modifier = Modifier.weight(1.2f),
                )
                WorkspaceReadinessCard(
                    destination = destination,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            WorkspaceStatusCard(
                destination = destination,
                modifier = Modifier.fillMaxWidth(),
            )
            WorkspaceReadinessCard(
                destination = destination,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ReadOnlyCompanionExplanationCard(
    metadata: BootstrapMetadata,
    modifier: Modifier = Modifier,
) {
    val spacing = DesktopTheme.spacing
    val typographyRoles = DesktopTheme.typographyRoles
    val financeColors = DesktopTheme.financeColors

    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("desktop_readonly_explanation"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(
                    text = "Authoritative boundary: Android writes, Windows inspects",
                    style = typographyRoles.sectionHeading,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text =
                        "PFETL Household on Android is the sole authoritative writer. This Windows " +
                            "companion (${metadata.platform.runtimeLabel}) reads verified encrypted snapshots " +
                            "for exploration and copy-only evidence export without altering ledger truth.",
                    style = typographyRoles.supportingText,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = "Active mode: Read-only companion (${metadata.versionName})",
                    style = typographyRoles.caption,
                    color = financeColors.neutral,
                )
            }
        }
    }
}

@Composable
private fun WorkspaceStatusCard(
    destination: DesktopDestination,
    modifier: Modifier = Modifier,
) {
    val spacing = DesktopTheme.spacing
    val dimensions = DesktopTheme.dimensions
    val typographyRoles = DesktopTheme.typographyRoles
    val financeColors = DesktopTheme.financeColors

    Surface(
        modifier = modifier.testTag("desktop_workspace_status_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(
            modifier = Modifier.padding(spacing.xl),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(dimensions.heroIconContainerSize),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = destination.selectedIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = financeColors.neutralContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.xs),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HourglassEmpty,
                            contentDescription = null,
                            tint = financeColors.onNeutralContainer,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Awaiting verified snapshot",
                            style = typographyRoles.caption,
                            color = financeColors.onNeutralContainer,
                        )
                    }
                }
            }

            Text(
                text = destination.placeholderTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier =
                    Modifier
                        .semantics { heading() }
                        .testTag("desktop_placeholder_title"),
            )

            Text(
                text = destination.placeholderBody,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WorkspaceReadinessCard(
    destination: DesktopDestination,
    modifier: Modifier = Modifier,
) {
    val spacing = DesktopTheme.spacing
    val typographyRoles = DesktopTheme.typographyRoles
    val financeColors = DesktopTheme.financeColors

    Surface(
        modifier = modifier.testTag("desktop_workspace_readiness_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.padding(spacing.xl),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            Text(
                text = "Planned read-only capabilities",
                style = typographyRoles.sectionHeading,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )

            Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                destination.plannedReadOnlyCapabilities.forEach { capability ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircleOutline,
                            contentDescription = null,
                            tint = financeColors.income,
                            modifier =
                                Modifier
                                    .padding(top = 2.dp)
                                    .size(16.dp),
                        )
                        Text(
                            text = capability,
                            style = typographyRoles.supportingText,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
            ) {
                Row(
                    modifier = Modifier.padding(spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ViewSidebar,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        Text(
                            text = "Desktop pane structure",
                            style = typographyRoles.caption,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = destination.futurePaneLayout,
                            style = typographyRoles.supportingText,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
