package io.github.tks18.pfetl.household.android.feature.transactions.transfer

import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.transactions.application.CreateTransferCommand
import io.github.tks18.pfetl.household.feature.transactions.application.CreatedTransfer
import io.github.tks18.pfetl.household.feature.transactions.application.TransferAmountSpec
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionId
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionKind
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionRecord
import io.github.tks18.pfetl.household.feature.transactions.domain.TransactionStatus
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPair
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.money.ExactRate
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
class TransferEntryViewModelTest {
    private val today = HouseholdDate(2026, 5, 12)
    private val yesterday = HouseholdDate(2026, 5, 11)
    private val inrId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000001")
    private val usdId = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000002")
    private val inr = CurrencyCode.fromTrusted("INR")
    private val usd = CurrencyCode.fromTrusted("USD")

    private val checkingId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000001")
    private val savingsId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000002")
    private val travelUsdId = AccountId.fromTrusted("30000000-0000-0000-0000-000000000003")

    private val checkingOption =
        TransferAccountOption(
            id = checkingId,
            name = "Main Checking",
            currencyId = inrId,
            currencyCode = inr,
            currencySymbol = "₹",
            decimalScale = 2,
            classification = AccountClassification.ASSET,
            includeInTotals = true,
            rawBalance = MoneyAmount(2_500_000L, inr),
        )
    private val savingsOption =
        TransferAccountOption(
            id = savingsId,
            name = "Emergency Savings",
            currencyId = inrId,
            currencyCode = inr,
            currencySymbol = "₹",
            decimalScale = 2,
            classification = AccountClassification.ASSET,
            includeInTotals = true,
            rawBalance = MoneyAmount(5_000_000L, inr),
        )
    private val travelUsdOption =
        TransferAccountOption(
            id = travelUsdId,
            name = "Travel Dollars",
            currencyId = usdId,
            currencyCode = usd,
            currencySymbol = "$",
            decimalScale = 2,
            classification = AccountClassification.ASSET,
            includeInTotals = false,
            rawBalance = MoneyAmount(25_000L, usd),
        )

    private val allOptions =
        TransferEntryOptions(
            accounts = listOf(checkingOption, savingsOption, travelUsdOption),
        )

    private val clock =
        object : HouseholdClock {
            override fun today(): HouseholdDate = today

            override fun currentZoneId(): TimeZoneId = TimeZoneId.fromTrusted("UTC")

            override fun now(): EpochMillis = EpochMillis(1_778_544_000_000L)
        }

    @Test
    fun prerequisites_require_at_least_two_accounts() {
        val singleAccountVm =
            viewModel(
                entryOptions = TransferEntryOptions(listOf(checkingOption)),
            )
        assertFalse(
            singleAccountVm.uiState.value.options
                ?.hasPrerequisites == true,
        )

        val readyVm = viewModel()
        assertTrue(
            readyVm.uiState.value.options
                ?.hasPrerequisites == true,
        )
    }

    @Test
    fun source_cannot_be_destination_and_candidates_exclude_selected_source() {
        val vm = viewModel()

        vm.onAction(TransferEntryAction.SourceAccountSelected(checkingId))
        assertEquals(listOf(savingsOption, travelUsdOption), vm.uiState.value.destinationCandidates)

        vm.onAction(TransferEntryAction.DestinationAccountSelected(checkingId))
        assertNull(vm.uiState.value.selectedDestinationAccountId)
        assertEquals(TransferAccountError.SameAsSource, vm.uiState.value.destinationAccountError)

        vm.onAction(TransferEntryAction.DestinationAccountSelected(savingsId))
        assertEquals(savingsId, vm.uiState.value.selectedDestinationAccountId)
        assertNull(vm.uiState.value.destinationAccountError)

        // Choosing savings as the new source clears destination rather than allowing source == destination.
        vm.onAction(TransferEntryAction.SourceAccountSelected(savingsId))
        assertEquals(savingsId, vm.uiState.value.selectedSourceAccountId)
        assertNull(vm.uiState.value.selectedDestinationAccountId)
        assertEquals(listOf(checkingOption, travelUsdOption), vm.uiState.value.destinationCandidates)
    }

