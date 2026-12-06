package io.github.tks18.pfetl.household.android.feature.transactions.income

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionForeignExchangeEvaluator
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxInputMode
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxRateError
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxResolution
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxSettledError
import io.github.tks18.pfetl.household.android.feature.transactions.toTransactionCurrencyOptions
import io.github.tks18.pfetl.household.android.ui.presentation.ExactMoneyInputParser
import io.github.tks18.pfetl.household.android.ui.presentation.ExactMoneyParseResult
import io.github.tks18.pfetl.household.android.ui.presentation.MoneyParseErrorReason
import io.github.tks18.pfetl.household.feature.accounts.application.port.AccountReadRepository
import io.github.tks18.pfetl.household.feature.accounts.domain.Account
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.application.port.CategoryReadRepository
import io.github.tks18.pfetl.household.feature.categories.domain.Category
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryKind
import io.github.tks18.pfetl.household.feature.currency.application.port.CurrencyReadRepository
import io.github.tks18.pfetl.household.feature.currency.domain.Currency
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.feature.transactions.application.CategorizedAmountSpec
import io.github.tks18.pfetl.household.feature.transactions.application.CreateIncomeCommand
import io.github.tks18.pfetl.household.feature.transactions.application.CreateIncomeUseCase
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.result.AppError
import io.github.tks18.pfetl.household.foundation.result.AppResult
import io.github.tks18.pfetl.household.foundation.time.EpochMillis
import io.github.tks18.pfetl.household.foundation.time.HouseholdClock
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.LocalWallTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

internal class IncomeEntryDependencies(
    val accounts: AccountReadRepository,
    val currencies: CurrencyReadRepository,
    val categories: CategoryReadRepository,
    val createIncome: CreateIncomeUseCase,
    val onClose: () -> Unit = {},
)

