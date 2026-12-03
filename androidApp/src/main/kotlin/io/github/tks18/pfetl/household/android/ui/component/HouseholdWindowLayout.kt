package io.github.tks18.pfetl.household.android.ui.component

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdDefaultDimensions
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdDimensions

/**
 * Window-size classification used to adapt Android shell chrome without device-name checks.
 */
internal enum class HouseholdWindowWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED,
}

/**
 * Top-level navigation presentation selected from window dimensions.
 */
internal enum class HouseholdNavigationChrome {
    BOTTOM_BAR,
    NAVIGATION_RAIL,
}

/**
 * Resolved adaptive layout contract for the root Android shell.
 */
@Immutable
internal data class HouseholdWindowLayout(
    val widthClass: HouseholdWindowWidthClass,
    val isCompactHeight: Boolean,
    val navigationChrome: HouseholdNavigationChrome,
) {
    val usesNavigationRail: Boolean
        get() = navigationChrome == HouseholdNavigationChrome.NAVIGATION_RAIL

    val usesExpandedWorkspaceCap: Boolean
        get() = widthClass == HouseholdWindowWidthClass.EXPANDED
}

internal fun resolveHouseholdWindowLayout(
    width: Dp,
    height: Dp,
    dimensions: HouseholdDimensions = HouseholdDefaultDimensions,
): HouseholdWindowLayout {
    val widthClass =
        when {
            width < dimensions.compactWidthBreakpoint -> HouseholdWindowWidthClass.COMPACT
            width < dimensions.expandedWidthBreakpoint -> HouseholdWindowWidthClass.MEDIUM
            else -> HouseholdWindowWidthClass.EXPANDED
        }
    val isCompactHeight = height < dimensions.compactHeightBreakpoint
    val navigationChrome =
        if (widthClass == HouseholdWindowWidthClass.COMPACT) {
            HouseholdNavigationChrome.BOTTOM_BAR
        } else {
            HouseholdNavigationChrome.NAVIGATION_RAIL
        }
    return HouseholdWindowLayout(
        widthClass = widthClass,
        isCompactHeight = isCompactHeight,
        navigationChrome = navigationChrome,
    )
}
