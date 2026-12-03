package io.github.tks18.pfetl.household.android.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.tks18.pfetl.household.android.ui.component.FinancialAmountSpecimenCard
import io.github.tks18.pfetl.household.android.ui.component.createSyntheticFinancialSpecimen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.max
import kotlin.math.min

@RunWith(RobolectricTestRunner::class)
class HouseholdThemeTokensTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun householdThemeInstallsTypographySpacingDimensionsAndTabularAmountRoles() {
        var installedTypographyMatch = false
        var spacingSnapshot: HouseholdSpacing? = null
        var dimensionsSnapshot: HouseholdDimensions? = null
        var rolesSnapshot: HouseholdTypographyRoles? = null

        composeRule.setContent {
            HouseholdTheme(dynamicColor = false) {
                installedTypographyMatch = MaterialTheme.typography == HouseholdTypography
                spacingSnapshot = HouseholdTheme.spacing
                dimensionsSnapshot = HouseholdTheme.dimensions
                rolesSnapshot = HouseholdTheme.typographyRoles
            }
        }

        assertTrue(installedTypographyMatch)
        assertEquals(HouseholdDefaultSpacing, spacingSnapshot)
        assertEquals(HouseholdDefaultDimensions, dimensionsSnapshot)

        val roles = requireNotNull(rolesSnapshot)
        assertEquals("tnum", roles.heroAmount.fontFeatureSettings)
        assertEquals("tnum", roles.standardAmount.fontFeatureSettings)
        assertEquals("tnum", roles.tabularAmount.fontFeatureSettings)
        assertEquals(null, roles.screenTitle.fontFeatureSettings)
    }

    @Test
    fun lightAndDarkSemanticFinanceColorsRetainWcagAaContrast() {
        assertContrastPairs(
            surface = HouseholdLightColorScheme.surface,
            financeColors = HouseholdLightFinanceColors,
        )
        assertContrastPairs(
            surface = HouseholdDarkColorScheme.surface,
            financeColors = HouseholdDarkFinanceColors,
        )
    }

    @Test
    fun compactWidthAnd200PercentFontSpecimenRemainsUnclippedAndAccessible() {
        val specimen = createSyntheticFinancialSpecimen(useLargeGroupedAmounts = true)

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 2.0f),
            ) {
                HouseholdTheme(dynamicColor = false) {
                    Box(modifier = Modifier.width(360.dp)) {
                        FinancialAmountSpecimenCard(specimen = specimen)
                    }
                }
            }
        }

        val heroNode = composeRule.onNodeWithTag("specimen_hero_amount")
        heroNode.assertIsDisplayed()
        val heroSemantics = heroNode.fetchSemanticsNode()
        assertEquals(
            specimen.heroAmount.accessibilityText,
            heroSemantics.config[SemanticsProperties.ContentDescription].single(),
        )
        assertTrue(heroSemantics.boundsInRoot.width > 0f)
        val maxWidthPx = with(composeRule.density) { 360.dp.toPx() }
        assertTrue(heroSemantics.boundsInRoot.right <= maxWidthPx + 1f)

        val incomeSemantics =
            composeRule
                .onNodeWithTag("specimen_income_badge")
                .assertIsDisplayed()
                .fetchSemanticsNode()
        val incomeDesc = incomeSemantics.config[SemanticsProperties.ContentDescription].single()
        assertTrue(incomeDesc.contains("Income"))
        assertTrue(incomeDesc.contains(specimen.inflowAmount.accessibilityText))

        val expenseSemantics =
            composeRule
                .onNodeWithTag("specimen_expense_badge")
                .assertIsDisplayed()
                .fetchSemanticsNode()
        val expenseDesc = expenseSemantics.config[SemanticsProperties.ContentDescription].single()
        assertTrue(expenseDesc.contains("Expense"))
        assertTrue(expenseDesc.contains(specimen.outflowAmount.accessibilityText))
    }

    private fun assertContrastPairs(
        surface: Color,
        financeColors: HouseholdFinanceColors,
    ) {
        val pairs =
            listOf(
                financeColors.income to surface,
                financeColors.onIncome to financeColors.income,
                financeColors.onIncomeContainer to financeColors.incomeContainer,
                financeColors.expense to surface,
                financeColors.onExpense to financeColors.expense,
                financeColors.onExpenseContainer to financeColors.expenseContainer,
                financeColors.neutral to surface,
                financeColors.onNeutral to financeColors.neutral,
                financeColors.onNeutralContainer to financeColors.neutralContainer,
                financeColors.warning to surface,
                financeColors.onWarning to financeColors.warning,
                financeColors.onWarningContainer to financeColors.warningContainer,
            )
        pairs.forEach { (foreground, background) ->
            val ratio = contrastRatio(foreground, background)
            assertTrue("Expected WCAG AA contrast >= 4.5, got $ratio", ratio >= 4.5)
        }
    }

    private fun contrastRatio(
        first: Color,
        second: Color,
    ): Double {
        val l1 = first.luminance().toDouble()
        val l2 = second.luminance().toDouble()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }
}