    @Test
    fun same_currency_transfer_uses_one_amount_path_and_submits_command() {
        val calls = mutableListOf<CreateTransferCommand>()
        val vm =
            viewModel { command ->
                calls += command
                AppResult.Success(sampleCreatedTransfer(command))
            }

        vm.onAction(TransferEntryAction.SourceAccountSelected(checkingId))
        vm.onAction(TransferEntryAction.DestinationAccountSelected(savingsId))
        assertTrue(vm.uiState.value.isSameCurrency)
        assertFalse(vm.uiState.value.isCrossCurrency)

        vm.onAction(TransferEntryAction.SourceAmountChanged("150.25"))
        vm.onAction(TransferEntryAction.DateSelected(yesterday))
        vm.onAction(TransferEntryAction.TimeSelected(LocalWallTime(9, 45)))
        vm.onAction(TransferEntryAction.Save)
        ShadowLooper.idleMainLooper()

        val command = calls.single()
        assertEquals(checkingId, command.sourceAccountId)
        assertEquals(savingsId, command.destinationAccountId)
        assertEquals(TransferAmountSpec.SameCurrency(MoneyAmount(15_025L, inr)), command.amountSpec)
        assertEquals(yesterday, command.financialDate)
        assertEquals(1_778_492_700_000L, command.occurredAt?.value)
    }

    @Test
    fun swap_accounts_reverses_direction_preserves_entered_text_and_refreshes_rate_hint() {
        val usdToInrHint = TransferSavedRateHint(ExactRate(85L, 0), yesterday)
        val vm =
            viewModel(
                lookupDirectRate = { base, quote, _ ->
                    if (base == usdId && quote == inrId) {
                        AppResult.Success(usdToInrHint)
                    } else {
                        AppResult.Success(null)
                    }
                },
            )

        vm.onAction(TransferEntryAction.SourceAccountSelected(checkingId))
        vm.onAction(TransferEntryAction.DestinationAccountSelected(travelUsdId))
        ShadowLooper.idleMainLooper()
        assertTrue(vm.uiState.value.isCrossCurrency)
        assertNull(vm.uiState.value.savedRateHint)

        vm.onAction(TransferEntryAction.SourceAmountChanged("850.00"))
        vm.onAction(TransferEntryAction.DestinationAmountChanged("10.00"))
        vm.onAction(TransferEntryAction.ExchangeRateChanged("85"))

        vm.onAction(TransferEntryAction.SwapAccounts)
        ShadowLooper.idleMainLooper()

        val swapped = vm.uiState.value
        assertEquals(travelUsdId, swapped.selectedSourceAccountId)
        assertEquals(checkingId, swapped.selectedDestinationAccountId)
        assertEquals("850.00", swapped.amountText)
        assertEquals("10.00", swapped.destinationAmountText)
        assertEquals("85", swapped.exchangeRateText)
        assertEquals(usdToInrHint, swapped.savedRateHint)

        // Apply saved rate only when user explicitly taps Apply.
        vm.onAction(TransferEntryAction.ExchangeRateChanged("86.25"))
        vm.onAction(TransferEntryAction.ApplySavedRate)
        assertEquals(TransferFxInputMode.EXCHANGE_RATE, vm.uiState.value.fxInputMode)
        assertEquals("85", vm.uiState.value.exchangeRateText)
    }

