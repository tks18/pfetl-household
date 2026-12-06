package io.github.tks18.pfetl.household.android.feature.transactions.income

import androidx.compose.runtime.Immutable
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionCurrencyOption
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxInputMode
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxRateError
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxSettledError
import io.github.tks18.pfetl.household.android.ui.presentation.ExactMoneyInputParser
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountClassification
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.LocalWallTime

@Immutable
internal data class IncomeAccountOption(
    val id: AccountId,
    val name: String,
    val currencyId: CurrencyId,
    val currencyCode: CurrencyCode,
    val currencySymbol: String?,
    val decimalScale: Int,
    val classification: AccountClassification,
    val includeInTotals: Boolean,
)

@Immutable
internal data class IncomeCategoryOption(
    val id: CategoryId,
    val name: String,
    val parentId: CategoryId?,
    val parentName: String?,
)

@Immutable
internal sealed interface IncomeAmountError {
    data object Required : IncomeAmountError

    data object InvalidFormat : IncomeAmountError

    data object ZeroNotAllowed : IncomeAmountError

    data class TooManyDecimals(
        val maxFractionDigits: Int,
        val currencyCode: CurrencyCode,
    ) : IncomeAmountError

    data object Overflow : IncomeAmountError

    data class ApplicationMessage(
        val message: String,
    ) : IncomeAmountError
}

@Immutable
internal sealed interface IncomeSelectionError {
    data object Required : IncomeSelectionError

    data class ApplicationMessage(
        val message: String,
    ) : IncomeSelectionError
}

@Immutable
internal data class IncomeEntryValidation(
    val amountError: IncomeAmountError? = null,
    val accountError: IncomeSelectionError? = null,
    val categoryError: IncomeSelectionError? = null,
    val currencyError: String? = null,
    val fxSettledError: TransactionFxSettledError? = null,
    val fxRateError: TransactionFxRateError? = null,
) {
    val hasErrors: Boolean
        get() =
            amountError != null ||
                accountError != null ||
                categoryError != null ||
                currencyError != null ||
                fxSettledError != null ||
                fxRateError != null
}

internal enum class IncomeMissingPrerequisites {
    NO_ACCOUNTS_OR_CATEGORIES,
    NO_ACCOUNTS,
    NO_CATEGORIES,
}

@Immutable
internal data class IncomeEntryUiState(
    val amountText: String = "",
    val selectedAccountId: AccountId? = null,
    val selectedCategoryId: CategoryId? = null,
    val selectedCurrencyCode: CurrencyCode? = null,
    val currencyOverriddenByUser: Boolean = false,
    val fxInputMode: TransactionFxInputMode = TransactionFxInputMode.SETTLED_AMOUNT,
    val settledAmountText: String = "",
    val exchangeRateText: String = "",
    val financialDate: HouseholdDate,
    val occurredTime: LocalWallTime? = null,
    val isSaving: Boolean = false,
    val validation: IncomeEntryValidation = IncomeEntryValidation(),
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val availableAccounts: List<IncomeAccountOption> = emptyList(),
    val availableCategories: List<IncomeCategoryOption> = emptyList(),
    val availableCurrencies: List<TransactionCurrencyOption> = emptyList(),
    val submissionError: String? = null,
    val isCategorySheetVisible: Boolean = false,
    val isAccountSheetVisible: Boolean = false,
    val isCurrencySheetVisible: Boolean = false,
    val isDatePickerVisible: Boolean = false,
    val isTimePickerVisible: Boolean = false,
    val showDiscardConfirmation: Boolean = false,
    val savedTransactionCount: Int = 0,
    val baselineAccountId: AccountId? = null,
    val baselineDate: HouseholdDate = financialDate,
    val todayDate: HouseholdDate = financialDate,
) {
    val selectedAccount: IncomeAccountOption?
        get() = selectedAccountId?.let { id -> availableAccounts.firstOrNull { it.id == id } }

    val selectedCategory: IncomeCategoryOption?
        get() = selectedCategoryId?.let { id -> availableCategories.firstOrNull { it.id == id } }

    val effectiveCurrencyCode: CurrencyCode?
        get() = selectedCurrencyCode ?: selectedAccount?.currencyCode

    val selectedCurrency: TransactionCurrencyOption?
        get() =
            effectiveCurrencyCode?.let { code ->
                availableCurrencies.firstOrNull { it.code == code }
            } ?: selectedAccount?.let { account ->
                TransactionCurrencyOption(
                    id = account.currencyId,
                    code = account.currencyCode,
                    name = account.currencyCode.value,
                    symbol = account.currencySymbol,
                    decimalScale = account.decimalScale,
                )
            }

    val isCrossCurrency: Boolean
        get() {
            val account = selectedAccount ?: return false
            val currency = effectiveCurrencyCode ?: return false
            return currency != account.currencyCode
        }

    val showCurrencySelector: Boolean
        get() = availableCurrencies.size > 1

    val isCorrectionMode: Boolean
        get() = ExactMoneyInputParser.isNegativePrefix(amountText)

    val hasUnsavedChanges: Boolean
        get() =
            amountText.isNotEmpty() ||
                selectedCategoryId != null ||
                occurredTime != null ||
                selectedAccountId != baselineAccountId ||
                financialDate != baselineDate ||
                isCrossCurrency ||
                (selectedAccountId == null && currencyOverriddenByUser) ||
                settledAmountText.isNotEmpty() ||
                exchangeRateText.isNotEmpty()

    val missingPrerequisites: IncomeMissingPrerequisites?
        get() {
            if (isLoading || loadError != null) {
                return null
            }
            return when {
                availableAccounts.isEmpty() && availableCategories.isEmpty() ->
                    IncomeMissingPrerequisites.NO_ACCOUNTS_OR_CATEGORIES

                availableAccounts.isEmpty() ->
                    IncomeMissingPrerequisites.NO_ACCOUNTS

                availableCategories.isEmpty() ->
                    IncomeMissingPrerequisites.NO_CATEGORIES

                else -> null
            }
        }
}
