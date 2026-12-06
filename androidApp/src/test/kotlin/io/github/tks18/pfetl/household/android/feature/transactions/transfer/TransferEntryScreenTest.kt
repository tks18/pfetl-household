package io.github.tks18.pfetl.household.android.feature.transactions.transfer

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
import io.github.tks18.pfetl.household.android.ui.component.HouseholdAppScaffold
import io.github.tks18.pfetl.household.android.ui.theme.HouseholdTheme
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroup
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLifecycle
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountRawBalance
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateFact
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateId
import io.github.tks18.pfetl.household.feature.currency.domain.ExchangeRateSource
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.transactions.application.SetOpeningBalanceCommand
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferExchangeDerivation
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.infrastructure.database.DatabaseKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TransferEntryScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
    private val usdId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002")
    private val inr = CurrencyCode.fromTrusted("INR")
    private val usd = CurrencyCode.fromTrusted("USD")

    private val checkingId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001")
    private val savingsId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000002")
    private val travelUsdId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000003")

    @Test
    fun transfer_launcher_filters_destination_and_saves_same_currency_updating_both_balances() {
        val activity = composeRule.activity
        activity.deleteDatabase(DatabaseKind.HOUSEHOLD.fileName)
        val graph =
            AndroidAppGraph.create(
                versionName = BuildConfig.VERSION_NAME,
                mainDispatcher = Dispatchers.Unconfined,
                applicationContext = activity,
            )
        seedDatabase(graph)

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

        composeRule.onNodeWithTag("transactions_add_transfer_button").performScrollTo().performClick()
        waitForTag("transfer_entry_pair_card")
        composeRule.onNodeWithTag("shell_navigation_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("transfer_entry_title").assertIsDisplayed()

        // Source sheet hides ineligible accounts and shows formatted balance.
        openSelector("transfer_entry_source_selector")
        for (ineligible in listOf("Hidden Account (INR)", "Archived Account (INR)")) {
            composeRule.onNodeWithText(ineligible).assertDoesNotExist()
        }
        composeRule.onNodeWithTag("transfer_source_account_option_${checkingId.value}").performClick()

        // Destination sheet excludes the selected source account.
        openSelector("transfer_entry_destination_selector")
        composeRule.onNodeWithTag("transfer_destination_account_option_${checkingId.value}").assertDoesNotExist()
        composeRule.onNodeWithTag("transfer_destination_account_option_${savingsId.value}").performClick()

        // Same currency hides cross-currency FX controls.
        composeRule.onNodeWithTag("transfer_entry_fx_card").assertDoesNotExist()
        composeRule.onNodeWithTag("transfer_entry_amount_field").performScrollTo().performTextInput("250.00")

        composeRule.onNodeWithTag("transfer_entry_save_button").performScrollTo().performClick()
        waitForTag("transactions_transfer_saved_banner")

        (graph.openTransactionSession() as AppResult.Success).value.use { session ->
            runBlocking {
                val checkingBalance =
                    (session.accountBalances.getRawBalance(checkingId) as AppResult.Success<AccountRawBalance>).value
                val savingsBalance =
                    (session.accountBalances.getRawBalance(savingsId) as AppResult.Success<AccountRawBalance>).value
                assertEquals(75_000L, checkingBalance.amount.minorUnits)
                assertEquals(75_000L, savingsBalance.amount.minorUnits)
            }
        }
    }

    @Test
    fun cross_currency_transfer_verifies_missing_rate_and_available_rate_paths_in_sqlite() {
        val activity = composeRule.activity
        activity.deleteDatabase(DatabaseKind.HOUSEHOLD.fileName)
        var nextIdIndex = 1
        val generatedPairId = TransferPairId.fromTrusted("60000000-0000-0000-0000-000000000001")
        val ids =
            listOf(
                generatedPairId.value,
                "50000000-0000-0000-0000-000000000001",
                "50000000-0000-0000-0000-000000000002",
            )
        val baseGraph =
            AndroidAppGraph.create(
                versionName = BuildConfig.VERSION_NAME,
                mainDispatcher = Dispatchers.Unconfined,
                applicationContext = activity,
            )
        seedDatabase(baseGraph, includeUsdAndRate = true)
        val graph =
            AndroidAppGraph(
                versionName = baseGraph.versionName,
                platformInfo = baseGraph.platformInfo,
                clock = baseGraph.clock,
                idGenerator = {
                    val idx = (nextIdIndex - 1).coerceAtMost(ids.lastIndex)
                    nextIdIndex += 1
                    ids[idx]
                },
                dispatchers = baseGraph.dispatchers,
                logger = baseGraph.logger,
                databaseDriverFactory = baseGraph.databaseDriverFactory,
            )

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

        composeRule.onNodeWithTag("transactions_add_transfer_button").performScrollTo().performClick()
        waitForTag("transfer_entry_pair_card")

        // First: INR -> USD has NO saved rate.
        openSelector("transfer_entry_source_selector")
        composeRule.onNodeWithTag("transfer_source_account_option_${checkingId.value}").performClick()
        openSelector("transfer_entry_destination_selector")
        composeRule.onNodeWithTag("transfer_destination_account_option_${travelUsdId.value}").performClick()

        composeRule.onNodeWithTag("transfer_entry_fx_card").performScrollTo().assertIsDisplayed()
        waitForTag("transfer_entry_fx_no_saved_rate")

        // Swap to USD -> INR which HAS a saved rate (1 USD = 85 INR).
        composeRule.onNodeWithTag("transfer_entry_swap_button").performScrollTo().performClick()
        waitForTag("transfer_entry_fx_saved_rate_banner")

        composeRule.onNodeWithTag("transfer_entry_amount_field").performScrollTo().performTextInput("10.00")
        composeRule.onNodeWithTag("transfer_entry_fx_apply_saved_rate").performScrollTo().performClick()
        composeRule
            .onNodeWithTag("transfer_entry_fx_preview")
            .performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))

        composeRule.onNodeWithTag("transfer_entry_save_button").performScrollTo().performClick()
        waitForTag("transactions_transfer_saved_banner")

        (graph.openTransactionSession() as AppResult.Success).value.use { session ->
            runBlocking {
                val persisted = (session.transfers.getPair(generatedPairId) as AppResult.Success).value
                assertNotNull(persisted)
                val nonNull = requireNotNull(persisted)
                assertEquals(1_000L, nonNull.outLeg.enteredMinorUnits)
                assertEquals(-1_000L, nonNull.outLeg.accountDeltaMinor)
                assertEquals(85_000L, nonNull.inLeg.enteredMinorUnits)
                assertEquals(85_000L, nonNull.inLeg.accountDeltaMinor)
                val fact = requireNotNull(nonNull.exchangeFact)
                assertEquals("85", fact.exactRate.toDecimalString())
                assertEquals(TransferExchangeDerivation.SOURCE_AMOUNT_AND_RATE, fact.derivation)

                val usdBalance =
                    (session.accountBalances.getRawBalance(travelUsdId) as AppResult.Success<AccountRawBalance>).value
                val inrBalance =
                    (session.accountBalances.getRawBalance(checkingId) as AppResult.Success<AccountRawBalance>).value
                assertEquals(19_000L, usdBalance.amount.minorUnits)
                assertEquals(185_000L, inrBalance.amount.minorUnits)
            }
        }
    }

    @Test
    fun large_text_200_percent_and_empty_prerequisites_behave_cleanly() {
        val emptyState =
            TransferEntryUiState(
                financialDate = HouseholdDate(2026, 5, 12),
                options =
                    TransferEntryOptions(
                        accounts =
                            listOf(
                                TransferAccountOption(
                                    id = checkingId,
                                    name = "Main Checking",
                                    currencyId = inrId,
                                    currencyCode = inr,
                                    currencySymbol = "₹",
                                    decimalScale = 2,
                                    classification = AccountClassification.ASSET,
                                    includeInTotals = true,
                                    rawBalance = MoneyAmount(100_000L, inr),
                                ),
                            ),
                    ),
                isLoading = false,
            )
        composeRule.activityRule.scenario.onActivity {
            it.setContent {
                HouseholdTheme(dynamicColor = false) {
                    TransferEntryScreen(uiState = emptyState, onAction = {})
                }
            }
        }
        composeRule.onNodeWithTag("transfer_entry_empty_state").assertIsDisplayed()

        val activity = composeRule.activity
        val fxState =
            TransferEntryUiState(
                financialDate = HouseholdDate(2026, 5, 12),
                selectedSourceAccountId = travelUsdId,
                selectedDestinationAccountId = checkingId,
                amountText = "10.00",
                fxInputMode = TransferFxInputMode.EXCHANGE_RATE,
                exchangeRateText = "85",
                savedRateHint = TransferSavedRateHint(ExactRate(85L, 0), HouseholdDate(2026, 5, 1)),
                submissionError = "Unable to commit transfer.",
                options =
                    TransferEntryOptions(
                        accounts =
                            listOf(
                                TransferAccountOption(
                                    id = travelUsdId,
                                    name = "Travel Dollars",
                                    currencyId = usdId,
                                    currencyCode = usd,
                                    currencySymbol = "$",
                                    decimalScale = 2,
                                    classification = AccountClassification.ASSET,
                                    includeInTotals = false,
                                    rawBalance = MoneyAmount(20_000L, usd),
                                ),
                                TransferAccountOption(
                                    id = checkingId,
                                    name = "Main Checking",
                                    currencyId = inrId,
                                    currencyCode = inr,
                                    currencySymbol = "₹",
                                    decimalScale = 2,
                                    classification = AccountClassification.ASSET,
                                    includeInTotals = true,
                                    rawBalance = MoneyAmount(100_000L, inr),
                                ),
                            ),
                    ),
                isLoading = false,
            )

        composeRule.activityRule.scenario.onActivity {
            it.setContent {
                val baseDensity = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(baseDensity, fontScale = 2f)) {
                    HouseholdTheme(dynamicColor = false) {
                        Box(Modifier.width(360.dp)) {
                            TransferEntryScreen(uiState = fxState, onAction = {})
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithText(activity.getString(R.string.transfer_entry_source_label)).assertIsDisplayed()
        composeRule
            .onNodeWithText(activity.getString(R.string.transfer_entry_direction_cue))
            .performScrollTo()
            .assertIsDisplayed()
        composeRule
            .onNodeWithTag("transfer_entry_submission_error")
            .performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Assertive))
        composeRule
            .onNodeWithTag("transfer_entry_fx_preview")
            .performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        for (tag in listOf("transfer_entry_save_button", "transfer_entry_save_and_continue_button")) {
            composeRule
                .onNodeWithTag(tag)
                .performScrollTo()
                .assertIsDisplayed()
                .assertIsEnabled()
        }
    }

    @Test
    fun dirty_back_button_prompts_discard_and_keep_editing_preserves_draft() {
        val activity = composeRule.activity
        activity.deleteDatabase(DatabaseKind.HOUSEHOLD.fileName)
        val graph =
            AndroidAppGraph.create(
                versionName = BuildConfig.VERSION_NAME,
                mainDispatcher = Dispatchers.Unconfined,
                applicationContext = activity,
            )
        seedDatabase(graph)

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

        composeRule.onNodeWithTag("transactions_add_transfer_button").performScrollTo().performClick()
        waitForTag("transfer_entry_amount_field")
        composeRule.onNodeWithTag("transfer_entry_amount_field").performScrollTo().performTextInput("120.00")

        composeRule.onNodeWithTag("transfer_entry_back_button").performClick()
        waitForTag("transfer_entry_discard_confirm")
        composeRule.onNodeWithText(activity.getString(R.string.transfer_entry_keep_editing)).performClick()
        composeRule.onNodeWithTag("transfer_entry_discard_confirm").assertDoesNotExist()
        composeRule.onNodeWithTag("transfer_entry_amount_field").assertIsDisplayed()

        composeRule.onNodeWithTag("transfer_entry_back_button").performClick()
        waitForTag("transfer_entry_discard_confirm")
        composeRule.onNodeWithTag("transfer_entry_discard_confirm").performClick()
        waitForTag("transactions_add_transfer_button")
    }

    @Test
    fun create_then_edit_transfer_preserves_ids_and_updates_balances_and_fx_in_sqlite() {
        val activity = composeRule.activity
        activity.deleteDatabase(DatabaseKind.HOUSEHOLD.fileName)
        var nextIdIndex = 0
        val generatedPairId = TransferPairId.fromTrusted("60000000-0000-0000-0000-000000000001")
        val generatedOutId = "50000000-0000-0000-0000-000000000001"
        val generatedInId = "50000000-0000-0000-0000-000000000002"
        val ids = listOf(generatedPairId.value, generatedOutId, generatedInId)
        val baseGraph =
            AndroidAppGraph.create(
                versionName = BuildConfig.VERSION_NAME,
                mainDispatcher = Dispatchers.Unconfined,
                applicationContext = activity,
            )
        seedDatabase(baseGraph, includeUsdAndRate = true)
        val graph =
            AndroidAppGraph(
                versionName = baseGraph.versionName,
                platformInfo = baseGraph.platformInfo,
                clock = baseGraph.clock,
                idGenerator = {
                    val idx = nextIdIndex.coerceAtMost(ids.lastIndex)
                    nextIdIndex += 1
                    ids[idx]
                },
                dispatchers = baseGraph.dispatchers,
                logger = baseGraph.logger,
                databaseDriverFactory = baseGraph.databaseDriverFactory,
            )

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

        // 1. Create a same-currency transfer (Checking -> Savings for 250.00)
        composeRule.onNodeWithTag("transactions_add_transfer_button").performScrollTo().performClick()
        waitForTag("transfer_entry_pair_card")
        openSelector("transfer_entry_source_selector")
        composeRule.onNodeWithTag("transfer_source_account_option_${checkingId.value}").performClick()
        openSelector("transfer_entry_destination_selector")
        composeRule.onNodeWithTag("transfer_destination_account_option_${savingsId.value}").performClick()
        composeRule.onNodeWithTag("transfer_entry_amount_field").performScrollTo().performTextInput("250.00")
        composeRule.onNodeWithTag("transfer_entry_save_button").performScrollTo().performClick()
        waitForTag("transactions_edit_saved_transfer_button")

        // 2. Reopen in Edit mode from Transactions banner
        composeRule.onNodeWithTag("transactions_edit_saved_transfer_button").performScrollTo().performClick()
        waitForTag("transfer_entry_pair_card")
        composeRule.onNodeWithText(activity.getString(R.string.transfer_entry_edit_title)).assertIsDisplayed()
        composeRule.onNodeWithTag("transfer_entry_save_and_continue_button").assertDoesNotExist()
        composeRule.onNodeWithTag("transfer_entry_amount_field").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("250.00").assertIsDisplayed()

        // 3. Edit destination to Travel USD and supply destination amount (same -> cross currency)
        openSelector("transfer_entry_destination_selector")
        composeRule.onNodeWithTag("transfer_destination_account_option_${travelUsdId.value}").performClick()
        composeRule.onNodeWithTag("transfer_entry_fx_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("transfer_entry_fx_destination_field").performScrollTo().performTextInput("3.00")
        composeRule
            .onNodeWithText(activity.getString(R.string.transfer_entry_save_changes))
            .performScrollTo()
            .performClick()
        waitForTag("transactions_transfer_saved_banner")

        // 4. Verify identities preserved, FX fact created, and balances exact in SQLite
        (graph.openTransactionSession() as AppResult.Success).value.use { session ->
            runBlocking {
                val persisted = requireNotNull((session.transfers.getPair(generatedPairId) as AppResult.Success).value)
                assertEquals(generatedPairId, persisted.pair.id)
                assertEquals(generatedOutId, persisted.outLeg.id.value)
                assertEquals(generatedInId, persisted.inLeg.id.value)
                assertEquals(checkingId, persisted.outLeg.accountId)
                assertEquals(travelUsdId, persisted.inLeg.accountId)
                assertEquals(25_000L, persisted.outLeg.enteredMinorUnits)
                assertEquals(300L, persisted.inLeg.enteredMinorUnits)
                assertNotNull(persisted.exchangeFact)

                val checkingBalance =
                    (session.accountBalances.getRawBalance(checkingId) as AppResult.Success<AccountRawBalance>).value
                val savingsBalance =
                    (session.accountBalances.getRawBalance(savingsId) as AppResult.Success<AccountRawBalance>).value
                val usdBalance =
                    (session.accountBalances.getRawBalance(travelUsdId) as AppResult.Success<AccountRawBalance>).value
                assertEquals(75_000L, checkingBalance.amount.minorUnits)
                assertEquals(50_000L, savingsBalance.amount.minorUnits)
                assertEquals(20_300L, usdBalance.amount.minorUnits)
            }
        }
    }

    @Test
    fun delete_transfer_dialog_cancel_writes_nothing_and_confirm_voids_pair_and_reverts_balances() {
        val activity = composeRule.activity
        activity.deleteDatabase(DatabaseKind.HOUSEHOLD.fileName)
        var nextIdIndex = 0
        val generatedPairId = TransferPairId.fromTrusted("60000000-0000-0000-0000-000000000001")
        val ids =
            listOf(
                generatedPairId.value,
                "50000000-0000-0000-0000-000000000001",
                "50000000-0000-0000-0000-000000000002",
            )
        val baseGraph =
            AndroidAppGraph.create(
                versionName = BuildConfig.VERSION_NAME,
                mainDispatcher = Dispatchers.Unconfined,
                applicationContext = activity,
            )
        seedDatabase(baseGraph, includeUsdAndRate = true)
        val graph =
            AndroidAppGraph(
                versionName = baseGraph.versionName,
                platformInfo = baseGraph.platformInfo,
                clock = baseGraph.clock,
                idGenerator = {
                    val idx = nextIdIndex.coerceAtMost(ids.lastIndex)
                    nextIdIndex += 1
                    ids[idx]
                },
                dispatchers = baseGraph.dispatchers,
                logger = baseGraph.logger,
                databaseDriverFactory = baseGraph.databaseDriverFactory,
            )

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

        // Create a cross-currency transfer (Checking 250.00 INR -> Travel Dollars 3.00 USD)
        composeRule.onNodeWithTag("transactions_add_transfer_button").performScrollTo().performClick()
        waitForTag("transfer_entry_pair_card")
        composeRule.onNodeWithTag("transfer_entry_delete_button").assertDoesNotExist()

        openSelector("transfer_entry_source_selector")
        composeRule.onNodeWithTag("transfer_source_account_option_${checkingId.value}").performClick()
        openSelector("transfer_entry_destination_selector")
        composeRule.onNodeWithTag("transfer_destination_account_option_${travelUsdId.value}").performClick()
        composeRule.onNodeWithTag("transfer_entry_amount_field").performScrollTo().performTextInput("250.00")
        composeRule.onNodeWithTag("transfer_entry_fx_destination_field").performScrollTo().performTextInput("3.00")
        composeRule.onNodeWithTag("transfer_entry_save_button").performScrollTo().performClick()
        waitForTag("transactions_edit_saved_transfer_button")

        // Open Edit mode and request deletion -> Cancel must write nothing
        composeRule.onNodeWithTag("transactions_edit_saved_transfer_button").performScrollTo().performClick()
        waitForTag("transfer_entry_pair_card")
        composeRule.onNodeWithTag("transfer_entry_delete_button").performScrollTo().performClick()
        waitForTag("transfer_entry_delete_confirm")
        composeRule
            .onNodeWithText(
                activity.getString(
                    R.string.transfer_entry_delete_body_accounts,
                    "Main Checking",
                    "Travel Dollars",
                ),
            ).assertIsDisplayed()

        composeRule.onNodeWithTag("transfer_entry_delete_cancel").performClick()
        composeRule.onNodeWithTag("transfer_entry_delete_confirm").assertDoesNotExist()
        composeRule.onNodeWithTag("transfer_entry_delete_button").assertIsDisplayed()

        (graph.openTransactionSession() as AppResult.Success).value.use { session ->
            runBlocking {
                val stillActive =
                    requireNotNull((session.transfers.getPair(generatedPairId) as AppResult.Success).value)
                assertEquals(false, stillActive.isVoided)
                assertEquals(
                    75_000L,
                    (session.accountBalances.getRawBalance(checkingId) as AppResult.Success<AccountRawBalance>)
                        .value.amount.minorUnits,
                )
                assertEquals(
                    20_300L,
                    (session.accountBalances.getRawBalance(travelUsdId) as AppResult.Success<AccountRawBalance>)
                        .value.amount.minorUnits,
                )
            }
        }

        // Request again and confirm deletion -> returns to Transactions, reverts balances, retains historical truth
        composeRule.onNodeWithTag("transfer_entry_delete_button").performScrollTo().performClick()
        waitForTag("transfer_entry_delete_confirm")
        composeRule.onNodeWithTag("transfer_entry_delete_confirm").performClick()
        waitForTag("transactions_transfer_deleted_banner")
        composeRule.onNodeWithTag("transactions_edit_saved_transfer_button").assertDoesNotExist()

        (graph.openTransactionSession() as AppResult.Success).value.use { session ->
            runBlocking {
                val persisted = requireNotNull((session.transfers.getPair(generatedPairId) as AppResult.Success).value)
                assertTrue(persisted.isVoided)
                assertEquals(TransactionStatus.VOIDED, persisted.outLeg.status)
                assertEquals(TransactionStatus.VOIDED, persisted.inLeg.status)
                assertNotNull(persisted.exchangeFact)

                val checkingBalance =
                    (session.accountBalances.getRawBalance(checkingId) as AppResult.Success<AccountRawBalance>).value
                val usdBalance =
                    (session.accountBalances.getRawBalance(travelUsdId) as AppResult.Success<AccountRawBalance>).value
                assertEquals(100_000L, checkingBalance.amount.minorUnits)
                assertEquals(20_000L, usdBalance.amount.minorUnits)

                val reloadEdit =
                    loadTransferForEdit(
                        pairId = generatedPairId,
                        transfers = session.transfers,
                        currencies = session.currencies,
                        accounts = session.accounts,
                    )
                val failure = reloadEdit as AppResult.Failure
                assertTrue(failure.error is AppError.Validation)
            }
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

    private fun seedDatabase(
        graph: AndroidAppGraph,
        includeUsdAndRate: Boolean = false,
    ) = runBlocking {
        val now = graph.clock.now()
        val openingDate = HouseholdDate(2026, 5, 1)
        (graph.openCurrencySession() as AppResult.Success).value.use { session ->
            assertTrue(
                session.currencies.insert(
                    Currency(inrId, inr, "Indian Rupee", "₹", 2, SymbolPosition.BEFORE, CurrencyLifecycle.ACTIVE, 0),
                ) is AppResult.Success,
            )
            if (includeUsdAndRate) {
                assertTrue(
                    session.currencies.insert(
                        Currency(usdId, usd, "US Dollar", "$", 2, SymbolPosition.BEFORE, CurrencyLifecycle.ACTIVE, 1),
                    ) is AppResult.Success,
                )
            }
        }
        if (includeUsdAndRate) {
            (graph.openExchangeRateSession() as AppResult.Success).value.use { fxSession ->
                assertTrue(
                    fxSession.exchangeRates.insert(
                        ExchangeRateFact(
                            id = ExchangeRateId.fromTrusted("10000000-0000-0000-0000-000000000001"),
                            baseCurrencyId = usdId,
                            quoteCurrencyId = inrId,
                            effectiveDate = openingDate,
                            rate = ExactRate(unscaled = 85L, scale = 0),
                            source = ExchangeRateSource.MANUAL,
                            createdAt = now,
                        ),
                    ) is AppResult.Success,
                )
            }
        }

        val group =
            (graph.openAccountGroupSession() as AppResult.Success).value.use { session ->
                (session.createAccountGroup("Household", sortOrder = 0) as AppResult.Success<AccountGroup>).value
            }

        val checking =
            Account(
                id = checkingId,
                name = "Main Checking",
                groupId = group.id,
                currencyId = inrId,
                classification = AccountClassification.ASSET,
                behavior = AccountBehavior.STANDARD,
                sortOrder = 0,
                lifecycle = AccountLifecycle.ACTIVE,
                visibleInSelectors = true,
                includeInTotals = true,
                createdAt = now,
                updatedAt = now,
            )
        val savings =
            checking.copy(
                id = savingsId,
                name = "Emergency Savings",
                sortOrder = 1,
            )
        val hidden =
            checking.copy(
                id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000004"),
                name = "Hidden Account",
                sortOrder = 2,
                visibleInSelectors = false,
            )
        val archived =
            checking.copy(
                id = AccountId.fromTrusted("30000000-0000-0000-0000-000000000005"),
                name = "Archived Account",
                sortOrder = 3,
                lifecycle = AccountLifecycle.ARCHIVED,
            )
        (graph.openAccountSession() as AppResult.Success).value.use { session ->
            for (item in listOf(checking, savings, hidden, archived)) {
                assertTrue(session.accounts.insert(item) is AppResult.Success)
            }
            if (includeUsdAndRate) {
                val travel =
                    checking.copy(
                        id = travelUsdId,
                        name = "Travel Dollars",
                        currencyId = usdId,
                        sortOrder = 4,
                        includeInTotals = false,
                    )
                assertTrue(session.accounts.insert(travel) is AppResult.Success)
            }
        }

        (graph.openTransactionSession() as AppResult.Success).value.use { session ->
            assertTrue(
                session.setOpeningBalance(
                    SetOpeningBalanceCommand(checkingId, openingDate, MoneyAmount(100_000L, inr)),
                ) is AppResult.Success,
            )
            assertTrue(
                session.setOpeningBalance(
                    SetOpeningBalanceCommand(savingsId, openingDate, MoneyAmount(50_000L, inr)),
                ) is AppResult.Success,
            )
            if (includeUsdAndRate) {
                assertTrue(
                    session.setOpeningBalance(
                        SetOpeningBalanceCommand(travelUsdId, openingDate, MoneyAmount(20_000L, usd)),
                    ) is AppResult.Success,
                )
            }
        }
    }
}