    @Test
    fun cross_currency_modes_submit_expected_amount_specs_and_validate_rate_errors() {
        val calls = mutableListOf<CreateTransferCommand>()
        val vm =
            viewModel { command ->
                calls += command
                AppResult.Success(sampleCreatedTransfer(command))
            }

        vm.onAction(TransferEntryAction.SourceAccountSelected(travelUsdId))
        vm.onAction(TransferEntryAction.DestinationAccountSelected(checkingId))
        vm.onAction(TransferEntryAction.SourceAmountChanged("100.00"))

        // Destination amount mode
        vm.onAction(TransferEntryAction.DestinationAmountChanged("8550.00"))
        vm.onAction(TransferEntryAction.SaveAndContinue)
        ShadowLooper.idleMainLooper()

        assertEquals(
            TransferAmountSpec.CrossCurrencyAmounts(
                sourceAmount = MoneyAmount(10_000L, usd),
                destinationAmount = MoneyAmount(855_000L, inr),
            ),
            calls.single().amountSpec,
        )

        // Exchange rate mode with rounds-to-zero validation
        vm.onAction(TransferEntryAction.FxInputModeSelected(TransferFxInputMode.EXCHANGE_RATE))
        vm.onAction(TransferEntryAction.SourceAmountChanged("0.01"))
        vm.onAction(TransferEntryAction.ExchangeRateChanged("0.0001"))
        vm.onAction(TransferEntryAction.Save)
        ShadowLooper.idleMainLooper()
        assertEquals(TransferFxRateError.RoundsToZero, vm.uiState.value.fxRateError)
        assertEquals(1, calls.size)

        // Valid exchange rate submission
        vm.onAction(TransferEntryAction.SourceAmountChanged("20.00"))
        vm.onAction(TransferEntryAction.ExchangeRateChanged("85.5"))
        vm.onAction(TransferEntryAction.Save)
        ShadowLooper.idleMainLooper()

        assertEquals(2, calls.size)
        val expectedRate = (ExactRate.parse("85.5") as AppResult.Success).value
        assertEquals(
            TransferAmountSpec.CrossCurrencyByRate(
                sourceAmount = MoneyAmount(2_000L, usd),
                destinationCurrency = inr,
                rate = expectedRate,
            ),
            calls[1].amountSpec,
        )
    }

    @Test
    fun invalid_amounts_and_missing_accounts_block_submit_with_field_errors() {
        val calls = mutableListOf<CreateTransferCommand>()
        val vm =
            viewModel { command ->
                calls += command
                AppResult.Success(sampleCreatedTransfer(command))
            }

        vm.onAction(TransferEntryAction.Save)
        ShadowLooper.idleMainLooper()
        assertEquals(TransferAccountError.Required, vm.uiState.value.sourceAccountError)
        assertEquals(TransferAccountError.Required, vm.uiState.value.destinationAccountError)
        assertEquals(TransferAmountError.Required, vm.uiState.value.amountError)
        assertTrue(calls.isEmpty())

        vm.onAction(TransferEntryAction.SourceAccountSelected(checkingId))
        vm.onAction(TransferEntryAction.DestinationAccountSelected(savingsId))

        val invalidAmounts =
            listOf(
                "0.00" to TransferAmountError.MustBePositive,
                "-10.00" to TransferAmountError.MustBePositive,
                "abc" to TransferAmountError.InvalidFormat,
                "12.345" to TransferAmountError.TooManyDecimals(2, inr),
                "92233720368547758.08" to TransferAmountError.Overflow,
            )
        for ((raw, expectedError) in invalidAmounts) {
            vm.onAction(TransferEntryAction.SourceAmountChanged(raw))
            vm.onAction(TransferEntryAction.Save)
            assertEquals(expectedError, vm.uiState.value.amountError)
            assertFalse(vm.uiState.value.isSaving)
        }
        assertTrue(calls.isEmpty())
    }

