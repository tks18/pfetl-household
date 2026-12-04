package io.github.tks18.pfetl.household.desktop.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Structural dimensions and responsive window breakpoints for the Windows companion shell.
 */
@Immutable
internal data class DesktopDimensions(
    val minWindowWidthPx: Int = 760,
    val minWindowHeightPx: Int = 540,
    val defaultWindowWidth: Dp = 1200.dp,
    val defaultWindowHeight: Dp = 760.dp,
    val compactSidebarBreakpoint: Dp = 920.dp,
    val twoColumnWorkspaceBreakpoint: Dp = 1000.dp,
    val sidebarExpandedWidth: Dp = 248.dp,
    val sidebarCompactWidth: Dp = 84.dp,
    val workspaceMaxWidth: Dp = 1040.dp,
    val placeholderCardMaxWidth: Dp = 640.dp,
    val heroIconContainerSize: Dp = 48.dp,
    val minInteractiveHeight: Dp = 44.dp,
    val selectionIndicatorWidth: Dp = 4.dp,
    val focusStrokeWidth: Dp = 2.dp,
)

internal val DesktopDefaultDimensions: DesktopDimensions = DesktopDimensions()

internal val LocalDesktopDimensions =
    staticCompositionLocalOf { DesktopDefaultDimensions }
