package io.github.tks18.pfetl.household.desktop.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

internal object DesktopTheme {
    val financeColors: DesktopFinanceColors
        @Composable
        @ReadOnlyComposable
        get() = LocalDesktopFinanceColors.current

    val spacing: DesktopSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalDesktopSpacing.current

    val dimensions: DesktopDimensions
        @Composable
        @ReadOnlyComposable
        get() = LocalDesktopDimensions.current

    val typographyRoles: DesktopTypographyRoles
        @Composable
        @ReadOnlyComposable
        get() = LocalDesktopTypographyRoles.current
}

@Composable
internal fun resolveDesktopDarkTheme(themeMode: DesktopThemeMode): Boolean =
    when (themeMode) {
        DesktopThemeMode.SYSTEM -> isSystemInDarkTheme()
        DesktopThemeMode.LIGHT -> false
        DesktopThemeMode.DARK -> true
    }

@Composable
internal fun DesktopTheme(
    themeMode: DesktopThemeMode = DesktopThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = resolveDesktopDarkTheme(themeMode)
    val colorScheme = if (darkTheme) DesktopDarkColorScheme else DesktopLightColorScheme
    val financeColors = if (darkTheme) DesktopDarkFinanceColors else DesktopLightFinanceColors

    CompositionLocalProvider(
        LocalDesktopFinanceColors provides financeColors,
        LocalDesktopSpacing provides DesktopDefaultSpacing,
        LocalDesktopDimensions provides DesktopDefaultDimensions,
        LocalDesktopTypographyRoles provides DesktopDefaultTypographyRoles,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DesktopTypography,
            shapes = DesktopShapes,
            content = content,
        )
    }
}
