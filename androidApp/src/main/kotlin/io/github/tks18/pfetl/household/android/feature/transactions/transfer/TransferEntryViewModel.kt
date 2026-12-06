package io.github.tks18.pfetl.household.android.feature.transactions.transfer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.transactions.application.CreateTransferCommand
import io.github.tks18.pfetl.household.feature.transactions.application.CreatedTransfer
import io.github.tks18.pfetl.household.feature.transactions.application.DeleteTransferCommand
import io.github.tks18.pfetl.household.feature.transactions.application.DeletedTransfer
import io.github.tks18.pfetl.household.feature.transactions.application.TransferAmountSpec
import io.github.tks18.pfetl.household.feature.transactions.application.UpdateTransferCommand
import io.github.tks18.pfetl.household.feature.transactions.application.UpdatedTransfer
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferExchangeDerivation
import io.github.tks18.pfetl.household.feature.transactions.domain.TransferPairId
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.result.ValidationReason
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.LocalWallTime
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal class TransferEntryViewModel(
    private val loadOptions: suspend () -> AppResult<TransferEntryOptions>,
    private val lookupDirectRate: suspend (
        baseCurrencyId: CurrencyId,
        quoteCurrencyId: CurrencyId,
        asOfDate: HouseholdDate,
    ) -> AppResult<TransferSavedRateHint?>,
    private val createTransfer: suspend (CreateTransferCommand) -> AppResult<CreatedTransfer>,
    private val clock: HouseholdClock,
    private val editingPairId: TransferPairId? = null,
    private val loadTransfer: (suspend (TransferPairId) -> AppResult<TransferEditSeed?>)? = null,
    private val updateTransfer: (suspend (UpdateTransferCommand) -> AppResult<UpdatedTransfer>)? = null,
    private val deleteTransfer: (suspend (DeleteTransferCommand) -> AppResult<DeletedTransfer>)? = null,
    private val initialLoadError: String? = null,
) : ViewModel() {
    private val state =
        MutableStateFlow(
            TransferEntryUiState(
                financialDate = clock.today(),
                editingPairId = editingPairId,
                isLoading = false,
                loadError = initialLoadError,
            ),
        )
    val uiState = state.asStateFlow()

    private val effectChannel = Channel<TransferEntryEffect>(Channel.BUFFERED)
    val effects = effectChannel.receiveAsFlow()

    private var rateLookupJob: Job? = null
    private var exited = false
    private var seededForEdit = false

    init {
        if (initialLoadError == null) {
            reloadOptions()
        }
    }

    fun onAction(action: TransferEntryAction) {
        val current = state.value
        if (exited || current.isSaving || current.isDeleting) return
        when (action) {
            is TransferEntryAction.SourceAmountChanged ->
                if (action.text != current.amountText) {
                    state.value =
                        current.copy(
                            amountText = action.text,
                            amountError = null,
                            submissionError = null,
                        )
                }

            is TransferEntryAction.OpenPicker ->
                state.value = current.copy(picker = action.picker)

            is TransferEntryAction.SourceAccountSelected -> {
                val chosen = current.options?.accounts?.firstOrNull { it.id == action.id } ?: return
                val clearedDestination =
                    if (current.selectedDestinationAccountId == chosen.id) {
                        null
                    } else {
                        current.selectedDestinationAccountId
                    }
                state.value =
                    current.copy(
                        selectedSourceAccountId = chosen.id,
                        selectedDestinationAccountId = clearedDestination,
                        picker = null,
                        sourceAccountError = null,
                        destinationAccountError =
                            if (clearedDestination == null &&
                                current.destinationAccountError == TransferAccountError.SameAsSource
                            ) {
                                null
                            } else if (current.selectedDestinationAccountId == chosen.id) {
                                null
                            } else {
                                current.destinationAccountError
                            },
                        amountError = null,
                        fxDestinationError = null,
                        fxRateError = null,
                        submissionError = null,
                    )
                refreshSavedRateHint()
            }

            is TransferEntryAction.DestinationAccountSelected -> {
                val chosen = current.options?.accounts?.firstOrNull { it.id == action.id } ?: return
                if (chosen.id == current.selectedSourceAccountId) {
                    state.value =
                        current.copy(
                            picker = null,
                            destinationAccountError = TransferAccountError.SameAsSource,
                            submissionError = null,
                        )
                    effectChannel.trySend(TransferEntryEffect.Rejected)
                    return
                }
                state.value =
                    current.copy(
                        selectedDestinationAccountId = chosen.id,
                        picker = null,
                        destinationAccountError = null,
                        fxDestinationError = null,
                        fxRateError = null,
                        submissionError = null,
                    )
                refreshSavedRateHint()
            }

            TransferEntryAction.SwapAccounts -> {
                if (!current.canSwapAccounts) return
                state.value =
                    current.copy(
                        selectedSourceAccountId = current.selectedDestinationAccountId,
                        selectedDestinationAccountId = current.selectedSourceAccountId,
                        picker = null,
                        sourceAccountError = null,
                        destinationAccountError = null,
                        amountError = null,
                        fxDestinationError = null,
                        fxRateError = null,
                        submissionError = null,
                    )
                refreshSavedRateHint()
            }

            is TransferEntryAction.FxInputModeSelected ->
                state.value =
                    current.copy(
                        fxInputMode = action.mode,
                        fxDestinationError = null,
                        fxRateError = null,
                        submissionError = null,
                    )

            is TransferEntryAction.DestinationAmountChanged ->
                if (action.text != current.destinationAmountText) {
                    state.value =
                        current.copy(
                            destinationAmountText = action.text,
                            fxDestinationError = null,
                            submissionError = null,
                        )
                }

            is TransferEntryAction.ExchangeRateChanged ->
                if (action.text != current.exchangeRateText) {
                    state.value =
                        current.copy(
                            exchangeRateText = action.text,
                            fxRateError = null,
                            submissionError = null,
                        )
                }

            TransferEntryAction.ApplySavedRate -> {
                val hint = current.savedRateHint ?: return
                state.value =
                    current.copy(
                        fxInputMode = TransferFxInputMode.EXCHANGE_RATE,
                        exchangeRateText = TransferEntryEvaluator.formatRatePlainText(hint.rate),
                        fxRateError = null,
                        fxDestinationError = null,
                        submissionError = null,
                    )
            }

            is TransferEntryAction.DateSelected -> {
                state.value =
                    current.copy(
                        financialDate = action.date,
                        picker = null,
                        submissionError = null,
                    )
                refreshSavedRateHint()
            }

            is TransferEntryAction.TimeSelected ->
                state.value =
                    current.copy(
                        occurredTime = action.time,
                        picker = null,
                        submissionError = null,
                    )

            TransferEntryAction.DismissPicker ->
                state.value = current.copy(picker = null)

            TransferEntryAction.RetryLoad -> reloadOptions()

            TransferEntryAction.Save -> submit(continueAfterSave = false)

            TransferEntryAction.SaveAndContinue ->
                if (editingPairId == null) {
                    submit(continueAfterSave = true)
                }

            TransferEntryAction.BackRequested ->
                when {
                    current.picker != null -> state.value = current.copy(picker = null)
                    current.showDeleteConfirmation -> state.value = current.copy(showDeleteConfirmation = false)
                    current.hasUnsavedChanges -> state.value = current.copy(showDiscardConfirmation = true)
                    else -> exit()
                }

            TransferEntryAction.DiscardConfirmed ->
                if (current.showDiscardConfirmation) {
                    exit()
                }

            TransferEntryAction.KeepEditing ->
                state.value = current.copy(showDiscardConfirmation = false)

            TransferEntryAction.DeleteRequested ->
                if (current.canDelete) {
                    state.value =
                        current.copy(
                            picker = null,
                            showDiscardConfirmation = false,
                            showDeleteConfirmation = true,
                            deletionError = null,
                        )
                }

            TransferEntryAction.DeleteCancelled ->
                state.value = current.copy(showDeleteConfirmation = false)

            TransferEntryAction.DeleteConfirmed -> confirmDelete()
        }
    }

    private fun reloadOptions() {
        if (initialLoadError != null || state.value.isLoading) return
        state.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            val pairId = editingPairId
            if (pairId != null && !seededForEdit) {
                val optionsResult = loadOptions()
                val loader = loadTransfer
                if (optionsResult is AppResult.Failure) {
                    state.update { it.copy(isLoading = false, loadError = optionsResult.error.message) }
                    return@launch
                }
                if (loader == null) {
                    state.update {
                        it.copy(isLoading = false, loadError = "Transfer edit loader is unavailable.")
                    }
                    return@launch
                }
                when (val seedResult = loader(pairId)) {
                    is AppResult.Failure ->
                        state.update { it.copy(isLoading = false, loadError = seedResult.error.message) }

                    is AppResult.Success -> {
                        val seed = seedResult.value
                        if (seed == null) {
                            state.update {
                                it.copy(isLoading = false, loadError = "This transfer could not be found.")
                            }
                            return@launch
                        }
                        seededForEdit = true
                        val loadedOptions = (optionsResult as AppResult.Success).value
                        state.update { it.withEditSeed(loadedOptions, seed) }
                        refreshSavedRateHint()
                    }
                }
            } else {
                when (val result = loadOptions()) {
                    is AppResult.Failure ->
                        state.update {
                            it.copy(
                                isLoading = false,
                                loadError = result.error.message,
                            )
                        }
                    is AppResult.Success -> {
                        state.update { it.withOptions(result.value) }
                        refreshSavedRateHint()
                    }
                }
            }
        }
    }

    private fun TransferEntryUiState.withOptions(loaded: TransferEntryOptions): TransferEntryUiState {
        val sourceUnavailable =
            selectedSourceAccountId != null && loaded.accounts.none { it.id == selectedSourceAccountId }
        val destinationUnavailable =
            selectedDestinationAccountId != null && loaded.accounts.none { it.id == selectedDestinationAccountId }
        return copy(
            isLoading = false,
            options = loaded,
            selectedSourceAccountId = selectedSourceAccountId.takeUnless { sourceUnavailable },
            selectedDestinationAccountId = selectedDestinationAccountId.takeUnless { destinationUnavailable },
            sourceAccountError = if (sourceUnavailable) TransferAccountError.Unavailable else sourceAccountError,
            destinationAccountError =
                if (destinationUnavailable) {
                    TransferAccountError.Unavailable
                } else {
                    destinationAccountError
                },
        )
    }

    private fun TransferEntryUiState.withEditSeed(
        loaded: TransferEntryOptions,
        seed: TransferEditSeed,
    ): TransferEntryUiState {
        val loadedAmountText =
            TransferEntryEvaluator.formatMinorUnitsPlainText(
                minorUnits = seed.sourceEnteredMinorUnits,
                decimalScale = seed.sourceDecimalScale,
            )
        val loadedTime =
            seed.occurredAt?.let { instant ->
                val zoned =
                    Instant
                        .ofEpochMilli(instant.value)
                        .atZone(ZoneId.of(clock.currentZoneId().value))
                LocalWallTime(hour = zoned.hour, minute = zoned.minute)
            }
        val fact = seed.exchangeFact
        val loadedFxMode =
            when (fact?.derivation) {
                TransferExchangeDerivation.SOURCE_AMOUNT_AND_RATE -> TransferFxInputMode.EXCHANGE_RATE
                TransferExchangeDerivation.EXPLICIT_AMOUNTS, null -> TransferFxInputMode.DESTINATION_AMOUNT
            }
        val loadedDestinationText =
            if (fact != null && fact.derivation == TransferExchangeDerivation.EXPLICIT_AMOUNTS) {
                TransferEntryEvaluator.formatMinorUnitsPlainText(
                    minorUnits = seed.destinationEnteredMinorUnits,
                    decimalScale = seed.destinationDecimalScale,
                )
            } else {
                ""
            }
        val loadedRateText =
            if (fact != null && fact.derivation == TransferExchangeDerivation.SOURCE_AMOUNT_AND_RATE) {
                TransferEntryEvaluator.formatRatePlainText(fact.exactRate)
            } else {
                ""
            }
        val sourceAvailable = loaded.accounts.any { it.id == seed.sourceAccountId }
        val destinationAvailable = loaded.accounts.any { it.id == seed.destinationAccountId }

        return copy(
            isLoading = false,
            loadError = null,
            options = loaded,
            expectedUpdatedAt = seed.updatedAt,
            selectedSourceAccountId = seed.sourceAccountId.takeIf { sourceAvailable },
            selectedDestinationAccountId = seed.destinationAccountId.takeIf { destinationAvailable },
            financialDate = seed.financialDate,
            occurredTime = loadedTime,
            amountText = loadedAmountText,
            fxInputMode = loadedFxMode,
            destinationAmountText = loadedDestinationText,
            exchangeRateText = loadedRateText,
            baselineDate = seed.financialDate,
            baselineOccurredTime = loadedTime,
            baselineSourceAccountId = seed.sourceAccountId.takeIf { sourceAvailable },
            baselineDestinationAccountId = seed.destinationAccountId.takeIf { destinationAvailable },
            baselineSourceAccountName = seed.sourceAccountName.takeIf { it.isNotBlank() },
            baselineDestinationAccountName = seed.destinationAccountName.takeIf { it.isNotBlank() },
            baselineAmountText = loadedAmountText,
            baselineFxInputMode = loadedFxMode,
            baselineDestinationAmountText = loadedDestinationText,
            baselineExchangeRateText = loadedRateText,
            sourceAccountError = if (sourceAvailable) null else TransferAccountError.Unavailable,
            destinationAccountError = if (destinationAvailable) null else TransferAccountError.Unavailable,
            amountError = null,
            fxDestinationError = null,
            fxRateError = null,
            submissionError = null,
            formRevision = formRevision + 1,
        )
    }

    private fun refreshSavedRateHint() {
        rateLookupJob?.cancel()
        val current = state.value
        val source = current.sourceAccount
        val destination = current.destinationAccount
        if (source == null || destination == null || source.currencyId == destination.currencyId) {
            state.update { it.copy(isRateLookupLoading = false, savedRateHint = null) }
            return
        }

        val targetSourceId = source.id
        val targetDestinationId = destination.id
        val targetDate = current.financialDate
        state.update { it.copy(isRateLookupLoading = true, savedRateHint = null) }
        rateLookupJob =
            viewModelScope.launch {
                val result =
                    lookupDirectRate(
                        source.currencyId,
                        destination.currencyId,
                        targetDate,
                    )
                state.update { latest ->
                    if (latest.selectedSourceAccountId == targetSourceId &&
                        latest.selectedDestinationAccountId == targetDestinationId &&
                        latest.financialDate == targetDate
                    ) {
                        latest.copy(
                            isRateLookupLoading = false,
                            savedRateHint = (result as? AppResult.Success)?.value,
                        )
                    } else {
                        latest
                    }
                }
            }
    }

    private fun submit(continueAfterSave: Boolean) {
        val current = state.value
        if (current.isLoading || current.loadError != null || current.options?.hasPrerequisites != true) return

        val source = current.sourceAccount
        val destination = current.destinationAccount
        val computedSourceError =
            if (source == null) {
                current.sourceAccountError ?: TransferAccountError.Required
            } else {
                null
            }
        val computedDestinationError =
            when {
                destination == null -> current.destinationAccountError ?: TransferAccountError.Required
                source != null && destination.id == source.id -> TransferAccountError.SameAsSource
                else -> null
            }

        val parseCurrency = source?.currencyCode ?: fallbackCurrency
        val parseScale = source?.decimalScale ?: FALLBACK_SCALE
        val amountParse =
            TransferEntryEvaluator.parsePositiveSourceAmount(
                rawText = current.amountText,
                currencyCode = parseCurrency,
                decimalScale = parseScale,
            )
        val parsedSourceAmount = (amountParse as? TransferSourceAmountParse.Valid)?.amount
        val computedAmountError = (amountParse as? TransferSourceAmountParse.Invalid)?.error

        val fxResolution =
            if (source != null && destination != null && source.currencyCode != destination.currencyCode) {
                TransferEntryEvaluator.resolveCrossCurrency(
                    sourceAmount = parsedSourceAmount,
                    sourceScale = source.decimalScale,
                    destinationCurrencyCode = destination.currencyCode,
                    destinationScale = destination.decimalScale,
                    fxInputMode = current.fxInputMode,
                    destinationAmountText = current.destinationAmountText,
                    exchangeRateText = current.exchangeRateText,
                )
            } else {
                parsedSourceAmount?.let { TransferFxResolution.Resolved(TransferAmountSpec.SameCurrency(it)) }
                    ?: TransferFxResolution.Invalid()
            }

        val fxInvalid = fxResolution as? TransferFxResolution.Invalid
        if (source == null ||
            destination == null ||
            computedDestinationError != null ||
            computedAmountError != null ||
            fxInvalid != null
        ) {
            state.value =
                current.copy(
                    sourceAccountError = computedSourceError,
                    destinationAccountError = computedDestinationError,
                    amountError = computedAmountError,
                    fxDestinationError = fxInvalid?.destinationError,
                    fxRateError = fxInvalid?.rateError,
                    submissionError = null,
                )
            effectChannel.trySend(TransferEntryEffect.Rejected)
            return
        }

        val spec = (fxResolution as TransferFxResolution.Resolved).spec
        val occurredAt =
            current.occurredTime?.let { time ->
                val instant =
                    LocalDate
                        .of(
                            current.financialDate.year,
                            current.financialDate.month,
                            current.financialDate.dayOfMonth,
                        ).atTime(time.hour, time.minute)
                        .atZone(ZoneId.of(clock.currentZoneId().value))
                        .toInstant()
                EpochMillis(instant.toEpochMilli())
            }

        val editPairId = editingPairId
        if (editPairId != null) {
            val updater = updateTransfer
            if (updater == null) {
                state.value = current.copy(submissionError = "Transfer update handler is unavailable.")
                effectChannel.trySend(TransferEntryEffect.Rejected)
                return
            }
            val command =
                UpdateTransferCommand(
                    transferPairId = editPairId,
                    sourceAccountId = source.id,
                    destinationAccountId = destination.id,
                    amountSpec = spec,
                    financialDate = current.financialDate,
                    occurredAt = occurredAt,
                    expectedUpdatedAt = current.expectedUpdatedAt,
                )
            state.value = current.copy(isSaving = true, picker = null, submissionError = null)
            viewModelScope.launch {
                when (val result = updater(command)) {
                    is AppResult.Failure -> rejectSubmission(result.error)
                    is AppResult.Success -> {
                        exited = true
                        state.update { it.copy(isSaving = false) }
                        effectChannel.trySend(TransferEntryEffect.SavedAndExit(result.value.transferPairId))
                    }
                }
            }
            return
        }

        val command =
            CreateTransferCommand(
                sourceAccountId = source.id,
                destinationAccountId = destination.id,
                amountSpec = spec,
                financialDate = current.financialDate,
                occurredAt = occurredAt,
            )

        state.value = current.copy(isSaving = true, picker = null, submissionError = null)
        viewModelScope.launch {
            when (val result = createTransfer(command)) {
                is AppResult.Failure -> rejectSubmission(result.error)
                is AppResult.Success -> {
                    if (continueAfterSave) {
                        state.update { latest ->
                            latest.copy(
                                isSaving = false,
                                selectedSourceAccountId = source.id,
                                selectedDestinationAccountId = destination.id,
                                baselineSourceAccountId = source.id,
                                baselineDestinationAccountId = destination.id,
                                baselineDate = latest.financialDate,
                                baselineOccurredTime = null,
                                baselineAmountText = "",
                                baselineFxInputMode = latest.fxInputMode,
                                baselineDestinationAmountText = "",
                                baselineExchangeRateText = "",
                                amountText = "",
                                destinationAmountText = "",
                                exchangeRateText = "",
                                occurredTime = null,
                                picker = null,
                                submissionError = null,
                                amountError = null,
                                sourceAccountError = null,
                                destinationAccountError = null,
                                fxDestinationError = null,
                                fxRateError = null,
                                formRevision = latest.formRevision + 1,
                            )
                        }
                        refreshSavedRateHint()
                        effectChannel.trySend(TransferEntryEffect.SavedAndContinue)
                    } else {
                        exited = true
                        state.update { it.copy(isSaving = false) }
                        effectChannel.trySend(TransferEntryEffect.SavedAndExit(result.value.transferPairId))
                    }
                }
            }
        }
    }

    private fun rejectSubmission(error: AppError) {
        val currentBefore = state.value
        val notFoundAccount = error as? AppError.NotFound
        val validation = error as? AppError.Validation
        val field = validation?.field

        val staleSource =
            (
                notFoundAccount?.entityKind == "Account" &&
                    notFoundAccount.identifier == currentBefore.selectedSourceAccountId?.value
            ) ||
                (
                    field == "sourceAccountId" &&
                        validation.reason == ValidationReason.INVALID_STATE
                )
        val staleDestination =
            (
                notFoundAccount?.entityKind == "Account" &&
                    notFoundAccount.identifier == currentBefore.selectedDestinationAccountId?.value
            ) ||
                (
                    field == "destinationAccountId" &&
                        validation.reason == ValidationReason.INVALID_STATE &&
                        currentBefore.selectedSourceAccountId != currentBefore.selectedDestinationAccountId &&
                        (
                            error.message.contains("active", ignoreCase = true) ||
                                error.message.contains("archived", ignoreCase = true) ||
                                error.message.contains("exist", ignoreCase = true)
                        )
                )

        state.update { current ->
            val nextSourceError =
                when {
                    staleSource -> TransferAccountError.Unavailable
                    field == "sourceAccountId" -> TransferAccountError.ApplicationMessage(error.message)
                    else -> current.sourceAccountError
                }
            val nextDestinationError =
                when {
                    staleDestination -> TransferAccountError.Unavailable
                    field == "destinationAccountId" &&
                        current.selectedSourceAccountId == current.selectedDestinationAccountId ->
                        TransferAccountError.SameAsSource

                    field == "destinationAccountId" -> TransferAccountError.ApplicationMessage(error.message)
                    else -> current.destinationAccountError
                }
            val nextAmountError =
                if (field == "enteredAmountMinor" ||
                    field == "enteredAmount" ||
                    field == "sourceAmountMinor" ||
                    field == "sourceAmount"
                ) {
                    TransferAmountError.ApplicationMessage(error.message)
                } else {
                    current.amountError
                }
            val isFxField =
                field == "destinationAmountMinor" ||
                    field == "destinationAmount" ||
                    field == "destinationCurrency" ||
                    field == "exactRate" ||
                    field == "rateDirection" ||
                    field == "rateQuoteCurrency" ||
                    field == "rateCurrencyPair"
            val nextFxDestinationError =
                if (isFxField && current.fxInputMode == TransferFxInputMode.DESTINATION_AMOUNT) {
                    TransferFxDestinationError.ApplicationMessage(error.message)
                } else {
                    current.fxDestinationError
                }
            val nextFxRateError =
                if (isFxField && current.fxInputMode == TransferFxInputMode.EXCHANGE_RATE) {
                    TransferFxRateError.ApplicationMessage(error.message)
                } else {
                    current.fxRateError
                }

            current.copy(
                isSaving = false,
                submissionError = error.message,
                selectedSourceAccountId = current.selectedSourceAccountId.takeUnless { staleSource },
                selectedDestinationAccountId = current.selectedDestinationAccountId.takeUnless { staleDestination },
                sourceAccountError = nextSourceError,
                destinationAccountError = nextDestinationError,
                amountError = nextAmountError,
                fxDestinationError = nextFxDestinationError,
                fxRateError = nextFxRateError,
            )
        }
        effectChannel.trySend(TransferEntryEffect.Rejected)
        if (staleSource || staleDestination) {
            reloadOptions()
        }
    }

    private fun confirmDelete() {
        val current = state.value
        val pairId = editingPairId ?: return
        if (!current.showDeleteConfirmation || !current.canDelete) return
        val deleter = deleteTransfer
        if (deleter == null) {
            state.value =
                current.copy(
                    showDeleteConfirmation = false,
                    deletionError = "Transfer deletion handler is unavailable.",
                )
            effectChannel.trySend(TransferEntryEffect.Rejected)
            return
        }
        state.value =
            current.copy(
                showDeleteConfirmation = false,
                isDeleting = true,
                picker = null,
                submissionError = null,
            )
        viewModelScope.launch {
            val result =
                deleter(
                    DeleteTransferCommand(
                        transferPairId = pairId,
                        expectedUpdatedAt = current.expectedUpdatedAt,
                    ),
                )
            when (result) {
                is AppResult.Failure -> {
                    state.update { it.copy(isDeleting = false, deletionError = result.error.message) }
                    effectChannel.trySend(TransferEntryEffect.Rejected)
                }

                is AppResult.Success -> {
                    exited = true
                    rateLookupJob?.cancel()
                    state.update { it.copy(isDeleting = false) }
                    effectChannel.trySend(TransferEntryEffect.DeletedAndExit(result.value.transferPairId))
                }
            }
        }
    }

    private fun exit() {
        exited = true
        rateLookupJob?.cancel()
        effectChannel.trySend(TransferEntryEffect.Exit)
    }

    override fun onCleared() {
        rateLookupJob?.cancel()
        super.onCleared()
    }

    class Factory(
        private val loadOptions: suspend () -> AppResult<TransferEntryOptions>,
        private val lookupDirectRate: suspend (
            baseCurrencyId: CurrencyId,
            quoteCurrencyId: CurrencyId,
            asOfDate: HouseholdDate,
        ) -> AppResult<TransferSavedRateHint?>,
        private val createTransfer: suspend (CreateTransferCommand) -> AppResult<CreatedTransfer>,
        private val clock: HouseholdClock,
        private val editingPairId: TransferPairId? = null,
        private val loadTransfer: (suspend (TransferPairId) -> AppResult<TransferEditSeed?>)? = null,
        private val updateTransfer: (suspend (UpdateTransferCommand) -> AppResult<UpdatedTransfer>)? = null,
        private val deleteTransfer: (suspend (DeleteTransferCommand) -> AppResult<DeletedTransfer>)? = null,
        private val initialLoadError: String? = null,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            requireNotNull(
                modelClass.cast(
                    TransferEntryViewModel(
                        loadOptions = loadOptions,
                        lookupDirectRate = lookupDirectRate,
                        createTransfer = createTransfer,
                        clock = clock,
                        editingPairId = editingPairId,
                        loadTransfer = loadTransfer,
                        updateTransfer = updateTransfer,
                        deleteTransfer = deleteTransfer,
                        initialLoadError = initialLoadError,
                    ),
                ),
            )
    }

    private companion object {
        const val FALLBACK_SCALE = 2
        val fallbackCurrency = CurrencyCode.fromTrusted("XXX")
    }
}
