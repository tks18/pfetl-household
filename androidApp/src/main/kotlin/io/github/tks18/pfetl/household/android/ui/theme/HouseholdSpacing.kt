package io.github.tks18.pfetl.household.android.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Small semantic spacing scale on a 4dp grid so screens avoid arbitrary local padding constants.
 */
@Immutable
data class HouseholdSpacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
)

internal val HouseholdDefaultSpacing: HouseholdSpacing = HouseholdSpacing()

internal val LocalHouseholdSpacing =
    staticCompositionLocalOf { HouseholdDefaultSpacing }
