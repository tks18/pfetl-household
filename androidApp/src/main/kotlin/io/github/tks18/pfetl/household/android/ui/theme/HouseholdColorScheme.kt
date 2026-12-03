package io.github.tks18.pfetl.household.android.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Semantic financial presentation roles kept distinct from dynamic wallpaper palettes so
 * income, expense, neutral, and warning states never lose contrast or collapse together.
 */
@Immutable
data class HouseholdFinanceColors(
    val income: Color,
    val onIncome: Color,
    val incomeContainer: Color,
    val onIncomeContainer: Color,
    val expense: Color,
    val onExpense: Color,
    val expenseContainer: Color,
    val onExpenseContainer: Color,
    val neutral: Color,
    val onNeutral: Color,
    val neutralContainer: Color,
    val onNeutralContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
)

internal val HouseholdLightColorScheme: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF0E5A60),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFADEBEF),
        onPrimaryContainer = Color(0xFF002022),
        secondary = Color(0xFF4A6365),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFCDE8EA),
        onSecondaryContainer = Color(0xFF051F21),
        tertiary = Color(0xFF6B5A3C),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFF4DDB8),
        onTertiaryContainer = Color(0xFF241904),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        background = Color(0xFFF6FAFA),
        onBackground = Color(0xFF171D1D),
        surface = Color(0xFFF6FAFA),
        onSurface = Color(0xFF171D1D),
        surfaceVariant = Color(0xFFDAE4E5),
        onSurfaceVariant = Color(0xFF3F4849),
        surfaceDim = Color(0xFFD7DBDB),
        surfaceBright = Color(0xFFF6FAFA),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF0F4F4),
        surfaceContainer = Color(0xFFEAEFEF),
        surfaceContainerHigh = Color(0xFFE5E9E9),
        surfaceContainerHighest = Color(0xFFDFE3E3),
        outline = Color(0xFF6F797A),
        outlineVariant = Color(0xFFBEC8C9),
    )

internal val HouseholdDarkColorScheme: ColorScheme =
    darkColorScheme(
        primary = Color(0xFF8CD3D8),
        onPrimary = Color(0xFF00363A),
        primaryContainer = Color(0xFF004F55),
        onPrimaryContainer = Color(0xFFADEBEF),
        secondary = Color(0xFFB1CBCE),
        onSecondary = Color(0xFF1C3436),
        secondaryContainer = Color(0xFF324B4D),
        onSecondaryContainer = Color(0xFFCDE8EA),
        tertiary = Color(0xFFD7C19E),
        onTertiary = Color(0xFF3A2D13),
        tertiaryContainer = Color(0xFF524327),
        onTertiaryContainer = Color(0xFFF4DDB8),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        background = Color(0xFF0F1415),
        onBackground = Color(0xFFDFE3E3),
        surface = Color(0xFF0F1415),
        onSurface = Color(0xFFDFE3E3),
        surfaceVariant = Color(0xFF3F4849),
        onSurfaceVariant = Color(0xFFBEC8C9),
        surfaceDim = Color(0xFF0F1415),
        surfaceBright = Color(0xFF353A3A),
        surfaceContainerLowest = Color(0xFF0A0F10),
        surfaceContainerLow = Color(0xFF171D1D),
        surfaceContainer = Color(0xFF1B2121),
        surfaceContainerHigh = Color(0xFF252B2B),
        surfaceContainerHighest = Color(0xFF303636),
        outline = Color(0xFF899393),
        outlineVariant = Color(0xFF3F4849),
    )

internal val HouseholdLightFinanceColors =
    HouseholdFinanceColors(
        income = Color(0xFF146C43),
        onIncome = Color(0xFFFFFFFF),
        incomeContainer = Color(0xFFD1F2DF),
        onIncomeContainer = Color(0xFF062919),
        expense = Color(0xFFB3261E),
        onExpense = Color(0xFFFFFFFF),
        expenseContainer = Color(0xFFFCE3E1),
        onExpenseContainer = Color(0xFF3E0B07),
        neutral = Color(0xFF4A6365),
        onNeutral = Color(0xFFFFFFFF),
        neutralContainer = Color(0xFFE5EBEB),
        onNeutralContainer = Color(0xFF1B2A2C),
        warning = Color(0xFF8A5300),
        onWarning = Color(0xFFFFFFFF),
        warningContainer = Color(0xFFFFE6BF),
        onWarningContainer = Color(0xFF331D00),
    )

internal val HouseholdDarkFinanceColors =
    HouseholdFinanceColors(
        income = Color(0xFF7AD8A5),
        onIncome = Color(0xFF003820),
        incomeContainer = Color(0xFF0D5233),
        onIncomeContainer = Color(0xFFD1F2DF),
        expense = Color(0xFFF2B8B5),
        onExpense = Color(0xFF601410),
        expenseContainer = Color(0xFF8C1D18),
        onExpenseContainer = Color(0xFFFCE3E1),
        neutral = Color(0xFFB1CBCE),
        onNeutral = Color(0xFF1C3436),
        neutralContainer = Color(0xFF273436),
        onNeutralContainer = Color(0xFFD6E6E8),
        warning = Color(0xFFFFCA7A),
        onWarning = Color(0xFF462A00),
        warningContainer = Color(0xFF5D3800),
        onWarningContainer = Color(0xFFFFE6BF),
    )

internal val LocalHouseholdFinanceColors =
    staticCompositionLocalOf { HouseholdLightFinanceColors }

internal fun resolveHouseholdColorScheme(
    context: Context,
    darkTheme: Boolean,
    useDynamicColor: Boolean,
): ColorScheme =
    if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (darkTheme) {
        HouseholdDarkColorScheme
    } else {
        HouseholdLightColorScheme
    }
