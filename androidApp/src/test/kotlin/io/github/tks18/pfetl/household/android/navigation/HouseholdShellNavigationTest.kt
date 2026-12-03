package io.github.tks18.pfetl.household.android.navigation

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.tks18.pfetl.household.android.BuildConfig
import io.github.tks18.pfetl.household.android.MainActivity
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.ui.component.HouseholdAppScaffold
import io.github.tks18.pfetl.household.android.ui.haptics.HapticIntent
import io.github.tks18.pfetl.household.android.ui.haptics.HouseholdHaptics
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.foundation.BootstrapMetadata
import io.github.tks18.pfetl.household.platform.contract.PlatformInfo
import io.github.tks18.pfetl.household.platform.contract.PlatformKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HouseholdShellNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun appStartsOnTransactionsDestinationWithUniqueAccessibleNavItems() {
        val context = composeRule.activity

        composeRule
            .onNodeWithTag("shell_top_bar_title")
            .assertTextEquals(context.getString(R.string.screen_title_transactions))
        composeRule
            .onNodeWithText(context.getString(R.string.transactions_placeholder_title))
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(context.getString(R.string.accounts_placeholder_title))
            .assertDoesNotExist()
        composeRule
            .onNodeWithText(context.getString(R.string.analytics_placeholder_title))
            .assertDoesNotExist()
        composeRule
            .onNodeWithText(context.getString(R.string.settings_placeholder_title))
            .assertDoesNotExist()

        composeRule
            .onNodeWithTag("nav_destination_TRANSACTIONS")
            .assertIsDisplayed()
            .assertIsSelected()
        composeRule
            .onNodeWithTag("nav_destination_ACCOUNTS")
            .assertIsDisplayed()
            .assertIsNotSelected()
        composeRule
            .onNodeWithTag("nav_destination_ANALYTICS")
            .assertIsDisplayed()
            .assertIsNotSelected()
        composeRule
            .onNodeWithTag("nav_destination_SETTINGS")
            .assertIsDisplayed()
            .assertIsNotSelected()

        val descriptions =
            TopLevelDestination.entries.map { destination ->
                val node =
                    composeRule
                        .onNodeWithTag("nav_destination_${destination.name}")
                        .fetchSemanticsNode()
                node.config[SemanticsProperties.ContentDescription].single()
            }
        assertEquals(4, descriptions.toSet().size)
        assertEquals(
            TopLevelDestination.entries.map { context.getString(it.contentDescriptionRes) },
            descriptions,
        )
    }

    @Test
    fun selectingEachTopLevelDestinationSwitchesContentOnce() {
        val context = composeRule.activity

        composeRule.onNodeWithTag("nav_destination_ACCOUNTS").performClick()
        composeRule
            .onNodeWithTag("shell_top_bar_title")
            .assertTextEquals(context.getString(R.string.screen_title_accounts))
        composeRule
            .onNodeWithText(context.getString(R.string.accounts_placeholder_title))
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(context.getString(R.string.transactions_placeholder_title))
            .assertDoesNotExist()
        composeRule.onNodeWithTag("nav_destination_ACCOUNTS").assertIsSelected()
        composeRule.onNodeWithTag("nav_destination_TRANSACTIONS").assertIsNotSelected()

        composeRule.onNodeWithTag("nav_destination_ANALYTICS").performClick()
        composeRule
            .onNodeWithTag("shell_top_bar_title")
            .assertTextEquals(context.getString(R.string.screen_title_analytics))
        composeRule
            .onNodeWithText(context.getString(R.string.analytics_placeholder_title))
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(context.getString(R.string.accounts_placeholder_title))
            .assertDoesNotExist()
        composeRule.onNodeWithTag("nav_destination_ANALYTICS").assertIsSelected()

        composeRule.onNodeWithTag("nav_destination_SETTINGS").performClick()
        composeRule
            .onNodeWithTag("shell_top_bar_title")
            .assertTextEquals(context.getString(R.string.screen_title_settings))
        composeRule
            .onNodeWithText(context.getString(R.string.settings_placeholder_title))
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(BuildConfig.VERSION_NAME, substring = true)
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(context.getString(R.string.analytics_placeholder_title))
            .assertDoesNotExist()
        composeRule.onNodeWithTag("nav_destination_SETTINGS").assertIsSelected()

        composeRule.onNodeWithTag("nav_destination_TRANSACTIONS").performClick()
        composeRule
            .onNodeWithTag("shell_top_bar_title")
            .assertTextEquals(context.getString(R.string.screen_title_transactions))
        composeRule
            .onNodeWithText(context.getString(R.string.transactions_placeholder_title))
            .assertIsDisplayed()
        composeRule.onNodeWithTag("nav_destination_TRANSACTIONS").assertIsSelected()
    }

    @Test
    fun compactWidthAnd200PercentFontScaleKeepCriticalShellLabelsVisible() {
        val context = composeRule.activity
        val metadata =
            BootstrapMetadata.create(
                versionName = BuildConfig.VERSION_NAME,
                platform =
                    PlatformInfo(
                        kind = PlatformKind.ANDROID,
                        runtimeLabel = "Android API 37",
                        isAuthoritativeWriter = true,
                    ),
            )

        composeRule.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(density = baseDensity.density, fontScale = 2.0f),
                ) {
                    HouseholdTheme(dynamicColor = false) {
                        Box(modifier = Modifier.width(360.dp)) {
                            HouseholdAppScaffold(metadata = metadata)
                        }
                    }
                }
            }
        }

        val topTitle = composeRule.onNodeWithTag("shell_top_bar_title").assertIsDisplayed().fetchSemanticsNode()
        assertTrue(topTitle.boundsInRoot.height > 0f)
        composeRule
            .onNodeWithText(context.getString(R.string.transactions_placeholder_title))
            .assertIsDisplayed()
        TopLevelDestination.entries.forEach { destination ->
            composeRule
                .onNodeWithTag("nav_destination_${destination.name}")
                .assertIsDisplayed()
        }
    }

    @Test
    fun rapidDestinationSwitchingAndReducedMotionRemainResponsive() {
        val context = composeRule.activity
        val metadata =
            BootstrapMetadata.create(
                versionName = BuildConfig.VERSION_NAME,
                platform =
                    PlatformInfo(
                        kind = PlatformKind.ANDROID,
                        runtimeLabel = "Android API 37",
                        isAuthoritativeWriter = true,
                    ),
            )

        composeRule.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                HouseholdTheme(dynamicColor = false, reducedMotion = true) {
                    HouseholdAppScaffold(metadata = metadata)
                }
            }
        }

        composeRule.onNodeWithTag("nav_destination_ACCOUNTS").performClick()
        composeRule.onNodeWithTag("nav_destination_ANALYTICS").performClick()
        composeRule.onNodeWithTag("nav_destination_SETTINGS").performClick()
        composeRule.onNodeWithTag("nav_destination_ACCOUNTS").performClick()

        composeRule
            .onNodeWithTag("shell_top_bar_title")
            .assertTextEquals(context.getString(R.string.screen_title_accounts))
        composeRule
            .onNodeWithText(context.getString(R.string.accounts_placeholder_title))
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(context.getString(R.string.settings_placeholder_title))
            .assertDoesNotExist()
    }

    @Test
    fun topLevelNavigationRemainsSilentWhileSettingsRuntimeActionConfirmsWithHaptic() {
        val context = composeRule.activity
        val metadata =
            BootstrapMetadata.create(
                versionName = BuildConfig.VERSION_NAME,
                platform =
                    PlatformInfo(
                        kind = PlatformKind.ANDROID,
                        runtimeLabel = "Android API 37",
                        isAuthoritativeWriter = true,
                    ),
            )
        val recordedIntents = mutableListOf<HapticIntent>()

        composeRule.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                HouseholdTheme(
                    dynamicColor = false,
                    haptics = HouseholdHaptics { intent -> recordedIntents.add(intent) },
                ) {
                    HouseholdAppScaffold(metadata = metadata)
                }
            }
        }

        composeRule.onNodeWithTag("nav_destination_ACCOUNTS").performClick()
        composeRule.onNodeWithTag("nav_destination_ANALYTICS").performClick()
        composeRule.onNodeWithTag("nav_destination_SETTINGS").performClick()
        assertTrue(recordedIntents.isEmpty())

        composeRule.onNodeWithTag("shell_footer_action").performClick()
        composeRule
            .onNodeWithTag("shell_footer_status")
            .assertTextEquals(context.getString(R.string.settings_runtime_copied_status))
        assertEquals(listOf(HapticIntent.CONFIRMATION), recordedIntents)
    }
}
