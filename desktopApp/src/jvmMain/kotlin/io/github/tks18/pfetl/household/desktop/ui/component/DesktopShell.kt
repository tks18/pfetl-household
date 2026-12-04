package io.github.tks18.pfetl.household.desktop.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.tks18.pfetl.household.desktop.feature.DesktopWorkspaceSurface
import io.github.tks18.pfetl.household.desktop.navigation.DesktopDestination
import io.github.tks18.pfetl.household.desktop.ui.theme.DesktopTheme
import io.github.tks18.pfetl.household.desktop.ui.theme.DesktopThemeMode
import io.github.tks18.pfetl.household.foundation.BootstrapMetadata

@Composable
internal fun HouseholdDesktopApp(
    metadata: BootstrapMetadata,
    modifier: Modifier = Modifier,
    initialDestination: DesktopDestination = DesktopDestination.Default,
    initialThemeMode: DesktopThemeMode = DesktopThemeMode.SYSTEM,
) {
    var activeDestination by remember { mutableStateOf(initialDestination) }
    var themeMode by remember { mutableStateOf(initialThemeMode) }
    var showReadOnlyDetails by remember { mutableStateOf(false) }

    DesktopTheme(themeMode = themeMode) {
        Surface(
            modifier = modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            val dimensions = DesktopTheme.dimensions
            val spacing = DesktopTheme.spacing

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isCompactNavigation = maxWidth < dimensions.compactSidebarBreakpoint
                val isTwoColumnContent = maxWidth >= dimensions.twoColumnWorkspaceBreakpoint

                Row(modifier = Modifier.fillMaxSize()) {
                    DesktopNavigationSidebar(
                        metadata = metadata,
                        activeDestination = activeDestination,
                        isCompact = isCompactNavigation,
                        onSelectDestination = { destination ->
                            activeDestination = destination
                        },
                    )

                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Column(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                    ) {
                        DesktopTopContextBar(
                            activeDestination = activeDestination,
                            showReadOnlyDetails = showReadOnlyDetails,
                            themeMode = themeMode,
                            isCompactHeader = isCompactNavigation,
                            onToggleReadOnlyDetails = {
                                showReadOnlyDetails = !showReadOnlyDetails
                            },
                            onCycleThemeMode = {
                                themeMode = nextThemeMode(themeMode)
                            },
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        val scrollState = rememberScrollState()
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .verticalScroll(scrollState)
                                        .padding(
                                            horizontal = if (isCompactNavigation) spacing.lg else spacing.xxl,
                                            vertical = spacing.xl,
                                        ),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .widthIn(max = dimensions.workspaceMaxWidth)
                                            .testTag("desktop_workspace_container"),
                                ) {
                                    DesktopWorkspaceSurface(
                                        destination = activeDestination,
                                        metadata = metadata,
                                        isWideWorkspace = isTwoColumnContent,
                                        showReadOnlyDetails = showReadOnlyDetails,
                                    )
                                }
                            }

                            VerticalScrollbar(
                                adapter = rememberScrollbarAdapter(scrollState),
                                modifier =
                                    Modifier
                                        .align(Alignment.CenterEnd)
                                        .fillMaxHeight()
                                        .padding(vertical = spacing.sm, horizontal = spacing.xs),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopNavigationSidebar(
    metadata: BootstrapMetadata,
    activeDestination: DesktopDestination,
    isCompact: Boolean,
    onSelectDestination: (DesktopDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dimensions = DesktopTheme.dimensions
    val spacing = DesktopTheme.spacing
    val typographyRoles = DesktopTheme.typographyRoles
    val navScrollState = rememberScrollState()
    val sidebarWidth = if (isCompact) dimensions.sidebarCompactWidth else dimensions.sidebarExpandedWidth

    Surface(
        modifier =
            modifier
                .width(sidebarWidth)
                .fillMaxHeight()
                .testTag(if (isCompact) "desktop_nav_rail" else "desktop_nav_sidebar"),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        horizontal = if (isCompact) spacing.sm else spacing.md,
                        vertical = spacing.lg,
                    ),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            if (isCompact) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "PH",
                                style = typographyRoles.caption,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    Text(
                        text = "Read-only",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = metadata.productName,
                        style = typographyRoles.sectionHeading,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Windows companion",
                        style = typographyRoles.caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .verticalScroll(navScrollState)
                        .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                DesktopDestination.entries.forEach { destination ->
                    DesktopNavigationItem(
                        destination = destination,
                        selected = destination == activeDestination,
                        isCompact = isCompact,
                        onSelect = { onSelectDestination(destination) },
                    )
                }
            }

            if (!isCompact) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Column(
                        modifier = Modifier.padding(spacing.md),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Text(
                            text = "Version ${metadata.versionName}",
                            style = typographyRoles.caption,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = metadata.platform.runtimeLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Text(
                    text = metadata.versionName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun DesktopNavigationItem(
    destination: DesktopDestination,
    selected: Boolean,
    isCompact: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dimensions = DesktopTheme.dimensions
    val spacing = DesktopTheme.spacing
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val itemShape: Shape = MaterialTheme.shapes.medium

    val containerColor =
        when {
            selected -> MaterialTheme.colorScheme.secondaryContainer
            isHovered -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> Color.Transparent
        }
    val contentColor =
        if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    val focusBorder =
        if (isFocused) {
            BorderStroke(dimensions.focusStrokeWidth, MaterialTheme.colorScheme.primary)
        } else {
            null
        }

    val itemDescription = "${destination.label} workspace — ${destination.contextSubtitle}"
    val itemModifier =
        modifier
            .fillMaxWidth()
            .heightIn(min = dimensions.minInteractiveHeight)
            .clip(itemShape)
            .background(color = containerColor, shape = itemShape)
            .then(if (focusBorder != null) Modifier.border(focusBorder, itemShape) else Modifier)
            .pointerHoverIcon(PointerIcon.Hand)
            .testTag(destination.navTestTag)
            .semantics { contentDescription = itemDescription }
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = ripple(),
                role = Role.Tab,
                onClick = onSelect,
            )

    if (isCompact) {
        Column(
            modifier = itemModifier.padding(vertical = spacing.sm, horizontal = spacing.xs),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Box(
                modifier =
                    Modifier
                        .width(24.dp)
                        .height(3.dp)
                        .background(
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shape = MaterialTheme.shapes.extraSmall,
                        ),
            )
            Icon(
                imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                contentDescription = null,
                tint = contentColor,
            )
            Text(
                text = destination.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    } else {
        Row(
            modifier = itemModifier.padding(horizontal = spacing.sm, vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Box(
                modifier =
                    Modifier
                        .width(dimensions.selectionIndicatorWidth)
                        .height(20.dp)
                        .background(
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shape = MaterialTheme.shapes.extraSmall,
                        ),
            )
            Icon(
                imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                contentDescription = null,
                tint = contentColor,
            )
            Text(
                text = destination.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DesktopTopContextBar(
    activeDestination: DesktopDestination,
    showReadOnlyDetails: Boolean,
    themeMode: DesktopThemeMode,
    isCompactHeader: Boolean,
    onToggleReadOnlyDetails: () -> Unit,
    onCycleThemeMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = DesktopTheme.spacing
    val typographyRoles = DesktopTheme.typographyRoles

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (isCompactHeader) spacing.lg else spacing.xxl,
                        vertical = spacing.lg,
                    ),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = activeDestination.label,
                    style = typographyRoles.screenTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier
                            .semantics { heading() }
                            .testTag("desktop_header_title"),
                )
                Text(
                    text = activeDestination.contextSubtitle,
                    style = typographyRoles.supportingText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            DesktopHeaderActionChip(
                icon = Icons.Outlined.Lock,
                label = "Read-only companion",
                selected = showReadOnlyDetails,
                contentDescription = "Toggle read-only companion explanation",
                onClick = onToggleReadOnlyDetails,
                modifier = Modifier.testTag("desktop_readonly_chip"),
            )

            Spacer(modifier = Modifier.width(spacing.xs))

            DesktopHeaderActionChip(
                icon =
                    when (themeMode) {
                        DesktopThemeMode.SYSTEM -> Icons.Rounded.Contrast
                        DesktopThemeMode.LIGHT -> Icons.Rounded.LightMode
                        DesktopThemeMode.DARK -> Icons.Rounded.DarkMode
                    },
                label = "Theme: ${themeMode.label}",
                selected = themeMode != DesktopThemeMode.SYSTEM,
                contentDescription = "Cycle desktop appearance mode (${themeMode.label})",
                onClick = onCycleThemeMode,
                modifier = Modifier.testTag("desktop_theme_toggle"),
            )
        }
    }
}

@Composable
private fun DesktopHeaderActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dimensions = DesktopTheme.dimensions
    val spacing = DesktopTheme.spacing
    val typographyRoles = DesktopTheme.typographyRoles
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val chipShape = MaterialTheme.shapes.small

    val containerColor =
        when {
            selected -> MaterialTheme.colorScheme.secondaryContainer
            isHovered -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        }
    val textColor =
        if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    val borderColor =
        if (isFocused) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        }
    val borderWidth = if (isFocused) dimensions.focusStrokeWidth else 1.dp

    Row(
        modifier =
            modifier
                .heightIn(min = 38.dp)
                .clip(chipShape)
                .background(color = containerColor, shape = chipShape)
                .border(BorderStroke(borderWidth, borderColor), chipShape)
                .pointerHoverIcon(PointerIcon.Hand)
                .padding(horizontal = spacing.md, vertical = spacing.xs)
                .semantics { this.contentDescription = contentDescription }
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(),
                    role = Role.Button,
                    onClick = onClick,
                ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = textColor,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = typographyRoles.caption,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun nextThemeMode(current: DesktopThemeMode): DesktopThemeMode =
    when (current) {
        DesktopThemeMode.SYSTEM -> DesktopThemeMode.LIGHT
        DesktopThemeMode.LIGHT -> DesktopThemeMode.DARK
        DesktopThemeMode.DARK -> DesktopThemeMode.SYSTEM
    }
