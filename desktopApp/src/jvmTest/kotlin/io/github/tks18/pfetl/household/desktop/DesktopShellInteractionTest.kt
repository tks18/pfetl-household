package io.github.tks18.pfetl.household.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.tks18.pfetl.household.desktop.navigation.DesktopDestination
import io.github.tks18.pfetl.household.desktop.ui.component.HouseholdDesktopApp
import io.github.tks18.pfetl.household.desktop.ui.theme.DesktopDimensions
import io.github.tks18.pfetl.household.desktop.ui.theme.DesktopThemeMode
import io.github.tks18.pfetl.household.foundation.BootstrapMetadata
import io.github.tks18.pfetl.household.platform.contract.PlatformInfo
import io.github.tks18.pfetl.household.platform.contract.PlatformKind
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DesktopShellInteractionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val testMetadata =
        BootstrapMetadata.create(
            versionName = DesktopBuildConfig.VERSION_NAME,
            platform =
                PlatformInfo(
                    kind = PlatformKind.DESKTOP_JVM,
                    runtimeLabel = "Windows 11 JVM",
                    isAuthoritativeWriter = false,
                ),
        )

    @Test
    fun launchDefaultsToOverviewPlaceholderAndReadOnlyMode() {
        composeRule.setContent {
            Box(modifier = Modifier.size(1200.dp, 760.dp)) {
                HouseholdDesktopApp(metadata = testMetadata)
            }
        }

        composeRule
            .onNodeWithTag("desktop_header_title")
            .assertIsDisplayed()
            .assertTextEquals(DesktopDestination.OVERVIEW.label)
        composeRule
            .onNodeWithTag("desktop_placeholder_title")
            .assertIsDisplayed()
            .assertTextEquals(DesktopDestination.OVERVIEW.placeholderTitle)
        composeRule
            .onNodeWithText("Awaiting verified snapshot")
            .assertIsDisplayed()
        composeRule
            .onNodeWithTag("desktop_readonly_chip")
            .assertIsDisplayed()
        composeRule
            .onNodeWithTag("desktop_readonly_explanation")
            .assertDoesNotExist()

        composeRule
            .onNodeWithTag(DesktopDestination.OVERVIEW.navTestTag)
            .assertIsDisplayed()
            .assertIsSelected()

        DesktopDestination.entries
            .filter { it != DesktopDestination.OVERVIEW }
            .forEach { destination ->
                composeRule
                    .onNodeWithTag(destination.navTestTag)
                    .assertIsDisplayed()
                    .assertIsNotSelected()
            }

        val descriptions =
            DesktopDestination.entries.map { destination ->
                composeRule
                    .onNodeWithTag(destination.navTestTag)
                    .fetchSemanticsNode()
                    .config[SemanticsProperties.ContentDescription]
                    .single()
            }
        assertEquals(DesktopDestination.entries.size, descriptions.toSet().size)

        listOf("Add transaction", "Edit", "Delete", "Create account", "Save").forEach { forbiddenLabel ->
            composeRule.onNodeWithText(forbiddenLabel).assertDoesNotExist()
        }
    }

    @Test
    fun clickingEachWorkspaceNavItemSwitchesHeaderAndPlaceholder() {
        composeRule.setContent {
            Box(modifier = Modifier.size(1200.dp, 760.dp)) {
                HouseholdDesktopApp(metadata = testMetadata)
            }
        }

        val sequence =
            listOf(
                DesktopDestination.TRANSACTIONS,
                DesktopDestination.ACCOUNTS,
                DesktopDestination.ANALYTICS,
                DesktopDestination.EVIDENCE,
                DesktopDestination.OVERVIEW,
            )

        sequence.forEach { destination ->
            composeRule.onNodeWithTag(destination.navTestTag).performClick()

            composeRule
                .onNodeWithTag("desktop_header_title")
                .assertTextEquals(destination.label)
            composeRule
                .onNodeWithTag("desktop_placeholder_title")
                .assertTextEquals(destination.placeholderTitle)
            composeRule
                .onNodeWithTag("desktop_workspace_${destination.name}")
                .assertIsDisplayed()
            composeRule
                .onNodeWithTag(destination.navTestTag)
                .assertIsSelected()
        }
    }

    @Test
    fun keyboardTabTraversalAndEnterSpaceActivationOperateShellControls() {
        composeRule.setContent {
            Box(modifier = Modifier.size(1200.dp, 760.dp)) {
                HouseholdDesktopApp(metadata = testMetadata)
            }
        }

        composeRule.onNodeWithTag(DesktopDestination.OVERVIEW.navTestTag).requestFocus()
        composeRule.onNodeWithTag(DesktopDestination.OVERVIEW.navTestTag).assertIsFocused()

        composeRule.onNodeWithTag(DesktopDestination.OVERVIEW.navTestTag).performKeyInput {
            pressKey(Key.Tab)
        }
        composeRule.onNodeWithTag(DesktopDestination.TRANSACTIONS.navTestTag).assertIsFocused()
        composeRule.onNodeWithTag(DesktopDestination.TRANSACTIONS.navTestTag).performKeyInput {
            pressKey(Key.Enter)
        }
        composeRule
            .onNodeWithTag("desktop_header_title")
            .assertTextEquals(DesktopDestination.TRANSACTIONS.label)
        composeRule.onNodeWithTag(DesktopDestination.TRANSACTIONS.navTestTag).assertIsSelected()

        composeRule.onNodeWithTag(DesktopDestination.TRANSACTIONS.navTestTag).performKeyInput {
            pressKey(Key.Tab)
        }
        composeRule.onNodeWithTag(DesktopDestination.ACCOUNTS.navTestTag).assertIsFocused()
        composeRule.onNodeWithTag(DesktopDestination.ACCOUNTS.navTestTag).performKeyInput {
            pressKey(Key.Spacebar)
        }
        composeRule
            .onNodeWithTag("desktop_header_title")
            .assertTextEquals(DesktopDestination.ACCOUNTS.label)
        composeRule.onNodeWithTag(DesktopDestination.ACCOUNTS.navTestTag).assertIsSelected()

        // Tab through remaining nav items to reach Read-only companion chip
        composeRule.onNodeWithTag(DesktopDestination.ACCOUNTS.navTestTag).performKeyInput {
            pressKey(Key.Tab)
        }
        composeRule.onNodeWithTag(DesktopDestination.ANALYTICS.navTestTag).assertIsFocused()
        composeRule.onNodeWithTag(DesktopDestination.ANALYTICS.navTestTag).performKeyInput {
            pressKey(Key.Tab)
        }
        composeRule.onNodeWithTag(DesktopDestination.EVIDENCE.navTestTag).assertIsFocused()
        composeRule.onNodeWithTag(DesktopDestination.EVIDENCE.navTestTag).performKeyInput {
            pressKey(Key.Tab)
        }

        composeRule.onNodeWithTag("desktop_readonly_chip").assertIsFocused()
        composeRule.onNodeWithTag("desktop_readonly_chip").performKeyInput {
            pressKey(Key.Spacebar)
        }
        composeRule
            .onNodeWithTag("desktop_readonly_explanation")
            .assertIsDisplayed()

        composeRule.onNodeWithTag("desktop_readonly_chip").performKeyInput {
            pressKey(Key.Tab)
        }
        composeRule.onNodeWithTag("desktop_theme_toggle").assertIsFocused()
        composeRule.onNodeWithTag("desktop_theme_toggle").performKeyInput {
            pressKey(Key.Enter)
        }
        composeRule.onNodeWithText("Theme: Light").assertIsDisplayed()

        composeRule.onNodeWithTag("desktop_theme_toggle").performKeyInput {
            withKeyDown(Key.ShiftLeft) {
                pressKey(Key.Tab)
            }
        }
        composeRule.onNodeWithTag("desktop_readonly_chip").assertIsFocused()
    }

    @Test
    fun narrowMinimumWindowUsesCompactRailWithoutClippingNavItems() {
        composeRule.setContent {
            Box(modifier = Modifier.size(760.dp, 540.dp)) {
                HouseholdDesktopApp(metadata = testMetadata)
            }
        }

        composeRule.onNodeWithTag("desktop_nav_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("desktop_nav_sidebar").assertDoesNotExist()

        DesktopDestination.entries.forEach { destination ->
            composeRule
                .onNodeWithTag(destination.navTestTag)
                .performScrollTo()
                .assertIsDisplayed()
        }

        composeRule.onNodeWithTag(DesktopDestination.EVIDENCE.navTestTag).performClick()
        composeRule
            .onNodeWithTag("desktop_header_title")
            .assertTextEquals(DesktopDestination.EVIDENCE.label)
        composeRule
            .onNodeWithTag("desktop_placeholder_title")
            .assertIsDisplayed()

        val statusBounds =
            composeRule
                .onNodeWithTag("desktop_workspace_status_card")
                .fetchSemanticsNode()
                .boundsInRoot
        val readinessBounds =
            composeRule
                .onNodeWithTag("desktop_workspace_readiness_card")
                .fetchSemanticsNode()
                .boundsInRoot
        assertTrue(
            statusBounds.bottom <= readinessBounds.top,
            "Expected stacked workspace cards in narrow window ($statusBounds vs $readinessBounds)",
        )
    }

    @Test
    fun ultrawideWindowShowsSidebarAndCapsWorkspaceWidth() {
        val dimensions = DesktopDimensions()

        composeRule.setContent {
            Box(modifier = Modifier.size(1600.dp, 900.dp)) {
                HouseholdDesktopApp(metadata = testMetadata)
            }
        }

        composeRule.onNodeWithTag("desktop_nav_sidebar").assertIsDisplayed()
        composeRule.onNodeWithTag("desktop_nav_rail").assertDoesNotExist()

        val containerNode =
            composeRule
                .onNodeWithTag("desktop_workspace_container")
                .fetchSemanticsNode()
        val widthPx = containerNode.boundsInRoot.width
        val maxWidthPx = with(composeRule.density) { dimensions.workspaceMaxWidth.toPx() }
        assertTrue(
            widthPx <= maxWidthPx + 1f,
            "Expected workspace container width $widthPx px <= $maxWidthPx px",
        )

        val statusBounds =
            composeRule
                .onNodeWithTag("desktop_workspace_status_card")
                .fetchSemanticsNode()
                .boundsInRoot
        val readinessBounds =
            composeRule
                .onNodeWithTag("desktop_workspace_readiness_card")
                .fetchSemanticsNode()
                .boundsInRoot
        assertTrue(
            statusBounds.right <= readinessBounds.left,
            "Expected side-by-side workspace cards in wide window ($statusBounds vs $readinessBounds)",
        )
    }

    @Test
    fun lightDarkThemesAndLargeFontScaleRenderWithoutClipping() {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 1.35f)) {
                Box(modifier = Modifier.size(1024.dp, 720.dp)) {
                    HouseholdDesktopApp(
                        metadata = testMetadata,
                        initialThemeMode = DesktopThemeMode.DARK,
                    )
                }
            }
        }

        composeRule.onNodeWithText("Theme: Dark").assertIsDisplayed()
        composeRule.onNodeWithTag("desktop_header_title").assertIsDisplayed()
        composeRule.onNodeWithTag("desktop_placeholder_title").assertIsDisplayed()

        composeRule.onNodeWithTag("desktop_theme_toggle").performClick()
        composeRule.onNodeWithText("Theme: System").assertIsDisplayed()

        composeRule.onNodeWithTag("desktop_theme_toggle").performClick()
        composeRule.onNodeWithText("Theme: Light").assertIsDisplayed()
        composeRule.onNodeWithTag("desktop_placeholder_title").assertIsDisplayed()
    }
}
