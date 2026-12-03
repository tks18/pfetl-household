package io.github.tks18.pfetl.household.android.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Non-spacing structural dimensions shared by shell and foundational Android surfaces.
 */
@Immutable
data class HouseholdDimensions(
    val minTouchTarget: Dp = 48.dp,
    val placeholderCardMaxWidth: Dp = 520.dp,
    val heroIconContainerSize: Dp = 52.dp,
    val specimenCardMaxWidth: Dp = 560.dp,
)

internal val HouseholdDefaultDimensions: HouseholdDimensions = HouseholdDimensions()

internal val LocalHouseholdDimensions =
    staticCompositionLocalOf { HouseholdDefaultDimensions }
