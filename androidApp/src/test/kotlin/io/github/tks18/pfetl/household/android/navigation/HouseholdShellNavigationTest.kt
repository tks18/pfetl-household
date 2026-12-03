package io.github.tks18.pfetl.household.android.navigation

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.tks18.pfetl.household.android.BuildConfig
import io.github.tks18.pfetl.household.android.MainActivity
import io.github.tks18.pfetl.household.android.R
import org.junit.Assert.assertEquals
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
}