    @Test
    fun service_failure_preserves_user_inputs_and_maps_stale_accounts() {
        val failure = AppError.StorageFailure("transfer.insert", "Unable to write transfer.")
        val vm =
            viewModel {
                AppResult.Failure(failure)
            }
        vm.onAction(TransferEntryAction.SourceAccountSelected(travelUsdId))
        vm.onAction(TransferEntryAction.DestinationAccountSelected(checkingId))
        vm.onAction(TransferEntryAction.SourceAmountChanged("50.00"))
        vm.onAction(TransferEntryAction.FxInputModeSelected(TransferFxInputMode.EXCHANGE_RATE))
        vm.onAction(TransferEntryAction.ExchangeRateChanged("85.25"))
        vm.onAction(TransferEntryAction.DateSelected(yesterday))
        vm.onAction(TransferEntryAction.Save)
        ShadowLooper.idleMainLooper()

        val state = vm.uiState.value
        assertFalse(state.isSaving)
        assertEquals(travelUsdId, state.selectedSourceAccountId)
        assertEquals(checkingId, state.selectedDestinationAccountId)
        assertEquals("50.00", state.amountText)
        assertEquals("85.25", state.exchangeRateText)
        assertEquals(yesterday, state.financialDate)
        assertEquals(failure.message, state.submissionError)

        // Archived destination reported by service marks destination unavailable without clearing amount.
        val staleVm =
            viewModel {
                AppResult.Failure(
                    AppError.Validation(
                        field = "destinationAccountId",
                        reason = ValidationReason.INVALID_STATE,
                        message = "Destination account is archived.",
                    ),
                )
            }
        staleVm.onAction(TransferEntryAction.SourceAccountSelected(checkingId))
        staleVm.onAction(TransferEntryAction.DestinationAccountSelected(savingsId))
        staleVm.onAction(TransferEntryAction.SourceAmountChanged("100.00"))
        staleVm.onAction(TransferEntryAction.Save)
        ShadowLooper.idleMainLooper()

        assertEquals("100.00", staleVm.uiState.value.amountText)
        assertEquals(checkingId, staleVm.uiState.value.selectedSourceAccountId)
        assertNull(staleVm.uiState.value.selectedDestinationAccountId)
        assertEquals(TransferAccountError.Unavailable, staleVm.uiState.value.destinationAccountError)
        assertTrue(staleVm.uiState.value.hasUnsavedChanges)
    }

    @Test
    fun duplicate_save_while_submitting_produces_one_service_call_and_respects_save_contract() =
        runBlocking {
            val commit = CompletableDeferred<AppResult<CreatedTransfer>>()
            val calls = mutableListOf<CreateTransferCommand>()
            val vm =
                viewModel { command ->
                    calls += command
                    commit.await()
                }
            val effects = mutableListOf<TransferEntryEffect>()
            val collector = launch(start = CoroutineStart.UNDISPATCHED) { vm.effects.collect { effects += it } }
            try {
                vm.onAction(TransferEntryAction.SourceAccountSelected(checkingId))
                vm.onAction(TransferEntryAction.DestinationAccountSelected(savingsId))
                vm.onAction(TransferEntryAction.SourceAmountChanged("200.00"))
                vm.onAction(TransferEntryAction.SaveAndContinue)
                vm.onAction(TransferEntryAction.Save)
                ShadowLooper.idleMainLooper()
                yield()

                assertEquals(1, calls.size)
                assertTrue(vm.uiState.value.isSaving)
                assertTrue(effects.isEmpty())

                val created = sampleCreatedTransfer(calls.single())
                commit.complete(AppResult.Success(created))
                ShadowLooper.idleMainLooper()
                yield()

                assertEquals(listOf(TransferEntryEffect.SavedAndContinue), effects)
                assertFalse(vm.uiState.value.isSaving)
                assertEquals("", vm.uiState.value.amountText)
                assertEquals(checkingId, vm.uiState.value.selectedSourceAccountId)
                assertEquals(savingsId, vm.uiState.value.selectedDestinationAccountId)
                assertFalse(vm.uiState.value.hasUnsavedChanges)
            } finally {
                collector.cancel()
            }
        }

