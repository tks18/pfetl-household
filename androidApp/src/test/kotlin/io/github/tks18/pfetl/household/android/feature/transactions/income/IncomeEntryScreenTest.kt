package io.github.tks18.pfetl.household.android.feature.transactions.income

import android.content.Context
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
import androidx.compose.ui.test.assertIsNotEnabled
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
import androidx.test.core.app.ApplicationProvider
import io.github.tks18.pfetl.household.android.BuildConfig
import io.github.tks18.pfetl.household.android.MainActivity
import io.github.tks18.pfetl.household.android.R
import io.github.tks18.pfetl.household.android.di.AndroidAppGraph
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionCurrencyOption
import io.github.tks18.pfetl.household.android.ui.component.HouseholdAppScaffold
import io.github.tks18.pfetl.household.android.ui.haptics.HapticIntent
import io.github.tks18.pfetl.household.android.ui.haptics.HouseholdHaptics
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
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
import io.github.tks18.pfetl.household.feature.transactions.application.CreateIncomeUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedCategorizedTransaction
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeDerivation
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeFact
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import io.github.tks18.pfetl.household.infrastructure.database.DatabaseKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class IncomeEntryScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun launcherOpensIncomeEntryPersistsToSqliteAndUpdatesBalance() {
        val dbName = DatabaseKind.HOUSEHOLD.fileName
        context.deleteDatabase(dbName)
        val appGraph =
            AndroidAppGraph.create(
                versionName = BuildConfig.VERSION_NAME,
                mainDispatcher = Dispatchers.Unconfined,
                applicationContext = context,
            )
        val seeded = seedRealHouseholdDatabase(appGraph)

        composeRule.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                HouseholdTheme(dynamicColor = false) {
                    HouseholdAppScaffold(
                        metadata = appGraph.bootstrapMetadata,
                        appGraph = appGraph,
                    )
                }
            }
        }

        composeRule.onNodeWithTag("transactions_add_income_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("income_entry_amount_field").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("shell_navigation_bar").assertDoesNotExist()
        composeRule
            .onNodeWithTag("income_entry_title")
            .assertIsDisplayed()

        composeRule.onNodeWithTag("income_entry_amount_field").performTextInput("1250.50")

        composeRule.onNodeWithTag("income_entry_category_selector").performScrollTo()
        selectorButton("income_entry_category_selector").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Groceries").assertDoesNotExist()
        composeRule.onNodeWithText("Hidden Income").assertDoesNotExist()
        composeRule.onNodeWithTag("income_category_option_${seeded.salaryCategoryId.value}").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("income_entry_account_selector").performScrollTo()
        selectorButton("income_entry_account_selector").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Hidden Savings").assertDoesNotExist()
        composeRule.onNodeWithText("Archived Wallet").assertDoesNotExist()
        composeRule.onNodeWithTag("income_account_option_${seeded.checkingAccountId.value}").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("income_entry_date_yesterday_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("income_entry_save_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("transactions_income_saved_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("transactions_income_saved_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("shell_navigation_bar").assertIsDisplayed()

        appGraph.openTransactionSession().let { result ->
            val session = (result as AppResult.Success).value
            session.use {
                runBlocking {
                    val position = (it.accountBalances.getPosition(seeded.checkingAccountId) as AppResult.Success).value
                    assertEquals(125_050L, position.rawBalance.minorUnits)
                    val rawBalance =
                        (
                            it.transactions.selectRawBalanceMinorForAccount(
                                seeded.checkingAccountId,
                            ) as AppResult.Success
                        ).value
                    assertEquals(125_050L, rawBalance)
                }
            }
        }
    }

    @Test
    fun uiValidationShowsErrorsForMissingFieldsAndNegativeCorrectionBanner() {
        val checkingId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001")
        val salaryId = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000001")
        val recordedHaptics = mutableListOf<HapticIntent>()
        val harness = createUiHarness(checkingId = checkingId, salaryId = salaryId)

        composeRule.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                HouseholdTheme(
                    dynamicColor = false,
                    haptics = HouseholdHaptics { recordedHaptics.add(it) },
                ) {
                    IncomeEntryRoute(
                        viewModel = harness.viewModel,
                        onNavigateBack = {},
                        onIncomeSavedAndExit = {},
                    )
                }
            }
        }

        composeRule.onNodeWithTag("income_entry_save_button").performScrollTo().performClick()
        composeRule
            .onNodeWithText(context.getString(R.string.income_entry_amount_error_required))
            .performScrollTo()
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(context.getString(R.string.income_entry_category_error_required))
            .performScrollTo()
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(context.getString(R.string.income_entry_account_error_required))
            .performScrollTo()
            .assertIsDisplayed()
        assertEquals(listOf(HapticIntent.REJECTION), recordedHaptics)

        composeRule.onNodeWithTag("income_entry_amount_field").performScrollTo().performTextInput("-125.00")
        composeRule
            .onNodeWithText(context.getString(R.string.income_entry_mode_correction_badge))
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun savingStateDisablesButtonsBlocksDoubleTapAndBackPromptsOnDirtyDraft() {
        val checkingId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001")
        val salaryId = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000001")
        val dbName = DatabaseKind.HOUSEHOLD.fileName
        context.deleteDatabase(dbName)
        val appGraph =
            AndroidAppGraph.create(
                versionName = BuildConfig.VERSION_NAME,
                mainDispatcher = Dispatchers.Unconfined,
                applicationContext = context,
            )
        seedRealHouseholdDatabase(appGraph)

        // Clean draft system back exits via NavDisplay without confirmation dialog.
        composeRule.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                HouseholdTheme(dynamicColor = false) {
                    HouseholdAppScaffold(
                        metadata = appGraph.bootstrapMetadata,
                        appGraph = appGraph,
                    )
                }
            }
        }
        composeRule.onNodeWithTag("transactions_add_income_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("income_entry_amount_field").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("income_entry_title").assertIsDisplayed()
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("transactions_add_income_button").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.income_entry_discard_title)).assertDoesNotExist()

        // Dirty draft system back prompts discard, and saving blocks double-tap and back.
        val gate = CompletableDeferred<Unit>()
        var exitCount = 0
        val recordedHaptics = mutableListOf<HapticIntent>()
        val secondHarness = createUiHarness(checkingId = checkingId, salaryId = salaryId, insertGate = gate)
        composeRule.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                HouseholdTheme(
                    dynamicColor = false,
                    haptics = HouseholdHaptics { recordedHaptics.add(it) },
                ) {
                    IncomeEntryRoute(
                        viewModel = secondHarness.viewModel,
                        onNavigateBack = { exitCount += 1 },
                        onIncomeSavedAndExit = { exitCount += 1 },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("income_entry_amount_field").performTextInput("200")
        composeRule.waitForIdle()
        assertTrue(composeRule.activity.onBackPressedDispatcher.hasEnabledCallbacks())
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.income_entry_discard_title)).assertIsDisplayed()
        composeRule.onNodeWithTag("income_entry_discard_keep_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.income_entry_discard_title)).assertDoesNotExist()

        composeRule.onNodeWithTag("income_entry_category_selector").performScrollTo()
        selectorButton("income_entry_category_selector").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("income_category_option_${salaryId.value}").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("income_entry_account_selector").performScrollTo()
        selectorButton("income_entry_account_selector").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("income_account_option_${checkingId.value}").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("income_entry_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("income_entry_save_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("income_entry_save_and_continue_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("income_entry_back_button").assertIsNotEnabled()
        assertEquals(1, secondHarness.insertAttempts())

        gate.complete(Unit)
        composeRule.waitForIdle()

        assertEquals(1, secondHarness.insertAttempts())
        assertEquals(1, exitCount)
        assertTrue(HapticIntent.CONFIRMATION in recordedHaptics)
    }

    @Test
    fun accessibilitySemanticsAnd200PercentFontKeepPrimaryActionReachable() {
        val today = HouseholdDate(2026, 5, 12)
        val checkingId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001")
        val salaryId = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000001")
        val state =
            IncomeEntryUiState(
                amountText = "-50.00",
                selectedAccountId = checkingId,
                selectedCategoryId = salaryId,
                financialDate = today,
                todayDate = today,
                baselineDate = today,
                isLoading = false,
                availableAccounts =
                    listOf(
                        IncomeAccountOption(
                            id = checkingId,
                            name = "Household Checking",
                            currencyId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001"),
                            currencyCode = CurrencyCode.fromTrusted("INR"),
                            currencySymbol = "₹",
                            decimalScale = 2,
                            classification = AccountClassification.ASSET,
                            includeInTotals = true,
                        ),
                    ),
                availableCategories =
                    listOf(
                        IncomeCategoryOption(
                            id = salaryId,
                            name = "Salary",
                            parentId = null,
                            parentName = null,
                        ),
                    ),
                submissionError = "Test submission alert",
            )

        composeRule.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(density = baseDensity.density, fontScale = 2.0f),
                ) {
                    HouseholdTheme(dynamicColor = false) {
                        Box(modifier = Modifier.width(360.dp)) {
                            IncomeEntryScreen(uiState = state, onAction = {})
                        }
                    }
                }
            }
        }

        composeRule
            .onNodeWithTag("income_entry_submission_error")
            .performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Assertive))
        composeRule.onNodeWithTag("income_entry_category_selector").performScrollTo()
        selectorButton("income_entry_category_selector").assertIsDisplayed()
        composeRule.onNodeWithTag("income_entry_account_selector").performScrollTo()
        selectorButton("income_entry_account_selector").assertIsDisplayed()
        composeRule
            .onNodeWithTag("income_entry_save_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
        composeRule
            .onNodeWithTag("income_entry_save_and_continue_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
    }

    @Test
    fun crossCurrencyIncomePersistsAccountBalanceAndExchangeFactToSqlite() {
        val dbName = DatabaseKind.HOUSEHOLD.fileName
        context.deleteDatabase(dbName)
        val fixedTxId = TransactionId.fromTrusted("50000000-0000-0000-0000-000000000099")
        val baseGraph =
            AndroidAppGraph.create(
                versionName = BuildConfig.VERSION_NAME,
                mainDispatcher = Dispatchers.Unconfined,
                applicationContext = context,
            )
        val appGraph =
            AndroidAppGraph(
                versionName = baseGraph.versionName,
                platformInfo = baseGraph.platformInfo,
                clock = baseGraph.clock,
                idGenerator = { fixedTxId.value },
                dispatchers = baseGraph.dispatchers,
                logger = baseGraph.logger,
                databaseDriverFactory = baseGraph.databaseDriverFactory,
            )
        val seeded = seedRealHouseholdDatabase(appGraph, includeUsd = true)

        composeRule.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                HouseholdTheme(dynamicColor = false) {
                    HouseholdAppScaffold(
                        metadata = appGraph.bootstrapMetadata,
                        appGraph = appGraph,
                    )
                }
            }
        }

        composeRule.onNodeWithTag("transactions_add_income_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("income_entry_amount_field").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("income_entry_amount_field").performTextInput("100.00")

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

        composeRule.onNodeWithTag("income_entry_currency_selector").performScrollTo()
        selectorButton("income_entry_currency_selector").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("income_currency_option_USD").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("income_entry_fx_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("income_entry_fx_mode_rate").performScrollTo().performClick()
        composeRule.onNodeWithTag("income_entry_fx_rate_field").performScrollTo().performTextInput("85.50")
        composeRule
            .onNodeWithTag("income_entry_fx_preview")
            .performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))

        composeRule.onNodeWithTag("income_entry_fx_mode_settled").performScrollTo().performClick()
        composeRule.onNodeWithTag("income_entry_fx_settled_field").performScrollTo().performTextInput("8550.00")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("income_entry_save_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("transactions_income_saved_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        (appGraph.openTransactionSession() as AppResult.Success).value.use { session ->
            runBlocking {
                val position =
                    (
                        session.accountBalances.getPosition(
                            seeded.checkingAccountId,
                        ) as AppResult.Success
                    ).value
                assertEquals(855_000L, position.rawBalance.minorUnits)

                val persisted = (session.transactions.getWithExchangeFact(fixedTxId) as AppResult.Success).value!!
                assertEquals(855_000L, persisted.record.accountDeltaMinor)
                val fact = persisted.exchangeFact!!
                assertEquals(MoneyAmount(10_000L, CurrencyCode.fromTrusted("USD")), fact.foreignAmount)
                assertEquals(MoneyAmount(855_000L, CurrencyCode.fromTrusted("INR")), fact.accountAmount)
                assertEquals("85.5", fact.exactRate.toDecimalString())
                assertEquals(TransactionExchangeDerivation.EXPLICIT_AMOUNTS, fact.derivation)
            }
        }
    }

    @Test
    fun crossCurrencyFxCardRemainsUsableAt200PercentFontScale() {
        val today = HouseholdDate(2026, 5, 12)
        val checkingId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001")
        val salaryId = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000001")
        val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
        val usdId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002")
        val inrCode = CurrencyCode.fromTrusted("INR")
        val usdCode = CurrencyCode.fromTrusted("USD")
        val state =
            IncomeEntryUiState(
                amountText = "100.00",
                selectedAccountId = checkingId,
                selectedCategoryId = salaryId,
                selectedCurrencyCode = usdCode,
                currencyOverriddenByUser = true,
                settledAmountText = "8550.00",
                financialDate = today,
                todayDate = today,
                baselineDate = today,
                isLoading = false,
                availableAccounts =
                    listOf(
                        IncomeAccountOption(
                            id = checkingId,
                            name = "Household Checking",
                            currencyId = inrId,
                            currencyCode = inrCode,
                            currencySymbol = "₹",
                            decimalScale = 2,
                            classification = AccountClassification.ASSET,
                            includeInTotals = true,
                        ),
                    ),
                availableCategories =
                    listOf(
                        IncomeCategoryOption(
                            id = salaryId,
                            name = "Salary",
                            parentId = null,
                            parentName = null,
                        ),
                    ),
                availableCurrencies =
                    listOf(
                        TransactionCurrencyOption(inrId, inrCode, "Indian Rupee", "₹", 2),
                        TransactionCurrencyOption(usdId, usdCode, "US Dollar", "$", 2),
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
                            IncomeEntryScreen(uiState = state, onAction = {})
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithTag("income_entry_currency_selector").performScrollTo()
        selectorButton("income_entry_currency_selector").assertIsDisplayed()
        composeRule.onNodeWithTag("income_entry_fx_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("income_entry_fx_mode_settled").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("income_entry_fx_mode_rate").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("income_entry_fx_settled_field").performScrollTo().assertIsDisplayed()
        composeRule
            .onNodeWithTag("income_entry_fx_preview")
            .performScrollTo()
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        composeRule
            .onNodeWithTag("income_entry_save_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
    }

    private fun selectorButton(tag: String) =
        composeRule.onNode(
            hasParent(hasTestTag(tag)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button),
        )

    private data class SeededIds(
        val checkingAccountId: AccountId,
        val salaryCategoryId: CategoryId,
    )

    private fun seedRealHouseholdDatabase(
        graph: AndroidAppGraph,
        includeUsd: Boolean = false,
    ): SeededIds {
        val now = graph.clock.now()
        val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
        val usdId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002")
        val groupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001")
        val checkingId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001")
        val hiddenAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000002")
        val archivedAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000003")
        val salaryId = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000001")
        val hiddenIncomeId = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000002")
        val groceriesId = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000003")

        runBlocking {
            (graph.openCurrencySession() as AppResult.Success).value.use { session ->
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
                )
                if (includeUsd) {
                    session.currencies.insert(
                        Currency(
                            id = usdId,
                            code = CurrencyCode.fromTrusted("USD"),
                            name = "US Dollar",
                            symbol = "$",
                            decimalScale = 2,
                            symbolPosition = SymbolPosition.BEFORE,
                            lifecycle = CurrencyLifecycle.ACTIVE,
                            sortOrder = 1,
                        ),
                    )
                }
            }
            (graph.openAccountGroupSession() as AppResult.Success).value.use { session ->
                session.accountGroups.insert(
                    AccountGroup(
                        id = groupId,
                        name = "Cash & Bank",
                        sortOrder = 0,
                        lifecycle = AccountGroupLifecycle.ACTIVE,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
            }
            (graph.openAccountSession() as AppResult.Success).value.use { session ->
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
                )
                session.accounts.insert(
                    Account(
                        id = hiddenAccountId,
                        name = "Hidden Savings",
                        groupId = groupId,
                        currencyId = inrId,
                        classification = AccountClassification.ASSET,
                        behavior = AccountBehavior.STANDARD,
                        sortOrder = 1,
                        lifecycle = AccountLifecycle.ACTIVE,
                        visibleInSelectors = false,
                        includeInTotals = true,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
                session.accounts.insert(
                    Account(
                        id = archivedAccountId,
                        name = "Archived Wallet",
                        groupId = groupId,
                        currencyId = inrId,
                        classification = AccountClassification.ASSET,
                        behavior = AccountBehavior.STANDARD,
                        sortOrder = 2,
                        lifecycle = AccountLifecycle.ARCHIVED,
                        visibleInSelectors = true,
                        includeInTotals = true,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
            }
            (graph.openCategorySession() as AppResult.Success).value.use { session ->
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
                )
                session.categories.insert(
                    Category(
                        id = hiddenIncomeId,
                        kind = CategoryKind.INCOME,
                        name = "Hidden Income",
                        parentId = null,
                        sortOrder = 1,
                        lifecycle = CategoryLifecycle.ACTIVE,
                        visibleInSelectors = false,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
                session.categories.insert(
                    Category(
                        id = groceriesId,
                        kind = CategoryKind.EXPENSE,
                        name = "Groceries",
                        parentId = null,
                        sortOrder = 0,
                        lifecycle = CategoryLifecycle.ACTIVE,
                        visibleInSelectors = true,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
            }
        }
        return SeededIds(checkingAccountId = checkingId, salaryCategoryId = salaryId)
    }

    private data class UiHarness(
        val viewModel: IncomeEntryViewModel,
        val insertAttempts: () -> Int,
    )

    private fun createUiHarness(
        checkingId: AccountId,
        salaryId: CategoryId,
        insertGate: CompletableDeferred<Unit>? = null,
    ): UiHarness {
        val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
        val groupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001")
        val currency =
            Currency(
                id = inrId,
                code = CurrencyCode.fromTrusted("INR"),
                name = "Indian Rupee",
                symbol = "₹",
                decimalScale = 2,
                symbolPosition = SymbolPosition.BEFORE,
                lifecycle = CurrencyLifecycle.ACTIVE,
                sortOrder = 0,
            )
        val account =
            Account(
                id = checkingId,
                name = "Household Checking",
                groupId = groupId,
                currencyId = inrId,
                classification = AccountClassification.ASSET,
                behavior = AccountBehavior.STANDARD,
                sortOrder = 0,
                lifecycle = AccountLifecycle.ACTIVE,
                visibleInSelectors = true,
                includeInTotals = true,
                createdAt = EpochMillis(100L),
                updatedAt = EpochMillis(100L),
            )
        val category =
            Category(
                id = salaryId,
                kind = CategoryKind.INCOME,
                name = "Salary",
                parentId = null,
                sortOrder = 0,
                lifecycle = CategoryLifecycle.ACTIVE,
                visibleInSelectors = true,
                createdAt = EpochMillis(100L),
                updatedAt = EpochMillis(100L),
            )
        val clock =
            object : HouseholdClock {
                override fun now(): EpochMillis = EpochMillis(1_778_572_800_000L)

                override fun today(): HouseholdDate = HouseholdDate(2026, 5, 12)

                override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")
            }

        var insertCalls = 0
        val txRepo =
            object : TransactionRepository {
                val inserted = mutableListOf<TransactionRecord>()

                override suspend fun insert(record: TransactionRecord): AppResult<Unit> =
                    insertWithExchangeFact(record, exchangeFact = null)

                override suspend fun insertWithExchangeFact(
                    record: TransactionRecord,
                    exchangeFact: TransactionExchangeFact?,
                ): AppResult<Unit> {
                    insertCalls += 1
                    insertGate?.await()
                    inserted += record
                    return AppResult.Success(Unit)
                }

                override suspend fun update(record: TransactionRecord): AppResult<TransactionRecord> = error("Unused")

                override suspend fun updateWithExchangeFact(
                    record: TransactionRecord,
                    exchangeFact: TransactionExchangeFact?,
                ): AppResult<PersistedCategorizedTransaction> = error("Unused")

                override suspend fun void(
                    id: TransactionId,
                    voidedAt: EpochMillis,
                ): AppResult<TransactionRecord> = error("Unused")

                override suspend fun insertOpeningBalance(record: TransactionRecord): AppResult<Unit> = error("Unused")

                override suspend fun updateOpeningBalancePreservingId(
                    accountId: AccountId,
                    expectedTransactionId: TransactionId?,
                    financialDate: HouseholdDate,
                    occurredAt: EpochMillis?,
                    rawBookBalance: MoneyAmount,
                    updatedAt: EpochMillis,
                ): AppResult<TransactionRecord> = error("Unused")

                override suspend fun get(id: TransactionId): AppResult<TransactionRecord?> =
                    AppResult.Success(inserted.firstOrNull { it.id == id })

                override suspend fun getExchangeFact(id: TransactionId): AppResult<TransactionExchangeFact?> =
                    AppResult.Success(null)

                override suspend fun getWithExchangeFact(
                    id: TransactionId,
                ): AppResult<PersistedCategorizedTransaction?> =
                    AppResult.Success(inserted.firstOrNull { it.id == id }?.let { PersistedCategorizedTransaction(it) })

                override suspend fun getOpeningBalanceByAccount(accountId: AccountId): AppResult<TransactionRecord?> =
                    AppResult.Success(null)

                override suspend fun selectRawBalanceMinorForAccount(
                    accountId: AccountId,
                    asOfDate: HouseholdDate?,
                ): AppResult<Long> = AppResult.Success(inserted.sumOf { it.accountDeltaMinor })

                override suspend fun selectRawBalancesMinorForAccounts(
                    accountIds: Set<AccountId>,
                    asOfDate: HouseholdDate?,
                ): AppResult<Map<AccountId, Long>> = AppResult.Success(emptyMap())

                override suspend fun selectRawBalancesMinorForAllAccounts(
                    asOfDate: HouseholdDate?,
                ): AppResult<Map<AccountId, Long>> = AppResult.Success(emptyMap())
            }

        val accountRepo =
            object : io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository {
                override suspend fun get(id: AccountId) = AppResult.Success(account.takeIf { it.id == id })

                override suspend fun listByIds(ids: Set<AccountId>) = AppResult.Success(listOf(account))

                override suspend fun listByGroup(groupId: AccountGroupId) = AppResult.Success(listOf(account))

                override suspend fun listAll() = AppResult.Success(listOf(account))

                override suspend fun listActive() = AppResult.Success(listOf(account))

                override suspend fun listSelectable() = AppResult.Success(listOf(account))

                override suspend fun listIncludedInTotals() = AppResult.Success(listOf(account))

                override suspend fun listArchived() = AppResult.Success(emptyList<Account>())
            }

        val currencyRepo =
            object : io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository {
                override suspend fun get(id: CurrencyId) = AppResult.Success(currency.takeIf { it.id == id })

                override suspend fun getByCode(code: CurrencyCode) =
                    AppResult.Success(currency.takeIf { it.code == code })

                override suspend fun listActive() = AppResult.Success(listOf(currency))

                override suspend fun listAll() = AppResult.Success(listOf(currency))
            }

        val categoryRepo =
            object : io.github.tks18.pfetl.household.feature.categories.application.port.CategoryReadRepository {
                override suspend fun get(id: CategoryId) = AppResult.Success(category.takeIf { it.id == id })

                override suspend fun listRoots(
                    kind: CategoryKind,
                    includeArchived: Boolean,
                ) = AppResult.Success(if (kind == CategoryKind.INCOME) listOf(category) else emptyList())

                override suspend fun listSelectableRoots(kind: CategoryKind) =
                    AppResult.Success(if (kind == CategoryKind.INCOME) listOf(category) else emptyList())

                override suspend fun listChildren(
                    parentId: CategoryId,
                    includeArchived: Boolean,
                ) = AppResult.Success(emptyList<Category>())

                override suspend fun listSelectableChildren(parentId: CategoryId) =
                    AppResult.Success(emptyList<Category>())

                override suspend fun isReferenced(id: CategoryId) = AppResult.Success(false)
            }

        val viewModel =
            IncomeEntryViewModel(
                accounts = accountRepo,
                currencies = currencyRepo,
                categories = categoryRepo,
                createIncome =
                    CreateIncomeUseCase(
                        transactions = txRepo,
                        accounts = accountRepo,
                        currencies = currencyRepo,
                        categories = categoryRepo,
                        idGenerator = { "50000000-0000-0000-0000-000000000001" },
                        clock = clock,
                    ),
                clock = clock,
            )
        return UiHarness(
            viewModel = viewModel,
            insertAttempts = { insertCalls },
        )
    }
}
