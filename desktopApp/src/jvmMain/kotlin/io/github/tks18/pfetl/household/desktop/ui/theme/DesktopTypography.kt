package io.github.tks18.pfetl.household.desktop.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private const val TABULAR_NUMERALS_FEATURE = "tnum"

internal val DesktopTypography: Typography =
    Typography(
        displaySmall =
            TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 32.sp,
                lineHeight = 38.sp,
                letterSpacing = (-0.25).sp,
            ),
        headlineLarge =
            TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 28.sp,
                lineHeight = 34.sp,
                letterSpacing = 0.sp,
            ),
        headlineMedium =
            TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                letterSpacing = 0.sp,
            ),
        headlineSmall =
            TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                lineHeight = 26.sp,
                letterSpacing = 0.sp,
            ),
        titleLarge =
            TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
                lineHeight = 24.sp,
                letterSpacing = 0.sp,
            ),
        titleMedium =
            TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                letterSpacing = 0.1.sp,
            ),
        titleSmall =
            TextStyle(
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                letterSpacing = 0.1.sp,
            ),
        bodyLarge =
            TextStyle(
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                letterSpacing = 0.15.sp,
            ),
        bodyMedium =
            TextStyle(
                fontWeight = FontWeight.Normal,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                letterSpacing = 0.15.sp,
            ),
        bodySmall =
            TextStyle(
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.25.sp,
            ),
        labelLarge =
            TextStyle(
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                letterSpacing = 0.1.sp,
            ),
        labelMedium =
            TextStyle(
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.25.sp,
            ),
        labelSmall =
            TextStyle(
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                letterSpacing = 0.3.sp,
            ),
    )

@Immutable
internal data class DesktopTypographyRoles(
    val screenTitle: TextStyle,
    val sectionHeading: TextStyle,
    val rowTitle: TextStyle,
    val supportingText: TextStyle,
    val caption: TextStyle,
    val heroAmount: TextStyle,
    val standardAmount: TextStyle,
    val tabularAmount: TextStyle,
)

internal val DesktopDefaultTypographyRoles: DesktopTypographyRoles =
    DesktopTypographyRoles(
        screenTitle = DesktopTypography.headlineMedium,
        sectionHeading = DesktopTypography.titleMedium,
        rowTitle =
            DesktopTypography.bodyLarge.copy(
                fontWeight = FontWeight.Medium,
            ),
        supportingText = DesktopTypography.bodyMedium,
        caption = DesktopTypography.labelMedium,
        heroAmount =
            DesktopTypography.headlineLarge.copy(
                fontFeatureSettings = TABULAR_NUMERALS_FEATURE,
                letterSpacing = (-0.2).sp,
            ),
        standardAmount =
            DesktopTypography.titleLarge.copy(
                fontFeatureSettings = TABULAR_NUMERALS_FEATURE,
            ),
        tabularAmount =
            DesktopTypography.bodyLarge.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = TABULAR_NUMERALS_FEATURE,
            ),
    )

internal val LocalDesktopTypographyRoles =
    staticCompositionLocalOf { DesktopDefaultTypographyRoles }
