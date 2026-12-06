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
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionCurrencyOption
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxInputMode
import io.github.tks18.pfetl.household.android.ui.component.HouseholdAppScaffold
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
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeDerivation
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.infrastructure.database.DatabaseKind
import kotlinx.coroutines.Dispatchers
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

    @Test
    fun cross_currency_expense_persists_account_balance_and_exchange_fact_to_sqlite() {
        val activity = composeRule.activity
        activity.deleteDatabase(DatabaseKind.HOUSEHOLD.fileName)
        val fixedTxId = TransactionId.fromTrusted("50000000-0000-0000-0000-000000000088")
        val baseGraph =
            AndroidAppGraph.create(
                versionName = BuildConfig.VERSION_NAME,
                mainDispatcher = Dispatchers.Unconfined,
                applicationContext = activity,
            )
        val graph =
            AndroidAppGraph(
                versionName = baseGraph.versionName,
                platformInfo = baseGraph.platformInfo,
                clock = baseGraph.clock,
                idGenerator = { fixedTxId.value },
                dispatchers = baseGraph.dispatchers,
                logger = baseGraph.logger,
                databaseDriverFactory = baseGraph.databaseDriverFactory,
            )
        seedDatabase(graph, includeUsd = true)

        composeRule.activityRule.scenario.onActivity {
            it.setContent {
                HouseholdTheme(dynamicColor = false) {
                    HouseholdAppScaffold(
                        metadata = graph.bootstrapMetadata,
                        appGraph = graph,
                    )
                }
            }
        }

        composeRule.onNodeWithTag("transactions_add_expense_button").performScrollTo().performClick()
        waitForTag("expense_entry_amount_field")
        composeRule.onNodeWithTag("expense_entry_amount_field").performTextInput("50.00")

        openSelector("expense_entry_category_selector")
        composeRule.onNodeWithTag("expense_category_option_${categoryId.value}").performClick()

        openSelector("expense_entry_account_selector")
        composeRule.onNodeWithTag("expense_account_option_${accountId.value}").performClick()

        openSelector("expense_entry_currency_selector")
        composeRule.onNodeWithTag("expense_currency_option_USD").performClick()

        composeRule.onNodeWithTag("expense_entry_fx_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("expense_entry_fx_mode_rate").performScrollTo().performClick()
        composeRule.onNodeWithTag("expense_entry_fx_rate_field").performScrollTo().performTextInput("85.50")
        composeRule
            .onNodeWithTag("expense_entry_fx_preview")
            .performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))

        composeRule.onNodeWithTag("expense_entry_save_button").performScrollTo().performClick()
        waitForTag("transactions_expense_saved_banner")

        (graph.openTransactionSession() as AppResult.Success).value.use { session ->
            runBlocking {
                val balance =
                    (session.accountBalances.getRawBalance(accountId) as AppResult.Success<AccountRawBalance>).value
                assertEquals(-427_500L, balance.amount.minorUnits)

                val persisted = (session.transactions.getWithExchangeFact(fixedTxId) as AppResult.Success).value!!
                assertEquals(427_500L, persisted.record.enteredMinorUnits)
                assertEquals(-427_500L, persisted.record.accountDeltaMinor)
                val fact = persisted.exchangeFact!!
                assertEquals(MoneyAmount(5_000L, CurrencyCode.fromTrusted("USD")), fact.foreignAmount)
                assertEquals(MoneyAmount(427_500L, currencyCode), fact.accountAmount)
                assertEquals("85.50", fact.exactRate.toDecimalString())
                assertEquals(TransactionExchangeDerivation.FOREIGN_AMOUNT_AND_RATE, fact.derivation)
            }
        }
    }

    @Test
    fun large_text_cross_currency_fx_card_remains_usable_and_scrollable() {
        val usdId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002")
        val usdCode = CurrencyCode.fromTrusted("USD")
        val state =
            ExpenseEntryUiState(
                financialDate = HouseholdDate(2026, 5, 12),
                amountText = "50.00",
                selectedAccountId = accountId,
                selectedCategoryId = categoryId,
                selectedCurrencyCode = usdCode,
                currencyOverriddenByUser = true,
                fxInputMode = TransactionFxInputMode.EXCHANGE_RATE,
                exchangeRateText = "85.50",
                options =
                    ExpenseEntryOptions(
                        accounts =
                            listOf(ExpenseAccountOption(accountId, "Household checking", currencyCode, "₹", 2, true)),
                        categories = listOf(ExpenseCategoryOption(categoryId, "Groceries")),
                        currencies =
                            listOf(
                                TransactionCurrencyOption(currencyId, currencyCode, "Indian Rupee", "₹", 2),
                                TransactionCurrencyOption(usdId, usdCode, "US Dollar", "$", 2),
                            ),
                    ),
                isLoading = false,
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

        composeRule.onNodeWithTag("expense_entry_currency_selector").performScrollTo()
        composeRule.onNodeWithTag("expense_entry_fx_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("expense_entry_fx_mode_settled").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("expense_entry_fx_mode_rate").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("expense_entry_fx_rate_field").performScrollTo().assertIsDisplayed()
        composeRule
            .onNodeWithTag("expense_entry_fx_preview")
            .performScrollTo()
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        composeRule
            .onNodeWithTag("expense_entry_save_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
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

    private fun seedDatabase(
        graph: AndroidAppGraph,
        includeUsd: Boolean = false,
    ) = runBlocking {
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
            if (includeUsd) {
                val usd =
                    Currency(
                        CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002"),
                        CurrencyCode.fromTrusted("USD"),
                        "US Dollar",
                        "$",
                        2,
                        SymbolPosition.BEFORE,
                        CurrencyLifecycle.ACTIVE,
                        1,
                    )
                assertTrue(it.currencies.insert(usd) is AppResult.Success)
            }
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