internal class IncomeEntryViewModel(
    private val openDependencies: () -> AppResult<IncomeEntryDependencies>,
    private val clock: HouseholdClock,
) : ViewModel() {
    constructor(
        accounts: AccountReadRepository,
        currencies: CurrencyReadRepository,
        categories: CategoryReadRepository,
        createIncome: CreateIncomeUseCase,
        clock: HouseholdClock,
        onClose: () -> Unit = {},
    ) : this(
        openDependencies = {
            AppResult.Success(
                IncomeEntryDependencies(
                    accounts = accounts,
                    currencies = currencies,
                    categories = categories,
                    createIncome = createIncome,
                    onClose = onClose,
                ),
            )
        },
        clock = clock,
    )

    private val initialToday: HouseholdDate = clock.today()

    private val _uiState =
        MutableStateFlow(
            IncomeEntryUiState(
                financialDate = initialToday,
                baselineDate = initialToday,
                todayDate = initialToday,
            ),
        )
    val uiState: StateFlow<IncomeEntryUiState> = _uiState.asStateFlow()

    private val effectChannel = Channel<IncomeEntryEffect>(capacity = Channel.BUFFERED)
    val effects: Flow<IncomeEntryEffect> = effectChannel.receiveAsFlow()

    private var activeDependencies: IncomeEntryDependencies? = null
    private var dependenciesClosed: Boolean = false
    private var saveInFlight: Boolean = false
    private var hasExited: Boolean = false

    init {
        loadOptions()
    }

    fun onAction(action: IncomeEntryAction) {
        when (action) {
            IncomeEntryAction.RetryLoad -> loadOptions()
            is IncomeEntryAction.AmountChanged -> handleAmountChanged(action.text)
            IncomeEntryAction.ToggleSign -> handleToggleSign()
            IncomeEntryAction.OpenCategorySheet -> openCategorySheet()
            IncomeEntryAction.DismissCategorySheet -> _uiState.update { it.copy(isCategorySheetVisible = false) }
            is IncomeEntryAction.SelectCategory -> selectCategory(action.categoryId)
            IncomeEntryAction.OpenAccountSheet -> openAccountSheet()
            IncomeEntryAction.DismissAccountSheet -> _uiState.update { it.copy(isAccountSheetVisible = false) }
            is IncomeEntryAction.SelectAccount -> selectAccount(action.accountId)
            IncomeEntryAction.OpenCurrencySheet -> openCurrencySheet()
            IncomeEntryAction.DismissCurrencySheet -> _uiState.update { it.copy(isCurrencySheetVisible = false) }
            is IncomeEntryAction.SelectCurrency -> selectCurrency(action.currencyCode)
            is IncomeEntryAction.SelectFxInputMode -> selectFxInputMode(action.mode)
            is IncomeEntryAction.SettledAmountChanged -> handleSettledAmountChanged(action.text)
            is IncomeEntryAction.ExchangeRateChanged -> handleExchangeRateChanged(action.text)
            IncomeEntryAction.OpenDatePicker -> openDatePicker()
            IncomeEntryAction.DismissDatePicker -> _uiState.update { it.copy(isDatePickerVisible = false) }
            is IncomeEntryAction.SelectDate -> selectDate(action.date)
            IncomeEntryAction.SelectToday -> selectDate(clock.today())
            IncomeEntryAction.SelectYesterday -> selectDate(previousDay(clock.today()))
            IncomeEntryAction.OpenTimePicker -> openTimePicker()
            IncomeEntryAction.DismissTimePicker -> _uiState.update { it.copy(isTimePickerVisible = false) }
            is IncomeEntryAction.SelectTime -> selectTime(action.time)
            IncomeEntryAction.ClearTime -> clearTime()
            IncomeEntryAction.Save -> submit(continueAfterSave = false)
            IncomeEntryAction.SaveAndContinue -> submit(continueAfterSave = true)
            IncomeEntryAction.NavigateBackRequested -> handleNavigateBackRequested()
            IncomeEntryAction.ConfirmDiscard -> handleConfirmDiscard()
            IncomeEntryAction.DismissDiscardDialog -> _uiState.update { it.copy(showDiscardConfirmation = false) }
            IncomeEntryAction.DismissSubmissionError -> _uiState.update { it.copy(submissionError = null) }
        }
    }

    override fun onCleared() {
        closeDependenciesOnce()
        effectChannel.close()
        super.onCleared()
    }

    private fun closeDependenciesOnce() {
        if (!dependenciesClosed) {
            dependenciesClosed = true
            activeDependencies?.onClose?.invoke()
            activeDependencies = null
        }
    }

    private fun loadOptions() {
        val currentState = _uiState.value
        if (currentState.isSaving || saveInFlight || hasExited) {
            return
        }

        _uiState.update { it.copy(isLoading = true, loadError = null) }

        viewModelScope.launch {
            val dependencies = ensureDependencies()
            if (dependencies == null) {
                return@launch
            }

            val accountsResult = dependencies.accounts.listSelectable()
            if (accountsResult is AppResult.Failure) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        loadError = accountsResult.error.message,
                    )
                }
                return@launch
            }

            val currenciesResult = dependencies.currencies.listActive()
            if (currenciesResult is AppResult.Failure) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        loadError = currenciesResult.error.message,
                    )
                }
                return@launch
            }

            val rootCategoriesResult = dependencies.categories.listSelectableRoots(CategoryKind.INCOME)
            if (rootCategoriesResult is AppResult.Failure) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        loadError = rootCategoriesResult.error.message,
                    )
                }
                return@launch
            }

            val activeCurrencyList =
                (currenciesResult as AppResult.Success)
                    .value
                    .filter { it.isActive }
            val currenciesById: Map<CurrencyId, Currency> =
                activeCurrencyList.associateBy { it.id }
            val currencyOptions = activeCurrencyList.toTransactionCurrencyOptions()

            val accountOptions =
                mapAccountOptions(
                    accounts = (accountsResult as AppResult.Success).value,
                    currenciesById = currenciesById,
                )

            val categoryOptions =
                loadIncomeCategoryOptions(
                    categories = dependencies.categories,
                    roots = (rootCategoriesResult as AppResult.Success).value,
                )
            if (categoryOptions is AppResult.Failure) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        loadError = categoryOptions.error.message,
                    )
                }
                return@launch
            }

            val resolvedCategories = (categoryOptions as AppResult.Success).value
            val refreshedToday = clock.today()

            _uiState.update { state ->
                val retainedAccount =
                    state.selectedAccountId?.let { selected ->
                        accountOptions.firstOrNull { it.id == selected }
                    }
                val retainedCategoryId =
                    state.selectedCategoryId?.takeIf { selected ->
                        resolvedCategories.any { it.id == selected }
                    }
                val retainedCurrencyCode =
                    state.selectedCurrencyCode?.takeIf { selected ->
                        currencyOptions.any { it.code == selected }
                    } ?: retainedAccount?.currencyCode
                val updatedDate =
                    if (!state.hasUnsavedChanges && state.financialDate == state.todayDate) {
                        refreshedToday
                    } else {
                        state.financialDate
                    }
                state.copy(
                    isLoading = false,
                    loadError = null,
                    availableAccounts = accountOptions,
                    availableCategories = resolvedCategories,
                    availableCurrencies = currencyOptions,
                    selectedAccountId = retainedAccount?.id,
                    selectedCategoryId = retainedCategoryId,
                    selectedCurrencyCode = retainedCurrencyCode,
                    currencyOverriddenByUser =
                        state.currencyOverriddenByUser &&
                            retainedCurrencyCode != null &&
                            retainedCurrencyCode != retainedAccount?.currencyCode,
                    financialDate = updatedDate,
                    baselineDate =
                        if (!state.hasUnsavedChanges && state.baselineDate == state.todayDate) {
                            refreshedToday
                        } else {
                            state.baselineDate
                        },
                    todayDate = refreshedToday,
                )
            }
        }
    }

    private fun ensureDependencies(): IncomeEntryDependencies? {
        activeDependencies?.let { return it }
        return when (val result = openDependencies()) {
            is AppResult.Success -> {
                dependenciesClosed = false
                activeDependencies = result.value
                result.value
            }

            is AppResult.Failure -> {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        loadError = result.error.message,
                    )
                }
                null
            }
        }
    }

    private suspend fun loadIncomeCategoryOptions(
        categories: CategoryReadRepository,
        roots: List<Category>,
    ): AppResult<List<IncomeCategoryOption>> {
        val selectableRoots =
            roots
                .filter { it.kind == CategoryKind.INCOME && it.isSelectableForNewActivity }
                .sortedWith(compareBy<Category> { it.sortOrder }.thenBy { it.normalizedName })

        val flattened = mutableListOf<IncomeCategoryOption>()
        for (root in selectableRoots) {
            flattened +=
                IncomeCategoryOption(
                    id = root.id,
                    name = root.name,
                    parentId = null,
                    parentName = null,
                )
            when (val childrenResult = categories.listSelectableChildren(root.id)) {
                is AppResult.Failure -> return childrenResult
                is AppResult.Success -> {
                    val selectableChildren =
                        childrenResult.value
                            .filter { it.kind == CategoryKind.INCOME && it.isSelectableForNewActivity }
                            .sortedWith(compareBy<Category> { it.sortOrder }.thenBy { it.normalizedName })
                    for (child in selectableChildren) {
                        flattened +=
                            IncomeCategoryOption(
                                id = child.id,
                                name = child.name,
                                parentId = root.id,
                                parentName = root.name,
                            )
                    }
                }
            }
        }
        return AppResult.Success(flattened)
    }

    private fun mapAccountOptions(
        accounts: List<Account>,
        currenciesById: Map<CurrencyId, Currency>,
    ): List<IncomeAccountOption> =
        accounts
            .asSequence()
            .filter { it.isSelectableForNewActivity }
            .mapNotNull { account ->
                val currency = currenciesById[account.currencyId] ?: return@mapNotNull null
                SortableAccountOption(
                    id = account.id,
                    name = account.name,
                    currencyId = currency.id,
                    currencyCode = currency.code,
                    currencySymbol = currency.symbol,
                    decimalScale = currency.decimalScale,
                    classification = account.classification,
                    includeInTotals = account.includeInTotals,
                    sortOrder = account.sortOrder,
                    normalizedName = account.normalizedName,
                )
            }.sortedWith(compareBy<SortableAccountOption> { it.sortOrder }.thenBy { it.normalizedName })
            .map { it.toOption() }
            .toList()

    private fun handleAmountChanged(rawText: String) {
        _uiState.update { state ->
            if (state.isSaving || saveInFlight || hasExited) {
                return@update state
            }
            state.copy(
                amountText = rawText,
                validation = state.validation.copy(amountError = null),
                submissionError = null,
            )
        }
    }

    private fun handleToggleSign() {
        _uiState.update { state ->
            if (state.isSaving || saveInFlight || hasExited) {
                return@update state
            }
            val trimmedStart = state.amountText.trimStart()
            val toggled =
                if (trimmedStart.startsWith("-")) {
                    trimmedStart.substring(1)
                } else {
                    "-$trimmedStart"
                }
            state.copy(
                amountText = toggled,
                validation = state.validation.copy(amountError = null),
                submissionError = null,
            )
        }
    }

    private fun openCategorySheet() {
        _uiState.update { state ->
            if (state.isSaving || saveInFlight || state.isLoading || state.availableCategories.isEmpty()) {
                state
            } else {
                state.copy(
                    isCategorySheetVisible = true,
                    isAccountSheetVisible = false,
                    isCurrencySheetVisible = false,
                    isDatePickerVisible = false,
                    isTimePickerVisible = false,
                )
            }
        }
    }

    private fun selectCategory(categoryId: CategoryId) {
        _uiState.update { state ->
            if (state.isSaving || saveInFlight) {
                return@update state
            }
            val selectable =
                state.availableCategories.firstOrNull { it.id == categoryId }
                    ?: return@update state.copy(isCategorySheetVisible = false)
            state.copy(
                selectedCategoryId = selectable.id,
                isCategorySheetVisible = false,
                validation = state.validation.copy(categoryError = null),
                submissionError = null,
            )
        }
    }

    private fun openAccountSheet() {
        _uiState.update { state ->
            if (state.isSaving || saveInFlight || state.isLoading || state.availableAccounts.isEmpty()) {
                state
            } else {
                state.copy(
                    isAccountSheetVisible = true,
                    isCategorySheetVisible = false,
                    isCurrencySheetVisible = false,
                    isDatePickerVisible = false,
                    isTimePickerVisible = false,
                )
            }
        }
    }

    private fun selectAccount(accountId: AccountId) {
        _uiState.update { state ->
            if (state.isSaving || saveInFlight) {
                return@update state
            }
            val selectable =
                state.availableAccounts.firstOrNull { it.id == accountId }
                    ?: return@update state.copy(isAccountSheetVisible = false)
            val nextCurrencyCode =
                if (state.currencyOverriddenByUser && state.selectedCurrencyCode != null) {
                    state.selectedCurrencyCode
                } else {
                    selectable.currencyCode
                }
            val returnedToSameCurrency = nextCurrencyCode == selectable.currencyCode
            state.copy(
                selectedAccountId = selectable.id,
                selectedCurrencyCode = nextCurrencyCode,
                currencyOverriddenByUser = !returnedToSameCurrency,
                settledAmountText = if (returnedToSameCurrency) "" else state.settledAmountText,
                exchangeRateText = if (returnedToSameCurrency) "" else state.exchangeRateText,
                isAccountSheetVisible = false,
                validation =
                    state.validation.copy(
                        accountError = null,
                        amountError = null,
                        currencyError = null,
                        fxSettledError = null,
                        fxRateError = null,
                    ),
                submissionError = null,
            )
        }
    }

    private fun openCurrencySheet() {
        _uiState.update { state ->
            if (state.isSaving || saveInFlight || state.isLoading || !state.showCurrencySelector) {
                state
            } else {
                state.copy(
                    isCurrencySheetVisible = true,
                    isAccountSheetVisible = false,
                    isCategorySheetVisible = false,
                    isDatePickerVisible = false,
                    isTimePickerVisible = false,
                )
            }
        }
    }

    private fun selectCurrency(currencyCode: CurrencyCode) {
        _uiState.update { state ->
            if (state.isSaving || saveInFlight) {
                return@update state
            }
            val selectable =
                state.availableCurrencies.firstOrNull { it.code == currencyCode }
                    ?: return@update state.copy(isCurrencySheetVisible = false)
            val accountCurrency = state.selectedAccount?.currencyCode
            val isSameAsAccount = accountCurrency != null && selectable.code == accountCurrency
            state.copy(
                selectedCurrencyCode = selectable.code,
                currencyOverriddenByUser = !isSameAsAccount,
                settledAmountText = if (isSameAsAccount) "" else state.settledAmountText,
                exchangeRateText = if (isSameAsAccount) "" else state.exchangeRateText,
                isCurrencySheetVisible = false,
                validation =
                    state.validation.copy(
                        amountError = null,
                        currencyError = null,
                        fxSettledError = null,
                        fxRateError = null,
                    ),
                submissionError = null,
            )
        }
    }

    private fun selectFxInputMode(mode: TransactionFxInputMode) {
        _uiState.update { state ->
            if (state.isSaving || saveInFlight) {
                return@update state
            }
            state.copy(
                fxInputMode = mode,
                validation =
                    state.validation.copy(
                        fxSettledError = null,
                        fxRateError = null,
                    ),
                submissionError = null,
            )
        }
    }

    private fun handleSettledAmountChanged(rawText: String) {
        _uiState.update { state ->
            if (state.isSaving || saveInFlight || hasExited) {
                return@update state
            }
            state.copy(
                settledAmountText = rawText,
                validation = state.validation.copy(fxSettledError = null),
                submissionError = null,
            )
        }
    }

    private fun handleExchangeRateChanged(rawText: String) {
        _uiState.update { state ->
            if (state.isSaving || saveInFlight || hasExited) {
                return@update state
            }
            state.copy(
                exchangeRateText = rawText,
                validation = state.validation.copy(fxRateError = null),
                submissionError = null,
            )
        }
    }

    private fun openDatePicker() {
        _uiState.update { state ->
            if (state.isSaving || saveInFlight || state.isLoading || state.missingPrerequisites != null) {
                state
            } else {
                state.copy(
                    isDatePickerVisible = true,
                    isCategorySheetVisible = false,
                    isAccountSheetVisible = false,
                    isCurrencySheetVisible = false,
                    isTimePickerVisible = false,
                )
            }
        }
    }

    private fun selectDate(date: HouseholdDate) {
        _uiState.update { state ->
            if (state.isSaving || saveInFlight) {
                return@update state
            }
            state.copy(
                financialDate = date,
                isDatePickerVisible = false,
                submissionError = null,
            )
        }
    }

    private fun openTimePicker() {
        _uiState.update { state ->
            if (state.isSaving || saveInFlight || state.isLoading || state.missingPrerequisites != null) {
                state
            } else {
                state.copy(
                    isTimePickerVisible = true,
                    isCategorySheetVisible = false,
                    isAccountSheetVisible = false,
                    isCurrencySheetVisible = false,
                    isDatePickerVisible = false,
                )
            }
        }
    }

    private fun selectTime(time: LocalWallTime) {
        _uiState.update { state ->
            if (state.isSaving || saveInFlight) {
                return@update state
            }
            state.copy(
                occurredTime = time,
                isTimePickerVisible = false,
                submissionError = null,
            )
        }
    }

    private fun clearTime() {
        _uiState.update { state ->
            if (state.isSaving || saveInFlight) {
                return@update state
            }
            state.copy(
                occurredTime = null,
                submissionError = null,
            )
        }
    }

    private fun submit(continueAfterSave: Boolean) {
        if (saveInFlight || hasExited || _uiState.value.isSaving) {
            return
        }
        val state = _uiState.value
        if (state.isLoading || state.loadError != null || state.missingPrerequisites != null) {
            return
        }

        val dependencies = activeDependencies
        if (dependencies == null) {
            _uiState.update { it.copy(loadError = "Income persistence session is not ready.") }
            effectChannel.trySend(IncomeEntryEffect.TriggerRejectionFeedback)
            return
        }

        val selectedAccount = state.selectedAccount
        val selectedCategory = state.selectedCategory
        val selectedCurrency = state.selectedCurrency
        val accountError =
            if (selectedAccount == null) {
                IncomeSelectionError.Required
            } else {
                null
            }
        val categoryError =
            if (selectedCategory == null) {
                IncomeSelectionError.Required
            } else {
                null
            }

        val targetCurrencyCode = selectedCurrency?.code ?: selectedAccount?.currencyCode ?: DEFAULT_PARSE_CURRENCY
        val targetScale = selectedCurrency?.decimalScale ?: selectedAccount?.decimalScale ?: DEFAULT_PARSE_SCALE
        val amountParseResult =
            ExactMoneyInputParser.parseNonZero(
                rawText = state.amountText,
                currencyCode = targetCurrencyCode,
                decimalScale = targetScale,
            )

        val amountError =
            when (amountParseResult) {
                is ExactMoneyParseResult.Success -> null
                is ExactMoneyParseResult.Invalid ->
                    when (amountParseResult.reason) {
                        MoneyParseErrorReason.BLANK -> IncomeAmountError.Required
                        MoneyParseErrorReason.INVALID_FORMAT -> IncomeAmountError.InvalidFormat
                        MoneyParseErrorReason.TOO_MANY_DECIMAL_PLACES ->
                            IncomeAmountError.TooManyDecimals(
                                maxFractionDigits = targetScale,
                                currencyCode = targetCurrencyCode,
                            )

                        MoneyParseErrorReason.ZERO_NOT_ALLOWED -> IncomeAmountError.ZeroNotAllowed
                        MoneyParseErrorReason.OVERFLOW -> IncomeAmountError.Overflow
                    }
            }

        val parsedAmount = (amountParseResult as? ExactMoneyParseResult.Success)?.amount
        val isCrossCurrency =
            selectedAccount != null &&
                selectedCurrency != null &&
                selectedCurrency.code != selectedAccount.currencyCode

        val fxResolution =
            if (isCrossCurrency) {
                val account = checkNotNull(selectedAccount)
                TransactionForeignExchangeEvaluator.resolveCrossCurrency(
                    foreignAmount = parsedAmount,
                    foreignScale = targetScale,
                    accountCurrencyCode = account.currencyCode,
                    accountCurrencySymbol = account.currencySymbol,
                    accountScale = account.decimalScale,
                    fxInputMode = state.fxInputMode,
                    settledAmountText = state.settledAmountText,
                    exchangeRateText = state.exchangeRateText,
                )
            } else {
                parsedAmount?.let { TransactionFxResolution.Resolved(CategorizedAmountSpec.AccountCurrency(it)) }
                    ?: TransactionFxResolution.Invalid()
            }

        val fxInvalid = fxResolution as? TransactionFxResolution.Invalid
        if (accountError != null || categoryError != null || amountError != null || fxInvalid != null) {
            _uiState.update {
                it.copy(
                    validation =
                        IncomeEntryValidation(
                            amountError = amountError,
                            accountError = accountError,
                            categoryError = categoryError,
                            fxSettledError = fxInvalid?.settledError,
                            fxRateError = fxInvalid?.rateError,
                        ),
                    submissionError = null,
                )
            }
            effectChannel.trySend(IncomeEntryEffect.TriggerRejectionFeedback)
            return
        }

        val resolvedSpec = (fxResolution as TransactionFxResolution.Resolved).spec
        val commandAccount = checkNotNull(selectedAccount)
        val commandCategory = checkNotNull(selectedCategory)
        val occurredAtMillis =
            state.occurredTime?.let { wallTime ->
                combineDateAndTime(
                    date = state.financialDate,
                    time = wallTime,
                    zoneId = clock.currentZoneId().value,
                )
            }

        saveInFlight = true
        _uiState.update {
            it.copy(
                isSaving = true,
                validation = IncomeEntryValidation(),
                submissionError = null,
                showDiscardConfirmation = false,
                isCategorySheetVisible = false,
                isAccountSheetVisible = false,
                isCurrencySheetVisible = false,
                isDatePickerVisible = false,
                isTimePickerVisible = false,
            )
        }

        viewModelScope.launch {
            try {
                val result =
                    dependencies.createIncome(
                        CreateIncomeCommand(
                            accountId = commandAccount.id,
                            categoryId = commandCategory.id,
                            amountSpec = resolvedSpec,
                            financialDate = state.financialDate,
                            occurredAt = occurredAtMillis,
                        ),
                    )
                when (result) {
                    is AppResult.Success -> {
                        saveInFlight = false
                        if (continueAfterSave) {
                            _uiState.update { current ->
                                current.copy(
                                    amountText = "",
                                    selectedCategoryId = null,
                                    selectedCurrencyCode = commandAccount.currencyCode,
                                    currencyOverriddenByUser = false,
                                    fxInputMode = TransactionFxInputMode.SETTLED_AMOUNT,
                                    settledAmountText = "",
                                    exchangeRateText = "",
                                    occurredTime = null,
                                    isSaving = false,
                                    validation = IncomeEntryValidation(),
                                    submissionError = null,
                                    savedTransactionCount = current.savedTransactionCount + 1,
                                    baselineAccountId = current.selectedAccountId,
                                    baselineDate = current.financialDate,
                                )
                            }
                            effectChannel.trySend(
                                IncomeEntryEffect.SavedAndReadyForNext(result.value.transactionId),
                            )
                        } else {
                            hasExited = true
                            _uiState.update { current ->
                                current.copy(
                                    isSaving = false,
                                    savedTransactionCount = current.savedTransactionCount + 1,
                                )
                            }
                            effectChannel.trySend(
                                IncomeEntryEffect.NavigateBackAfterSave(result.value.transactionId),
                            )
                        }
                    }

                    is AppResult.Failure -> {
                        saveInFlight = false
                        val mappedValidation = mapApplicationErrorToValidation(result.error, state)
                        _uiState.update { current ->
                            current.copy(
                                isSaving = false,
                                validation = mappedValidation,
                                submissionError = result.error.message,
                            )
                        }
                        effectChannel.trySend(IncomeEntryEffect.TriggerRejectionFeedback)
                    }
                }
            } catch (cancelled: CancellationException) {
                saveInFlight = false
                _uiState.update { current -> current.copy(isSaving = false) }
                throw cancelled
            }
        }
    }

    private fun handleNavigateBackRequested() {
        if (saveInFlight || hasExited || _uiState.value.isSaving) {
            return
        }
        val state = _uiState.value
        if (state.hasUnsavedChanges) {
            _uiState.update { it.copy(showDiscardConfirmation = true) }
        } else {
            hasExited = true
            effectChannel.trySend(IncomeEntryEffect.DiscardAndNavigateBack)
        }
    }

    private fun handleConfirmDiscard() {
        if (saveInFlight || hasExited || _uiState.value.isSaving) {
            return
        }
        hasExited = true
        _uiState.update { it.copy(showDiscardConfirmation = false) }
        effectChannel.trySend(IncomeEntryEffect.DiscardAndNavigateBack)
    }

    private fun mapApplicationErrorToValidation(
        error: AppError,
        state: IncomeEntryUiState,
    ): IncomeEntryValidation =
        when (error) {
            is AppError.Validation ->
                when (error.field) {
                    "foreignAmount", "foreignAmountMinor" ->
                        IncomeEntryValidation(
                            amountError = IncomeAmountError.ApplicationMessage(error.message),
                        )

                    "foreignCurrency" ->
                        IncomeEntryValidation(
                            currencyError = error.message,
                        )

                    "exactRate" ->
                        if (state.fxInputMode == TransactionFxInputMode.EXCHANGE_RATE) {
                            IncomeEntryValidation(
                                fxRateError = TransactionFxRateError.ApplicationMessage(error.message),
                            )
                        } else {
                            IncomeEntryValidation(
                                fxSettledError = TransactionFxSettledError.ApplicationMessage(error.message),
                            )
                        }

                    "enteredAmount", "enteredAmountMinor" ->
                        if (state.isCrossCurrency) {
                            IncomeEntryValidation(
                                fxSettledError = TransactionFxSettledError.ApplicationMessage(error.message),
                            )
                        } else {
                            IncomeEntryValidation(
                                amountError = IncomeAmountError.ApplicationMessage(error.message),
                            )
                        }

                    "accountId", "currencyId" ->
                        IncomeEntryValidation(
                            accountError = IncomeSelectionError.ApplicationMessage(error.message),
                        )

                    "categoryId" ->
                        IncomeEntryValidation(
                            categoryError = IncomeSelectionError.ApplicationMessage(error.message),
                        )

                    else -> IncomeEntryValidation()
                }

            else -> IncomeEntryValidation()
        }

    private fun previousDay(date: HouseholdDate): HouseholdDate {
        val localDate = LocalDate.of(date.year, date.month, date.dayOfMonth).minusDays(1)
        return HouseholdDate(
            year = localDate.year,
            month = localDate.monthValue,
            dayOfMonth = localDate.dayOfMonth,
        )
    }

    private fun combineDateAndTime(
        date: HouseholdDate,
        time: LocalWallTime,
        zoneId: String,
    ): EpochMillis {
        val zonedDateTime =
            ZonedDateTime.of(
                date.year,
                date.month,
                date.dayOfMonth,
                time.hour,
                time.minute,
                time.second,
                0,
                ZoneId.of(zoneId),
            )
        return EpochMillis(zonedDateTime.toInstant().toEpochMilli())
    }

    class Factory(
        private val openDependencies: () -> AppResult<IncomeEntryDependencies>,
        private val clock: HouseholdClock,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(IncomeEntryViewModel::class.java)) {
                "Unsupported ViewModel class: ${modelClass.name}"
            }
            return IncomeEntryViewModel(
                openDependencies = openDependencies,
                clock = clock,
            ) as T
        }
    }

    private data class SortableAccountOption(
        val id: AccountId,
        val name: String,
        val currencyId: CurrencyId,
        val currencyCode: CurrencyCode,
        val currencySymbol: String?,
        val decimalScale: Int,
        val classification: io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification,
        val includeInTotals: Boolean,
        val sortOrder: Int,
        val normalizedName: String,
    ) {
        fun toOption(): IncomeAccountOption =
            IncomeAccountOption(
                id = id,
                name = name,
                currencyId = currencyId,
                currencyCode = currencyCode,
                currencySymbol = currencySymbol,
                decimalScale = decimalScale,
                classification = classification,
                includeInTotals = includeInTotals,
            )
    }

    private companion object {
        val DEFAULT_PARSE_CURRENCY: CurrencyCode = CurrencyCode.fromTrusted("INR")
        const val DEFAULT_PARSE_SCALE: Int = 2
    }
}