    @Test
    fun save_and_exit_emits_pair_id_and_ignores_further_actions() =
        runBlocking {
            val vm =
                viewModel { command ->
                    AppResult.Success(sampleCreatedTransfer(command))
                }
            val effects = mutableListOf<TransferEntryEffect>()
            val collector = launch(start = CoroutineStart.UNDISPATCHED) { vm.effects.collect { effects += it } }
            try {
                vm.onAction(TransferEntryAction.SourceAccountSelected(checkingId))
                vm.onAction(TransferEntryAction.DestinationAccountSelected(savingsId))
                vm.onAction(TransferEntryAction.SourceAmountChanged("75.00"))
                vm.onAction(TransferEntryAction.Save)
                ShadowLooper.idleMainLooper()
                yield()

                assertEquals(
                    listOf(
                        TransferEntryEffect.SavedAndExit(
                            TransferPairId.fromTrusted("60000000-0000-0000-0000-000000000001"),
                        ),
                    ),
                    effects,
                )
                vm.onAction(TransferEntryAction.SourceAmountChanged("99.00"))
                assertEquals("75.00", vm.uiState.value.amountText)
            } finally {
                collector.cancel()
            }
        }

    @Test
    fun dirty_back_prompts_discard_and_clean_back_exits() =
        runBlocking {
            val dirty = viewModel()
            dirty.onAction(TransferEntryAction.OpenPicker(TransferEntryPicker.SOURCE_ACCOUNT))
            dirty.onAction(TransferEntryAction.BackRequested)
            assertNull(dirty.uiState.value.picker)

            dirty.onAction(TransferEntryAction.SourceAmountChanged("40"))
            dirty.onAction(TransferEntryAction.BackRequested)
            assertTrue(dirty.uiState.value.showDiscardConfirmation)

            dirty.onAction(TransferEntryAction.KeepEditing)
            assertFalse(dirty.uiState.value.showDiscardConfirmation)

            val clean = viewModel()
            val effects = mutableListOf<TransferEntryEffect>()
            val collector = launch(start = CoroutineStart.UNDISPATCHED) { clean.effects.collect { effects += it } }
            try {
                clean.onAction(TransferEntryAction.BackRequested)
                yield()
                assertFalse(clean.uiState.value.showDiscardConfirmation)
                assertEquals(listOf(TransferEntryEffect.Exit), effects)
            } finally {
                collector.cancel()
            }
        }

    private fun viewModel(
        entryOptions: TransferEntryOptions = allOptions,
        lookupDirectRate: suspend (CurrencyId, CurrencyId, HouseholdDate) -> AppResult<TransferSavedRateHint?> =
            { _, _, _ -> AppResult.Success(null) },
        save: suspend (CreateTransferCommand) -> AppResult<CreatedTransfer> =
            { error("Unexpected transfer write") },
    ): TransferEntryViewModel =
        TransferEntryViewModel(
            loadOptions = { AppResult.Success(entryOptions) },
            lookupDirectRate = lookupDirectRate,
            createTransfer = save,
            clock = clock,
        ).also { ShadowLooper.idleMainLooper() }

    private fun sampleCreatedTransfer(command: CreateTransferCommand): CreatedTransfer {
        val pairId = TransferPairId.fromTrusted("60000000-0000-0000-0000-000000000001")
        val outId = TransactionId.fromTrusted("50000000-0000-0000-0000-000000000001")
        val inId = TransactionId.fromTrusted("50000000-0000-0000-0000-000000000002")
        val now = clock.now()
        val outLeg =
            TransactionRecord(
                id = outId,
                kind = TransactionKind.TRANSFER_OUT,
                status = TransactionStatus.POSTED,
                financialDate = command.financialDate,
                occurredAt = command.occurredAt,
                accountId = command.sourceAccountId,
                currencyId = inrId,
                categoryId = null,
                enteredMinorUnits = 100L,
                accountDeltaMinor = -100L,
                createdAt = now,
                updatedAt = now,
                voidedAt = null,
                transferPairId = pairId,
            )
        val inLeg =
            outLeg.copy(
                id = inId,
                kind = TransactionKind.TRANSFER_IN,
                accountId = command.destinationAccountId,
                accountDeltaMinor = 100L,
            )
        return CreatedTransfer(
            pair = TransferPair(pairId, outId, inId, now, now),
            outLeg = outLeg,
            inLeg = inLeg,
        )
    }
}
