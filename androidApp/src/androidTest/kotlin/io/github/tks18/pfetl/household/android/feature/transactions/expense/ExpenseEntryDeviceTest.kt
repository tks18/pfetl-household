package io.github.tks18.pfetl.household.android.feature.transactions.expense

import android.app.UiAutomation
import android.content.Context
import android.content.ContextWrapper
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.os.ParcelFileDescriptor
import android.provider.Settings
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tks18.pfetl.household.android.BuildConfig
import io.github.tks18.pfetl.household.android.MainActivity
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.di.AndroidAppGraph
import io.github.tks18.pfetl.household.android.ui.component.HouseholdAppScaffold
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceCommand
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.infrastructure.database.DatabaseKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ExpenseEntryDeviceTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val currency = CurrencyCode.fromTrusted("INR")

    @Test
    fun launcher_posts_ordinary_expense_and_rebates_on_asset_and_liability_accounts() {
        val context = IsolatedExpenseDatabaseContext(instrumentation.targetContext)
        try {
            val graph = AndroidAppGraph.create(BuildConfig.VERSION_NAME, applicationContext = context)
            val fixture = seed(graph)
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.showHousehold(graph)

                enterExpense("100.00", fixture.asset, fixture.category, rebate = false, tapTwice = true)
                assertEquals(90_000L, rawBalance(graph, fixture.asset))
                assertEquals(
                    listOf(Posted("EXPENSE", fixture.category.value, 10_000L, -10_000L)),
                    readEntries(context, fixture.asset),
                )

                enterExpense("25.00", fixture.asset, fixture.category, rebate = true)
                assertEquals(92_500L, rawBalance(graph, fixture.asset))
                assertEquals(
                    listOf(
                        Posted("EXPENSE", fixture.category.value, 10_000L, -10_000L),
                        Posted("EXPENSE", fixture.category.value, -2_500L, 2_500L),
                    ),
                    readEntries(context, fixture.asset),
                )

                enterExpense("25.00", fixture.liability, fixture.category, rebate = true)
                val liability =
                    success(graph.openTransactionSession()).use {
                        runBlocking { success(it.accountBalances.getPosition(fixture.liability)) }
                    }
                assertEquals(-7_500L, liability.rawBalance.minorUnits)
                assertEquals(7_500L, liability.classificationAmount.minorUnits)
                assertEquals(
                    listOf(Posted("EXPENSE", fixture.category.value, -2_500L, 2_500L)),
                    readEntries(context, fixture.liability),
                )

                openExpense()
                val amountField = composeRule.onNodeWithTag("expense_entry_amount_field")
                amountField.performTextInput("2.00")
                amountField.performImeAction()
                composeRule.waitForIdle()
                navigateBack(scenario)
                waitForTag("expense_entry_discard_confirm")
                composeRule.onNodeWithTag("expense_entry_discard_confirm").performClick()
                waitForTag("transactions_add_expense_button")
                assertEquals(2, readEntries(context, fixture.asset).size)
                assertEquals(1, readEntries(context, fixture.liability).size)
            }
        } finally {
            context.deleteDatabase(DatabaseKind.HOUSEHOLD.fileName)
        }
    }

    @Test
    fun expenseTimePickerOpensAndAppliesOnDevice() {
        val app = instrumentation.targetContext
        val context = IsolatedExpenseDatabaseContext(app)
        try {
            val graph = AndroidAppGraph.create(BuildConfig.VERSION_NAME, applicationContext = context)
            seed(graph)
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.showHousehold(graph)
                openExpense()
                openSelector("expense_entry_time_selector")
                val apply = app.getString(R.string.expense_entry_apply)
                val clearTime = app.getString(R.string.expense_entry_clear_time)
                composeRule.onNodeWithText(apply).assertIsDisplayed().performClick()
                composeRule.onNodeWithContentDescription(clearTime).assertIsDisplayed()
            }
        } finally {
            context.deleteDatabase(DatabaseKind.HOUSEHOLD.fileName)
        }
    }

    @Test
    fun talkback_can_focus_the_rebate_and_expense_controls() {
        val automation = instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        val app = instrumentation.targetContext
        val manager = app.getSystemService(AccessibilityManager::class.java)
        assumeTrue(
            "Run this acceptance test with TalkBack enabled.",
            manager.getEnabledAccessibilityServiceList(-1).any {
                it.resolveInfo.serviceInfo.packageName == "com.google.android.marvin.talkback"
            },
        )
        val context = IsolatedExpenseDatabaseContext(app)
        try {
            val graph = AndroidAppGraph.create(BuildConfig.VERSION_NAME, applicationContext = context)
            seed(graph)
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.showHousehold(graph)
                openExpense()
                val amountField = composeRule.onNodeWithTag("expense_entry_amount_field")
                amountField.performTextInput("25.00")
                composeRule.onNodeWithContentDescription(app.getString(R.string.form_cd_toggle_sign)).performClick()
                amountField.performImeAction()
                composeRule.waitForIdle()

                val traversal =
                    listOf(
                        "expense_entry_amount_meaning" to R.string.expense_entry_rebate,
                        "expense_entry_amount_field" to R.string.expense_entry_amount_label,
                        "expense_entry_category_selector" to R.string.expense_entry_category_label,
                        "expense_entry_account_selector" to R.string.expense_entry_account_label,
                        "expense_entry_date_selector" to R.string.expense_entry_date,
                        "expense_entry_time_selector" to R.string.expense_entry_time,
                        "expense_entry_save_button" to R.string.expense_entry_save,
                        "expense_entry_save_and_continue_button" to R.string.expense_entry_save_continue,
                    )
                for ((tag, labelRes) in traversal) {
                    composeRule.onNodeWithTag(tag).performScrollTo()
                    composeRule.waitForIdle()
                    focusWithAccessibility(automation, app.getString(labelRes))
                }
            }
        } finally {
            context.deleteDatabase(DatabaseKind.HOUSEHOLD.fileName)
        }
    }

    private fun focusWithAccessibility(
        automation: UiAutomation,
        label: String,
    ) {
        val activeWindow = automation.rootInActiveWindow
        val packageName = instrumentation.targetContext.packageName
        val root =
            automation.windows
                .firstNotNullOfOrNull { it.root?.takeIf { node -> node.packageName == packageName } }
                ?: activeWindow?.takeIf { it.packageName == packageName }
        checkNotNull(root) { "Expected the expense app window. Active app: ${activeWindow?.packageName}." }
        val nodes = accessibilityTree(root).filter { it.isVisibleToUser }.toList()
        val focusAction = AccessibilityNodeInfo.AccessibilityAction.ACTION_ACCESSIBILITY_FOCUS
        val node =
            checkNotNull(
                nodes.firstOrNull { candidate ->
                    val hasLabel =
                        candidate.text?.contains(label) == true ||
                            candidate.contentDescription?.contains(label) == true
                    hasLabel && (candidate.isAccessibilityFocused || focusAction in candidate.actionList)
                },
            ) {
                val labels = nodes.mapNotNull { it.contentDescription ?: it.text }
                "No visible accessibility target for '$label'. Visible labels: $labels."
            }
        assertTrue(
            "Could not give accessibility focus to '$label'.",
            node.isAccessibilityFocused || node.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS),
        )
    }

    private fun accessibilityTree(node: AccessibilityNodeInfo): Sequence<AccessibilityNodeInfo> =
        sequence {
            yield(node)
            for (index in 0 until node.childCount) {
                val child = node.getChild(index) ?: continue
                yieldAll(accessibilityTree(child))
            }
        }

    private fun ActivityScenario<MainActivity>.showHousehold(graph: AndroidAppGraph) {
        onActivity {
            it.setTurnScreenOn(true)
            it.setShowWhenLocked(true)
            it.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            it.setContent {
                HouseholdTheme(dynamicColor = false) {
                    HouseholdAppScaffold(metadata = graph.bootstrapMetadata, appGraph = graph)
                }
            }
        }
    }

    private fun enterExpense(
        amount: String,
        accountId: AccountId,
        categoryId: CategoryId,
        rebate: Boolean,
        tapTwice: Boolean = false,
    ) {
        openExpense()
        composeRule.onNodeWithTag("expense_entry_amount_field").performTextInput(amount)
        if (rebate) {
            val app = instrumentation.targetContext
            composeRule.onNodeWithContentDescription(app.getString(R.string.form_cd_toggle_sign)).performClick()
            composeRule.onNodeWithText(app.getString(R.string.expense_entry_rebate)).assertIsDisplayed()
        }
        composeRule.onNodeWithTag("expense_entry_amount_field").performImeAction()

        openSelector("expense_entry_category_selector")
        composeRule.onNodeWithTag("expense_category_option_${categoryId.value}").performClick()
        openSelector("expense_entry_account_selector")
        composeRule.onNodeWithTag("expense_account_option_${accountId.value}").performClick()

        val save = composeRule.onNodeWithTag("expense_entry_save_button").performScrollTo()
        if (tapTwice) {
            save.performTouchInput {
                click(center)
                advanceEventTime(30L)
                click(center)
            }
        } else {
            save.performClick()
        }
        waitForTag("transactions_expense_saved_banner")
    }

    private fun navigateBack(scenario: ActivityScenario<MainActivity>) {
        val context = instrumentation.targetContext
        val usesGestures = Settings.Secure.getInt(context.contentResolver, "navigation_mode", 0) == 2
        if (usesGestures) {
            var endX = 0
            var y = 0
            scenario.onActivity {
                val bounds = it.windowManager.currentWindowMetrics.bounds
                endX = bounds.width() / 2
                y = bounds.height() / 2
            }
            val result = instrumentation.uiAutomation.executeShellCommand("input swipe 1 $y $endX $y 350")
            ParcelFileDescriptor.AutoCloseInputStream(result).use { it.readBytes() }
        } else {
            instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        }
    }

    private fun openExpense() {
        waitForTag("transactions_add_expense_button")
        composeRule.onNodeWithTag("transactions_add_expense_button").performScrollTo().performClick()
        waitForTag("expense_entry_amount_field")
    }

    private fun openSelector(tag: String) {
        composeRule.onNodeWithTag(tag).performScrollTo()
        composeRule
            .onNode(
                hasParent(hasTestTag(tag)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button),
            ).performClick()
    }

    private fun waitForTag(tag: String) {
        composeRule.waitUntil(timeoutMillis = 10_000L) {
            composeRule
                .onAllNodesWithTag(tag)
                .fetchSemanticsNodes(atLeastOneRootRequired = false)
                .isNotEmpty()
        }
        composeRule.waitForIdle()
    }

    private fun seed(graph: AndroidAppGraph): Fixture =
        runBlocking {
            val currencyId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
            success(graph.openCurrencySession()).use {
                success(
                    it.currencies.insert(
                        Currency(
                            id = currencyId,
                            code = currency,
                            name = "Indian Rupee",
                            symbol = "₹",
                            decimalScale = 2,
                            symbolPosition = SymbolPosition.BEFORE,
                            lifecycle = CurrencyLifecycle.ACTIVE,
                            sortOrder = 0,
                        ),
                    ),
                )
            }
            val group = success(graph.openAccountGroupSession()).use { success(it.createAccountGroup("Test", 0)) }
            val (asset, liability) =
                success(graph.openAccountSession()).use {
                    val asset =
                        success(
                            it.createAccount(
                                name = "Test wallet",
                                groupId = group.id,
                                currencyId = currencyId,
                                classification = AccountClassification.ASSET,
                                behavior = AccountBehavior.STANDARD,
                                sortOrder = 0,
                            ),
                        )
                    val liability =
                        success(
                            it.createAccount(
                                name = "Test liability",
                                groupId = group.id,
                                currencyId = currencyId,
                                classification = AccountClassification.LIABILITY,
                                behavior = AccountBehavior.STANDARD,
                                sortOrder = 1,
                            ),
                        )
                    asset.id to liability.id
                }
            val category =
                success(graph.openCategorySession()).use {
                    success(it.createCategory(name = "Test groceries", kind = CategoryKind.EXPENSE, sortOrder = 0)).id
                }
            success(graph.openTransactionSession()).use {
                for ((accountId, amount) in listOf(asset to 100_000L, liability to -10_000L)) {
                    success(
                        it.setOpeningBalance(
                            SetOpeningBalanceCommand(accountId, graph.clock.today(), MoneyAmount(amount, currency)),
                        ),
                    )
                }
            }
            Fixture(asset, liability, category)
        }

    private fun rawBalance(
        graph: AndroidAppGraph,
        accountId: AccountId,
    ): Long =
        success(graph.openTransactionSession()).use {
            runBlocking { success(it.accountBalances.getRawBalance(accountId)).amount.minorUnits }
        }

    private fun readEntries(
        context: Context,
        accountId: AccountId,
    ): List<Posted> {
        val path = context.getDatabasePath(DatabaseKind.HOUSEHOLD.fileName)
        return SQLiteDatabase.openDatabase(path.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db
                .rawQuery(
                    """
                    SELECT kind, category_id, entered_minor_units, account_delta_minor
                    FROM transaction_record
                    WHERE account_id = ? AND kind <> 'OPENING_BALANCE' AND status = 'POSTED'
                    ORDER BY rowid
                    """.trimIndent(),
                    arrayOf(accountId.value),
                ).use { cursor ->
                    buildList {
                        while (cursor.moveToNext()) {
                            add(Posted(cursor.getString(0), cursor.getString(1), cursor.getLong(2), cursor.getLong(3)))
                        }
                    }
                }
        }
    }

    private fun <T> success(result: AppResult<T>): T =
        when (result) {
            is AppResult.Success -> result.value
            is AppResult.Failure -> error(result.error.message)
        }

    private data class Fixture(
        val asset: AccountId,
        val liability: AccountId,
        val category: CategoryId,
    )

    private data class Posted(
        val kind: String,
        val category: String,
        val entered: Long,
        val delta: Long,
    )
}

private class IsolatedExpenseDatabaseContext(
    base: Context,
) : ContextWrapper(base) {
    private val prefix = "phase032-${UUID.randomUUID()}"

    override fun getApplicationContext(): Context = this

    override fun getDatabasePath(name: String): File = super.getDatabasePath("$prefix-$name")

    override fun openOrCreateDatabase(
        name: String,
        mode: Int,
        factory: SQLiteDatabase.CursorFactory?,
    ): SQLiteDatabase = super.openOrCreateDatabase("$prefix-$name", mode, factory)

    override fun openOrCreateDatabase(
        name: String,
        mode: Int,
        factory: SQLiteDatabase.CursorFactory?,
        errorHandler: DatabaseErrorHandler?,
    ): SQLiteDatabase = super.openOrCreateDatabase("$prefix-$name", mode, factory, errorHandler)

    override fun deleteDatabase(name: String): Boolean = super.deleteDatabase("$prefix-$name")
}
