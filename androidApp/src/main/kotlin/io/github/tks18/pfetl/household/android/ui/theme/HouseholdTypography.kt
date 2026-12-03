package io.github.tks18.pfetl.household.android.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private const val TABULAR_NUMERALS_FEATURE = "tnum"

internal val HouseholdTypography: Typography =
    Typography(
        displaySmall =
            TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 34.sp,
                lineHeight = 40.sp,
                letterSpacing = (-0.25).sp,
            ),
        headlineLarge =
            TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp,
                lineHeight = 36.sp,
                letterSpacing = 0.sp,
            ),
        headlineMedium =
            TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 26.sp,
                lineHeight = 32.sp,
                letterSpacing = 0.sp,
            ),
        headlineSmall =
            TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 22.sp,
                lineHeight = 28.sp,
                letterSpacing = 0.sp,
            ),
        titleLarge =
            TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                lineHeight = 26.sp,
                letterSpacing = 0.sp,
            ),
        titleMedium =
            TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 24.sp,
                letterSpacing = 0.15.sp,
            ),
        titleSmall =
            TextStyle(
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.1.sp,
            ),
        bodyLarge =
            TextStyle(
                fontWeight = FontWeight.Normal,
                fontSize = 16.sp,
                lineHeight = 24.sp,
                letterSpacing = 0.25.sp,
            ),
        bodyMedium =
            TextStyle(
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.25.sp,
            ),
        bodySmall =
            TextStyle(
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.4.sp,
            ),
        labelLarge =
            TextStyle(
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.1.sp,
            ),
        labelMedium =
            TextStyle(
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.4.sp,
            ),
        labelSmall =
            TextStyle(
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.4.sp,
            ),
    )

/**
 * Semantic typography roles mapped onto [HouseholdTypography] with centralized tabular numeral
 * features (`tnum`) reserved for financial amount alignment rather than blanket monospace styling.
 */
@Immutable
data class HouseholdTypographyRoles(
    val screenTitle: TextStyle,
    val sectionHeading: TextStyle,
    val rowTitle: TextStyle,
    val supportingText: TextStyle,
    val caption: TextStyle,
    val heroAmount: TextStyle,
    val standardAmount: TextStyle,
    val tabularAmount: TextStyle,
)

internal val HouseholdDefaultTypographyRoles: HouseholdTypographyRoles =
    HouseholdTypographyRoles(
        screenTitle = HouseholdTypography.titleLarge,
        sectionHeading = HouseholdTypography.titleMedium,
        rowTitle =
            HouseholdTypography.bodyLarge.copy(
                fontWeight = FontWeight.Medium,
            ),
        supportingText = HouseholdTypography.bodyMedium,
        caption = HouseholdTypography.labelMedium,
        heroAmount =
            HouseholdTypography.headlineLarge.copy(
                fontFeatureSettings = TABULAR_NUMERALS_FEATURE,
                letterSpacing = (-0.2).sp,
            ),
        standardAmount =
            HouseholdTypography.titleLarge.copy(
                fontFeatureSettings = TABULAR_NUMERALS_FEATURE,
            ),
        tabularAmount =
            HouseholdTypography.bodyLarge.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = TABULAR_NUMERALS_FEATURE,
            ),
    )

internal val LocalHouseholdTypographyRoles =
    staticCompositionLocalOf { HouseholdDefaultTypographyRoles }
