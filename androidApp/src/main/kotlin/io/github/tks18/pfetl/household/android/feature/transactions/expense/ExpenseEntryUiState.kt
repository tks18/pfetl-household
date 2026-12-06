package io.github.tks18.pfetl.household.android.feature.transactions.expense

import androidx.compose.runtime.Immutable
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionCurrencyOption
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxInputMode
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxRateError
import io.github.tks18.pfetl.household.android.feature.transactions.TransactionFxSettledError
import io.github.tks18.pfetl.household.android.ui.presentation.ExactMoneyInputParser
import io.github.tks18.pfetl.household.android.ui.presentation.MoneyParseErrorReason
import io.github.tks18.pfetl.household.feature.accounts.domain.AccountId
import io.github.tks18.pfetl.household.feature.categories.domain.CategoryId
import io.github.tks18.pfetl.household.feature.currency.domain.CurrencyId
import io.github.tks18.pfetl.household.foundation.money.CurrencyCode
import io.github.tks18.pfetl.household.foundation.time.HouseholdDate
import io.github.tks18.pfetl.household.foundation.time.LocalWallTime

@Immutable
internal data class ExpenseAccountOption(
    val id: AccountId,
    val name: String,
    val currencyCode: CurrencyCode,
    val currencySymbol: String?,
    val decimalScale: Int,
    val includeInTotals: Boolean,
)

@Immutable
internal data class ExpenseCategoryOption(
    val id: CategoryId,
    val name: String,
    val parentName: String? = null,
)

@Immutable
internal data class ExpenseEntryOptions(
    val accounts: List<ExpenseAccountOption>,
    val categories: List<ExpenseCategoryOption>,
    val currencies: List<TransactionCurrencyOption> = emptyList(),
) {
    val hasPrerequisites: Boolean
        get() = accounts.isNotEmpty() && categories.isNotEmpty()
}

internal enum class ExpenseAmountMeaning {
    EXPENSE,
    REBATE_OR_CORRECTION,
}

internal enum class ExpenseEntryPicker {
    ACCOUNT,
    CATEGORY,
    CURRENCY,
    DATE,
    TIME,
}

internal enum class ExpenseSelectionError {
    REQUIRED,
    UNAVAILABLE,
}

@Immutable
internal data class ExpenseEntryUiState(
    val financialDate: HouseholdDate,
    val amountText: String = "",
    val selectedAccountId: AccountId? = null,
    val selectedCategoryId: CategoryId? = null,
    val selectedCurrencyCode: CurrencyCode? = null,
    val currencyOverriddenByUser: Boolean = false,
    val fxInputMode: TransactionFxInputMode = TransactionFxInputMode.SETTLED_AMOUNT,
    val settledAmountText: String = "",
    val exchangeRateText: String = "",
    val occurredTime: LocalWallTime? = null,
    val today: HouseholdDate = financialDate,
    val baselineDate: HouseholdDate = financialDate,
    val baselineAccountId: AccountId? = null,
    val options: ExpenseEntryOptions? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val picker: ExpenseEntryPicker? = null,
    val showDiscardConfirmation: Boolean = false,
    val loadError: String? = null,
    val submissionError: String? = null,
    val amountError: MoneyParseErrorReason? = null,
    val accountError: ExpenseSelectionError? = null,
    val categoryError: ExpenseSelectionError? = null,
    val currencyError: String? = null,
    val fxSettledError: TransactionFxSettledError? = null,
    val fxRateError: TransactionFxRateError? = null,
    val formRevision: Int = 0,
) {
    val selectedAccount: ExpenseAccountOption?
        get() = options?.accounts?.firstOrNull { it.id == selectedAccountId }

    val selectedCategory: ExpenseCategoryOption?
        get() = options?.categories?.firstOrNull { it.id == selectedCategoryId }

    val effectiveCurrencyCode: CurrencyCode?
        get() = selectedCurrencyCode ?: selectedAccount?.currencyCode

    val selectedCurrency: TransactionCurrencyOption?
        get() =
            effectiveCurrencyCode?.let { code ->
                options?.currencies?.firstOrNull { it.code == code }
            } ?: selectedAccount?.let { account ->
                TransactionCurrencyOption(
                    id = CurrencyId.fromTrusted("00000000-0000-0000-0000-000000000000"),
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
        get() = (options?.currencies?.size ?: 0) > 1

    val amountMeaning: ExpenseAmountMeaning
        get() =
            if (ExactMoneyInputParser.isNegativePrefix(amountText)) {
                ExpenseAmountMeaning.REBATE_OR_CORRECTION
            } else {
                ExpenseAmountMeaning.EXPENSE
            }

    val hasUnsavedChanges: Boolean
        get() =
            amountText.isNotEmpty() ||
                selectedAccountId != baselineAccountId ||
                selectedCategoryId != null ||
                financialDate != baselineDate ||
                occurredTime != null ||
                isCrossCurrency ||
                (selectedAccountId == null && currencyOverriddenByUser) ||
                settledAmountText.isNotEmpty() ||
                exchangeRateText.isNotEmpty() ||
                accountError == ExpenseSelectionError.UNAVAILABLE ||
                categoryError == ExpenseSelectionError.UNAVAILABLE
}
