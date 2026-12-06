package io.github.tks18.pfetl.household.android.feature.transactions.expense

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.tks18.pfetl.household.android.BuildConfig
import io.github.tks18.pfetl.household.android.MainActivity
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.di.AndroidAppGraph
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroup
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountRawBalance
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.infrastructure.database.DatabaseKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ExpenseEntryScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val currencyCode = CurrencyCode.fromTrusted("INR")
    private val currencyId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
    private val accountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001")
    private val categoryId = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000001")

    @Test
    fun expense_launcher_filters_options_and_saves_a_rebate_to_the_excluded_account() {
        val activity = composeRule.activity
        activity.deleteDatabase(DatabaseKind.HOUSEHOLD.fileName)
        val graph = AndroidAppGraph.create(BuildConfig.VERSION_NAME, applicationContext = activity)
        seedDatabase(graph)
        composeRule.onNodeWithTag("transactions_add_expense_button").performScrollTo().performClick()
        waitForTag("expense_entry_amount_field")
        composeRule.onNodeWithTag("shell_navigation_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("expense_entry_title").assertIsDisplayed()
        composeRule.onNodeWithTag("expense_entry_amount_meaning").assertDoesNotExist()
        composeRule.onNodeWithTag("expense_entry_amount_field").performTextInput("-25.00")
        composeRule.onNodeWithText(activity.getString(R.string.expense_entry_rebate)).assertIsDisplayed()

        openSelector("expense_entry_category_selector")
        for (ineligible in listOf("Salary", "Hidden Expense", "Archived Expense")) {
            composeRule.onNodeWithText(ineligible).assertDoesNotExist()
        }
        composeRule.onNodeWithTag("expense_category_option_${categoryId.value}").performClick()

        openSelector("expense_entry_account_selector")
        for (ineligible in listOf("Hidden Wallet (INR)", "Archived Wallet (INR)")) {
            composeRule.onNodeWithText(ineligible).assertDoesNotExist()
        }
        composeRule.onNodeWithTag("expense_account_option_${accountId.value}").performClick()
        composeRule
            .onNodeWithText(activity.getString(R.string.expense_entry_excluded_totals))
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.activityRule.scenario.recreate()
        waitForTag("expense_entry_amount_field")
        composeRule
            .onNodeWithText(activity.getString(R.string.expense_entry_rebate))
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("expense_entry_save_button").performScrollTo().performClick()
        waitForTag("transactions_expense_saved_banner")
        val session = (graph.openTransactionSession() as AppResult.Success).value
        session.use {
            runBlocking {
                val result = it.accountBalances.getRawBalance(accountId)
                val balance = (result as AppResult.Success<AccountRawBalance>).value
                assertEquals(2_500L, balance.amount.minorUnits)
            }
        }
    }

    @Test
    fun large_text_exposes_rebate_meaning_and_scrolls_to_actions() {
        val activity = composeRule.activity
        val state =
            ExpenseEntryUiState(
                financialDate = HouseholdDate(2026, 5, 12),
                amountText = "-25.00",
                selectedAccountId = accountId,
                selectedCategoryId = categoryId,
                options =
                    ExpenseEntryOptions(
                        accounts =
                            listOf(ExpenseAccountOption(accountId, "Household checking", currencyCode, "₹", 2, true)),
                        categories = listOf(ExpenseCategoryOption(categoryId, "Groceries")),
                    ),
                isLoading = false,
                submissionError = "The ledger could not be written. Try again.",
            )
        composeRule.activityRule.scenario.onActivity {
            it.setContent {
                val currentDensity = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(currentDensity, fontScale = 2f)) {
                    HouseholdTheme(dynamicColor = false) {
                        Box(Modifier.width(360.dp)) {
                            ExpenseEntryScreen(uiState = state, onAction = {})
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithText(activity.getString(R.string.expense_entry_rebate)).assertIsDisplayed()
        composeRule
            .onNodeWithTag("expense_entry_submission_error")
            .performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Assertive))
        for (tag in listOf("expense_entry_save_button", "expense_entry_save_and_continue_button")) {
            composeRule
                .onNodeWithTag(tag)
                .performScrollTo()
                .assertIsDisplayed()
                .assertIsEnabled()
        }
    }

    private fun openSelector(tag: String) {
        composeRule.onNodeWithTag(tag).performScrollTo()
        composeRule
            .onNode(
                hasParent(hasTestTag(tag)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button),
            ).performClick()
    }

    private fun waitForTag(tag: String) {
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
    }

    private fun seedDatabase(graph: AndroidAppGraph) =
        runBlocking {
            val now = graph.clock.now()
            (graph.openCurrencySession() as AppResult.Success).value.use {
                val currency =
                    Currency(
                        currencyId,
                        currencyCode,
                        "Indian Rupee",
                        "₹",
                        2,
                        SymbolPosition.BEFORE,
                        CurrencyLifecycle.ACTIVE,
                        0,
                    )
                assertTrue(it.currencies.insert(currency) is AppResult.Success)
            }
            val group =
                (graph.openAccountGroupSession() as AppResult.Success).value.use {
                    (it.createAccountGroup("Expense accounts", sortOrder = 0) as AppResult.Success<AccountGroup>).value
                }
            val account =
                Account(
                    id = accountId,
                    name = "Excluded wallet",
                    groupId = group.id,
                    currencyId = currencyId,
                    classification = AccountClassification.ASSET,
                    behavior = AccountBehavior.STANDARD,
                    sortOrder = 0,
                    lifecycle = AccountLifecycle.ACTIVE,
                    visibleInSelectors = true,
                    includeInTotals = false,
                    createdAt = now,
                    updatedAt = now,
                )
            val category =
                Category(
                    id = categoryId,
                    name = "Groceries",
                    kind = CategoryKind.EXPENSE,
                    parentId = null,
                    sortOrder = 0,
                    lifecycle = CategoryLifecycle.ACTIVE,
                    visibleInSelectors = true,
                    createdAt = now,
                    updatedAt = now,
                )
            (graph.openAccountSession() as AppResult.Success).value.use {
                assertTrue(it.accounts.insert(account) is AppResult.Success)
                val hidden =
                    account.copy(
                        id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000002"),
                        name = "Hidden Wallet",
                        sortOrder = 1,
                        visibleInSelectors = false,
                    )
                val archived =
                    account.copy(
                        id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000003"),
                        name = "Archived Wallet",
                        sortOrder = 2,
                        lifecycle = AccountLifecycle.ARCHIVED,
                    )
                assertTrue(it.accounts.insert(hidden) is AppResult.Success)
                assertTrue(it.accounts.insert(archived) is AppResult.Success)
            }
            (graph.openCategorySession() as AppResult.Success).value.use {
                val hidden =
                    category.copy(
                        id = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000002"),
                        name = "Hidden Expense",
                        sortOrder = 1,
                        visibleInSelectors = false,
                    )
                val archived =
                    category.copy(
                        id = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000003"),
                        name = "Archived Expense",
                        sortOrder = 2,
                        lifecycle = CategoryLifecycle.ARCHIVED,
                    )
                assertTrue(it.createIncomeCategory("Salary", sortOrder = 0) is AppResult.Success)
                for (item in listOf(category, hidden, archived)) {
                    assertTrue(it.categories.insert(item) is AppResult.Success)
                }
            }
        }
}
