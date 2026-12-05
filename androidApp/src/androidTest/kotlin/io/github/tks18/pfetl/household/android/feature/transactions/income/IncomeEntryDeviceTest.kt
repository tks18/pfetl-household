package io.github.tks18.pfetl.household.android.feature.transactions.income

import android.view.KeyEvent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tks18.pfetl.household.android.HouseholdApplication
import io.github.tks18.pfetl.household.android.MainActivity
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.di.AndroidAppGraph
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroup
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLifecycle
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
import io.github.tks18.pfetl.household.infrastructure.database.DatabaseKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IncomeEntryDeviceTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Test
    fun physicalDeviceEndToEndIncomeHappyErrorDoubleTapAndPredictiveBack() {
        val app = ApplicationProvider.getApplicationContext<HouseholdApplication>()
        app.deleteDatabase(DatabaseKind.HOUSEHOLD.fileName)
        val appGraph = app.appGraph
        val seeded = seedDeviceDatabase(appGraph)

        ActivityScenario.launch(MainActivity::class.java).use {
            // 1. Open Add Income from the launcher.
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("transactions_add_income_button").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("transactions_add_income_button").performClick()
            waitForIncomeFormReady()

            // 2. Enter amount.
            composeRule.onNodeWithTag("income_entry_amount_field").performTextInput("2500.75")

            // 3. Choose income category.
            composeRule.onNodeWithTag("income_entry_category_selector").performScrollTo()
            selectorButton("income_entry_category_selector").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("income_category_option_${seeded.salaryCategoryId.value}").performClick()
            composeRule.waitForIdle()

            // 4. Choose account.
            composeRule.onNodeWithTag("income_entry_account_selector").performScrollTo()
            selectorButton("income_entry_account_selector").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("income_account_option_${seeded.checkingAccountId.value}").performClick()
            composeRule.waitForIdle()

            // 5. Change date (Yesterday quick chip).
            composeRule.onNodeWithTag("income_entry_date_yesterday_chip").performScrollTo().performClick()

            // 6. Save.
            composeRule.onNodeWithTag("income_entry_save_button").performScrollTo().performClick()
            waitForSavedBanner()

            // 7. Verify persisted balance change via AccountBalanceService.
            assertEquals(250_075L, queryRawBalanceMinor(appGraph, seeded.checkingAccountId))

            // 8. Repeat with invalid amount and confirm no transaction is created.
            composeRule.onNodeWithTag("transactions_add_income_button").performClick()
            waitForIncomeFormReady()

            composeRule.onNodeWithTag("income_entry_amount_field").performTextInput("0")
            composeRule.onNodeWithTag("income_entry_category_selector").performScrollTo()
            selectorButton("income_entry_category_selector").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("income_category_option_${seeded.salaryCategoryId.value}").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("income_entry_account_selector").performScrollTo()
            selectorButton("income_entry_account_selector").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("income_account_option_${seeded.checkingAccountId.value}").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("income_entry_save_button").performScrollTo().performClick()
            composeRule
                .onNodeWithText(app.getString(R.string.income_entry_amount_error_zero))
                .performScrollTo()
                .assertIsDisplayed()
            assertEquals(250_075L, queryRawBalanceMinor(appGraph, seeded.checkingAccountId))

            // 9. Enter valid amount, dismiss IME with Done, rapidly tap Save twice, and prove one row only.
            composeRule
                .onNodeWithTag("income_entry_amount_field")
                .performScrollTo()
                .performTextReplacement("100.00")
            composeRule.onNodeWithTag("income_entry_amount_field").performImeAction()
            composeRule.waitForIdle()
            composeRule
                .onNodeWithText(app.getString(R.string.income_entry_amount_error_zero))
                .assertDoesNotExist()
            composeRule.onNodeWithTag("income_entry_save_button").performScrollTo()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("income_entry_save_button").performTouchInput {
                click(center)
                advanceEventTime(30L)
                click(center)
            }
            waitForSavedBanner()

            assertEquals(260_075L, queryRawBalanceMinor(appGraph, seeded.checkingAccountId))

            // 10. Test system/predictive back with dirty draft -> prompt discard -> exit cleanly.
            composeRule.onNodeWithTag("transactions_add_income_button").performClick()
            waitForIncomeFormReady()
            composeRule.onNodeWithTag("income_entry_amount_field").performTextInput("99.00")
            composeRule.onNodeWithTag("income_entry_amount_field").performImeAction()
            composeRule.waitForIdle()

            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule
                    .onAllNodesWithTag("income_entry_discard_confirm_button")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeRule.onNodeWithText(app.getString(R.string.income_entry_discard_title)).assertIsDisplayed()
            composeRule.onNodeWithTag("income_entry_discard_confirm_button").performClick()

            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithTag("transactions_add_income_button").fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(260_075L, queryRawBalanceMinor(appGraph, seeded.checkingAccountId))
        }
    }

    private fun waitForIncomeFormReady() {
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("income_entry_amount_field").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
    }

    private fun waitForSavedBanner() {
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("transactions_income_saved_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
    }

    private fun selectorButton(tag: String) =
        composeRule.onNode(
            hasParent(hasTestTag(tag)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button),
        )

    private fun queryRawBalanceMinor(
        appGraph: AndroidAppGraph,
        accountId: AccountId,
    ): Long {
        val session = (appGraph.openTransactionSession() as AppResult.Success).value
        return session.use {
            runBlocking {
                val position = (it.accountBalances.getPosition(accountId) as AppResult.Success).value
                position.rawBalance.minorUnits
            }
        }
    }

    private data class SeededDeviceIds(
        val checkingAccountId: AccountId,
        val salaryCategoryId: CategoryId,
    )

    private fun seedDeviceDatabase(graph: AndroidAppGraph): SeededDeviceIds {
        val now = graph.clock.now()
        val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
        val groupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001")
        val checkingId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001")
        val salaryId = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000001")

        runBlocking {
            (graph.openCurrencySession() as AppResult.Success).value.use { session ->
                assertTrue(
                    session.currencies.insert(
                        Currency(
                            id = inrId,
                            code = CurrencyCode.fromTrusted("INR"),
                            name = "Indian Rupee",
                            symbol = "₹",
                            decimalScale = 2,
                            symbolPosition = SymbolPosition.BEFORE,
                            lifecycle = CurrencyLifecycle.ACTIVE,
                            sortOrder = 0,
                        ),
                    ) is AppResult.Success,
                )
            }
            (graph.openAccountGroupSession() as AppResult.Success).value.use { session ->
                assertTrue(
                    session.accountGroups.insert(
                        AccountGroup(
                            id = groupId,
                            name = "Cash & Bank",
                            sortOrder = 0,
                            lifecycle = AccountGroupLifecycle.ACTIVE,
                            createdAt = now,
                            updatedAt = now,
                        ),
                    ) is AppResult.Success,
                )
            }
            (graph.openAccountSession() as AppResult.Success).value.use { session ->
                assertTrue(
                    session.accounts.insert(
                        Account(
                            id = checkingId,
                            name = "Primary Checking",
                            groupId = groupId,
                            currencyId = inrId,
                            classification = AccountClassification.ASSET,
                            behavior = AccountBehavior.STANDARD,
                            sortOrder = 0,
                            lifecycle = AccountLifecycle.ACTIVE,
                            visibleInSelectors = true,
                            includeInTotals = true,
                            createdAt = now,
                            updatedAt = now,
                        ),
                    ) is AppResult.Success,
                )
            }
            (graph.openCategorySession() as AppResult.Success).value.use { session ->
                assertTrue(
                    session.categories.insert(
                        Category(
                            id = salaryId,
                            kind = CategoryKind.INCOME,
                            name = "Salary",
                            parentId = null,
                            sortOrder = 0,
                            lifecycle = CategoryLifecycle.ACTIVE,
                            visibleInSelectors = true,
                            createdAt = now,
                            updatedAt = now,
                        ),
                    ) is AppResult.Success,
                )
            }
        }
        return SeededDeviceIds(checkingAccountId = checkingId, salaryCategoryId = salaryId)
    }
}
