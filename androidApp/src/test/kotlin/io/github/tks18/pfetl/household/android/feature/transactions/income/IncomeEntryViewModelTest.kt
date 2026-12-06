package io.github.tks18.pfetl.household.android.feature.transactions.income

import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxInputMode
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxRateError
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxSettledError
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountBehavior
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountGroupId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountLifecycle
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryReadRepository
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryLifecycle
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyLifecycle
import io.github.tks18.pfetl.household.feature.currency.domain.RateDirection
import io.github.tks18.pfetl.household.feature.currency.domain.SymbolPosition
import io.github.tks18.pfetl.household.feature.transactions.application.CreateIncomeUseCase
import io.github.tks18.pfetl.household.feature.transactions.application.port.TransactionRepository
import io.github.tks18.pfetl.household.feature.transactions.domain.PersistedCategorizedTransaction
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeDerivation
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionExchangeFact
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.MoneyAmount
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.LocalWallTime
import io.github.tks18.pfetl.household.foundation.time.TimeZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
class IncomeEntryViewModelTest {
    private val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
    private val usdId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002")
    private val inr =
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
    private val usd =
        Currency(
            id = usdId,
            code = CurrencyCode.fromTrusted("USD"),
            name = "US Dollar",
            symbol = "$",
            decimalScale = 2,
            symbolPosition = SymbolPosition.BEFORE,
            lifecycle = CurrencyLifecycle.ACTIVE,
            sortOrder = 1,
        )
    private val usdAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000005")
    private val usdAccount =
        Account(
            id = usdAccountId,
            name = "USD Travel Wallet",
            groupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001"),
            currencyId = usdId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 4,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = EpochMillis(100L),
            updatedAt = EpochMillis(100L),
        )

    private val groupId = AccountGroupId.fromTrusted("20000000-0000-0000-0000-000000000001")
    private val checkingId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001")
    private val excludedAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000002")
    private val hiddenAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000003")
    private val archivedAccountId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000004")

