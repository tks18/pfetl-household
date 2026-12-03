package io.github.tks18.pfetl.household.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext
import io.github.tks18.pfetl.household.android.ui.haptics.HouseholdHaptics
import io.github.tks18.pfetl.household.android.ui.haptics.LocalHouseholdHaptics
import io.github.tks18.pfetl.household.android.ui.haptics.rememberHouseholdHaptics
import io.github.tks18.pfetl.household.android.ui.motion.HouseholdMotionScheme
import io.github.tks18.pfetl.household.android.ui.motion.LocalHouseholdMotionScheme
import io.github.tks18.pfetl.household.android.ui.motion.LocalHouseholdReducedMotionPolicy
import io.github.tks18.pfetl.household.android.ui.motion.ReducedMotionPolicy
import io.github.tks18.pfetl.household.android.ui.motion.rememberHouseholdReducedMotion

object HouseholdTheme {
    val financeColors: HouseholdFinanceColors
        @Composable
        @ReadOnlyComposable
        get() = LocalHouseholdFinanceColors.current

    val spacing: HouseholdSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalHouseholdSpacing.current

    val dimensions: HouseholdDimensions
        @Composable
        @ReadOnlyComposable
        get() = LocalHouseholdDimensions.current

    val typographyRoles: HouseholdTypographyRoles
        @Composable
        @ReadOnlyComposable
        get() = LocalHouseholdTypographyRoles.current

    val motion: HouseholdMotionScheme
        @Composable
        @ReadOnlyComposable
        get() = LocalHouseholdMotionScheme.current

    val haptics: HouseholdHaptics
        @Composable
        @ReadOnlyComposable
        get() = LocalHouseholdHaptics.current
}

/**
 * Single normal styling entry point for PFETL Household on Android.
 */
@Composable
fun HouseholdTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    reducedMotion: Boolean? = null,
    reducedMotionPolicy: ReducedMotionPolicy? = null,
    haptics: HouseholdHaptics? = null,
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
    val effectiveReducedMotionPolicy = reducedMotionPolicy ?: LocalHouseholdReducedMotionPolicy.current
    val resolvedReducedMotion =
        rememberHouseholdReducedMotion(
            context = context,
            policyOverride = effectiveReducedMotionPolicy,
            reducedMotionOverride = reducedMotion,
        )
    val motionScheme = HouseholdMotionScheme(isReducedMotion = resolvedReducedMotion)
    val resolvedHaptics = haptics ?: rememberHouseholdHaptics(context = context)

    CompositionLocalProvider(
        LocalHouseholdFinanceColors provides financeColors,
        LocalHouseholdSpacing provides HouseholdDefaultSpacing,
        LocalHouseholdDimensions provides HouseholdDefaultDimensions,
        LocalHouseholdTypographyRoles provides HouseholdDefaultTypographyRoles,
        LocalHouseholdReducedMotionPolicy provides effectiveReducedMotionPolicy,
        LocalHouseholdMotionScheme provides motionScheme,
        LocalHouseholdHaptics provides resolvedHaptics,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = HouseholdTypography,
            shapes = HouseholdShapes,
            content = content,
        )
    }
}
