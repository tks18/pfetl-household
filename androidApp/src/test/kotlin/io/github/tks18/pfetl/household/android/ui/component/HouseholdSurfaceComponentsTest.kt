package io.github.tks18.pfetl.household.android.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.tks18.pfetl.household.android.ui.haptics.HapticIntent
import io.github.tks18.pfetl.household.android.ui.haptics.HouseholdHaptics
import io.github.tks18.pfetl.household.android.ui.presentation.FormattedFinancialText
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HouseholdSurfaceComponentsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun householdListRowWithoutOnClickHasNoClickSemantics() {
        composeRule.setContent {
            HouseholdTheme(dynamicColor = false) {
                HouseholdListRow(
                    headline = "Informational item",
                    supportingText = "Read-only summary",
                    trailingPrimary = "₹1,200.00",
                    modifier = Modifier.testTag("info_row"),
                )
            }
        }

        val node = composeRule.onNodeWithTag("info_row")
        node.assertIsDisplayed()
        node.assertHasNoClickAction()
        val semantics = node.fetchSemanticsNode()
        assertFalse(SemanticsActions.OnClick in semantics.config)
        assertFalse(SemanticsProperties.Role in semantics.config)
    }

    @Test
    fun householdListRowWithOnClickExposesSingle48DpTargetAndEmitsNoDefaultHaptic() {
        var clickCount = 0
        val recordedHaptics = mutableListOf<HapticIntent>()

        composeRule.setContent {
            HouseholdTheme(
                dynamicColor = false,
                haptics = HouseholdHaptics { intent -> recordedHaptics.add(intent) },
            ) {
                HouseholdListRow(
                    headline = "Actionable item",
                    trailingPrimary = "Open",
                    showTrailingChevron = true,
                    onClick = { clickCount += 1 },
                    modifier = Modifier.testTag("action_row"),
                )
            }
        }

        val node = composeRule.onNodeWithTag("action_row")
        node.assertIsDisplayed()
        node.assertHasClickAction()
        node.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))

        val minHeightPx = with(composeRule.density) { 48.dp.toPx() }
        val bounds = node.fetchSemanticsNode().boundsInRoot
        assertTrue("Expected row height >= $minHeightPx, was ${bounds.height}", bounds.height >= minHeightPx)

        node.performClick()
        assertEquals(1, clickCount)
        assertTrue(recordedHaptics.isEmpty())
    }

    @Test
    fun householdListRowRemainsUnclippedAt200PercentFontAnd360DpWidth() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 2.0f),
            ) {
                HouseholdTheme(dynamicColor = false) {
                    Box(modifier = Modifier.width(360.dp)) {
                        HouseholdListRow(
                            headline = "Monthly household grocery budget",
                            supportingText = "Primary joint ledger",
                            leadingContent = {
                                androidx.compose.material3.Icon(
                                    imageVector = Icons.Rounded.AccountBalance,
                                    contentDescription = null,
                                )
                            },
                            trailingPrimary = "-₹45,678.90",
                            trailingPrimaryAccessibilityText = "minus 45,678.90 INR",
                            trailingSecondary = "Posted",
                            trailingTone = HouseholdMetricTone.EXPENSE,
                            modifier = Modifier.testTag("scaled_row"),
                        )
                    }
                }
            }
        }

        val maxWidthPx = with(composeRule.density) { 360.dp.toPx() }
        val rowSemantics = composeRule.onNodeWithTag("scaled_row").assertIsDisplayed().fetchSemanticsNode()
        assertTrue(rowSemantics.boundsInRoot.right <= maxWidthPx + 1f)

        val headlineNode =
            composeRule
                .onNodeWithText("Monthly household grocery budget", useUnmergedTree = true)
                .fetchSemanticsNode()
        val trailingNode =
            composeRule
                .onNodeWithText("-₹45,678.90", useUnmergedTree = true)
                .fetchSemanticsNode()
        assertTrue(headlineNode.boundsInRoot.width > 0f)
        assertTrue(headlineNode.boundsInRoot.right <= maxWidthPx + 1f)
        assertTrue(trailingNode.boundsInRoot.right <= maxWidthPx + 1f)
        assertTrue(trailingNode.boundsInRoot.top >= headlineNode.boundsInRoot.bottom)

        val desc = rowSemantics.config[SemanticsProperties.ContentDescription].single()
        assertTrue(desc.contains("Expense"))
        assertTrue(desc.contains("minus 45,678.90 INR"))
    }

    @Test
    fun errorStateWithRetryExposesSingleActionWhileWithoutRetryHasNone() {
        var retryCount = 0
        var includeRetry by mutableStateOf(true)

        composeRule.setContent {
            HouseholdTheme(dynamicColor = false) {
                HouseholdErrorState(
                    title = "Could not open section",
                    message = "Check local state and try again.",
                    retryLabel = if (includeRetry) "Try again" else null,
                    onRetry = if (includeRetry) ({ retryCount += 1 }) else null,
                )
            }
        }

        val retryButtons = composeRule.onAllNodesWithText("Try again").fetchSemanticsNodes()
        assertEquals(1, retryButtons.size)
        composeRule.onNodeWithText("Try again").assertHasClickAction().performClick()
        assertEquals(1, retryCount)

        includeRetry = false
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Try again").assertDoesNotExist()
        val clickableNodes =
            composeRule
                .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
                .fetchSemanticsNodes()
        assertTrue(clickableNodes.isEmpty())
    }

    @Test
    fun loadingStateExposesIndeterminateProgressSemantics() {
        composeRule.setContent {
            HouseholdTheme(dynamicColor = false, reducedMotion = true) {
                HouseholdLoadingState(
                    message = "Preparing view…",
                )
            }
        }

        composeRule
            .onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))
            .assertIsDisplayed()
        composeRule.onNodeWithText("Preparing view…").assertIsDisplayed()
    }

    @Test
    fun emptyAndUnavailableStatesStayReadableAt200PercentFont() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 2.0f),
            ) {
                HouseholdTheme(dynamicColor = false) {
                    Column(modifier = Modifier.width(360.dp)) {
                        HouseholdEmptyState(
                            title = "Nothing recorded yet",
                            supportingText = "Entries appear here once saved.",
                        )
                        HouseholdUnavailableState(
                            title = "Planned section",
                            supportingText = "Awaits upcoming persistence milestone.",
                            statusLabel = "Planned",
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("Nothing recorded yet").assertIsDisplayed()
        composeRule.onNodeWithText("Entries appear here once saved.").assertIsDisplayed()
        composeRule.onNodeWithText("Planned section").assertIsDisplayed()
        composeRule.onNodeWithText("Planned").assertIsDisplayed()

        val clickableNodes =
            composeRule
                .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
                .fetchSemanticsNodes()
        assertTrue(clickableNodes.isEmpty())
    }

    @Test
    fun summaryMetricConveysSemanticToneAndCountsBeyondColorAlone() {
        composeRule.setContent {
            HouseholdTheme(dynamicColor = false) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HouseholdSummaryMetric(
                        label = "Net balance",
                        value = FormattedFinancialText("₹100.00", "100.00 Indian rupees"),
                        tone = HouseholdMetricTone.NEUTRAL,
                        modifier = Modifier.testTag("metric_neutral"),
                    )
                    HouseholdSummaryMetric(
                        label = "Inflow",
                        value = FormattedFinancialText("+₹500.00", "plus 500.00 Indian rupees"),
                        tone = HouseholdMetricTone.INCOME,
                        modifier = Modifier.testTag("metric_income"),
                    )
                    HouseholdSummaryMetric(
                        label = "Outflow",
                        value = FormattedFinancialText("-₹250.00", "minus 250.00 Indian rupees"),
                        tone = HouseholdMetricTone.EXPENSE,
                        modifier = Modifier.testTag("metric_expense"),
                    )
                    HouseholdSummaryMetric(
                        label = "Budget alert",
                        valueText = "92%",
                        valueAccessibilityText = "92 percent",
                        tone = HouseholdMetricTone.WARNING,
                        modifier = Modifier.testTag("metric_warning"),
                    )
                }
            }
        }

        val expectedRoles =
            listOf(
                "metric_neutral" to "Neutral",
                "metric_income" to "Income",
                "metric_expense" to "Expense",
                "metric_warning" to "Warning",
            )
        expectedRoles.forEach { (tag, expectedRole) ->
            val node = composeRule.onNodeWithTag(tag).assertIsDisplayed().fetchSemanticsNode()
            val desc = node.config[SemanticsProperties.ContentDescription].single()
            assertTrue("Expected '$desc' to include semantic role '$expectedRole'", desc.contains(expectedRole))
        }
    }

    @Test
    fun sectionHeaderMarksHeadingAndGuardsOptionalTrailingAction() {
        var actionClicks = 0
        var showAction by mutableStateOf(false)

        composeRule.setContent {
            HouseholdTheme(dynamicColor = false) {
                HouseholdSectionHeader(
                    title = "Recent items",
                    supportingText = "Grouped chronologically",
                    actionLabel = if (showAction) "View all" else null,
                    onActionClick = if (showAction) ({ actionClicks += 1 }) else null,
                )
            }
        }

        val headingNode = composeRule.onNodeWithText("Recent items").assertIsDisplayed().fetchSemanticsNode()
        assertTrue(SemanticsProperties.Heading in headingNode.config)
        composeRule.onNodeWithText("View all").assertDoesNotExist()

        showAction = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText("View all").assertHasClickAction().performClick()
        assertEquals(1, actionClicks)
    }

    @Test
    fun householdScreenSupportsFixedContainersAndSurfaceStateReplacement() {
        var showEmptyState by mutableStateOf(false)

        composeRule.setContent {
            HouseholdTheme(dynamicColor = false) {
                HouseholdScreen(
                    title = "Fixed container screen",
                    scrollable = false,
                    surfaceState =
                        if (showEmptyState) {
                            {
                                HouseholdEmptyState(
                                    title = "No rows",
                                    supportingText = "Nothing to display.",
                                )
                            }
                        } else {
                            null
                        },
                ) {
                    LazyColumn {
                        item {
                            Text(text = "Lazy item one")
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithText("Fixed container screen").assertIsDisplayed()
        composeRule.onNodeWithText("Lazy item one").assertIsDisplayed()
        composeRule.onNodeWithText("No rows").assertDoesNotExist()

        showEmptyState = true
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Fixed container screen").assertIsDisplayed()
        composeRule.onNodeWithText("No rows").assertIsDisplayed()
        composeRule.onNodeWithText("Lazy item one").assertDoesNotExist()
    }
}