    private val checkingAccount =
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
            createdAt = EpochMillis(100L),
            updatedAt = EpochMillis(100L),
        )
    private val excludedAccount =
        Account(
            id = excludedAccountId,
            name = "Excluded Reserve",
            groupId = groupId,
            currencyId = inrId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 1,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = true,
            includeInTotals = false,
            createdAt = EpochMillis(100L),
            updatedAt = EpochMillis(100L),
        )
    private val hiddenAccount =
        Account(
            id = hiddenAccountId,
            name = "Hidden Checking",
            groupId = groupId,
            currencyId = inrId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 2,
            lifecycle = AccountLifecycle.ACTIVE,
            visibleInSelectors = false,
            includeInTotals = true,
            createdAt = EpochMillis(100L),
            updatedAt = EpochMillis(100L),
        )
    private val archivedAccount =
        Account(
            id = archivedAccountId,
            name = "Archived Checking",
            groupId = groupId,
            currencyId = inrId,
            classification = AccountClassification.ASSET,
            behavior = AccountBehavior.STANDARD,
            sortOrder = 3,
            lifecycle = AccountLifecycle.ARCHIVED,
            visibleInSelectors = true,
            includeInTotals = true,
            createdAt = EpochMillis(100L),
            updatedAt = EpochMillis(100L),
        )

    private val salaryId = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000001")
    private val bonusId = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000002")
    private val hiddenIncomeId = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000003")
    private val groceriesExpenseId = CategoryId.fromTrusted("40000000-0000-0000-0000-000000000004")

    private val salaryCategory =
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
    private val bonusCategory =
        Category(
            id = bonusId,
            kind = CategoryKind.INCOME,
            name = "Bonus",
            parentId = salaryId,
            sortOrder = 1,
            lifecycle = CategoryLifecycle.ACTIVE,
            visibleInSelectors = true,
            createdAt = EpochMillis(100L),
            updatedAt = EpochMillis(100L),
        )
    private val hiddenIncomeCategory =
        Category(
            id = hiddenIncomeId,
            kind = CategoryKind.INCOME,
            name = "Hidden Income",
            parentId = null,
            sortOrder = 2,
            lifecycle = CategoryLifecycle.ACTIVE,
            visibleInSelectors = false,
            createdAt = EpochMillis(100L),
            updatedAt = EpochMillis(100L),
        )
    private val groceriesExpenseCategory =
        Category(
            id = groceriesExpenseId,
            kind = CategoryKind.EXPENSE,
            name = "Groceries",
            parentId = null,
            sortOrder = 0,
            lifecycle = CategoryLifecycle.ACTIVE,
            visibleInSelectors = true,
            createdAt = EpochMillis(100L),
            updatedAt = EpochMillis(100L),
        )

    private val fixedClock =
        object : HouseholdClock {
            override fun now(): EpochMillis = EpochMillis(1_778_572_800_000L)

            override fun today(): HouseholdDate = HouseholdDate(2026, 5, 12)

            override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("Asia/Kolkata")
        }

    @Test
    fun amount_required() {
        val harness = createHarness()
        val viewModel = harness.viewModel

        viewModel.onAction(IncomeEntryAction.SelectAccount(checkingId))
        viewModel.onAction(IncomeEntryAction.SelectCategory(salaryId))
        viewModel.onAction(IncomeEntryAction.Save)
        ShadowLooper.idleMainLooper()

        assertEquals(IncomeAmountError.Required, viewModel.uiState.value.validation.amountError)
        assertEquals(0, harness.transactions.insertAttempts)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun account_required() {
        val harness = createHarness()
        val viewModel = harness.viewModel

        viewModel.onAction(IncomeEntryAction.AmountChanged("500.00"))
        viewModel.onAction(IncomeEntryAction.SelectCategory(salaryId))
        viewModel.onAction(IncomeEntryAction.Save)
        ShadowLooper.idleMainLooper()

        assertEquals(IncomeSelectionError.Required, viewModel.uiState.value.validation.accountError)
        assertEquals(0, harness.transactions.insertAttempts)
    }

    @Test
    fun income_category_required() {
        val harness = createHarness()
        val viewModel = harness.viewModel

        viewModel.onAction(IncomeEntryAction.AmountChanged("500.00"))
        viewModel.onAction(IncomeEntryAction.SelectAccount(checkingId))
        viewModel.onAction(IncomeEntryAction.Save)
        ShadowLooper.idleMainLooper()

        assertEquals(IncomeSelectionError.Required, viewModel.uiState.value.validation.categoryError)
        assertEquals(0, harness.transactions.insertAttempts)
    }

    @Test
    fun negative_income_enters_correction_state() {
        val harness = createHarness()
        val viewModel = harness.viewModel

        assertFalse(viewModel.uiState.value.isCorrectionMode)
        viewModel.onAction(IncomeEntryAction.AmountChanged("-250.00"))
        assertTrue(viewModel.uiState.value.isCorrectionMode)

        viewModel.onAction(IncomeEntryAction.SelectAccount(checkingId))
        viewModel.onAction(IncomeEntryAction.SelectCategory(salaryId))
        viewModel.onAction(IncomeEntryAction.Save)
        ShadowLooper.idleMainLooper()

        assertEquals(1, harness.transactions.inserted.size)
        val saved = harness.transactions.inserted.single()
        assertEquals(TransactionKind.INCOME, saved.kind)
        assertEquals(-25_000L, saved.enteredMinorUnits)
        assertEquals(-25_000L, saved.accountDeltaMinor)
    }

    @Test
    fun save_disabled_while_saving() {
        val gate = CompletableDeferred<Unit>()
        val harness = createHarness(insertGate = gate)
        val viewModel = harness.viewModel

        viewModel.onAction(IncomeEntryAction.AmountChanged("1000.00"))
        viewModel.onAction(IncomeEntryAction.SelectAccount(checkingId))
        viewModel.onAction(IncomeEntryAction.SelectCategory(salaryId))

        viewModel.onAction(IncomeEntryAction.Save)
        assertTrue(viewModel.uiState.value.isSaving)

        // Back request while saving must neither discard nor prompt.
        viewModel.onAction(IncomeEntryAction.NavigateBackRequested)
        assertFalse(viewModel.uiState.value.showDiscardConfirmation)

        gate.complete(Unit)
        ShadowLooper.idleMainLooper()

        assertFalse(viewModel.uiState.value.isSaving)
        assertEquals(1, harness.transactions.inserted.size)
    }

    @Test
    fun double_tap_invokes_use_case_once() {
        val gate = CompletableDeferred<Unit>()
        val harness = createHarness(insertGate = gate)
        val viewModel = harness.viewModel

        viewModel.onAction(IncomeEntryAction.AmountChanged("125.00"))
        viewModel.onAction(IncomeEntryAction.SelectAccount(checkingId))
        viewModel.onAction(IncomeEntryAction.SelectCategory(salaryId))

        viewModel.onAction(IncomeEntryAction.Save)
        viewModel.onAction(IncomeEntryAction.Save)
        viewModel.onAction(IncomeEntryAction.SaveAndContinue)

        assertEquals(1, harness.transactions.insertAttempts)

        gate.complete(Unit)
        ShadowLooper.idleMainLooper()

        assertEquals(1, harness.transactions.insertAttempts)
        assertEquals(1, harness.transactions.inserted.size)
    }

    @Test
    fun application_validation_error_preserves_draft() {
        val harness =
            createHarness(
                forcedInsertError =
                    AppError.Validation(
                        field = "accountId",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Archived account cannot be used for new financial activity.",
                    ),
            )
        val viewModel = harness.viewModel
        val chosenDate = HouseholdDate(2026, 5, 11)
        val chosenTime = LocalWallTime(10, 45)

        viewModel.onAction(IncomeEntryAction.AmountChanged("777.75"))
        viewModel.onAction(IncomeEntryAction.SelectAccount(checkingId))
        viewModel.onAction(IncomeEntryAction.SelectCategory(bonusId))
        viewModel.onAction(IncomeEntryAction.SelectDate(chosenDate))
        viewModel.onAction(IncomeEntryAction.SelectTime(chosenTime))
        viewModel.onAction(IncomeEntryAction.Save)
        ShadowLooper.idleMainLooper()

        val state = viewModel.uiState.value
        assertFalse(state.isSaving)
        assertEquals("777.75", state.amountText)
        assertEquals(checkingId, state.selectedAccountId)
        assertEquals(bonusId, state.selectedCategoryId)
        assertEquals(chosenDate, state.financialDate)
        assertEquals(chosenTime, state.occurredTime)
        assertEquals(
            IncomeSelectionError.ApplicationMessage("Archived account cannot be used for new financial activity."),
            state.validation.accountError,
        )
        assertEquals(
            "Archived account cannot be used for new financial activity.",
            state.submissionError,
        )
    }

    @Test
    fun success_clears_or_navigates_exactly_once() =
        runBlocking {
            val harness = createHarness()
            val viewModel = harness.viewModel
            val collectedEffects = mutableListOf<IncomeEntryEffect>()
            val collectorJob =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    viewModel.effects.toList(collectedEffects)
                }

            viewModel.onAction(IncomeEntryAction.AmountChanged("300.00"))
            viewModel.onAction(IncomeEntryAction.SelectAccount(checkingId))
            viewModel.onAction(IncomeEntryAction.SelectCategory(salaryId))
            viewModel.onAction(IncomeEntryAction.SelectYesterday)
            viewModel.onAction(IncomeEntryAction.SelectTime(LocalWallTime(8, 15)))
            viewModel.onAction(IncomeEntryAction.SaveAndContinue)
            ShadowLooper.idleMainLooper()
            yield()

            val afterContinue = viewModel.uiState.value
            assertEquals("", afterContinue.amountText)
            assertNull(afterContinue.selectedCategoryId)
            assertNull(afterContinue.occurredTime)
            assertEquals(checkingId, afterContinue.selectedAccountId)
            assertEquals(HouseholdDate(2026, 5, 11), afterContinue.financialDate)
            assertFalse(afterContinue.hasUnsavedChanges)
            assertEquals(1, afterContinue.savedTransactionCount)

            viewModel.onAction(IncomeEntryAction.AmountChanged("450.00"))
            viewModel.onAction(IncomeEntryAction.SelectCategory(bonusId))
            viewModel.onAction(IncomeEntryAction.Save)
            ShadowLooper.idleMainLooper()
            yield()

            // A subsequent Save call after exit is ignored.
            viewModel.onAction(IncomeEntryAction.Save)
            ShadowLooper.idleMainLooper()
            yield()

            assertEquals(2, harness.transactions.inserted.size)
            val savedEffects = collectedEffects.filterIsInstance<IncomeEntryEffect.SavedAndReadyForNext>()
            val exitEffects = collectedEffects.filterIsInstance<IncomeEntryEffect.NavigateBackAfterSave>()
            assertEquals(1, savedEffects.size)
            assertEquals(1, exitEffects.size)

            collectorJob.cancel()
        }

    @Test
    fun back_on_dirty_draft_prompts() =
        runBlocking {
            val harness = createHarness()
            val viewModel = harness.viewModel
            val collectedEffects = mutableListOf<IncomeEntryEffect>()
            val collectorJob =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    viewModel.effects.toList(collectedEffects)
                }

            viewModel.onAction(IncomeEntryAction.AmountChanged("50"))
            assertTrue(viewModel.uiState.value.hasUnsavedChanges)

            viewModel.onAction(IncomeEntryAction.NavigateBackRequested)
            ShadowLooper.idleMainLooper()
            yield()

            assertTrue(viewModel.uiState.value.showDiscardConfirmation)
            assertTrue(collectedEffects.isEmpty())

            viewModel.onAction(IncomeEntryAction.DismissDiscardDialog)
            assertFalse(viewModel.uiState.value.showDiscardConfirmation)

            viewModel.onAction(IncomeEntryAction.NavigateBackRequested)
            viewModel.onAction(IncomeEntryAction.ConfirmDiscard)
            ShadowLooper.idleMainLooper()
            yield()

            assertEquals(listOf(IncomeEntryEffect.DiscardAndNavigateBack), collectedEffects)
            collectorJob.cancel()
        }

    @Test
    fun back_on_clean_draft_exits() =
        runBlocking {
            val harness = createHarness()
            val viewModel = harness.viewModel
            val collectedEffects = mutableListOf<IncomeEntryEffect>()
            val collectorJob =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    viewModel.effects.toList(collectedEffects)
                }

            assertFalse(viewModel.uiState.value.hasUnsavedChanges)
            viewModel.onAction(IncomeEntryAction.NavigateBackRequested)
            ShadowLooper.idleMainLooper()
            yield()

            assertFalse(viewModel.uiState.value.showDiscardConfirmation)
            assertEquals(listOf(IncomeEntryEffect.DiscardAndNavigateBack), collectedEffects)
            collectorJob.cancel()
        }

    @Test
    fun income_selector_never_shows_expense_category() {
        val harness = createHarness()
        val viewModel = harness.viewModel

        val categoryIds =
            viewModel.uiState.value.availableCategories
                .map { it.id }
        assertEquals(listOf(salaryId, bonusId), categoryIds)
        assertFalse(groceriesExpenseId in categoryIds)
        assertFalse(hiddenIncomeId in categoryIds)
    }

    @Test
    fun hidden_archived_account_not_selectable() {
        val harness = createHarness()
        val viewModel = harness.viewModel

        val accountIds =
            viewModel.uiState.value.availableAccounts
                .map { it.id }
        assertEquals(listOf(checkingId, excludedAccountId), accountIds)
        assertFalse(hiddenAccountId in accountIds)
        assertFalse(archivedAccountId in accountIds)

        // Attempting to dispatch a hidden/archived account directly does not select it.
        viewModel.onAction(IncomeEntryAction.SelectAccount(hiddenAccountId))
        viewModel.onAction(IncomeEntryAction.SelectAccount(archivedAccountId))
        assertNull(viewModel.uiState.value.selectedAccountId)
    }

    @Test
    fun overflow_input_sets_explicit_validation_without_clamping() {
        val harness = createHarness()
        val viewModel = harness.viewModel

        viewModel.onAction(IncomeEntryAction.AmountChanged("9999999999999999999999"))
        viewModel.onAction(IncomeEntryAction.SelectAccount(checkingId))
        viewModel.onAction(IncomeEntryAction.SelectCategory(salaryId))
        viewModel.onAction(IncomeEntryAction.Save)
        ShadowLooper.idleMainLooper()

        assertEquals(IncomeAmountError.Overflow, viewModel.uiState.value.validation.amountError)
        assertEquals(0, harness.transactions.insertAttempts)
    }

    @Test
    fun currency_selector_visibility_and_account_follow_and_override() {
        val singleCurrencyHarness = createHarness(currencies = listOf(inr))
        assertFalse(singleCurrencyHarness.viewModel.uiState.value.showCurrencySelector)

        val multiHarness = createHarness(currencies = listOf(inr, usd), extraAccounts = listOf(usdAccount))
        val vm = multiHarness.viewModel
        assertTrue(vm.uiState.value.showCurrencySelector)

        vm.onAction(IncomeEntryAction.SelectAccount(checkingId))
        assertEquals(inr.code, vm.uiState.value.effectiveCurrencyCode)
        assertFalse(vm.uiState.value.isCrossCurrency)

        vm.onAction(IncomeEntryAction.SelectCurrency(usd.code))
        assertEquals(usd.code, vm.uiState.value.effectiveCurrencyCode)
        assertTrue(vm.uiState.value.isCrossCurrency)
        assertTrue(vm.uiState.value.currencyOverriddenByUser)
        vm.onAction(IncomeEntryAction.SettledAmountChanged("8550.00"))

        // Switching to another INR account preserves the user's USD currency override.
        vm.onAction(IncomeEntryAction.SelectAccount(excludedAccountId))
        assertEquals(usd.code, vm.uiState.value.effectiveCurrencyCode)
        assertTrue(vm.uiState.value.isCrossCurrency)
        assertEquals("8550.00", vm.uiState.value.settledAmountText)

        // Switching to a USD account returns to same-currency and clears FX fields.
        vm.onAction(IncomeEntryAction.SelectAccount(usdAccountId))
        assertEquals(usd.code, vm.uiState.value.effectiveCurrencyCode)
        assertFalse(vm.uiState.value.isCrossCurrency)
        assertFalse(vm.uiState.value.currencyOverriddenByUser)
        assertEquals("", vm.uiState.value.settledAmountText)
    }

    @Test
    fun cross_currency_settled_amount_and_negative_correction_persist_exchange_fact() {
        val harness = createHarness(currencies = listOf(inr, usd))
        val vm = harness.viewModel

        vm.onAction(IncomeEntryAction.SelectAccount(checkingId))
        vm.onAction(IncomeEntryAction.SelectCategory(salaryId))
        vm.onAction(IncomeEntryAction.SelectCurrency(usd.code))
        vm.onAction(IncomeEntryAction.AmountChanged("100.00"))
        vm.onAction(IncomeEntryAction.SettledAmountChanged("8550.00"))
        vm.onAction(IncomeEntryAction.SaveAndContinue)
        ShadowLooper.idleMainLooper()

        assertEquals(1, harness.transactions.insertedWithFacts.size)
        val (firstRecord, firstFact) = harness.transactions.insertedWithFacts[0]
        assertEquals(855_000L, firstRecord.enteredMinorUnits)
        assertEquals(inr.id, firstRecord.currencyId)
        assertEquals(855_000L, firstRecord.accountDeltaMinor)
        assertEquals(usd.id, firstFact?.foreignCurrencyId)
        assertEquals(MoneyAmount(10_000L, usd.code), firstFact?.foreignAmount)
        assertEquals(inr.id, firstFact?.accountCurrencyId)
        assertEquals(MoneyAmount(855_000L, inr.code), firstFact?.accountAmount)
        assertEquals("85.5", firstFact?.exactRate?.toDecimalString())
        assertEquals(RateDirection.DIRECT, firstFact?.rateDirection)
        assertEquals(TransactionExchangeDerivation.EXPLICIT_AMOUNTS, firstFact?.derivation)

        // After SaveAndContinue, currency and FX fields reset cleanly to account default.
        assertEquals(inr.code, vm.uiState.value.effectiveCurrencyCode)
        assertFalse(vm.uiState.value.isCrossCurrency)
        assertFalse(vm.uiState.value.currencyOverriddenByUser)
        assertEquals("", vm.uiState.value.settledAmountText)
        assertEquals("", vm.uiState.value.exchangeRateText)

        // Record negative cross-currency correction.
        vm.onAction(IncomeEntryAction.SelectCategory(salaryId))
        vm.onAction(IncomeEntryAction.SelectCurrency(usd.code))
        vm.onAction(IncomeEntryAction.AmountChanged("-25.00"))
        vm.onAction(IncomeEntryAction.SettledAmountChanged("-2137.50"))
        vm.onAction(IncomeEntryAction.Save)
        ShadowLooper.idleMainLooper()

        assertEquals(2, harness.transactions.insertedWithFacts.size)
        val (secondRecord, secondFact) = harness.transactions.insertedWithFacts[1]
        assertEquals(-213_750L, secondRecord.accountDeltaMinor)
        assertEquals(MoneyAmount(-2_500L, usd.code), secondFact?.foreignAmount)
        assertEquals(MoneyAmount(-213_750L, inr.code), secondFact?.accountAmount)
        assertEquals("85.5", secondFact?.exactRate?.toDecimalString())
    }

    @Test
    fun cross_currency_exchange_rate_mode_rounds_half_up_and_validates_errors() {
        val harness = createHarness(currencies = listOf(inr, usd))
        val vm = harness.viewModel

        vm.onAction(IncomeEntryAction.SelectAccount(checkingId))
        vm.onAction(IncomeEntryAction.SelectCategory(salaryId))
        vm.onAction(IncomeEntryAction.SelectCurrency(usd.code))
        vm.onAction(IncomeEntryAction.AmountChanged("100.00"))

        // Sign mismatch in settled mode.
        vm.onAction(IncomeEntryAction.SettledAmountChanged("-8500.00"))
        vm.onAction(IncomeEntryAction.Save)
        ShadowLooper.idleMainLooper()
        assertEquals(TransactionFxSettledError.SignMismatch, vm.uiState.value.validation.fxSettledError)
        assertEquals(0, harness.transactions.insertAttempts)

        // Switch to rate mode and test rounds-to-zero.
        vm.onAction(IncomeEntryAction.SelectFxInputMode(TransactionFxInputMode.EXCHANGE_RATE))
        vm.onAction(IncomeEntryAction.AmountChanged("0.01"))
        vm.onAction(IncomeEntryAction.ExchangeRateChanged("0.0001"))
        vm.onAction(IncomeEntryAction.Save)
        ShadowLooper.idleMainLooper()
        assertEquals(TransactionFxRateError.RoundsToZero, vm.uiState.value.validation.fxRateError)
        assertEquals(0, harness.transactions.insertAttempts)

        // Valid HALF_UP conversion: 10.05 USD * 85.125 = 855.50625 -> 855.51 INR (85_551 minor).
        vm.onAction(IncomeEntryAction.AmountChanged("10.05"))
        vm.onAction(IncomeEntryAction.ExchangeRateChanged("85.125"))
        vm.onAction(IncomeEntryAction.Save)
        ShadowLooper.idleMainLooper()

        assertEquals(1, harness.transactions.insertedWithFacts.size)
        val (record, fact) = harness.transactions.insertedWithFacts.single()
        assertEquals(85_551L, record.accountDeltaMinor)
        assertEquals(MoneyAmount(1_005L, usd.code), fact?.foreignAmount)
        assertEquals(MoneyAmount(85_551L, inr.code), fact?.accountAmount)
        assertEquals("85.125", fact?.exactRate?.toDecimalString())
        assertEquals(TransactionExchangeDerivation.FOREIGN_AMOUNT_AND_RATE, fact?.derivation)
    }

    @Test
    fun cross_currency_repository_failure_preserves_fx_draft() {
        val harness =
            createHarness(
                currencies = listOf(inr, usd),
                forcedInsertError = AppError.StorageFailure("transaction.insert", "Unable to write."),
            )
        val vm = harness.viewModel

        vm.onAction(IncomeEntryAction.SelectAccount(checkingId))
        vm.onAction(IncomeEntryAction.SelectCategory(salaryId))
        vm.onAction(IncomeEntryAction.SelectCurrency(usd.code))
        vm.onAction(IncomeEntryAction.SelectFxInputMode(TransactionFxInputMode.EXCHANGE_RATE))
        vm.onAction(IncomeEntryAction.AmountChanged("40.00"))
        vm.onAction(IncomeEntryAction.ExchangeRateChanged("85.25"))
        vm.onAction(IncomeEntryAction.Save)
        ShadowLooper.idleMainLooper()

        val state = vm.uiState.value
        assertFalse(state.isSaving)
        assertEquals(usd.code, state.selectedCurrencyCode)
        assertTrue(state.isCrossCurrency)
        assertEquals(TransactionFxInputMode.EXCHANGE_RATE, state.fxInputMode)
        assertEquals("40.00", state.amountText)
        assertEquals("85.25", state.exchangeRateText)
        assertEquals("Unable to write.", state.submissionError)
    }

    private fun createHarness(
        insertGate: CompletableDeferred<Unit>? = null,
        forcedInsertError: AppError? = null,
        currencies: List<Currency> = listOf(inr),
        extraAccounts: List<Account> = emptyList(),
    ): Harness {
        val accountsRepo =
            FakeAccountReadRepo(
                listOf(checkingAccount, excludedAccount, hiddenAccount, archivedAccount) + extraAccounts,
            )
        val currenciesRepo = FakeCurrencyReadRepo(currencies)
        val categoriesRepo =
            FakeCategoryReadRepo(
                listOf(salaryCategory, bonusCategory, hiddenIncomeCategory, groceriesExpenseCategory),
            )
        val transactionRepo =
            FakeTransactionRepo(
                insertGate = insertGate,
                forcedInsertError = forcedInsertError,
            )
        var counter = 0
        val useCase =
            CreateIncomeUseCase(
                transactions = transactionRepo,
                accounts = accountsRepo,
                currencies = currenciesRepo,
                categories = categoriesRepo,
                idGenerator = { "50000000-0000-0000-0000-${(++counter).toString().padStart(12, '0')}" },
                clock = fixedClock,
            )
        val viewModel =
            IncomeEntryViewModel(
                accounts = accountsRepo,
                currencies = currenciesRepo,
                categories = categoriesRepo,
                createIncome = useCase,
                clock = fixedClock,
            )
        ShadowLooper.idleMainLooper()
        return Harness(viewModel = viewModel, transactions = transactionRepo)
    }

    private data class Harness(
        val viewModel: IncomeEntryViewModel,
        val transactions: FakeTransactionRepo,
    )

    private class FakeAccountReadRepo(
        private val items: List<Account>,
    ) : AccountReadRepository {
        override suspend fun get(id: AccountId): AppResult<Account?> =
            AppResult.Success(items.firstOrNull { it.id == id })

        override suspend fun listByIds(ids: Set<AccountId>): AppResult<List<Account>> =
            AppResult.Success(items.filter { it.id in ids })

        override suspend fun listByGroup(groupId: AccountGroupId): AppResult<List<Account>> =
            AppResult.Success(items.filter { it.groupId == groupId })

        override suspend fun listAll(): AppResult<List<Account>> = AppResult.Success(items)

        override suspend fun listActive(): AppResult<List<Account>> = AppResult.Success(items.filter { it.isActive })

        override suspend fun listSelectable(): AppResult<List<Account>> =
            AppResult.Success(items.filter { it.isSelectableForNewActivity })

        override suspend fun listIncludedInTotals(): AppResult<List<Account>> =
            AppResult.Success(items.filter { it.isActive && it.includeInTotals })

        override suspend fun listArchived(): AppResult<List<Account>> =
            AppResult.Success(items.filter { it.isArchived })
    }

    private class FakeCurrencyReadRepo(
        private val items: List<Currency>,
    ) : CurrencyReadRepository {
        override suspend fun get(id: CurrencyId): AppResult<Currency?> =
            AppResult.Success(items.firstOrNull { it.id == id })

        override suspend fun getByCode(code: CurrencyCode): AppResult<Currency?> =
            AppResult.Success(items.firstOrNull { it.code == code })

        override suspend fun listActive(): AppResult<List<Currency>> = AppResult.Success(items.filter { it.isActive })

        override suspend fun listAll(): AppResult<List<Currency>> = AppResult.Success(items)
    }

    private class FakeCategoryReadRepo(
        private val items: List<Category>,
    ) : CategoryReadRepository {
        override suspend fun get(id: CategoryId): AppResult<Category?> =
            AppResult.Success(items.firstOrNull { it.id == id })

        override suspend fun listRoots(
            kind: CategoryKind,
            includeArchived: Boolean,
        ): AppResult<List<Category>> =
            AppResult.Success(
                items.filter {
                    it.kind == kind && it.parentId == null && (includeArchived || it.isActive)
                },
            )

        override suspend fun listSelectableRoots(kind: CategoryKind): AppResult<List<Category>> =
            AppResult.Success(
                items.filter { it.kind == kind && it.parentId == null && it.isSelectableForNewActivity },
            )

        override suspend fun listChildren(
            parentId: CategoryId,
            includeArchived: Boolean,
        ): AppResult<List<Category>> =
            AppResult.Success(
                items.filter { it.parentId == parentId && (includeArchived || it.isActive) },
            )

        override suspend fun listSelectableChildren(parentId: CategoryId): AppResult<List<Category>> =
            AppResult.Success(items.filter { it.parentId == parentId && it.isSelectableForNewActivity })

        override suspend fun isReferenced(id: CategoryId): AppResult<Boolean> = AppResult.Success(false)
    }

    private class FakeTransactionRepo(
        private val insertGate: CompletableDeferred<Unit>?,
        private val forcedInsertError: AppError?,
    ) : TransactionRepository {
        val inserted = mutableListOf<TransactionRecord>()
        val insertedWithFacts = mutableListOf<Pair<TransactionRecord, TransactionExchangeFact?>>()
        var insertAttempts = 0

        override suspend fun insert(record: TransactionRecord): AppResult<Unit> =
            insertWithExchangeFact(record, exchangeFact = null)

        override suspend fun insertWithExchangeFact(
            record: TransactionRecord,
            exchangeFact: TransactionExchangeFact?,
        ): AppResult<Unit> {
            insertAttempts += 1
            insertGate?.await()
            if (forcedInsertError != null) {
                return AppResult.Failure(forcedInsertError)
            }
            inserted.add(record)
            insertedWithFacts.add(record to exchangeFact)
            return AppResult.Success(Unit)
        }

        override suspend fun update(record: TransactionRecord): AppResult<TransactionRecord> =
            error("Unused in IncomeEntryViewModelTest")

        override suspend fun updateWithExchangeFact(
            record: TransactionRecord,
            exchangeFact: TransactionExchangeFact?,
        ): AppResult<PersistedCategorizedTransaction> = error("Unused in IncomeEntryViewModelTest")

        override suspend fun void(
            id: TransactionId,
            voidedAt: EpochMillis,
        ): AppResult<TransactionRecord> = error("Unused in IncomeEntryViewModelTest")

        override suspend fun insertOpeningBalance(record: TransactionRecord): AppResult<Unit> =
            error("Unused in IncomeEntryViewModelTest")

        override suspend fun updateOpeningBalancePreservingId(
            accountId: AccountId,
            expectedTransactionId: TransactionId?,
            financialDate: HouseholdDate,
            occurredAt: EpochMillis?,
            rawBookBalance: MoneyAmount,
            updatedAt: EpochMillis,
        ): AppResult<TransactionRecord> = error("Unused in IncomeEntryViewModelTest")

        override suspend fun get(id: TransactionId): AppResult<TransactionRecord?> =
            AppResult.Success(inserted.firstOrNull { it.id == id })

        override suspend fun getExchangeFact(id: TransactionId): AppResult<TransactionExchangeFact?> =
            AppResult.Success(null)

        override suspend fun getWithExchangeFact(id: TransactionId): AppResult<PersistedCategorizedTransaction?> =
            AppResult.Success(inserted.firstOrNull { it.id == id }?.let { PersistedCategorizedTransaction(it) })

        override suspend fun getOpeningBalanceByAccount(accountId: AccountId): AppResult<TransactionRecord?> =
            AppResult.Success(null)

        override suspend fun selectRawBalanceMinorForAccount(
            accountId: AccountId,
            asOfDate: HouseholdDate?,
        ): AppResult<Long> =
            AppResult.Success(
                inserted
                    .filter { it.accountId == accountId && it.status == TransactionStatus.POSTED }
                    .sumOf { it.accountDeltaMinor },
            )

        override suspend fun selectRawBalancesMinorForAccounts(
            accountIds: Set<AccountId>,
            asOfDate: HouseholdDate?,
        ): AppResult<Map<AccountId, Long>> = AppResult.Success(emptyMap())

        override suspend fun selectRawBalancesMinorForAllAccounts(
            asOfDate: HouseholdDate?,
        ): AppResult<Map<AccountId, Long>> = AppResult.Success(emptyMap())
    }
}
