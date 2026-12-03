package io.github.tks18.pfetl.household.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext

object HouseholdTheme {
    val financeColors: HouseholdFinanceColors
        @Composable
        @ReadOnlyComposable
        get() = LocalHouseholdFinanceColors.current
}

/**
 * Single normal styling entry point for PFETL Household on Android.
 * Typography scale and spacing tokens are layered on top in Phase 005.
 */
@Composable
fun HouseholdTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme =
        resolveHouseholdColorScheme(
            context = context,
            darkTheme = darkTheme,
            useDynamicColor = dynamicColor,
        )
    val financeColors =
        if (darkTheme) {
            HouseholdDarkFinanceColors
        } else {
            HouseholdLightFinanceColors
        }

    CompositionLocalProvider(
        LocalHouseholdFinanceColors provides financeColors,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = HouseholdShapes,
            content = content,
        )
    }
}
